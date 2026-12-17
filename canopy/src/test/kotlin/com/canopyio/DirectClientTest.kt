@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.directlogin.CaptchaSolver
import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.DirectState
import com.canopyio.directlogin.IsoTime
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.directlogin.PasskeyRefusal
import com.canopyio.support.Base64Url
import com.canopyio.support.Fixture
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.Json
import com.canopyio.support.RandomSource
import com.canopyio.support.ScriptedSheet
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.get
import com.canopyio.support.queryOf
import com.canopyio.support.thrown
import kotlin.io.encoding.Base64
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the Direct API conformance cases leave out: every sign-in that carries the remembered
 * device, the CAPTCHA's proof of work, the sign-up fields a refusal names, and the passkey
 * ceremony's JSON.
 */
class DirectClientTest {
    // The remembered device

    @Test
    fun everySignInThatTakesTheRememberedDeviceSendsIt() = runTest {
        val test = DirectTestClient(this)

        test.remember("device-1")
        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")
        test.signOut()
        test.transport.script(path("login/email-otp/verify"), signedIn())
        test.client.signInWithEmailCode("person@example.test", "123456")
        test.signOut()

        val address = test.client.ssoSignInUrl("conn-1", SsoType.SAML, "com.example.app:/sso")
        val state = queryOf(address)["state"]

        test.transport.script(path("sso/authenticate"), signedIn())
        test.client.start("com.example.app:/sso?state=$state&sso_token=sso-1")
        test.signOut()
        test.transport.script(path("login/passkey/options"), passkeyOptions())
        test.transport.script(path("login/passkey/verify"), signedIn())
        test.passkeys.assertion = ASSERTION
        test.client.signInWithPasskey()

        for (route in
            listOf("login", "login/email-otp/verify", "sso/authenticate", "login/passkey/verify")) {
            assertEquals(
                route,
                "device-1",
                body(test.transport.requests(path(route)).last())["trusted_device_token"],
            )
        }
    }

    @Test
    fun aSignInWithAnSsoRecoveryCodeNeverSendsIt() = runTest {
        val test = DirectTestClient(this)

        test.remember("device-1")
        test.transport.script(path("login/sso-recovery"), signedIn())
        test.client.signInWithSsoRecoveryCode("person@example.test", "recovery-1")

        val sent = body(test.transport.requests(path("login/sso-recovery")).last())

        assertFalse((sent as Map<*, *>).containsKey("trusted_device_token"))
    }

    @Test
    fun anAnswerCarryingATokenReplacesTheOneKept() = runTest {
        val test = DirectTestClient(this)

        test.remember("device-1")
        test.transport.script(path("login"), signedIn(device = "device-2"))
        test.client.signInWithPassword("person@example.test", "a password")

        assertEquals("device-2", test.keptDevice())
    }

    @Test
    fun aTokenWhoseExpiryTheClockHasReachedIsForgottenAndNotSent() = runTest {
        val test = DirectTestClient(this)

        test.transport.script(
            path("login"),
            signedIn(device = "device-1", expiresAt = "2027-01-15T08:00:01.000Z"),
        )
        test.client.signInWithPassword("person@example.test", "a password")
        test.signOut()
        test.now = IsoTime.parse("2027-01-15T08:00:01Z")!!
        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")

        val sent = body(test.transport.requests(path("login")).last()) as Map<*, *>

        assertFalse(sent.containsKey("trusted_device_token"))
        assertNull(test.keptDevice())
    }

    @Test
    fun signingOutAndARefusedRefreshLeaveIt() = runTest {
        val test = DirectTestClient(this)

        test.remember("device-1")
        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")
        test.transport.script(
            path("refresh"),
            Fixture.json(401, mapOf("error" to mapOf("code" to "auth.invalid_token"))),
        )
        thrown<CanopyError> { test.client.refresh() }

        assertEquals(1, test.ended.size)
        assertEquals("device-1", test.keptDevice())

        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")
        test.signOut()

        assertEquals("device-1", test.keptDevice())
    }

