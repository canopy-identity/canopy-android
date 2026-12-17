@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.directlogin.PasskeyRefusal
import com.canopyio.support.Fixture
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.RandomSource
import com.canopyio.support.ScriptedSheet
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.TestClient
import com.canopyio.support.failure
import com.canopyio.support.formOf
import com.canopyio.support.originAndPath
import com.canopyio.support.queryOf
import com.canopyio.support.start
import com.canopyio.support.thrown
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Signing out forgets the session first, whatever fails after: no network, a store that cannot be
 * read or cannot delete, and a refresh still in flight, which gives up what it is answered with
 * only when the session ended, never when it was only replaced.
 */
class SignOutTest {
    // Hosted Login

    @Test
    fun aHostedSignOutWithNoNetworkForgetsTheSessionAndThrows() = runTest {
        val store = SharedTokenStore()

        TestClient(this, store = store).signIn()

        // A new launch: the session is read from the store, and discovery has not been read.
        val test = TestClient(this, store = store)

        test.transport.discoveryStatus = 503

        thrown<CanopyError> { test.client.signOut() }

        assertFalse(test.client.isSignedIn())
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(store.value)
        assertTrue(test.sheet.opened.isEmpty())
        assertTrue(test.ended.isEmpty())
    }

    /**
     * The usual offline sign-out: discovery is held from the sign-in, so only the revocation finds
     * no network. The tab still opens, as ending the session there revokes the tokens too; closed
     * before it came back, nothing shows Canopy was told, so the app is told.
     */
    @Test
    fun aHostedSignOutWhoseRevocationGetsNoAnswerAndWhoseTabIsClosedThrows() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.scriptFailure(Fixture.REVOKE_PATH)
        test.sheet.answer = { throw CanopyError.Cancelled() }

        thrown<CanopyError.Unreachable> { test.client.signOut() }

