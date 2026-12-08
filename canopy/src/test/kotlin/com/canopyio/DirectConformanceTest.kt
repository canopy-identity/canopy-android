@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.DirectState
import com.canopyio.directlogin.IsoTime
import com.canopyio.session.StoredRefreshToken
import com.canopyio.support.DirectReplayWorld
import com.canopyio.support.FormEncoding
import com.canopyio.support.Json
import com.canopyio.support.REPLAY_START_SECONDS
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.canonical
import com.canopyio.support.get
import com.canopyio.support.has
import com.canopyio.support.originAndPath
import com.canopyio.support.queryOf
import com.canopyio.support.stringList
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The Direct API conformance cases Canopy publishes at
 * `https://canopy-io.com/conformance/direct.json`: what a client signing a person in through the
 * Direct API must send for each call and what it must do with each answer, recorded from the API's
 * own end-to-end run.
 *
 * `src/test/resources/direct-conformance.json` is generated, never edited by hand: `./gradlew
 * :tools:generate` writes it, and `./gradlew :tools:generate --args=--check` fails when it is
 * stale.
 */
class DirectConformanceTest {
    /** A replayer refuses a version of the format it does not know. */
    @Test
    fun bundleIsVersionOne() {
        assertEquals(DirectConformance.FORMAT_VERSION.toLong(), DirectConformance.bundle["version"])
    }

    /** A case is reported by its name, so two cases sharing one would make a failure ambiguous. */
    @Test
    fun everyCaseHasAUniqueName() {
        val names = DirectConformance.caseNames

        assertFalse(names.isEmpty())
        assertEquals(names.size, names.toSet().size)
    }

    /** A new capability means a case this replay cannot tell whether to run. */
    @Test
    fun everyCaseRequiresOnlyCapabilitiesThisReplayKnows() {
        val unknown =
            DirectConformance.cases.flatMap { testCase ->
                DirectConformance.requires(testCase)
                    .filter { it !in DirectConformance.KNOWN_CAPABILITIES }
                    .map { "${testCase["name"]}: $it" }
            }

        assertEquals(emptyList<String>(), unknown)
    }

    /** Every case is replayed or skipped for a capability the client lacks, never dropped. */
    @Test
    fun everyCaseIsReplayedOrSkipped() {
        val skipped = DirectConformance.cases.filter { DirectConformance.lacking(it).isNotEmpty() }
        val replayed = DirectConformance.cases.filter { DirectConformance.lacking(it).isEmpty() }

        assertEquals(DirectConformance.cases.size, skipped.size + replayed.size)
        assertTrue(replayed.isNotEmpty())
    }
}

/**
 * Every case the client's capabilities reach, replayed through the real [CanopyDirectClient] with
 * these stand-ins and no per-case handling: a transport that checks each request against the case
 * and answers it with the recorded response, a clock the case moves, and in-memory durable storage
 * that outlives a reload. A case that requires a capability the client lacks is reported as
 * skipped, naming it. The format is specified in Canopy's repository
 * (`apps/canopy-api/src/auth/conformance/types.ts`).
 */
@RunWith(Parameterized::class)
class DirectConformanceReplayTest(private val name: String) {
    @Test
    fun replay() {
        val testCase = DirectConformance.cases.first { it["name"] == name }
        val unknown =
            DirectConformance.requires(testCase).filter {
                it !in DirectConformance.KNOWN_CAPABILITIES
            }

        assertEquals(
            "$name requires a capability this replay does not know",
            emptyList<String>(),
            unknown,
        )

        val lacking = DirectConformance.lacking(testCase)

        assumeTrue(
            "$name is not replayed: CanopyDirectClient lacks ${lacking.joinToString()}",
            lacking.isEmpty(),
        )

        val problems = ArrayList<String>()

        runTest { DirectReplay(testCase, this, problems).run() }

        assertEquals("$name:\n${problems.joinToString("\n")}", emptyList<String>(), problems)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun names(): List<String> = DirectConformance.caseNames
    }
}

/** The bundle, and which cases this replay runs. */
internal object DirectConformance {
    /** The format version this replay understands. */
    const val FORMAT_VERSION = 1

    /** Every capability the format names, as this replay knows them. */
    val KNOWN_CAPABILITIES =
        setOf("cookie_session", "body_refresh_token", "passkey", "native_form", "web_form")

