@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.support.Fixture
import com.canopyio.support.HttpResponse
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.TestClient
import com.canopyio.support.failure
import com.canopyio.support.formOf
import com.canopyio.support.start
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session behaviour the conformance cases leave out: what is kept and restored, which refresh
 * answers end the session, and a refresh answered after the session it was asked for.
 */
class SessionTest {
    @Test
    fun refreshKeepsWhatIsNotReplaced() = runTest {
        val test = TestClient(this)

        test.signIn()

        val idToken = test.store.stored?.idToken

        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), null, null),
        )
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a3"), "refresh-2", null),
        )
        test.client.refresh()

        assertEquals(Fixture.accessToken("a2"), test.store.stored?.accessToken)
        assertEquals("refresh-1", test.store.stored?.refreshToken)
        assertEquals(idToken, test.store.stored?.idToken)

        test.client.refresh()

        val sent =
            test.transport.requests(Fixture.TOKEN_PATH).drop(1).map {
                formOf(it.body)["refresh_token"]
            }

        assertEquals(listOf("refresh-1", "refresh-1"), sent)
        assertEquals("refresh-2", test.store.stored?.refreshToken)
        assertEquals(idToken, test.store.stored?.idToken)
    }

    @Test
    fun unreadableRefusalKeepsSession() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            HttpResponse(400, mapOf("Content-Type" to "text/html"), "<p>".toByteArray()),
        )

        val error = thrown<CanopyError> { test.client.refresh() }

        assertEquals("server_error", error.code)
        assertTrue(test.client.isSignedIn())
        assertNotNull(test.store.stored)
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun refusedRefreshEndsSession() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.json(400, mapOf("error" to "invalid_grant")),
        )

        val error = thrown<CanopyError> { test.client.refresh() }

        assertEquals("invalid_grant", error.code)
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
        assertEquals(listOf("invalid_grant"), test.ended.map { it.code })
    }

    @Test
    fun badRefreshedIdTokenEndsSession() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(
                Fixture.accessToken("a2"),
                "refresh-2",
                Fixture.idToken(null, issuer = "https://elsewhere.example.test"),
            ),
        )

        val error = thrown<CanopyError> { test.client.refresh() }

        assertEquals("invalid_token", error.code)
        assertFalse(test.client.isSignedIn())
        assertEquals(1, test.ended.size)
    }

    @Test
    fun discoveryFailureKeepsSession() = runTest {
        val first = TestClient(this)

        first.signIn()

        val transport = ScriptedTransport()

        transport.discoveryStatus = 503

        val second = TestClient(this, transport = transport, store = first.store)

        thrown<CanopyError> { second.client.refresh() }

        assertTrue(second.client.isSignedIn())
        assertTrue(transport.requests(Fixture.TOKEN_PATH).isEmpty())
        assertTrue(second.ended.isEmpty())
    }

    /** A sign-out made while a refresh is out is never undone by the refresh's answer. */
    @Test
    fun refreshAfterSignOut() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.sheet.answer = { throw CanopyError.Cancelled() }
        test.transport.pause(Fixture.TOKEN_PATH)
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )

        val refresh = start { test.client.refresh() }

        runCurrent()

        assertTrue(test.transport.isWaiting(Fixture.TOKEN_PATH))

        test.transport.script(Fixture.REVOKE_PATH, HttpResponse(200))
        test.client.signOut()
        test.transport.resume(Fixture.TOKEN_PATH)

        val error = refresh.await().failure<CanopyError>()

        assertEquals("session_changed", error.code)
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
        assertNull(test.client.getAccessToken())
        assertTrue(test.ended.isEmpty())
    }

    /** Concurrent refreshes share one request, so a rotated refresh token is presented once. */
    @Test
    fun concurrentRefreshesShareOneRequest() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.pause(Fixture.TOKEN_PATH)
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )
        test.advance(850)

        val calls =
            listOf(
                start { test.client.refresh() },
                start { test.client.getAccessToken() },
                start { test.client.refresh() },
                start { test.client.getAccessToken() },
            )

        runCurrent()
        test.transport.resume(Fixture.TOKEN_PATH)

        val results = calls.map { it.await().getOrThrow() }

        assertEquals(Fixture.accessToken("a2"), results[1])
        assertEquals(Fixture.accessToken("a2"), results[3])
        assertEquals(2, test.transport.requests(Fixture.TOKEN_PATH).size)
        assertEquals("refresh-2", test.store.stored?.refreshToken)
    }

    /** The access token is returned as held, with no request, until it is within 60 seconds. */
    @Test
    fun accessTokenReturnedAsHeldUntilTheLeeway() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.advance(839)

        assertEquals(Fixture.accessToken("a1"), test.client.getAccessToken())
        assertEquals(1, test.transport.requests(Fixture.TOKEN_PATH).size)

        test.advance(1)
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )

        assertEquals(Fixture.accessToken("a2"), test.client.getAccessToken())
        assertEquals(2, test.transport.requests(Fixture.TOKEN_PATH).size)
    }

    // The store

    @Test
    fun restoresFromStore() = runTest {
        val first = TestClient(this)

        first.signIn()

        val second = TestClient(this, store = first.store)

        assertEquals(SessionSnapshot.Status.LOADING, second.client.getSnapshot().status)

        second.client.restoreSession()

        assertEquals(SessionSnapshot.Status.SIGNED_IN, second.client.getSnapshot().status)
        assertEquals("person-1", second.client.getClaims()?.subject)
        assertEquals(Fixture.accessToken("a1"), second.client.getAccessToken())
        assertTrue(second.transport.requests.isEmpty())
    }

    @Test
    fun callsRestore() = runTest {
        val first = TestClient(this)

        first.signIn()

        val second = TestClient(this, store = first.store)

        assertEquals(Fixture.accessToken("a1"), second.client.getAccessToken())
    }

    @Test
    fun corruptStoredValue() = runTest {
        val store = SharedTokenStore()

        store.write("not a session".toByteArray())

        val test = TestClient(this, store = store)

        test.client.restoreSession()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(store.value)
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun unreadableStoreThrowsAndStaysLoading() = runTest {
        val store = SharedTokenStore()

        store.readFails = true

        val test = TestClient(this, store = store)

        thrown<java.io.IOException> { test.client.restoreSession() }

        assertEquals(SessionSnapshot.Status.LOADING, test.client.getSnapshot().status)

        store.readFails = false
        test.client.restoreSession()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
    }

    @Test
    fun changesEmit() = runTest {
        val test = TestClient(this)
        var emitted = 0
        val collector = launch { test.client.changes().collect { emitted += 1 } }

        runCurrent()
        test.signIn()
        runCurrent()

        assertTrue(emitted > 0)
        assertTrue(test.client.isSignedIn())
        collector.cancel()
    }
}

