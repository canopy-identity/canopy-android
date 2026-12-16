@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.hostedlogin.CallbackTarget
import com.canopyio.hostedlogin.DiscoveryCache
import com.canopyio.hostedlogin.HostedConfiguration
import com.canopyio.hostedlogin.HostedLogin
import com.canopyio.hostedlogin.HostedRefresher
import com.canopyio.hostedlogin.TokenEndpoint
import com.canopyio.session.IssuedTokens
import com.canopyio.session.Session
import com.canopyio.session.SessionPersistence
import com.canopyio.support.Base64Url
import com.canopyio.support.Fixture
import com.canopyio.support.HttpResponse
import com.canopyio.support.RandomSource
import com.canopyio.support.ScriptedSheet
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.TestClient
import com.canopyio.support.formOf
import com.canopyio.support.originAndPath
import com.canopyio.support.queryOf
import com.canopyio.support.start
import com.canopyio.support.thrown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hosted Login behaviour the conformance cases leave out, or state through calls an app on Android
 * does not make: the browser's answers, the sign-in options as sent, and sign-out's state.
 */
class HostedLoginTest {
    @Test
    fun signInSendsOptions() = runTest {
        val test = TestClient(this)

        test.signIn(
            SignInOptions(
                prompt = SignInOptions.Prompt.LOGIN,
                organization = "org-1",
                loginHint = "a+b@example.test",
                uiLocales = "fr en",
            )
        )

        val opened = test.sheet.opened.first()
        val raw = opened.substringAfter('?')
        val query = queryOf(opened)

        assertEquals("https://auth.example.test/oauth/authorize", originAndPath(opened))
        assertTrue(raw.contains("login_hint=a%2Bb%40example.test"))
        assertTrue(raw.contains("ui_locales=fr%20en"))
        assertEquals("login", query["prompt"])
        assertEquals("org-1", query["organization"])
        assertEquals("code", query["response_type"])
        assertEquals(Fixture.CLIENT_ID, query["client_id"])
        assertEquals(Fixture.REDIRECT_URI, query["redirect_uri"])
        assertEquals("openid profile email", query["scope"])
        assertEquals("S256", query["code_challenge_method"])

        val exchange = test.transport.requests(Fixture.TOKEN_PATH).first()
        val form = formOf(exchange.body)
        val verifier = form["code_verifier"]!!

        assertEquals("POST", exchange.method)
        assertEquals("authorization_code", form["grant_type"])
        assertEquals("code-1", form["code"])
        assertEquals(Fixture.CLIENT_ID, form["client_id"])
        assertNull(form["client_secret"])
        assertEquals(query["code_challenge"], Base64Url.sha256(verifier))
        assertTrue(test.client.isSignedIn())
    }

    @Test
    fun signInValuesAreFresh() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.signIn(access = Fixture.accessToken("a2"))

        val opened = test.sheet.opened.map { queryOf(it) }
        val verifiers =
            test.transport.requests(Fixture.TOKEN_PATH).map { formOf(it.body)["code_verifier"] }