        assertEquals(
            "https://auth.example.test/auth/logout",
            originAndPath(test.sheet.opened.last()),
        )
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(test.store.value)
    }

    /** The tab came back with the sign-out's state: Canopy ended the session and its tokens. */
    @Test
    fun aHostedSignOutWhoseRevocationGetsNoAnswerReturnsWhenTheTabComesBack() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.scriptFailure(Fixture.REVOKE_PATH)
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
        test.client.signOut()

        assertEquals(
            "https://auth.example.test/auth/logout",
            originAndPath(test.sheet.opened.last()),
        )
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(test.store.value)
    }

    /** A revocation Canopy answered, whatever the answer, leaves a closed tab quiet. */
    @Test
    fun aHostedSignOutWhoseRevocationWasAnsweredIsQuietWhenTheTabIsClosed() = runTest {
        for (status in listOf(200, 400, 503)) {
            val test = TestClient(this)

            test.signIn()
            test.transport.script(Fixture.REVOKE_PATH, HttpResponse(status))
            test.sheet.answer = { throw CanopyError.Cancelled() }
            test.client.signOut()

            assertFalse(test.client.isSignedIn())
        }
    }

    /** Without a post-logout address closing the tab is the normal end, so nothing can be told. */
    @Test
    fun aHostedSignOutWithoutAPostLogoutAddressIsQuietWhenTheRevocationGetsNoAnswer() = runTest {
        val test = TestClient(this, postLogout = null)

        test.signIn()
        test.transport.scriptFailure(Fixture.REVOKE_PATH)
        test.sheet.answer = { throw CanopyError.Cancelled() }
        test.client.signOut()

        assertEquals(
            "https://auth.example.test/auth/logout",
            originAndPath(test.sheet.opened.last()),
        )
        assertFalse(test.client.isSignedIn())
    }

    /** With no end-session endpoint the revocation was the only way to tell Canopy. */
    @Test
    fun aHostedSignOutWithNoEndSessionEndpointThrowsWhenTheRevocationGetsNoAnswer() = runTest {
        val test = TestClient(this)

        test.transport.discovery = Fixture.discovery - "end_session_endpoint"
        test.signIn()

        val opened = test.sheet.opened.size

        test.transport.scriptFailure(Fixture.REVOKE_PATH)

        thrown<CanopyError.Unreachable> { test.client.signOut() }

        assertEquals(opened, test.sheet.opened.size)
        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(test.store.value)
    }

    /** Any answer to the revocation is Canopy's: ending the session at Canopy goes on. */
    @Test
    fun aHostedSignOutWhoseRevocationIsRefusedStillEndsTheSessionAtCanopy() = runTest {
        for (status in listOf(400, 503)) {
            val test = TestClient(this)

            test.signIn()
            test.transport.script(Fixture.REVOKE_PATH, HttpResponse(status))
            test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
            test.client.signOut()

            assertEquals(
                "https://auth.example.test/auth/logout",
                originAndPath(test.sheet.opened.last()),
            )
            assertFalse(test.client.isSignedIn())
        }
    }

    @Test
    fun aHostedSignOutGoesThroughWhenTheStoreCannotBeRead() = runTest {
        val store = SharedTokenStore()

        TestClient(this, store = store).signIn()

        val test = TestClient(this, store = store)

        store.readFails = true
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
        test.client.signOut()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertNull(store.value)
        assertEquals(1, test.sheet.opened.size)
    }

    @Test
    fun aHostedSignOutThrowsTheStoresErrorOnceEveryStepIsDone() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.store.deleteFails = true
        test.transport.script(Fixture.REVOKE_PATH, HttpResponse(200))
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }

        thrown<IOException> { test.client.signOut() }

        assertEquals(1, test.transport.requests(Fixture.REVOKE_PATH).size)
        assertEquals(
            "https://auth.example.test/auth/logout",
            originAndPath(test.sheet.opened.last()),
        )
        assertFalse(test.client.isSignedIn())
    }

    @Test
    fun aHostedRefreshInFlightAtSignOutHasItsRefreshTokenRevoked() = runTest {
        val test = TestClient(this)

        test.signIn()
        test.transport.script(
            Fixture.TOKEN_PATH,
            Fixture.tokenResponse(Fixture.accessToken("a2"), "refresh-2", null),
        )
        test.transport.pause(Fixture.TOKEN_PATH)

        val refresh = start { test.client.refresh() }

        runCurrent()

        assertTrue(test.transport.isWaiting(Fixture.TOKEN_PATH))

        test.transport.script(Fixture.REVOKE_PATH, HttpResponse(200))
        test.transport.script(Fixture.REVOKE_PATH, HttpResponse(200))
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
        test.client.signOut()
        test.transport.resume(Fixture.TOKEN_PATH)

        assertEquals("session_changed", refresh.await().failure<CanopyError>().code)
        assertEquals(
            listOf("refresh-1", "refresh-2"),
            test.transport.requests(Fixture.REVOKE_PATH).map { formOf(it.body)["token"] },
        )
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
    }

    // Direct API

    @Test
    fun aDirectSignOutGoesThroughWhenTheStoreCannotBeRead() = runTest {
        val store = SharedTokenStore()

        DirectSignOutClient(this, store).signIn()

        val test = DirectSignOutClient(this, store)

        store.readFails = true
        test.transport.script(LOGOUT, HttpResponse(200))
        test.client.signOut()

        assertEquals(SessionSnapshot.Status.SIGNED_OUT, test.client.getSnapshot().status)
        assertEquals(1, test.transport.requests(LOGOUT).size)
        assertNull(store.value)
    }

    @Test
    fun aDirectSignOutThrowsTheStoresErrorOnceCanopyHasAnswered() = runTest {
        val test = DirectSignOutClient(this)

        test.signIn()
        test.store.deleteFails = true
        test.transport.script(LOGOUT, HttpResponse(200))

        thrown<IOException> { test.client.signOut() }

        assertEquals(1, test.transport.requests(LOGOUT).size)
        assertFalse(test.client.isSignedIn())
    }

    @Test
    fun aDirectRefreshInFlightAtSignOutHasItsSessionLoggedOut() = runTest {
        val test = DirectSignOutClient(this)

        test.signIn()

        val refresh = test.refreshHeldOpen()

        test.transport.script(LOGOUT, HttpResponse(200))
        test.transport.script(LOGOUT, HttpResponse(200))
        test.client.signOut()
        test.transport.resume(REFRESH)

        assertEquals("session_changed", refresh.await().failure<CanopyError>().code)

        val logouts = test.transport.requests(LOGOUT)

        assertEquals(listOf("refresh-1", "refresh-2"), logouts.map { refreshTokenOf(it) })
        assertEquals("Bearer ${Fixture.accessToken("a2")}", logouts[1].headers["Authorization"])
        assertFalse(test.client.isSignedIn())
        assertNull(test.store.value)
    }

    @Test
    fun aDirectRefreshInFlightAtASwitchGivesNothingUpAndTheSessionStands() = runTest {
        val test = DirectSignOutClient(this)

        test.signIn()

        val refresh = test.refreshHeldOpen()

        test.switch()
        test.transport.resume(REFRESH)

        assertEquals("session_changed", refresh.await().failure<CanopyError>().code)
        assertTrue(test.transport.requests(LOGOUT).isEmpty())
        assertTrue(test.client.isSignedIn())
        assertEquals(
            "refresh-s",
            JSONObject(String(test.store.value ?: ByteArray(0))).opt("refresh_token"),
        )
        assertTrue(test.ended.isEmpty())
    }

    @Test
    fun aDirectRefreshInFlightAtASwitchThenASignOutHasItsSessionLoggedOut() = runTest {
        val test = DirectSignOutClient(this)

        test.signIn()

        val refresh = test.refreshHeldOpen()

        test.switch()
        test.transport.script(LOGOUT, HttpResponse(200))
        test.transport.script(LOGOUT, HttpResponse(200))
        test.client.signOut()
        test.transport.resume(REFRESH)

        assertEquals("session_changed", refresh.await().failure<CanopyError>().code)
        assertEquals(
            listOf("refresh-s", "refresh-2"),
            test.transport.requests(LOGOUT).map { refreshTokenOf(it) },
        )
        assertFalse(test.client.isSignedIn())
    }

    private fun refreshTokenOf(request: HttpRequest): String? =
        JSONObject(String(request.body ?: ByteArray(0))).opt("refresh_token") as? String

    private companion object {
        const val LOGOUT = "/v1/identity/auth/logout"
        const val REFRESH = "/v1/identity/auth/refresh"
    }
}

