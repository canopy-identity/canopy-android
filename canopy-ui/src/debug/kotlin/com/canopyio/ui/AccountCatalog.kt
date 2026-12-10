package com.canopyio.ui

import com.canopyio.AccountFactor
import com.canopyio.AccountProfile
import com.canopyio.AccountSecurity
import com.canopyio.AccountSession
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.LinkedAccount
import com.canopyio.SignupFieldProblem
import com.canopyio.TotpEnrollmentStart
import com.canopyio.TrustedDevice
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the account form's reads could answer, built from the JSON the API sends, so the catalog and
 * the tests draw the security settings and the profile on the same values.
 */
internal object AccountSamples {
    const val EMAIL: String = "ada@example.test"

    /** The dates the samples carry: each is written as a day. */
    const val ENROLLED: String = "2026-03-14T09:30:00.000Z"
    const val USED: String = "2026-11-02T16:05:00.000Z"
    const val SEEN: String = "2026-11-20T08:00:00.000Z"

    /** A user-agent string for each kind of device the session rows name. */
    const val MAC_CHROME: String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"
    const val IPHONE_SAFARI: String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like " +
            "Gecko) Version/18.1 Mobile/15E148 Safari/604.1"
    const val WINDOWS_FIREFOX: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"

    /** A JSON object of `pairs`, a `null` written as JSON null, lists and maps as JSON. */
    fun json(vararg pairs: Pair<String, Any?>): JSONObject = json(pairs.toMap())

    fun json(map: Map<String, Any?>): JSONObject {
        val made = JSONObject()

        map.forEach { (key, value) -> made.put(key, jsonValue(value)) }

        return made
    }

    private fun jsonValue(value: Any?): Any =
        when (value) {
            null -> JSONObject.NULL
            is Map<*, *> -> json(value.entries.associate { it.key.toString() to it.value })
            is List<*> -> JSONArray(value.map { jsonValue(it) })
            else -> value
        }

    /** Ada's profile, with `change` over its JSON. */
    fun profile(change: Map<String, Any?> = emptyMap()): AccountProfile =
        AccountProfile.fromJson(
            json(
                mapOf(
                    "id" to "00000000-0000-4000-8000-000000000001",
                    "email" to EMAIL,
                    "first_name" to "Ada",
                    "last_name" to "Lovelace",
                    "avatar_url" to null,
                    "email_verified" to true,
                    "has_password" to true,
                    "email_managed_by_sso" to false,
                    "name_managed" to false,
                    "profile" to emptyMap<String, Any?>(),
                    "version" to 3,
                    "created_at" to ENROLLED,
                ) + change
            )
        )

    /**
     * What the person may do, as `get_security` answers for someone with a password and no second
     * factor, with `change` over it.
     */
    fun security(change: Map<String, Any?> = emptyMap()): AccountSecurity =
        AccountSecurity.fromJson(
            json(
                mapOf(
                    "two_step_enabled" to false,
                    "recovery_codes_remaining" to 0,
                    "can_add_second_factor" to true,
                    "second_factor_kinds" to listOf("totp", "webauthn"),
                    "can_add_sign_in_passkey" to true,
                    "can_set_password" to false,
                    "can_change_password" to true,
                    "can_change_email" to true,
                    "step_up_proofs" to listOf("password"),
                    "linkable_social_providers" to emptyList<Any?>(),
                ) + change
            )
        )

    /** A method the person holds: a second factor unless `secondFactor` is false (a passkey). */
    fun factor(
        id: String,
        type: String,
        label: String,
        lastUsed: String? = USED,
        secondFactor: Boolean = true,
        allowed: Boolean = true,
    ): AccountFactor =
        AccountFactor.fromJson(
            json(
                "id" to id,
                "type" to type,
                "label" to label,
                "enrolled_at" to ENROLLED,
                "last_used_at" to lastUsed,
                "webauthn_rp_id" to null,
                "second_factor" to secondFactor,
                "allowed" to allowed,
                "counts_as_second_factor" to secondFactor,
            )
        )

    fun session(
        id: String,
        userAgent: String?,
        ip: String? = "203.0.113.7",
        current: Boolean = false,
    ): AccountSession =
        AccountSession.fromJson(
            json(
                "id" to id,
                "ip_address" to ip,
                "user_agent" to userAgent,
                "is_current" to current,
                "created_at" to USED,
                "expires_at" to SEEN,
            )
        )

    fun device(id: String, label: String?): TrustedDevice =
        TrustedDevice.fromJson(
            json(
                "id" to id,
                "environment_id" to "00000000-0000-4000-8000-0000000000e1",
                "label" to label,
                "ip_address" to "203.0.113.7",
                "created_at" to ENROLLED,
                "last_seen_at" to SEEN,
                "expires_at" to SEEN,
            )
        )

    fun link(id: String, kind: String, label: String, email: String? = EMAIL): LinkedAccount =
        LinkedAccount.fromJson(
            json(
                "id" to id,
                "label" to label,
                "slug" to kind,
                "kind" to kind,
                "email" to email,
                "linked_at" to ENROLLED,
                "last_used_at" to null,
            )
        )

    /** A provider the person can link. */
    fun provider(slug: String, kind: String, label: String): Map<String, Any?> =
        mapOf("slug" to slug, "kind" to kind, "label" to label)

