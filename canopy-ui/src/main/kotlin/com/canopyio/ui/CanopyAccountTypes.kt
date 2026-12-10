package com.canopyio.ui

/** The screen the account form opens on. */
public enum class CanopyAccountStart {
    /** The security settings. */
    SECURITY,
    /** The profile. */
    PROFILE,
}

/** How the account form is shown, beyond what the Environment sets. */
public class CanopyAccountOptions(
    /**
     * The language to show when the Environment offers it; else the device's first language that it
     * offers; else its default language. Emails the form sends are written in the language shown.
     */
    public val language: String? = null,
    /** The screen the form opens on: the security settings, or the profile. */
    public val initialScreen: CanopyAccountStart = CanopyAccountStart.SECURITY,
    /**
     * Where linking a social account comes back: one of the Environment's SSO return URLs, such as
     * `com.example.app:/sso`, which the app's `CanopyRedirectActivity` filter receives. The
     * providers to link are absent without it.
     */
    public val returnUrl: String? = null,
    /** Called on the main thread each time the form moves to another screen. */
    public val onScreenChange: ((CanopyAccountScreen) -> Unit)? = null,
)

/**
 * Why the account form stopped. The form shows that it stopped and goes nowhere; the app decides
 * where to send the person.
 */
public enum class CanopyAccountOutcome(
    /** The outcome's name, as the web account form gives it. */
    public val rawValue: String
) {
    /** There was no session to show, or it ended while the form was open. */
    SESSION_ENDED("ended"),
    /** The person signed out everywhere, this device included. */
    SIGNED_OUT_EVERYWHERE("signed-out-everywhere"),
}

/** The screen the account form shows, by the web account form's names. */
public enum class CanopyAccountScreen(
    /** The screen's name, as the web account form gives it. */
    public val rawValue: String
) {
    /** The security settings. */
    SECURITY("security"),
    /** The profile. */
    PROFILE("profile"),
    /** Changing the password. */
    CHANGE_PASSWORD("change-password"),
    /** Setting a first password. */
    SET_PASSWORD("set-password"),
    /** Changing the address. */
    CHANGE_EMAIL("change-email"),
    /** The code emailed to the new address. */
    CONFIRM_EMAIL("confirm-email"),
    /** Linking a social account. */
    LINK_ACCOUNT("link-account"),
    /** Unlinking a social account. */
    UNLINK_ACCOUNT("unlink-account"),
    /** Proving who you are before adding a method. */
    VERIFY("verify"),
    /** Choosing a method to add. */
    ADD_METHOD("add-method"),
    /** Setting up an authenticator app. */
    ADD_AUTHENTICATOR("add-authenticator"),
    /** Adding a security key. */
    ADD_SECURITY_KEY("add-security-key"),
    /** Adding a passkey to sign in with. */
    ADD_PASSKEY("add-passkey"),
    /** The recovery codes, shown once. */
    RECOVERY_CODES("recovery-codes"),
    /** Removing a method. */
    REMOVE_METHOD("remove-method"),
    /** Making new recovery codes. */
    REGENERATE_CODES("regenerate-codes"),
    /** Confirming signing out everywhere else. */
    SIGN_OUT_EVERYWHERE("sign-out-everywhere"),
    /** Confirming no longer trusting any device. */
    STOP_TRUSTING_DEVICES("stop-trusting-devices"),
    /** The session ended. */
    SESSION_ENDED("session-ended"),
    /** The person signed out everywhere. */
    SIGNED_OUT_EVERYWHERE("signed-out-everywhere"),
}