    @Test
    fun onlyAnAcceptedRevokeOfEveryDeviceForgetsIt() = runTest {
        val test = DirectTestClient(this)

        test.remember("device-1")
        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")
        test.transport.script(path("mfa/trusted-devices/td-1"), HttpResponse(204))
        test.client.revokeTrustedDevice("td-1")

        assertEquals("device-1", test.keptDevice())

        test.transport.script(
            path("mfa/trusted-devices"),
            Fixture.json(500, mapOf("error" to mapOf("code" to "server_error"))),
        )
        thrown<CanopyError> { test.client.revokeAllTrustedDevices() }

        assertEquals("device-1", test.keptDevice())

        test.transport.script(path("mfa/trusted-devices"), HttpResponse(204))
        test.client.revokeAllTrustedDevices()

        assertNull(test.keptDevice())
        assertTrue(test.client.isSignedIn())
    }

    // Refusals

    @Test
    fun aRefusedSignUpNamesItsFields() = runTest {
        val test = DirectTestClient(this)

        test.transport.script(
            path("register"),
            Fixture.json(
                400,
                mapOf(
                    "error" to
                        mapOf(
                            "code" to "auth.signup_fields_invalid",
                            "message" to "Some fields were refused.",
                            "data" to
                                mapOf(
                                    "fields" to
                                        listOf(
                                            mapOf(
                                                "key" to "company",
                                                "code" to "required",
                                                "message" to "Company is required.",
                                            )
                                        )
                                ),
                        )
                ),
            ),
        )

        val error =
            thrown<CanopyError> {
                test.client.signUp(
                    "person@example.test",
                    "a password",
                    profile = mapOf("age" to SignupAnswer.Number(42.0)),
                )
            }
        val sent = body(test.transport.requests(path("register")).last())

        assertEquals("auth.signup_fields_invalid", error.code)
        assertEquals(listOf("company"), error.signupFieldProblems.map { it.key })
        assertEquals(listOf("required"), error.signupFieldProblems.map { it.code.rawValue })
        assertEquals(42L, sent["profile"]["age"])
    }

    @Test
    fun aRefusalWhoseDataIsAnotherShapeNamesNoFields() = runTest {
        val test = DirectTestClient(this)

        test.transport.script(
            path("login"),
            Fixture.json(
                409,
                mapOf("error" to mapOf("code" to "conflict", "data" to mapOf("other" to 1))),
            ),
        )

        val error =
            thrown<CanopyError.Refused> {
                test.client.signInWithPassword("person@example.test", "a password")
            }

        assertNull(error.details)
        assertTrue(error.signupFieldProblems.isEmpty())
    }

    // Passkeys

    @Test
    fun aPasskeyCeremonyIsHandedTheOptionsWithoutHintsAndARefusalSendsNothing() = runTest {
        val test = DirectTestClient(this)

        test.transport.script(path("login/passkey/options"), passkeyOptions())
        test.passkeys.refusal = PasskeyRefusal.Reason.CANCELLED

        val error = thrown<CanopyError> { test.client.signInWithPasskey() }
        val handed = Json.parse(test.passkeys.requests.single())

        assertEquals("passkey_cancelled", error.code)
        assertEquals("example.test", handed["rpId"])
        assertFalse((handed as Map<*, *>).containsKey("hints"))
        assertTrue(test.transport.requests(path("login/passkey/verify")).isEmpty())
    }

    // The CAPTCHA

    @Test
    fun theSolverFindsTheCounterCanopyExpects() = runTest {
        val (counter, key) =
            CaptchaSolver.solve(
                CaptchaSolver.hexBytes("ce969fb72a9fecaba942e5da0fb787fb")!!,
                CaptchaSolver.hexBytes("955907a02b96353f877361c7bbac7749")!!,
                1000,
                32,
                CaptchaSolver.hexBytes("c39204c1a98841eef7d11cec3d24c6f3")!!,
            )

        assertEquals(37L, counter)
        assertEquals(
            "c39204c1a98841eef7d11cec3d24c6f3474b52429d8bd4f3caf0053896f50e18",
            CaptchaSolver.hex(key),
        )
    }

