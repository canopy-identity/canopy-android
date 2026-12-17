package com.canopyio.hostedlogin

import com.canopyio.CanopyError
import com.canopyio.SignInOptions
import com.canopyio.TokenStore
import com.canopyio.canopyError
import com.canopyio.generated.OAuthTokenResponse
import com.canopyio.session.IssuedTokens
import com.canopyio.session.RefreshFailure
import com.canopyio.session.Session
import com.canopyio.session.SessionRefresher
import com.canopyio.session.StoredSession
import com.canopyio.support.Addresses
import com.canopyio.support.FormEncoding
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.HttpTransport
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import kotlin.coroutines.cancellation.CancellationException

/** A Hosted Login client's configuration, as the app gives it. */
internal class HostedConfiguration(
    issuer: String,
    val clientId: String,
    val redirectUri: String,
    val scopes: List<String>,
    val postLogoutRedirectUri: String?,
) {
    /** The issuer, without trailing slashes, so `…/env-1/` and `…/env-1` name the same place. */
    val issuer: String = issuer.trimEnd('/')

    /** The API the permission and organization reads go to: the issuer's origin. */
    val apiOrigin: String
        get() = Addresses.origin(issuer)
}

/**
 * The OAuth token and revocation endpoints, called as a public client: `client_id` in the form and
 * no secret.
 */
internal class TokenEndpoint(private val clientId: String, private val transport: HttpTransport) {
    /**
     * POST `fields` to `url`, returning the successful answer. A refusal throws `Refused` with the
     * OAuth error or the API's code; no answer throws `Unreachable`.
     */
    suspend fun post(url: String, fields: List<Pair<String, String>>): HttpResponse {
        val body = FormEncoding.encode(fields + ("client_id" to clientId))
        val request =
            HttpRequest(
                "POST",
                url,
                mapOf(
                    "Content-Type" to "application/x-www-form-urlencoded",
                    "Accept" to "application/json",
                ),
                body.toByteArray(Charsets.UTF_8),
            )
        val response = HttpReading.send(request, transport)
        val json = HttpReading.json(response, url)

        if (!response.isSuccess) {
            throw HttpReading.tokenRefusal(response, json)
        }

        return response
    }

    /**
     * Ask for tokens, reading the answer as the published token response. An answer with no access
     * token, or an empty one, is an answer that could not be read.
     */
    suspend fun tokens(url: String, fields: List<Pair<String, String>>): OAuthTokenResponse {
        val response = post(url, fields)
        val tokens = HttpReading.decode(response, url) { OAuthTokenResponse.fromJson(it) }

        if (tokens.accessToken.isEmpty()) {
            throw CanopyError.Unreachable(
                url,
                "The response could not be read: its access_token is empty.",
            )
        }

        return tokens
    }
}

/**
 * How a Hosted Login session refreshes: at the OAuth token endpoint, with the `refresh_token`
 * grant. An ID token the answer carries is checked as a sign-in's is, without a nonce.
 */
