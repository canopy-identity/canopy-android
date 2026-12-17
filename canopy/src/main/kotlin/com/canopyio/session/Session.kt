package com.canopyio.session

import com.canopyio.AccessTokenClaims
import com.canopyio.CanopyError
import com.canopyio.DirectIdentity
import com.canopyio.IdTokenClaims
import com.canopyio.Organization
import com.canopyio.PermissionCheck
import com.canopyio.SessionSnapshot
import com.canopyio.TokenStore
import com.canopyio.endsSession
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.HttpTransport
import com.canopyio.support.Jwt
import com.canopyio.support.SessionClock
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** The tokens a session holds, as they are stored between launches. */
internal data class StoredSession(
    val accessToken: String,
    val refreshToken: String?,
    /** Kept from the sign-in across refreshes, which may return none. */
    val idToken: String?,
    /** When the access token expires, in milliseconds since the epoch. */
    val expiresAt: Long,
    /**
     * The signed-in person, as the Direct API names them. Held in memory only: a Direct API session
     * stores its refresh token alone ([SessionPersistence.REFRESH_TOKEN]).
     */
    val identity: DirectIdentity? = null,
) {
    /** The tokens redacted, so a log of this holds none. */
    override fun toString(): String =
        "StoredSession(accessToken=$REDACTED, refreshToken=${redacted(refreshToken)}, " +
            "idToken=${redacted(idToken)}, expiresAt=$expiresAt, identity=$identity)"

    fun encode(): ByteArray {
        val json = JSONObject()

        json.put("access_token", accessToken)
        json.put("expires_at", expiresAt)

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        if (idToken != null) {
            json.put("id_token", idToken)
        }

        return json.toString().toByteArray(Charsets.UTF_8)
    }

    companion object {
        /** The session `data` holds, or `null` when it is not one. */
        fun decode(data: ByteArray): StoredSession? =
            try {
                val json = JSONObject(String(data, Charsets.UTF_8))
                val accessToken = json.get("access_token") as? String
                val expiresAt = json.get("expires_at") as? Number

                if (accessToken == null || expiresAt == null) {
                    null
                } else {
                    StoredSession(
                        accessToken,
                        json.opt("refresh_token") as? String,
                        json.opt("id_token") as? String,
                        expiresAt.toLong(),
                    )
                }
            } catch (_: JSONException) {
                null
            }
    }
}

/**
 * What a Direct API session keeps between launches: the refresh token alone. The access token and
 * the identity are held in memory, and are had again by trading it.
 */
internal data class StoredRefreshToken(val refreshToken: String) {
    /** The token redacted, so a log of this holds none. */
    override fun toString(): String = "StoredRefreshToken(refreshToken=$REDACTED)"

    fun encode(): ByteArray =
        JSONObject().put("refresh_token", refreshToken).toString().toByteArray(Charsets.UTF_8)

    companion object {
        /** The refresh token `data` holds, or `null` when it is not one. */
        fun decode(data: ByteArray): StoredRefreshToken? =
            try {
                (JSONObject(String(data, Charsets.UTF_8)).opt("refresh_token") as? String)?.let {
                    StoredRefreshToken(it)
                }
            } catch (_: JSONException) {
                null
            }
    }
}

/** What an endpoint issued: a sign-in's tokens, or a refresh's. */
internal data class IssuedTokens(
    val accessToken: String,
    val refreshToken: String?,
    val idToken: String?,
    /** The access token's lifetime in seconds. */
    val expiresIn: Double,
    /** The signed-in person, as the Direct API names them. A Hosted Login answer names none. */
    val identity: DirectIdentity? = null,
) {
    /** The tokens redacted, so a log of this holds none. */
    override fun toString(): String =
        "IssuedTokens(accessToken=$REDACTED, refreshToken=${redacted(refreshToken)}, " +
            "idToken=${redacted(idToken)}, expiresIn=$expiresIn, identity=$identity)"
}

/** What a token prints as. */
private const val REDACTED = "<redacted>"

/** `null`, or that a token is there, never the token. */
private fun redacted(value: String?): String = if (value == null) "null" else REDACTED

/** What a session keeps in its store between launches. */
internal enum class SessionPersistence {
    /** Every token, so the session is signed in as soon as the store is read (Hosted Login). */
    TOKENS,