    @Test
    fun pbkdf2MatchesRfc7914() {
        val key =
            CaptchaSolver.pbkdf2(
                "passwd".toByteArray(),
                "salt".toByteArray(),
                1,
                64,
            )

        assertEquals(
            "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc" +
                "49ca9cccf179b645991664b39d77ef317c71b845b1e30bd509112041d3a19783",
            CaptchaSolver.hex(key),
        )
    }

    @Test
    fun theTokenSendsTheChallengeBackWithTheAnswer() = runTest {
        val parameters =
            mapOf(
                "algorithm" to "PBKDF2/SHA-256",
                "nonce" to "ce969fb72a9fecaba942e5da0fb787fb",
                "salt" to "955907a02b96353f877361c7bbac7749",
                "cost" to 1000L,
                "keyLength" to 32L,
                "keyPrefix" to "c39204c1a98841eef7d11cec3d24c6f3",
                "keySignature" to "signed",
                "expiresAt" to 1_800_000_000_000L,
            )
        val token = CaptchaSolver.token(mapOf("parameters" to parameters, "signature" to "sig"))
        val payload = Json.parse(String(Base64.Default.decode(token), Charsets.UTF_8))

        assertEquals(parameters, payload["challenge"]["parameters"])
        assertEquals("sig", payload["challenge"]["signature"])
        assertEquals(37L, payload["solution"]["counter"])
        assertEquals(
            "c39204c1a98841eef7d11cec3d24c6f3474b52429d8bd4f3caf0053896f50e18",
            payload["solution"]["derivedKey"],
        )
    }

    @Test
    fun anAlgorithmItDoesNotKnowIsRefused() = runTest {
        val error =
            thrown<CanopyError> {
                CaptchaSolver.token(
                    mapOf(
                        "parameters" to
                            mapOf(
                                "algorithm" to "SHA-512",
                                "nonce" to "00",
                                "salt" to "00",
                                "cost" to 1L,
                                "keyLength" to 32L,
                                "keyPrefix" to "00",
                            ),
                        "signature" to "sig",
                    )
                )
            }

        assertEquals("captcha_unsupported", error.code)
    }

    /**
     * A challenge whose answer takes billions of tries, solved in a coroutine already cancelled:
     * the solver checks before its first try, so it stops at once.
     */
    @Test
    fun cancellingStopsTheWork() = runTest {
        var started = false
        val solving = launch {
            currentCoroutineContext().job.cancel()
            started = true
            CaptchaSolver.token(
                mapOf(
                    "parameters" to
                        mapOf(
                            "algorithm" to "PBKDF2/SHA-256",
                            "nonce" to "00",
                            "salt" to "00",
                            "cost" to 1L,
                            "keyLength" to 32L,
                            "keyPrefix" to "ff".repeat(32),
                        ),
                    "signature" to "sig",
                )
            )
        }

        solving.join()

        assertTrue(started)
        assertTrue(solving.isCancelled)
    }

    @Test
    fun timesAreReadWithOrWithoutFractions() {
        assertEquals(1_800_000_000_000L, IsoTime.parse("2027-01-15T08:00:00Z"))
        assertEquals(1_800_000_000_250L, IsoTime.parse("2027-01-15T08:00:00.250Z"))
        assertEquals(1_800_000_000_000L, IsoTime.parse("2027-01-15T10:00:00+02:00"))
        assertNull(IsoTime.parse("tomorrow"))
    }

    // Single sign-on and social sign-in returns, bound with PKCE

    @Test
    fun aSingleSignOnStartCarriesAnS256ChallengeAndItsReturnTheVerifier() = runTest {
        val test = DirectTestClient(this)
        val start =
            queryOf(test.client.ssoSignInUrl("conn-1", SsoType.OIDC, "com.example.app:/sso"))
        val challenge = start["code_challenge"] ?: ""

        assertTrue(Regex("^[A-Za-z0-9_-]{43}$").matches(challenge))
        assertNull(start["code_challenge_method"])

        val verifier = test.finish(start["state"] ?: "")

        assertTrue(Regex("^[A-Za-z0-9._~-]{43,128}$").matches(verifier))
        assertEquals(challenge, Base64Url.sha256(verifier))
    }

