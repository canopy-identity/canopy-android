package com.canopyio.ui

import com.canopyio.AccountSecurity
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import java.util.TimeZone

/**
 * The account form's describers: one pure function per screen, from the state, the configuration,
 * the words and what has been typed to the [ScreenContent] the views draw, each mirroring the web
 * account form's function of the same name.
 */
internal class AccountScreens(
    val config: DirectAuthConfig,
    override val words: Words,
    val fields: FormFields,
    override val activity: Activity? = null,
    platform: FormPlatform = FormPlatform.current(),
    /** The app gave the address linking a social account comes back to. */
    val hasReturnUrl: Boolean = false,
    /** The zone dates are written in: the device's own. */
    val timeZone: TimeZone = TimeZone.getDefault(),
    /**
     * The security settings as last read, which the change screens read what the person holds from.
     */
    val data: AccountOverview? = null,
) : Describing {
    /**
     * What this device can do in this Environment: adding a sign-in passkey needs passkeys, and a
     * security key or a passkey as a second factor needs WebAuthn.
     */
    val platform: FormPlatform = platform.allowing(config)

    /** The screen for `state`. */
    fun describe(state: AccountState): ScreenContent {
        val alert = state.alert
        val content =
            when (val page = state.page) {
                is AccountPage.Security -> security(page.overview, alert)
                is AccountPage.Profile -> profile(page.page, alert)
                is AccountPage.Password -> password(page.form, alert)
                is AccountPage.Email -> email(page.page, alert)
                is AccountPage.EmailCode -> emailCode(page.email, alert)
                is AccountPage.Linked -> linked(page.page, alert)
                is AccountPage.StepUp -> stepUp(page.page, alert)
                is AccountPage.FirstProof -> firstProof(page.page, alert)
                AccountPage.AddMethod -> addMethod(alert)
                is AccountPage.AddTotp -> addTotp(page.page, alert)
                is AccountPage.AddWebAuthn -> addWebAuthn(page.passkey, page.failed, alert)
                is AccountPage.Codes -> codes(page.page, alert)
                is AccountPage.Confirm -> confirm(page.kind, alert)
                AccountPage.Ended ->
                    ScreenContent(
                        heading = m(AccountWordingKey.EXPIRED_TITLE),
                        subtitle = m(AccountWordingKey.SESSION_EXPIRED),
                        mark = ScreenMark(FormIcon.CLOCK, ScreenMark.Tone.QUIET),
                    )
                AccountPage.SignedOut ->
                    ScreenContent(
                        heading = m(AccountWordingKey.SESSIONS_SIGNED_OUT_TITLE),
                        subtitle = m(AccountWordingKey.SESSIONS_SIGNED_OUT_BODY),
                        mark = ScreenMark(FormIcon.SIGN_OUT, ScreenMark.Tone.SUCCESS),
                    )
            }

        return words
            .marked(content, state.invalid)
            .copy(footer = FormFooter.of(config.branding, words))
    }

    /**
     * What a busy button says beyond a spinner: the profile's Save says it is saving, and a
     * passkey's or security key's button says it is waiting for the key.
     */
    override fun busyLabel(action: FormAction): String? =
        when (action) {
            FormAction.SaveProfile -> m(AccountWordingKey.PROFILE_SAVING)
            FormAction.ProveWithPasskey -> m(AccountWordingKey.STEP_UP_WEBAUTHN_WAITING)
            is FormAction.AddKey ->
                m(
                    if (action.passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_WAITING
                    else AccountWordingKey.ADD_FACTOR_WEBAUTHN_WAITING
                )
            else -> null
        }

    // Shared pieces

    /** The account form's own text for `key`. */
    fun m(key: AccountWordingKey, vars: WordVars = emptyMap()): String = words.get(key, vars)

    /** A day as the security settings write it. */
    fun date(value: String): String = ValueFormats(words.text.language).mediumDate(value, timeZone)

    /** The tabs between the security settings and the profile. */
    fun tabs(current: CanopyAccountStart): TabsBlock =
        TabsBlock(
            tabs =
                listOf(
                    TabsBlock.Tab(
                        label = m(AccountWordingKey.TABS_SECURITY),
                        icon = FormIcon.SHIELD,
                        current = current == CanopyAccountStart.SECURITY,
                        action = FormAction.ShowAccountTab(CanopyAccountStart.SECURITY),
                    ),
                    TabsBlock.Tab(
                        label = m(AccountWordingKey.TABS_PROFILE),
                        icon = FormIcon.USER,
                        current = current == CanopyAccountStart.PROFILE,
                        action = FormAction.ShowAccountTab(CanopyAccountStart.PROFILE),
                    ),
                ),
            accessibilityLabel = m(AccountWordingKey.TABS_LABEL),
        )

    /**
     * A footer's note with each count bold: the words with each count's place marked, then cut at
     * the marks.
     */
    fun note(key: AccountWordingKey, vararg counts: Pair<String, Int>): List<NoteRun> {
        val marks = counts.associate { (name, _) -> name to WordValue.of("%%$name%%") }
        val values = counts.associate { (name, count) -> name to count.toString() }

        return runs(m(key, marks), values)
    }

    /** The security settings' copy of what the person holds, which the change screens read. */
    val security: AccountSecurity?
        get() = data?.security

    /** The proof the person gives before a change. */
    val proof: AccountProof
        get() = security?.let { proof(it) } ?: AccountProof.None

    companion object {
        private val MARK = Regex("""%%(\w+)%%""")

        /** `text` cut at each `%%name%%`, the mark's value drawn bold in its place. */
        fun runs(text: String, values: Map<String, String>): List<NoteRun> {
            val runs = mutableListOf<NoteRun>()
            var last = 0

            for (match in MARK.findAll(text)) {
                runs += NoteRun(text.substring(last, match.range.first), false)
                runs += NoteRun(values[match.groupValues[1]] ?: "", true)
                last = match.range.last + 1
            }

            runs += NoteRun(text.substring(last), false)

            return runs.filter { it.text.isNotEmpty() }
        }

        /**
         * A provider's mark, by the kind the API names: its own for the providers Canopy knows, the
         * generic one for any other.
         */
        fun mark(kind: String): ProviderMark =
            when (kind) {
                "google" -> ProviderMark.GOOGLE
                "github" -> ProviderMark.GITHUB
                "microsoft" -> ProviderMark.MICROSOFT
                "apple" -> ProviderMark.APPLE
                else -> ProviderMark.GENERIC
            }

        /**
         * How the person proves it's them before a change, from `step_up_proofs`: the second
         * factors offered, else the password, else an emailed code.
         */
        fun proof(security: AccountSecurity): AccountProof {
            val proofs = security.stepUpProofs.map { it.rawValue }
            val factors = SecondProof.entries.filter { it.rawValue in proofs }

            if (factors.isNotEmpty()) {
                return AccountProof.Factors(factors)
            }

            if ("password" in proofs) {
                return AccountProof.Password
            }

            if ("email_code" in proofs) {
                return AccountProof.EmailCode
            }

            return AccountProof.None
        }

        /**
         * The factor a change form proves with: the one chosen when it is offered, else a passkey
         * where this device can use one, else the first that takes a code.
         */
        fun activeProof(
            factors: List<SecondProof>,
            selected: SecondProof?,
            passkeyUsable: Boolean,
        ): SecondProof {
            val offered = factors.filter { it != SecondProof.WEBAUTHN || passkeyUsable }

            if (selected != null && selected in offered) {
                return selected
            }

            if (SecondProof.WEBAUTHN in factors && passkeyUsable) {
                return SecondProof.WEBAUTHN
            }

            return factors.firstOrNull { it != SecondProof.WEBAUTHN } ?: SecondProof.WEBAUTHN
        }

        /** The line that says how to prove with `factor`. */
        fun proofHint(factor: SecondProof): AccountWordingKey =
            when (factor) {
                SecondProof.WEBAUTHN -> AccountWordingKey.STEP_UP_WEBAUTHN_HINT
                SecondProof.TOTP -> AccountWordingKey.STEP_UP_TOTP_HINT
                SecondProof.RECOVERY_CODE -> AccountWordingKey.STEP_UP_RECOVERY_HINT
            }

        /** A factor's name in the choice (`stepUp.factor_tab.<factor>`). */
        fun proofTab(factor: SecondProof): AccountWordingKey =
            when (factor) {
                SecondProof.WEBAUTHN -> AccountWordingKey.STEP_UP_FACTOR_TAB_WEBAUTHN
                SecondProof.TOTP -> AccountWordingKey.STEP_UP_FACTOR_TAB_TOTP
                SecondProof.RECOVERY_CODE -> AccountWordingKey.STEP_UP_FACTOR_TAB_RECOVERY_CODE
            }

        /** A factor's icon. */
        fun proofIcon(factor: SecondProof): FormIcon =
            when (factor) {
                SecondProof.WEBAUTHN -> FormIcon.KEY
                SecondProof.TOTP -> FormIcon.PHONE
                SecondProof.RECOVERY_CODE -> FormIcon.LOCK
            }

        /** A factor's title in the list of ways to prove it's you. */
        fun methodTitle(factor: SecondProof): WordingKey =
            when (factor) {
                SecondProof.WEBAUTHN -> WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_TITLE
                SecondProof.TOTP -> WordingKey.MFA_CHALLENGE_METHODS_TOTP_TITLE
                SecondProof.RECOVERY_CODE -> WordingKey.MFA_CHALLENGE_METHODS_RECOVERY_CODE_TITLE
            }

        /** A factor's detail in the list of ways to prove it's you. */
        fun methodDetail(factor: SecondProof): WordingKey =
            when (factor) {
                SecondProof.WEBAUTHN -> WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_DETAIL
                SecondProof.TOTP -> WordingKey.MFA_CHALLENGE_METHODS_TOTP_DETAIL
                SecondProof.RECOVERY_CODE -> WordingKey.MFA_CHALLENGE_METHODS_RECOVERY_CODE_DETAIL
            }
    }
}

/** A short device name ("Chrome on macOS") for a user-agent string, as the hosted page reads it. */
internal object DeviceNames {
    /** The browser a user-agent string names, first match first. */
    val BROWSERS: List<Pair<Regex, String>> =
        listOf(
            Regex("""\bEdg(e|A|iOS)?/""") to "Edge",
            Regex("""\b(OPR|Opera)/""") to "Opera",
            Regex("""\b(Firefox|FxiOS)/""") to "Firefox",
            Regex("""\bSamsungBrowser/""") to "Samsung Internet",
            Regex("""\b(Chrome|CriOS)/""") to "Chrome",
            Regex("""\bVersion/[\d.]+.*\bSafari/""") to "Safari",
        )

    /** The operating system a user-agent string names, first match first. */
    val SYSTEMS: List<Pair<Regex, String>> =
        listOf(
            Regex("""\biPhone\b""") to "iOS",
            Regex("""\biPad\b""") to "iPadOS",
            Regex("""\bAndroid\b""") to "Android",
            Regex("""\bWindows NT\b""") to "Windows",
            Regex("""\bCrOS\b""") to "ChromeOS",
            Regex("""\bMac OS X\b""") to "macOS",
            Regex("""\bLinux\b""") to "Linux",
        )

    private val PHONE = Regex("mobile|iphone|android", RegexOption.IGNORE_CASE)

    fun first(table: List<Pair<Regex, String>>, value: String): String? =
        table.firstOrNull { it.first.containsMatchIn(value) }?.second

    /**
     * The name for `userAgent`: the browser on the system when both are known, else whichever is,
     * else `fallback`.
     */
    fun name(userAgent: String?, fallback: String, words: Words): String {
        if (userAgent.isNullOrEmpty()) {
            return fallback
        }

        val browser = first(BROWSERS, userAgent)
        val system = first(SYSTEMS, userAgent)

        if (browser != null && system != null) {
            return words.get(
                AccountWordingKey.DEVICE_NAME,
                mapOf("browser" to WordValue.of(browser), "os" to WordValue.of(system)),
            )
        }

        return browser ?: system ?: fallback
    }

    /**
     * The icon a session's row wears: a question for no user-agent, a phone for a phone's, else a
     * laptop.
     */
    fun icon(userAgent: String?): FormIcon {
        if (userAgent.isNullOrEmpty()) {
            return FormIcon.QUESTION
        }

        return if (PHONE.containsMatchIn(userAgent)) FormIcon.PHONE else FormIcon.LAPTOP
    }
}

/** The codes that say the session is over: a call refused with one ends the form. */
internal object SessionOver {
    val CODES: Set<String> =
        setOf(
            "login_required",
            "auth.invalid_token",
            "auth.missing_token",
            "auth.no_account_context",
            "auth.account_deactivated",
        )

    fun ends(error: Throwable): Boolean = (error as? CanopyError)?.code?.let { it in CODES } == true
}