    /**
     * What `CanopyDirectClient` can do: it is an installed app with a native publishable key,
     * keeping the refresh token in its own storage, and it draws the form with the platform's own
     * views from the look as values, and it runs WebAuthn ceremonies through the platform's
     * authenticator. It keeps no cookie jar and styles no web page.
     */
    val CAPABILITIES = setOf("body_refresh_token", "native_form", "passkey")

    val bundle: Any? by lazy {
        val stream = javaClass.classLoader?.getResourceAsStream("direct-conformance.json")

        assertNotNull("direct-conformance.json is not on the test classpath", stream)

        Json.parse(stream!!.bufferedReader().use { it.readText() })
    }

    val cases: List<Any?>
        get() = bundle["cases"] as? List<*> ?: emptyList<Any?>()

    val caseNames: List<String>
        get() = cases.mapNotNull { it["name"] as? String }

    fun requires(testCase: Any?): List<String> = testCase["requires"].stringList() ?: emptyList()

    fun lacking(testCase: Any?): List<String> = requires(testCase).filter { it !in CAPABILITIES }
}

/**
 * What a call did: returned (`null` for no result), or failed with an error as the cases write one.
 */
private sealed class DirectSettled {
    data class Value(val result: Any?) : DirectSettled()

    data class Failed(val error: Any?) : DirectSettled()
}

/**
 * One case's replay: the stand-ins, and the client, made again at each reload over the same
 * transport, clock and durable storage.
 */
