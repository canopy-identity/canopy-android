package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.MfaCodeFactor
import kotlin.coroutines.cancellation.CancellationException

// What follows a first sign-in step: answering the second-factor challenge, setting up a second
// factor, and the recovery codes of one just set up.

/** `value` without surrounding spaces, or `null` when nothing is left. */
private fun named(value: String): String? = value.trim().ifEmpty { null }

/** The name a factor set up with `factor` is given unless the person changes it. */
internal fun SignInModel.defaultFactorLabel(factor: MfaEnrollmentFactor): String =
    words?.get(
        if (factor == MfaEnrollmentFactor.TOTP) WordingKey.MFA_ENROLL_TOTP_DEFAULT_NAME
        else WordingKey.MFA_ENROLL_WEBAUTHN_DEFAULT_NAME
    ) ?: ""

// The second factor

/** Shows another factor's panel on the challenge. */
internal fun SignInModel.chooseFactor(factor: MfaFactor) {
    val page = (state?.page as? SignInPage.MfaChallenge)?.page ?: return

    if (busy || !page.factors.contains(factor)) {
        return
    }

    fields = fields.copy(code = "")
    go(
        SignInState(
            SignInPage.MfaChallenge(
                page.copy(active = factor, fieldError = false, webauthnFailed = false)
            )
        ),
        redrawn = false,
    )
}

/**
 * The challenge refused, as `#mfaChallenge` shows it: locked or expired ends it; otherwise
 * `refused`, with the refusal in the alert unless `alert` is false.
 */
private fun SignInModel.challengeRefused(
    error: Throwable,
    page: MfaChallengePage,
    refused: MfaChallengePage,
    alert: Boolean = true,
) {
    val flow = flow ?: return

    go(
        flow.challengeEnded(error, page)
            ?: SignInState(
                SignInPage.MfaChallenge(refused),
                if (alert) flow.refusal(error) else null,
            )
    )
}

/**
 * Answers the challenge with the code typed for the factor shown: the authenticator app's, a
 * recovery code, or the emailed one.
 */
