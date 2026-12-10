@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.directlogin.PasskeyRefusal
import com.canopyio.support.Fixture
import com.canopyio.support.HttpRequest
import com.canopyio.support.Json
import com.canopyio.support.RandomSource
import com.canopyio.support.ScriptedSheet
import com.canopyio.support.ScriptedTransport
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.get
import com.canopyio.support.thrown
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The passkey calls the conformance cases do not reach: adding a key to the signed-in person's
 * account and proving them again with one, and how a refused ceremony reads.
 */
class DirectPasskeyTest {
    @Test
    fun aSecurityKeyIsAddedWithTheStepUpProofAndItsCredentialSentAsTheSystemGaveIt() = runTest {
        val world = PasskeyWorld.signedIn(this)

        world.stepUp()
        world.transport.script(path("mfa/webauthn/enroll/options"), data(CREATION))
        world.transport.script(path("mfa/webauthn/enroll/verify"), data(ENROLLED))

        val enrolled = world.client.addSecurityKey("YubiKey")
        val options = world.transport.requests(path("mfa/webauthn/enroll/options")).single()
        val verify = world.transport.requests(path("mfa/webauthn/enroll/verify")).single()
        val handed = Json.parse(world.passkeys.registrations.single())

        assertEquals("Bearer ${Fixture.accessToken("a1")}", options.headers["Authorization"])
        assertEquals("step-up-1", options.headers["x-mfa-step-up-token"])
        assertEquals(mapOf("use" to "second_factor"), body(options))
        // The options are handed over as the API sent them, less `hints`.
        assertEquals("-__-", handed["challenge"])
        assertEquals("cGVyc29uLTE", handed["user"]["id"])
        assertEquals("app.example.test", handed["rp"]["id"])
        assertFalse((handed as Map<*, *>).containsKey("hints"))
        assertEquals(
            mapOf(
                "enrollment_token" to "enrollment-2",
                "response" to Json.parse(REGISTRATION),
                "label" to "YubiKey",
            ),
            body(verify),
        )
        assertEquals("factor-1", enrolled.factor.id)
        assertNull(enrolled.recoveryCodes)
    }

    @Test
    fun aPasskeyToSignInWithIsAskedForAsSuch() = runTest {
        val world = PasskeyWorld.signedIn(this)

        world.transport.script(path("mfa/webauthn/enroll/options"), data(CREATION))
        world.transport.script(path("mfa/webauthn/enroll/verify"), data(ENROLLED))
        world.client.addSignInPasskey("Pixel")

        val options = world.transport.requests(path("mfa/webauthn/enroll/options")).single()

        assertEquals(mapOf("use" to "sign_in"), body(options))
    }

    @Test
    fun aPasskeyProvesThePersonAgainAndTheProofGoesWithTheNextCallsThatAsk() = runTest {
        val world = PasskeyWorld.signedIn(this)

        world.transport.script(
            path("mfa/step-up/webauthn/options"),
            data(
                mapOf(
                    "transit_token" to "transit-1",
                    "options" to
                        mapOf(
                            "rpId" to "app.example.test",
                            "challenge" to "AAEC",
                            "allowCredentials" to
                                listOf(mapOf("id" to "-_8", "type" to "public-key")),
                            "timeout" to 300_000,
                            "userVerification" to "preferred",
                        ),
                )
            ),
        )
        world.transport.script(
            path("mfa/step-up/webauthn/verify"),
            data(
                mapOf(
                    "step_up_token" to "step-up-2",
                    "expires_at" to "2027-01-15T08:05:00.000Z",
                )
            ),
        )

        val held = world.client.stepUpWithPasskey()
        val handed = Json.parse(world.passkeys.assertions.single())
        val verify = world.transport.requests(path("mfa/step-up/webauthn/verify")).single()

        assertEquals("2027-01-15T08:05:00.000Z", held.expiresAt)
        assertTrue(world.client.hasStepUp())
        assertEquals("AAEC", handed["challenge"])
        assertEquals("-_8", (handed["allowCredentials"] as List<*>).single()["id"])
        assertEquals("transit-1", body(verify)["transit_token"])
        assertEquals(
            mapOf(
                "clientDataJSON" to "AQI",
                "authenticatorData" to "BQY",
                "signature" to "Bwg",
                "userHandle" to "cGVyc29uLTE",
            ),
            body(verify)["response"]["response"],
        )

        // The proof goes with the next call that asks for one.
        world.transport.script(path("mfa/recovery-codes/regenerate"), data(RECOVERY_CODES))
        world.client.regenerateRecoveryCodes()

        val regenerate = world.transport.requests(path("mfa/recovery-codes/regenerate")).single()

        assertEquals("step-up-2", regenerate.headers["x-mfa-step-up-token"])
    }

    @Test
    fun aRefusedCeremonySendsNothingMoreAndNamesHowItWasRefused() = runTest {
        val cases =
            listOf(
                PasskeyRefusal.Reason.CANCELLED to "passkey_cancelled",
                PasskeyRefusal.Reason.NO_CREDENTIAL to "passkey_cancelled",
                PasskeyRefusal.Reason.NOT_SUPPORTED to "passkey_failed",
            )

        for ((refusal, code) in cases) {
            val world = PasskeyWorld.signedIn(this)

            world.passkeys.refusal = refusal
            world.transport.script(path("mfa/webauthn/enroll/options"), data(CREATION))

            val error = thrown<CanopyError> { world.client.addSecurityKey("YubiKey") }

            assertEquals(refusal.name, code, error.code)
            assertNull(refusal.name, error.status)
            assertTrue(world.transport.requests(path("mfa/webauthn/enroll/verify")).isEmpty())
            assertTrue(world.client.isSignedIn())
        }
    }

