package com.canopyio

import android.content.Context
import com.canopyio.hostedlogin.CustomTabAuthenticator
import com.canopyio.hostedlogin.DiscoveryCache
import com.canopyio.hostedlogin.HostedConfiguration
import com.canopyio.hostedlogin.HostedLogin
import com.canopyio.hostedlogin.HostedRefresher
import com.canopyio.hostedlogin.ReturnedRedirects
import com.canopyio.hostedlogin.TokenEndpoint
import com.canopyio.hostedlogin.WebAuthenticator
import com.canopyio.session.Session
import com.canopyio.session.SessionPersistence
import com.canopyio.session.permissionState
import com.canopyio.support.HttpTransport
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.UrlConnectionTransport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * A client for an Android app that signs people in through Canopy's hosted login, in a Custom Tab,
 * as a public OAuth client with PKCE.
 *
 * The session is kept in a [KeystoreTokenStore] by default, so it survives the app's process
 * ending; the access token is refreshed when it is about to expire, and the session ends on its own
 * only when Canopy refuses a refresh. Create one client for the app and keep it, for example in
 * your `Application`. Every method is safe to call from any coroutine on any thread, including the
 * main thread: the work runs off it.
 */
public class CanopyClient private constructor(wiring: Wiring) {
    internal val session: Session = wiring.session
    private val hostedLogin: HostedLogin = wiring.hostedLogin

    /** The client over the given stand-ins, as the tests make it. */
    internal constructor(
        configuration: HostedConfiguration,
        store: TokenStore,
        transport: HttpTransport,
        authenticator: WebAuthenticator,
        clock: SessionClock,
        random: RandomSource,
        dispatcher: CoroutineDispatcher,
        onSessionEnd: ((CanopyError) -> Unit)?,
        pendingStore: TokenStore = InMemoryTokenStore(),
        redirects: ReturnedRedirects = ReturnedRedirects(),
    ) : this(
        Wiring(
            configuration,
            store,
            transport,
            authenticator,
            clock,
            random,
            dispatcher,
            onSessionEnd,
            pendingStore,
            redirects,
        )
    )

    /**
     * A client for the public OAuth client `clientId` of the Environment whose issuer is `issuer`.
     *
     * @param context Any context of the app; the client keeps only the application context.
     * @param issuer The Environment's issuer (`https://<your auth domain>/environments/<id>`) or
     *   your custom auth domain. Endpoints are read from its discovery document.
     * @param clientId The public OAuth client's `client_id`. It has no secret.
     * @param redirectUri Registered on the client, exactly: a private-use scheme address such as
     *   `com.example.app:/callback`, whose scheme your app sets in the `canopyRedirectScheme`
     *   manifest placeholder, or an `https` App Link your app declares (see the README).
     * @param scopes Each must be registered on the client.
     * @param postLogoutRedirectUri Registered on the client as a post-logout redirect URL. Where
     *   [signOut] returns from; without one the person closes the signed-out page.
     * @param tokenStore Where the session is kept between launches. The client takes it over.
     *   Defaults to a [KeystoreTokenStore] named after the issuer and the client.
     * @param onSessionEnd Called once when the session ends on its own: Canopy refused a refresh
     *   because the session's lifetime ran out or it was revoked. A refresh that could not finish
     *   (no answer, a server fault, a rate limit) ends nothing. Called on a background thread.
     */
    public constructor(
        context: Context,
        issuer: String,
        clientId: String,
        redirectUri: String,
        scopes: List<String> = DEFAULT_SCOPES,
        postLogoutRedirectUri: String? = null,
        tokenStore: TokenStore? = null,
        onSessionEnd: ((CanopyError) -> Unit)? = null,
    ) : this(
        HostedConfiguration(issuer, clientId, redirectUri, scopes, postLogoutRedirectUri),
        tokenStore
            ?: KeystoreTokenStore(
                context.applicationContext,
                "${issuer.trimEnd('/')} $clientId",
            ),
        UrlConnectionTransport,
        CustomTabAuthenticator(context.applicationContext),
        SessionClock.system,
        RandomSource.system,
        Dispatchers.IO.limitedParallelism(1),
        onSessionEnd,
        KeystoreTokenStore(
            context.applicationContext,
            "${issuer.trimEnd('/')} $clientId sign-in",
        ),
        ReturnedRedirects.process,
    )

