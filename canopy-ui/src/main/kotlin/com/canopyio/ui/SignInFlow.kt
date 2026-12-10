package com.canopyio.ui

import android.os.Build
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectSignInResult
import com.canopyio.SignInStep

/** What the device and the app let the form offer, beyond what the Environment turns on. */
internal data class FormPlatform(
    /** The device can sign in with a passkey through Credential Manager (Android 9 and later). */
    val passkeys: Boolean,
    /** The device can answer a second factor with a security key or passkey. */
    val webAuthn: Boolean,
) {
    /**
     * What the form may offer in the Environment `config` describes: no passkey or security key
     * prompt while it cannot run one for a phone app, as every such call is then refused.
     */
    fun allowing(config: DirectAuthConfig): FormPlatform =
        if (config.nativePasskeysAvailable) this
        else FormPlatform(passkeys = false, webAuthn = false)

    companion object {
        /** What this device can do: the SDK's passkey calls refuse below Android 9. */
        fun current(): FormPlatform {
            val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

            return FormPlatform(passkeys = supported, webAuthn = supported)
        }
    }
}

/** The ways in the sign-in screen can offer on this device, for this app. */
internal data class SignInWays(
    val password: Boolean,
    val emailCode: Boolean,
    val passkey: Boolean,
    /** Single sign-on, which needs the app's return address. */
    val sso: Boolean,
    /** Social sign-in, which needs the app's return address. */
    val social: Boolean,
) {
    /** Nothing to sign in with. */
    val none: Boolean
        get() = !password && !emailCode && !passkey && !sso && !social
}

/** What the model does besides moving to the next state. */
internal sealed class FlowEffect {
    data object None : FlowEffect()

    /** Email a fresh verification code to the address before showing the screen that takes it. */
    data class ResendVerification(val email: String) : FlowEffect()

    /** The person is signed in: tell the app. */
    data class ReportSignedIn(val step: SignedInStep) : FlowEffect()
}

/** Where the form goes next, and what it does on the way. */
internal data class FlowStep(val state: SignInState, val effect: FlowEffect = FlowEffect.None)

/**
 * The form's rules as pure functions over the Environment's configuration, its words and what the
 * device and the app allow: which screen opens, where each sign-in step leads, and how each refusal
 * is shown. No client and no view.
 */