    private companion object {
        fun path(route: String): String = "/v1/identity/auth/$route"

        fun body(request: HttpRequest): Any? =
            Json.parse(String(request.body ?: ByteArray(0), Charsets.UTF_8))

        fun data(value: Any?) = Fixture.json(200, mapOf("data" to value))

        /**
         * Creation options whose challenge and user id need base64url's own characters and no
         * padding, with `hints` the client leaves out.
         */
        val CREATION =
            mapOf(
                "enrollment_token" to "enrollment-2",
                "options" to
                    mapOf(
                        "challenge" to "-__-",
                        "rp" to mapOf("name" to "Example", "id" to "app.example.test"),
                        "user" to
                            mapOf(
                                "id" to "cGVyc29uLTE",
                                "name" to "ada@example.test",
                                "displayName" to "Ada Lovelace",
                            ),
                        "pubKeyCredParams" to listOf(mapOf("alg" to -7, "type" to "public-key")),
                        "timeout" to 300_000,
                        "attestation" to "none",
                        "excludeCredentials" to emptyList<Any?>(),
                        "authenticatorSelection" to
                            mapOf(
                                "userVerification" to "preferred",
                                "residentKey" to "preferred",
                                "requireResidentKey" to false,
                            ),
                        "extensions" to mapOf("credProps" to true),
                        "hints" to emptyList<Any?>(),
                    ),
            )

        val ENROLLED =
            mapOf(
                "factor" to
                    mapOf(
                        "id" to "factor-1",
                        "type" to "webauthn",
                        "label" to "YubiKey",
                        "enrolled_at" to "2027-01-15T08:00:00.000Z",
                        "last_used_at" to null,
                        "webauthn_rp_id" to "app.example.test",
                        "second_factor" to true,
                    ),
                "recovery_codes" to null,
                "recovery_codes_generation" to null,
            )

        val RECOVERY_CODES =
            mapOf("recovery_codes" to listOf("code-1"), "recovery_codes_generation" to 2)

        /** The registration the system gives, as Credential Manager writes it. */
        val REGISTRATION =
            """{"id":"-_8","rawId":"-_8","response":{"clientDataJSON":"AQI",""" +
                """"attestationObject":"AwQ","transports":["usb"]},""" +
                """"authenticatorAttachment":"cross-platform","clientExtensionResults":{},""" +
                """"type":"public-key"}"""

        /** The assertion the system gives. */
        val ASSERTION =
            """{"id":"-_8","rawId":"-_8","response":{"clientDataJSON":"AQI",""" +
                """"authenticatorData":"BQY","signature":"Bwg","userHandle":"cGVyc29uLTE"},""" +
                """"authenticatorAttachment":"platform","clientExtensionResults":{},""" +
                """"type":"public-key"}"""
    }

    /** An authenticator that records what it was handed and gives back fixed JSON, or refuses. */
    private class RecordingPasskeys : PasskeyAuthenticator {
        val assertions = ArrayList<String>()
        val registrations = ArrayList<String>()
        var refusal: PasskeyRefusal.Reason? = null

        override suspend fun assert(requestJson: String): String {
            assertions += requestJson
            refusal?.let { throw PasskeyRefusal(it) }

            return ASSERTION
        }

        override suspend fun register(requestJson: String): String {
            registrations += requestJson
            refusal?.let { throw PasskeyRefusal(it) }

            return REGISTRATION
        }
    }

    /** A client signed in over the stand-ins. */
    private class PasskeyWorld(scope: TestScope) {
        val transport = ScriptedTransport()
        val passkeys = RecordingPasskeys()
        val client =
            CanopyDirectClient(
                DirectConfiguration("https://auth.example.test", "pk_test"),
                SharedTokenStore(),
                SharedTokenStore(),
                transport,
                ScriptedSheet(),
                passkeys,
                object : SessionClock {
                    override fun now(): Long = Fixture.START

                    override suspend fun batchWindow() = Unit
                },
                RandomSource.system,
                StandardTestDispatcher(scope.testScheduler),
                null,
            )

        /** Hold a step-up proof, as a password proves the person again. */
        suspend fun stepUp() {
            transport.script(
                path("mfa/step-up"),
                data(
                    mapOf(
                        "step_up_token" to "step-up-1",
                        "expires_at" to "2030-01-01T00:00:00.000Z",
                    )
                ),
            )
            client.stepUpWithPassword("secret")
        }

        companion object {
            suspend fun signedIn(scope: TestScope): PasskeyWorld {
                val world = PasskeyWorld(scope)

                world.transport.script(
                    path("login"),
                    data(
                        mapOf(
                            "requires_mfa_challenge" to false,
                            "expires_in" to 900,
                            "identity" to
                                mapOf(
                                    "id" to "person-1",
                                    "email" to "ada@example.test",
                                    "first_name" to "Ada",
                                    "last_name" to "Lovelace",
                                ),
                            "access_token" to Fixture.accessToken("a1"),
                            "token_type" to "Bearer",
                            "refresh_token" to "refresh-1",
                        )
                    ),
                )
                world.client.signInWithPassword("ada@example.test", "secret")

                return world
            }
        }
    }
}