    /**
     * The refresh token alone, so the session is signed in again only by trading it (the Direct
     * API, whose `start` refreshes once).
     */
    REFRESH_TOKEN,
}

/**
 * A step-up proof: what the API issued when the person proved themselves again, sent on the routes
 * that ask for it until it expires. Held in memory only.
 */
internal class StepUpToken(
    val token: String,
    /** When it expires, in milliseconds since the epoch. */
    val expiresAt: Long,
)

/** Why a refresh failed, as the session must act on it. */
internal sealed class RefreshFailure(val error: CanopyError) : Exception(error) {
    /**
     * The refresh endpoint answered with this failure, or gave no answer: the session ends only
     * when [endsSession] says the refusal is final.
     */
    class Answered(error: CanopyError) : RefreshFailure(error)

    /**
     * The endpoint answered, but the answer cannot be used, and it has rotated the refresh token
     * away: the session cannot go on.
     */
    class Unusable(error: CanopyError) : RefreshFailure(error)

    /** Nothing was sent (the refresh endpoint could not be found): the session stands. */
    class NotSent(error: CanopyError) : RefreshFailure(error)
}

/**
 * How a session trades its refresh token for new tokens. A Hosted Login session refreshes at the
 * OAuth token endpoint; another way of signing in supplies its own.
 */
internal interface SessionRefresher {
    /** Trade `refreshToken` for new tokens. Throws [RefreshFailure], or `CancellationException`. */
    suspend fun refresh(refreshToken: String): IssuedTokens

    /**
     * Give up tokens a refresh issued after the session it was asked for ended (a sign-out, or the
     * session ending on its own): nobody holds them, so they are revoked. Never called when the
     * session was only replaced, by a sign-in or an organization switch, which can be the same
     * Canopy session. Best effort: a failure changes nothing.
     */
    suspend fun discard(issued: IssuedTokens)
}

/**
 * A signed-in person's session, whatever way they signed in: the tokens, kept in a [TokenStore]
 * between launches and refreshed through a [SessionRefresher]; the permission checks and
 * organization list answered with its access token; and the snapshot and notifications an app
 * renders from.
 *
 * Every member is used only on [dispatcher], which runs one coroutine at a time: state is read and
 * written between suspension points without locks, and a call that suspends lets the next one in,
 * so calls an app makes together are taken in the order they arrive. [confined] enters it.
 */
