package com.canopyio.ui

import com.canopyio.AccountFactor
import com.canopyio.AccountProfile
import com.canopyio.AccountSecurity
import com.canopyio.AccountSessionPage
import com.canopyio.CanopyDirectClient
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmbeddedForm
import com.canopyio.FactorEnrolled
import com.canopyio.KeyEnrolled
import com.canopyio.LinkedAccount
import com.canopyio.RecoveryCodes
import com.canopyio.SessionSnapshot
import com.canopyio.SignupAnswer
import com.canopyio.StepUpHeld
import com.canopyio.TotpEnrollmentStart
import com.canopyio.TrustedDevice
import kotlinx.coroutines.flow.Flow

/**
 * The client calls the account form makes, each one the web account form makes.
 * [CanopyDirectClient] answers every one through [DirectAccountCalls]; the form reads only through
 * this interface, so a test can stand in front of a real client.
 */
internal interface AccountCalls {
    suspend fun getConfig(): DirectAuthConfig

    suspend fun getText(language: String?, form: EmbeddedForm?): DirectAuthText

    suspend fun getTheme(): DirectAuthTheme

    /** The session the client holds now, read without a request. */
    suspend fun getSnapshot(): SessionSnapshot

    /** Restore the session, or finish a social link that came back, once. */
    suspend fun start(url: String?): DirectSignInResult

    /** Emits each time the session changes. */
    fun changes(): Flow<Unit>

    // Reading
    suspend fun getProfile(): AccountProfile

    suspend fun getSecurity(): AccountSecurity

    suspend fun listMfaFactors(): List<AccountFactor>

    suspend fun listTrustedDevices(): List<TrustedDevice>

    suspend fun listSessions(page: Int?, take: Int?): AccountSessionPage

    suspend fun listLinkedAccounts(): List<LinkedAccount>

    // The profile, the password and the address
    suspend fun updateProfile(
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer?>?,
        version: Int,
    ): AccountProfile

    suspend fun changePassword(currentPassword: String, newPassword: String)

    suspend fun setPassword(newPassword: String)

    suspend fun requestEmailChange(newEmail: String, currentPassword: String?, language: String?)

    suspend fun confirmEmailChange(code: String)

    // Proving who you are again
    suspend fun stepUpWithTotp(code: String): StepUpHeld

    suspend fun stepUpWithRecoveryCode(code: String): StepUpHeld

    suspend fun stepUpWithPassword(password: String): StepUpHeld

    suspend fun sendStepUpEmailCode(language: String?)

    suspend fun stepUpWithEmailCode(code: String): StepUpHeld

    suspend fun stepUpWithPasskey(): StepUpHeld

    /** Drop the step-up proof the client holds. */
    suspend fun clearStepUp()

    // Second factors and passkeys
    suspend fun startTotpEnrollment(): TotpEnrollmentStart

    suspend fun verifyTotpEnrollment(
        enrollmentToken: String,
        code: String,
        label: String,
        language: String?,
    ): FactorEnrolled

    suspend fun addSecurityKey(label: String, language: String?): KeyEnrolled

    suspend fun addSignInPasskey(label: String, language: String?): KeyEnrolled

    suspend fun removeMfaFactor(id: String, language: String?)

    suspend fun regenerateRecoveryCodes(language: String?): RecoveryCodes

    // Sessions and trusted devices
    suspend fun revokeSession(id: String)

    suspend fun revokeOtherSessions(): Int

    suspend fun revokeAllSessions()

    suspend fun revokeTrustedDevice(id: String)

    suspend fun revokeAllTrustedDevices()

    // Linked sign-in accounts
    suspend fun linkSocialAccount(
        provider: String,
        returnUrl: String,
        currentPassword: String?,
    ): DirectSignInResult

    suspend fun unlinkSocialAccount(id: String, currentPassword: String?)
}

/** [AccountCalls] answered by a real client. */
internal class DirectAccountCalls(private val client: CanopyDirectClient) : AccountCalls {
    override suspend fun getConfig(): DirectAuthConfig = client.getConfig()

