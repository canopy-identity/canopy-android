@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.session.Session
import com.canopyio.session.StoredRefreshToken
import com.canopyio.support.Fixture
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.Json
import com.canopyio.support.RandomSource
import com.canopyio.support.ScriptedSheet
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.TestClient
import com.canopyio.support.formOf
import com.canopyio.support.get
import com.canopyio.support.queryOf
import com.canopyio.support.start
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Both clients keep their session in the one [Session], so refreshing, ending and signing out
 * behave the same whichever way the person signed in. The same steps run against each, and only how
 * they sign in and what their endpoints are called differ.
 */
@RunWith(Parameterized::class)
class SessionLayerTest(private val kind: String) {
    @Test
    fun refreshingEndingAndSigningOutAreTheSame() = runTest {
        val harness = if (kind == "hosted") HostedHarness(this) else DirectHarness(this)
        val transport = harness.transport

        // 1. Sign in.
        harness.signIn("refresh-1")

        assertTrue(harness.session.confined { isSignedIn })
        assertEquals("refresh-1", harness.storedRefreshToken)

        // 2. Past the expiry less the leeway, two calls together send one refresh, and both get the
        // new token.
        harness.advance(900 - Session.REFRESH_LEEWAY_MILLIS / 1000 + 1)
        transport.script(harness.refreshPath, harness.tokens("access-2", "refresh-2"))
        transport.pause(harness.refreshPath)

        // Hosted Login's sign-in also posts to the token endpoint, to exchange its code.
        val earlier = transport.requests(harness.refreshPath).size
        val first = start { harness.session.callAccessToken() }
        val second = start { harness.session.callAccessToken() }

        runCurrent()
        assertTrue(transport.isWaiting(harness.refreshPath))
        transport.resume(harness.refreshPath)

        assertEquals(harness.accessToken("access-2"), first.await().getOrThrow())
        assertEquals(harness.accessToken("access-2"), second.await().getOrThrow())

        val refreshes = transport.requests(harness.refreshPath).drop(earlier)

        assertEquals(1, refreshes.size)
        assertEquals("refresh-1", harness.refreshTokenSent(refreshes.first()))

        // 3. The store holds the rotated refresh token.
        assertEquals("refresh-2", harness.storedRefreshToken)

        // 4. A refused refresh ends the session, reported once.
        transport.script(harness.refreshPath, harness.refusedRefresh)
        thrown<CanopyError> { harness.session.callRefresh() }

        assertEquals(1, harness.ended.size)
        assertEquals(
            SessionSnapshot.Status.SIGNED_OUT,
            harness.session.confined { snapshot }.status,
        )
        assertNull(harness.storedRefreshToken)

        // 5. Signed in again, a sign-out forgets the session before it asks Canopy to end it, and
        // carries the refresh token.
        harness.signIn("refresh-3")

        var storedWhenAsked: ByteArray? = ByteArray(1)

        transport.script(harness.signOutPath) {
            storedWhenAsked = harness.store.value
            harness.signOutAnswer
        }
        harness.signOut()

        val signOut = transport.requests(harness.signOutPath).last()

        assertNull(storedWhenAsked)
        assertEquals("refresh-3", harness.refreshTokenSent(signOut))
        assertFalse(harness.session.confined { isSignedIn })
        assertEquals(1, harness.ended.size)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun kinds(): List<String> = listOf("hosted", "direct")
    }
}

/** One client over the stand-ins, with what its kind calls its endpoints. */
private interface Harness {
    val transport: ScriptedTransport
    val store: SharedTokenStore
    val session: Session
    val ended: List<CanopyError>
    val refreshPath: String
    val signOutPath: String
    val refusedRefresh: HttpResponse
    val signOutAnswer: HttpResponse
    val storedRefreshToken: String?

    fun advance(seconds: Long)

    suspend fun signIn(refresh: String)

    /** The access token the client holds after a sign-in or a refresh named `name`. */
    fun accessToken(name: String): String = Fixture.accessToken(name)

    fun tokens(access: String, refresh: String): HttpResponse

    fun refreshTokenSent(request: HttpRequest): String?

    suspend fun signOut()
}

