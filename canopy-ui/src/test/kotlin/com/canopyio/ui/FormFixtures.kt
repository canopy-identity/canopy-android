package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectIdentity
import com.canopyio.DirectSignInResult
import com.canopyio.EmailVerificationLink
import com.canopyio.InvitationInfo
import com.canopyio.PasswordResetLink
import com.canopyio.RefusalDetails
import com.canopyio.SessionSnapshot
import com.canopyio.SignInStep
import com.canopyio.SignupAnswer
import com.canopyio.SignupField
import com.canopyio.SignupFieldProblem
import com.canopyio.SsoRoute
import com.canopyio.SsoType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The configuration, words and look the tests draw with, read from the answers the conformance
 * cases recorded, so the form is tested against what the API sends.
 */
internal object FormFixtures {
    private val bundle: JSONObject by lazy {
        val stream =
            checkNotNull(javaClass.classLoader?.getResourceAsStream("direct-conformance.json")) {
                "direct-conformance.json is not on the test classpath"
            }

        JSONObject(stream.bufferedReader().use { it.readText() })
    }

    /** Every case in the bundle. */
    val cases: List<JSONObject>
        get() {
            val array = bundle.getJSONArray("cases")

            return (0 until array.length()).map { array.getJSONObject(it) }
        }

    /** The `data` of the first answer to step `step` of case `name`. */
    private fun recorded(name: String, step: Int): JSONObject {
        val case = cases.first { it.getString("name") == name }
        val exchange =
            case
                .getJSONArray("steps")
                .getJSONObject(step)
                .getJSONArray("exchanges")
                .getJSONObject(0)

        return JSONObject(
            exchange
                .getJSONObject("response")
                .getJSONObject("body")
                .getJSONObject("data")
                .toString()
        )
    }

    /** The recorded configuration, as the API sent it. */
    fun configJson(): String = recorded("config-reads", 0).toString()

    /** The recorded configuration with `changes` laid over it. */
    fun config(
        changes: Map<String, Any?> = emptyMap(),
        branding: Map<String, Any?> = emptyMap(),
    ): DirectAuthConfig {
        val json = recorded("config-reads", 0)

        for ((key, value) in changes) {
            json.put(key, toJson(value))
        }

        for ((key, value) in branding) {
            json.getJSONObject("branding").put(key, toJson(value))
        }

        return DirectAuthConfig.fromJson(json)
    }

    /** Every way in a phone app can offer turned on, for an Environment that offers them all. */
    val everyWay: Map<String, Any?> =
        mapOf(
            "password_login_enabled" to true,
            "email_otp_login_enabled" to true,
            "passkey_login_enabled" to true,
            "native_passkeys_available" to true,
            "sso_login_enabled" to true,
            "allow_self_signup" to true,
            "social_providers" to
                listOf(mapOf("slug" to "google", "kind" to "google", "display_name" to "Google")),
        )

    /** The words in English. */
    val text: DirectAuthText by lazy { DirectAuthText.fromJson(recorded("config-reads", 2)) }

    /** The words in French. */
    val frenchText: DirectAuthText by lazy { DirectAuthText.fromJson(recorded("config-reads", 4)) }

    /** The look. */
    val theme: DirectAuthTheme by lazy {
        DirectAuthTheme.fromJson(recorded("config-theme-reads", 0))
    }

    val words: Words by lazy { Words(text) }

    /** The words with `changes` laid over the recorded text. */
    fun text(
        changes: Map<String, String> = emptyMap(),
        refusals: Map<String, String> = emptyMap(),
    ): DirectAuthText {
        val json = recorded("config-reads", 2)

        changes.forEach { (key, value) -> json.getJSONObject("texts").put(key, value) }
        refusals.forEach { (key, value) -> json.getJSONObject("refusals").put(key, value) }

        return DirectAuthText.fromJson(json)
    }

    /** What the address lookup answers. */
    fun route(fields: Map<String, Any?>): SsoRoute =
        SsoRoute.fromJson(JSONObject(toJson(fields).toString()))

