package com.canopyio.directlogin

import com.canopyio.AcceptedInvitation
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmailVerificationLink
import com.canopyio.EmbeddedForm
import com.canopyio.InvitationInfo
import com.canopyio.LinkedAccount
import com.canopyio.MfaCodeFactor
import com.canopyio.PasswordResetLink
import com.canopyio.SignInStep
import com.canopyio.SignupAnswer
import com.canopyio.SsoRoute
import com.canopyio.SsoType
import com.canopyio.generated.AuthenticateIdentitySso
import com.canopyio.generated.IdentityAcceptInvite
import com.canopyio.generated.IdentityEmailOtpStart
import com.canopyio.generated.IdentityEmailOtpVerify
import com.canopyio.generated.IdentityForgotPassword
import com.canopyio.generated.IdentityLogin
import com.canopyio.generated.IdentityLoginMfaEnrollTotpVerify
import com.canopyio.generated.IdentityLoginMfaEnrollWebAuthnOptions
import com.canopyio.generated.IdentityLoginMfaEnrollWebAuthnVerify
import com.canopyio.generated.IdentityLoginProfile
import com.canopyio.generated.IdentityLoginResponse
import com.canopyio.generated.IdentityLoginSsoRecovery
import com.canopyio.generated.IdentityLogout
import com.canopyio.generated.IdentityOrganizationSwitchResponse
import com.canopyio.generated.IdentityPasskeyOptions
import com.canopyio.generated.IdentityPasskeyOptionsResponse
import com.canopyio.generated.IdentityPasskeyVerify
import com.canopyio.generated.IdentityRegister
import com.canopyio.generated.IdentityResendVerification
import com.canopyio.generated.IdentityResendVerificationLink
import com.canopyio.generated.IdentityResetPassword
import com.canopyio.generated.IdentityResetPasswordCheck
import com.canopyio.generated.IdentityResetPasswordCode
import com.canopyio.generated.IdentitySocialLinkComplete
import com.canopyio.generated.IdentityVerifyEmail
import com.canopyio.generated.IdentityVerifyEmailCode
import com.canopyio.generated.InviteInfoRequest
import com.canopyio.generated.MfaChallengeEmailOtpSend
import com.canopyio.generated.MfaChallengeEmailOtpVerify
import com.canopyio.generated.MfaChallengeRecoveryCode
import com.canopyio.generated.MfaChallengeTotp
import com.canopyio.generated.MfaChallengeWebAuthnOptions
import com.canopyio.generated.MfaChallengeWebAuthnOptionsResponse
import com.canopyio.generated.MfaChallengeWebAuthnVerify
import com.canopyio.generated.MfaWebAuthnEnrollOptionsResponse
import com.canopyio.generated.ResolveIdentitySso
import com.canopyio.generated.SwitchOrganization
import com.canopyio.hostedlogin.Pkce
import com.canopyio.hostedlogin.WebAuthenticator
import com.canopyio.session.IssuedTokens
import com.canopyio.session.Session
import com.canopyio.support.Addresses
import com.canopyio.support.DataEnvelope
import com.canopyio.support.FormEncoding
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.Json
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import java.net.URI
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Signing a person in through the Direct API: the public reads, each sign-in step, the returns from
 * single sign-on, social sign-in and account links, and signing out. Every call that reads or
 * changes the session runs on the session's dispatcher.
 */
