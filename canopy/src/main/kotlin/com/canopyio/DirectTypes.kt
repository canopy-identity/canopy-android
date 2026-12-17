package com.canopyio

/**
 * Where a sign-in stands after a call that answers one. Times are as the API sends them: ISO 8601
 * strings in UTC.
 */
public sealed class SignInStep {
    /** A session is open. */
    public data class SignedIn(
        /** The signed-in person. */
        val identity: DirectIdentity,
        /**
         * The end of the grace period, while the Environment requires a second factor the person
         * has not enrolled yet; else `null`.
         */
        val mfaEnrollmentPending: String?,
        /** The recovery codes of a first factor enrolled on the way; show them once. */
        val recoveryCodes: List<String>?,
        /** The answer to a challenge that asked to remember the device. */
        val deviceRemembered: Boolean?,
    ) : SignInStep() {
        /** This step with its recovery codes redacted, so a log of it holds none. */
        override fun toString(): String =
            "SignedIn(identity=$identity, mfaEnrollmentPending=$mfaEnrollmentPending, " +
                "recoveryCodes=${redacted(recoveryCodes)}, deviceRemembered=$deviceRemembered)"
    }

    /**
     * The credentials were right and a second factor is due. [factors] names the ones the person
     * has (`totp`, `email_otp`, `recovery_code`, `webauthn`); answer one with [challengeToken]
     * before [expiresAt], a code through [CanopyDirectClient.verifyMfaCode]. No session yet.
     */
    public data class MfaRequired(
        /** The token that answers the challenge. */
        val challengeToken: String,
        /** The second factors the person has. */
        val factors: List<String>,
        /** When the challenge expires. */
        val expiresAt: String,
        /** The person signing in. */
        val identity: DirectIdentity,
    ) : SignInStep() {
        /** This step with its token redacted, so a log of it holds none. */
        override fun toString(): String =
            "MfaRequired(challengeToken=$REDACTED, factors=$factors, expiresAt=$expiresAt, " +
                "identity=$identity)"
    }

    /**
     * A second factor is required and the person has none: enrol one of [factors] with
     * [enrollmentToken]. [totp] carries the authenticator app's secret when one is offered; finish
     * with [CanopyDirectClient.enrollTotp]. No session yet.
     */
    public data class MfaEnrollmentRequired(
        /** The token that finishes the enrolment. */
        val enrollmentToken: String,
        /** The second factors the person may enrol. */
        val factors: List<String>,
        /** The authenticator app's secret, when one is offered. */
        val totp: MfaEnrollmentTotp?,
        /** The person signing in. */
        val identity: DirectIdentity,
    ) : SignInStep() {
        /** This step with its token and the authenticator app's secret redacted. */
        override fun toString(): String =
            "MfaEnrollmentRequired(enrollmentToken=$REDACTED, factors=$factors, totp=$totp, " +
                "identity=$identity)"
    }

    /**
     * Every factor has cleared, but the person owes answers to the required sign-up [fields]: send
     * them with [completionToken] before [expiresAt], through [CanopyDirectClient.completeProfile].
     * No session yet.
     */
    public data class ProfileCompletionRequired(
        /** The token that finishes the sign-in. */
        val completionToken: String,
        /** The sign-up fields the person owes answers to. */
        val fields: List<SignupField>,
        /** When the token expires. */
        val expiresAt: String,
        /** The person signing in. */
        val identity: DirectIdentity,
        /** The recovery codes of a first factor enrolled on the way; show them once. */
        val recoveryCodes: List<String>?,
    ) : SignInStep() {
        /** This step with its token and recovery codes redacted, so a log of it holds none. */
        override fun toString(): String =
            "ProfileCompletionRequired(completionToken=$REDACTED, fields=$fields, " +
                "expiresAt=$expiresAt, identity=$identity, recoveryCodes=${redacted(recoveryCodes)})"
    }

    /**
     * The address is not verified yet: ask the person to follow the link or enter the code the
     * verification email carries, then sign in again. Also what a sign-up the API accepts answers.
     */
    public data class VerifyEmail(
        /** The address the call named, or `null` when it named none. */
        val email: String?
    ) : SignInStep()
}

/** What a secret prints as. */
private const val REDACTED = "<redacted>"

/** `null`, or that a value is there, never the value. */
private fun redacted(value: Any?): String = if (value == null) "null" else REDACTED

/** What [CanopyDirectClient.start] and the single sign-on, social sign-in and link calls end in. */
public sealed class DirectSignInResult {
    /** A sign-in step: signed in, or the next step it asks for. */
    public data class Step(
        /** The step. */
        val step: SignInStep
    ) : DirectSignInResult()

    /** Nobody is signed in. */
    public data object SignedOut : DirectSignInResult()

    /** The social account a link started is now linked to the signed-in person. */
    public data class Linked(
        /** The account linked. */
        val account: LinkedAccount
    ) : DirectSignInResult()

    /**
     * The return signed nobody in, or linked nothing: the provider or Canopy refused it, or its
     * `state` answers no sign-in this client started (the code `state_mismatch`). The session is as
     * it was.
     */
    public data class Error(
        /** Why. */
        val error: CanopyError
    ) : DirectSignInResult()
}

/** A code that answers a second-factor challenge. */
public enum class MfaCodeFactor(
    /** The factor as the API names it. */
    public val rawValue: String
) {
    /** The code the authenticator app shows. */
    TOTP("totp"),

    /** One of the person's recovery codes. */
    RECOVERY_CODE("recovery_code"),

    /** The code [CanopyDirectClient.sendMfaEmailCode] emailed. */
    EMAIL_OTP("email_otp"),
}

/** The kind of an organization's single sign-on connection, as `resolveSso` names it. */
public enum class SsoType(
    /** The kind as the API names it. */
    public val rawValue: String
) {
    /** A SAML identity provider. */
    SAML("saml"),

    /** An OpenID Connect identity provider. */
    OIDC("oidc"),
}

/** An embedded form, by the name the API reads its words under. */
@JvmInline
public value class EmbeddedForm(
    /** The form's name as the API reads it. */
    public val rawValue: String
) {
    /** The forms Canopy names. */
    public companion object {
        /** Signing in and signing up. */
        public val SIGN_IN: EmbeddedForm = EmbeddedForm("sign-in")

        /** The signed-in person's own account. */
        public val ACCOUNT: EmbeddedForm = EmbeddedForm("account")
    }
}

/**
 * A step-up proof the client now holds: the person proved themselves again, so the calls that ask
 * for it (changing the password or the address, enrolling or removing a factor, recovery codes,
 * linking and unlinking a social account) go through until [expiresAt].
 */
public data class StepUpHeld(
    /** When the proof expires, as the API sent it. */
    val expiresAt: String
)

/** One page of the signed-in person's sessions. */
public data class AccountSessionPage(
    /** The sessions on this page. */
    val sessions: List<AccountSession>,
    /** Where the page sits in the whole list. */
    val pagination: PageInfo,
)