    val identity: DirectIdentity =
        DirectIdentity.fromJson(
            JSONObject(
                mapOf(
                    "id" to "id-1",
                    "email" to "ada@example.com",
                    "first_name" to "Ada",
                    "last_name" to "Lovelace",
                )
            )
        )

    val signedIn: SignInStep = SignInStep.SignedIn(identity, null, null, null)

    /** The flow over `config`, on a device that can run passkeys. */
    fun flow(
        config: DirectAuthConfig = config(everyWay),
        returnUrl: Boolean = true,
        platform: FormPlatform = FormPlatform(passkeys = true, webAuthn = true),
    ): SignInFlow = SignInFlow(config, words, platform, returnUrl)

    fun screens(
        flow: SignInFlow = flow(),
        fields: FormFields = FormFields(),
        activity: Activity? = null,
        showsCancel: Boolean = false,
    ): Screens = Screens(flow, fields, activity, showsCancel)

    fun refused(code: String, status: Int = 400, retryAfter: Double? = null): CanopyError =
        CanopyError.Refused(code, null, status, retryAfter, null)

    /** A refusal naming the sign-up fields it was refused for, and when access ended. */
    fun refused(
        code: String,
        problems: List<SignupFieldProblem>,
        effectiveTo: String? = null,
    ): CanopyError =
        CanopyError.Refused(code, null, 400, null, RefusalDetails(problems, effectiveTo))

    fun signupFields(vararg fields: Map<String, Any?>): List<SignupField> = fields.map {
        SignupField.fromJson(toJson(it) as JSONObject)
    }

    fun problems(vararg pairs: Pair<String, String>): List<SignupFieldProblem> =
        pairs.map { (key, code) ->
            SignupFieldProblem.fromJson(
                JSONObject().put("key", key).put("code", code).put("message", "")
            )
        }

    fun invitation(fields: Map<String, Any?> = emptyMap()): InvitationInfo =
        InvitationInfo.fromJson(
            toJson(
                mapOf(
                    "email" to "grace@example.test",
                    "intent" to "activate",
                    "organization_name" to null,
                    "node_name" to null,
                    "role_name" to null,
                    "effective_from" to null,
                    "effective_to" to null,
                    "inviter_name" to "Ada Lovelace",
                    "proof_methods" to listOf("session"),
                    "first_name" to "Grace",
                    "last_name" to "Hopper",
                    "app_name" to "Analytical Engine",
                    "inviter_email" to null,
                    "requires_sso" to false,
                    "signup_fields" to
                        listOf(
                            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
                            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
                            mapOf("key" to "email", "type" to "built_in", "required" to true),
                            mapOf("key" to "password", "type" to "built_in", "required" to true),
                        ),
                ) + fields
            )
                as JSONObject
        )

    fun accepted(fields: Map<String, Any?> = emptyMap()): AcceptedInvitation =
        AcceptedInvitation.fromJson(
            toJson(
                mapOf(
                    "intent" to "activate",
                    "app_name" to "Analytical Engine",
                    "organization_name" to null,
                    "node_name" to null,
                    "role_name" to null,
                    "effective_from" to null,
                    "already_member" to false,
                ) + fields
            )
                as JSONObject
        )

    fun verifyLink(state: String): EmailVerificationLink =
        EmailVerificationLink.fromJson(JSONObject().put("state", state))

    fun resetLink(state: String): PasswordResetLink =
        PasswordResetLink.fromJson(JSONObject().put("state", state))

    fun snapshot(
        status: SessionSnapshot.Status,
        email: String? = null,
    ): SessionSnapshot =
        SessionSnapshot(
            status,
            null,
            email?.let {
                DirectIdentity.fromJson(
                    JSONObject()
                        .put("id", "id-2")
                        .put("email", it)
                        .put("first_name", "")
                        .put("last_name", "")
                )
            },
            null,
        )

