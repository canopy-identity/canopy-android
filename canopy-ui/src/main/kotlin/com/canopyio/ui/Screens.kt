package com.canopyio.ui

import com.canopyio.DirectAuthConfig
import com.canopyio.DirectIdentity

/**
 * What the person has typed. The address is kept while the form moves between screens; every other
 * value is kept only while its screen stays up.
 */
internal data class FormFields(
    val email: String = "",
    /** The password the person holds now, which a change form asks for beside a new one. */
    val currentPassword: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val code: String = "",
    val firstName: String = "",
    val lastName: String = "",
    /**
     * The answers to the Environment's own sign-up fields, by key, as typed: text, a choice's
     * value, a number as typed, a ticked box as [TICKED].
     */
    val profile: Map<String, String> = emptyMap(),
    /** The name a second factor being set up is given. */
    val factorLabel: String = "",
    /** "Remember this device" is ticked. */
    val rememberDevice: Boolean = false,
    /** The recovery codes' acknowledgement is ticked. */
    val acknowledged: Boolean = false,
    /** "Sign out this device too" is ticked. */
    val includeThisDevice: Boolean = false,
) {
    /** The value typed into the field `key`. */
    operator fun get(key: FieldKey): String =
        when (key) {
            FieldKey.Email -> email
            FieldKey.Password -> password
            FieldKey.ConfirmPassword -> confirmPassword
            FieldKey.Code -> code
            FieldKey.FirstName -> firstName
            FieldKey.LastName -> lastName
            is FieldKey.Profile -> profile[key.key] ?: ""
            FieldKey.FactorLabel -> factorLabel
            FieldKey.Acknowledgement -> if (acknowledged) TICKED else ""
            FieldKey.RememberDevice -> if (rememberDevice) TICKED else ""
            FieldKey.CurrentPassword -> currentPassword
            FieldKey.IncludeThisDevice -> if (includeThisDevice) TICKED else ""
        }

    /** Whether the sign-up box `key` names is ticked. */
    fun checked(key: FieldKey): Boolean = this[key] == TICKED

    /** These values with `value` typed into the field `key`. */
    fun with(key: FieldKey, value: String): FormFields =
        when (key) {
            FieldKey.Email -> copy(email = value)
            FieldKey.Password -> copy(password = value)
            FieldKey.ConfirmPassword -> copy(confirmPassword = value)
            FieldKey.Code -> copy(code = value)
            FieldKey.FirstName -> copy(firstName = value)
            FieldKey.LastName -> copy(lastName = value)
            is FieldKey.Profile -> copy(profile = profile + (key.key to value))
            FieldKey.FactorLabel -> copy(factorLabel = value)
            FieldKey.Acknowledgement -> copy(acknowledged = value == TICKED)
            FieldKey.RememberDevice -> copy(rememberDevice = value == TICKED)
            FieldKey.CurrentPassword -> copy(currentPassword = value)
            FieldKey.IncludeThisDevice -> copy(includeThisDevice = value == TICKED)
        }

    /**
     * The values that survive the screen being drawn again after an answer: what the web form keeps
     * (the address, the names and answers), not the passwords or codes it reads from the fields
     * once.
     */
    fun forgetSecrets(): FormFields = forgetPasswords().copy(code = "")

    /** The passwords alone: a refusal that is not about the code leaves the code typed. */
    fun forgetPasswords(): FormFields =
        copy(currentPassword = "", password = "", confirmPassword = "")

    /** Everything but the address, for a new screen. */
    fun keepOnlyEmail(): FormFields = FormFields(email = email)

    companion object {
        /** What a ticked sign-up checkbox holds. */
        const val TICKED: String = "true"
    }
}

/**
 * What the form is doing while a request is out: the action pressed, and whether it is still
 * solving the CAPTCHA before sending it.
 */
internal data class Activity(val action: FormAction, val solvingCaptcha: Boolean = false)

/**
 * What every describer shares, the sign-in form's and the account form's: the words, the request
 * out, and the field, button and link builders that read them.
 */
internal interface Describing {
    val words: Words

    /** The request out, if any. */
    val activity: Activity?

    /** What the button for `action` says while it is busy, when it says more than a spinner. */
    fun busyLabel(action: FormAction): String?

    fun t(key: WordingKey, vars: WordVars = emptyMap()): String = words.get(key, vars)

    /**
     * A text or code field, disabled while a request is out, read aloud by its label and described
     * by its error and its lines.
     */
    fun field(
        key: FieldKey,
        role: FieldRole,
        label: String,
        placeholder: String? = null,
        hint: String? = null,
        note: String? = null,
        error: String? = null,
        optional: String? = null,
        readOnly: Boolean = false,
        maxLength: Int? = null,
        under: LinkBlock? = null,
        submit: FormAction? = null,
    ): FieldBlock =
        FieldBlock(
            key = key,
            role = role,
            label = label,
            placeholder = placeholder,
            hint = hint,
            note = note,
            error = error,
            optional = optional,
            readOnly = readOnly,
            disabled = activity != null,
            maxLength = maxLength,
            reveal =
                if (role.secure) RevealControl(t(WordingKey.SHELL_SHOW), t(WordingKey.SHELL_HIDE))
                else null,
            under = under,
            submit = submit,
            accessibilityLabel = Screens.spoken(label, optional),
            accessibilityHint = Screens.described(error, hint, note),
        )