private class DirectReplay(
    private val testCase: Any?,
    private val scope: TestScope,
    private val problems: MutableList<String>,
) {
    private var clockSeconds: Double = REPLAY_START_SECONDS.toDouble()
    private val ended = ArrayList<CanopyError>()
    private val store = SharedTokenStore()
    private val stateStore = SharedTokenStore()
    private val world = DirectReplayWorld(testCase) { clockSeconds }
    private var client = makeClient()

    /** A client as the application makes one at launch, over the replay's stand-ins. */
    private fun makeClient(): CanopyDirectClient {
        val config = testCase["client"]

        return CanopyDirectClient(
            DirectConfiguration(
                config["base_url"] as? String ?: "",
                config["publishable_key"] as? String ?: "",
            ),
            store,
            stateStore,
            world,
            world,
            world,
            object : SessionClock {
                override fun now(): Long = Math.round(clockSeconds * 1000)

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            { ended += it },
        )
    }

    suspend fun run() {
        (testCase["steps"] as? List<*>).orEmpty().forEachIndexed { index, step ->
            runStep(step, "step $index")
        }
    }

    private suspend fun runStep(step: Any?, label: String) {
        val seconds = step["advance_clock_seconds"] as? Number

        if (seconds != null) {
            clockSeconds += seconds.toDouble()

            return
        }

        if (step.has("reload")) {
            client = makeClient()

            return
        }

        val call = world.resolve(step["call"])
        val name = call["name"] as? String ?: "?"
        val place = "$label $name"
        val endedFrom = ended.size
        val expect = step["expect"] ?: emptyMap<String, Any?>()

        world.expect(step["exchanges"] as? List<*> ?: emptyList<Any?>())

        val (settled, navigated) = run(call)

        check(settled, expect, place)
        checkNavigation(navigated, expect["navigate"], place)
        checkSession(expect["session"], place)

        val expectedEnded = expect["session_ended"] as? List<*> ?: emptyList<Any?>()
        val reported =
            ended.drop(endedFrom).mapIndexed { index, error ->
                asExpected(
                    errorJson(error),
                    expectedEnded.getOrNull(index) ?: emptyMap<String, Any?>(),
                )
            }

        expectEqual("$place session ended", reported, canonical(expectedEnded))
        expectEqual(
            "$place requests",
            world.unmadeExchanges() + world.takeProblems(),
            emptyList<String>(),
        )
    }

    // Calls

    /** Make `call`, returning what it settled on and the address it sent the person to. */
    private suspend fun run(call: Any?): Pair<DirectSettled, String?> {
        val client = client
        val args = call["args"] ?: emptyMap<String, Any?>()
        val text = { key: String -> args[key] as? String }
        val required = { key: String -> args[key] as? String ?: "" }
        val remember = args["remember_device"] as? Boolean
        var navigated: String? = null

        val settled = settle {
            when (call["name"]) {
                "sign_in_with_password" ->
                    stepJson(
                        client.signInWithPassword(
                            required("email"),
                            required("password"),
                            text("captcha_token"),
                            text("organization"),
                        )
                    )
                "sign_in_with_sso_recovery_code" ->
                    stepJson(client.signInWithSsoRecoveryCode(required("email"), required("code")))
                "sign_in_with_email_code" ->
                    stepJson(
                        client.signInWithEmailCode(
                            required("email"),
                            required("code"),
                            text("organization"),
                        )
                    )
                "request_email_code" -> {
                    client.requestEmailCode(
                        required("email"),
                        text("captcha_token"),
                        text("language"),
                    )
                    null
                }
                "sign_up" ->
                    stepJson(
                        client.signUp(
                            required("email"),
                            required("password"),
                            text("first_name"),
                            text("last_name"),
                            answers(args["profile"]),
                            text("captcha_token"),
                            text("language"),
                        )
                    )
                "verify_mfa_code" -> {
                    val factor = MfaCodeFactor.entries.firstOrNull { it.rawValue == args["factor"] }

                    if (factor == null) {
                        "the replay does not know the factor ${args["factor"]}"
                    } else {
                        stepJson(
                            client.verifyMfaCode(
                                required("challenge_token"),
                                factor,
                                required("code"),
                                remember,
                            )
                        )
                    }
                }
                "verify_mfa_webauthn" ->
                    stepJson(client.verifyMfaWebAuthn(required("challenge_token"), remember))
                "enroll_webauthn" ->
                    stepJson(client.enrollWebAuthn(required("enrollment_token"), text("label")))
                "sign_in_with_passkey" -> stepJson(client.signInWithPasskey(text("organization")))
                "send_mfa_email_code" -> {
                    client.sendMfaEmailCode(required("challenge_token"), text("language"))
                    null
                }
                "enroll_totp" ->
                    stepJson(
                        client.enrollTotp(
                            required("enrollment_token"),
                            required("code"),
                            text("label"),
                        )
                    )
                "complete_profile" ->
                    stepJson(
                        client.completeProfile(
                            required("completion_token"),
                            text("first_name"),
                            text("last_name"),
                            answers(args["profile"]),
                        )
                    )
                "verify_email" -> {
                    client.verifyEmail(required("token"))
                    null
                }
                "verify_email_code" -> {
                    client.verifyEmailCode(required("email"), required("code"))
                    null
                }
                "resend_verification_email" -> {
                    client.resendVerificationEmail(required("email"), text("language"))
                    null
                }
                "resend_verification_link" -> {
                    client.resendVerificationLink(required("token"), text("language"))
                    null
                }
                "request_password_reset" -> {
                    client.requestPasswordReset(required("email"), text("language"))
                    null
                }
                "request_password_reset_code" -> {
                    client.requestPasswordResetCode(required("email"), text("language"))
                    null
                }
                "reset_password" -> {
                    client.resetPassword(required("token"), required("password"))
                    null
                }
                "reset_password_with_code" -> {
                    client.resetPasswordWithCode(
                        required("email"),
                        required("code"),
                        required("password"),
                    )
                    null
                }
                "refresh" -> {
                    client.refresh()
                    null
                }
                "get_access_token" -> client.getAccessToken()
                "start" -> resultJson(client.start(returnAddress(args)))
                "sign_out" -> {
                    client.signOut()
                    null
                }
                "switch_organization" ->
                    stepJson(client.switchOrganization(required("organization_id")))
                "revoke_all_sessions" -> {
                    client.revokeAllSessions()
                    null
                }
                "revoke_all_trusted_devices" -> {
                    client.revokeAllTrustedDevices()
                    null
                }
                "get_invitation" -> encoded(client.getInvitation(required("token")).toJson())
                "accept_invitation" ->
                    encoded(
                        client
                            .acceptInvitation(
                                required("token"),
                                text("first_name"),
                                text("last_name"),
                                answers(args["profile"]),
                                text("password"),
                                text("language"),
                            )
                            .toJson()
                    )
                "get_config" -> encoded(client.getConfig().toJson())
                "get_text" ->
                    encoded(
                        client
                            .getText(text("language"), text("form")?.let { EmbeddedForm(it) })
                            .toJson()
                    )
                "get_theme" -> encoded(client.getTheme().toJson())
                "resolve_sso" -> encoded(client.resolveSso(required("email")).toJson())
                "sign_in_with_sso" -> {
                    val type = SsoType.entries.firstOrNull { it.rawValue == args["type"] }

                    if (type == null) {
                        "the replay cannot read the type ${args["type"]}"
                    } else {
                        navigated =
                            client.ssoSignInUrl(
                                required("connection_id"),
                                type,
                                required("return_url"),
                                text("organization"),
                                text("language"),
                            )
                        null
                    }
                }
                else -> {
                    world.problems += "the replay does not know the call ${call["name"]}"
                    null
                }
            }
        }

        return settled to navigated
    }

    /** `start`'s address: `url` with `return_params` as its query, in the order given. */
    private fun returnAddress(args: Any?): String? {
        val url = args["url"] as? String ?: return null
        val pairs =
            (args["return_params"] as? Map<*, *>).orEmpty().map { (key, value) ->
                key.toString() to (value as? String ?: Json.write(value))
            }

        return if (pairs.isEmpty()) url else "$url?${FormEncoding.encode(pairs)}"
    }

    private suspend fun settle(body: suspend () -> Any?): DirectSettled =
        try {
            DirectSettled.Value(body())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            DirectSettled.Failed(errorJson(error))
        }

    // Checking

    private fun check(settled: DirectSettled, expect: Any?, place: String) {
        if (expect.has("error")) {
            val expectedError = canonical(expect["error"])

            when (settled) {
                is DirectSettled.Failed ->
                    expectEqual(place, asExpected(settled.error, expectedError), expectedError)
                is DirectSettled.Value ->
                    expectEqual(place, mapOf("result" to canonical(settled.result)), expectedError)
            }

            return
        }

        when (settled) {
            is DirectSettled.Failed ->
                expectEqual(
                    place,
                    mapOf("error" to settled.error),
                    mapOf("result" to canonical(expect["result"])),
                )
            is DirectSettled.Value -> {
                if (!expect.has("result")) {
                    return
                }

                val expected = withoutNulls(canonical(world.resolve(expect["result"])))

                expectEqual(
                    place,
                    narrow(withoutNulls(canonical(settled.result)), expected),
                    expected,
                )
            }
        }
    }

    private fun checkNavigation(navigated: String?, expected: Any?, place: String) {
        if (expected == null) {
            if (navigated != null) {
                problems += "$place: sent the person to $navigated, but the case navigates nowhere"
            }

            return
        }

        if (navigated == null) {
            problems += "$place: sent the person nowhere, but the case navigates"

            return
        }

        val base = testCase["client"]["base_url"] as? String ?: ""
        val query = queryOf(navigated)

        expectEqual(
            "$place navigate",
            originAndPath(navigated),
            base + (expected["path"] as? String ?: ""),
        )
        world.matchQuery(query, expected["query"], "$place navigate query")

        for (name in query.keys.sorted()) {
            if (!expected["query"].has(name)) {
                problems +=
                    "$place navigate query.$name: sent, but the case names no such parameter"
            }
        }
    }

    /**
     * The remembered device the state store keeps, as the client would send it: `null` when none is
     * kept, or the clock has reached its expiry.
     */
    private fun rememberedDevice(): String? {
        val data = stateStore.value ?: return null
        val json = JSONObject(String(data, Charsets.UTF_8))
        val token = json.opt(DirectState.DEVICE_TOKEN) as? String ?: return null
        val expiresAt =
            (json.opt(DirectState.DEVICE_EXPIRES_AT) as? String)?.let { IsoTime.parse(it) }

        if (expiresAt != null && Math.round(clockSeconds * 1000) >= expiresAt) {
            return null
        }

        return token
    }

    private suspend fun checkSession(expected: Any?, place: String) {
        val members = expected as? Map<*, *> ?: return
        val actual = LinkedHashMap<String, Any?>()
        val wanted = LinkedHashMap<String, Any?>()

        for ((key, value) in members) {
            val name = key.toString()

            actual[name] =
                when (name) {
                    "status" -> if (client.isSignedIn()) "signed_in" else "signed_out"
                    "identity" -> client.getIdentity()?.let { identityJson(it) }
                    "access_token" -> client.session.confined { tokens?.accessToken }
                    "refresh_token" ->
                        store.value?.let { StoredRefreshToken.decode(it)?.refreshToken }
                    "trusted_device_token" -> rememberedDevice()
                    else -> "not reported"
                }
            wanted[name] = canonical(world.resolve(value))
        }

        expectEqual("$place session", canonical(actual), wanted)
    }

    private fun expectEqual(place: String, actual: Any?, expected: Any?) {
        if (actual != expected) {
            problems += "$place: got ${Json.write(actual)}, expected ${Json.write(expected)}"
        }
    }
}

// The client's answers as the cases write them

private fun identityJson(identity: DirectIdentity): Any? = encoded(identity.toJson())

/** A sign-in step as the format's `SignInState`. */
private fun stepJson(step: SignInStep): Any? =
    when (step) {
        is SignInStep.SignedIn ->
            mapOf(
                "status" to "signed_in",
                "identity" to identityJson(step.identity),
                "mfa_enrollment_pending" to
                    step.mfaEnrollmentPending?.let { mapOf("grace_expires_at" to it) },
                "recovery_codes" to step.recoveryCodes,
                "device_remembered" to step.deviceRemembered,
            )
        is SignInStep.MfaRequired ->
            mapOf(
                "status" to "mfa_required",
                "challenge_token" to step.challengeToken,
                "factors" to step.factors,
                "expires_at" to step.expiresAt,
                "identity" to identityJson(step.identity),
            )
        is SignInStep.MfaEnrollmentRequired ->
            mapOf(
                "status" to "mfa_enrollment_required",
                "enrollment_token" to step.enrollmentToken,
                "factors" to step.factors,
                "totp" to step.totp?.let { encoded(it.toJson()) },
                "identity" to identityJson(step.identity),
            )
        is SignInStep.ProfileCompletionRequired ->
            mapOf(
                "status" to "profile_completion_required",
                "completion_token" to step.completionToken,
                "fields" to step.fields.map { encoded(it.toJson()) },
                "expires_at" to step.expiresAt,
                "identity" to identityJson(step.identity),
                "recovery_codes" to step.recoveryCodes,
            )
        is SignInStep.VerifyEmail -> mapOf("status" to "verify_email", "email" to step.email)
    }

/** `start`'s result as the format's `SignInState`. */
private fun resultJson(result: DirectSignInResult): Any? =
    when (result) {
        is DirectSignInResult.Step -> stepJson(result.step)
        DirectSignInResult.SignedOut -> mapOf("status" to "signed_out")
        is DirectSignInResult.Linked ->
            mapOf("status" to "linked", "account" to encoded(result.account.toJson()))
        is DirectSignInResult.Error ->
            mapOf("status" to "error", "error" to errorJson(result.error))
    }

/** A typed answer written again, as the API sent it. */
private fun encoded(json: JSONObject): Any? = Json.normalize(json)

/** The answers a case gives to sign-up fields. */
private fun answers(value: Any?): Map<String, SignupAnswer>? {
    val members = value as? Map<*, *> ?: return null

    return members.entries
        .mapNotNull { (key, answer) ->
            when (answer) {
                is String -> key.toString() to SignupAnswer.Text(answer)
                is Boolean -> key.toString() to SignupAnswer.Flag(answer)
                is Number -> key.toString() to SignupAnswer.Number(answer.toDouble())
                else -> null
            }
        }
        .toMap()
}

/** An object's members whose value is `null` dropped, at every depth. */
private fun withoutNulls(value: Any?): Any? =
    when (value) {
        is Map<*, *> ->
            value.entries
                .filter { it.value != null }
                .associate { it.key.toString() to withoutNulls(it.value) }
        is List<*> -> value.map { withoutNulls(it) }
        else -> value
    }

/**
 * An error as the cases write it: its kind, and what the client says of it. The client's own codes
 * name the kinds no answer gave.
 */
private fun errorJson(error: Throwable): Any? =
    when (error) {
        is CanopyError.Refused ->
            if (error.status == null && error.code in CLIENT_KINDS) {
                mapOf("kind" to if (error.code == "session_revoked") "revoked" else error.code)
            } else {
                val members = linkedMapOf<String, Any?>("kind" to "refused", "code" to error.code)

                error.status?.let { members["status"] = it.toLong() }
                error.retryAfterSeconds?.let { members["retry_after_seconds"] = canonical(it) }
                members
            }
        is CanopyError.Unreachable -> mapOf("kind" to "unreachable")
        else -> mapOf("kind" to "not a refusal: $error")
    }

private val CLIENT_KINDS =
    setOf("session_revoked", "state_mismatch", "passkey_cancelled", "passkey_failed")

/** Only the fields an expected error names are compared. */
private fun asExpected(actual: Any?, expected: Any?): Any? {
    val keys = (expected as? Map<*, *>)?.keys ?: return actual

    if (actual !is Map<*, *>) {
        return actual
    }

    return keys.associate { it.toString() to actual[it.toString()] }
}

/** A result, with every `error` inside it narrowed to what the case names. */
private fun narrow(actual: Any?, expected: Any?): Any? {
    if (actual !is Map<*, *> || expected !is Map<*, *>) {
        return actual
    }

    return actual.entries.associate { (key, value) ->
        if (key == "error" && expected.has("error")) {
            key.toString() to asExpected(value, expected["error"])
        } else {
            key.toString() to value
        }
    }
}
