package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.CanopyDirectClient
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmailVerificationLink
import com.canopyio.InvitationInfo
import com.canopyio.MfaCodeFactor
import com.canopyio.PasswordResetLink
import com.canopyio.SessionSnapshot
import com.canopyio.SignInStep
import com.canopyio.SignupAnswer
import com.canopyio.SsoRoute
import com.canopyio.SsoType
import kotlinx.coroutines.flow.Flow

/**
 * The client calls the sign-in screen makes. [CanopyDirectClient] answers every one through
 * [DirectSignInCalls]; the form reads only through this interface, so a test can stand in front of
 * a real client.
 */
internal interface SignInCalls {
    suspend fun getConfig(): DirectAuthConfig

    suspend fun getText(language: String?): DirectAuthText

    suspend fun getTheme(): DirectAuthTheme

    suspend fun solveCaptcha(): String

    suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String?,
        organization: String?,
    ): SignInStep

    suspend fun requestEmailCode(email: String, captchaToken: String?, language: String?)

    suspend fun signInWithEmailCode(email: String, code: String, organization: String?): SignInStep

    suspend fun resendVerificationEmail(email: String, language: String?)

    suspend fun resolveSso(email: String): SsoRoute

    suspend fun signInWithSso(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult

    suspend fun signInWithSocial(
        provider: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult

    suspend fun signInWithPasskey(organization: String?): SignInStep

    suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep

    suspend fun verifyMfaCode(
        challengeToken: String,
        factor: MfaCodeFactor,
        code: String,
        rememberDevice: Boolean?,
    ): SignInStep

    suspend fun sendMfaEmailCode(challengeToken: String, language: String?)

    suspend fun verifyMfaWebAuthn(challengeToken: String, rememberDevice: Boolean?): SignInStep

    suspend fun enrollTotp(enrollmentToken: String, code: String, label: String?): SignInStep

    suspend fun enrollWebAuthn(enrollmentToken: String, label: String?): SignInStep

    suspend fun signUp(
        email: String,
        password: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        captchaToken: String?,
        language: String?,
    ): SignInStep

    suspend fun verifyEmailCode(email: String, code: String)

    suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink

    suspend fun verifyEmail(token: String)

    suspend fun resendVerificationLink(token: String, language: String?)

    suspend fun requestPasswordResetCode(email: String, language: String?)

    suspend fun resetPasswordWithCode(email: String, code: String, password: String)

    suspend fun checkPasswordResetLink(token: String): PasswordResetLink

    suspend fun resetPassword(token: String, password: String)

    suspend fun completeProfile(
        completionToken: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
    ): SignInStep

    suspend fun getInvitation(token: String): InvitationInfo

    suspend fun acceptInvitation(
        token: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        password: String?,
        language: String?,
    ): AcceptedInvitation

    /** The session the client holds now, without a request. */
    suspend fun getSnapshot(): SessionSnapshot

    suspend fun signOut()

    /** Each change to the session the client holds. */
    fun changes(): Flow<Unit>
}

/** The calls, answered by a [CanopyDirectClient]. */
internal class DirectSignInCalls(private val client: CanopyDirectClient) : SignInCalls {
    override suspend fun getConfig(): DirectAuthConfig = client.getConfig()

    override suspend fun getText(language: String?): DirectAuthText = client.getText(language)

    override suspend fun getTheme(): DirectAuthTheme = client.getTheme()

    override suspend fun solveCaptcha(): String = client.solveCaptcha()

    override suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String?,
        organization: String?,
    ): SignInStep = client.signInWithPassword(email, password, captchaToken, organization)

    override suspend fun requestEmailCode(email: String, captchaToken: String?, language: String?) {
        client.requestEmailCode(email, captchaToken, language)
    }

    override suspend fun signInWithEmailCode(
        email: String,
        code: String,
        organization: String?,
    ): SignInStep = client.signInWithEmailCode(email, code, organization)

    override suspend fun resendVerificationEmail(email: String, language: String?) {
        client.resendVerificationEmail(email, language)
    }

    override suspend fun resolveSso(email: String): SsoRoute = client.resolveSso(email)

    override suspend fun signInWithSso(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult =
        client.signInWithSso(connectionId, type, returnUrl, organization, language)

    override suspend fun signInWithSocial(
        provider: String,
        returnUrl: String,
        organization: String?,
        language: String?,
    ): DirectSignInResult = client.signInWithSocial(provider, returnUrl, organization, language)

    override suspend fun signInWithPasskey(organization: String?): SignInStep =
        client.signInWithPasskey(organization)

    override suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep =
        client.signInWithSsoRecoveryCode(email, code)

    override suspend fun verifyMfaCode(
        challengeToken: String,
        factor: MfaCodeFactor,
        code: String,
        rememberDevice: Boolean?,
    ): SignInStep = client.verifyMfaCode(challengeToken, factor, code, rememberDevice)

    override suspend fun sendMfaEmailCode(challengeToken: String, language: String?) {
        client.sendMfaEmailCode(challengeToken, language)
    }

    override suspend fun verifyMfaWebAuthn(
        challengeToken: String,
        rememberDevice: Boolean?,
    ): SignInStep = client.verifyMfaWebAuthn(challengeToken, rememberDevice)

    override suspend fun enrollTotp(
        enrollmentToken: String,
        code: String,
        label: String?,
    ): SignInStep = client.enrollTotp(enrollmentToken, code, label)

    override suspend fun enrollWebAuthn(enrollmentToken: String, label: String?): SignInStep =
        client.enrollWebAuthn(enrollmentToken, label)

    override suspend fun signUp(
        email: String,
        password: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        captchaToken: String?,
        language: String?,
    ): SignInStep =
        client.signUp(email, password, firstName, lastName, profile, captchaToken, language)

    override suspend fun verifyEmailCode(email: String, code: String) {
        client.verifyEmailCode(email, code)
    }

    override suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink =
        client.checkEmailVerificationLink(token)

    override suspend fun verifyEmail(token: String) {
        client.verifyEmail(token)
    }

    override suspend fun resendVerificationLink(token: String, language: String?) {
        client.resendVerificationLink(token, language)
    }

    override suspend fun requestPasswordResetCode(email: String, language: String?) {
        client.requestPasswordResetCode(email, language)
    }

    override suspend fun resetPasswordWithCode(email: String, code: String, password: String) {
        client.resetPasswordWithCode(email, code, password)
    }

    override suspend fun checkPasswordResetLink(token: String): PasswordResetLink =
        client.checkPasswordResetLink(token)

    override suspend fun resetPassword(token: String, password: String) {
        client.resetPassword(token, password)
    }

    override suspend fun completeProfile(
        completionToken: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
    ): SignInStep = client.completeProfile(completionToken, firstName, lastName, profile)

    override suspend fun getInvitation(token: String): InvitationInfo = client.getInvitation(token)

    override suspend fun acceptInvitation(
        token: String,
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer>?,
        password: String?,
        language: String?,
    ): AcceptedInvitation =
        client.acceptInvitation(token, firstName, lastName, profile, password, language)

    override suspend fun getSnapshot(): SessionSnapshot = client.getSnapshot()

    override suspend fun signOut() {
        client.signOut()
    }

    override fun changes(): Flow<Unit> = client.changes()
}
