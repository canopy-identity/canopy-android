@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyDirectClient
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectSignInResult
import com.canopyio.EmbeddedForm
import com.canopyio.MfaCodeFactor
import com.canopyio.SessionSnapshot
import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.support.DirectReplayWorld
import com.canopyio.support.Json
import com.canopyio.support.REPLAY_START_SECONDS
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.get
import com.canopyio.support.has
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The Direct API conformance cases played through the account form: every case whose calls are the
 * account form's or the app's own, with at least one of the form's, and whose capabilities
 * `CanopyDirectClient` has, is either played here or listed with why it cannot be. The form's calls
 * are made through its screens, against a real client over `DirectReplayWorld`: it must send
 * exactly the recorded requests and land where the answer leads.
 */
@RunWith(Parameterized::class)
class AccountReplayTest(private val name: String) {
    @Test
    fun replay() {
        val reason = NOT_PLAYABLE[name]

        assumeTrue("$name is not played: $reason", reason == null)

        val testCase =
            Json.parse(FormFixtures.cases.first { it.getString("name") == name }.toString())
        val problems = ArrayList<String>()

        runTest { AccountReplay(testCase, this, problems).run() }
        assertEquals("$name:\n${problems.joinToString("\n")}", emptyList<String>(), problems)
    }

    companion object {
        /** The calls the account form makes through its screens, by the case format's names. */
        val ACCOUNT_CALLS = setOf("get_text", "revoke_all_sessions", "revoke_all_trusted_devices")

        /** The calls an app makes on the client itself, beside the form. */
        val APP_CALLS =
            setOf(
                "get_config",
                "get_text",
                "start",
                "refresh",
                "get_access_token",
                "sign_out",
                "sign_in_with_password",
                "verify_mfa_code",
                "request_email_code",
                "sign_in_with_email_code",
            )

        /** What `CanopyDirectClient` can do, as the SDK's own replay says. */
        val CAPABILITIES = FormReplayTest.CAPABILITIES

        /** The cases the account form cannot play, by name, with why. */
        val NOT_PLAYABLE =
            mapOf(
                "mfa-remember-device-kept-native" to
                    "it reopens the app partway (a reload), which this driver does not play",
                "revoke-all-sessions-native" to
                    "it reopens the app partway (a reload), which this driver does not play",
            )

        /** Whether `call` is one the account form makes: its words, or a sign-out or revoke. */
        fun isAccountCall(call: Any?): Boolean {
            val name = call["name"] as? String ?: return false

            if (name == "get_text") {
                return call["args"]["form"] == EmbeddedForm.ACCOUNT.rawValue
            }

            return name in ACCOUNT_CALLS
        }

        /** Every case the account form's calls cover and the client's capabilities reach. */
        val covered: List<String>
            get() =
                FormFixtures.cases.mapNotNull { case ->
                    val requires = case.optJSONArray("requires")
                    val required =
                        (0 until (requires?.length() ?: 0)).map { requires!!.getString(it) }
                    val steps = case.getJSONArray("steps")
                    val calls =
                        (0 until steps.length())
                            .map { steps.getJSONObject(it) }
                            .filter { !it.has("advance_clock_seconds") && !it.has("reload") }
                            .map { Json.parse(it.optJSONObject("call")?.toString() ?: "{}") }
                    val form = calls.filter { isAccountCall(it) }

                    if (
                        CAPABILITIES.containsAll(required) &&
                            form.isNotEmpty() &&
                            calls.all { isAccountCall(it) || it["name"] in APP_CALLS }
                    ) {
                        case.getString("name")
                    } else {
                        null
                    }
                }

        @JvmStatic @Parameterized.Parameters(name = "{0}") fun names(): List<String> = covered
    }
}

/** Every case the account form's calls cover is played or explained, and some are played. */
class AccountReplayCoverageTest {
    @Test
    fun everyCoveredCaseIsPlayedOrExplained() {
        val covered = AccountReplayTest.covered
        val played = covered - AccountReplayTest.NOT_PLAYABLE.keys

        assertTrue(
            "listed but not covered: ${AccountReplayTest.NOT_PLAYABLE.keys - covered.toSet()}",
            covered.containsAll(AccountReplayTest.NOT_PLAYABLE.keys),
        )
        assertTrue(
            "played: $played",
            played.containsAll(
                listOf(
                    "config-reads-account",
                    "mfa-remember-device-revoked-native",
                    "mfa-remember-device-revoke-refused-native",
                )
            ),
        )
    }
}

