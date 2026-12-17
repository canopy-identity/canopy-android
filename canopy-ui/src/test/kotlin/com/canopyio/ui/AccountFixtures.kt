package com.canopyio.ui

import com.canopyio.AccountFactor
import com.canopyio.AccountProfile
import com.canopyio.AccountSecurity
import com.canopyio.AccountSession
import com.canopyio.AccountSessionPage
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmbeddedForm
import com.canopyio.FactorEnrolled
import com.canopyio.KeyEnrolled
import com.canopyio.LinkedAccount
import com.canopyio.PageInfo
import com.canopyio.RecoveryCodes
import com.canopyio.RefusalDetails
import com.canopyio.SessionSnapshot
import com.canopyio.SignupAnswer
import com.canopyio.SignupFieldProblem
import com.canopyio.StepUpHeld
import com.canopyio.TotpEnrollmentStart
import com.canopyio.TrustedDevice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the account form's reads could answer, built from the JSON the API sends, and the account
 * form's stand-in words: every key answers `T(key)` with the placeholders its English fills, so a
 * test reads which key a screen says without depending on the English.
 */
internal object AccountFixtures {
    const val EMAIL: String = "ada@example.test"

    /** The dates the samples carry: each is written as a day. */
    const val ENROLLED: String = "2026-03-14T09:30:00.000Z"
    const val USED: String = "2026-11-02T16:05:00.000Z"
    const val SEEN: String = "2026-11-20T08:00:00.000Z"

    const val MAC_CHROME: String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"
    const val IPHONE_SAFARI: String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like " +
            "Gecko) Version/18.1 Mobile/15E148 Safari/604.1"
    const val WINDOWS_FIREFOX: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"

    /** The words the account form's text read answered, as recorded. */
    val accountText: DirectAuthText by lazy { DirectAuthText.fromJson(recordedText()) }

    /**
     * The stand-in words: every key of the recorded account words and every key either form reads
     * answers `T(key)` and the placeholders its English fills; each refusal answers `R(code)`.
     */
    val standInText: DirectAuthText by lazy {
        val json = recordedText()
        val english = json.getJSONObject("texts")
        val signIn = FormFixtures.text.texts
        val texts = JSONObject()
        val keys =
            english.keys().asSequence().toList() +
                AccountWordingKey.entries.map { it.key } +
                WordingKey.entries.map { it.key }

        for (key in keys.distinct()) {
            val source = english.optString(key, signIn[key] ?: "")

            texts.put(
                key,
                (listOf("T($key)") + placeholders(source).map { "{{$it}}" }).joinToString(" "),
            )
        }

        val refusals = JSONObject()
        val recorded = json.optJSONObject("refusals") ?: JSONObject()

        for (code in recorded.keys()) {
            refusals.put(code, "R($code)")
        }

        json.put("texts", texts)
        json.put("refusals", refusals)
        DirectAuthText.fromJson(json)
    }

    val words: Words by lazy { Words(standInText) }

    /** What the stand-in words answer for `key`, with `values` filled in, in order. */
    fun said(key: AccountWordingKey, vararg values: String): String =
        (listOf("T(${key.key})") + values).joinToString(" ")

    fun said(key: WordingKey, vararg values: String): String =
        (listOf("T(${key.key})") + values).joinToString(" ")

    private fun recordedText(): JSONObject {
        val case = FormFixtures.cases.first { it.getString("name") == "config-reads-account" }
        val data =
            case
                .getJSONArray("steps")
                .getJSONObject(0)
                .getJSONArray("exchanges")
                .getJSONObject(0)
                .getJSONObject("response")
                .getJSONObject("body")
                .getJSONObject("data")

        return JSONObject(data.toString())
    }

    private val PLACEHOLDER = Regex("""\{\{(\w+)\}\}|\{(\w+),\s*plural""")