/**
 * Races between a sign-in, a sign-out and a refresh, each held at the request where it is exposed.
 */
class SessionRaceTest {
    @Test
    fun accessTokenAcrossSignIn() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.advance(850)
        test.transport.pause(Fixture.TOKEN_PATH)
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )

        val wanted = start { test.client.getAccessToken() }

        runCurrent()

        assertTrue(test.transport.isWaiting(Fixture.TOKEN_PATH))

        test.signIn(access = Fixture.accessToken("a3"), refresh = "refresh-3")
        test.transport.resume(Fixture.TOKEN_PATH)

        assertEquals(Fixture.accessToken("a3"), wanted.await().getOrThrow())
        assertEquals("refresh-3", test.store.stored?.refreshToken)
    }

    @Test
    fun refreshAcrossSignIn() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.pause(Fixture.TOKEN_PATH)
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )

        val refresh = start { test.client.refresh() }

        runCurrent()
        test.signIn(access = Fixture.accessToken("a3"), refresh = "refresh-3")
        test.transport.resume(Fixture.TOKEN_PATH)

        val error = refresh.await().failure<CanopyError>()

        assertEquals("session_changed", error.code)
        assertEquals(Fixture.accessToken("a3"), test.client.getAccessToken())
    }

    @Test
    fun emptyAccessTokenOnRefresh() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(Fixture.TOKEN_PATH, Fixture.tokenResponse("", "refresh-2", null))

        val error = thrown<CanopyError> { test.client.refresh() }

        assertNull(error.code)
        assertTrue(error is CanopyError.Unreachable)
        assertEquals(Fixture.accessToken("a1"), test.store.stored?.accessToken)
        assertEquals("refresh-1", test.store.stored?.refreshToken)
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun missingAccessTokenOnRefresh() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.json(200, mapOf("token_type" to "Bearer", "expires_in" to 900)),
        )

        val error = thrown<CanopyError> { test.client.refresh() }

        assertTrue(error is CanopyError.Unreachable)
        assertEquals(Fixture.accessToken("a1"), test.store.stored?.accessToken)
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun emptyAccessTokenOnSignIn() = runTest {
        val test = TestClient(this)

        thrown<CanopyError> { test.signIn(access = "") }

        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
    }

    /** A sign-out made while a sign-in is finishing is never undone by the sign-in's answer. */
    @Test
    fun signOutDuringExchange() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.pause(Fixture.TOKEN_PATH)

        val signingIn = start {
            test.signIn(access = Fixture.accessToken("a2"), refresh = "refresh-2")
        }

        runCurrent()

        assertTrue(test.transport.isWaiting(Fixture.TOKEN_PATH))

        test.sheet.answer = { url ->
            "${Fixture.POST_LOGOUT}?state=${com.canopyio.support.queryOf(url)["state"] ?: ""}"
        }
        test.client.signOut()
        test.transport.resume(Fixture.TOKEN_PATH)

        val error = signingIn.await().failure<CanopyError>()
        val snapshot = test.client.getSnapshot()

        assertEquals("session_changed", error.code)
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, snapshot.status)
        assertNull(snapshot.error)
        assertNull(test.store.value)
        assertNull(test.client.getAccessToken())

        // The sign-out revoked the session it forgot; the late answer's grant is revoked after.
        val revoked = test.transport.requests(Fixture.REVOKE_PATH).map { formOf(it.body)["token"] }

        assertEquals(listOf("refresh-1", "refresh-2"), revoked)
    }

    @Test
    fun sessionEndsDuringExchange() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.pause(Fixture.TOKEN_PATH)

        val signingIn = start {
            test.signIn(
                SignInOptions(organization = "org-2"),
                access = Fixture.accessToken("a2"),
                refresh = "refresh-2",
            )
        }

        runCurrent()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.json(400, mapOf("error" to "invalid_grant")),
        )
        thrown<CanopyError> { test.client.refresh() }
        test.transport.resume(Fixture.TOKEN_PATH)
        signingIn.await().getOrThrow()

        assertEquals(SessionSnapshot.Status.SIGNED_IN, test.client.getSnapshot().status)
        assertEquals(Fixture.accessToken("a2"), test.client.getAccessToken())
        assertEquals("refresh-2", test.store.stored?.refreshToken)
        assertEquals(listOf("invalid_grant"), test.ended.map { it.code })
    }

    @Test
    fun refreshDuringExchange() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.pause(Fixture.TOKEN_PATH)

        val signingIn = start {
            test.signIn(access = Fixture.accessToken("a3"), refresh = "refresh-3")
        }

        runCurrent()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )
        test.client.refresh()
        test.transport.resume(Fixture.TOKEN_PATH)
        signingIn.await().getOrThrow()

        assertEquals(Fixture.accessToken("a3"), test.client.getAccessToken())
        assertEquals("refresh-3", test.store.stored?.refreshToken)
    }
}