/**
 * The thin layer between the account form and a real `CanopyDirectClient`. The form's own calls in
 * a case, its words when the step reads them and the sign-outs and revokes, go through to the
 * client, as do the session's state and the proof it drops; the reads the form makes around them,
 * which a case does not record, are answered from the samples.
 */
private class ReplayAccountCalls(
    private val client: CanopyDirectClient,
    private val samples: FakeAccountCalls = FakeAccountCalls(),
) : AccountCalls by samples {
    /** The step's call is the form's words, read through the client. */
    var textThrough = false

    /** The language the case names, and the ones the form named. */
    var language: String? = null
    val languages = mutableListOf<String?>()

    /** What the step's own call settled on. */
    var settled: Result<Any?>? = null

    private suspend fun <T> made(body: suspend () -> T): T {
        val result = runCatching { body() }

        settled = result

        return result.getOrThrow()
    }

    override suspend fun getConfig(): DirectAuthConfig = AccountFixtures.config()

    override suspend fun getText(language: String?, form: EmbeddedForm?): DirectAuthText {
        if (!textThrough) {
            return AccountFixtures.standInText
        }

        languages += language

        return made { client.getText(this.language, form) }
    }

    override suspend fun getSnapshot(): SessionSnapshot = client.getSnapshot()

    override suspend fun start(url: String?): DirectSignInResult = client.start(url)

    override fun changes(): Flow<Unit> = client.changes()

    override suspend fun clearStepUp() {
        client.clearStepUp()
    }

    override suspend fun revokeAllSessions() {
        made { client.revokeAllSessions() }
    }

    override suspend fun revokeAllTrustedDevices() {
        made { client.revokeAllTrustedDevices() }
    }
}

/**
 * Plays one case: the app's calls straight on the client, and each of the account form's calls by
 * opening the form and pressing through to it, as a person would.
 */