    // Signing in and out

    /**
     * Read the session kept from an earlier launch. Call it when the app launches: until it, or the
     * first call that needs a token, has read the store, the snapshot's status is
     * [SessionSnapshot.Status.LOADING]. Throws the store's error when it cannot be read.
     */
    public suspend fun restoreSession() {
        session.confined { restore() }
    }

    /**
     * Open Canopy's sign-in in a Custom Tab, and keep the session its answer begins, replacing any
     * session held.
     *
     * Throws [CanopyError.Cancelled] when the person closes the tab; [CanopyError.Refused] when
     * Canopy refused ([CanopyError.needsSignIn] for a [SignInOptions.Prompt.NONE] sign-in that
     * needs the person) or the answer failed its checks, which the snapshot's `error` then shows
     * too; [CanopyError.Unreachable] when Canopy could not be reached or its answer could not be
     * read; and [CanopyError.Refused] with the code `session_changed`, keeping nothing and revoking
     * what was issued, when the person signed out while this sign-in was finishing.
     *
     * Android may end the app's process while the tab is open. The sign-in is kept, encrypted like
     * the session, until the tab answers, so when the person finishes it the process the redirect
     * starts finishes it too: the client made there begins the session, or records the refusal on
     * the snapshot, and [changes] emits. Nobody is waiting for this call then, so read the snapshot
     * when [changes] emits, as for any change.
     */
    public suspend fun signIn(options: SignInOptions = SignInOptions()) {
        hostedLogin.signIn(options)
    }

    /**
     * Sign out of the app and of Canopy: forget the session, revoke its refresh token, then open
     * Canopy's end-session page in a Custom Tab with the ID token as the hint, so the next sign-in
     * asks for the person again.
     *
     * The session is forgotten first, with no network and with a store that cannot be read, and
     * stays forgotten whatever fails after: a refresh still in flight keeps nothing and has its
     * refresh token revoked. Ending the session in the tab revokes the tokens too, so the tab opens
     * even when the revocation gets no answer. Throws [CanopyError.Unreachable] when the discovery
     * document could not be read, or when the revocation got no answer and the tab was closed
     * before it came back on [HostedConfiguration.postLogoutRedirectUri]. Without a post-logout
     * address closing the tab is how it ends, so the app cannot be told whether Canopy was reached.
     * When the store could not delete the session, the store's error (an `IOException` from
     * [KeystoreTokenStore], which empties its file so the next launch starts signed out) is thrown
     * once every other step is done.
     */
    public suspend fun signOut() {
        hostedLogin.signOut()
    }

    // The session

    /**
     * A current access token for `Authorization: Bearer`, refreshed first when it is within 60
     * seconds of expiring. `null` when nobody is signed in, or the session has ended. A refresh
     * that could not finish (no answer, a server fault, a rate limit) throws its error and keeps
     * the session, so the next call tries again. When a sign-in replaces the session while the
     * refresh is out, the new session's token is returned.
     */
    public suspend fun getAccessToken(): String? = session.callAccessToken()

    /**
     * Trade the refresh token for new tokens now. Concurrent calls share one request. A refresh
     * Canopy refuses ends the session and calls `onSessionEnd`; one that could not finish throws
     * and keeps the session. One answered after the session was signed out or replaced keeps
     * nothing and throws [CanopyError.Refused] with the code `session_changed`.
     */
    public suspend fun refresh() {
        session.callRefresh()
    }

    /** The session now. Read it again when [changes] emits. */
    public suspend fun getSnapshot(): SessionSnapshot = session.confined { snapshot }

    /** Whether tokens are held. */
    public suspend fun isSignedIn(): Boolean = session.confined { isSignedIn }

    /** The signed-in person's ID token claims, or `null`. */
    public suspend fun getClaims(): IdTokenClaims? = session.confined { idClaims }