    @Test
    fun aSocialSignInStartCarriesAChallengeToo() = runTest {
        val test = DirectTestClient(this)
        val start = queryOf(test.client.socialSignInUrl("google", "com.example.app:/sso"))
        val verifier = test.finish(start["state"] ?: "")

        assertEquals(start["code_challenge"], Base64Url.sha256(verifier))
    }

    @Test
    fun twoStartsWaitingTogetherEachKeepTheirOwnVerifier() = runTest {
        val test = DirectTestClient(this)
        val first =
            queryOf(test.client.ssoSignInUrl("conn-1", SsoType.SAML, "com.example.app:/sso"))
        val second = queryOf(test.client.socialSignInUrl("github", "com.example.app:/sso"))

        assertFalse(first["code_challenge"] == second["code_challenge"])

        val secondVerifier = test.finish(second["state"] ?: "")

        test.signOut()

        val firstVerifier = test.finish(first["state"] ?: "")

        assertEquals(first["code_challenge"], Base64Url.sha256(firstVerifier))
        assertEquals(second["code_challenge"], Base64Url.sha256(secondVerifier))
    }

    @Test
    fun aReturnKeptWithNoVerifierIsAStateTheClientDoesNotKnowAndSendsNothing() = runTest {
        val test = DirectTestClient(this)

        test.stateStore.value =
            JSONObject(
                    mapOf(
                        "pending" to
                            mapOf(
                                "state-old" to
                                    mapOf("kind" to "sign_in", "created_at" to Fixture.START),
                                "state-link" to
                                    mapOf(
                                        "kind" to "link",
                                        "provider" to "google",
                                        "created_at" to Fixture.START,
                                    ),
                            )
                    )
                )
                .toString()
                .toByteArray()

        val result = test.client.start("com.example.app:/sso?state=state-old&sso_token=sso-1")

        assertEquals("state_mismatch", (result as DirectSignInResult.Error).error.code)
        assertTrue(test.transport.requests(path("sso/authenticate")).isEmpty())

        // The other return kept beside it still stands, and a new start is kept with it.
        val start =
            queryOf(test.client.ssoSignInUrl("conn-1", SsoType.OIDC, "com.example.app:/sso"))

        assertEquals(setOf("state-link", start["state"]), test.keptStates())
        assertEquals(start["code_challenge"], Base64Url.sha256(test.finish(start["state"] ?: "")))
    }

    @Test
    fun anAccountLinkStartCarriesNoChallengeAndKeepsNoVerifier() = runTest {
        val test = DirectTestClient(this)

        test.transport.script(path("login"), signedIn())
        test.client.signInWithPassword("person@example.test", "a password")
        test.transport.script(
            path("social-links/google/start"),
            Fixture.json(
                200,
                mapOf(
                    "data" to
                        mapOf("authorization_url" to "https://accounts.example.test/authorize?x=1")
                ),
            ),
        )

        val address = test.client.socialLinkUrl("google", "com.example.app:/sso", "a password")
        val sent =
            body(test.transport.requests(path("social-links/google/start")).last()) as Map<*, *>
        val kept = String(test.stateStore.value ?: ByteArray(0))

        assertNull(queryOf(address)["code_challenge"])
        assertFalse(sent.containsKey("code_challenge"))
        assertFalse(kept.contains("code_verifier"))
    }

    // Stand-ins

    private fun path(route: String): String = "/v1/identity/auth/$route"

    private fun body(request: HttpRequest): Any? =
        Json.parse(String(request.body ?: ByteArray(0), Charsets.UTF_8))

    private fun signedIn(device: String? = null, expiresAt: String? = null): HttpResponse {
        val data =
            linkedMapOf<String, Any?>(
                "requires_mfa_challenge" to false,
                "expires_in" to 900,
                "identity" to IDENTITY,
                "access_token" to Fixture.accessToken("a1"),
                "token_type" to "Bearer",
                "refresh_token" to "refresh-1",
            )

        if (device != null) {
            data["trusted_device_token"] = device
            data["trusted_device_expires_at"] = expiresAt
        }

        return Fixture.json(200, mapOf("data" to data))
    }

