package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectIdentity
import com.canopyio.InvitationInfo
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignupField
import com.canopyio.SignupFieldProblem
import java.util.Date
import org.json.JSONArray
import org.json.JSONObject

/**
 * A state's name as the catalog groups it, `<group>/<state>`: the screen, then what that screen
 * shows (its outcome, refusal or step), whom the API said the invitation was read as where it said
 * (`as-invitee`, `as-other`), then the message in its alert slot and whether the input checks
 * stopped it.
 */
internal fun catalogStateName(state: SignInState): String {
    val parts = pageParts(state.page).toMutableList()
    val page = (state.page as? SignInPage.AcceptInvite)?.page

    if (page != null && page.refusal == null && page.accepted == null) {
        page.invite?.signedInAsInvitee?.let { parts += if (it) "as-invitee" else "as-other" }
    }

    state.alert?.let { parts += "alert-${it.tone.name.lowercase()}" }

    if (state.invalid.isNotEmpty()) {
        parts += "invalid"
    }

    return "${catalogGroup(state.page)}/${parts.joinToString("-")}"
}

/** The group a page's states are listed under. */
internal fun catalogGroup(page: SignInPage): String =
    when (page) {
        is SignInPage.Login -> "sign-in"
        is SignInPage.Register -> "sign-up"
        is SignInPage.VerifyFirst,
        is SignInPage.VerifyEmail -> "verify"
        SignInPage.ForgotPassword,
        is SignInPage.ResetPassword,
        is SignInPage.ResetPasswordCode -> "reset"
        is SignInPage.MfaChallenge -> "second-factor"
        is SignInPage.MfaEnroll,
        is SignInPage.MfaEnrollmentCodes -> "set-up"
        is SignInPage.FinishProfile -> "profile"
        is SignInPage.AcceptInvite -> "invitation"
        is SignInPage.SignedIn -> "signed-in"
    }

private fun flag(on: Boolean, name: String): List<String> = if (on) listOf(name) else emptyList()

private fun pageParts(page: SignInPage): List<String> =
    when (page) {
        is SignInPage.Login -> {
            val login = page.page

            listOf("login", login.view.rawValue) +
                flag(login.otpSent, "sent") +
                flag(login.signupView, "signup") +
                flag(login.ssoEmail != null, "required") +
                flag(login.ssoNotFound, "not-found") +
                flag(login.ssoRecoveryOpen, "recovery") +
                flag(login.narrowing != null, "narrowed") +
                flag(login.narrowing?.ruledOutShown == true, "ruled-out")
        }
        is SignInPage.Register ->
            listOf("register") +
                flag(page.page.unavailable, "unavailable") +
                flag(page.page.problems.size == 1, "problem") +
                flag(page.page.problems.size > 1, "problems")
        is SignInPage.VerifyFirst -> listOf("code", page.page.reason.rawValue)
        is SignInPage.VerifyEmail -> listOf("link", page.page.outcome?.rawValue ?: "valid")
        SignInPage.ForgotPassword -> listOf("forgot")
        is SignInPage.ResetPassword -> {
            val outcome =
                when (val it = page.page.outcome) {
                    ResetPasswordPage.Outcome.Updated -> "updated"
                    is ResetPasswordPage.Outcome.Refused -> it.refusal.rawValue
                    null -> "valid"
                }

            listOf("link", outcome) + flag(page.page.errorField != null, "field-error")
        }
        is SignInPage.ResetPasswordCode ->
            listOf("code") +
                flag(page.page.updated, "updated") +
                flag(page.page.errorField != null, "field-error")
        is SignInPage.MfaChallenge -> {
            val challenge = page.page

            listOf(challenge.active.rawValue) +
                flag(challenge.factors.size > 1, "choice") +
                flag(challenge.emailOtpSent, "sent") +
                flag(challenge.fieldError, "refused") +
                flag(challenge.webauthnFailed, "failed") +
                flag(challenge.ended, "ended")
        }
        is SignInPage.MfaEnroll -> {
            val enroll = page.page

            listOf("enroll", enroll.active.rawValue) +
                flag(enroll.factors.size > 1, "choice") +
                flag(
                    enroll.active == MfaEnrollmentFactor.TOTP && enroll.totp == null,
                    "no-secret",
                ) +
                flag(enroll.webauthnFailed, "failed") +
                flag(enroll.expired, "expired") +
                flag(enroll.appNotOpened, "app-not-opened")
        }
        is SignInPage.MfaEnrollmentCodes -> {
            val codes = page.page
            val next =
                when (codes.next) {
                    is AfterCodes.SignedIn -> "then-signed-in"
                    is AfterCodes.Profile -> "then-profile"
                }

            listOf("codes", next) +
                flag(codes.verify, "verified") +
                flag(codes.ackError, "unticked")
        }
        is SignInPage.FinishProfile ->
            listOf("finish") +
                flag(page.page.verify, "verified") +
                flag(page.page.problems.isNotEmpty(), "problems")
        is SignInPage.AcceptInvite -> inviteParts(page.page)
        is SignInPage.SignedIn -> listOf("done")
    }