    override suspend fun getText(language: String?, form: EmbeddedForm?): DirectAuthText =
        client.getText(language, form)

    override suspend fun getTheme(): DirectAuthTheme = client.getTheme()

    override suspend fun getSnapshot(): SessionSnapshot = client.getSnapshot()

    override suspend fun start(url: String?): DirectSignInResult = client.start(url)

    override fun changes(): Flow<Unit> = client.changes()

    override suspend fun getProfile(): AccountProfile = client.getProfile()

    override suspend fun getSecurity(): AccountSecurity = client.getSecurity()

    override suspend fun listMfaFactors(): List<AccountFactor> = client.listMfaFactors()

    override suspend fun listTrustedDevices(): List<TrustedDevice> = client.listTrustedDevices()

    override suspend fun listSessions(page: Int?, take: Int?): AccountSessionPage =
        client.listSessions(page, take)

    override suspend fun listLinkedAccounts(): List<LinkedAccount> = client.listLinkedAccounts()

    override suspend fun updateProfile(
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer?>?,
        version: Int,
    ): AccountProfile = client.updateProfile(firstName, lastName, profile, version)

    override suspend fun changePassword(currentPassword: String, newPassword: String) {
        client.changePassword(currentPassword, newPassword)
    }

    override suspend fun setPassword(newPassword: String) {
        client.setPassword(newPassword)
    }

    override suspend fun requestEmailChange(
        newEmail: String,
        currentPassword: String?,
        language: String?,
    ) {
        client.requestEmailChange(newEmail, currentPassword, language)
    }

    override suspend fun confirmEmailChange(code: String) {
        client.confirmEmailChange(code)
    }

    override suspend fun stepUpWithTotp(code: String): StepUpHeld = client.stepUpWithTotp(code)

    override suspend fun stepUpWithRecoveryCode(code: String): StepUpHeld =
        client.stepUpWithRecoveryCode(code)

    override suspend fun stepUpWithPassword(password: String): StepUpHeld =
        client.stepUpWithPassword(password)

    override suspend fun sendStepUpEmailCode(language: String?) {
        client.sendStepUpEmailCode(language)
    }

    override suspend fun stepUpWithEmailCode(code: String): StepUpHeld =
        client.stepUpWithEmailCode(code)

    override suspend fun stepUpWithPasskey(): StepUpHeld = client.stepUpWithPasskey()

    override suspend fun clearStepUp() {
        client.clearStepUp()
    }

    override suspend fun startTotpEnrollment(): TotpEnrollmentStart = client.startTotpEnrollment()

    override suspend fun verifyTotpEnrollment(
        enrollmentToken: String,
        code: String,
        label: String,
        language: String?,
    ): FactorEnrolled = client.verifyTotpEnrollment(enrollmentToken, code, label, language)

    override suspend fun addSecurityKey(label: String, language: String?): KeyEnrolled =
        client.addSecurityKey(label, language)

    override suspend fun addSignInPasskey(label: String, language: String?): KeyEnrolled =
        client.addSignInPasskey(label, language)

    override suspend fun removeMfaFactor(id: String, language: String?) {
        client.removeMfaFactor(id, language)
    }

    override suspend fun regenerateRecoveryCodes(language: String?): RecoveryCodes =
        client.regenerateRecoveryCodes(language)

    override suspend fun revokeSession(id: String) {
        client.revokeSession(id)
    }

    override suspend fun revokeOtherSessions(): Int = client.revokeOtherSessions()

    override suspend fun revokeAllSessions() {
        client.revokeAllSessions()
    }

    override suspend fun revokeTrustedDevice(id: String) {
        client.revokeTrustedDevice(id)
    }

    override suspend fun revokeAllTrustedDevices() {
        client.revokeAllTrustedDevices()
    }

    override suspend fun linkSocialAccount(
        provider: String,
        returnUrl: String,
        currentPassword: String?,
    ): DirectSignInResult = client.linkSocialAccount(provider, returnUrl, currentPassword)

    override suspend fun unlinkSocialAccount(id: String, currentPassword: String?) {
        client.unlinkSocialAccount(id, currentPassword)
    }
}