internal class DirectLogin(
    val configuration: DirectConfiguration,
    val api: DirectApi,
    val session: Session,
    val state: DirectState,
    private val authenticator: WebAuthenticator,
    private val passkeys: PasskeyAuthenticator,
    val random: RandomSource,
    val clock: SessionClock,
) {
    private val reads = PublicReads()
    private val key: String
        get() = configuration.publishableKey

    // Starting

    suspend fun start(url: String?): DirectSignInResult = session.confined {
        receiveCall()

        if (url == null) {
            return@confined resumeSession()
        }

        val parameters = Addresses.queryParameters(url)
        val stateParameter = parameters["state"]
        val ssoToken = parameters["sso_token"]
        val linkCode = parameters["link_code"]

        if (stateParameter == null && ssoToken == null && linkCode == null) {
            return@confined resumeSession()
        }

        val pending = state.takePending(stateParameter ?: "")
        val isLink = pending?.kind == DirectState.Pending.Kind.LINK
        val verifier = pending?.codeVerifier

        // A return answers only the kind of request it was started as: a sign-in's `state` never
        // accepts a `link_code`, a link's never an `sso_token`. A sign-in kept with no verifier is
        // not one this client started.
        if (
            pending == null ||
                (linkCode != null && !isLink) ||
                (ssoToken != null && isLink) ||
                (!isLink && verifier == null)
        ) {
            val mismatch =
                CanopyError.clientRefusal(
                    "state_mismatch",
                    "The return does not answer a sign-in or link this client started.",
                )

            resumeSession()

            return@confined DirectSignInResult.Error(mismatch)
        }

        val error = parameters["error"]

        if (error != null) {
            val refusal =
                CanopyError.Refused(error, parameters["error_description"], null, null, null)

            if (isLink) {
                resumeSession()
            }

            return@confined DirectSignInResult.Error(refusal)
        }

        if (isLink) {
            return@confined finishLink(linkCode ?: "")
        }

        try {
            DirectSignInResult.Step(
                signIn(
                    "sso/authenticate",
                    AuthenticateIdentitySso(
                            publishableKey = key,
                            ssoToken = ssoToken ?: "",
                            trustedDeviceToken = state.deviceToken(),
                            organization = pending.organization,
                            codeVerifier = verifier,
                        )
                        .toJson(),
                    null,
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (refusal: CanopyError) {
            DirectSignInResult.Error(refusal)
        }
    }

    private suspend fun resumeSession(): DirectSignInResult {
        val identity = session.resume() ?: return DirectSignInResult.SignedOut

        return DirectSignInResult.Step(SignInStep.SignedIn(identity, null, null, null))
    }

    // The Environment's configuration

    suspend fun getConfig(): DirectAuthConfig = session.confined {
        reads.config(scope) {
            val request = api.request("GET", "config", listOf("publishable_key" to key))

            DirectApi.data(api.send(request), request.url) { DirectAuthConfig.fromJson(it) }
        }
    }

    suspend fun getText(language: String?, form: EmbeddedForm?): DirectAuthText = session.confined {
        val query = mutableListOf("publishable_key" to key)

        if (language != null) {
            query += "language" to language
        }

        if (form != null) {
            query += "form" to form.rawValue
        }

        val heldKey = "${language ?: ""}\u0000${form?.rawValue ?: ""}"
        val answer =
            conditional("config/text", query, reads.text(heldKey)) { DirectAuthText.fromJson(it) }

        reads.holdText(heldKey, answer)
        answer.value
    }

    suspend fun getTheme(): DirectAuthTheme = session.confined {
        val answer =
            conditional("config/theme", listOf("publishable_key" to key), reads.theme) {
                DirectAuthTheme.fromJson(it)
            }

        reads.theme = answer
        answer.value
    }

    private suspend fun <T> conditional(
        route: String,
        query: List<Pair<String, String>>,
        held: Tagged<T>?,
        read: (JSONObject) -> T,
    ): Tagged<T> {
        val plain = api.request("GET", route, query)
        val etag = held?.etag
        val request =
            if (etag == null) {
                plain
            } else {
                HttpRequest(plain.method, plain.url, mapOf("If-None-Match" to etag))
            }
        val response = api.send(request)

        if (response.status == DirectApi.NOT_MODIFIED) {
            return held
                ?: throw CanopyError.Refused(
                    "server_error",
                    "The API answered 304 to a read that sent no tag.",
                    DirectApi.NOT_MODIFIED,
                    null,
                    null,
                )
        }

        return Tagged(response.header("ETag"), DirectApi.data(response, request.url, read))
    }

    suspend fun solveCaptcha(): String {
        val request = api.request("GET", "captcha/challenge")
        val response = api.send(request)
        val challenge =
            HttpReading.decode(response, request.url) { json ->
                DataEnvelope.fromJson(json) { Json.normalize(it) }.data
            }

        return withContext(Dispatchers.Default) { CaptchaSolver.token(challenge) }
    }

    // Signing in

    suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String?,
        organization: String?,
    ): SignInStep = session.confined {
        signIn(
            "login",
            IdentityLogin(key, email, password, captchaToken, organization, state.deviceToken())
                .toJson(),
            email,
        )
    }

    suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep =
        session.confined {
            signIn("login/sso-recovery", IdentityLoginSsoRecovery(key, email, code).toJson(), email)
        }

    suspend fun signUp(
        email: String,
        password: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        captchaToken: String?,
        language: String?,
    ): SignInStep {
        api.post(
            "register",
            IdentityRegister(
                    key,
                    email,
                    password,
                    firstName,
                    lastName,
                    profile?.toJson(),
                    captchaToken,
                    language,
                )
                .toJson(),
        )

        return SignInStep.VerifyEmail(email)
    }

    suspend fun requestEmailCode(email: String, captchaToken: String?, language: String?) {
        api.post(
            "login/email-otp/start",
            IdentityEmailOtpStart(key, email, captchaToken, language).toJson(),
        )
    }

    suspend fun signInWithEmailCode(
        email: String,
        code: String,
        organization: String?,
    ): SignInStep = session.confined {
        signIn(
            "login/email-otp/verify",
            IdentityEmailOtpVerify(key, email, code, organization, state.deviceToken()).toJson(),
            email,
        )
    }

    suspend fun verifyMfaCode(
        challengeToken: String,
        factor: MfaCodeFactor,
        code: String,
        rememberDevice: Boolean?,
    ): SignInStep = session.confined {
        when (factor) {
            MfaCodeFactor.TOTP ->
                signIn(
                    "mfa/challenge/totp",
                    MfaChallengeTotp(challengeToken, code, rememberDevice).toJson(),
                    null,
                )
            MfaCodeFactor.RECOVERY_CODE ->
                signIn(
                    "mfa/challenge/recovery-code",
                    MfaChallengeRecoveryCode(challengeToken, code, rememberDevice).toJson(),
                    null,
                )
            MfaCodeFactor.EMAIL_OTP ->
                signIn(
                    "mfa/challenge/email-otp/verify",
                    MfaChallengeEmailOtpVerify(challengeToken, code, rememberDevice).toJson(),
                    null,
                )
        }
    }

    suspend fun sendMfaEmailCode(challengeToken: String, language: String?) {
        api.post(
            "mfa/challenge/email-otp/send",
            MfaChallengeEmailOtpSend(challengeToken, language).toJson(),
        )
    }

    suspend fun enrollTotp(enrollmentToken: String, code: String, label: String?): SignInStep =
        session.confined {
            signIn(
                "login/mfa-enroll/totp/verify",
                IdentityLoginMfaEnrollTotpVerify(key, enrollmentToken, code, label).toJson(),
                null,
            )
        }

    suspend fun completeProfile(
        completionToken: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
    ): SignInStep = session.confined {
        signIn(
            "login/profile",
            IdentityLoginProfile(completionToken, firstName, lastName, profile?.toJson()).toJson(),
            null,
        )
    }

    suspend fun switchOrganization(organizationId: String): SignInStep = session.confined {
        receiveCall()

        val identity = identity ?: throw CanopyError.notSignedIn()
        val endings = endings
        val answer =
            api.post(
                "switch-organization",
                SwitchOrganization(organizationId, refreshTokenStored).toJson(),
            ) {
                IdentityOrganizationSwitchResponse.fromJson(it)
            }

        step(
            IdentityLoginResponse(
                requiresMfaChallenge = answer.requiresMfaChallenge,
                expiresIn = answer.expiresIn,
                identity = identity,
                accessToken = answer.accessToken,
                tokenType = answer.tokenType,
                refreshToken = answer.refreshToken,
                deviceRemembered = null,
                trustedDeviceToken = null,
                trustedDeviceExpiresAt = null,
                mfaChallenge = answer.mfaChallenge,
                mfaEnrollmentPending = answer.mfaEnrollmentPending,
                graceExpiresAt = answer.graceExpiresAt,
                requiresMfaEnrollment = null,
                mfaEnrollment = null,
                requiresProfileCompletion = null,
                profileCompletion = null,
                recoveryCodes = null,
            ),
            endings,
            configuration.url("switch-organization"),
        )
    }

    /**
     * Forget the session here first, then ask Canopy to end it. A store that cannot be read or
     * cannot delete the session does not keep the person signed in; its error is thrown once Canopy
     * has answered.
     */
    suspend fun signOut() {
        session.confined {
            receiveSignOut()

            val signedOut = signOut()

            logout(signedOut.accessToken, signedOut.refreshToken)
            signedOut.storeFailure?.let { throw it }
        }
    }

    private suspend fun logout(accessToken: String?, refreshToken: String?) {
        val plain = api.request("POST", "logout", body = IdentityLogout(refreshToken).toJson())
        val request =
            if (accessToken == null) {
                plain
            } else {
                HttpRequest(
                    plain.method,
                    plain.url,
                    plain.headers + ("Authorization" to "Bearer $accessToken"),
                    plain.body,
                )
            }

        try {
            api.send(request)
        } catch (_: CanopyError.Refused) {
            // A refusal is not raised: there was no session left to end there.
        }
    }

    /**
     * One step of a sign-in. A refusal because the address is unverified is the next step, not a
     * failure. Called on the session's dispatcher.
     */
    private suspend fun signIn(route: String, body: JSONObject, email: String?): SignInStep {
        val endings = session.endings
        val request = api.request("POST", route, body = body)
        val answer =
            try {
                DirectApi.data(api.send(request), request.url) {
                    IdentityLoginResponse.fromJson(it)
                }
            } catch (refusal: CanopyError.Refused) {
                if (refusal.code == EMAIL_NOT_VERIFIED) {
                    return SignInStep.VerifyEmail(email)
                }

                throw refusal
            }

        return step(answer, endings, request.url)
    }

    /**
     * What a sign-in's answer means, asked while `endings` sessions had ended. An answer that
     * arrives after a session ended (a sign-out, every session ended, a refused refresh) is not
     * kept: the session it opened is signed out, and the call throws `session_changed`.
     */
    private suspend fun step(answer: IdentityLoginResponse, endings: Int, url: String): SignInStep {
        // The remembered device belongs to the device, not the session: an answer that gives one
        // replaces the token kept, even when the session it opened is not kept.
        state.keepDevice(answer.trustedDeviceToken, answer.trustedDeviceExpiresAt)

        if (session.endings != endings) {
            endLate(answer)

            throw CanopyError.sessionChanged()
        }

        val challenge = answer.mfaChallenge

        if (answer.requiresMfaChallenge && challenge != null) {
            return SignInStep.MfaRequired(
                challenge.challengeToken,
                challenge.availableFactors.map { it.rawValue },
                challenge.expiresAt,
                answer.identity,
            )
        }

        val enrollment = answer.mfaEnrollment

        if (answer.requiresMfaEnrollment == true && enrollment != null) {
            return SignInStep.MfaEnrollmentRequired(
                enrollment.enrollmentToken,
                enrollment.availableFactors.map { it.rawValue },
                enrollment.totp,
                answer.identity,
            )
        }

        val completion = answer.profileCompletion

        if (answer.requiresProfileCompletion == true && completion != null) {
            return SignInStep.ProfileCompletionRequired(
                completion.completionToken,
                completion.fields,
                completion.expiresAt,
                answer.identity,
                answer.recoveryCodes,
            )
        }

        val accessToken = answer.accessToken

        if (accessToken.isNullOrEmpty()) {
            throw CanopyError.Unreachable(
                url,
                "The sign-in answer carried neither a session nor a next step.",
            )
        }

        try {
            session.open(
                IssuedTokens(
                    accessToken = accessToken,
                    refreshToken = answer.refreshToken,
                    idToken = null,
                    expiresIn = answer.expiresIn.toDouble(),
                    identity = answer.identity,
                ),
                endings,
            )
        } catch (error: CanopyError) {
            endLate(answer)

            throw error
        }

        return SignInStep.SignedIn(
            answer.identity,
            if (answer.mfaEnrollmentPending == true) answer.graceExpiresAt else null,
            answer.recoveryCodes,
            answer.deviceRemembered,
        )
    }

    /**
     * End the session a late answer opened, with its own tokens. A step that opened no session
     * sends nothing. Best effort: the late answer is refused either way.
     */
    private suspend fun endLate(answer: IdentityLoginResponse) {
        val accessToken = answer.accessToken

        if (
            accessToken == null ||
                answer.requiresMfaChallenge ||
                answer.requiresMfaEnrollment == true ||
                answer.requiresProfileCompletion == true
        ) {
            return
        }

        try {
            logout(accessToken, answer.refreshToken)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: CanopyError) {
            // Best effort: see above.
        }
    }

    // Passkeys, through the platform's authenticator

    /**
     * Sign in with a passkey, no address typed. A passkey proves both factors, so the result is
     * never [SignInStep.MfaRequired].
     */
    suspend fun signInWithPasskey(organization: String?): SignInStep = session.confined {
        val route = "login/passkey/options"
        val options =
            api.post(route, IdentityPasskeyOptions(key).toJson()) {
                IdentityPasskeyOptionsResponse.fromJson(it)
            }
        val assertion =
            assert(
                PasskeyCodec.assertionRequest(options.options.toJson(), configuration.url(route))
            )

        signIn(
            "login/passkey/verify",
            IdentityPasskeyVerify(
                    key,
                    options.passkeyToken,
                    PasskeyCodec.assertion(assertion),
                    organization,
                    state.deviceToken(),
                )
                .toJson(),
            null,
        )
    }

    /** Answer an [SignInStep.MfaRequired] step that offers `webauthn` with a key. */
    suspend fun verifyMfaWebAuthn(challengeToken: String, rememberDevice: Boolean?): SignInStep =
        session.confined {
            val route = "mfa/challenge/webauthn/options"
            val options =
                api.post(route, MfaChallengeWebAuthnOptions(challengeToken).toJson()) {
                    MfaChallengeWebAuthnOptionsResponse.fromJson(it)
                }
            val assertion =
                assert(PasskeyCodec.assertionRequest(options.toJson(), configuration.url(route)))

            signIn(
                "mfa/challenge/webauthn/verify",
                MfaChallengeWebAuthnVerify(
                        challengeToken,
                        PasskeyCodec.assertion(assertion),
                        rememberDevice,
                    )
                    .toJson(),
                null,
            )
        }

    /** Finish an [SignInStep.MfaEnrollmentRequired] step with a new key. */
    suspend fun enrollWebAuthn(enrollmentToken: String, label: String?): SignInStep =
        session.confined {
            val route = "login/mfa-enroll/webauthn/options"
            val options =
                api.post(
                    route,
                    IdentityLoginMfaEnrollWebAuthnOptions(key, enrollmentToken).toJson(),
                ) {
                    MfaWebAuthnEnrollOptionsResponse.fromJson(it)
                }
            val registration =
                register(
                    PasskeyCodec.registrationRequest(
                        options.options.toJson(),
                        configuration.url(route),
                    )
                )

            signIn(
                "login/mfa-enroll/webauthn/verify",
                IdentityLoginMfaEnrollWebAuthnVerify(
                        key,
                        options.enrollmentToken,
                        PasskeyCodec.registration(registration),
                        label,
                    )
                    .toJson(),
                null,
            )
        }

    /** Run an assertion on the device's authenticator; a refusal fails the call. */
    suspend fun assert(requestJson: String): String =
        try {
            passkeys.assert(requestJson)
        } catch (refusal: PasskeyRefusal) {
            throw refusal.error
        }

    /** Run a registration on the device's authenticator; a refusal fails the call. */
    suspend fun register(requestJson: String): String =
        try {
            passkeys.register(requestJson)
        } catch (refusal: PasskeyRefusal) {
            throw refusal.error
        }

    // Email verification and password reset

    suspend fun verifyEmail(token: String) {
        api.post("verify-email", IdentityVerifyEmail(token).toJson())
    }

    suspend fun verifyEmailCode(email: String, code: String) {
        api.post("verify-email-code", IdentityVerifyEmailCode(key, email, code).toJson())
    }

    suspend fun resendVerificationEmail(email: String, language: String?) {
        api.post("resend-verification", IdentityResendVerification(key, email, language).toJson())
    }

    suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink =
        api.post("verify-email/check", IdentityVerifyEmail(token).toJson()) {
            EmailVerificationLink.fromJson(it)
        }

    suspend fun resendVerificationLink(token: String, language: String?) {
        api.post(
            "verify-email/resend-link",
            IdentityResendVerificationLink(key, token, language).toJson(),
        )
    }

    suspend fun requestPasswordReset(email: String, language: String?) {
        api.post("forgot-password", IdentityForgotPassword(key, email, language).toJson())
    }

    suspend fun requestPasswordResetCode(email: String, language: String?) {
        api.post("forgot-password-code", IdentityForgotPassword(key, email, language).toJson())
    }

    suspend fun checkPasswordResetLink(token: String): PasswordResetLink =
        api.post("reset-password/check", IdentityResetPasswordCheck(token).toJson()) {
            PasswordResetLink.fromJson(it)
        }

    suspend fun resetPassword(token: String, password: String) {
        api.post("reset-password", IdentityResetPassword(token, password).toJson())
    }

    suspend fun resetPasswordWithCode(email: String, code: String, password: String) {
        api.post(
            "reset-password-code",
            IdentityResetPasswordCode(key, email, code, password).toJson(),
        )
    }

    // Invitations

    suspend fun getInvitation(token: String): InvitationInfo =
        invitationCall("invite-info", InviteInfoRequest(token).toJson()) {
            InvitationInfo.fromJson(it)
        }

    suspend fun acceptInvitation(
        token: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        password: String?,
        language: String?,
    ): AcceptedInvitation =
        invitationCall(
            "accept-invite",
            IdentityAcceptInvite(token, firstName, lastName, profile?.toJson(), password, language)
                .toJson(),
        ) {
            AcceptedInvitation.fromJson(it)
        }

    /**
     * An invitation call, carrying the access token while someone is signed in, so the API can say
     * whether they are the invited person.
     */
    private suspend fun <T> invitationCall(
        route: String,
        body: JSONObject,
        read: (JSONObject) -> T,
    ): T = session.confined {
        receiveCall()

        val plain = api.request("POST", route, body = body)
        val token = if (isSignedIn) accessToken() else null
        val request =
            if (token == null) {
                plain
            } else {
                HttpRequest(
                    plain.method,
                    plain.url,
                    plain.headers + ("Authorization" to "Bearer $token"),
                    plain.body,
                )
            }

        DirectApi.data(api.send(request), request.url, read)
    }

    // Single sign-on and social sign-in

    suspend fun resolveSso(email: String): SsoRoute =
        api.post(
            "sso/resolve",
            ResolveIdentitySso(key, email).toJson(),
        ) {
            SsoRoute.fromJson(it)
        }

    suspend fun ssoSignInUrl(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): String =
        leave(
            "sso/${segment(type.rawValue)}/${segment(connectionId)}/start",
            returnUrl,
            organization,
            language,
        )

    suspend fun socialSignInUrl(
        provider: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): String = leave("social/${segment(provider)}/start", returnUrl, organization, language)

    /** Open `url` in the Custom Tab, then finish the sign-in or link it returns from. */
    suspend fun openAndFinish(url: String, returnUrl: String): DirectSignInResult =
        start(authenticator.authenticate(url, returnUrl))

    /**
     * Keep a fresh `state` for a sign-in's return, with a PKCE verifier, and the address that
     * starts it, carrying the verifier's S256 challenge. The return address may be a custom scheme
     * another app on the device claims too: only this client holds the verifier that redeems it.
     */
    private suspend fun leave(
        route: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): String = session.confined {
        val returnState = random.randomString()
        val pkce = Pkce(random)
        val query =
            mutableListOf(
                "publishable_key" to key,
                "return_url" to returnUrl,
                "state" to returnState,
                "code_challenge" to pkce.challenge,
            )

        // An empty language would be refused at the start, so none is sent.
        if (!language.isNullOrEmpty()) {
            query += "language" to language
        }

        state.keepPending(
            DirectState.Pending(
                DirectState.Pending.Kind.SIGN_IN,
                organization,
                null,
                clock.now(),
                pkce.verifier,
            ),
            returnState,
        )

        configuration.url(route, query)
    }

    /**
     * Claim a link's code for the person signed in, restoring the session first when none is held.
     * An answer that arrives after the session ended is not reported as linked. Called on the
     * session's dispatcher.
     */
    suspend fun finishLink(code: String): DirectSignInResult {
        if (session.identity == null) {
            session.resume()
        }

        val mark = session.mark

        return try {
            val linked =
                own(
                    "POST",
                    "social-links/complete",
                    body = IdentitySocialLinkComplete(code).toJson(),
                ) {
                    LinkedAccount.fromJson(it)
                }

            if (session.mark != mark) {
                throw CanopyError.sessionChanged()
            }

            DirectSignInResult.Linked(linked)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: CanopyError) {
            DirectSignInResult.Error(error)
        }
    }

    // The person's own routes

    /** One call to the signed-in person's own routes, through the session. */
    suspend fun own(
        method: String,
        route: String,
        query: List<Pair<String, String>> = emptyList(),
        body: JSONObject? = null,
        stepUp: Boolean = false,
        ifMatch: String? = null,
    ): HttpResponse = session.confined {
        val plain = api.request(method, route, query, body)
        val request =
            if (ifMatch == null) {
                plain
            } else {
                HttpRequest(
                    plain.method,
                    plain.url,
                    plain.headers + ("If-Match" to ifMatch),
                    plain.body,
                )
            }

        receiveCall()
        authorizedSend(request, stepUp)
    }

    /** [own], reading the answer's `data`. */
    suspend fun <T> own(
        method: String,
        route: String,
        body: JSONObject? = null,
        stepUp: Boolean = false,
        ifMatch: String? = null,
        read: (JSONObject) -> T,
    ): T {
        val response = own(method, route, body = body, stepUp = stepUp, ifMatch = ifMatch)

        return DirectApi.data(response, configuration.url(route), read)
    }

    companion object {
        private const val EMAIL_NOT_VERIFIED = "auth.email_not_verified"

        /** A route's path segment, percent-encoded so an id or a slug cannot change the route. */
        fun segment(value: String): String = FormEncoding.escape(value)

        /** Whether `address` is an absolute address. */
        fun isAddress(address: String): Boolean =
            try {
                URI(address).scheme != null
            } catch (_: Exception) {
                false
            }
    }
}