internal class HostedRefresher(
    private val configuration: HostedConfiguration,
    private val discovery: DiscoveryCache,
    private val endpoint: TokenEndpoint,
    private val clock: SessionClock,
) : SessionRefresher {
    override suspend fun refresh(refreshToken: String): IssuedTokens {
        // Reading the discovery document is not the token endpoint's answer, so failing to read it
        // never ends the session.
        val document =
            try {
                discovery.document()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                throw RefreshFailure.NotSent(canopyError(error))
            }

        val answer =
            try {
                endpoint.tokens(
                    document.tokenEndpoint,
                    listOf("grant_type" to "refresh_token", "refresh_token" to refreshToken),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                throw RefreshFailure.Answered(canopyError(error))
            }

        val idToken = answer.idToken

        if (idToken != null) {
            try {
                IdTokenCheck.check(
                    idToken,
                    configuration.issuer,
                    configuration.clientId,
                    null,
                    clock.now(),
                )
            } catch (error: CanopyError) {
                throw RefreshFailure.Unusable(error)
            }
        }

        return IssuedTokens(
            answer.accessToken,
            answer.refreshToken,
            idToken,
            answer.expiresIn.toDouble(),
        )
    }

    /**
     * Revoke, at the revocation endpoint, the refresh token a refresh issued after its session
     * ended.
     */
    override suspend fun discard(issued: IssuedTokens) {
        val refreshToken = issued.refreshToken ?: return
        val revocation = discovery.document().revocationEndpoint ?: return

        endpoint.post(
            revocation,
            listOf("token" to refreshToken, "token_type_hint" to "refresh_token"),
        )
    }
}

/**
 * Signing in and out through Canopy's hosted pages in a Custom Tab, as a public OAuth client with
 * PKCE, over a [Session] that holds what the sign-in returns. Every member runs on the session's
 * dispatcher.
 */
internal class HostedLogin(
    private val configuration: HostedConfiguration,
    private val session: Session,
    private val discovery: DiscoveryCache,
    private val endpoint: TokenEndpoint,
    private val authenticator: WebAuthenticator,
    private val random: RandomSource,
    private val clock: SessionClock,
    /** Where the sign-in under way is kept while its Custom Tab is open. */
    private val pending: TokenStore,
) {
    /** Open the hosted sign-in, and keep the session its answer begins. */
    suspend fun signIn(options: SignInOptions): Unit = session.confined {
        val document =
            try {
                discovery.document()
            } catch (error: Exception) {
                // Nothing was opened, but the sign-in is over: record it against the session
                // really held, as below.
                restoreQuietly()

                throw error
            }

        val pkce = Pkce(random)
        val state = random.randomString()
        val nonce = random.randomString()
        val query =
            mutableListOf(
                "response_type" to "code",
                "client_id" to configuration.clientId,
                "redirect_uri" to configuration.redirectUri,
                "scope" to configuration.scopes.joinToString(" "),
                "state" to state,
                "nonce" to nonce,
                "code_challenge" to pkce.challenge,
                "code_challenge_method" to "S256",
            )

        options.prompt?.let { query += "prompt" to it.value }
        options.organization?.takeIf { it.isNotEmpty() }?.let { query += "organization" to it }
        options.loginHint?.takeIf { it.isNotEmpty() }?.let { query += "login_hint" to it }
        options.uiLocales?.takeIf { it.isNotEmpty() }?.let { query += "ui_locales" to it }

        // Kept until the tab answers, so a process started by the redirect after this one ended
        // can finish the sign-in (finishReturned). A store that cannot be written only loses that.
        bestEffort { pending.write(PendingSignIn(state, nonce, pkce.verifier).encode()) }

        val answer =
            try {
                Result.success(
                    authenticator.authenticate(
                        Addresses.withQuery(document.authorizationEndpoint, query),
                        configuration.redirectUri,
                    )
                )
            } catch (error: Exception) {
                Result.failure(error)
            }

        bestEffort { pending.delete() }

        // The snapshot keeps its status while the Custom Tab is open. Once it has returned, read
        // the stored session if nothing has, so whatever this sign-in ends in is recorded against
        // the session really held: a cancelled or refused sign-in then leaves a stored session
        // signed in rather than reporting signed out, and never leaves the status loading. A store
        // that cannot be read is not this sign-in's failure: its outcome is reported, and the read
        // is tried again by the next call that needs the session.
        restoreQuietly()

        finishSignIn(answer.getOrThrow(), state, nonce, pkce.verifier)
    }

    /**
     * Finish the kept sign-in that `address` answers, when the redirect reached a process other
     * than the one that opened the Custom Tab, because Android ended that one behind the tab.
     * Returns whether `address` answered it. The session it begins, or the refusal, reaches the app
     * through the snapshot and [Session.changes], as nobody is waiting for the call.
     */
    suspend fun finishReturned(address: String): Boolean = session.confined {
        val kept =
            try {
                pending.read()?.let { PendingSignIn.decode(it) }
            } catch (_: Exception) {
                null
            }
        val state = Addresses.queryParameters(address)["state"]

        if (kept == null || state != kept.state) {
            return@confined false
        }

        // Claimed before the exchange, so the code is never sent twice.
        bestEffort { pending.delete() }
        restoreQuietly()

        try {
            finishSignIn(address, kept.state, kept.nonce, kept.verifier)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A refusal is on the snapshot already, as finishSignIn records it; no answer leaves
            // the session as it was.
        }

        true
    }

    /**
     * Finish a sign-in from the address the browser was sent back to: check `state` against this
     * sign-in's, then exchange the code with the client id and the PKCE verifier.
     */
    private suspend fun finishSignIn(
        answer: String,
        state: String,
        nonce: String,
        verifier: String,
    ) {
        val parameters = Addresses.queryParameters(answer)

        // An address carrying neither a code nor an error is no answer: the browser came back
        // without one, as it does when the person closes it.
        if (
            parameters["state"] == null ||
                (parameters["code"] == null && parameters["error"] == null)
        ) {
            throw CanopyError.Cancelled()
        }

        if (parameters["state"] != state) {
            throw failed(
                CanopyError.clientRefusal(
                    "state_mismatch",
                    "The response does not answer a sign-in this client started.",
                )
            )
        }

        val refusal = parameters["error"]

        if (refusal != null) {
            throw failed(
                CanopyError.Refused(refusal, parameters["error_description"], null, null, null)
            )
        }

        try {
            val document = discovery.document()
            // A sign-out after this point stands, and `begin` refuses to undo it. Anything else the
            // held session does meanwhile (a refresh, or ending on its own) is replaced by this
            // sign-in.
            val signOuts = session.signOuts
            val tokens =
                endpoint.tokens(
                    document.tokenEndpoint,
                    listOf(
                        "grant_type" to "authorization_code",
                        "code" to (parameters["code"] ?: ""),
                        "redirect_uri" to configuration.redirectUri,
                        "code_verifier" to verifier,
                    ),
                )
            val idToken =
                tokens.idToken
                    ?: throw CanopyError.clientRefusal(
                        "invalid_token",
                        "The token response carried no ID token. Ask for the openid scope.",
                    )

            IdTokenCheck.check(
                idToken,
                configuration.issuer,
                configuration.clientId,
                nonce,
                clock.now(),
            )

            try {
                session.begin(
                    IssuedTokens(
                        tokens.accessToken,
                        tokens.refreshToken,
                        idToken,
                        tokens.expiresIn.toDouble(),
                    ),
                    signOuts,
                )
            } catch (error: CanopyError) {
                // Nobody holds the grant this late answer issued: revoke it, as the sign-out did
                // the one it forgot. A failed revocation changes nothing.
                val refreshToken = tokens.refreshToken
                val revocation = document.revocationEndpoint

                if (refreshToken != null && revocation != null) {
                    revokeQuietly(revocation, refreshToken)
                }

                throw error
            }
        } catch (error: CanopyError) {
            // A refusal is recorded on the snapshot; no answer at all leaves it as it was, and so
            // does a sign-out made under the exchange, whose snapshot is already the sign-out's.
            if (error is CanopyError.Refused && error.code != Session.SESSION_CHANGED) {
                throw failed(error)
            }

            throw error
        }
    }

    /**
     * Sign out of the app and of Canopy: forget the session, revoke its refresh token, then open
     * the end-session endpoint with the ID token as the hint. The session is forgotten first,
     * whatever fails after: a later step's error is thrown once it has been forgotten, and the
     * store's error, when it could not delete the session, once every step is done.
     */
    suspend fun signOut(): Unit = session.confined {
        // A store that cannot be read is no reason to keep the person signed in.
        session.receiveSignOut()

        // The tokens are taken as the session is forgotten, in one step. A refresh still in flight
        // keeps nothing when it is answered, and the session revokes the refresh token it issued.
        val signedOut = session.signOut()
        val document = discovery.document()

        endAtCanopy(document, signedOut.tokens)
        signedOut.storeFailure?.let { throw it }
    }

    /**
     * Revoke the forgotten session's refresh token, then open the end-session endpoint with its ID
     * token as the hint. Ending the session there revokes the tokens too, so the tab opens whatever
     * the revocation's answer. A revocation that got no answer is thrown when nothing shows Canopy
     * was told: the tab was closed before it came back on the post-logout address, or there is no
     * end-session endpoint. Without a post-logout address closing the tab is the normal end, so
     * nothing can be told from it.
     */
    private suspend fun endAtCanopy(document: Discovery, tokens: StoredSession?) {
        val refreshToken = tokens?.refreshToken
        val revocation = document.revocationEndpoint

        var unanswered: CanopyError.Unreachable? = null

        if (refreshToken != null && revocation != null) {
            try {
                endpoint.post(
                    revocation,
                    listOf("token" to refreshToken, "token_type_hint" to "refresh_token"),
                )
            } catch (unreachable: CanopyError.Unreachable) {
                // Kept until the tab says whether Canopy was told some other way.
                unanswered = unreachable
            } catch (_: CanopyError) {
                // Canopy answered: ending the session there below revokes this sign-in's refresh
                // tokens too, so a refusal is not worth stopping for.
            }
        }

        val endSession = document.endSessionEndpoint

        if (endSession == null) {
            unanswered?.let { throw it }

            return
        }

        val query = mutableListOf("client_id" to configuration.clientId)
        val idToken = tokens?.idToken
        val postLogout = configuration.postLogoutRedirectUri

        var state: String? = null

        if (idToken != null) {
            query += "id_token_hint" to idToken
        }

        if (postLogout != null) {
            val value = random.randomString()

            state = value
            query += "post_logout_redirect_uri" to postLogout
            query += "state" to value
        }

        val answer =
            try {
                // With no post-logout address Canopy shows its signed-out page and sends the
                // browser nowhere, so the person closes it.
                authenticator.authenticate(
                    Addresses.withQuery(endSession, query),
                    postLogout ?: configuration.redirectUri,
                )
            } catch (_: CanopyError.Cancelled) {
                // Closed before it came back on a post-logout address, so nothing shows Canopy was
                // told. Without one, closing is how the tab ends.
                if (postLogout != null) {
                    unanswered?.let { throw it }
                }

                return
            }

        if (state != null && Addresses.queryParameters(answer)["state"] != state) {
            throw CanopyError.clientRefusal(
                "state_mismatch",
                "The end-session answer does not answer the sign-out this client started.",
            )
        }
    }

    private suspend fun revokeQuietly(revocation: String, refreshToken: String) {
        try {
            endpoint.post(
                revocation,
                listOf("token" to refreshToken, "token_type_hint" to "refresh_token"),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // See the callers: a failed revocation changes nothing.
        }
    }

    private fun restoreQuietly() {
        try {
            session.restore()
        } catch (_: Exception) {
            // The read is tried again by the next call that needs the session.
        }
    }

    private inline fun bestEffort(block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // See the callers.
        }
    }

    private fun failed(error: CanopyError): CanopyError {
        session.signInFailed(error)

        return error
    }
}