    /** The security settings of someone with a password, this session alone, and nothing more. */
    fun plain(): AccountOverview =
        AccountOverview(
            security = security(),
            profile = profile(),
            factors = emptyList(),
            devices = emptyList(),
            sessions = listOf(session("s1", IPHONE_SAFARI, current = true)),
            sessionsTotal = 1,
            links = emptyList(),
        )

    /**
     * The security settings with something in every list: a sign-in passkey, two second factors
     * (one no longer accepted), recovery codes, sessions past the first page, two trusted devices,
     * a linked account and a provider to link.
     */
    fun full(): AccountOverview =
        AccountOverview(
            security =
                security(
                    mapOf(
                        "two_step_enabled" to true,
                        "recovery_codes_remaining" to 8,
                        "step_up_proofs" to listOf("totp", "webauthn", "recovery_code"),
                        "linkable_social_providers" to
                            listOf(provider("github", "github", "GitHub")),
                    )
                ),
            profile = profile(),
            factors =
                listOf(
                    factor("f1", "webauthn", "MacBook Touch ID", secondFactor = false),
                    factor("f2", "totp", "Authenticator"),
                    factor("f3", "webauthn", "YubiKey 5C", lastUsed = null, allowed = false),
                ),
            devices = listOf(device("d1", MAC_CHROME), device("d2", null)),
            sessions =
                listOf(
                    session("s1", IPHONE_SAFARI, current = true),
                    session("s2", MAC_CHROME),
                    session("s3", WINDOWS_FIREFOX, ip = null),
                    session("s4", null),
                ),
            sessionsTotal = 12,
            links = listOf(link("l1", "google", "Google")),
        )

    /**
     * The Environment's own fields a profile shows: one of each type, the person may see each, and
     * change all but `locked`.
     */
    fun profileFields(locked: Set<String> = setOf("employee_id")): List<Map<String, Any?>> {
        val own = { key: String, type: String, required: Boolean, more: Map<String, Any?> ->
            mapOf(
                "key" to key,
                "type" to type,
                "required" to required,
                "label" to key.replaceFirstChar { it.uppercase() },
                "person_can_see" to true,
                "person_can_edit" to (key !in locked),
            ) + more
        }

        return listOf(
            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
            mapOf("key" to "email", "type" to "built_in", "required" to true),
            own("company", "short_text", true, mapOf("max_length" to 80)),
            own("about", "long_text", false, mapOf("max_length" to 500)),
            own(
                "team",
                "dropdown",
                false,
                mapOf(
                    "choices" to
                        listOf(
                            mapOf("value" to "eng", "label" to "Engineering"),
                            mapOf("value" to "ops", "label" to "Operations"),
                        )
                ),
            ),
            own("seats", "number", false, mapOf("min" to 1, "max" to 50)),
            own("newsletter", "checkbox", false, emptyMap()),
            own("employee_id", "short_text", false, emptyMap()),
            mapOf("key" to "password", "type" to "built_in", "required" to true),
        )
    }

    /** The answers saved for [profileFields]. */
    val ANSWERS: Map<String, Any?> =
        mapOf(
            "company" to "Analytical Engines",
            "team" to "eng",
            "seats" to 4,
            "newsletter" to true,
            "employee_id" to "E-1815",
        )
}

/** One state of the account form, with what its describers need beside it. */
internal data class AccountCatalogEntry(
    /** `<group>/<state>`, unique in the catalog. */
    val id: String,
    val state: AccountState,
    val config: DirectAuthConfig,
    val words: Words,
    /** What is typed when the state is opened. */
    val fields: FormFields,
    val activity: Activity?,
    val platform: FormPlatform,
    val hasReturnUrl: Boolean,
    /** The security settings a change screen reads what the person holds from. */
    val data: AccountOverview?,
) {
    /**
     * The screen, as the describers draw it with `typed` in its fields. Dates are written in UTC so
     * a state reads the same on every device.
     */
    fun content(typed: FormFields = fields): ScreenContent =
        AccountScreens(
                config,
                words,
                typed,
                activity,
                platform,
                hasReturnUrl,
                TimeZone.getTimeZone("UTC"),
                data,
            )
            .describe(state)
}

/**
 * A state of the account form's name as the catalog groups it, `<group>/<state>`: the screen, then
 * what it shows (which sections and lists, or where the profile's changes stand), then the message
 * in its alert slot and whether the input checks stopped it.
 */
internal fun accountStateName(state: AccountState): String {
    val parts = mutableListOf<String>()
    val group: String

    when (val page = state.page) {
        is AccountPage.Security -> {
            val data = page.overview
            val twoStepOn = data.factors.any { it.countsAsSecondFactor }

            group = "account-security"
            parts +=
                when {
                    twoStepOn -> "two-step-on"
                    data.security.canAddSecondFactor -> "two-step-off"
                    else -> "no-two-step"
                }
            parts += flag(data.devices.isNotEmpty(), "trusted")
        }
        is AccountPage.Profile -> {
            val profile = page.page

            group = "account-profile"
            parts += flag(profile.profile.nameManaged, "managed")
            parts +=
                flag(profile.problems.isNotEmpty(), "refused") +
                    flag(profile.saved, "saved") +
                    flag(profile.edited, "edited")

            if (parts.isEmpty() || parts == listOf("managed")) {
                parts += "open"
            }
        }
        AccountPage.Ended -> {
            group = "account-ended"
            parts += "ended"
        }
        AccountPage.SignedOut -> {
            group = "account-ended"
            parts += "signed-out"
        }
        else -> {
            val (changeGroup, changeParts) = changeName(page)

            group = changeGroup
            parts += changeParts
        }
    }

    state.alert?.let { parts += "alert-${it.tone.rawValue}" }

    if (state.invalid.isNotEmpty()) {
        parts += "invalid"
    }

    return "$group/${parts.joinToString("-")}"
}