private class AccountReplay(
    private val testCase: Any?,
    private val scope: TestScope,
    private val problems: MutableList<String>,
) {
    private var clockSeconds: Double = REPLAY_START_SECONDS.toDouble()
    private val world = DirectReplayWorld(testCase) { clockSeconds }
    private val client = makeClient()

    private fun makeClient(): CanopyDirectClient {
        val config = testCase["client"]

        return CanopyDirectClient(
            DirectConfiguration(
                config["base_url"] as? String ?: "",
                config["publishable_key"] as? String ?: "",
            ),
            SharedTokenStore(),
            SharedTokenStore(),
            world,
            world,
            world,
            object : SessionClock {
                override fun now(): Long = Math.round(clockSeconds * 1000)

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            {},
        )
    }

    suspend fun run() {
        (testCase["steps"] as? List<*>).orEmpty().forEachIndexed { index, step ->
            val seconds = step["advance_clock_seconds"] as? Number

            if (seconds != null) {
                clockSeconds += seconds.toDouble()
            } else {
                play(step, "step $index")
            }
        }
    }

    private suspend fun play(step: Any?, label: String) {
        val call = world.resolve(step["call"])
        val name = call["name"] as? String ?: "?"
        val args = call["args"] ?: emptyMap<String, Any?>()
        val place = "$label $name"

        world.expect(step["exchanges"] as? List<*> ?: emptyList<Any?>())

        if (AccountReplayTest.isAccountCall(call)) {
            person(name, args, step["expect"] ?: emptyMap<String, Any?>(), place)
        } else {
            appCall(name, args, place)
            scope.advanceUntilIdle()
        }

        (world.unmadeExchanges() + world.takeProblems()).forEach {
            problems += "$place requests: $it"
        }
    }

    /** A call the app makes beside the form, straight on the client. */
    private suspend fun appCall(name: String, args: Any?, place: String) {
        runCatching {
            when (name) {
                "get_config" -> client.getConfig()
                "get_text" ->
                    client.getText(
                        args["language"] as? String,
                        (args["form"] as? String)?.let { EmbeddedForm(it) },
                    )
                "start" -> client.start(args["url"] as? String)
                "refresh" -> client.refresh()
                "get_access_token" -> client.getAccessToken()
                "sign_out" -> client.signOut()
                "sign_in_with_password" ->
                    client.signInWithPassword(
                        args["email"] as String,
                        args["password"] as String,
                        args["captcha_token"] as? String,
                        args["organization"] as? String,
                    )
                "verify_mfa_code" ->
                    client.verifyMfaCode(
                        args["challenge_token"] as String,
                        MfaCodeFactor.entries.first { it.rawValue == args["factor"] },
                        args["code"] as String,
                        args["remember_device"] as? Boolean,
                    )
                "request_email_code" ->
                    client.requestEmailCode(
                        args["email"] as String,
                        args["captcha_token"] as? String,
                        args["language"] as? String,
                    )
                "sign_in_with_email_code" ->
                    client.signInWithEmailCode(
                        args["email"] as String,
                        args["code"] as String,
                        args["organization"] as? String,
                    )
                else -> problems += "$place: no app call $name"
            }
        }
    }

    /** Opens the form and presses through to the step's call, then checks where it landed. */
    private suspend fun person(name: String, args: Any?, expect: Any?, place: String) {
        val calls = ReplayAccountCalls(client)
        val outcomes = mutableListOf<CanopyAccountOutcome>()
        val model =
            AccountModel(
                scope = scope,
                calls = calls,
                platform = FormPlatform(passkeys = true, webAuthn = true),
                deviceLanguages = listOf("en"),
                onOutcome = { outcomes += it },
            )

        calls.textThrough = name == "get_text"
        calls.language = args["language"] as? String
        model.load()
        scope.advanceUntilIdle()

        when (name) {
            "get_text" -> Unit
            "revoke_all_trusted_devices" -> {
                model.run(FormAction.OpenChange(AccountChange.StopTrustingDevices))
                model.run(FormAction.ConfirmChange)
            }
            "revoke_all_sessions" -> {
                model.run(FormAction.OpenChange(AccountChange.SignOutEverywhere))
                model.fields = model.fields.copy(includeThisDevice = true)
                model.run(FormAction.ConfirmChange)
            }
        }

        scope.advanceUntilIdle()

        calls.languages
            .filter { it != model.language }
            .forEach { problems += "$place: named the language $it, showing ${model.language}" }
        checkSettled(calls.settled, expect, place)
        checkLanding(name, model, outcomes, expect, place)
    }

    /** The step's call settled as the case recorded: its answer, or its refusal's code. */
    private fun checkSettled(settled: Result<Any?>?, expect: Any?, place: String) {
        if (settled == null) {
            problems += "$place: the form made no call"

            return
        }

        if (expect.has("error")) {
            val code = (settled.exceptionOrNull() as? CanopyError)?.code
            val expected = expect["error"]["code"] as? String

            if (settled.isSuccess || (expected != null && code != expected)) {
                problems +=
                    "$place: settled on ${settled.getOrNull() ?: code}, expected the refusal $expected"
            }
        } else if (settled.isFailure) {
            problems += "$place: refused with ${settled.exceptionOrNull()}, expected an answer"
        }
    }

    /**
     * The form landed where the answer leads: signed out everywhere, or the session over, with the
     * outcome told once; any other refusal said in an alert; anything else on its screen.
     */
    private fun checkLanding(
        name: String,
        model: AccountModel,
        outcomes: List<CanopyAccountOutcome>,
        expect: Any?,
        place: String,
    ) {
        val page = model.state?.page
        val code = expect["error"]["code"] as? String
        val ended =
            code != null && SessionOver.ends(CanopyError.Refused(code, null, null, null, null))
        val landed =
            when {
                ended ->
                    page == AccountPage.Ended &&
                        outcomes == listOf(CanopyAccountOutcome.SESSION_ENDED)
                expect.has("error") ->
                    if (name == "get_text") {
                        model.phase is AccountModel.Phase.Failed
                    } else {
                        model.state?.alert?.tone == FormMessage.Tone.ERROR && outcomes.isEmpty()
                    }
                name == "revoke_all_sessions" ->
                    page == AccountPage.SignedOut &&
                        outcomes == listOf(CanopyAccountOutcome.SIGNED_OUT_EVERYWHERE)
                name == "revoke_all_trusted_devices" ->
                    page is AccountPage.Security &&
                        model.state?.alert ==
                            FormMessage(
                                FormMessage.Tone.SUCCESS,
                                AccountFixtures.said(AccountWordingKey.NOTICE_DEVICES_REVOKED),
                            ) &&
                        outcomes.isEmpty()
                else ->
                    model.phase == AccountModel.Phase.Ready &&
                        page is AccountPage.Security &&
                        model.words?.text?.texts?.isNotEmpty() == true
            }

        if (!landed) {
            problems += "$place: landed on $page (${model.state?.alert}), outcomes $outcomes"
        }
    }
}