        assertEquals(2, opened.size)
        assertNotEquals(opened[0]["state"], opened[1]["state"])
        assertNotEquals(opened[0]["nonce"], opened[1]["nonce"])
        assertEquals(2, verifiers.size)
        assertNotEquals(verifiers[0], verifiers[1])
        assertEquals(Fixture.accessToken("a2"), test.client.getAccessToken())
    }

    @Test
    fun errorAnswer() = runTest {
        val test = TestClient(this)

        test.sheet.answer = { url ->
            "${Fixture.REDIRECT_URI}?error=access_denied&error_description=No%20thanks" +
                "&state=${queryOf(url)["state"]}"
        }

        val error = thrown<CanopyError> { test.client.signIn() }
        val snapshot = test.client.getSnapshot()

        assertEquals("access_denied", error.code)
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, snapshot.status)
        assertEquals(error, snapshot.error)
        assertTrue(test.transport.requests(Fixture.TOKEN_PATH).isEmpty())
    }

    @Test
    fun stateMismatch() = runTest {
        val test = TestClient(this)

        test.sheet.answer = { "${Fixture.REDIRECT_URI}?code=code-1&state=other" }

        val error = thrown<CanopyError> { test.client.signIn() }

        assertEquals("state_mismatch", error.code)
        assertEquals("state_mismatch", test.client.getSnapshot().error?.code)
        assertTrue(test.transport.requests(Fixture.TOKEN_PATH).isEmpty())
    }

    @Test
    fun callbackWithoutAnswer() = runTest {
        val test = TestClient(this)

        test.sheet.answer = { Fixture.REDIRECT_URI }

        thrown<CanopyError.Cancelled> { test.client.signIn() }

        val snapshot = test.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, snapshot.status)
        assertNull(snapshot.error)
        assertTrue(test.transport.requests(Fixture.TOKEN_PATH).isEmpty())
    }

    @Test
    fun statusWhileBrowserIsOpen() = runTest {
        val first = TestClient(this)

        first.signIn()

        val sheet = ScriptedSheet()
        val test = TestClient(this, sheet = sheet, store = first.store)
        val seen = ArrayList<SessionSnapshot.Status>()

        sheet.onOpen = { seen += test.client.getSnapshot().status }

        thrown<CanopyError.Cancelled> { test.client.signIn() }

        assertEquals(listOf(SessionSnapshot.Status.LOADING), seen)
        assertEquals(SessionSnapshot.Status.SIGNED_IN, test.client.getSnapshot().status)
    }

    @Test
    fun cancelledSignInRestores() = runTest {
        val first = TestClient(this)

        first.signIn()

        val test = TestClient(this, store = first.store)

        thrown<CanopyError.Cancelled> { test.client.signIn() }

        val snapshot = test.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.SIGNED_IN, snapshot.status)
        assertNull(snapshot.error)
        assertEquals("person-1", test.client.getClaims()?.subject)
    }

    @Test
    fun refusedSignInRestores() = runTest {
        val first = TestClient(this)

        first.signIn()

        val test = TestClient(this, store = first.store)

        test.sheet.answer = { url ->
            "${Fixture.REDIRECT_URI}?error=access_denied&state=${queryOf(url)["state"]}"
        }

        thrown<CanopyError> { test.client.signIn() }

        val snapshot = test.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.SIGNED_IN, snapshot.status)
        assertEquals("access_denied", snapshot.error?.code)
        assertEquals(Fixture.accessToken("a1"), test.client.getAccessToken())
    }

    @Test
    fun discoveryFailureRestores() = runTest {
        val first = TestClient(this)

        first.signIn()

        val transport = ScriptedTransport()

        transport.discoveryStatus = 404

        val test = TestClient(this, transport = transport, store = first.store)
        val error = thrown<CanopyError> { test.client.signIn() }

        assertEquals("invalid_issuer", error.code)
        assertEquals(SessionSnapshot.Status.SIGNED_IN, test.client.getSnapshot().status)
        assertTrue(test.sheet.opened.isEmpty())
    }

    @Test
    fun refusedSignInUnreadableStore() = runTest {
        val store = SharedTokenStore()

        store.readFails = true

        val test = TestClient(this, store = store)

        test.sheet.answer = { url ->
            "${Fixture.REDIRECT_URI}?error=access_denied&state=${queryOf(url)["state"]}"
        }

        thrown<CanopyError> { test.client.signIn() }

        val snapshot = test.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.LOADING, snapshot.status)
        assertEquals("access_denied", snapshot.error?.code)
    }

    @Test
    fun browserClosed() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.sheet.answer = { throw CanopyError.Cancelled() }

        thrown<CanopyError.Cancelled> { test.client.signIn() }

        val snapshot = test.client.getSnapshot()

        assertEquals(SessionSnapshot.Status.SIGNED_IN, snapshot.status)
        assertNull(snapshot.error)
        assertEquals(Fixture.accessToken("a1"), test.client.getAccessToken())
    }

    @Test
    fun discoveryIssuerMismatch() = runTest {
        val transport = ScriptedTransport()

        transport.discovery = Fixture.discovery + ("issuer" to "https://elsewhere.example.test")

        val test = TestClient(this, transport = transport)
        val error = thrown<CanopyError> { test.client.signIn() }

        assertEquals("invalid_issuer", error.code)
        assertTrue(test.sheet.opened.isEmpty())
    }

    @Test
    fun issuerWithTrailingSlashNamesTheSamePlace() {
        val configuration =
            HostedConfiguration(
                "${Fixture.ISSUER}//",
                Fixture.CLIENT_ID,
                Fixture.REDIRECT_URI,
                emptyList(),
                null,
            )

        assertEquals(Fixture.ISSUER, configuration.issuer)
        assertEquals("https://auth.example.test", configuration.apiOrigin)
        assertEquals(
            "https://auth.example.test:8443",
            HostedConfiguration("https://auth.example.test:8443/x", "c", "r", emptyList(), null)
                .apiOrigin,
        )
    }

    @Test
    fun callbackTargets() {
        assertEquals(
            CallbackTarget.Scheme("com.example.app"),
            CallbackTarget.of("com.Example.App:/callback"),
        )
        assertEquals(
            CallbackTarget.Https("app.example.test", "/callback"),
            CallbackTarget.of("https://app.example.test/callback"),
        )
        assertEquals(
            CallbackTarget.Https("app.example.test", "/"),
            CallbackTarget.of("https://app.example.test"),
        )

        for (refused in listOf("http://app.example.test/callback", "https:/callback", "callback")) {
            val error =
                assertThrows(CanopyError.UnsupportedRedirectUri::class.java) {
                    CallbackTarget.of(refused)
                }

            assertEquals(refused, error.uri)
        }
    }

    // Signing out

    @Test
    fun signOut() = runTest {
        val test = TestClient(this)

        test.signIn()

        val idToken = test.client.session.tokens?.idToken

        test.transport.script(Fixture.REVOKE_PATH, HttpResponse(200))
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
        test.client.signOut()

        val revoke = test.transport.requests(Fixture.REVOKE_PATH).first()
        val endSession = test.sheet.opened.last()
        val query = queryOf(endSession)

        assertEquals("refresh-1", formOf(revoke.body)["token"])
        assertEquals("refresh_token", formOf(revoke.body)["token_type_hint"])
        assertEquals(Fixture.CLIENT_ID, formOf(revoke.body)["client_id"])
        assertEquals("https://auth.example.test/auth/logout", originAndPath(endSession))
        assertEquals(Fixture.CLIENT_ID, query["client_id"])
        assertEquals(idToken, query["id_token_hint"])
        assertEquals(Fixture.POST_LOGOUT, query["post_logout_redirect_uri"])
        assertFalse(query["state"].isNullOrEmpty())
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun signOutStateMismatch() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.sheet.answer = { "${Fixture.POST_LOGOUT}?state=other" }

        val error = thrown<CanopyError> { test.client.signOut() }

        assertEquals("state_mismatch", error.code)
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
    }

    @Test
    fun signOutWithoutPostLogout() = runTest {
        val test = TestClient(this, postLogout = null)

        test.signIn()
        test.sheet.answer = { throw CanopyError.Cancelled() }
        test.client.signOut()

        val query = queryOf(test.sheet.opened.last())

        assertNull(query["post_logout_redirect_uri"])
        assertNull(query["state"])
        assertNotNull(query["id_token_hint"])
        assertFalse(test.client.isSignedIn())
    }

    /**
     * Sign-out's discovery read is held on a cache of its own, so a refresh can finish while
     * sign-out waits on it: the tokens it revokes and hints with are the ones held when it forgets
     * the session.
     */
    @Test
    fun signOutUsesTokensHeldAtTheEnd() = runTest {
        val configuration =
            HostedConfiguration(
                Fixture.ISSUER,
                Fixture.CLIENT_ID,
                Fixture.REDIRECT_URI,
                CanopyClient.DEFAULT_SCOPES,
                null,
            )
        val clock =
            object : SessionClock {
                override fun now(): Long = Fixture.START

                override suspend fun batchWindow() {
                    yield()
                }
            }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val transport = ScriptedTransport()
        val signOutTransport = ScriptedTransport()
        val sheet = ScriptedSheet()
        val discovery = DiscoveryCache(configuration.issuer, transport, scope)
        val endpoint = TokenEndpoint(Fixture.CLIENT_ID, transport)
        val session =
            Session(
                configuration.apiOrigin,
                InMemoryTokenStore(),
                HostedRefresher(configuration, discovery, endpoint, clock),
                SessionPersistence.TOKENS,
                transport,
                clock,
                dispatcher,
                scope,
                null,
            )
        val signingOut =
            HostedLogin(
                configuration,
                session,
                DiscoveryCache(configuration.issuer, signOutTransport, scope),
                TokenEndpoint(Fixture.CLIENT_ID, signOutTransport),
                sheet,
                RandomSource.system,
                clock,
                InMemoryTokenStore(),
            )
        val refreshedId = Fixture.idToken(null)
        val discoveryPath = "/environments/env-1/.well-known/openid-configuration"

        session.confined {
            begin(
                IssuedTokens(Fixture.accessToken("a1"), "refresh-1", Fixture.idToken("n-1"), 900.0),
                signOuts,
            )
        }
        transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", refreshedId),
        )
        signOutTransport.pause(discoveryPath)

        val signOut = start { signingOut.signOut() }

        runCurrent()

        assertTrue(signOutTransport.isWaiting(discoveryPath))

        session.confined { refresh() }
        signOutTransport.resume(discoveryPath)
        signOut.await().getOrThrow()

        val revoke = signOutTransport.requests(Fixture.REVOKE_PATH).first()

        assertEquals("refresh-2", formOf(revoke.body)["token"])
        assertEquals(refreshedId, queryOf(sheet.opened.last())["id_token_hint"])
        assertFalse(session.confined { isSignedIn })
    }
}