    private fun toJson(value: Any?): Any? =
        when (value) {
            null -> JSONObject.NULL
            is Map<*, *> ->
                JSONObject().also { json ->
                    value.forEach { (key, item) -> json.put(key.toString(), toJson(item)) }
                }
            is List<*> -> JSONArray().also { array -> value.forEach { array.put(toJson(it)) } }
            else -> value
        }
}

/** Calls answered by the test, each one noted in the order the form made it. */
internal open class FakeCalls(
    var config: DirectAuthConfig = FormFixtures.config(FormFixtures.everyWay),
    var text: DirectAuthText = FormFixtures.text,
    var theme: DirectAuthTheme = FormFixtures.theme,
) : SignInCalls {
    val made = mutableListOf<String>()
    var configError: Throwable? = null
    var signIn: suspend () -> SignInStep = { FormFixtures.signedIn }
    var codeRequest: suspend () -> Unit = {}
    var route: suspend (String) -> SsoRoute = {
        FormFixtures.route(mapOf("sso_available" to false))
    }
    var passkey: suspend () -> SignInStep = { FormFixtures.signedIn }
    var redirect: suspend () -> DirectSignInResult = {
        DirectSignInResult.Step(FormFixtures.signedIn)
    }
    var signUpStep: suspend () -> SignInStep = { FormFixtures.signedIn }
    var emailVerification: suspend () -> Unit = {}
    var verifyLink: suspend () -> EmailVerificationLink = { FormFixtures.verifyLink("valid") }
    var linkVerification: suspend () -> Unit = {}
    var linkResend: suspend () -> Unit = {}
    var resetRequest: suspend () -> Unit = {}
    var resetWithCode: suspend () -> Unit = {}
    var resetLink: suspend () -> PasswordResetLink = { FormFixtures.resetLink("valid") }
    var linkReset: suspend () -> Unit = {}
    var profileStep: suspend () -> SignInStep = { FormFixtures.signedIn }
    var mfaStep: suspend () -> SignInStep = { FormFixtures.signedIn }
    var mfaEmail: suspend () -> Unit = {}
    var enrollStep: suspend () -> SignInStep = { FormFixtures.signedIn }
    var invitation: suspend (String) -> InvitationInfo = { FormFixtures.invitation() }
    var acceptance: suspend () -> AcceptedInvitation = { FormFixtures.accepted() }
    var snapshot: SessionSnapshot = FormFixtures.snapshot(SessionSnapshot.Status.SIGNED_OUT)
    val sessionChanges = MutableSharedFlow<Unit>()

    /**
     * The answers the last sign-up, profile or acceptance sent for the Environment's own fields.
     */
    var answers: Map<String, SignupAnswer>? = null

    override suspend fun getConfig(): DirectAuthConfig {
        made += "getConfig"
        configError?.let { throw it }

        return config
    }

    override suspend fun getText(language: String?): DirectAuthText {
        made += "getText($language)"

        return if (language == "fr") FormFixtures.frenchText else text
    }

    override suspend fun getTheme(): DirectAuthTheme {
        made += "getTheme"

        return theme
    }

    override suspend fun solveCaptcha(): String {
        made += "solveCaptcha"

        return "solved"
    }

    override suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String?,
        organization: String?,
    ): SignInStep {
        made += "signInWithPassword($email, $captchaToken, $organization)"

        return signIn()
    }

    override suspend fun requestEmailCode(email: String, captchaToken: String?, language: String?) {
        made += "requestEmailCode($email, $captchaToken, $language)"
        codeRequest()
    }

    override suspend fun signInWithEmailCode(
        email: String,
        code: String,
        organization: String?,
    ): SignInStep {
        made += "signInWithEmailCode($email, $code, $organization)"

        return signIn()
    }

    override suspend fun resendVerificationEmail(email: String, language: String?) {
        made += "resendVerificationEmail($email, $language)"
    }

    override suspend fun resolveSso(email: String): SsoRoute {
        made += "resolveSso($email)"

        return route(email)
    }

    override suspend fun signInWithSso(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult {
        made += "signInWithSso($connectionId, ${type.rawValue}, $returnUrl, $language)"

        return redirect()
    }

    override suspend fun signInWithSocial(
        provider: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult {
        made += "signInWithSocial($provider, $returnUrl, $language)"

        return redirect()
    }

    override suspend fun signInWithPasskey(organization: String?): SignInStep {
        made += "signInWithPasskey($organization)"

        return passkey()
    }

    override suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep {
        made += "signInWithSsoRecoveryCode($email, $code)"

        return signIn()
    }

    override suspend fun verifyMfaCode(
        challengeToken: String,
        factor: com.canopyio.MfaCodeFactor,
        code: String,
        rememberDevice: Boolean?,
    ): SignInStep {
        made += "verifyMfaCode($challengeToken, ${factor.rawValue}, $code, $rememberDevice)"

        return mfaStep()
    }

    override suspend fun sendMfaEmailCode(challengeToken: String, language: String?) {
        made += "sendMfaEmailCode($challengeToken, $language)"
        mfaEmail()
    }

    override suspend fun verifyMfaWebAuthn(
        challengeToken: String,
        rememberDevice: Boolean?,
    ): SignInStep {
        made += "verifyMfaWebAuthn($challengeToken, $rememberDevice)"

        return mfaStep()
    }

    override suspend fun enrollTotp(
        enrollmentToken: String,
        code: String,
        label: String?,
    ): SignInStep {
        made += "enrollTotp($enrollmentToken, $code, $label)"

        return enrollStep()
    }

    override suspend fun enrollWebAuthn(enrollmentToken: String, label: String?): SignInStep {
        made += "enrollWebAuthn($enrollmentToken, $label)"

        return enrollStep()
    }

    override suspend fun signUp(
        email: String,
        password: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        captchaToken: String?,
        language: String?,
    ): SignInStep {
        made += "signUp($email, $firstName, $lastName, $captchaToken, $language)"
        answers = profile

        return signUpStep()
    }

    override suspend fun verifyEmailCode(email: String, code: String) {
        made += "verifyEmailCode($email, $code)"
        emailVerification()
    }

    override suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink {
        made += "checkEmailVerificationLink($token)"

        return verifyLink()
    }

    override suspend fun verifyEmail(token: String) {
        made += "verifyEmail($token)"
        linkVerification()
    }

    override suspend fun resendVerificationLink(token: String, language: String?) {
        made += "resendVerificationLink($token, $language)"
        linkResend()
    }

    override suspend fun requestPasswordResetCode(email: String, language: String?) {
        made += "requestPasswordResetCode($email, $language)"
        resetRequest()
    }

    override suspend fun resetPasswordWithCode(email: String, code: String, password: String) {
        made += "resetPasswordWithCode($email, $code)"
        resetWithCode()
    }

    override suspend fun checkPasswordResetLink(token: String): PasswordResetLink {
        made += "checkPasswordResetLink($token)"

        return resetLink()
    }

    override suspend fun resetPassword(token: String, password: String) {
        made += "resetPassword($token)"
        linkReset()
    }

    override suspend fun completeProfile(
        completionToken: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
    ): SignInStep {
        made += "completeProfile($completionToken, $firstName, $lastName)"
        answers = profile

        return profileStep()
    }

    override suspend fun getInvitation(token: String): InvitationInfo {
        made += "getInvitation($token)"

        return invitation(token)
    }

    override suspend fun acceptInvitation(
        token: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        password: String?,
        language: String?,
    ): AcceptedInvitation {
        made += "acceptInvitation($token, $firstName, $lastName, ${password != null}, $language)"
        answers = profile

        return acceptance()
    }

    override suspend fun getSnapshot(): SessionSnapshot = snapshot

    override suspend fun signOut() {
        made += "signOut"
        snapshot = FormFixtures.snapshot(SessionSnapshot.Status.SIGNED_OUT)
    }

    override fun changes(): Flow<Unit> = sessionChanges
}