internal suspend fun SignInModel.verifyMfaCode() {
    val page = (state?.page as? SignInPage.MfaChallenge)?.page ?: return

    if (page.ended) {
        return
    }

    val factor =
        when {
            page.active == MfaFactor.TOTP -> MfaCodeFactor.TOTP
            page.active == MfaFactor.RECOVERY_CODE -> MfaCodeFactor.RECOVERY_CODE
            page.active == MfaFactor.EMAIL_OTP && page.emailOtpSent -> MfaCodeFactor.EMAIL_OTP
            else -> return
        }
    val code = fields.code
    val remember = fields.rememberDevice

    if (!inputsPass(FormAction.VerifyMfaCode)) {
        return
    }

    act(FormAction.VerifyMfaCode) {
        try {
            val step =
                calls.verifyMfaCode(
                    page.challengeToken,
                    factor,
                    code,
                    if (remember) true else null,
                )

            afterStep(step, null)?.let { apply(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            challengeRefused(error, page, page.copy(fieldError = true))
        }
    }
}

/** Emails a code for the challenge, or again. */
internal suspend fun SignInModel.sendMfaEmailCode() {
    val page = (state?.page as? SignInPage.MfaChallenge)?.page ?: return

    if (page.ended || page.active != MfaFactor.EMAIL_OTP) {
        return
    }

    val action =
        if (page.emailOtpSent) FormAction.ResendMfaEmailCode else FormAction.SendMfaEmailCode

    act(action) {
        try {
            calls.sendMfaEmailCode(page.challengeToken, language)
            go(
                SignInState(
                    SignInPage.MfaChallenge(page.copy(emailOtpSent = true, fieldError = false))
                ),
                redrawn = false,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            challengeRefused(error, page, page)
        }
    }
}

/** Answers the challenge with a security key or passkey: Credential Manager asks for one. */
internal suspend fun SignInModel.verifyMfaWebAuthn() {
    val page = (state?.page as? SignInPage.MfaChallenge)?.page ?: return

    if (page.ended || page.active != MfaFactor.WEBAUTHN) {
        return
    }

    val remember = fields.rememberDevice

    act(FormAction.VerifyMfaWebAuthn) {
        try {
            val step = calls.verifyMfaWebAuthn(page.challengeToken, if (remember) true else null)

            afterStep(step, null)?.let { apply(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (withdrawPasskeysIfUnavailable(error)) {
                challengeKeyWithdrawn(error, page)

                return@act
            }

            challengeRefused(error, page, page.copy(webauthnFailed = true), alert = false)
        }
    }
}

/**
 * The challenge after `auth.native_passkeys_unavailable`: the key is no longer offered; another
 * factor is shown with the refusal, or only the way back when none is left.
 */
private fun SignInModel.challengeKeyWithdrawn(error: Throwable, page: MfaChallengePage) {
    val flow = flow ?: return
    val factors = page.factors.filter { it != MfaFactor.WEBAUTHN }
    val other = factors.firstOrNull()
    val shown =
        page.copy(
            factors = factors,
            active = other ?: page.active,
            webauthnFailed = false,
            ended = other == null,
        )

    go(SignInState(SignInPage.MfaChallenge(shown), flow.refusal(error)))
}

// Setting up a second factor

/** Shows the other way to set up a factor. */
internal fun SignInModel.chooseEnrollFactor(factor: MfaEnrollmentFactor) {
    val page = (state?.page as? SignInPage.MfaEnroll)?.page ?: return

    if (busy || !page.factors.contains(factor)) {
        return
    }

    fields = fields.copy(factorLabel = defaultFactorLabel(factor), code = "")
    go(
        SignInState(SignInPage.MfaEnroll(page.copy(active = factor, webauthnFailed = false))),
        redrawn = false,
    )
}

/**
 * Opens the authenticator app with the factor's `otpauth://` link; when nothing opens it, the
 * screen says so, with the key to type.
 */
internal suspend fun SignInModel.openAuthenticator(url: String) {
    authenticatorOpened(openUrl(url))
}

/** The view tried the authenticator link: when no app opened it, the screen says so. */
internal fun SignInModel.authenticatorOpened(opened: Boolean) {
    val current = state ?: return
    val page = (current.page as? SignInPage.MfaEnroll)?.page ?: return

    if (page.appNotOpened != opened) {
        return
    }

    go(
        SignInState(SignInPage.MfaEnroll(page.copy(appNotOpened = !opened)), current.alert),
        redrawn = false,
    )
}

/**
 * The setup refused, as `#mfaEnroll` shows it: an expired setup ends it; a refused key says so in
 * its panel; a refused code shows the refusal and keeps the same key.
 */
private fun SignInModel.enrollRefused(error: Throwable, page: MfaEnrollPage, key: Boolean) {
    val flow = flow ?: return

    when {
        (error as? CanopyError)?.code == "mfa.enrollment_token_invalid" ->
            go(SignInState(SignInPage.MfaEnroll(page.copy(expired = true))))
        key ->
            go(
                SignInState(SignInPage.MfaEnroll(page.copy(webauthnFailed = true))),
                redrawn = false,
            )
        else -> go(SignInState(SignInPage.MfaEnroll(page), flow.refusal(error)), redrawn = false)
    }
}

/** Sets up the authenticator app with the first code it shows. */
internal suspend fun SignInModel.enrollTotp() {
    val page = (state?.page as? SignInPage.MfaEnroll)?.page ?: return

    if (page.expired || page.totp == null) {
        return
    }

    val label = fields.factorLabel
    val code = fields.code

    if (!inputsPass(FormAction.EnrollTotp)) {
        return
    }

    act(FormAction.EnrollTotp) {
        try {
            val step = calls.enrollTotp(page.enrollmentToken, code, named(label))

            afterStep(step, null)?.let { apply(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            enrollRefused(error, page, key = false)
        }
    }
}

/** Sets up a security key or passkey: Credential Manager asks the person to create one. */
internal suspend fun SignInModel.enrollWebAuthn() {
    val page = (state?.page as? SignInPage.MfaEnroll)?.page ?: return

    if (page.expired || !page.factors.contains(MfaEnrollmentFactor.WEBAUTHN)) {
        return
    }

    val label = named(fields.factorLabel) ?: defaultFactorLabel(MfaEnrollmentFactor.WEBAUTHN)

    act(FormAction.EnrollWebAuthn) {
        try {
            val step = calls.enrollWebAuthn(page.enrollmentToken, named(label))

            afterStep(step, null)?.let { apply(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (withdrawPasskeysIfUnavailable(error)) {
                enrollKeyWithdrawn(error, page)

                return@act
            }

            enrollRefused(error, page, key = true)
        }
    }
}

/**
 * The setup after `auth.native_passkeys_unavailable`: the key is no longer offered and the
 * authenticator app is shown, when the Environment offers it, with the refusal.
 */
private fun SignInModel.enrollKeyWithdrawn(error: Throwable, page: MfaEnrollPage) {
    val flow = flow ?: return
    val active =
        if (page.factors.contains(MfaEnrollmentFactor.TOTP)) MfaEnrollmentFactor.TOTP
        else page.active

    go(
        SignInState(
            SignInPage.MfaEnroll(page.copy(active = active, webauthnFailed = false)),
            flow.refusal(error),
        )
    )
}

// Recovery codes

/**
 * Continues past the recovery codes: only once the box says they were saved; then the answers still
 * owed, or signed in.
 */
internal suspend fun SignInModel.acknowledgeRecoveryCodes() {
    val page = (state?.page as? SignInPage.MfaEnrollmentCodes)?.page ?: return

    if (busy) {
        return
    }

    if (!fields.acknowledged) {
        go(SignInState(SignInPage.MfaEnrollmentCodes(page.copy(ackError = true))), redrawn = false)

        return
    }

    when (val next = page.next) {
        is AfterCodes.Profile -> {
            val owed = next.hold.copy(recoveryCodes = null)

            go(SignInState(SignInPage.FinishProfile(FinishProfilePage(owed, page.verify))))
        }
        is AfterCodes.SignedIn ->
            apply(
                FlowStep(
                    SignInState(SignInPage.SignedIn(next.step.identity)),
                    FlowEffect.ReportSignedIn(next.step),
                )
            )
    }
}