    /**
     * A button: busy when it is the one pressed, and, like every button, not pressable while a
     * request is out.
     */
    fun button(
        label: String,
        action: FormAction,
        style: ButtonStyle = ButtonStyle.PRIMARY,
        isMain: Boolean = true,
        mark: ProviderMark? = null,
        icon: FormIcon? = null,
    ): ButtonBlock {
        val busy = activity?.action == action

        return ButtonBlock(
            label = label,
            action = action,
            style = style,
            isMain = isMain,
            mark = mark,
            icon = icon,
            busy = busy,
            busyLabel = if (busy) busyLabel(action) else null,
            disabled = activity != null,
            accessibilityLabel = label,
        )
    }

    /**
     * A link. Links stay live while a request is out, as the hosted page's do; one pressed then
     * does nothing, as every action does.
     */
    fun link(label: String, action: FormAction, back: Boolean = false): LinkBlock =
        LinkBlock(label, action, back, label)
}

/**
 * The describers: one pure function per screen, from the state, the configuration, the words, what
 * has been typed and what the device and the app allow, to the [ScreenContent] the views draw. Each
 * mirrors the web form's function of the same name.
 */
internal class Screens(
    val flow: SignInFlow,
    val fields: FormFields,
    /** The request out, if any. */
    override val activity: Activity? = null,
    /** The app asked for a Cancel control. */
    val showsCancel: Boolean = false,
    /** Who the client holds a session for now, which an invitation for someone else names. */
    val signedInEmail: String? = null,
    /** The time now, which decides whether an invitation's access has started. */
    val now: java.util.Date = java.util.Date(),
) : Describing {
    override val words: Words
        get() = flow.words

    val config: DirectAuthConfig
        get() = flow.config

    val ways: SignInWays
        get() = flow.ways

    /** The screen for `state`. */
    fun describe(state: SignInState): ScreenContent {
        val content =
            when (val page = state.page) {
                is SignInPage.Login -> login(page.page, state.alert)
                is SignInPage.Register -> register(page.page, state.alert)
                is SignInPage.VerifyFirst -> verifyFirst(page.page, state.alert)
                is SignInPage.VerifyEmail -> verifyEmail(page.page, state.alert)
                SignInPage.ForgotPassword -> forgotPassword(state.alert)
                is SignInPage.ResetPassword -> resetPassword(page.page, state.alert)
                is SignInPage.ResetPasswordCode -> resetPasswordCode(page.page, state.alert)
                is SignInPage.FinishProfile -> finishProfile(page.page, state.alert)
                is SignInPage.AcceptInvite -> acceptInvite(page.page, state.alert)
                is SignInPage.SignedIn -> signedIn(page.identity)
                is SignInPage.MfaChallenge -> mfaChallenge(page.page, state.alert)
                is SignInPage.MfaEnroll -> mfaEnroll(page.page, state.alert)
                is SignInPage.MfaEnrollmentCodes -> recoveryCodes(page.page, state.alert)
            }

        return marked(content, state.invalid)
            .copy(
                cancel = cancel(t(WordingKey.COMMON_CANCEL)),
                footer = FormFooter.of(config.branding, words),
            )
    }

    /** The signed-in screen, from the last step until the app moves on. */
    private fun signedIn(identity: DirectIdentity): ScreenContent =
        ScreenContent(
            heading =
                t(WordingKey.PROFILE_SIGNED_IN_AS, mapOf("email" to WordValue.of(identity.email))),
            mark = ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS),
        )

    /** The Cancel control, when the app asked for one. */
    fun cancel(label: String): LinkBlock? =
        if (showsCancel) link(label, FormAction.Cancel) else null

    /** What a busy button says: the CAPTCHA being solved, or the address being checked. */
    override fun busyLabel(action: FormAction): String? {
        if (activity?.solvingCaptcha == true) {
            return t(WordingKey.CAPTCHA_VERIFYING)
        }

        return when (action) {
            FormAction.ContinueWithSso -> t(WordingKey.LOGIN_CHECKING_EMAIL)
            FormAction.VerifyMfaWebAuthn -> t(WordingKey.MFA_CHALLENGE_WEBAUTHN_WAITING)
            FormAction.EnrollWebAuthn -> t(WordingKey.MFA_ENROLL_WEBAUTHN_WAITING)
            else -> null
        }
    }

    companion object {
        /** A label as a screen reader says it, with the word that marks it optional. */
        fun spoken(label: String, optional: String?): String =
            if (optional == null) label else "$label, $optional"

        /** The lines that describe a control, error first, as one hint. */
        fun described(vararg lines: String?): String? {
            val said = lines.filterNotNull().filter { it.isNotEmpty() }

            return if (said.isEmpty()) null else said.joinToString(" ")
        }
    }
}

/** The form before it has a screen: its first load failed. */
internal data class LoadFailure(
    val error: com.canopyio.CanopyError,
    val message: String,
    val retry: String,
    val cancel: String,
    val footer: FormFooter? = null,
) {
    /** The failed-load screen: the sentence, Try again, Cancel when asked, and the footer. */
    fun content(showsCancel: Boolean): ScreenContent =
        ScreenContent(
            heading = null,
            // The sentence is a paragraph of its own above the part that holds the button, as
            // `#failed` draws them.
            sections =
                listOf(
                    listOf(Block.Paragraph(message)),
                    listOf(
                        Block.Button(
                            ButtonBlock(
                                label = retry,
                                action = FormAction.RetryLoad,
                                style = ButtonStyle.SECONDARY,
                                isMain = true,
                                accessibilityLabel = retry,
                            )
                        )
                    ),
                ),
            cancel =
                if (showsCancel) LinkBlock(cancel, FormAction.Cancel, accessibilityLabel = cancel)
                else null,
            footer = footer,
        )
}