/** A change screen's group and what it shows: what was refused, what was chosen, a code sent. */
private fun changeName(page: AccountPage): Pair<String, List<String>> {
    val (group, parts) =
        when (page) {
            is AccountPage.Password -> "account-password" to formFlags(page.form)
            is AccountPage.Email ->
                "account-email" to
                    flag(page.page.ssoManaged, "sso-managed") + formFlags(page.page.form)
            is AccountPage.EmailCode -> "account-email-code" to emptyList()
            is AccountPage.Linked ->
                "account-linked" to
                    listOf(page.page.action.name.lowercase()) + formFlags(page.page.form)
            is AccountPage.StepUp -> {
                val step = page.page

                "account-step-up" to
                    listOf(purposeName(step.purpose)) +
                        listOfNotNull(step.active?.let { "chose-${dashed(it.rawValue)}" }) +
                        flag(step.fieldError, "refused") +
                        flag(step.webauthnFailed, "passkey-failed")
            }
            is AccountPage.FirstProof -> {
                val proof = page.page

                "account-first-proof" to
                    listOf(purposeName(proof.purpose)) +
                        flag(proof.codeSent, "code-sent") +
                        listOfNotNull(proof.errorField?.let { "refused-${dashed(it.rawValue)}" })
            }
            AccountPage.AddMethod -> "account-add-method" to emptyList()
            is AccountPage.AddTotp -> {
                val setup = page.page

                "account-add-totp" to
                    flag(setup.expired, "expired") +
                        flag(setup.codeRejected, "code-rejected") +
                        flag(setup.appNotOpened, "no-app")
            }
            is AccountPage.AddWebAuthn ->
                "account-add-key" to
                    listOf(if (page.passkey) "passkey" else "security-key") +
                        flag(page.failed, "failed")
            is AccountPage.Codes -> "account-codes" to flag(page.page.ackError, "unticked")
            is AccountPage.Confirm -> "account-confirm" to listOf(dashed(page.kind.rawValue))
            is AccountPage.Security,
            is AccountPage.Profile,
            AccountPage.Ended,
            AccountPage.SignedOut -> "account" to emptyList()
        }

    return group to parts.ifEmpty { listOf("open") }
}

/** What a change form shows beyond its fields. */
private fun formFlags(form: ChangeForm): List<String> =
    flag(form.codeSent, "code-sent") +
        listOfNotNull(form.selected?.let { "chose-${dashed(it.rawValue)}" }) +
        listOfNotNull(form.errorField?.let { "refused-${dashed(it.rawValue)}" }) +
        flag(form.webauthnFailed, "passkey-failed")

private fun purposeName(purpose: AccountPurpose): String =
    when (purpose) {
        AccountPurpose.Add -> "add"
        AccountPurpose.AddPasskey -> "add-passkey"
        is AccountPurpose.Remove -> if (purpose.passkey) "remove-passkey" else "remove"
        AccountPurpose.Regenerate -> "regenerate"
    }

private fun dashed(name: String): String = name.replace('_', '-')

private fun flag(on: Boolean, name: String): List<String> = if (on) listOf(name) else emptyList()

/**
 * The account form's states, as the iOS catalog lists them, each named by [accountStateName], with
 * a variant after `~` where one state is shown more than one way.
 */
internal class AccountCatalogStates(private val base: JSONObject, private val words: Words) {
    val entries: MutableList<AccountCatalogEntry> = mutableListOf()

    /** The configuration with `changes` over the recorded one, on a device that runs passkeys. */
    private fun config(changes: Map<String, Any?> = emptyMap()): DirectAuthConfig {
        val json = JSONObject(base.toString())

        json.put("native_passkeys_available", true)
        changes.forEach { (key, value) ->
            json.put(key, AccountSamples.json("value" to value).get("value"))
        }

        return DirectAuthConfig.fromJson(json)
    }

    /** Adds `state` under its name, with `variant` after `~` where the name is taken. */
    private fun add(
        state: AccountState,
        config: DirectAuthConfig,
        variant: String? = null,
        fields: FormFields? = null,
        activity: FormAction? = null,
        platform: FormPlatform = PHONE,
        hasReturnUrl: Boolean = true,
        data: AccountOverview? = null,
    ) {
        val name = accountStateName(state)
        val page = state.page
        val typed =
            fields
                ?: if (page is AccountPage.Profile) {
                    ProfileForm(config, words, page.page.profile).fields
                } else {
                    FormFields()
                }
        val held = data ?: (page as? AccountPage.Security)?.overview

        entries +=
            AccountCatalogEntry(
                variant?.let { "$name~$it" } ?: name,
                state,
                config,
                words,
                typed,
                activity?.let { Activity(it) },
                platform,
                hasReturnUrl,
                held,
            )
    }