    private fun passkeyOptions(): HttpResponse =
        Fixture.json(
            200,
            mapOf(
                "data" to
                    mapOf(
                        "passkey_token" to "passkey-1",
                        "options" to
                            mapOf(
                                "rpId" to "example.test",
                                "challenge" to Base64Url.encode("challenge".toByteArray()),
                                "allowCredentials" to emptyList<Any?>(),
                                "timeout" to 60000,
                                "userVerification" to "required",
                                "hints" to listOf("client-device"),
                            ),
                    )
            ),
        )

    private companion object {
        val IDENTITY =
            mapOf(
                "id" to "person-1",
                "email" to "person@example.test",
                "first_name" to "Ada",
                "last_name" to "Lovelace",
            )
        val ASSERTION: String =
            JSONObject(
                    mapOf(
                        "id" to "Y3JlZA",
                        "rawId" to "Y3JlZA",
                        "type" to "public-key",
                        "response" to
                            mapOf(
                                "clientDataJSON" to "ZGF0YQ",
                                "authenticatorData" to "YXV0aA",
                                "signature" to "c2ln",
                            ),
                        "clientExtensionResults" to emptyMap<String, Any?>(),
                    )
                )
                .toString()
    }
}

/** An authenticator the test answers, recording what it was handed. */
private class ScriptedPasskeys : PasskeyAuthenticator {
    val requests = ArrayList<String>()
    var assertion: String? = null
    var refusal: PasskeyRefusal.Reason? = null

    override suspend fun assert(requestJson: String): String {
        requests += requestJson
        refusal?.let { throw PasskeyRefusal(it) }

        return assertion ?: throw PasskeyRefusal(PasskeyRefusal.Reason.NO_CREDENTIAL)
    }

    override suspend fun register(requestJson: String): String =
        throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)
}

/** A Direct API client over the stand-ins, with its clock and what it reported ending. */
private class DirectTestClient(scope: TestScope) {
    var now: Long = Fixture.START
    val transport = ScriptedTransport()
    val store = SharedTokenStore()
    val stateStore = SharedTokenStore()
    val passkeys = ScriptedPasskeys()
    val ended = ArrayList<CanopyError>()
    val client =
        CanopyDirectClient(
            DirectConfiguration("https://auth.example.test", "pk_test"),
            store,
            stateStore,
            transport,
            ScriptedSheet(),
            passkeys,
            object : SessionClock {
                override fun now(): Long = now

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            { ended += it },
        )

    /** Sign out, Canopy accepting it. */
    suspend fun signOut() {
        transport.script("/v1/identity/auth/logout", HttpResponse(200))
        client.signOut()
    }

    /** Keep `token` as the remembered device, as an earlier sign-in would have. */
    fun remember(token: String) {
        stateStore.value =
            JSONObject().put(DirectState.DEVICE_TOKEN, token).toString().toByteArray()
    }

    /** The `state` of every return the store keeps. */
    fun keptStates(): Set<String?> =
        stateStore.value
            ?.let { JSONObject(String(it)).optJSONObject("pending")?.keys()?.asSequence()?.toSet() }
            .orEmpty()

    /** Come back from a start with `state`, signed in, and return the verifier it sent. */
    suspend fun finish(state: String): String {
        val route = "/v1/identity/auth/sso/authenticate"
        val before = transport.requests(route).size

        transport.script(route, signedInAnswer())

        val result = client.start("com.example.app:/sso?state=$state&sso_token=sso-1")

        assertTrue("the return gave $result", result is DirectSignInResult.Step)

        val requests = transport.requests(route)

        assertEquals(before + 1, requests.size)

        val sent = JSONObject(String(requests.last().body ?: ByteArray(0)))

        return sent.optString("code_verifier", "")
    }

    private fun signedInAnswer(): HttpResponse =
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
                        "access_token" to Fixture.accessToken("a1"),
                        "token_type" to "Bearer",
                        "refresh_token" to "refresh-1",
                    )
            ),
        )

    /** The remembered device the store keeps, or `null`. */
    fun keptDevice(): String? =
        stateStore.value?.let { JSONObject(String(it)).opt(DirectState.DEVICE_TOKEN) as? String }
}
