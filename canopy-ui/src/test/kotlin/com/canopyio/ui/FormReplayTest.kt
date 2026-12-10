@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.CanopyDirectClient
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmailVerificationLink
import com.canopyio.InvitationInfo
import com.canopyio.MfaCodeFactor
import com.canopyio.PasswordResetLink
import com.canopyio.SessionSnapshot
import com.canopyio.SignInStep
import com.canopyio.SignupAnswer
import com.canopyio.SsoRoute
import com.canopyio.SsoType
import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.support.DirectReplayWorld
import com.canopyio.support.FormEncoding
import com.canopyio.support.Json
import com.canopyio.support.REPLAY_START_SECONDS
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import com.canopyio.support.get
import com.canopyio.support.has
import java.net.URLEncoder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The Direct API conformance cases played through the form, as a person would: every case whose
 * calls are all ones the sign-in screen makes (or an app makes beside it), and whose capabilities
 * `CanopyDirectClient` has, is either played here or listed with why the form cannot play it. Each
 * step brings the form to the screen that makes the step's call, types the call's arguments into
 * its fields and presses its action, against a real client over `DirectReplayWorld`: it must send
 * exactly the recorded requests and land on the screen the answer leads to.
 */
@RunWith(Parameterized::class)
class FormReplayTest(private val name: String) {
    @Test
    fun replay() {
        val reason = NOT_PLAYABLE[name]

        assumeTrue("$name is not played: $reason", reason == null)

        val testCase =
            Json.parse(FormFixtures.cases.first { it.getString("name") == name }.toString())
        val problems = ArrayList<String>()

        runTest {
            FormReplay(testCase, this, problems, PARTLY_PLAYABLE[name]?.first.orEmpty()).run()
        }
        assertEquals("$name:\n${problems.joinToString("\n")}", emptyList<String>(), problems)
    }

    companion object {
        /** The calls the sign-in screen makes, by the case format's names. */
        val PLAYABLE =
            setOf(
                "sign_in_with_password",
                "request_email_code",
                "sign_in_with_email_code",
                "resolve_sso",
                "sign_in_with_sso_recovery_code",
                "sign_up",
                "verify_email_code",
                "resend_verification_email",
                "request_password_reset_code",
                "reset_password_with_code",
                "verify_email",
                "resend_verification_link",
                "reset_password",
                "verify_mfa_code",
                "send_mfa_email_code",
                "verify_mfa_webauthn",
                "enroll_totp",
                "enroll_webauthn",
                "complete_profile",
                "get_invitation",
                "accept_invitation",
            )

        /** The calls an app makes beside the form, which the form has no control for. */
        val APP_CALLS =
            setOf(
                "refresh",
                "get_access_token",
                "sign_out",
                "start",
                "revoke_all_trusted_devices",
                "revoke_all_sessions",
            )

        /** What `CanopyDirectClient` can do, as the SDK's own replay says. */
        val CAPABILITIES = setOf("body_refresh_token", "native_form", "passkey")

        /** The cases the form plays differently from a bare call, by name, with why. */
        val NOT_PLAYABLE =
            mapOf(
                "sign-in-captcha" to
                    "the form solves the CAPTCHA itself whenever the Environment requires one, so it never " +
                        "sends a sign-in without a token, nor the case's unsolved one",
                "sign-in-email-code-captcha" to
                    "the form solves the CAPTCHA itself whenever the Environment requires one, so it never " +
                        "asks for a code without a token, nor the case's unsolved one",
                "sign-up-captcha" to
                    "the form solves the CAPTCHA itself whenever the Environment requires one, so it never " +
                        "signs up without a token, nor the case's unsolved one",
                "sign-up-verify-with-code" to
                    "its last step verifies the address again after it was verified; the form has moved " +
                        "to signing in",
                "password-reset-code-refused" to
                    "it resets with a code before asking for one, and again after the password changed; " +
                        "the form takes a code only between the two",
                "verify-email-link-refused" to
                    "its last step resends a link the API called not valid; the form offers only signing " +
                        "in there",
                "email-routes-unknown-publishable-key" to
                    "it verifies an address with a code on no screen that asks for one",
                "invitation-identity-refused" to
                    "it accepts invitations it never read; the form reads an invitation before it offers " +
                        "Accept",
                "invitation-not-available" to
                    "it accepts an invitation it never read; the form reads an invitation before it " +
                        "offers Accept",
                "invitation-validation-refused" to
                    "it reads an invitation with no token, which the form answers as not valid without " +
                        "asking, and accepts naming a language that is no tag; the form names the language " +
                        "it shows",
                "sign-in-email-code-invalid" to
                    "its last step signs in with a code for an address the form sent no code to",
                "sign-in-email-code-disabled" to
                    "it signs in with a code after asking for one was refused; the form then has no code field",
                "email-routes-custom-domain-key-mismatch" to
                    "it signs in with a code after asking for one was refused; the form then has no code field",
                "email-routes-validation-refused" to
                    "it signs in with a code after asking for one was refused; the form then has no code field",
                "email-routes-rate-limited" to
                    "it signs in with a code after asking for one was refused; the form then has no code field",
                "sign-in-validation-refused" to
                    "it signs in with an address that holds no @; the form stops that before sending, as the " +
                        "browser's own check of an email field does",
                "next-steps-validation-refused" to
                    "every step answers a challenge, a setup or a profile no sign-in in the case reached",
                "next-steps-rate-limited" to
                    "every step answers a challenge, a setup or a profile no sign-in in the case reached",
                "security-key-enrollment-not-allowed" to
                    "it sets up a security key where the setup does not offer one; the form shows only " +
                        "the ways offered",
                "mfa-remember-device-kept-native" to
                    "it reopens the app partway (a reload), which this driver does not play",
                "start-restores-session-native" to
                    "it reopens the app partway (a reload), which this driver does not play",
                "revoke-all-sessions-native" to
                    "it reopens the app partway (a reload), which this driver does not play",
            )

        /** The cases the form plays only in part: the steps, by index, it cannot make, and why. */
        val PARTLY_PLAYABLE: Map<String, Pair<Set<Int>, String>> =
            mapOf(
                "mfa-challenge-locked" to
                    (setOf(7, 8, 9) to
                        "its last steps answer the challenge after it locked; the form then offers only " +
                            "the way back"),
                "mfa-security-key-locked" to
                    (setOf(2, 3, 4, 5, 6) to
                        "it answers again after the key's answer was refused as not valid, which ends the " +
                            "challenge as expired; the form then offers only the way back"),
                "mfa-factor-not-available" to
                    (setOf(1, 2) to
                        "it asks for, and answers with, an emailed code on a challenge that does not " +
                            "offer one; the form shows only the factors offered"),
                "mfa-security-key-not-available" to
                    (setOf(1) to
                        "it answers with a security key on a challenge that does not offer one; the form " +
                            "shows only the factors offered"),
                "next-steps-membership-required" to
                    (setOf(7, 8, 9, 10) to
                        "it answers steps of sign-ins the case started earlier; the form holds only the " +
                            "latest"),
                "next-steps-staff-entry-refused" to
                    (setOf(7, 8, 9, 10) to
                        "it answers steps of sign-ins the case started earlier; the form holds only the " +
                            "latest"),
                "next-steps-removed-from-environment" to
                    (setOf(7, 8, 9, 10) to
                        "it answers steps of sign-ins the case started earlier; the form holds only the " +
                            "latest"),
                "passkeys-next-steps-refused" to
                    (setOf(2, 6, 10) to
                        "it answers each challenge after a later sign-in moved on to a setup; the form " +
                            "holds only the latest"),
                "invitation-activate-sign-up-fields" to
                    (setOf(1, 2) to
                        "its first acceptances leave a required answer and then the password empty, " +
                            "which the form's own checks stop before anything is sent"),
                "invitation-add-to-app" to
                    (setOf(3) to
                        "it accepts again after the invitation was accepted; the form then offers only " +
                            "signing in"),
                "invitation-link-refused" to
                    (setOf(1, 3, 5, 7) to
                        "it accepts each invitation the API refused to read; the form then says why and " +
                            "offers no Accept"),
                "invitation-offer-withdrawn" to
                    (setOf(1, 3, 5) to
                        "it accepts each invitation the API refused to read; the form then says why and " +
                            "offers no Accept"),
                "invitation-answered-by-hand" to
                    (setOf(1, 2) to
                        "it accepts an invitation the API refused to read; the form then says why and " +
                            "offers no Accept"),
            )

        /** Every case the sign-in screen's calls cover and the client's capabilities reach. */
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
                            .map { it.optJSONObject("call")?.optString("name") }

                    if (
                        CAPABILITIES.containsAll(required) &&
                            calls.all { it in PLAYABLE || it in APP_CALLS } &&
                            calls.any { it in PLAYABLE }
                    ) {
                        case.getString("name")
                    } else {
                        null
                    }
                }

