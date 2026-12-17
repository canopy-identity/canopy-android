package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectIdentity

/** Where the form opens. */
public sealed class CanopySignInStart {
    /** On signing in. */
    public data object SignIn : CanopySignInStart()

    /** On signing up. */
    public data object SignUp : CanopySignInStart()

    /**
     * On an emailed link the app was opened with: an email verification, password reset or
     * invitation link, told apart by its path's last segment and read from its `token` query
     * parameter.
     */
    public data class Link(
        /** The link as the app received it, such as the data of the opening intent. */
        public val url: String
    ) : CanopySignInStart() {
        /** The link without its query, whose token is a secret, so a log of it holds none. */
        override fun toString(): String =
            "Link(url=${url.substringBefore('?')}${if ('?' in url) "?<redacted>" else ""})"
    }
}

/** How the form signs people in, beyond what the Environment sets. */
public class CanopySignInOptions(
    /**
     * The language to show when the Environment offers it; else the device's first language that it
     * offers; else its default language.
     */
    public val language: String? = null,
    /** Sign straight into this organization (its id), on every way in that takes one. */
    public val organization: String? = null,
    /**
     * Where a social or single sign-on sign-in comes back: one of the Environment's SSO return
     * URLs, such as `com.example.app:/sso`, which the app's `CanopyRedirectActivity` filter
     * receives. Social and single sign-on buttons are absent without it.
     */
    public val returnUrl: String? = null,
    /**
     * Draw a Cancel control that reports [CanopySignInOutcome.Cancelled], for a form the app
     * presents.
     */
    public val showsCancel: Boolean = false,
    /** Called on the main thread each time the form moves to another screen. */
    public val onScreenChange: ((CanopySignInScreen) -> Unit)? = null,
)

/** What the form reports to the app. */
public sealed class CanopySignInOutcome {
    /**
     * The person is signed in. The client holds the session (in its token store), so there is
     * nothing for the app to store.
     */
    public data class SignedIn(
        /** The signed-in person. */
        val identity: DirectIdentity,
        /**
         * The end of the grace period while the Environment requires a second factor the person has
         * not enrolled yet; else `null`.
         */
        val mfaEnrollmentPending: String?,
    ) : CanopySignInOutcome()

    /**
     * The person pressed Cancel, which the form draws only with [CanopySignInOptions.showsCancel].
     */
    public data object Cancelled : CanopySignInOutcome()

    /**
     * The form could not load its configuration, wording or look. It shows a way to try again;
     * every later refusal stays inside the form.
     */
    public data class Failed(
        /** Why the form could not load. */
        val error: CanopyError
    ) : CanopySignInOutcome()
}

/** The screen the form shows. */
public enum class CanopySignInScreen {
    /** Signing in, by password, emailed code, single sign-on or another account. */
    LOGIN,

    /** Signing up. */
    REGISTER,

    /** The emailed code that verifies an address before signing in. */
    VERIFY_FIRST,

    /** An email verification link the app was opened with. */
    VERIFY_EMAIL,

    /** Asking for a password reset. */
    FORGOT_PASSWORD,

    /** Choosing a new password. */
    RESET_PASSWORD,

    /** Answering a second-factor challenge. */
    MFA_CHALLENGE,

    /** Setting up a second factor. */
    MFA_ENROLL,

    /** The recovery codes of a second factor just set up. */
    MFA_ENROLLMENT_CODES,

    /** Answering the sign-up fields the person still owes. */
    FINISH_PROFILE,

    /** An invitation link the app was opened with. */
    ACCEPT_INVITE,

    /** Signed in, until the app moves on. */
    SIGNED_IN,
}