private fun inviteParts(page: AcceptInvitePage): List<String> {
    page.refusal?.let {
        return listOf("refused", it.rawValue)
    }

    val invite = page.invite ?: return listOf("unread")

    if (page.accepted != null) {
        return listOf("accepted", invite.intent.rawValue)
    }

    val proofs = invite.proofMethods.map { it.rawValue }.sorted().joinToString("+")

    return listOf(invite.intent.rawValue, proofs) +
        flag(page.preferPassword, "password") +
        flag(page.errorField != null, "field-error") +
        flag(page.problems.isNotEmpty(), "problems")
}

/**
 * The states of the sign-up, verification, reset, profile, invitation and signed-in screens, as the
 * iOS catalog lists them, each named by [catalogStateName], with a variant after `~` where one
 * state is shown more than one way.
 */
internal class CatalogStates(
    private val base: JSONObject,
    private val words: Words,
) {
    val entries: MutableList<CatalogEntry.Screen> = mutableListOf()

    /** The configuration with `changes` over the recorded one, on a device that runs passkeys. */
    private fun config(changes: Map<String, Any?> = emptyMap()): DirectAuthConfig {
        val json = JSONObject(base.toString())

        json.put("native_passkeys_available", true)
        changes.forEach { (key, value) -> json.put(key, value ?: JSONObject.NULL) }

        return DirectAuthConfig.fromJson(json)
    }

    private fun add(
        state: SignInState,
        config: DirectAuthConfig,
        variant: String? = null,
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
        signedInEmail: String? = null,
        showsCancel: Boolean = false,
        returnUrl: Boolean = true,
    ) {
        val name = catalogStateName(state)
        // The address an invitation is for, as the form fills it in on arriving.
        val invited = (state.page as? SignInPage.AcceptInvite)?.page?.invite?.email
        val shown =
            if (invited != null && fields.email.isEmpty()) fields.copy(email = invited) else fields

        entries +=
            CatalogEntry.Screen(
                variant?.let { "$name~$it" } ?: name,
                state,
                shown,
                activity?.let { Activity(it) },
                config,
                returnUrl = returnUrl,
                showsCancel = showsCancel,
                signedInEmail = signedInEmail,
                now = NOW,
            )
    }

    private fun refusal(code: String, status: Int = 400): FormMessage =
        words.refusal(CanopyError.Refused(code, null, status, null, null))

    private fun identity(): DirectIdentity =
        DirectIdentity.fromJson(
            JSONObject()
                .put("id", "00000000-0000-4000-8000-000000000001")
                .put("email", EMAIL)
                .put("first_name", "Ada")
                .put("last_name", "Lovelace")
        )

    private fun problems(vararg keys: String): List<SignupFieldProblem> = keys.map {
        SignupFieldProblem.fromJson(
            JSONObject().put("key", it).put("code", "required").put("message", "")
        )
    }

    /** The configuration with the branding's `links` and `attribution` set. */
    private fun branded(links: Map<String, String>, attribution: Boolean): DirectAuthConfig {
        val branding = JSONObject(base.optJSONObject("branding")?.toString() ?: "{}")

        links.forEach { (key, address) -> branding.put(key, address) }
        branding.put("attribution", attribution)

        return config(mapOf("branding" to branding))
    }

    /** The configuration whose branding carries every footer link and the mark. */
    fun everyFooter(): DirectAuthConfig = branded(FOOTER_LINKS, attribution = true)

    /**
     * `state` with the footer under its card: every link and the mark, some links alone, the mark
     * alone, and addresses the API would not take, which draw nothing.
     */
    private fun footers(state: SignInState) {
        add(state, branded(FOOTER_LINKS, attribution = true), variant = "footer")
        add(
            state,
            branded(mapOf("terms_url" to FOOTER_LINKS.getValue("terms_url")), attribution = false),
            variant = "footer-terms",
        )
        add(state, branded(FOOTER_LINKS, attribution = false), variant = "footer-links")
        add(state, branded(emptyMap(), attribution = true), variant = "footer-attribution")
        add(
            state,
            branded(
                mapOf(
                    "support_url" to "help@example.test",
                    "terms_url" to "http://example.test/terms",
                ),
                attribution = false,
            ),
            variant = "footer-refused",
        )
    }

    fun build(): List<CatalogEntry.Screen> {
        signIn()
        signUp()
        verify()
        reset()
        secondFactor()
        setUp()
        profile()
        invitation()
        signedIn()

        return entries
    }

    private fun signIn() {
        val providers = JSONArray(PROVIDERS.map { provider(it) })
        val password = config(mapOf("allow_self_signup" to true))
        val everyWay =
            config(
                mapOf(
                    "allow_self_signup" to true,
                    "email_otp_login_enabled" to true,
                    "passkey_login_enabled" to true,
                    "social_providers" to providers,
                )
            )
        val code =
            config(
                mapOf(
                    "password_login_enabled" to false,
                    "email_otp_login_enabled" to true,
                    "allow_self_signup" to true,
                )
            )
        val providersOnly =
            config(
                mapOf(
                    "password_login_enabled" to false,
                    "sso_login_enabled" to false,
                    "social_providers" to providers,
                )
            )
        val sso = config(mapOf("password_login_enabled" to false, "allow_self_signup" to false))
        val nothing =
            config(
                mapOf(
                    "password_login_enabled" to false,
                    "email_otp_login_enabled" to false,
                    "passkey_login_enabled" to false,
                    "sso_login_enabled" to false,
                    "allow_self_signup" to false,
                    "social_providers" to JSONArray(),
                )
            )
        val typed = FormFields(email = EMAIL, password = "correct horse")
        val withEmail = FormFields(email = EMAIL)
        val login = { page: LoginPage, alert: FormMessage? ->
            SignInState(SignInPage.Login(page), alert)
        }
        val passwordPage = LoginPage(LoginView.PASSWORD)

        add(login(passwordPage, null), password)
        add(login(passwordPage, null), everyWay, variant = "every-way")
        footers(login(passwordPage, null))
        add(
            login(passwordPage, null),
            password,
            variant = "busy",
            fields = typed,
            activity = FormAction.SignInWithPassword,
        )
        add(
            login(passwordPage, refusal("auth.invalid_credentials", status = 401)),
            password,
            fields = typed,
        )
        add(
            login(
                passwordPage,
                FormMessage(FormMessage.Tone.SUCCESS, words.get(WordingKey.RESET_PASSWORD_SUCCESS)),
            ),
            password,
        )
        add(
            SignInState(
                SignInPage.Login(passwordPage),
                invalid =
                    listOf(
                        InvalidInput(
                            FieldKey.EMAIL,
                            InputProblem.FORMAT,
                            FormAction.SignInWithPassword,
                        )
                    ),
            ),
            password,
            fields = FormFields(email = "ada"),
        )
        add(
            login(
                LoginPage(
                    LoginView.PASSWORD,
                    narrowing = Narrowing(listOf("password"), ssoAvailable = false),
                ),
                null,
            ),
            everyWay,
            fields = withEmail,
        )
        add(
            login(
                LoginPage(
                    LoginView.PASSWORD,
                    narrowing =
                        Narrowing(listOf("email_otp"), ssoAvailable = false, ruledOutShown = true),
                ),
                FormMessage(
                    FormMessage.Tone.ERROR,
                    words.get(
                        WordingKey.REFUSALS_METHOD_NOT_ALLOWED_USE,
                        mapOf(
                            "methods" to WordValue.of(words.get(WordingKey.LOGIN_WAYS_EMAIL_OTP))
                        ),
                    ),
                ),
            ),
            everyWay,
            fields = withEmail,
        )

        add(login(LoginPage(LoginView.CODE), null), code)
        add(login(LoginPage(LoginView.CODE), refusal("auth.rate_limited", status = 429)), code)
        add(login(LoginPage(LoginView.CODE, otpSent = true), null), code, fields = withEmail)
        add(
            login(
                LoginPage(LoginView.CODE, otpSent = true),
                refusal("auth.email_otp_login_invalid"),
            ),
            code,
            fields = withEmail,
        )

        add(login(LoginPage(LoginView.PROVIDERS), null), providersOnly)
        add(login(LoginPage(LoginView.SSO), null), sso)
        add(
            login(LoginPage(LoginView.SSO), null),
            sso,
            variant = "checking",
            fields = withEmail,
            activity = FormAction.ContinueWithSso,
        )
        add(login(LoginPage(LoginView.SSO, ssoNotFound = true), null), sso, fields = withEmail)
        add(login(LoginPage(LoginView.SSO, ssoEmail = EMAIL), null), sso, fields = withEmail)
        add(
            login(LoginPage(LoginView.SSO, ssoEmail = EMAIL, ssoNotFound = true), null),
            sso,
            fields = withEmail,
        )
        add(
            login(LoginPage(LoginView.SSO, ssoEmail = EMAIL, ssoRecoveryOpen = true), null),
            sso,
            fields = withEmail,
        )
        add(
            login(LoginPage(LoginView.SSO, ssoRecoveryOpen = true), null),
            sso,
            fields = withEmail,
        )

        // What only the Android host shows: the app's own Cancel, an app with no return address
        // (no single sign-on or social buttons), and an Environment offering no way to sign in.
        add(login(passwordPage, null), password, variant = "cancel", showsCancel = true)
        add(login(passwordPage, null), everyWay, variant = "no-return-url", returnUrl = false)
        add(login(LoginPage(LoginView.SSO), null), nothing, variant = "nothing")
    }

    private fun signUp() {
        val open = config(mapOf("allow_self_signup" to true, "signup_fields" to everyKind()))
        val few =
            config(
                mapOf(
                    "allow_self_signup" to true,
                    "social_providers" to JSONArray(PROVIDERS.take(2).map { provider(it) }),
                )
            )
        val closed = config(mapOf("allow_self_signup" to false))
        val register = { page: RegisterPage -> SignInState(SignInPage.Register(page)) }

        add(register(RegisterPage()), open)
        add(register(RegisterPage()), few, variant = "providers")
        add(
            register(RegisterPage()),
            open,
            variant = "busy",
            fields = FormFields(email = EMAIL, password = "correct horse", firstName = "Ada"),
            activity = FormAction.SubmitSignUp,
        )
        add(
            SignInState(
                SignInPage.Register(RegisterPage()),
                refusal("auth.password_breached"),
            ),
            open,
        )
        add(register(RegisterPage(problems = problems("company"))), open)
        add(register(RegisterPage(problems = problems("company", "terms"))), open)
        add(register(RegisterPage(unavailable = true)), closed)
    }

    private fun verify() {
        val flow = config()

        for (reason in listOf(VerifyFirstPage.Reason.SIGN_IN, VerifyFirstPage.Reason.SIGN_UP)) {
            val page = SignInState(SignInPage.VerifyFirst(VerifyFirstPage(EMAIL, reason)))

            add(page, flow)
            add(page.copy(alert = refusal("auth.email_verification_code_invalid")), flow)
        }

        add(
            SignInState(
                SignInPage.VerifyFirst(VerifyFirstPage(EMAIL, VerifyFirstPage.Reason.SIGN_UP)),
                FormMessage(
                    FormMessage.Tone.SUCCESS,
                    "${words.get(WordingKey.FORM_VERIFY_CODE_RESENT, mapOf("email" to WordValue.of(EMAIL)))} " +
                        words.get(WordingKey.DELIVERY_TIP),
                ),
            ),
            flow,
        )

        for (outcome in
            listOf(
                null,
                VerifyEmailPage.Outcome.VERIFIED,
                VerifyEmailPage.Outcome.INVALID,
                VerifyEmailPage.Outcome.EXPIRED,
                VerifyEmailPage.Outcome.REPLACED,
            )) {
            add(SignInState(SignInPage.VerifyEmail(VerifyEmailPage("link", outcome))), flow)
        }

        add(
            SignInState(
                SignInPage.VerifyEmail(VerifyEmailPage("link")),
                refusal("server_error", status = 500),
            ),
            flow,
        )
    }

    private fun reset() {
        val flow = config()

        add(SignInState(SignInPage.ForgotPassword), flow)
        add(SignInState(SignInPage.ForgotPassword, refusal("auth.rate_limited", 429)), flow)
        add(SignInState(SignInPage.ResetPassword(ResetPasswordPage("link"))), flow)
        add(
            SignInState(
                SignInPage.ResetPassword(ResetPasswordPage("link")),
                refusal("auth.password_breached"),
            ),
            flow,
        )

        for (refusal in
            listOf(
                LinkRefusal.INVALID,
                LinkRefusal.EXPIRED,
                LinkRefusal.USED,
                LinkRefusal.REPLACED,
            )) {
            add(
                SignInState(
                    SignInPage.ResetPassword(
                        ResetPasswordPage("link", ResetPasswordPage.Outcome.Refused(refusal))
                    )
                ),
                flow,
            )
        }

        val code = ResetPasswordCodePage(EMAIL)
        val state = { page: ResetPasswordCodePage, alert: FormMessage? ->
            SignInState(SignInPage.ResetPasswordCode(page), alert)
        }

        add(state(code, null), flow)
        add(state(code, refusal("auth.rate_limited", 429)), flow)
        add(
            state(code.copy(errorField = ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD), null),
            flow,
        )
        add(
            state(
                code.copy(errorField = ResetPasswordCodePage.ErrorField.CODE),
                refusal("auth.password_reset_code_invalid"),
            ),
            flow,
        )
        add(state(code.copy(updated = true), null), flow)
    }

    private fun secondFactor() {
        val flow = config(mapOf("mfa_trusted_device_days" to 30))
        // A device, or an Environment, that cannot run a security key or passkey for this app.
        val noKeys =
            config(mapOf("mfa_trusted_device_days" to 30, "native_passkeys_available" to false))
        val every =
            listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP, MfaFactor.EMAIL_OTP, MfaFactor.RECOVERY_CODE)
        val challenge = { active: MfaFactor, factors: List<MfaFactor> ->
            MfaChallengePage("challenge", factors, active)
        }
        val shown = { page: MfaChallengePage, alert: FormMessage? ->
            SignInState(SignInPage.MfaChallenge(page), alert)
        }
        val codeRefused = refusal("auth.mfa_code_invalid")

        add(shown(challenge(MfaFactor.TOTP, listOf(MfaFactor.TOTP)), null), flow)
        add(shown(challenge(MfaFactor.TOTP, every), null), flow)
        add(
            shown(
                challenge(MfaFactor.TOTP, every).copy(fieldError = true, emailOtpSent = true),
                codeRefused,
            ),
            flow,
        )
        add(
            shown(
                challenge(MfaFactor.TOTP, listOf(MfaFactor.TOTP)).copy(ended = true),
                refusal("auth.mfa_challenge_locked", status = 423),
            ),
            flow,
        )
        add(shown(challenge(MfaFactor.EMAIL_OTP, every), null), flow)
        add(shown(challenge(MfaFactor.EMAIL_OTP, every).copy(emailOtpSent = true), null), flow)
        add(
            shown(
                challenge(MfaFactor.EMAIL_OTP, every).copy(emailOtpSent = true),
                refusal("auth.rate_limited", status = 429),
            ),
            flow,
        )
        add(
            shown(
                challenge(MfaFactor.EMAIL_OTP, every).copy(emailOtpSent = true, fieldError = true),
                codeRefused,
            ),
            flow,
        )
        add(shown(challenge(MfaFactor.RECOVERY_CODE, every), null), flow)
        add(
            shown(
                challenge(MfaFactor.RECOVERY_CODE, every)
                    .copy(emailOtpSent = true, fieldError = true),
                codeRefused,
            ),
            flow,
        )
        add(shown(challenge(MfaFactor.WEBAUTHN, every), null), flow)
        add(
            shown(challenge(MfaFactor.WEBAUTHN, every), null),
            flow,
            variant = "waiting",
            activity = FormAction.VerifyMfaWebAuthn,
        )
        add(shown(challenge(MfaFactor.WEBAUTHN, every).copy(webauthnFailed = true), null), flow)
        // A challenge that offers only a key the device cannot use: the way back, and why.
        add(
            shown(challenge(MfaFactor.WEBAUTHN, emptyList()), null),
            noKeys,
            variant = "unsupported",
        )
    }

    private fun setUp() {
        val flow = config()
        val noKeys = config(mapOf("native_passkeys_available" to false))
        val totp =
            MfaEnrollmentTotp.fromJson(
                JSONObject().put("otpauth_uri", OTPAUTH).put("manual_entry_key", "JBSWY3DPEHPK3PXP")
            )
        val enroll = { active: MfaEnrollmentFactor, factors: List<MfaEnrollmentFactor> ->
            MfaEnrollPage(
                "enrollment",
                factors,
                if (active == MfaEnrollmentFactor.TOTP) totp else null,
                active,
            )
        }
        val shown = { page: MfaEnrollPage -> SignInState(SignInPage.MfaEnroll(page)) }
        val both = listOf(MfaEnrollmentFactor.TOTP, MfaEnrollmentFactor.WEBAUTHN)
        val onlyTotp = listOf(MfaEnrollmentFactor.TOTP)
        val onlyKey = listOf(MfaEnrollmentFactor.WEBAUTHN)

        add(shown(enroll(MfaEnrollmentFactor.TOTP, onlyTotp)), flow)
        add(shown(enroll(MfaEnrollmentFactor.TOTP, both)), flow)
        add(
            SignInState(
                SignInPage.MfaEnroll(enroll(MfaEnrollmentFactor.TOTP, onlyTotp)),
                refusal("auth.mfa_code_invalid"),
            ),
            flow,
        )
        add(shown(enroll(MfaEnrollmentFactor.TOTP, onlyTotp).copy(appNotOpened = true)), flow)
        add(shown(enroll(MfaEnrollmentFactor.TOTP, both).copy(expired = true)), flow)
        add(shown(enroll(MfaEnrollmentFactor.WEBAUTHN, onlyKey)), flow)
        add(shown(enroll(MfaEnrollmentFactor.WEBAUTHN, both)), flow)
        add(shown(enroll(MfaEnrollmentFactor.WEBAUTHN, onlyKey).copy(webauthnFailed = true)), flow)
        // Only a key is offered, on a device that cannot add one: why, and the way back.
        add(shown(enroll(MfaEnrollmentFactor.WEBAUTHN, onlyKey)), noKeys, variant = "unsupported")

        val signedIn = SignedInStep(identity(), null, RECOVERY_CODES, null)

        add(
            SignInState(
                SignInPage.MfaEnrollmentCodes(
                    MfaEnrollmentCodesPage(AfterCodes.SignedIn(signedIn), verify = true)
                )
            ),
            flow,
        )
        add(
            SignInState(
                SignInPage.MfaEnrollmentCodes(
                    MfaEnrollmentCodesPage(
                        AfterCodes.SignedIn(signedIn),
                        verify = true,
                        ackError = true,
                    )
                )
            ),
            flow,
        )
    }

    private fun profile() {
        val flow = config()
        val fields =
            listOf(
                    JSONObject()
                        .put("key", "company")
                        .put("type", "short_text")
                        .put("required", true)
                        .put("label", "Company")
                        .put("help_text", "Where you work")
                        .put("person_can_see", true)
                        .put("max_length", 80),
                    JSONObject()
                        .put("key", "terms")
                        .put("type", "checkbox")
                        .put("required", true)
                        .put("label", "I accept the [terms](https://example.test/terms)")
                        .put("person_can_see", true),
                )
                .map { SignupField.fromJson(it) }
        val hold = ProfileHold("hold", fields, "", identity(), null)
        val finish = { page: FinishProfilePage, alert: FormMessage? ->
            SignInState(SignInPage.FinishProfile(page), alert)
        }

        add(finish(FinishProfilePage(hold, verify = false), null), flow)
        add(finish(FinishProfilePage(hold, verify = true), null), flow)
        add(finish(FinishProfilePage(hold, verify = false), refusal("server_error", 500)), flow)
        add(
            finish(
                FinishProfilePage(hold, verify = false, problems = problems("company", "terms")),
                null,
            ),
            flow,
        )
    }

    private fun invitation() {
        val flow = config()
        val inviteEmail = "grace@example.test"
        val later = "2030-01-01T00:00:00.000Z"
        val invite = { change: JSONObject.() -> Unit ->
            val json =
                JSONObject()
                    .put("email", inviteEmail)
                    .put("intent", "activate")
                    .put("organization_name", JSONObject.NULL)
                    .put("node_name", JSONObject.NULL)
                    .put("role_name", JSONObject.NULL)
                    .put("effective_from", JSONObject.NULL)
                    .put("effective_to", JSONObject.NULL)
                    .put("inviter_name", "Ada Lovelace")
                    .put("proof_methods", JSONArray(listOf("session")))
                    .put("first_name", "Grace")
                    .put("last_name", "Hopper")
                    .put("app_name", "Analytical Engine")
                    .put("inviter_email", JSONObject.NULL)
                    .put("requires_sso", false)
                    .put(
                        "signup_fields",
                        JSONArray(
                            listOf(
                                builtIn("first_name", true),
                                builtIn("last_name", false),
                                builtIn("email", true),
                                builtIn("password", true),
                            )
                        ),
                    )

            json.change()
            InvitationInfo.fromJson(json)
        }
        val grant = { proofs: List<String>, readAsInvitee: Boolean? ->
            invite {
                put("signed_in_as_invitee", readAsInvitee ?: JSONObject.NULL)
                put("intent", "grant")
                put("organization_name", "Initrode")
                put("role_name", "Member")
                put("effective_from", later)
                put("proof_methods", JSONArray(proofs))
                put("signup_fields", JSONObject.NULL)
            }
        }
        val page = { info: InvitationInfo, change: AcceptInvitePage.() -> AcceptInvitePage ->
            SignInState(SignInPage.AcceptInvite(AcceptInvitePage("invite", info).change()))
        }
        val same: AcceptInvitePage.() -> AcceptInvitePage = { this }
        val activate = invite {}
        val typed = FormFields(firstName = "Grace", lastName = "Hopper")
        val mismatch = page(activate) { copy(errorField = PasswordField.CONFIRM_PASSWORD) }

        add(page(activate, same), flow, fields = typed)
        add(mismatch, flow, fields = typed)
        add(mismatch.copy(alert = refusal("auth.password_breached")), flow, fields = typed)
        add(page(activate) { copy(problems = problems("first_name")) }, flow)
        add(
            page(
                invite {
                    put("intent", "password_reset")
                    put("signup_fields", JSONObject.NULL)
                },
                same,
            ),
            flow,
        )
        add(
            page(
                invite {
                    put("intent", "add_to_app")
                    put("proof_methods", JSONArray(listOf("password", "session")))
                    put("signup_fields", JSONObject.NULL)
                },
                same,
            ),
            flow,
        )
        add(
            page(
                invite {
                    put("intent", "add_to_app")
                    put("signup_fields", JSONObject.NULL)
                },
                same,
            ),
            flow,
        )

        val both = grant(listOf("password", "session"), null)
        val bothAsOther = grant(listOf("password", "session"), false)

        add(page(both, same), flow)
        add(page(bothAsOther, same), flow, signedInEmail = EMAIL)
        add(page(bothAsOther) { copy(preferPassword = true) }, flow, signedInEmail = EMAIL)
        add(
            page(grant(listOf("password", "session"), true), same),
            flow,
            signedInEmail = inviteEmail,
        )
        add(page(both) { copy(errorField = PasswordField.PASSWORD) }, flow)
        add(page(grant(listOf("session"), null), same), flow)
        add(page(grant(listOf("session"), false), same), flow, signedInEmail = EMAIL)
        add(page(grant(listOf("session"), true), same), flow, signedInEmail = inviteEmail)

        for (refusal in InviteRefusal.entries) {
            add(
                SignInState(
                    SignInPage.AcceptInvite(
                        AcceptInvitePage(
                            "invite",
                            refusal = refusal,
                            endedAt =
                                if (refusal == InviteRefusal.WINDOW_ENDED)
                                    "2026-01-01T00:00:00.000Z"
                                else null,
                        )
                    )
                ),
                flow,
            )
        }

        add(SignInState(SignInPage.AcceptInvite(AcceptInvitePage("invite"))), flow)

        val accepted =
            AcceptedInvitation.fromJson(
                JSONObject()
                    .put("intent", "activate")
                    .put("app_name", "Analytical Engine")
                    .put("organization_name", JSONObject.NULL)
                    .put("node_name", JSONObject.NULL)
                    .put("role_name", JSONObject.NULL)
                    .put("effective_from", JSONObject.NULL)
                    .put("already_member", false)
            )

        add(page(activate) { copy(accepted = accepted) }, flow)
    }

    private fun signedIn() {
        add(SignInState(SignInPage.SignedIn(identity())), config())
    }

    companion object {
        /** The moment invitation states are drawn at, so a start date is to come or past. */
        val NOW: Date = Date(1_800_000_000_000L)

        const val EMAIL: String = "ada@example.test"

        private const val OTPAUTH =
            "otpauth://totp/Example:ada%40example.test?secret=JBSWY3DPEHPK3PXP&issuer=Example"

        val RECOVERY_CODES: List<String> =
            listOf(
                "7KD2-9QWE",
                "M3XP-4LZA",
                "QH8R-2VNC",
                "TY6B-1JKS",
                "WE5F-8PMD",
                "ZC4N-7GHT",
                "B2LQ-6RXU",
                "DF9V-3SWY",
                "HJ1K-5TAE",
                "NP7M-0CBZ",
            )

        private val FOOTER_LINKS =
            mapOf(
                "support_url" to "mailto:help@example.test",
                "terms_url" to "https://example.test/terms",
                "privacy_url" to "https://example.test/privacy",
            )

        private val PROVIDERS =
            listOf(
                Triple("google", "google", "Google"),
                Triple("github", "github", "GitHub"),
                Triple("microsoft", "microsoft", "Microsoft"),
                Triple("apple", "apple", "Apple"),
                Triple("acme", "oidc", "Acme SSO"),
            )

        private fun provider(it: Triple<String, String, String>): JSONObject =
            JSONObject().put("slug", it.first).put("kind", it.second).put("display_name", it.third)

        private fun builtIn(key: String, required: Boolean): JSONObject =
            JSONObject().put("key", key).put("type", "built_in").put("required", required)

        private fun own(
            key: String,
            type: String,
            required: Boolean = false,
            more: Map<String, Any> = emptyMap(),
        ): JSONObject {
            val json =
                JSONObject()
                    .put("key", key)
                    .put("type", type)
                    .put("required", required)
                    .put("label", key.replaceFirstChar { it.uppercase() })
                    .put("person_can_see", true)

            more.forEach { (name, value) -> json.put(name, value) }

            return json
        }

        /** One field of every kind the Environment can ask at sign-up. */
        fun everyKind(): JSONArray =
            JSONArray(
                listOf(
                    builtIn("first_name", true),
                    builtIn("last_name", false),
                    builtIn("email", true),
                    own(
                        "company",
                        "short_text",
                        required = true,
                        more = mapOf("max_length" to 80, "help_text" to "Where you work"),
                    ),
                    builtIn("password", true),
                    own("about", "long_text", more = mapOf("max_length" to 500)),
                    own(
                        "team",
                        "dropdown",
                        more =
                            mapOf(
                                "choices" to
                                    JSONArray(
                                        listOf(
                                            JSONObject()
                                                .put("value", "eng")
                                                .put("label", "Engineering"),
                                            JSONObject()
                                                .put("value", "ops")
                                                .put("label", "Operations"),
                                        )
                                    )
                            ),
                    ),
                    own("seats", "number", more = mapOf("min" to 1, "max" to 50)),
                    own(
                        "terms",
                        "checkbox",
                        required = true,
                        more = mapOf("label" to "I accept the [terms](https://example.test/terms)"),
                    ),
                )
            )
    }
}