        @JvmStatic @Parameterized.Parameters(name = "{0}") fun names(): List<String> = covered
    }
}

/** Every case the form's calls cover is played or explained, and enough are played to matter. */
class FormReplayCoverageTest {
    @Test
    fun everyCoveredCaseIsPlayedOrExplained() {
        val covered = FormReplayTest.covered

        val played = covered - FormReplayTest.NOT_PLAYABLE.keys

        assertTrue(
            "listed but not covered: ${FormReplayTest.NOT_PLAYABLE.keys - covered.toSet()}",
            covered.containsAll(FormReplayTest.NOT_PLAYABLE.keys),
        )
        assertTrue(
            "partly played but not played: ${FormReplayTest.PARTLY_PLAYABLE.keys - played.toSet()}",
            played.containsAll(FormReplayTest.PARTLY_PLAYABLE.keys),
        )
        assertTrue(played.size > 30)
    }
}

/**
 * The thin layer between the form and a real `CanopyDirectClient`: every call a person's action
 * makes goes through to the client, and what the form does around them that a case does not record
 * is answered here.
 * - The three reads on opening are answered from the recorded configuration, words and look, with
 *   every way a phase of the form plays turned on.
 * - The verification code the form emails on its own after an unverified sign-in is answered here
 *   and noted.
 * - The address lookups the form makes on its own are answered as an address no organization
 *   claims, except in a step whose call is the lookup.
 * - The language the form names on an email request is noted and left out, as the cases' bare calls
 *   name none; the driver checks it is the language the form shows.
 * - The name the form gives a factor it sets up is noted and replaced by the case's own, as a case
 *   that names none sends none; the driver checks it is the name the field started with.
 * - Single sign-on, once its connection is found, is closed by the person: a Custom Tab cannot be
 *   played here.
 */