    fun build(): List<AccountCatalogEntry> {
        security()
        profile()
        ended()
        notices()
        password()
        email()
        linked()
        stepUp()
        firstProof()
        adding()
        codesAndConfirm()

        return entries
    }

    private fun m(key: AccountWordingKey, vars: WordVars = emptyMap()): String =
        words.get(key, vars)

    private fun error(key: AccountWordingKey, vars: WordVars = emptyMap()): FormMessage =
        FormMessage(FormMessage.Tone.ERROR, m(key, vars))

    private fun named(name: String): WordVars = mapOf("name" to WordValue.of(name))

    // The security settings

    private fun security() {
        val plain = config()
        val none = AccountSamples.plain()
        val full = AccountSamples.full()

        add(AccountState(AccountPage.Security(none)), plain)
        add(
            AccountState(AccountPage.Security(none)),
            plain,
            variant = "no-passkeys",
            platform = FormPlatform(passkeys = false, webAuthn = true),
        )
        add(
            AccountState(
                AccountPage.Security(none),
                FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.COMMON_GENERIC_ERROR)),
            ),
            plain,
        )

        val hidden =
            none.copy(
                security =
                    AccountSamples.security(
                        mapOf("can_add_second_factor" to false, "can_add_sign_in_passkey" to false)
                    )
            )

        add(AccountState(AccountPage.Security(hidden)), plain)

        val other =
            hidden.copy(
                security =
                    AccountSamples.security(
                        mapOf(
                            "can_add_second_factor" to false,
                            "can_change_password" to false,
                            "can_set_password" to true,
                            "can_change_email" to false,
                        )
                    )
            )

        add(
            AccountState(AccountPage.Security(other)),
            plain,
            variant = "set-password-email-managed",
        )
        add(AccountState(AccountPage.Security(full)), plain)
        add(
            AccountState(AccountPage.Security(full)),
            plain,
            variant = "no-return-url",
            hasReturnUrl = false,
        )
        add(
            AccountState(AccountPage.Security(full)),
            plain,
            variant = "busy",
            activity = FormAction.SignOutSession("s2"),
        )
        add(
            AccountState(
                AccountPage.Security(full),
                FormMessage(
                    FormMessage.Tone.SUCCESS,
                    m(AccountWordingKey.NOTICE_SESSION_SIGNED_OUT),
                ),
            ),
            plain,
        )

        val settled =
            full.copy(
                devices = emptyList(),
                sessions = full.sessions.take(2),
                sessionsTotal = 2,
                factors = full.factors.filter { it.allowed },
                security =
                    AccountSamples.security(
                        mapOf(
                            "two_step_enabled" to true,
                            "recovery_codes_remaining" to 3,
                            "can_add_second_factor" to false,
                        )
                    ),
            )

        add(AccountState(AccountPage.Security(settled)), plain)

        // A security key is the only method the Environment allows, and this device cannot use
        // one: nothing offers to add a method.
        val keyUnusable = FormPlatform(passkeys = false, webAuthn = false)
        val keyOnlyOff =
            none.copy(
                security =
                    AccountSamples.security(mapOf("second_factor_kinds" to listOf("webauthn")))
            )
        val keyOnlyOn =
            full.copy(
                security =
                    AccountSamples.security(
                        mapOf(
                            "two_step_enabled" to true,
                            "recovery_codes_remaining" to 8,
                            "step_up_proofs" to listOf("totp", "webauthn", "recovery_code"),
                            "second_factor_kinds" to listOf("webauthn"),
                        )
                    )
            )

        add(
            AccountState(AccountPage.Security(keyOnlyOff)),
            plain,
            variant = "key-unusable",
            platform = keyUnusable,
        )
        add(
            AccountState(AccountPage.Security(keyOnlyOn)),
            plain,
            variant = "key-unusable",
            platform = keyUnusable,
        )
    }

    // The profile

    private fun problem(key: String, code: String): SignupFieldProblem =
        SignupFieldProblem.fromJson(
            AccountSamples.json("key" to key, "code" to code, "message" to "")
        )

    private fun profile() {
        val names = config()
        val own = config(mapOf("signup_fields" to AccountSamples.profileFields()))
        val allLocked =
            config(
                mapOf(
                    "signup_fields" to
                        AccountSamples.profileFields(
                            setOf("company", "about", "team", "seats", "newsletter", "employee_id")
                        )
                )
            )
        val answered = AccountSamples.profile(mapOf("profile" to AccountSamples.ANSWERS))
        val managed =
            AccountSamples.profile(
                mapOf("profile" to AccountSamples.ANSWERS, "name_managed" to true)
            )
        val edited =
            FormFields(
                firstName = "Augusta",
                lastName = "Lovelace",
                profile = ProfileForm.formValues(answered.profile) + ("company" to "Babbage & Co"),
            )
        val page = ProfilePage(answered)
        val editing = page.copy(edited = true)

        add(AccountState(AccountPage.Profile(page)), own)
        add(
            AccountState(AccountPage.Profile(ProfilePage(AccountSamples.profile()))),
            names,
            variant = "names-only",
        )
        add(AccountState(AccountPage.Profile(ProfilePage(managed))), own)
        add(
            AccountState(AccountPage.Profile(ProfilePage(managed))),
            allLocked,
            variant = "read-only",
        )
        add(AccountState(AccountPage.Profile(editing)), own, fields = edited)
        add(AccountState(AccountPage.Profile(editing)), own, variant = "clean")
        add(
            AccountState(AccountPage.Profile(editing)),
            own,
            variant = "saving",
            fields = edited,
            activity = FormAction.SaveProfile,
        )
        add(AccountState(AccountPage.Profile(ProfilePage(answered, saved = true))), own)
        add(
            AccountState(AccountPage.Profile(page), error(AccountWordingKey.PROFILE_CONFLICT)),
            own,
        )

        val refusedOne = ProfilePage(answered, problems = listOf(problem("company", "required")))
        val refusedTwo =
            ProfilePage(
                answered,
                problems = listOf(problem("company", "required"), problem("seats", "too_high")),
            )
        val stray = ProfilePage(answered, problems = listOf(problem("retired", "not_asked")))
        val cleared =
            FormFields(
                firstName = "Ada",
                lastName = "Lovelace",
                profile = ProfileForm.formValues(answered.profile) + ("company" to ""),
            )

        add(AccountState(AccountPage.Profile(refusedOne)), own, fields = cleared)
        add(AccountState(AccountPage.Profile(refusedTwo)), own, variant = "two", fields = cleared)
        add(AccountState(AccountPage.Profile(stray)), own, variant = "stray")
        add(
            AccountState(
                AccountPage.Profile(editing),
                invalid =
                    listOf(
                        InvalidInput(
                            FieldKey.Profile("company"),
                            InputProblem.REQUIRED,
                            FormAction.SaveProfile,
                        )
                    ),
            ),
            own,
            fields = cleared,
        )
    }

    // The session ending

    private fun ended() {
        val plain = config()

        add(AccountState(AccountPage.Ended), plain)
        add(AccountState(AccountPage.SignedOut), plain)
    }

    // What an action did

    /** The security settings saying what each change did. */
    private fun notices() {
        val plain = config()
        val none = AccountSamples.plain()
        val notices =
            listOf(
                Triple("password-set", AccountWordingKey.NOTICE_PASSWORD_SET, null),
                Triple("password-changed", AccountWordingKey.NOTICE_PASSWORD_CHANGED, null),
                Triple("email-changed", AccountWordingKey.NOTICE_EMAIL_CHANGED, null),
                Triple("account-linked", AccountWordingKey.NOTICE_ACCOUNT_LINKED, "GitHub"),
                Triple("account-unlinked", AccountWordingKey.NOTICE_ACCOUNT_UNLINKED, "Google"),
                Triple("method-added", AccountWordingKey.NOTICE_METHOD_ADDED, "Authenticator"),
                Triple("method-removed", AccountWordingKey.NOTICE_METHOD_REMOVED, "YubiKey 5C"),
                Triple("passkey-added", AccountWordingKey.NOTICE_PASSKEY_ADDED, "MacBook Touch ID"),
                Triple("codes-regenerated", AccountWordingKey.NOTICE_CODES_REGENERATED, null),
                Triple("devices-revoked", AccountWordingKey.NOTICE_DEVICES_REVOKED, null),
                Triple(
                    "other-sessions-signed-out",
                    AccountWordingKey.NOTICE_OTHER_SESSIONS_SIGNED_OUT,
                    null,
                ),
            )

        for ((variant, key, name) in notices) {
            val text = m(key, name?.let { named(it) } ?: emptyMap())

            add(
                AccountState(
                    AccountPage.Security(none),
                    FormMessage(FormMessage.Tone.SUCCESS, text),
                ),
                plain,
                variant = variant,
            )
        }

        add(
            AccountState(
                AccountPage.Security(AccountSamples.full().copy(factors = emptyList())),
                error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LINK_TAKEN, named("GitHub")),
            ),
            plain,
            variant = "link-taken",
        )
    }

    // The change screens

    /** The overview a change screen reads, with `proofs` as the person's `step_up_proofs`. */
    private fun held(
        proofs: List<String>,
        change: Map<String, Any?> = emptyMap(),
    ): AccountOverview =
        AccountSamples.plain()
            .copy(
                security =
                    AccountSamples.security(
                        mapOf(
                            "step_up_proofs" to proofs,
                            "recovery_codes_remaining" to if ("recovery_code" in proofs) 8 else 0,
                        ) + change
                    )
            )

    /** The overview of a person who signs in with no password and no second factor. */
    private fun emailOnly(): AccountOverview =
        held(
            listOf("email_code"),
            mapOf("can_change_password" to false, "can_set_password" to true),
        )

    private fun password() {
        val plain = config()
        val byPassword = held(listOf("password"))
        val factors = held(FACTOR_PROOFS)
        val totp = held(listOf("totp"))
        val passkeyOnly = held(listOf("webauthn"))
        val email = emailOnly()
        val page = { form: ChangeForm -> AccountPage.Password(form) }

        add(AccountState(page(ChangeForm())), plain, data = byPassword)
        add(
            AccountState(page(ChangeForm())),
            plain,
            variant = "busy",
            activity = FormAction.SavePassword,
            data = byPassword,
        )
        add(
            AccountState(
                page(ChangeForm(errorField = AccountField.CURRENT_PASSWORD, codeSent = true)),
                error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(
                page(ChangeForm(errorField = AccountField.CONFIRM_PASSWORD, codeSent = true)),
                error(AccountWordingKey.PASSWORD_MISMATCH),
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(
                page(ChangeForm(errorField = AccountField.NEW_PASSWORD, codeSent = true)),
                error(AccountWordingKey.ACCOUNT_BREACHED),
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(
                page(ChangeForm(errorField = AccountField.NEW_PASSWORD, codeSent = true)),
                error(
                    AccountWordingKey.ACCOUNT_LENGTH,
                    mapOf(
                        "min" to WordValue.of(plain.passwordPolicy.minLength),
                        "max" to WordValue.of(plain.passwordPolicy.maxLength),
                    ),
                ),
            ),
            plain,
            variant = "length",
            data = byPassword,
        )
        add(AccountState(page(ChangeForm())), plain, variant = "factors", data = factors)
        add(
            AccountState(page(ChangeForm(selected = SecondProof.TOTP))),
            plain,
            variant = "factors",
            data = factors,
        )
        add(
            AccountState(
                page(
                    ChangeForm(
                        selected = SecondProof.WEBAUTHN,
                        codeSent = true,
                        webauthnFailed = true,
                    )
                )
            ),
            plain,
            data = factors,
        )
        add(
            AccountState(
                page(
                    ChangeForm(
                        errorField = AccountField.CODE,
                        selected = SecondProof.TOTP,
                        codeSent = true,
                    )
                ),
                error(AccountWordingKey.STEP_UP_INVALID),
            ),
            plain,
            data = factors,
        )
        add(AccountState(page(ChangeForm())), plain, variant = "one-factor", data = totp)
        add(
            AccountState(page(ChangeForm())),
            plain,
            variant = "passkey-unusable",
            platform = FormPlatform(passkeys = false, webAuthn = false),
            data = passkeyOnly,
        )
        add(AccountState(page(ChangeForm())), plain, variant = "set-email-code", data = email)
        add(AccountState(page(ChangeForm(codeSent = true))), plain, variant = "set", data = email)
    }

    private fun email() {
        val plain = config()
        val byPassword = held(listOf("password"))
        val factors = held(FACTOR_PROOFS)
        val email = emailOnly()
        val typed = FormFields(email = "ada@analytical.example")

        add(AccountState(AccountPage.Email(EmailPage())), plain, data = byPassword)
        add(
            AccountState(AccountPage.Email(EmailPage())),
            plain,
            variant = "factors",
            data = factors,
        )
        add(
            AccountState(AccountPage.Email(EmailPage())),
            plain,
            variant = "email-code",
            data = email,
        )
        add(
            AccountState(AccountPage.Email(EmailPage(ChangeForm(codeSent = true)))),
            plain,
            data = email,
        )
        add(
            AccountState(
                AccountPage.Email(
                    EmailPage(
                        ChangeForm(errorField = AccountField.NEW_EMAIL, codeSent = true),
                        newEmail = AccountSamples.EMAIL,
                    )
                ),
                error(AccountWordingKey.ACCOUNT_SAME_EMAIL),
            ),
            plain,
            fields = FormFields(email = AccountSamples.EMAIL),
            data = byPassword,
        )
        add(
            AccountState(
                AccountPage.Email(
                    EmailPage(
                        ChangeForm(errorField = AccountField.CURRENT_PASSWORD, codeSent = true),
                        newEmail = typed.email,
                    )
                ),
                error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
            ),
            plain,
            fields = typed,
            data = byPassword,
        )
        add(
            AccountState(
                AccountPage.Email(EmailPage(ChangeForm(codeSent = true), ssoManaged = true))
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(AccountPage.Email(EmailPage())),
            plain,
            variant = "busy",
            fields = typed,
            activity = FormAction.RequestEmailChange,
            data = byPassword,
        )
        add(AccountState(AccountPage.EmailCode(typed.email)), plain, data = byPassword)
        add(
            AccountState(
                AccountPage.EmailCode(typed.email),
                error(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_INVALID),
            ),
            plain,
            data = byPassword,
        )
    }

    private fun linked() {
        val plain = config()
        val byPassword = held(listOf("password"))
        val factors = held(FACTOR_PROOFS)
        val email = emailOnly()
        val link = LinkedPage(LinkedPage.Action.LINK, "github", "GitHub")
        val unlink = LinkedPage(LinkedPage.Action.UNLINK, "l1", "Google")
        val sent = link.copy(form = ChangeForm(codeSent = true))
        val wrong =
            link.copy(
                form = ChangeForm(errorField = AccountField.CURRENT_PASSWORD, codeSent = true)
            )

        add(AccountState(AccountPage.Linked(link)), plain, data = byPassword)
        add(AccountState(AccountPage.Linked(link)), plain, variant = "factors", data = factors)
        add(AccountState(AccountPage.Linked(link)), plain, variant = "email-code", data = email)
        add(AccountState(AccountPage.Linked(sent)), plain, data = email)
        add(
            AccountState(
                AccountPage.Linked(wrong),
                error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(
                AccountPage.Linked(sent),
                error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_ALREADY_LINKED, named("GitHub")),
            ),
            plain,
            variant = "already-linked",
            data = byPassword,
        )
        add(
            AccountState(AccountPage.Linked(link)),
            plain,
            variant = "linking",
            activity = FormAction.SubmitLinked,
            data = byPassword,
        )
        add(AccountState(AccountPage.Linked(unlink)), plain, data = byPassword)
        add(
            AccountState(AccountPage.Linked(unlink)),
            plain,
            variant = "unlinking",
            activity = FormAction.SubmitLinked,
            data = byPassword,
        )
        add(
            AccountState(
                AccountPage.Linked(unlink.copy(form = ChangeForm(codeSent = true))),
                error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LAST_SIGN_IN_METHOD),
            ),
            plain,
            variant = "last-sign-in-method",
            data = email,
        )
    }

    private fun stepUp() {
        val plain = config()
        val factors = held(FACTOR_PROOFS)
        val none = held(emptyList())
        val codesOnly = held(listOf("password"), mapOf("recovery_codes_remaining" to 4))
        val remove = AccountPurpose.Remove("f2", "Authenticator", passkey = false)
        val removePasskey = AccountPurpose.Remove("f1", "MacBook Touch ID", passkey = true)
        val page = { step: StepUpPage -> AccountPage.StepUp(step) }

        add(AccountState(page(StepUpPage(AccountPurpose.Add))), plain, data = factors)
        add(
            AccountState(page(StepUpPage(AccountPurpose.Add, active = SecondProof.WEBAUTHN))),
            plain,
            data = factors,
        )
        add(
            AccountState(page(StepUpPage(AccountPurpose.Add, active = SecondProof.WEBAUTHN))),
            plain,
            variant = "busy",
            activity = FormAction.ProveWithPasskey,
            data = factors,
        )
        add(
            AccountState(
                page(
                    StepUpPage(
                        AccountPurpose.Add,
                        active = SecondProof.WEBAUTHN,
                        webauthnFailed = true,
                    )
                )
            ),
            plain,
            data = factors,
        )
        add(
            AccountState(page(StepUpPage(AccountPurpose.Add, active = SecondProof.RECOVERY_CODE))),
            plain,
            data = factors,
        )
        add(
            AccountState(
                page(StepUpPage(AccountPurpose.Add, active = SecondProof.TOTP, fieldError = true)),
                error(AccountWordingKey.STEP_UP_INVALID),
            ),
            plain,
            data = factors,
        )
        add(AccountState(page(StepUpPage(AccountPurpose.AddPasskey))), plain, data = factors)
        add(AccountState(page(StepUpPage(remove))), plain, data = factors)
        add(AccountState(page(StepUpPage(removePasskey))), plain, data = factors)
        add(AccountState(page(StepUpPage(AccountPurpose.Regenerate))), plain, data = factors)
        add(
            AccountState(page(StepUpPage(AccountPurpose.Regenerate))),
            plain,
            variant = "codes-only",
            data = codesOnly,
        )
        add(
            AccountState(page(StepUpPage(AccountPurpose.Regenerate))),
            plain,
            variant = "no-factor",
            data = none,
        )
        add(
            AccountState(page(StepUpPage(AccountPurpose.Add))),
            plain,
            variant = "no-factor",
            data = held(emptyList(), mapOf("can_add_second_factor" to false)),
        )
    }

    private fun firstProof() {
        val plain = config()
        val byPassword = held(listOf("password"))
        val email = emailOnly()
        val none = held(emptyList())
        val remove = AccountPurpose.Remove("f1", "MacBook Touch ID", passkey = true)
        val page = { proof: FirstProofPage -> AccountPage.FirstProof(proof) }

        add(AccountState(page(FirstProofPage(AccountPurpose.Add))), plain, data = byPassword)
        add(
            AccountState(
                page(
                    FirstProofPage(
                        AccountPurpose.Add,
                        codeSent = true,
                        errorField = AccountField.CURRENT_PASSWORD,
                    )
                ),
                error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
            ),
            plain,
            data = byPassword,
        )
        add(
            AccountState(page(FirstProofPage(AccountPurpose.Add))),
            plain,
            variant = "email-code",
            data = email,
        )
        add(
            AccountState(page(FirstProofPage(AccountPurpose.Add, codeSent = true))),
            plain,
            data = email,
        )
        add(
            AccountState(
                page(
                    FirstProofPage(
                        AccountPurpose.Add,
                        codeSent = true,
                        errorField = AccountField.CODE,
                    )
                ),
                error(AccountWordingKey.STEP_UP_INVALID),
            ),
            plain,
            data = email,
        )
        add(
            AccountState(page(FirstProofPage(AccountPurpose.Add))),
            plain,
            variant = "no-proof",
            data = none,
        )
        add(
            AccountState(page(FirstProofPage(AccountPurpose.AddPasskey))),
            plain,
            data = byPassword,
        )
        add(
            AccountState(page(FirstProofPage(AccountPurpose.AddPasskey))),
            plain,
            variant = "no-proof",
            data = none,
        )
        add(AccountState(page(FirstProofPage(remove))), plain, data = byPassword)
        add(
            AccountState(page(FirstProofPage(remove))),
            plain,
            variant = "no-proof",
            data = none,
        )
    }

    private fun adding() {
        val plain = config()
        val factors = held(FACTOR_PROOFS)
        val totpOnly = held(listOf("password"), mapOf("second_factor_kinds" to listOf("totp")))
        val enrollment =
            TotpEnrollmentStart.fromJson(
                AccountSamples.json(
                    "enrollment_token" to "enrollment",
                    "otpauth_uri" to "otpauth://totp/Example:ada",
                    "manual_entry_key" to "JBSWY3DPEHPK3PXP",
                )
            )
        val setup = TotpSetupPage(enrollment)
        val labelled = FormFields(factorLabel = "iPhone")

        add(AccountState(AccountPage.AddMethod), plain, data = factors)
        add(AccountState(AccountPage.AddMethod), plain, variant = "totp-only", data = totpOnly)
        add(
            AccountState(AccountPage.AddMethod),
            plain,
            variant = "key-unusable",
            platform = FormPlatform(passkeys = false, webAuthn = false),
            data = factors,
        )
        add(
            AccountState(AccountPage.AddMethod),
            plain,
            variant = "busy",
            activity = FormAction.StartAuthenticatorSetup,
            data = factors,
        )
        add(AccountState(AccountPage.AddTotp(setup)), plain, data = factors)
        add(
            AccountState(AccountPage.AddTotp(setup.copy(appNotOpened = true))),
            plain,
            data = factors,
        )
        add(
            AccountState(AccountPage.AddTotp(setup.copy(codeRejected = true))),
            plain,
            fields = labelled,
            data = factors,
        )
        add(AccountState(AccountPage.AddTotp(setup.copy(expired = true))), plain, data = factors)
        add(
            AccountState(AccountPage.AddTotp(setup)),
            plain,
            variant = "busy",
            fields = labelled,
            activity = FormAction.VerifyAuthenticator,
            data = factors,
        )

        val key = { passkey: Boolean, failed: Boolean ->
            AccountState(AccountPage.AddWebAuthn(passkey, failed))
        }

        add(key(false, false), plain, data = factors)
        add(
            key(false, false),
            plain,
            variant = "busy",
            fields = FormFields(factorLabel = "YubiKey 5C"),
            activity = FormAction.AddKey(passkey = false),
            data = factors,
        )
        add(key(false, true), plain, data = factors)
        add(
            key(false, false),
            plain,
            variant = "unsupported",
            platform = FormPlatform(passkeys = false, webAuthn = false),
            data = factors,
        )
        add(key(true, false), plain, data = factors)
        add(
            key(true, false),
            plain,
            variant = "adding",
            fields = FormFields(factorLabel = "iPhone"),
            activity = FormAction.AddKey(passkey = true),
            data = factors,
        )
        add(key(true, true), plain, data = factors)
        add(
            key(true, false),
            plain,
            variant = "unsupported",
            platform = FormPlatform(passkeys = false, webAuthn = true),
            data = factors,
        )
    }

    private fun codesAndConfirm() {
        val plain = config()
        val data = AccountSamples.full()
        val page = CodesPage(CODES)
        val confirm = { kind: ConfirmKind -> AccountState(AccountPage.Confirm(kind)) }

        add(AccountState(AccountPage.Codes(page)), plain, data = data)
        add(AccountState(AccountPage.Codes(page.copy(ackError = true))), plain, data = data)
        add(confirm(ConfirmKind.SIGN_OUT_EVERYWHERE), plain, data = data)
        add(
            confirm(ConfirmKind.SIGN_OUT_EVERYWHERE),
            plain,
            variant = "this-device",
            fields = FormFields(includeThisDevice = true),
            data = data,
        )
        add(
            confirm(ConfirmKind.SIGN_OUT_EVERYWHERE),
            plain,
            variant = "busy",
            activity = FormAction.ConfirmChange,
            data = data,
        )
        add(confirm(ConfirmKind.REVOKE_ALL_DEVICES), plain, data = data)
    }

    companion object {
        /** The proofs of a person with every second factor. */
        val FACTOR_PROOFS: List<String> = listOf("webauthn", "totp", "recovery_code")

        /** A phone that runs passkeys and security keys. */
        val PHONE: FormPlatform = FormPlatform(passkeys = true, webAuthn = true)

        /** The recovery codes the codes screen shows. */
        val CODES: List<String> =
            listOf(
                "a1b2-c3d4",
                "e5f6-g7h8",
                "j9k1-m2n3",
                "p4q5-r6s7",
                "t8u9-v1w2",
                "x3y4-z5a6",
                "b7c8-d9e1",
                "f2g3-h4j5",
                "k6m7-n8p9",
                "q1r2-s3t4",
            )

        /** The account form's groups, in the order the catalog lists them. */
        val GROUPS: List<String> =
            listOf(
                "account-security",
                "account-profile",
                "account-ended",
                "account-password",
                "account-email",
                "account-email-code",
                "account-linked",
                "account-step-up",
                "account-first-proof",
                "account-add-method",
                "account-add-totp",
                "account-add-key",
                "account-codes",
                "account-confirm",
            )

        /**
         * The account form's failed loads: the failure in the words when they were read, and in the
         * built-in English when they were not. The account form has no Cancel.
         */
        fun loads(words: Words, footer: FormFooter?): List<Pair<String, LoadFailure>> {
            val error = CanopyError.Unreachable("https://example.test", "offline")

            return listOf(
                "load/account-failed" to
                    LoadFailure(
                        error,
                        words.get(WordingKey.COMMON_GENERIC_ERROR),
                        FallbackWords.RETRY,
                        FallbackWords.CANCEL,
                        footer,
                    ),
                "load/account-failed-plain" to
                    LoadFailure(
                        error,
                        FallbackWords.ACCOUNT_MESSAGE,
                        FallbackWords.RETRY,
                        FallbackWords.CANCEL,
                    ),
            )
        }
    }
}