    /** The names `text` fills, in order and once each. */
    private fun placeholders(text: String): List<String> =
        PLACEHOLDER.findAll(text)
            .map { it.groupValues[1].ifEmpty { it.groupValues[2] } }
            .distinct()
            .toList()

    /** The recorded configuration for a phone app's account form, with `changes` laid over it. */
    fun config(changes: Map<String, Any?> = emptyMap()): DirectAuthConfig =
        FormFixtures.config(mapOf("native_passkeys_available" to true) + changes)

    fun json(value: Any?): Any? =
        when (value) {
            null -> JSONObject.NULL
            is Map<*, *> ->
                JSONObject().also { json ->
                    value.forEach { (key, item) -> json.put(key.toString(), json(item)) }
                }
            is List<*> -> JSONArray().also { array -> value.forEach { array.put(json(it)) } }
            else -> value
        }

    private fun obj(value: Map<String, Any?>): JSONObject = json(value) as JSONObject

    fun profile(change: Map<String, Any?> = emptyMap()): AccountProfile =
        AccountProfile.fromJson(
            obj(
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

    /** What `get_security` answers for someone with a password and no second factor. */
    fun security(change: Map<String, Any?> = emptyMap()): AccountSecurity =
        AccountSecurity.fromJson(
            obj(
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

    fun factor(
        id: String,
        type: String,
        label: String,
        lastUsed: String? = USED,
        secondFactor: Boolean = true,
        allowed: Boolean = true,
    ): AccountFactor =
        AccountFactor.fromJson(
            obj(
                mapOf(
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
        )

    fun session(
        id: String,
        userAgent: String?,
        ip: String? = "203.0.113.7",
        current: Boolean = false,
    ): AccountSession =
        AccountSession.fromJson(
            obj(
                mapOf(
                    "id" to id,
                    "ip_address" to ip,
                    "user_agent" to userAgent,
                    "is_current" to current,
                    "created_at" to USED,
                    "expires_at" to SEEN,
                )
            )
        )

    fun device(id: String, label: String?): TrustedDevice =
        TrustedDevice.fromJson(
            obj(
                mapOf(
                    "id" to id,
                    "environment_id" to "00000000-0000-4000-8000-0000000000e1",
                    "label" to label,
                    "ip_address" to "203.0.113.7",
                    "created_at" to ENROLLED,
                    "last_seen_at" to SEEN,
                    "expires_at" to SEEN,
                )
            )
        )

    fun link(id: String, kind: String, label: String, email: String? = EMAIL): LinkedAccount =
        LinkedAccount.fromJson(
            obj(
                mapOf(
                    "id" to id,
                    "label" to label,
                    "slug" to kind,
                    "kind" to kind,
                    "email" to email,
                    "linked_at" to ENROLLED,
                    "last_used_at" to null,
                )
            )
        )

    fun provider(slug: String, kind: String, label: String): Map<String, Any?> =
        mapOf("slug" to slug, "kind" to kind, "label" to label)

    /** Someone with a password, this session alone, and nothing more. */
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
     * Something in every list: a sign-in passkey, two second factors (one no longer accepted),
     * recovery codes, sessions past the first page, two trusted devices, a linked account and a
     * provider to link.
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

    /** The overview of someone who proves it's them with `proofs`, with `full()`'s lists. */
    fun held(proofs: List<String>, change: Map<String, Any?> = emptyMap()): AccountOverview =
        full()
            .copy(
                security =
                    security(
                        mapOf(
                            "step_up_proofs" to proofs,
                            "recovery_codes_remaining" to if ("recovery_code" in proofs) 8 else 0,
                            "linkable_social_providers" to
                                listOf(provider("github", "github", "GitHub")),
                        ) + change
                    )
            )

    /** The overview of someone with no password and no second factor. */
    fun emailOnly(): AccountOverview =
        held(
            listOf("email_code"),
            mapOf("can_change_password" to false, "can_set_password" to true),
        )

    /**
     * The Environment's own fields a profile shows: one of each type, all but `locked` editable.
     */
    fun profileFields(locked: Set<String> = setOf("employee_id")): List<Map<String, Any?>> {
        fun own(
            key: String,
            type: String,
            required: Boolean = false,
            more: Map<String, Any?> = emptyMap(),
        ): Map<String, Any?> =
            mapOf(
                "key" to key,
                "type" to type,
                "required" to required,
                "label" to key.replaceFirstChar { it.uppercase() },
                "person_can_see" to true,
                "person_can_edit" to (key !in locked),
            ) + more

        return listOf(
            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
            mapOf("key" to "email", "type" to "built_in", "required" to true),
            own("company", "short_text", required = true, more = mapOf("max_length" to 80)),
            own("about", "long_text", more = mapOf("max_length" to 500)),
            own(
                "team",
                "dropdown",
                more =
                    mapOf(
                        "choices" to
                            listOf(
                                mapOf("value" to "eng", "label" to "Engineering"),
                                mapOf("value" to "ops", "label" to "Operations"),
                            )
                    ),
            ),
            own("seats", "number", more = mapOf("min" to 1, "max" to 50)),
            own("newsletter", "checkbox"),
            own("employee_id", "short_text"),
            mapOf("key" to "password", "type" to "built_in", "required" to true),
        )
    }

    /** The answers saved for `profileFields`. */
    val answers: Map<String, Any?> =
        mapOf(
            "company" to "Analytical Engines",
            "team" to "eng",
            "seats" to 4,
            "newsletter" to true,
            "employee_id" to "E-1815",
        )

    fun enrollment(key: String = "K"): TotpEnrollmentStart =
        TotpEnrollmentStart.fromJson(
            obj(
                mapOf(
                    "enrollment_token" to "e",
                    "otpauth_uri" to "otpauth://totp/Example:ada",
                    "manual_entry_key" to key,
                )
            )
        )

    fun problem(
        key: String,
        code: String,
        more: Map<String, Any?> = emptyMap(),
    ): SignupFieldProblem =
        SignupFieldProblem.fromJson(
            obj(mapOf("key" to key, "code" to code, "message" to "") + more)
        )

    fun refusal(
        code: String,
        status: Int = 400,
        problems: List<SignupFieldProblem> = emptyList(),
    ): CanopyError =
        CanopyError.Refused(
            code,
            null,
            status,
            null,
            if (problems.isEmpty()) null else RefusalDetails(problems, null),
        )

    val unreachable: CanopyError =
        CanopyError.Unreachable("https://auth.example.test/v1/identity/account/security", "offline")

    fun enrolled(type: String, label: String, secondFactor: Boolean): Map<String, Any?> =
        mapOf(
            "id" to "new",
            "type" to type,
            "label" to label,
            "enrolled_at" to ENROLLED,
            "last_used_at" to null,
            "webauthn_rp_id" to null,
            "second_factor" to secondFactor,
        )

    fun factorEnrolled(label: String, codes: List<String>): FactorEnrolled =
        FactorEnrolled.fromJson(
            obj(
                mapOf(
                    "factor" to enrolled("totp", label, true),
                    "recovery_codes" to codes,
                    "recovery_codes_generation" to 1,
                )
            )
        )

    fun keyEnrolled(label: String, codes: List<String>, secondFactor: Boolean): KeyEnrolled =
        KeyEnrolled.fromJson(
            obj(
                mapOf(
                    "factor" to enrolled("webauthn", label, secondFactor),
                    "recovery_codes" to codes.ifEmpty { null },
                    "recovery_codes_generation" to if (codes.isEmpty()) null else 1,
                )
            )
        )

    fun recoveryCodes(codes: List<String>): RecoveryCodes =
        RecoveryCodes.fromJson(
            obj(mapOf("recovery_codes" to codes, "recovery_codes_generation" to 2))
        )

    fun pageInfo(total: Int): PageInfo =
        PageInfo.fromJson(
            obj(
                mapOf(
                    "page" to 1,
                    "take" to 20,
                    "item_count" to total,
                    "page_count" to 1,
                    "has_previous_page" to false,
                    "has_next_page" to false,
                )
            )
        )
}

/**
 * A stand-in for the client the account form reads through: the sample reads, failures and holds
 * set by the test, and every call made, by name with what it sent.
 */
internal class FakeAccountCalls(
    overview: AccountOverview = AccountFixtures.full(),
    /** How many first reads of the configuration fail before one succeeds. */
    var configFailures: Int = 0,
) : AccountCalls {
    val made = mutableListOf<String>()

    /** The language and form of each text read. */
    val texts = mutableListOf<String>()
    var readError: Throwable? = null
    var changeError: Throwable? = null

    /** What one call throws, by its name, before `changeError` is asked. */
    val refusals = mutableMapOf<String, Throwable>()
    var enrolledCodes: List<String> = emptyList()
    var keyIsSecondFactor = true
    var linkResult: DirectSignInResult? = null

    /** What profile saves throw, once each, first first. */
    val saveErrors = mutableListOf<Throwable>()
    var overview: AccountOverview = overview
    var profile: AccountProfile = overview.profile
    var snapshot: SessionSnapshot = FormFixtures.snapshot(SessionSnapshot.Status.SIGNED_IN)
    var configure: Map<String, Any?> = emptyMap()

    /** Set to hold a revoke of a session until it is completed. */
    var revokeGate: CompletableDeferred<Unit>? = null

    /** Set to hold a request to change the address until it is completed. */
    var emailChangeGate: CompletableDeferred<Unit>? = null

    /** Set to hold a request for new recovery codes until it is completed. */
    var regenerateGate: CompletableDeferred<Unit>? = null
    val sessionChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    fun calls(name: String): List<String> = made.filter { it == name || it.startsWith("$name ") }

    /** Tells every follower the session changed to `status`. */
    fun sessionChanged(status: SessionSnapshot.Status) {
        snapshot = FormFixtures.snapshot(status)
        sessionChanges.tryEmit(Unit)
    }

    override suspend fun getConfig(): DirectAuthConfig {
        made += "get_config"

        if (configFailures > 0) {
            configFailures -= 1

            throw AccountFixtures.unreachable
        }

        return AccountFixtures.config(configure)
    }

    override suspend fun getText(language: String?, form: EmbeddedForm?): DirectAuthText {
        texts += "${language ?: "-"} ${form?.rawValue ?: "-"}"

        return AccountFixtures.standInText
    }

    override suspend fun getTheme(): DirectAuthTheme = FormFixtures.theme

    override suspend fun getSnapshot(): SessionSnapshot = snapshot

    override suspend fun start(url: String?): DirectSignInResult {
        made += "start"
        snapshot = FormFixtures.snapshot(SessionSnapshot.Status.SIGNED_IN, AccountFixtures.EMAIL)

        return DirectSignInResult.Step(FormFixtures.signedIn)
    }

    override fun changes(): Flow<Unit> = sessionChanges

    private fun <T> read(call: String, value: T): T {
        made += call
        readError?.let { throw it }

        return value
    }

    override suspend fun getProfile(): AccountProfile = read("get_profile", profile)

    override suspend fun getSecurity(): AccountSecurity = read("get_security", overview.security)

    override suspend fun listMfaFactors(): List<AccountFactor> =
        read("list_mfa_factors", overview.factors)

    override suspend fun listTrustedDevices(): List<TrustedDevice> =
        read("list_trusted_devices", overview.devices)

    override suspend fun listSessions(page: Int?, take: Int?): AccountSessionPage =
        read(
            "list_sessions",
            AccountSessionPage(overview.sessions, AccountFixtures.pageInfo(overview.sessionsTotal)),
        )

    override suspend fun listLinkedAccounts(): List<LinkedAccount> =
        read("list_linked_accounts", overview.links)

    override suspend fun updateProfile(
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer?>?,
        version: Int,
    ): AccountProfile {
        val keys = profile.orEmpty().keys.sorted().joinToString(",")

        made += "update_profile ${firstName ?: "-"} ${lastName ?: "-"} [$keys] v$version"
        saveErrors.removeFirstOrNull()?.let { throw it }

        val saved = this.profile
        val next =
            AccountFixtures.profile(
                mapOf(
                    "first_name" to (firstName ?: saved.firstName),
                    "last_name" to (lastName ?: saved.lastName),
                    "version" to saved.version + 1,
                )
            )

        this.profile = next

        return next
    }

    private fun change(call: String) {
        made += call

        val name = call.substringBefore(" ")

        refusals[name]?.let { throw it }
        changeError?.let { throw it }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        change("change_password $currentPassword $newPassword")
    }

    override suspend fun setPassword(newPassword: String) {
        change("set_password $newPassword")
    }

    override suspend fun requestEmailChange(
        newEmail: String,
        currentPassword: String?,
        language: String?,
    ) {
        emailChangeGate?.await()
        change("request_email_change $newEmail ${currentPassword ?: "-"} ${language ?: "-"}")
    }

    override suspend fun confirmEmailChange(code: String) {
        change("confirm_email_change $code")
    }

    private fun held(call: String): StepUpHeld {
        change(call)

        return StepUpHeld("2026-12-08T12:00:00.000Z")
    }

    override suspend fun stepUpWithTotp(code: String): StepUpHeld = held("step_up_totp $code")

    override suspend fun stepUpWithRecoveryCode(code: String): StepUpHeld =
        held("step_up_recovery_code $code")

    override suspend fun stepUpWithPassword(password: String): StepUpHeld =
        held("step_up_password $password")

    override suspend fun sendStepUpEmailCode(language: String?) {
        change("send_step_up_email_code ${language ?: "-"}")
    }

    override suspend fun stepUpWithEmailCode(code: String): StepUpHeld =
        held("step_up_email_code $code")

    override suspend fun stepUpWithPasskey(): StepUpHeld = held("step_up_passkey")

    override suspend fun clearStepUp() {
        made += "clear_step_up"
    }

    override suspend fun startTotpEnrollment(): TotpEnrollmentStart {
        change("start_totp_enrollment")

        return AccountFixtures.enrollment()
    }

    override suspend fun verifyTotpEnrollment(
        enrollmentToken: String,
        code: String,
        label: String,
        language: String?,
    ): FactorEnrolled {
        change("verify_totp_enrollment $enrollmentToken $code $label")

        return AccountFixtures.factorEnrolled(label, enrolledCodes)
    }

    override suspend fun addSecurityKey(label: String, language: String?): KeyEnrolled {
        change("add_security_key $label")

        return AccountFixtures.keyEnrolled(label, enrolledCodes, keyIsSecondFactor)
    }

    override suspend fun addSignInPasskey(label: String, language: String?): KeyEnrolled {
        change("add_sign_in_passkey $label")

        return AccountFixtures.keyEnrolled(label, enrolledCodes, keyIsSecondFactor)
    }

    override suspend fun removeMfaFactor(id: String, language: String?) {
        change("remove_mfa_factor $id")
    }

    override suspend fun regenerateRecoveryCodes(language: String?): RecoveryCodes {
        regenerateGate?.await()
        change("regenerate_recovery_codes")

        return AccountFixtures.recoveryCodes(enrolledCodes)
    }

    override suspend fun revokeSession(id: String) {
        made += "revoke_session $id"
        revokeGate?.await()
        changeError?.let { throw it }
        overview = overview.copy(sessions = overview.sessions.filter { it.id != id })
    }

    override suspend fun revokeOtherSessions(): Int {
        change("revoke_other_sessions")

        return 0
    }

    override suspend fun revokeAllSessions() {
        change("revoke_all_sessions")
    }

    override suspend fun revokeTrustedDevice(id: String) {
        change("revoke_trusted_device $id")
        overview = overview.copy(devices = overview.devices.filter { it.id != id })
    }

    override suspend fun revokeAllTrustedDevices() {
        change("revoke_all_trusted_devices")
    }

    override suspend fun linkSocialAccount(
        provider: String,
        returnUrl: String,
        currentPassword: String?,
    ): DirectSignInResult {
        change("link_social_account $provider ${currentPassword ?: "-"}")

        return linkResult ?: DirectSignInResult.Error(AccountFixtures.refusal("unexpected"))
    }

    override suspend fun unlinkSocialAccount(id: String, currentPassword: String?) {
        change("unlink_social_account $id ${currentPassword ?: "-"}")
    }
}

/** The text or code fields drawn. */
internal val ScreenContent.textFields: List<FieldBlock>
    get() = blocks.mapNotNull {
        when (it) {
            is Block.Field -> it.field
            is Block.CodeField -> it.field
            else -> null
        }
    }

internal fun ScreenContent.textField(key: FieldKey): FieldBlock? = textFields.firstOrNull {
    it.key == key
}

/** The sign-up field `key` drawn, a name or one of the Environment's own. */
internal fun ScreenContent.signupField(key: FieldKey): SignupFieldBlock? =
    blocks.filterIsInstance<Block.SignupField>().map { it.field }.firstOrNull { it.key == key }

/** The buttons drawn, those side by side included. */
internal val ScreenContent.buttons: List<ButtonBlock>
    get() = blocks.flatMap {
        when (it) {
            is Block.Button -> listOf(it.button)
            is Block.Actions -> it.buttons
            else -> emptyList()
        }
    }

internal val ScreenContent.notices: List<FormMessage>
    get() = blocks.filterIsInstance<Block.Notice>().map { it.message }

internal val ScreenContent.linkActions: List<FormAction>
    get() =
        blocks.filterIsInstance<Block.Links>().flatMap { block -> block.links.map { it.action } }

/** The sections of a settings screen. */
internal val ScreenContent.sectionBlocks: List<SectionBlock>
    get() = sections.flatten().filterIsInstance<Block.Section>().map { it.section }

internal val SectionBlock.rows: RowsBlock?
    get() = blocks.filterIsInstance<Block.Rows>().firstOrNull()?.rows

internal val ScreenContent.saveBar: SaveBarBlock?
    get() = sections.flatten().filterIsInstance<Block.SaveBar>().firstOrNull()?.bar

internal val ScreenContent.radios: RadioChoicesBlock?
    get() = blocks.filterIsInstance<Block.Radios>().firstOrNull()?.radios

/** Every action a control on `content` runs: buttons, links, section buttons, rows and menus. */
internal fun AccountFixtures.actionsIn(content: ScreenContent): List<FormAction> =
    ScreenContent.flattened(content.sections.flatten()).flatMap { block ->
        when (block) {
            is Block.Button -> listOf(block.button.action)
            is Block.Actions -> block.buttons.map { it.action }
            is Block.Links -> block.links.map { it.action }
            is Block.Choice -> listOf(block.choice.action)
            is Block.EmptyState -> listOfNotNull(block.empty.action?.action)
            is Block.Rows ->
                block.rows.rows.flatMap { row ->
                    when (val action = row.action) {
                        is RowAction.Button -> listOf(action.action)
                        is RowAction.Link -> listOf(action.action)
                        is RowAction.Menu -> action.items.map { it.action }
                        null -> emptyList()
                    }
                } + block.rows.footer?.actions.orEmpty().map { it.action }
            else -> emptyList()
        }
    }
