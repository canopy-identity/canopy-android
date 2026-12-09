package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.DirectIdentity
import com.canopyio.InvitationInfo
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignupField
import com.canopyio.SignupFieldProblem

/**
 * Where the form stands: the screen, what that screen is showing, and the message in its alert
 * slot.
 */
internal data class SignInState(
    val page: SignInPage,
    val alert: FormMessage? = null,
    /**
     * The inputs that stopped the last action before anything was sent, as the browser's own checks
     * stop a form.
     */
    val invalid: List<InvalidInput> = emptyList(),
) {
    /** The screen the app is told about. */
    val screen: CanopySignInScreen
        get() = page.screen
}

/** The way in the sign-in screen shows. */
internal enum class LoginView(val rawValue: String) {
    PASSWORD("password"),
    CODE("code"),
    SSO("sso"),
    PROVIDERS("providers"),
}

/** Why an emailed link can no longer be used, as the hosted pages name it. */
internal enum class LinkRefusal(val rawValue: String) {
    INVALID("invalid"),
    EXPIRED("expired"),
    USED("used"),
    REPLACED("replaced"),
}

/** Why an invitation can no longer be accepted, as the hosted page names it. */
internal enum class InviteRefusal(val rawValue: String) {
    INVALID("invalid"),
    EXPIRED("expired"),
    REVOKED("revoked"),
    ACCEPTED("accepted"),
    SUPERSEDED("superseded"),
    WINDOW_ENDED("windowEnded"),
    UNAVAILABLE("unavailable"),
    INACTIVE("inactive"),
}

/** The password field a refusal or a mismatch is shown beside. */
internal enum class PasswordField {
    PASSWORD,
    CONFIRM_PASSWORD,
}

/** A second factor a challenge can be answered with. */
internal enum class MfaFactor(val rawValue: String) {
    WEBAUTHN("webauthn"),
    TOTP("totp"),
    EMAIL_OTP("email_otp"),
    RECOVERY_CODE("recovery_code"),
}

/** A second factor a person can set up. */
internal enum class MfaEnrollmentFactor(val rawValue: String) {
    TOTP("totp"),
    WEBAUTHN("webauthn");

    companion object {
        fun of(rawValue: String): MfaEnrollmentFactor? = entries.firstOrNull {
            it.rawValue == rawValue
        }
    }
}

/** A session that is open: what `SignInStep.SignedIn` carries. */
internal data class SignedInStep(
    val identity: DirectIdentity,
    val mfaEnrollmentPending: String?,
    val recoveryCodes: List<String>?,
    val deviceRemembered: Boolean?,
)

/** A sign-in held for the required sign-up fields the person still owes. */
internal data class ProfileHold(
    val completionToken: String,
    val fields: List<SignupField>,
    val expiresAt: String,
    val identity: DirectIdentity,
    val recoveryCodes: List<String>?,
)

/** What follows the recovery codes of a factor set up on the way. */
internal sealed class AfterCodes {
    data class SignedIn(val step: SignedInStep) : AfterCodes()

    data class Profile(val hold: ProfileHold) : AfterCodes()
}

/** The sign-in screen. */
internal data class LoginPage(
    val view: LoginView,
    /** The emailed code was sent: the screen takes the code. */
    val otpSent: Boolean = false,
    /** The passwordless sign-up the sign-in screen stands in for. */
    val signupView: Boolean = false,
    /** The address whose organization requires single sign-on. */
    val ssoEmail: String? = null,
    val ssoNotFound: Boolean = false,
    val ssoRecoveryOpen: Boolean = false,
    /** The ways the typed address's organization allows, once the lookup answered. */
    val narrowing: Narrowing? = null,
)

/** The sign-up screen. */
internal data class RegisterPage(
    /** Sign-up is not offered. */
    val unavailable: Boolean = false,
    /** The fields the last sign-up was refused for. */
    val problems: List<SignupFieldProblem> = emptyList(),
)

/** The screen that takes the code emailed to verify an address. */
internal data class VerifyFirstPage(val email: String, val reason: Reason) {
    /** Why the address is being verified. */
    enum class Reason(val rawValue: String) {
        SIGN_IN("sign_in"),
        SIGN_UP("sign_up"),
    }
}

/** An email verification link the app was opened with. */
internal data class VerifyEmailPage(val token: String, val outcome: Outcome? = null) {
    /** What became of the link. */
    enum class Outcome(val rawValue: String) {
        VERIFIED("verified"),
        ALREADY("already"),
        RESENT("resent"),
        INVALID("invalid"),
        EXPIRED("expired"),
        REPLACED("replaced"),
    }
}

/** A password reset link the app was opened with. */
internal data class ResetPasswordPage(
    val token: String,
    val outcome: Outcome? = null,
    val errorField: PasswordField? = null,
) {
    /** What became of the link. */
    sealed class Outcome {
        data object Updated : Outcome()

        data class Refused(val refusal: LinkRefusal) : Outcome()
    }
}