private class ReplayCalls(private val client: CanopyDirectClient, private val requires: List<*>) :
    SignInCalls {
    var args: Any? = null
    var lookupsThrough = false
    var answerOwnResend = false
    val ownResends = mutableListOf<String>()
    val languages = mutableListOf<String?>()
    val ssoOpened = mutableListOf<String>()

    /** The names the form sent for a factor it set up. */
    val labels = mutableListOf<String?>()

    /** What the step's own call settled on. */
    var settled: Result<Any?>? = null

    private suspend fun <T> made(body: suspend () -> T): T {
        val result = runCatching { body() }

        settled = result

        return result.getOrThrow()
    }

    override suspend fun getConfig(): DirectAuthConfig =
        FormFixtures.config(
            FormFixtures.everyWay +
                mapOf(
                    "require_captcha_login" to false,
                    "require_captcha_signup" to false,
                    "mfa_trusted_device_days" to 30,
                    // A case recorded with a passkey ran in an Environment that runs one for a
                    // phone app.
                    "native_passkeys_available" to ("passkey" in requires),
                    "signup_fields" to
                        listOf(
                            mapOf("key" to "first_name", "type" to "built_in", "required" to false),
                            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
                            mapOf("key" to "email", "type" to "built_in", "required" to true),
                            mapOf("key" to "password", "type" to "built_in", "required" to true),
                            mapOf(
                                "key" to "company",
                                "type" to "short_text",
                                "required" to false,
                                "label" to "Company",
                                "person_can_see" to true,
                                "person_can_edit" to true,
                            ),
                        ),
                )
        )

    /** The language the case names, the one the form named noted. */
    private fun language(sent: String?): String? {
        languages += sent

        return args["language"] as? String
    }

    override suspend fun getText(language: String?): DirectAuthText = FormFixtures.text

    override suspend fun getTheme(): DirectAuthTheme = FormFixtures.theme

    override suspend fun solveCaptcha(): String =
        throw CanopyError.Refused("captcha_unsupported", null, null, null, null)

    override suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String?,
        organization: String?,
    ): SignInStep = made { client.signInWithPassword(email, password, captchaToken, organization) }

    override suspend fun requestEmailCode(email: String, captchaToken: String?, language: String?) {
        val named = language(language)

        made { client.requestEmailCode(email, captchaToken, named) }
    }

    override suspend fun signInWithEmailCode(
        email: String,
        code: String,
        organization: String?,
    ): SignInStep = made { client.signInWithEmailCode(email, code, organization) }

    override suspend fun resendVerificationEmail(email: String, language: String?) {
        if (answerOwnResend) {
            ownResends += email
            languages += language

            return
        }

        val named = language(language)

        made { client.resendVerificationEmail(email, named) }
    }

    override suspend fun resolveSso(email: String): SsoRoute {
        if (!lookupsThrough) {
            return FormFixtures.route(mapOf("sso_available" to false))
        }

        return made { client.resolveSso(email) }
    }

    override suspend fun signInWithSso(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult {
        ssoOpened += connectionId

        throw CanopyError.Cancelled()
    }

    override suspend fun signInWithSocial(
        provider: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult = throw CanopyError.Cancelled()

    override suspend fun signInWithPasskey(organization: String?): SignInStep =
        throw CanopyError.Cancelled()

    override suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep = made {
        client.signInWithSsoRecoveryCode(email, code)
    }

    override suspend fun verifyMfaCode(
        challengeToken: String,
        factor: MfaCodeFactor,
        code: String,
        rememberDevice: Boolean?,
    ): SignInStep = made { client.verifyMfaCode(challengeToken, factor, code, rememberDevice) }

    override suspend fun sendMfaEmailCode(challengeToken: String, language: String?) = made {
        client.sendMfaEmailCode(challengeToken, language(language))
    }

    override suspend fun verifyMfaWebAuthn(
        challengeToken: String,
        rememberDevice: Boolean?,
    ): SignInStep = made { client.verifyMfaWebAuthn(challengeToken, rememberDevice) }

    /** The name the case gives the factor, the one the form gave noted. */
    private fun label(sent: String?): String? {
        labels += sent

        return args["label"] as? String
    }

    override suspend fun enrollTotp(
        enrollmentToken: String,
        code: String,
        label: String?,
    ): SignInStep {
        val named = label(label)

        return made { client.enrollTotp(enrollmentToken, code, named) }
    }

    override suspend fun enrollWebAuthn(enrollmentToken: String, label: String?): SignInStep {
        val named = label(label)

        return made { client.enrollWebAuthn(enrollmentToken, named) }
    }

    override suspend fun signUp(
        email: String,
        password: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        captchaToken: String?,
        language: String?,
    ): SignInStep {
        val named = language(language)

        return made {
            client.signUp(email, password, firstName, lastName, profile, captchaToken, named)
        }
    }

    override suspend fun verifyEmailCode(email: String, code: String) = made {
        client.verifyEmailCode(email, code)
    }

    /**
     * Answered here as a link that can be used, so the press that follows makes the case's call.
     */
    override suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink =
        EmailVerificationLink.fromJson(JSONObject().put("state", "valid"))

    override suspend fun verifyEmail(token: String) = made { client.verifyEmail(token) }

    override suspend fun resendVerificationLink(token: String, language: String?) {
        val named = language(language)

        made { client.resendVerificationLink(token, named) }
    }

    override suspend fun requestPasswordResetCode(email: String, language: String?) {
        val named = language(language)

        made { client.requestPasswordResetCode(email, named) }
    }

    override suspend fun resetPasswordWithCode(email: String, code: String, password: String) =
        made {
            client.resetPasswordWithCode(email, code, password)
        }

    /**
     * Answered here as a link that can be used, so the press that follows makes the case's call.
     */
    override suspend fun checkPasswordResetLink(token: String): PasswordResetLink =
        PasswordResetLink.fromJson(JSONObject().put("state", "valid"))

    override suspend fun resetPassword(token: String, password: String) = made {
        client.resetPassword(token, password)
    }

    override suspend fun completeProfile(
        completionToken: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
    ): SignInStep = made { client.completeProfile(completionToken, firstName, lastName, profile) }

    override suspend fun getInvitation(token: String): InvitationInfo = made {
        client.getInvitation(token)
    }

    override suspend fun acceptInvitation(
        token: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        password: String?,
        language: String?,
    ): AcceptedInvitation {
        val named = language(language)

        return made {
            client.acceptInvitation(token, firstName, lastName, profile, password, named)
        }
    }

    override suspend fun getSnapshot(): SessionSnapshot = client.getSnapshot()

    override suspend fun signOut() {
        client.signOut()
    }

    override fun changes(): Flow<Unit> = client.changes()
}

/** One case played through the form. */
private class FormReplay(
    private val testCase: Any?,
    private val scope: TestScope,
    private val problems: MutableList<String>,
    /** The steps, by index, the form cannot make, left out of the play. */
    private val skipping: Set<Int>,
) {
    private var clockSeconds: Double = REPLAY_START_SECONDS.toDouble()
    private val world = DirectReplayWorld(testCase) { clockSeconds }
    private val client = makeClient()
    private val calls = ReplayCalls(client, (testCase["requires"] as? List<*>).orEmpty())
    private val outcomes = mutableListOf<CanopySignInOutcome>()

    /** The name the factor field started with, when the step's case names none. */
    private var prefilledLabel: String? = null
    private val model =
        SignInModel(
            scope = scope,
            calls = calls,
            options = CanopySignInOptions(returnUrl = RETURN_URL),
            platform = FormPlatform(passkeys = true, webAuthn = true),
            onOutcome = { outcomes += it },
        )

    private fun makeClient(): CanopyDirectClient {
        val config = testCase["client"]
        val store = SharedTokenStore()

        return CanopyDirectClient(
            DirectConfiguration(
                config["base_url"] as? String ?: "",
                config["publishable_key"] as? String ?: "",
            ),
            store,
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
        model.begin(CanopySignInStart.SignIn)
        scope.advanceUntilIdle()

        (testCase["steps"] as? List<*>).orEmpty().forEachIndexed { index, step ->
            val seconds = step["advance_clock_seconds"] as? Number

            when {
                seconds != null -> clockSeconds += seconds.toDouble()
                index in skipping -> Unit
                else -> play(step, "step $index")
            }
        }
    }

    private suspend fun play(step: Any?, label: String) {
        val call = world.resolve(step["call"])
        val name = call["name"] as? String ?: "?"
        val args = call["args"] ?: emptyMap<String, Any?>()
        val place = "$label $name"
        val expect = step["expect"] ?: emptyMap<String, Any?>()

        world.expect(step["exchanges"] as? List<*> ?: emptyList<Any?>())
        calls.args = args
        calls.settled = null
        calls.lookupsThrough = name == "resolve_sso"
        calls.answerOwnResend = name in SIGNS_IN
        calls.ownResends.clear()
        calls.languages.clear()
        calls.labels.clear()
        prefilledLabel = null
        model.options =
            CanopySignInOptions(
                organization = args["organization"] as? String,
                returnUrl = RETURN_URL,
            )

        if (name !in FormReplayTest.PLAYABLE) {
            appCall(name, args)
            scope.advanceUntilIdle()
            (world.unmadeExchanges() + world.takeProblems()).forEach {
                problems += "$place requests: $it"
            }

            return
        }

        val before = model.state

        if (!person(name, args)) {
            problems += "$place: the form cannot make this call from $before"

            return
        }

        scope.advanceUntilIdle()

        (world.unmadeExchanges() + world.takeProblems()).forEach {
            problems += "$place requests: $it"
        }

        calls.languages
            .filter { it != model.language }
            .forEach { problems += "$place: named the language $it, showing ${model.language}" }

        prefilledLabel?.let { label ->
            if (label.isEmpty() || calls.labels != listOf(label)) {
                problems +=
                    "$place: named the factor ${calls.labels}, not the name it starts with ($label)"
            }
        }

        if (name in SIGN_IN_CALLS) {
            checkSettled(expect, place)
            checkLanding(name, expect, place)
        } else {
            check(name, args, expect, before, place)
        }
    }

    // Playing the person

    /**
     * Brings the form to the screen that makes `name`, types its arguments and presses its action:
     * `false` when no screen the form is on, or can go to, makes it.
     */
    private suspend fun person(name: String, args: Any?): Boolean {
        val text = { key: String -> args[key] as? String ?: "" }
        val page = model.state?.page

        if (args.has("captcha_token") && args["captcha_token"] != null) {
            return false
        }

        when (name) {
            "sign_in_with_password" -> {
                model.go(SignInState(SignInPage.Login(LoginPage(LoginView.PASSWORD))))
                model.edit(FieldKey.EMAIL, text("email"))
                model.edit(FieldKey.PASSWORD, text("password"))
                model.run(FormAction.SignInWithPassword)
            }
            "request_email_code" -> {
                model.go(SignInState(SignInPage.Login(LoginPage(LoginView.CODE))))
                model.edit(FieldKey.EMAIL, text("email"))
                model.run(FormAction.RequestCode)
            }
            "sign_in_with_email_code" -> {
                model.go(SignInState(SignInPage.Login(LoginPage(LoginView.CODE, otpSent = true))))
                model.edit(FieldKey.EMAIL, text("email"))
                model.edit(FieldKey.CODE, text("code"))
                model.run(FormAction.SubmitCode)
            }
            "resolve_sso" -> {
                model.go(SignInState(SignInPage.Login(LoginPage(LoginView.SSO))))
                model.edit(FieldKey.EMAIL, text("email"))
                model.run(FormAction.ContinueWithSso)
            }
            "sign_in_with_sso_recovery_code" -> {
                model.go(
                    SignInState(SignInPage.Login(LoginPage(LoginView.SSO, ssoRecoveryOpen = true)))
                )
                model.edit(FieldKey.EMAIL, text("email"))
                model.edit(FieldKey.CODE, text("code"))
                model.run(FormAction.SignInWithSsoRecoveryCode)
            }
            "sign_up" -> {
                if (page !is SignInPage.Register) {
                    model.perform(FormAction.OpenSignUp)
                }

                model.fields =
                    FormFields(
                        email = text("email"),
                        password = text("password"),
                        firstName = text("first_name"),
                        lastName = text("last_name"),
                        profile = typed(args["profile"]),
                    )
                model.run(FormAction.SubmitSignUp)
            }
            "verify_email_code" -> {
                if ((page as? SignInPage.VerifyFirst)?.page?.email != text("email")) {
                    return false
                }

                model.fields = model.fields.copy(code = text("code"))
                model.run(FormAction.VerifyEmailCode)
            }
            "resend_verification_email" -> {
                if ((page as? SignInPage.VerifyFirst)?.page?.email != text("email")) {
                    return false
                }

                model.run(FormAction.ResendVerificationCode)
            }
            "request_password_reset_code" -> {
                val reset = (page as? SignInPage.ResetPasswordCode)?.page

                if (reset != null && !reset.updated && reset.email == text("email")) {
                    model.run(FormAction.ResendPasswordResetCode)

                    return true
                }

                model.perform(FormAction.ShowForgotPassword)
                model.fields = model.fields.copy(email = text("email"))
                model.run(FormAction.RequestPasswordReset)
            }
            "reset_password_with_code" -> {
                val reset = (page as? SignInPage.ResetPasswordCode)?.page

                if (reset == null || reset.updated || reset.email != text("email")) {
                    return false
                }

                model.fields =
                    model.fields.copy(
                        code = text("code"),
                        password = text("password"),
                        confirmPassword = text("password"),
                    )
                model.run(FormAction.ResetPasswordWithCode)
            }
            "verify_email" -> {
                if (text("token").isEmpty()) {
                    return false
                }

                model.begin(CanopySignInStart.Link(link("verify-email", text("token"))))

                val verify = (model.state?.page as? SignInPage.VerifyEmail)?.page

                if (verify == null || verify.outcome != null) {
                    return false
                }

                model.run(FormAction.VerifyEmailLink)
            }
            "resend_verification_link" -> {
                val verify = (page as? SignInPage.VerifyEmail)?.page

                if (
                    verify == null ||
                        verify.token != text("token") ||
                        (verify.outcome != VerifyEmailPage.Outcome.EXPIRED &&
                            verify.outcome != VerifyEmailPage.Outcome.REPLACED)
                ) {
                    return false
                }

                model.run(FormAction.ResendVerificationLink)
            }
            "reset_password" -> {
                model.begin(CanopySignInStart.Link(link("reset-password", text("token"))))

                val reset = (model.state?.page as? SignInPage.ResetPassword)?.page

                if (reset == null || reset.outcome != null) {
                    return false
                }

                model.fields =
                    model.fields.copy(
                        password = text("password"),
                        confirmPassword = text("password"),
                    )
                model.run(FormAction.ResetPasswordWithLink)
            }
            "complete_profile" -> {
                val profile = (page as? SignInPage.FinishProfile)?.page

                if (profile?.hold?.completionToken != text("completion_token")) {
                    return false
                }

                model.fields =
                    model.fields.copy(
                        firstName = text("first_name"),
                        lastName = text("last_name"),
                        profile = typed(args["profile"]),
                    )
                model.run(FormAction.CompleteProfile)
            }
            "get_invitation" -> {
                // A link with no token is answered as an invalid one without asking.
                if (text("token").isEmpty()) {
                    return false
                }

                model.begin(CanopySignInStart.Link(link("accept-invite", text("token"))))
                scope.advanceUntilIdle()
                model.followingSettled()
            }
            "verify_mfa_code",
            "send_mfa_email_code",
            "verify_mfa_webauthn" -> return challenge(name, args)
            "enroll_totp",
            "enroll_webauthn" -> {
                val enroll = (page as? SignInPage.MfaEnroll)?.page

                if (enroll?.enrollmentToken != text("enrollment_token")) {
                    return false
                }

                val factor =
                    if (name == "enroll_totp") MfaEnrollmentFactor.TOTP
                    else MfaEnrollmentFactor.WEBAUTHN

                if (enroll.active != factor) {
                    model.chooseEnrollFactor(factor)
                }

                // A case that names no factor leaves the name the field starts with, which the
                // form must send.
                val label = args["label"] as? String

                if (label != null) {
                    model.edit(FieldKey.FactorLabel, label)
                } else {
                    prefilledLabel = model.fields.factorLabel
                }

                if (factor == MfaEnrollmentFactor.TOTP) {
                    model.edit(FieldKey.CODE, text("code"))
                    model.enrollTotp()
                } else {
                    model.enrollWebAuthn()
                }
            }
            "accept_invitation" -> return accept(args)
            else -> return false
        }

        return true
    }

    /**
     * Accepting the invitation on screen as a person does: a new person's names, answers and
     * password typed twice; someone holding an account types their password, choosing the password
     * form where the screen offers another way. `false` when the screen has no Accept, or the
     * form's own checks stop what the case sends.
     */
    private suspend fun accept(args: Any?): Boolean {
        val page = (model.state?.page as? SignInPage.AcceptInvite)?.page ?: return false
        val invite = page.invite

        if (
            page.token != args["token"] ||
                page.refusal != null ||
                page.accepted != null ||
                invite == null
        ) {
            return false
        }

        val password = args["password"] as? String

        when (invite.intent) {
            InvitationInfo.Intent.ACTIVATE,
            InvitationInfo.Intent.PASSWORD_RESET -> {
                var fields = model.fields

                (args["first_name"] as? String)?.let { fields = fields.copy(firstName = it) }
                (args["last_name"] as? String)?.let { fields = fields.copy(lastName = it) }
                model.fields =
                    fields.copy(
                        profile = typed(args["profile"]),
                        password = password ?: "",
                        confirmPassword = password ?: "",
                    )
            }
            else -> {
                if (password != null && invite.signedInAsInvitee == false) {
                    model.perform(FormAction.UseInvitePassword)
                }

                model.fields = model.fields.copy(password = password ?: "")
            }
        }

        model.run(FormAction.AcceptInvitation)

        return model.state?.invalid?.isEmpty() ?: false
    }

    /**
     * A step of the second-factor challenge: the person picks the factor the call names, types its
     * code and ticks "Remember this device" as the call asks.
     */
    private suspend fun challenge(name: String, args: Any?): Boolean {
        val page = (model.state?.page as? SignInPage.MfaChallenge)?.page ?: return false

        if (page.ended || page.challengeToken != args["challenge_token"]) {
            return false
        }

        val factor = factorOf(name, args)

        if (factor == null || factor !in page.factors) {
            return false
        }

        if (page.active != factor) {
            model.chooseFactor(factor)
        }

        model.edit(
            FieldKey.RememberDevice,
            if (args["remember_device"] == true) FormFields.TICKED else "",
        )

        when (name) {
            "send_mfa_email_code" -> model.sendMfaEmailCode()
            "verify_mfa_webauthn" -> model.verifyMfaWebAuthn()
            else -> {
                if (factor == MfaFactor.EMAIL_OTP && !page.emailOtpSent) {
                    return false
                }

                model.edit(FieldKey.CODE, args["code"] as? String ?: "")
                model.verifyMfaCode()
            }
        }

        return true
    }

    /** A call the app makes beside the form, straight on the client. */
    private suspend fun appCall(name: String, args: Any?) {
        runCatching {
            when (name) {
                "refresh" -> client.refresh()
                "get_access_token" -> client.getAccessToken()
                "sign_out" -> client.signOut()
                "revoke_all_sessions" -> client.revokeAllSessions()
                "revoke_all_trusted_devices" -> client.revokeAllTrustedDevices()
                "start" -> client.start(returnAddress(args))
                else -> problems += "no app call $name"
            }
        }
    }

    private fun returnAddress(args: Any?): String? {
        val url = args["url"] as? String ?: return null
        val pairs =
            (args["return_params"] as? Map<*, *>).orEmpty().map { (key, value) ->
                key.toString() to (value as? String ?: Json.write(value))
            }

        return if (pairs.isEmpty()) url else "$url?${FormEncoding.encode(pairs)}"
    }

    // Where the sign-in screen's calls must land

    /** The step's call settled as the case recorded: its answer, or its refusal's code. */
    private fun checkSettled(expect: Any?, place: String) {
        val settled = calls.settled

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

    /** The form landed on the screen the answer leads to. */
    private fun checkLanding(name: String, expect: Any?, place: String) {
        val page = model.state?.page
        val login = (page as? SignInPage.Login)?.page
        val result = expect["result"]
        val landed =
            when {
                expect.has("error") ->
                    if (expect["error"]["code"] == "organization.sso_required") {
                        login?.view == LoginView.SSO && login.ssoEmail != null
                    } else {
                        login != null && model.state?.alert != null
                    }
                name == "request_email_code" -> login?.otpSent == true
                name == "resolve_sso" ->
                    if (result["sso_available"] == true) {
                        calls.ssoOpened.isNotEmpty() && login?.view == LoginView.SSO
                    } else {
                        login?.ssoNotFound == true
                    }
                else -> landedOnStep(name, result)
            }

        if (!landed) {
            problems +=
                "$place: landed on $page with ${model.state?.alert}, after ${Json.write(expect)}"
        }
    }

    /** The form shows the screen a sign-in step leads to. */
    private fun landedOnStep(name: String, result: Any?, codesShown: Boolean = false): Boolean {
        val page = model.state?.page

        return when (result["status"]) {
            "signed_in" ->
                if (codesShown || (result["recovery_codes"] as? List<*>).isNullOrEmpty()) {
                    page is SignInPage.SignedIn &&
                        page.identity.email == result["identity"]["email"] &&
                        outcomes.lastOrNull() is CanopySignInOutcome.SignedIn
                } else {
                    page is SignInPage.MfaEnrollmentCodes
                }
            "mfa_required" -> {
                val factors =
                    (result["factors"] as? List<*>).orEmpty().mapNotNull { factor ->
                        MfaFactor.entries.firstOrNull { it.rawValue == factor }
                    }

                page is SignInPage.MfaChallenge &&
                    page.page.challengeToken == result["challenge_token"] &&
                    page.page.factors == SignInFlow.FACTOR_ORDER.filter { it in factors }
            }
            "mfa_enrollment_required" ->
                page is SignInPage.MfaEnroll &&
                    page.page.enrollmentToken == result["enrollment_token"]
            "profile_completion_required" ->
                page is SignInPage.FinishProfile &&
                    page.page.hold.completionToken == result["completion_token"]
            "verify_email" -> {
                val signUp = name == "sign_up"
                val address = result["email"] as? String

                page is SignInPage.VerifyFirst &&
                    page.page.email == address &&
                    page.page.reason ==
                        (if (signUp) VerifyFirstPage.Reason.SIGN_UP
                        else VerifyFirstPage.Reason.SIGN_IN) &&
                    calls.ownResends == (if (signUp) emptyList() else listOf(address))
            }
            else -> false
        }
    }

    // Where every other call must land

    private suspend fun check(
        name: String,
        args: Any?,
        expect: Any?,
        before: SignInState?,
        place: String,
    ) {
        val flow = model.flow ?: return
        val state = model.state
        val words = flow.words
        val email = args["email"] as? String ?: ""
        val token = args["token"] as? String ?: ""

        if (expect.has("error")) {
            val error = expect["error"]
            val refused =
                CanopyError.Refused(
                    error["code"] as? String ?: "",
                    null,
                    (error["status"] as? Number)?.toInt(),
                    (error["retry_after_seconds"] as? Number)?.toDouble(),
                    null,
                )
            val code = refused.code
            val alert = flow.refusal(refused)
            val marked = { landed: List<*>? ->
                if (landed.isNullOrEmpty() || state?.alert != null) {
                    problems += "$place: expected the refused fields marked, on $state"
                }
            }
            val expected: SignInState? =
                when (name) {
                    "sign_up" -> {
                        if (code == "auth.signup_fields_invalid") {
                            marked((state?.page as? SignInPage.Register)?.page?.problems)

                            return
                        }

                        SignInState(SignInPage.Register(RegisterPage()), alert)
                    }
                    "verify_email_code" ->
                        before?.let {
                            SignInState(
                                it.page,
                                if (code == "auth.verification_code_invalid")
                                    FormMessage(
                                        FormMessage.Tone.ERROR,
                                        words.get(WordingKey.FORM_VERIFY_CODE_INVALID),
                                    )
                                else alert,
                            )
                        }
                    "resend_verification_email",
                    "resend_verification_link" -> before?.let { SignInState(it.page, alert) }
                    "request_password_reset_code" ->
                        if (before?.page is SignInPage.ResetPasswordCode) {
                            SignInState(
                                SignInPage.ResetPasswordCode(ResetPasswordCodePage(email)),
                                alert,
                            )
                        } else {
                            SignInState(SignInPage.ForgotPassword, alert)
                        }
                    "reset_password_with_code" -> {
                        var page = ResetPasswordCodePage(email)
                        var message: FormMessage? = alert

                        if (code == "auth.reset_code_invalid") {
                            page = page.copy(errorField = ResetPasswordCodePage.ErrorField.CODE)
                            message =
                                FormMessage(
                                    FormMessage.Tone.ERROR,
                                    words.get(WordingKey.FORM_RESET_CODE_INVALID),
                                )
                        } else if (code == "auth.password_breached") {
                            page = page.copy(errorField = ResetPasswordCodePage.ErrorField.PASSWORD)
                        }

                        SignInState(SignInPage.ResetPasswordCode(page), message)
                    }
                    "verify_email" ->
                        SignInFlow.VERIFY_REFUSALS[code]?.let {
                            SignInState(SignInPage.VerifyEmail(VerifyEmailPage(token, it)))
                        } ?: SignInState(SignInPage.VerifyEmail(VerifyEmailPage(token)), alert)
                    "reset_password" ->
                        SignInFlow.RESET_REFUSALS[code]?.let {
                            SignInState(
                                SignInPage.ResetPassword(
                                    ResetPasswordPage(token, ResetPasswordPage.Outcome.Refused(it))
                                )
                            )
                        }
                            ?: SignInState(
                                SignInPage.ResetPassword(
                                    ResetPasswordPage(
                                        token,
                                        errorField =
                                            if (code == "auth.password_breached")
                                                PasswordField.PASSWORD
                                            else null,
                                    )
                                ),
                                alert,
                            )
                    "verify_mfa_code",
                    "send_mfa_email_code",
                    "verify_mfa_webauthn" -> {
                        val page = chosen(before, name, args) ?: return
                        val ended = flow.challengeEnded(refused, page)

                        ended
                            ?: when (name) {
                                "verify_mfa_code" ->
                                    SignInState(
                                        SignInPage.MfaChallenge(page.copy(fieldError = true)),
                                        alert,
                                    )
                                "verify_mfa_webauthn" ->
                                    SignInState(
                                        SignInPage.MfaChallenge(page.copy(webauthnFailed = true))
                                    )
                                else -> SignInState(SignInPage.MfaChallenge(page), alert)
                            }
                    }
                    "enroll_totp",
                    "enroll_webauthn" -> {
                        var page = (before?.page as? SignInPage.MfaEnroll)?.page ?: return
                        val factor =
                            if (name == "enroll_totp") MfaEnrollmentFactor.TOTP
                            else MfaEnrollmentFactor.WEBAUTHN

                        if (page.active != factor) {
                            page = page.copy(active = factor, webauthnFailed = false)
                        }

                        when {
                            code == "mfa.enrollment_token_invalid" ->
                                SignInState(SignInPage.MfaEnroll(page.copy(expired = true)))
                            factor == MfaEnrollmentFactor.WEBAUTHN ->
                                SignInState(SignInPage.MfaEnroll(page.copy(webauthnFailed = true)))
                            else -> SignInState(SignInPage.MfaEnroll(page), alert)
                        }
                    }
                    "complete_profile" -> {
                        val page = (before?.page as? SignInPage.FinishProfile)?.page ?: return

                        if (code == "auth.signup_fields_invalid") {
                            marked((state?.page as? SignInPage.FinishProfile)?.page?.problems)

                            return
                        }

                        if (
                            code == "auth.profile_completion_invalid" ||
                                code == "auth.account_deactivated"
                        ) {
                            flow
                                .opening(CanopySignInStart.SignIn)
                                .copy(
                                    alert =
                                        if (code == "auth.account_deactivated") alert
                                        else
                                            FormMessage(
                                                FormMessage.Tone.ERROR,
                                                words.get(WordingKey.MFA_CHALLENGE_EXPIRED),
                                            )
                                )
                        } else {
                            SignInState(
                                SignInPage.FinishProfile(page.copy(problems = emptyList())),
                                if (code == "version_mismatch")
                                    FormMessage(
                                        FormMessage.Tone.ERROR,
                                        words.get(WordingKey.PROFILE_CHANGED),
                                    )
                                else alert,
                            )
                        }
                    }
                    "get_invitation" -> {
                        val refusal = SignInFlow.INVITE_REFUSALS[code] ?: InviteRefusal.INVALID

                        if (refusal == InviteRefusal.WINDOW_ENDED) {
                            val landed = (state?.page as? SignInPage.AcceptInvite)?.page

                            if (landed?.endedAt == null) {
                                problems += "$place: the window's end is not named, on $state"
                            }

                            return
                        }

                        SignInModel.invitationRefused(token, null, refusal, refused)
                    }
                    "accept_invitation" -> {
                        val page = (before?.page as? SignInPage.AcceptInvite)?.page ?: return
                        val invite = page.invite ?: return
                        val refusal = SignInFlow.INVITE_REFUSALS[code]

                        if (refusal != null) {
                            SignInModel.invitationRefused(page.token, invite, refusal, refused)
                        } else if (code == "auth.signup_fields_invalid") {
                            marked((state?.page as? SignInPage.AcceptInvite)?.page?.problems)

                            return
                        } else {
                            SignInState(
                                SignInPage.AcceptInvite(
                                    AcceptInvitePage(
                                        page.token,
                                        invite,
                                        readAs = page.readAs,
                                        preferPassword = args.has("password"),
                                        errorField =
                                            if (code in SignInFlow.INVITE_PASSWORD_REFUSALS)
                                                PasswordField.PASSWORD
                                            else null,
                                    )
                                ),
                                alert,
                            )
                        }
                    }
                    else -> null
                }

            if (state != expected) {
                problems += "$place: landed on $state, expected $expected"
            }

            return
        }

        val result = expect["result"]

        if (result !is Map<*, *>) {
            checkDone(name, email, token, before, place)

            return
        }

        if (name == "get_invitation" || name == "accept_invitation") {
            checkInvitation(name, token, result, place)

            return
        }

        // The codes of a factor just set up are shown once, before what follows them: they must
        // be the step's codes, and ticking the box and continuing goes on to the rest.
        val codes = (result["recovery_codes"] as? List<*>).orEmpty().filterIsInstance<String>()

        if (codes.isNotEmpty()) {
            val page = (state?.page as? SignInPage.MfaEnrollmentCodes)?.page

            if (page == null || recoveryCodesOf(page.next) != codes) {
                problems += "$place: expected the recovery codes, landed on $state"

                return
            }

            model.edit(FieldKey.Acknowledgement, FormFields.TICKED)
            model.acknowledgeRecoveryCodes()
            scope.advanceUntilIdle()
        }

        if (!landedOnStep(name, result, codesShown = codes.isNotEmpty())) {
            problems += "$place: landed on ${model.state}, after ${Json.write(result)}"
        }
    }

    /**
     * The challenge `before` was on, with the factor the call names chosen as the person chose it.
     */
    private fun chosen(before: SignInState?, name: String, args: Any?): MfaChallengePage? {
        val page = (before?.page as? SignInPage.MfaChallenge)?.page ?: return null
        val factor = factorOf(name, args)

        return if (factor != null && page.active != factor) {
            page.copy(active = factor, fieldError = false, webauthnFailed = false)
        } else {
            page
        }
    }

    /** The factor a challenge call names. */
    private fun factorOf(name: String, args: Any?): MfaFactor? =
        when (name) {
            "send_mfa_email_code" -> MfaFactor.EMAIL_OTP
            "verify_mfa_webauthn" -> MfaFactor.WEBAUTHN
            else -> MfaFactor.entries.firstOrNull { it.rawValue == args["factor"] }
        }

    /** A call that answers nothing, answered. */
    private fun checkDone(
        name: String,
        email: String,
        token: String,
        before: SignInState?,
        place: String,
    ) {
        val flow = model.flow ?: return
        val words = flow.words
        val sent = { key: WordingKey ->
            FormMessage(
                FormMessage.Tone.SUCCESS,
                "${words.get(key, mapOf("email" to WordValue.of(email)))} " +
                    words.get(WordingKey.DELIVERY_TIP),
            )
        }
        val expected =
            when (name) {
                "send_mfa_email_code" ->
                    chosen(before, name, calls.args)?.let {
                        SignInState(
                            SignInPage.MfaChallenge(
                                it.copy(emailOtpSent = true, fieldError = false)
                            )
                        )
                    }
                "verify_email_code" -> {
                    if (model.fields.email != email) {
                        problems += "$place: the address is not filled in on signing in"
                    }

                    SignInState(
                        SignInPage.Login(LoginPage(flow.openingView())),
                        FormMessage(
                            FormMessage.Tone.SUCCESS,
                            words.get(WordingKey.VERIFY_EMAIL_SUCCESS),
                        ),
                    )
                }
                "resend_verification_email" ->
                    before?.let { SignInState(it.page, sent(WordingKey.FORM_VERIFY_CODE_RESENT)) }
                "request_password_reset_code" ->
                    if (before?.page is SignInPage.ResetPasswordCode) {
                        SignInState(
                            SignInPage.ResetPasswordCode(ResetPasswordCodePage(email)),
                            sent(WordingKey.FORM_RESET_CODE_RESENT),
                        )
                    } else {
                        SignInState(SignInPage.ResetPasswordCode(ResetPasswordCodePage(email)))
                    }
                "reset_password_with_code" ->
                    SignInState(
                        SignInPage.ResetPasswordCode(ResetPasswordCodePage(email, updated = true))
                    )
                "verify_email" ->
                    SignInState(
                        SignInPage.VerifyEmail(
                            VerifyEmailPage(token, VerifyEmailPage.Outcome.VERIFIED)
                        )
                    )
                "resend_verification_link" ->
                    SignInState(
                        SignInPage.VerifyEmail(
                            VerifyEmailPage(token, VerifyEmailPage.Outcome.RESENT)
                        )
                    )
                "reset_password" ->
                    SignInState(
                        SignInPage.ResetPassword(
                            ResetPasswordPage(token, ResetPasswordPage.Outcome.Updated)
                        )
                    )
                else -> {
                    problems += "$place: answered nothing, which this call never does"

                    return
                }
            }

        if (model.state != expected) {
            problems += "$place: landed on ${model.state}, expected $expected"
        }
    }

    /** An invitation read or accepted: its screen with what the API answered. */
    private fun checkInvitation(name: String, token: String, result: Map<*, *>, place: String) {
        val state = model.state
        val page = (state?.page as? SignInPage.AcceptInvite)?.page
        val json = JSONObject(Json.write(result))

        if (page == null || page.refusal != null || page.token != token) {
            problems += "$place: expected the invitation, landed on $state"

            return
        }

        if (name == "get_invitation") {
            val invite = runCatching { InvitationInfo.fromJson(json) }.getOrNull()

            if (invite == null || page.invite != invite || page.accepted != null) {
                problems += "$place: expected $result on screen, landed on $state"
            }

            return
        }

        val accepted = runCatching { AcceptedInvitation.fromJson(json) }.getOrNull()

        if (accepted == null || page.accepted != accepted || state.alert != null) {
            problems += "$place: expected $result accepted, landed on $state"
        }
    }

    private companion object {
        const val RETURN_URL = "com.example.app://signed-in"

        /** Where the form's emailed links open the app, as the replay builds them. */
        const val LINK_BASE = "https://app.example.test/"

        /** The calls the sign-in screen makes, checked by where they land on it. */
        val SIGN_IN_CALLS =
            setOf(
                "sign_in_with_password",
                "request_email_code",
                "sign_in_with_email_code",
                "resolve_sso",
                "sign_in_with_sso_recovery_code",
            )

        /** The calls after which the form emails a verification code on its own. */
        val SIGNS_IN =
            setOf(
                "sign_in_with_password",
                "sign_in_with_email_code",
                "sign_in_with_sso_recovery_code",
            )

        /** The emailed link that opens the app on `path` with `token`. */
        fun link(path: String, token: String): String =
            "$LINK_BASE$path?token=${URLEncoder.encode(token, "UTF-8")}"

        /**
         * A case's answers to sign-up fields as a person types them: text as it is, a number as
         * written, a box as ticked or not.
         */
        fun typed(value: Any?): Map<String, String> =
            (value as? Map<*, *>)
                .orEmpty()
                .entries
                .mapNotNull { (key, answer) ->
                    val written =
                        when (answer) {
                            is String -> answer
                            is Boolean -> answer.toString()
                            is Number ->
                                if (answer.toDouble() % 1 == 0.0) answer.toLong().toString()
                                else answer.toString()
                            else -> null
                        }

                    written?.let { key.toString() to it }
                }
                .toMap()
    }
}