    /** The current access token's claims, or `null`. For display and gating only. */
    public suspend fun getAccessTokenClaims(): AccessTokenClaims? = session.confined {
        accessClaims
    }

    /**
     * Emits each time the session, a permission answer or the organizations change: a sign-in, a
     * refresh, the end of the session, or an answer arriving. Read what you render again when it
     * does. Changes made before a collector starts are not replayed to it, so read the state once
     * after you start collecting.
     */
    public fun changes(): Flow<Unit> = session.changes()

    // Permissions

    /**
     * Whether the signed-in person holds `permission`: at `nodeId` (walking its ancestors), or
     * anywhere in the Environment without one. For deciding what a screen shows; your API still
     * authorizes every request.
     *
     * Answered from the access token when it can say, at once, else by the API. Every check asked
     * within 8 milliseconds of the first, from any coroutine, goes in one request, so the
     * composables of a screen share it; an answer is held until the token is refreshed, the
     * organization changes or the person signs out. With nobody signed in the answer is `false`.
     */
    public suspend fun checkPermission(permission: String, nodeId: String? = null): Boolean =
        session.callCheckPermission(PermissionCheck(permission, nodeId))

    /** [checkPermission] for several checks at once, in one request, answered in their order. */
    public suspend fun checkPermissions(checks: List<PermissionCheck>): List<Boolean> =
        session.callCheckPermissions(checks)

    /**
     * What is known about a check now, without asking for it: `Loading` until an answer arrives.
     */
    public suspend fun getPermissionState(
        permission: String,
        nodeId: String? = null,
    ): PermissionState = session.confined { permissionState(PermissionCheck(permission, nodeId)) }

    /**
     * Every permission key the signed-in person holds anywhere in the Environment, held like a
     * check. Empty when nobody is signed in.
     */
    public suspend fun listPermissions(): List<String> = session.callListPermissions()

    // Organizations

    /**
     * The organizations the signed-in person belongs to, by name, for an organization switcher;
     * empty when nobody is signed in. Read once and held, until the token is refreshed, the
     * organization changes or the person signs out. To switch, sign in again with
     * `SignInOptions(organization = id)`.
     */
    public suspend fun listOrganizations(): List<Organization> = session.callListOrganizations()

    /**
     * What is known about the person's organizations now, without asking: `Loading` until
     * [listOrganizations] answers.
     */
    public suspend fun getOrganizationsState(): OrganizationsState = session.confined {
        organizations.state
    }

    public companion object {
        /** The scopes asked for when none are given. */
        public val DEFAULT_SCOPES: List<String> = listOf("openid", "profile", "email")
    }
}

/** The session and the Hosted Login module over it, made in the order they need each other. */
private class Wiring(
    configuration: HostedConfiguration,
    store: TokenStore,
    transport: HttpTransport,
    authenticator: WebAuthenticator,
    clock: SessionClock,
    random: RandomSource,
    dispatcher: CoroutineDispatcher,
    onSessionEnd: ((CanopyError) -> Unit)?,
    pendingStore: TokenStore,
    redirects: ReturnedRedirects,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val endpoint = TokenEndpoint(configuration.clientId, transport)
    private val discovery = DiscoveryCache(configuration.issuer, transport, scope)

    val session: Session =
        Session(
            apiOrigin = configuration.apiOrigin,
            store = store,
            refresher = HostedRefresher(configuration, discovery, endpoint, clock),
            persistence = SessionPersistence.TOKENS,
            transport = transport,
            clock = clock,
            dispatcher = dispatcher,
            scope = scope,
            onSessionEnd = onSessionEnd,
        )

    val hostedLogin: HostedLogin =
        HostedLogin(
            configuration,
            session,
            discovery,
            endpoint,
            authenticator,
            random,
            clock,
            pendingStore,
        )

    init {
        // A redirect that reaches this process with no sign-in waiting answers one an earlier
        // process opened before Android ended it: finish it here if it is this client's.
        redirects.register { address ->
            scope.launch {
                if (hostedLogin.finishReturned(address)) {
                    redirects.claim(address)
                }
            }
        }
    }
}