/** A password reset by the code emailed to `email`: the code and the new password, twice. */
internal data class ResetPasswordCodePage(
    val email: String,
    /** The password was changed. */
    val updated: Boolean = false,
    /** The field a refusal or a mismatch is shown beside. */
    val errorField: ErrorField? = null,
) {
    /** The field a refusal or a mismatch is shown beside. */
    enum class ErrorField {
        CODE,
        PASSWORD,
        CONFIRM_PASSWORD,
    }
}

/** A second-factor challenge. */
internal data class MfaChallengePage(
    val challengeToken: String,
    /** The factors offered, in [SignInFlow.FACTOR_ORDER]. */
    val factors: List<MfaFactor>,
    val active: MfaFactor,
    val emailOtpSent: Boolean = false,
    val fieldError: Boolean = false,
    val webauthnFailed: Boolean = false,
    /** The challenge is locked or has expired: only the way back to sign in is left. */
    val ended: Boolean = false,
)

/** Setting up a second factor the Environment requires. */
internal data class MfaEnrollPage(
    val enrollmentToken: String,
    val factors: List<MfaEnrollmentFactor>,
    val totp: MfaEnrollmentTotp?,
    val active: MfaEnrollmentFactor,
    val webauthnFailed: Boolean = false,
    val expired: Boolean = false,
    /** The device opened no app for the authenticator link: the screen says so. */
    val appNotOpened: Boolean = false,
)

/** The recovery codes of a factor just set up, shown once. */
internal data class MfaEnrollmentCodesPage(
    val next: AfterCodes,
    /** Whether this sign-in showed a second-factor or setup screen. */
    val verify: Boolean,
    /** The person continued without ticking the acknowledgement. */
    val ackError: Boolean = false,
)

/** The required sign-up fields the person still owes. */
internal data class FinishProfilePage(
    val hold: ProfileHold,
    /**
     * Whether this sign-in showed a second-factor or setup screen on the way here, which the step
     * indicator names between signing in and this screen.
     */
    val verify: Boolean,
    /** The fields the last answers were refused for. */
    val problems: List<SignupFieldProblem> = emptyList(),
)

/** An invitation link the app was opened with. */
internal data class AcceptInvitePage(
    val token: String,
    /** What the invitation offers; `null` when it was refused on opening. */
    val invite: InvitationInfo? = null,
    val refusal: InviteRefusal? = null,
    /** When the access ended, for [InviteRefusal.WINDOW_ENDED], as the refusal says it. */
    val endedAt: String? = null,
    /** Who was signed in here when the invitation was read. */
    val readAs: String? = null,
    /** What accepting did, once it is accepted. */
    val accepted: AcceptedInvitation? = null,
    /** "Use my password instead": the password form despite a session. */
    val preferPassword: Boolean = false,
    val errorField: PasswordField? = null,
    /** The fields the last acceptance was refused for. */
    val problems: List<SignupFieldProblem> = emptyList(),
)

/** Every screen the form can show, with what each is showing. */
internal sealed class SignInPage {
    data class Login(val page: LoginPage) : SignInPage()

    data class Register(val page: RegisterPage) : SignInPage()

    data class VerifyFirst(val page: VerifyFirstPage) : SignInPage()

    data class VerifyEmail(val page: VerifyEmailPage) : SignInPage()

    data object ForgotPassword : SignInPage()

    data class ResetPassword(val page: ResetPasswordPage) : SignInPage()

    data class ResetPasswordCode(val page: ResetPasswordCodePage) : SignInPage()

    data class MfaChallenge(val page: MfaChallengePage) : SignInPage()

    data class MfaEnroll(val page: MfaEnrollPage) : SignInPage()

    data class MfaEnrollmentCodes(val page: MfaEnrollmentCodesPage) : SignInPage()

    data class FinishProfile(val page: FinishProfilePage) : SignInPage()

    data class AcceptInvite(val page: AcceptInvitePage) : SignInPage()

    /** Signed in, from the last step until the app moves on. */
    data class SignedIn(val identity: DirectIdentity) : SignInPage()

    /** The screen the app is told about. */
    val screen: CanopySignInScreen
        get() =
            when (this) {
                is Login -> CanopySignInScreen.LOGIN
                is Register -> CanopySignInScreen.REGISTER
                is VerifyFirst -> CanopySignInScreen.VERIFY_FIRST
                is VerifyEmail -> CanopySignInScreen.VERIFY_EMAIL
                ForgotPassword -> CanopySignInScreen.FORGOT_PASSWORD
                is ResetPassword,
                is ResetPasswordCode -> CanopySignInScreen.RESET_PASSWORD
                is MfaChallenge -> CanopySignInScreen.MFA_CHALLENGE
                is MfaEnroll -> CanopySignInScreen.MFA_ENROLL
                is MfaEnrollmentCodes -> CanopySignInScreen.MFA_ENROLLMENT_CODES
                is FinishProfile -> CanopySignInScreen.FINISH_PROFILE
                is AcceptInvite -> CanopySignInScreen.ACCEPT_INVITE
                is SignedIn -> CanopySignInScreen.SIGNED_IN
            }
}