internal class SignInFlow(
    val config: DirectAuthConfig,
    val words: Words,
    platform: FormPlatform,
    /** Whether the app gave a return address, which social and single sign-on need. */
    val hasReturnUrl: Boolean,
) {
    val platform: FormPlatform = platform.allowing(config)

    /**
     * Whether the sign-in screen offers a passkey: the Environment signs in with passkeys, its
     * relying party names this app, and the device can use one. The one gate on passkeys: every
     * screen that offers one reads it here.
     */
    val passkeyOffered: Boolean
        get() = config.passkeyLoginEnabled && platform.passkeys

    /** The ways in this device and app can offer. */
    val ways: SignInWays
        get() =
            SignInWays(
                password = config.passwordLoginEnabled,
                emailCode = config.emailOtpLoginEnabled,
                passkey = passkeyOffered,
                sso = config.ssoLoginEnabled && hasReturnUrl,
                social = config.socialProviders.isNotEmpty() && hasReturnUrl,
            )

    /** The opening screen for signing in or signing up. */
    fun opening(start: CanopySignInStart): SignInState {
        val passwordless = !config.passwordLoginEnabled

        if (start == CanopySignInStart.SignUp) {
            if (!config.allowSelfSignup) {
                return SignInState(SignInPage.Register(RegisterPage(unavailable = true)))
            }

            if (passwordless && config.emailOtpLoginEnabled) {
                return SignInState(SignInPage.Login(LoginPage(LoginView.CODE, signupView = true)))
            }

            if (!passwordless) {
                return SignInState(SignInPage.Register(RegisterPage()))
            }
        }

        return SignInState(SignInPage.Login(LoginPage(openingView())))
    }

    /** The way in the sign-in screen opens on, as the hosted page picks it. */
    fun openingView(): LoginView {
        val ways = ways

        if (ways.password) {
            return LoginView.PASSWORD
        }

        if (ways.emailCode) {
            return LoginView.CODE
        }

        if (!ways.sso && (ways.social || ways.passkey)) {
            return LoginView.PROVIDERS
        }

        return LoginView.SSO
    }

    /**
     * The screen a sign-in step leads to, and what to do on the way.
     *
     * @param email the address the step was answered for, where the step does not name one.
     * @param fromSignUp the step answers a sign-up.
     * @param verifyShown this sign-in has shown a second-factor or setup screen.
     */
    fun afterStep(
        step: SignInStep,
        email: String?,
        fromSignUp: Boolean,
        verifyShown: Boolean,
    ): FlowStep =
        when (step) {
            is SignInStep.SignedIn -> {
                val signedIn =
                    SignedInStep(
                        step.identity,
                        step.mfaEnrollmentPending,
                        step.recoveryCodes,
                        step.deviceRemembered,
                    )
                val codes = step.recoveryCodes

                if (!codes.isNullOrEmpty()) {
                    FlowStep(
                        SignInState(
                            SignInPage.MfaEnrollmentCodes(
                                MfaEnrollmentCodesPage(AfterCodes.SignedIn(signedIn), verifyShown)
                            )
                        )
                    )
                } else {
                    FlowStep(
                        SignInState(SignInPage.SignedIn(step.identity)),
                        FlowEffect.ReportSignedIn(signedIn),
                    )
                }
            }
            is SignInStep.MfaRequired -> {
                val factors = FACTOR_ORDER.filter { factor ->
                    step.factors.contains(factor.rawValue) &&
                        (factor != MfaFactor.WEBAUTHN || platform.webAuthn)
                }
                val active =
                    factors.firstOrNull { it != MfaFactor.WEBAUTHN }
                        ?: factors.firstOrNull()
                        ?: MfaFactor.TOTP

                FlowStep(
                    SignInState(
                        SignInPage.MfaChallenge(
                            MfaChallengePage(step.challengeToken, factors, active)
                        )
                    )
                )
            }
            is SignInStep.ProfileCompletionRequired -> {
                val hold =
                    ProfileHold(
                        step.completionToken,
                        step.fields,
                        step.expiresAt,
                        step.identity,
                        step.recoveryCodes,
                    )
                val codes = step.recoveryCodes

                // The codes of a factor enrolled on the way here are shown once, so before the
                // answers are asked, while the person still has them.
                if (!codes.isNullOrEmpty()) {
                    FlowStep(
                        SignInState(
                            SignInPage.MfaEnrollmentCodes(
                                MfaEnrollmentCodesPage(AfterCodes.Profile(hold), verifyShown)
                            )
                        )
                    )
                } else {
                    FlowStep(
                        SignInState(SignInPage.FinishProfile(FinishProfilePage(hold, verifyShown)))
                    )
                }
            }
            is SignInStep.MfaEnrollmentRequired -> {
                val known = step.factors.mapNotNull { MfaEnrollmentFactor.of(it) }
                val usable = known.filter {
                    it != MfaEnrollmentFactor.WEBAUTHN || platform.webAuthn
                }
                val factors = usable.ifEmpty { known }
                val active =
                    if (usable.contains(MfaEnrollmentFactor.TOTP)) MfaEnrollmentFactor.TOTP
                    else MfaEnrollmentFactor.WEBAUTHN

                FlowStep(
                    SignInState(
                        SignInPage.MfaEnroll(
                            MfaEnrollPage(step.enrollmentToken, factors, step.totp, active)
                        )
                    )
                )
            }
            is SignInStep.VerifyEmail -> {
                val address = step.email ?: email

                if (address == null) {
                    FlowStep(opening(CanopySignInStart.SignIn).copy(alert = refusal(null)))
                } else {
                    val reason =
                        if (fromSignUp) VerifyFirstPage.Reason.SIGN_UP
                        else VerifyFirstPage.Reason.SIGN_IN

                    // An unverified sign-in lands where the hosted page sends a fresh link;
                    // through the Direct API that is a fresh code for the screen to take.
                    FlowStep(
                        SignInState(SignInPage.VerifyFirst(VerifyFirstPage(address, reason))),
                        if (fromSignUp) FlowEffect.None else FlowEffect.ResendVerification(address),
                    )
                }
            }
        }

    /**
     * The screen an answer from a social or single sign-on return leads to. A return the person
     * closed without finishing throws [CanopyError.Cancelled] instead, and they stay where they
     * were.
     */
    fun afterResult(result: DirectSignInResult, verifyShown: Boolean): FlowStep =
        when (result) {
            is DirectSignInResult.Step -> afterStep(result.step, null, false, verifyShown)
            is DirectSignInResult.Error ->
                FlowStep(opening(CanopySignInStart.SignIn).copy(alert = refusal(result.error)))
            DirectSignInResult.SignedOut,
            is DirectSignInResult.Linked -> FlowStep(opening(CanopySignInStart.SignIn))
        }

    /**
     * What the form says for `error`: a request that got no answer says the person is offline;
     * anything else as [Words.refusal] words it, and no error at all is the generic sentence.
     */
    fun refusal(error: Throwable?): FormMessage {
        if (error == null) {
            return FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.COMMON_GENERIC_ERROR))
        }

        if (error is CanopyError.Unreachable) {
            return FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.COMMON_OFFLINE))
        }

        return words.refusal(error)
    }

    /**
     * The sign-in screen after a refusal: on the single sign-on step with the address when its
     * organization requires single sign-on, else where it was with the refusal's sentence.
     */
    fun loginRefused(error: Throwable, email: String, view: LoginView): SignInState {
        if ((error as? CanopyError)?.code == "organization.sso_required") {
            return SignInState(SignInPage.Login(LoginPage(LoginView.SSO, ssoEmail = email)))
        }

        return SignInState(SignInPage.Login(LoginPage(view)), refusal(error))
    }

    /** The sign-in screen after a refused passkey, as the hosted page words it. */
    fun passkeyRefused(error: Throwable): SignInState {
        val code = (error as? CanopyError)?.code
        val alert =
            if (code == "auth.invalid_credentials" || code == "passkey_cancelled") {
                FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.REFUSALS_PASSKEY_FAILED))
            } else {
                refusal(error)
            }

        return SignInState(SignInPage.Login(LoginPage(openingView())), alert)
    }

    /**
     * The challenge after a refusal that ends it: locked, or expired. `null` for any other refusal,
     * which leaves the challenge open.
     */
    fun challengeEnded(error: Throwable, page: MfaChallengePage): SignInState? {
        val ended = SignInPage.MfaChallenge(page.copy(ended = true))

        return when ((error as? CanopyError)?.code) {
            "mfa.challenge_locked" ->
                SignInState(
                    ended,
                    FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.MFA_CHALLENGE_LOCKED)),
                )
            "mfa.challenge_invalid" ->
                SignInState(
                    ended,
                    FormMessage(
                        FormMessage.Tone.ERROR,
                        words.get(WordingKey.MFA_CHALLENGE_EXPIRED),
                    ),
                )
            else -> null
        }
    }

    companion object {
        /** The email verification link refusals, by the API's code. */
        val VERIFY_REFUSALS: Map<String, VerifyEmailPage.Outcome> =
            mapOf(
                "auth.invalid_verification_token" to VerifyEmailPage.Outcome.INVALID,
                "auth.verification_token_expired" to VerifyEmailPage.Outcome.EXPIRED,
                "auth.verification_token_replaced" to VerifyEmailPage.Outcome.REPLACED,
            )

        /** The password reset link refusals, by the API's code. */
        val RESET_REFUSALS: Map<String, LinkRefusal> =
            mapOf(
                "auth.invalid_reset_token" to LinkRefusal.INVALID,
                "auth.reset_token_expired" to LinkRefusal.EXPIRED,
                "auth.reset_token_used" to LinkRefusal.USED,
                "auth.reset_token_replaced" to LinkRefusal.REPLACED,
            )

        /** The refusal each invitation error answers with, as the hosted page maps them. */
        val INVITE_REFUSALS: Map<String, InviteRefusal> =
            mapOf(
                "invite.invalid" to InviteRefusal.INVALID,
                "invite.expired" to InviteRefusal.EXPIRED,
                "invite.revoked" to InviteRefusal.REVOKED,
                "invite.accepted" to InviteRefusal.ACCEPTED,
                "invite.superseded" to InviteRefusal.SUPERSEDED,
                "invite.window_ended" to InviteRefusal.WINDOW_ENDED,
                "invite.role_not_assignable" to InviteRefusal.UNAVAILABLE,
                "invite.sender_unauthorized" to InviteRefusal.UNAVAILABLE,
                "invite.identity_inactive" to InviteRefusal.INACTIVE,
            )

        /** The refusals an invitation's password field answers for. */
        val INVITE_PASSWORD_REFUSALS: Set<String> =
            setOf(
                "auth.password_length",
                "auth.password_breached",
                "invite.add_to_app_password_mismatch",
                "invite.grant_password_mismatch",
            )

        /** The second factors, in the order the hosted challenge lists them. */
        val FACTOR_ORDER: List<MfaFactor> =
            listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP, MfaFactor.EMAIL_OTP, MfaFactor.RECOVERY_CODE)

        /**
         * Whether the sign-in standing at `state` has shown a second-factor or setup screen: it is
         * on one, or came from one to the screen it is on.
         */
        fun verifyShown(state: SignInState?): Boolean =
            when (val page = state?.page) {
                is SignInPage.MfaChallenge,
                is SignInPage.MfaEnroll -> true
                is SignInPage.MfaEnrollmentCodes -> page.page.verify
                is SignInPage.FinishProfile -> page.page.verify
                else -> false
            }
    }
}