/** A Direct API client over the stand-ins, for signing out. */
private class DirectSignOutClient(
    private val scope: TestScope,
    val store: SharedTokenStore = SharedTokenStore(),
) {
    val transport = ScriptedTransport()
    val ended = ArrayList<CanopyError>()
    val client =
        CanopyDirectClient(
            DirectConfiguration("https://auth.example.test", "pk_test"),
            store,
            SharedTokenStore(),
            transport,
            ScriptedSheet(),
            object : PasskeyAuthenticator {
                override suspend fun assert(requestJson: String): String =
                    throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)

                override suspend fun register(requestJson: String): String =
                    throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)
            },
            object : SessionClock {
                override fun now(): Long = Fixture.START

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            { ended += it },
        )

    suspend fun signIn() {
        transport.script("/v1/identity/auth/login", answer("a1", "refresh-1"))
        client.signInWithPassword("person@example.test", "a password")
    }

    /** Start a refresh whose answer, `refresh-2`, is held until the test resumes it. */
    fun refreshHeldOpen(): kotlinx.coroutines.Deferred<Result<Unit>> {
        transport.script("/v1/identity/auth/refresh", answer("a2", "refresh-2"))
        transport.pause("/v1/identity/auth/refresh")

        val refresh = scope.start { client.refresh() }

        scope.runCurrent()

        assertTrue(transport.isWaiting("/v1/identity/auth/refresh"))

        return refresh
    }

    /** Move into another organization, which answers `refresh-s` in the same Canopy session. */
    suspend fun switch() {
        transport.script(
            "/v1/identity/auth/switch-organization",
            Fixture.json(
                200,
                mapOf(
                    "data" to
                        mapOf(
                            "requires_mfa_challenge" to false,
                            "expires_in" to 900,
                            "access_token" to Fixture.accessToken("as"),
                            "token_type" to "Bearer",
                            "refresh_token" to "refresh-s",
                        )
                ),
            ),
        )
        client.switchOrganization("org-2")
    }

    private fun answer(access: String, refresh: String): HttpResponse =
        Fixture.json(
            200,
            mapOf(
                "data" to
                    mapOf(
                        "requires_mfa_challenge" to false,
                        "expires_in" to 900,
                        "identity" to
                            mapOf(
                                "id" to "person-1",
                                "email" to "person@example.test",
                                "first_name" to "Ada",
                                "last_name" to "Lovelace",
                            ),
                        "access_token" to Fixture.accessToken(access),
                        "token_type" to "Bearer",
                        "refresh_token" to refresh,
                    )
            ),
        )
}
