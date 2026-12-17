package com.canopyio

import com.canopyio.support.HttpReading

/**
 * Everything the SDK throws or reports.
 *
 * Two cases carry Canopy's own codes, because an app acts on the distinction: [Refused] means
 * Canopy answered and said no (or the client refused what it was handed), and [Unreachable] means
 * no answer could be read at all. Branch on [code], never on a message.
 */
public sealed class CanopyError(message: String) : Exception(message) {
    /**
     * Canopy answered with a failure, or the client refused what it was given.
     *
     * [code] is the OAuth `error` of the redirect or the token endpoint (`invalid_grant`,
     * `login_required`), the API's `error.code` (`request.rate_limited`), or the client's own:
     * `state_mismatch` (an answer to a sign-in this client did not start), `invalid_token` (an ID
     * token that fails its checks), `invalid_issuer` (a discovery document that cannot be used),
     * `server_error` (a failure whose body names no code or is not JSON) and `session_changed` (a
     * refresh answered after the session it was asked for ended). [details] is what else the
     * refusal named, such as the sign-up fields it refused ([signupFieldProblems]).
     */
    public class Refused(
        /** The code Canopy or the client gave the refusal. */
        override val code: String,
        /** What the refusal says, for logs, not for people. */
        public val description: String?,
        /** The HTTP status, when the refusal came from a response. */
        override val status: Int?,
        /** Seconds to wait before asking again, from a response's `Retry-After`. */
        override val retryAfterSeconds: Double?,
        /** What else the refusal named, or `null` when it named nothing more. */
        public val details: RefusalDetails?,
    ) :
        CanopyError(
            code + (description?.let { ": $it" } ?: "") + (status?.let { " ($it)" } ?: "")
        ) {
        override fun equals(other: Any?): Boolean =
            other is Refused &&
                other.code == code &&
                other.description == description &&
                other.status == status &&
                other.retryAfterSeconds == retryAfterSeconds &&
                other.details == details

        override fun hashCode(): Int =
            listOf(code, description, status, retryAfterSeconds, details).hashCode()
    }

    /**
     * No answer could be read from [url]: the request failed, a successful answer could not be
     * decoded, or the address answered with a redirect, which the SDK never follows (the issuer or
     * base URL is not the address Canopy answers on; [reason] names the origin it pointed to).
     * [reason] is for logs.
     */
    public class Unreachable(
        /** The address that could not be read, without its query. */
        public val url: String,
        /** Why, for logs. */
        public val reason: String,
    ) : CanopyError("Could not read a response from $url: $reason") {
        override fun equals(other: Any?): Boolean =
            other is Unreachable && other.url == url && other.reason == reason

        override fun hashCode(): Int = listOf(url, reason).hashCode()
    }

    /**
     * The redirect or post-logout address cannot receive an answer from the Custom Tab: it must be
     * a private-use scheme address such as `com.example.app:/callback`, or an `https` App Link.
     */
    public class UnsupportedRedirectUri(
        /** The address as it was configured. */
        public val uri: String
    ) : CanopyError("$uri cannot receive an answer from the Custom Tab.") {
        override fun equals(other: Any?): Boolean =
            other is UnsupportedRedirectUri && other.uri == uri

        override fun hashCode(): Int = uri.hashCode()
    }

    /**
     * The person closed the Custom Tab without finishing the sign-in. Nothing changed: show the
     * sign-in button again.
     */
    public class Cancelled : CanopyError("The person closed the Custom Tab without finishing.") {
        override fun equals(other: Any?): Boolean = other is Cancelled

        override fun hashCode(): Int = Cancelled::class.hashCode()
    }

    /** The code Canopy or the client gave a refusal, or `null` for the other cases. */
    public open val code: String?
        get() = null

    /** The HTTP status of a refusal that came from a response. */
    public open val status: Int?
        get() = null

    /** Seconds to wait before asking again, from a response's `Retry-After`. */
    public open val retryAfterSeconds: Double?
        get() = null

    /**
     * The sign-up fields a refusal names (`auth.signup_fields_invalid`), each with why it was
     * refused, so a form can mark each field. Empty for every other error.
     */
    public val signupFieldProblems: List<SignupFieldProblem>
        get() = (this as? Refused)?.details?.signupFields ?: emptyList()

    /**
     * True when the answer means the person has to sign in: a `prompt=none` sign-in found no
     * session, the sign-in needs the person for a second factor, an enrolment or a policy, or, on
     * [CanopyDirectClient], nobody is signed in. Show your sign-in button rather than trying again
     * silently.
     */
    public val needsSignIn: Boolean
        get() = code in NEEDS_SIGN_IN

    internal companion object {
        private val NEEDS_SIGN_IN =
            setOf("login_required", "interaction_required", "consent_required")

        /**
         * The refusal a refresh or a check makes without asking anything, when there is no session.
         */
        fun noRefreshToken(): Refused =
            Refused("invalid_grant", "There is no refresh token to use.", null, null, null)

        /**
         * A refresh answered after the session it was asked for ended or was replaced, or a code
         * exchange answered after the person signed out.
         */
        fun sessionChanged(): Refused =
            Refused(
                "session_changed",
                "The session ended or was replaced while the request was under way.",
                null,
                null,
                null,
            )

        /** A call to the person's own routes made with nobody signed in: nothing was sent. */
        fun notSignedIn(): Refused =
            Refused(
                "login_required",
                "Nobody is signed in: sign in before calling an account method.",
                null,
                null,
                null,
            )

        /** A refusal made by the client itself, with no HTTP status. */
        fun clientRefusal(code: String, description: String): Refused =
            Refused(code, description, null, null, null)
    }
}

/** What a refusal named beyond its code. */
public class RefusalDetails(
    /**
     * The sign-up fields refused, in the order Canopy named them: each one's `key`, why it was
     * refused (`code`), the limit it broke where there is one, and a `message` for logs.
     */
    public val signupFields: List<SignupFieldProblem>,
    /**
     * When the access an invitation offered ended, as an ISO 8601 time, for an invitation refused
     * with `invite.window_ended`; else `null`.
     */
    public val effectiveTo: String? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is RefusalDetails &&
            other.signupFields == signupFields &&
            other.effectiveTo == effectiveTo

    override fun hashCode(): Int = 31 * signupFields.hashCode() + effectiveTo.hashCode()

    override fun toString(): String =
        "RefusalDetails(signupFields=$signupFields, effectiveTo=$effectiveTo)"
}

/**
 * Whether a failed refresh means the session is over: Canopy answered and refused it, a `4xx`
 * naming why other than `408` and `429`. A server fault, a rate limit, a timeout, an answer that
 * could not be read (`server_error`), no answer at all, and a refusal the client made before
 * sending anything all leave the refresh to be tried again.
 */
internal val CanopyError.endsSession: Boolean
    get() {
        val status = (this as? CanopyError.Refused)?.status ?: return false

        return status in 400..499 && status != 408 && status != 429 && code != "server_error"
    }

/**
 * Any failure as a [CanopyError]. Another failure is named by its kind alone: its message can hold
 * what it was reading.
 */
internal fun canopyError(error: Throwable): CanopyError =
    error as? CanopyError
        ?: CanopyError.Refused("server_error", HttpReading.failureKind(error), null, null, null)
