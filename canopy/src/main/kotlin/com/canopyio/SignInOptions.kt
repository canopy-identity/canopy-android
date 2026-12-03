package com.canopyio

/** What a sign-in asks the hosted pages for, beyond the client's configuration. */
public data class SignInOptions(
    /** Sent as `prompt` when set. */
    val prompt: Prompt? = null,
    /**
     * Sign straight into this organization, by its id. Signing in again with another organization
     * is how the person switches organization: the answer replaces the session.
     */
    val organization: String? = null,
    /** An email address to put in the sign-in form. */
    val loginHint: String? = null,
    /**
     * The languages to show the hosted pages in, most preferred first, as language tags separated
     * by spaces (`"es fr"`): usually your app's own language. Sent as `ui_locales`.
     */
    val uiLocales: String? = null,
) {
    /** Whether the hosted pages may skip the form. */
    public enum class Prompt(
        /** The value sent as `prompt`. */
        public val value: String
    ) {
        /** Show the sign-in form whatever session the browser holds. */
        LOGIN("login"),

        /**
         * Show no page: answer at once from the browser's Canopy session, or fail with an error
         * whose [CanopyError.needsSignIn] is true.
         */
        NONE("none"),
    }
}