internal class Session(
    /** The API origin the permission and organization reads go to. */
    val apiOrigin: String,
    private val store: TokenStore,
    private val refresher: SessionRefresher,
    private val persistence: SessionPersistence,
    val transport: HttpTransport,
    val clock: SessionClock,
    val dispatcher: CoroutineDispatcher,
    /**
     * Where the work the session starts for itself runs, on [dispatcher]: a shared refresh, a batch
     * of checks.
     */
    val scope: CoroutineScope,
    private val onSessionEnd: ((CanopyError) -> Unit)?,
) {
    private var held: Held? = null

    /**
     * A refresh token read from the store and not yet traded ([SessionPersistence.REFRESH_TOKEN]).
     */
    private var storedRefreshToken: String? = null

    /**
     * Bumped each time the session ends, however it ends, so a sign-in answered after the session
     * it was asked in ended is not kept.
     */
    private var endingCount = 0
    private var stepUp: StepUpToken? = null

    /** Whether the store has been read, or a sign-in or sign-out made memory the authority. */
    private var restored = false

    /**
     * Bumped whenever the session is replaced or ended, so a refresh that was asked for an earlier
     * one cannot write its answer into this one.
     */
    private var epoch = 0
    private var signOutCount = 0
    private var refreshing: Deferred<Unit>? = null
    private val changeFlow =
        MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    /**
     * How many calls from the app have reached the session, counted as each arrives, before its
     * first suspension. A test reads it to know that calls it started together have each been asked
     * before it lets any answer arrive.
     */
    var callsReceived: Int = 0
        private set

    var snapshot: SessionSnapshot =
        SessionSnapshot(SessionSnapshot.Status.LOADING, null, null, null)
        private set

    val permissions: PermissionChecks = PermissionChecks()
    val organizations: OrganizationList = OrganizationList()

    /** The tokens held now, with their claims read once. */
    private class Held(val tokens: StoredSession) {
        val idClaims: IdTokenClaims? =
            tokens.idToken?.let { token -> claimsOrNull(token)?.let { IdTokenClaims(it) } }
        val accessClaims: AccessTokenClaims? =
            claimsOrNull(tokens.accessToken)?.let { AccessTokenClaims(it) }

        private fun claimsOrNull(token: String): Map<String, Any?>? =
            try {
                Jwt.claims(token)
            } catch (_: CanopyError) {
                null
            }
    }

    /** Run `block` on the session's dispatcher. */
    suspend fun <T> confined(block: suspend Session.() -> T): T =
        withContext(dispatcher) { block() }

    // Reading the session

    val isSignedIn: Boolean
        get() = held != null

    val idClaims: IdTokenClaims?
        get() = held?.idClaims

    val accessClaims: AccessTokenClaims?
        get() = held?.accessClaims

    /** The signed-in person, for a Direct API session. */
    val identity: DirectIdentity?
        get() = held?.tokens?.identity

    /** The refresh token in the store, whether or not a session is held (the Direct API). */
    val refreshTokenStored: String?
        get() = held?.tokens?.refreshToken ?: storedRefreshToken

    /** Which session is held: it changes whenever one is opened or ends, and not on a refresh. */
    val mark: Int
        get() = epoch

    /** How many times a session has ended, for [open]. */
    val endings: Int
        get() = endingCount

    /** The tokens held now, for signing out. */
    val tokens: StoredSession?
        get() = held?.tokens

    /** Note a call from the app, and read the stored session first if nothing has yet. */
    fun receiveCall() {
        callsReceived += 1
        restore()
    }

    /**
     * Note a sign-out from the app, and read the stored session first if nothing has yet. A store
     * that cannot be read is no reason to keep the person signed in: the sign-out goes on, and
     * deletes what the store holds.
     */
    fun receiveSignOut() {
        callsReceived += 1

        try {
            restore()
        } catch (_: Exception) {
            // The sign-out forgets the session all the same.
        }
    }

    /**
     * Read the stored session, once. A value that cannot be decoded is removed and counts as no
     * session; a store that cannot be read throws and leaves the session unread.
     */
    fun restore() {
        if (restored) {
            return
        }

        val data = store.read()

        restored = true

        if (persistence == SessionPersistence.REFRESH_TOKEN) {
            val stored = data?.let { StoredRefreshToken.decode(it) }

            if (stored != null) {
                // Nothing is held until resume() trades it: the status stays loading until then.
                storedRefreshToken = stored.refreshToken
            } else {
                if (data != null) {
                    bestEffort { store.delete() }
                }

                setSnapshot(SessionSnapshot.Status.SIGNED_OUT, null)
            }

            return
        }

        val tokens = data?.let { StoredSession.decode(it) }

        if (tokens != null) {
            held = Held(tokens)
            setSnapshot(SessionSnapshot.Status.SIGNED_IN, null)
        } else {
            if (data != null) {
                bestEffort { store.delete() }
            }

            setSnapshot(SessionSnapshot.Status.SIGNED_OUT, null)
        }
    }

    // Beginning and ending

    /**
     * How many times the person has signed out. Only [signOut] moves it: a session ending on its
     * own, or another sign-in, is not the person asking to be signed out.
     */
    val signOuts: Int
        get() = signOutCount

    /**
     * A sign-in finished: its tokens replace whatever session was held. Throws `session_changed`,
     * keeping nothing, when the person signed out since [signOuts] was read before the code
     * exchange: a sign-out made while a sign-in is finishing stands.
     */
    fun begin(issued: IssuedTokens, expectedSignOuts: Int) {
        if (signOutCount != expectedSignOuts) {
            throw CanopyError.sessionChanged()
        }

        restored = true
        epoch += 1
        keep(issued, null)
    }

    /**
     * A Direct API sign-in finished: its tokens replace whatever session was held. Throws
     * `session_changed`, keeping nothing, when a session ended since [endings] was read before the
     * request: an answer that arrives after a sign-out, or after every session was ended, is not
     * kept.
     */
    fun open(issued: IssuedTokens, expectedEndings: Int) {
        if (endingCount != expectedEndings) {
            throw CanopyError.sessionChanged()
        }

        restored = true
        epoch += 1
        stepUp = null
        keep(issued, null)
    }

    /**
     * Restore a Direct API session when the app starts: return the person held, or trade the stored
     * refresh token once. `null` when nobody is signed in: nothing stored, or the API refused the
     * token, which ends nothing, as no session was open. A refresh that could not finish throws and
     * settles nothing.
     */
    suspend fun resume(): DirectIdentity? {
        val current = held

        if (current != null) {
            return current.tokens.identity
        }

        if (storedRefreshToken == null) {
            setSnapshot(SessionSnapshot.Status.SIGNED_OUT, null)

            return null
        }

        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: CanopyError) {
            // A sign-in or sign-out settled the session while the refresh was answered: what it
            // settled on stands, read below.
            if (error.code != SESSION_CHANGED) {
                if (error.endsSession) {
                    return null
                }

                throw error
            }
        }

        return held?.tokens?.identity
    }

    /**
     * A sign-in failed: the session, if any, stands, and the snapshot says why. Until the store has
     * been read there is no knowing whether a session stands, so the status stays loading.
     */
    fun signInFailed(error: CanopyError) {
        val status =
            when {
                !restored -> SessionSnapshot.Status.LOADING
                held == null -> SessionSnapshot.Status.SIGNED_OUT
                else -> SessionSnapshot.Status.SIGNED_IN
            }

        setSnapshot(status, error)
    }

    /** What a sign-out took as it forgot the session. */
    class SignedOut(
        /** The tokens held, for a Hosted Login sign-out. */
        val tokens: StoredSession?,
        /** The access token held, for a Direct API sign-out. */
        val accessToken: String?,
        /** The refresh token held or stored, for a Direct API sign-out. */
        val refreshToken: String?,
        /** The store's error when it could not delete the session, thrown once the rest is done. */
        val storeFailure: Exception?,
    )

    /**
     * The person signed out: forget the session without reporting it as ended on its own, and
     * return what it held, in the same step, so nothing refreshed in between is missed. A refresh
     * still in flight keeps nothing when it is answered, and gives up what it was issued.
     */
    fun signOut(): SignedOut {
        val tokens = held?.tokens
        val refreshToken = refreshTokenStored

        signOutCount += 1

        val failure = ended(null)

        return SignedOut(tokens, tokens?.accessToken, refreshToken, failure)
    }

    /**
     * Every session of the person was ended, this one with them, or the API said this one is over:
     * end it and report it once.
     */
    fun endOnItsOwn(error: CanopyError) {
        endedOnItsOwn(error)
    }

    // Step-up

    /** Hold a step-up proof, when the session it was asked in is still the one held. */
    fun holdStepUp(proof: StepUpToken, expectedMark: Int) {
        if (held == null || epoch != expectedMark) {
            throw CanopyError.sessionChanged()
        }

        stepUp = proof
    }

    /** Whether a step-up proof stands now; one past its expiry is dropped. */
    val holdsStepUp: Boolean
        get() = currentStepUp() != null

    fun clearStepUp() {
        stepUp = null
    }

    private fun currentStepUp(): String? {
        val proof = stepUp

        if (proof != null && clock.now() < proof.expiresAt) {
            return proof.token
        }

        stepUp = null

        return null
    }

    // Calls to the person's own routes

    /** [authorizedSend], as a call from the app. */
    suspend fun callAuthorized(request: HttpRequest, stepUp: Boolean): HttpResponse = confined {
        receiveCall()
        authorizedSend(request, stepUp)
    }

    /**
     * Keep the held person in step with a profile the API answered: the name after a rename, the
     * address after an email change.
     */
    fun follow(identity: DirectIdentity) {
        val current = held ?: return

        if (current.tokens.identity?.id != identity.id || current.tokens.identity == identity) {
            return
        }

        held = Held(current.tokens.copy(identity = identity))
        setSnapshot(SessionSnapshot.Status.SIGNED_IN, snapshot.error)
    }

    /**
     * One call to the signed-in person's own routes: the access token as the bearer (refreshed
     * first when it is within the leeway of expiring), and the step-up proof while one stands when
     * `stepUp` says the route reads it. A refusal saying the session is over ends the session here
     * too, once. Throws `login_required`, sending nothing, when nobody is signed in.
     */
    suspend fun authorizedSend(request: HttpRequest, stepUp: Boolean): HttpResponse {
        val token = accessToken() ?: throw CanopyError.notSignedIn()
        val asked = epoch
        val headers = LinkedHashMap(request.headers)

        headers["Authorization"] = "Bearer $token"

        val proof = if (stepUp) currentStepUp() else null

        if (proof != null) {
            headers[STEP_UP_HEADER] = proof
        }

        val signed = HttpRequest(request.method, request.url, headers, request.body)
        val response = HttpReading.send(signed, transport)

        if (!response.isSuccess) {
            val error = HttpReading.apiRefusal(response, HttpReading.json(response, request.url))

            if (error.code in SESSION_OVER_CODES && epoch == asked && held != null) {
                endedOnItsOwn(error)
            }

            throw error
        }

        return response
    }

    // The access token

    /**
     * A current access token, refreshed first when it is within the leeway of expiring. `null` when
     * nobody is signed in or a refused refresh ended the session. When a sign-in replaced the
     * session while the refresh was out, the new session's token is the current one.
     */
    suspend fun accessToken(): String? {
        val current = held ?: return null

        if (current.tokens.expiresAt - clock.now() <= REFRESH_LEEWAY_MILLIS) {
            try {
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: CanopyError) {
                if (held == null) {
                    return null
                }

                if (error.code == SESSION_CHANGED) {
                    return accessToken()
                }

                throw error
            }
        }

        return held?.tokens?.accessToken
    }

    /**
     * Trade the refresh token for new tokens. Concurrent calls share one request, so a rotated
     * refresh token is never presented twice.
     */
    suspend fun refresh() {
        val running =
            refreshing
                ?: scope
                    .async {
                        try {
                            performRefresh()
                        } finally {
                            refreshing = null
                        }
                    }
                    .also { refreshing = it }

        running.await()
    }

    private suspend fun performRefresh() {
        val current = held
        val refreshToken: String

        if (current != null) {
            val token = current.tokens.refreshToken

            if (token == null) {
                endedOnItsOwn(CanopyError.noRefreshToken())

                throw CanopyError.noRefreshToken()
            }

            refreshToken = token
        } else {
            refreshToken = storedRefreshToken ?: throw CanopyError.noRefreshToken()
        }

        val askedIn = epoch
        val endingsAsked = endingCount
        val issued: IssuedTokens

        try {
            issued = refresher.refresh(refreshToken)
        } catch (failure: RefreshFailure) {
            if (epoch != askedIn) {
                throw CanopyError.sessionChanged()
            }

            // With no session open (a stored refresh token not yet traded), a refusal forgets the
            // token and reports nothing: no session ended.
            val ends =
                when (failure) {
                    is RefreshFailure.Answered -> failure.error.endsSession
                    is RefreshFailure.Unusable -> true
                    is RefreshFailure.NotSent -> false
                }

            if (ends) {
                if (current == null) {
                    ended(null)
                } else {
                    endedOnItsOwn(failure.error)
                }
            }

            throw failure.error
        }

        if (epoch != askedIn) {
            // The session was replaced or ended while this was answered, and keeps nothing of it.
            // Only when it ended (a sign-out, or the session ending on its own) is what it issued
            // given up, as a late sign-in answer is: nobody holds that session any more. A session
            // only replaced, such as by an organization switch, may be the same Canopy session,
            // whose current token this answer can be, so nothing is given up that would end it.
            if (endingCount != endingsAsked) {
                discardQuietly(issued)
            }

            throw CanopyError.sessionChanged()
        }

        keep(issued, current?.tokens, refreshToken)
    }

    // Calls from the app. Each notes its arrival and does its work up to its first suspension
    // before anything else reaches the session, so calls an app makes together are taken in the
    // order they arrive.

    suspend fun callAccessToken(): String? = confined {
        receiveCall()
        accessToken()
    }

    suspend fun callRefresh(): Unit = confined {
        receiveCall()
        refresh()
    }

    suspend fun callCheckPermission(check: PermissionCheck): Boolean = confined {
        receiveCall()
        checkPermission(check)
    }

    suspend fun callCheckPermissions(checks: List<PermissionCheck>): List<Boolean> = confined {
        receiveCall()
        checkPermissions(checks)
    }

    suspend fun callListPermissions(): List<String> = confined {
        receiveCall()
        listPermissions()
    }

    suspend fun callListOrganizations(): List<Organization> = confined {
        receiveCall()
        listOrganizations()
    }

    // Changes

    /** Emits each time the session, a permission answer or the organizations change. */
    fun changes(): Flow<Unit> = changeFlow.asSharedFlow()

    /** Something an app renders changed. */
    fun emit() {
        changeFlow.tryEmit(Unit)
    }

    // Internals

    private fun keep(issued: IssuedTokens, previous: StoredSession?, stored: String? = null) {
        val tokens =
            StoredSession(
                accessToken = issued.accessToken,
                refreshToken = issued.refreshToken ?: previous?.refreshToken ?: stored,
                idToken = issued.idToken ?: previous?.idToken,
                expiresAt = clock.now() + (issued.expiresIn * 1000).toLong(),
                identity = issued.identity ?: previous?.identity,
            )

        // A proof earned as one person does not stand for another.
        if (previous != null && previous.identity?.id != tokens.identity?.id) {
            stepUp = null
        }

        held = Held(tokens)
        storedRefreshToken = null
        persist(tokens)

        // A new token can carry other permissions and memberships: answers held for the old one
        // no longer stand.
        clearHeldAnswers()
        setSnapshot(SessionSnapshot.Status.SIGNED_IN, null)
    }

    /** The session ended without the person signing out: report it once. */
    private fun endedOnItsOwn(error: CanopyError) {
        ended(error)
        onSessionEnd?.invoke(error)
    }

    /**
     * Nobody is signed in, and nothing held stands. Returns the store's error when it could not
     * delete the session, which only a sign-out reports.
     */
    private fun ended(error: CanopyError?): Exception? {
        held = null
        storedRefreshToken = null
        stepUp = null
        restored = true
        epoch += 1
        endingCount += 1

        val failure =
            try {
                store.delete()
                null
            } catch (failed: Exception) {
                failed
            }

        clearHeldAnswers()
        setSnapshot(SessionSnapshot.Status.SIGNED_OUT, error)

        return failure
    }

    private suspend fun discardQuietly(issued: IssuedTokens) {
        try {
            refresher.discard(issued)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // See SessionRefresher.discard: a failure changes nothing.
        }
    }

    /**
     * Writing is best effort: a store that cannot be written keeps the session for this launch
     * only, and the next launch starts signed out or with the tokens written last.
     */
    private fun persist(tokens: StoredSession) {
        when (persistence) {
            SessionPersistence.TOKENS -> bestEffort { store.write(tokens.encode()) }
            SessionPersistence.REFRESH_TOKEN -> {
                val refreshToken = tokens.refreshToken

                if (refreshToken == null) {
                    bestEffort { store.delete() }
                } else {
                    bestEffort { store.write(StoredRefreshToken(refreshToken).encode()) }
                }
            }
        }
    }

    private fun clearHeldAnswers() {
        clearPermissions()
        clearOrganizations()
    }

    private fun setSnapshot(status: SessionSnapshot.Status, error: CanopyError?) {
        snapshot =
            SessionSnapshot(
                status,
                if (status == SessionSnapshot.Status.SIGNED_IN) held?.idClaims else null,
                if (status == SessionSnapshot.Status.SIGNED_IN) held?.tokens?.identity else null,
                error,
            )
        emit()
    }

    private inline fun bestEffort(block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // The store's own failure is not the session's: see persist().
        }
    }

    companion object {
        /** How long before the access token expires it is refreshed first. */
        const val REFRESH_LEEWAY_MILLIS: Long = 60_000

        const val SESSION_CHANGED: String = "session_changed"

        /** The header a step-up proof is sent in. */
        const val STEP_UP_HEADER: String = "x-mfa-step-up-token"

        /**
         * The codes an account call is refused with when the session itself is over: the session
         * ends here too, as a refused refresh ends it.
         */
        val SESSION_OVER_CODES: Set<String> =
            setOf(
                "login_required",
                "auth.invalid_token",
                "auth.missing_token",
                "auth.no_account_context",
                "auth.account_deactivated",
            )
    }
}