private class HostedHarness(scope: TestScope) : Harness {
    private val test = TestClient(scope)

    override val transport = test.transport
    override val store = test.store
    override val session = test.client.session
    override val ended: List<CanopyError>
        get() = test.ended

    override val refreshPath = Fixture.TOKEN_PATH
    override val signOutPath = Fixture.REVOKE_PATH
    override val refusedRefresh = Fixture.json(400, mapOf("error" to "invalid_grant"))
    override val signOutAnswer = HttpResponse(200)
    override val storedRefreshToken: String?
        get() = store.stored?.refreshToken

    override fun advance(seconds: Long) {
        test.advance(seconds)
    }

    override suspend fun signIn(refresh: String) {
        test.signIn(access = Fixture.accessToken("access-1"), refresh = refresh)
    }

    override fun tokens(access: String, refresh: String): HttpResponse =
        Fixture.tokenResponse(Fixture.accessToken(access), refresh, null)

    override fun refreshTokenSent(request: HttpRequest): String? {
        val form = formOf(request.body)

        return form["refresh_token"] ?: form["token"]
    }

    override suspend fun signOut() {
        test.sheet.answer = { url -> "${Fixture.POST_LOGOUT}?state=${queryOf(url)["state"]}" }
        test.client.signOut()
    }
}

private class DirectHarness(scope: TestScope) : Harness {
    private var now: Long = Fixture.START
    private val reported = ArrayList<CanopyError>()

    override val transport = ScriptedTransport()
    override val store = SharedTokenStore()

    private val client =
        CanopyDirectClient(
            DirectConfiguration(BASE_URL, "pk_test"),
            store,
            SharedTokenStore(),
            transport,
            ScriptedSheet(),
            object : PasskeyAuthenticator {
                override suspend fun assert(requestJson: String): String =
                    error("no case here runs a ceremony")

                override suspend fun register(requestJson: String): String =
                    error("no case here runs a ceremony")
            },
            object : SessionClock {
                override fun now(): Long = now

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            { reported += it },
        )

    override val session = client.session
    override val ended: List<CanopyError>
        get() = reported

    override val refreshPath = "$ROUTES/refresh"
    override val signOutPath = "$ROUTES/logout"
    override val refusedRefresh =
        Fixture.json(
            401,
            mapOf("error" to mapOf("code" to "auth.invalid_token", "message" to "Refused.")),
        )
    override val signOutAnswer = Fixture.json(200, mapOf("data" to mapOf("message" to "Done.")))
    override val storedRefreshToken: String?
        get() = store.value?.let { StoredRefreshToken.decode(it)?.refreshToken }

    override fun advance(seconds: Long) {
        now += seconds * 1000
    }

    override suspend fun signIn(refresh: String) {
        transport.script(
            "$ROUTES/login",
            Fixture.json(
                200,
                mapOf(
                    "data" to
                        mapOf(
                            "requires_mfa_challenge" to false,
                            "expires_in" to 900,
                            "identity" to IDENTITY,
                            "access_token" to Fixture.accessToken("access-1"),
                            "token_type" to "Bearer",
                            "refresh_token" to refresh,
                        )
                ),
            ),
        )
        client.signInWithPassword("person@example.test", "a password")
    }

    override fun tokens(access: String, refresh: String): HttpResponse =
        Fixture.json(
            200,
            mapOf(
                "data" to
                    mapOf(
                        "access_token" to Fixture.accessToken(access),
                        "token_type" to "Bearer",
                        "expires_in" to 900,
                        "refresh_token" to refresh,
                        "identity" to IDENTITY,
                    )
            ),
        )

    override fun refreshTokenSent(request: HttpRequest): String? =
        Json.parseOrNull(String(request.body ?: ByteArray(0), Charsets.UTF_8))["refresh_token"]
            as? String

    override suspend fun signOut() {
        client.signOut()
    }

    companion object {
        const val BASE_URL = "https://auth.example.test"
        const val ROUTES = "/v1/identity/auth"
        val IDENTITY =
            mapOf(
                "id" to "person-1",
                "email" to "person@example.test",
                "first_name" to "Ada",
                "last_name" to "Lovelace",
            )
    }
}
