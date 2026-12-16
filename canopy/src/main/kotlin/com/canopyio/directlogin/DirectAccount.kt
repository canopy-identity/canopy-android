package com.canopyio.directlogin

import com.canopyio.AccountFactor
import com.canopyio.AccountProfile
import com.canopyio.AccountSecurity
import com.canopyio.AccountSession
import com.canopyio.AccountSessionPage
import com.canopyio.CanopyError
import com.canopyio.DirectIdentity
import com.canopyio.DirectSignInResult
import com.canopyio.FactorEnrolled
import com.canopyio.KeyEnrolled
import com.canopyio.LinkedAccount
import com.canopyio.RecoveryCodes
import com.canopyio.SignupAnswer
import com.canopyio.StepUpHeld
import com.canopyio.TotpEnrollmentStart
import com.canopyio.TrustedDevice
import com.canopyio.generated.EmailLanguage
import com.canopyio.generated.IdentityChangePassword
import com.canopyio.generated.IdentityConfirmEmailChange
import com.canopyio.generated.IdentityMfaStepUp
import com.canopyio.generated.IdentityMfaTotpEnrollVerify
import com.canopyio.generated.IdentityMfaWebAuthnEnrollOptions
import com.canopyio.generated.IdentityMfaWebAuthnEnrollVerify
import com.canopyio.generated.IdentityRequestEmailChange
import com.canopyio.generated.IdentityRevokeOtherSessionsResponse
import com.canopyio.generated.IdentitySetPassword
import com.canopyio.generated.IdentitySocialLinkStart
import com.canopyio.generated.IdentitySocialLinkStartResponse
import com.canopyio.generated.IdentitySocialUnlink
import com.canopyio.generated.IdentityUpdateProfile
import com.canopyio.generated.MfaStepUpResponse
import com.canopyio.generated.MfaStepUpWebAuthnOptionsResponse
import com.canopyio.generated.MfaStepUpWebAuthnVerify
import com.canopyio.generated.MfaWebAuthnEnrollOptionsResponse
import com.canopyio.session.StepUpToken
import com.canopyio.support.HttpReading
import com.canopyio.support.ItemsEnvelope
import com.canopyio.support.PageEnvelope
import org.json.JSONObject

/**
 * The signed-in person's own account through the Direct API: the profile, the password and the
 * address, sessions, second factors, step-up proofs and linked social accounts. Every call goes
 * through the session, and throws `login_required`, sending nothing, when nobody is signed in.
 */
internal class DirectAccount(private val login: DirectLogin) {
    private val session = login.session

    // The profile

    suspend fun getProfile(): AccountProfile {
        val profile = login.own("GET", "me") { AccountProfile.fromJson(it) }

        session.confined { follow(identity(profile)) }

        return profile
    }

    suspend fun updateProfile(
        firstName: String?,
        lastName: String?,
        profile: Map<String, SignupAnswer?>?,
        version: Int,
    ): AccountProfile {
        val updated =
            login.own(
                "PATCH",
                "me",
                body = IdentityUpdateProfile(firstName, lastName, profile).toJson(),
                ifMatch = version.toString(),
            ) {
                AccountProfile.fromJson(it)
            }

        session.confined { follow(identity(updated)) }

        return updated
    }

    suspend fun getSecurity(): AccountSecurity =
        login.own("GET", "me/security") { AccountSecurity.fromJson(it) }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        login.own(
            "POST",
            "change-password",
            body = IdentityChangePassword(currentPassword, newPassword).toJson(),
            stepUp = true,
        )
    }

    suspend fun setPassword(newPassword: String) {
        login.own(
            "POST",
            "set-password",
            body = IdentitySetPassword(newPassword).toJson(),
            stepUp = true,
        )
    }

    suspend fun requestEmailChange(newEmail: String, currentPassword: String?, language: String?) {
        login.own(
            "POST",
            "change-email",
            body = IdentityRequestEmailChange(newEmail, currentPassword, language).toJson(),
            stepUp = true,
        )
    }

    suspend fun confirmEmailChange(code: String) {
        login.own("POST", "change-email/confirm", body = IdentityConfirmEmailChange(code).toJson())
    }

    // Sessions

    suspend fun listSessions(page: Int?, take: Int?): AccountSessionPage {
        val query = mutableListOf<Pair<String, String>>()

        if (page != null) {
            query += "page" to page.toString()
        }

        if (take != null) {
            query += "take" to take.toString()
        }

        val response = login.own("GET", "sessions", query)
        val answer =
            HttpReading.decode(response, login.configuration.url("sessions")) { json ->
                PageEnvelope.fromJson(json) { AccountSession.fromJson(it) }
            }

        return AccountSessionPage(answer.items, answer.pagination)
    }

    suspend fun revokeSession(id: String) {
        login.own("DELETE", "sessions/${DirectLogin.segment(id)}")
    }

    suspend fun revokeOtherSessions(): Int =
        login
            .own("POST", "sessions/revoke-others", body = JSONObject()) {
                IdentityRevokeOtherSessionsResponse.fromJson(it)
            }
            .revokedCount

    suspend fun revokeAllSessions() {
        login.own("POST", "sessions/revoke-all", body = JSONObject())
        session.confined {
            endOnItsOwn(
                CanopyError.clientRefusal(
                    "session_revoked",
                    "Every session in this Environment was ended, this one with them.",
                )
            )
        }
    }

    // Second factors

    suspend fun listMfaFactors(): List<AccountFactor> =
        items("mfa/factors") { AccountFactor.fromJson(it) }

    suspend fun startTotpEnrollment(): TotpEnrollmentStart =
        login.own("POST", "mfa/totp/enroll/start", body = JSONObject(), stepUp = true) {
            TotpEnrollmentStart.fromJson(it)
        }

    suspend fun verifyTotpEnrollment(
        enrollmentToken: String,
        code: String,
        label: String,
        language: String?,
    ): FactorEnrolled =
        login.own(
            "POST",
            "mfa/totp/enroll/verify",
            body = IdentityMfaTotpEnrollVerify(enrollmentToken, code, label, language).toJson(),
        ) {
            FactorEnrolled.fromJson(it)
        }

    suspend fun removeMfaFactor(id: String, language: String?) {
        // A body only when there is something to say: a bare DELETE stays bare.
        login.own(
            "DELETE",
            "mfa/factors/${DirectLogin.segment(id)}",
            body = language?.let { EmailLanguage(it).toJson() },
            stepUp = true,
        )
    }

    suspend fun regenerateRecoveryCodes(language: String?): RecoveryCodes =
        login.own(
            "POST",
            "mfa/recovery-codes/regenerate",
            body = EmailLanguage(language).toJson(),
            stepUp = true,
        ) {
            RecoveryCodes.fromJson(it)
        }

    /**
     * Add a key the platform's authenticator creates: a security key or passkey as a second factor
     * ([IdentityMfaWebAuthnEnrollOptions.Use.SECOND_FACTOR]), or a passkey to sign in with
     * ([IdentityMfaWebAuthnEnrollOptions.Use.SIGN_IN]).
     */
    suspend fun addKey(
        use: IdentityMfaWebAuthnEnrollOptions.Use,
        label: String,
        language: String?,
    ): KeyEnrolled {
        val route = "mfa/webauthn/enroll/options"
        val options =
            login.own(
                "POST",
                route,
                body = IdentityMfaWebAuthnEnrollOptions(use).toJson(),
                stepUp = true,
            ) {
                MfaWebAuthnEnrollOptionsResponse.fromJson(it)
            }
        val registration =
            login.register(
                PasskeyCodec.registrationRequest(
                    options.options.toJson(),
                    login.configuration.url(route),
                )
            )

        return login.own(
            "POST",
            "mfa/webauthn/enroll/verify",
            body =
                IdentityMfaWebAuthnEnrollVerify(
                        options.enrollmentToken,
                        PasskeyCodec.registration(registration),
                        label,
                        language,
                    )
                    .toJson(),
        ) {
            KeyEnrolled.fromJson(it)
        }
    }

    suspend fun listTrustedDevices(): List<TrustedDevice> =
        items("mfa/trusted-devices") { TrustedDevice.fromJson(it) }

    suspend fun revokeTrustedDevice(id: String) {
        login.own("DELETE", "mfa/trusted-devices/${DirectLogin.segment(id)}")
    }

    suspend fun revokeAllTrustedDevices() {
        login.own("DELETE", "mfa/trusted-devices")
        session.confined { login.state.forgetDevice() }
    }

    // Step-up

    suspend fun stepUp(
        factor: IdentityMfaStepUp.Factor,
        code: String?,
        password: String?,
    ): StepUpHeld {
        val mark = session.confined { mark }
        val route = "mfa/step-up"
        val answer =
            login.own("POST", route, body = IdentityMfaStepUp(factor, code, password).toJson()) {
                MfaStepUpResponse.fromJson(it)
            }

        return hold(answer, mark, route)
    }

    /** Prove the person again with a key the platform's authenticator holds. */
    suspend fun stepUpWithPasskey(): StepUpHeld {
        val mark = session.confined { mark }
        val route = "mfa/step-up/webauthn/options"
        val options = login.own("POST", route) { MfaStepUpWebAuthnOptionsResponse.fromJson(it) }
        val assertion =
            login.assert(
                PasskeyCodec.assertionRequest(
                    options.options.toJson(),
                    login.configuration.url(route),
                )
            )
        val verify = "mfa/step-up/webauthn/verify"
        val answer =
            login.own(
                "POST",
                verify,
                body =
                    MfaStepUpWebAuthnVerify(
                            options.transitToken,
                            PasskeyCodec.assertion(assertion),
                        )
                        .toJson(),
            ) {
                MfaStepUpResponse.fromJson(it)
            }

        return hold(answer, mark, verify)
    }

    /** Hold the step-up proof `answer` gave, unless the session changed since `mark`. */
    private suspend fun hold(answer: MfaStepUpResponse, mark: Int, route: String): StepUpHeld {
        val expiresAt =
            IsoTime.parse(answer.expiresAt)
                ?: throw CanopyError.Unreachable(
                    login.configuration.url(route),
                    "The response could not be read: its expires_at is not a time.",
                )

        session.confined { holdStepUp(StepUpToken(answer.stepUpToken, expiresAt), mark) }

        return StepUpHeld(answer.expiresAt)
    }

    suspend fun sendStepUpEmailCode(language: String?) {
        login.own("POST", "mfa/step-up/email", body = EmailLanguage(language).toJson())
    }

    suspend fun hasStepUp(): Boolean = session.confined { holdsStepUp }

    suspend fun clearStepUp() {
        session.confined { session.clearStepUp() }
    }

    // Linked social accounts

    suspend fun listLinkedAccounts(): List<LinkedAccount> =
        items("social-links") { LinkedAccount.fromJson(it) }

    suspend fun unlinkSocialAccount(id: String, currentPassword: String?) {
        login.own(
            "DELETE",
            "social-links/${DirectLogin.segment(id)}",
            body = IdentitySocialUnlink(currentPassword).toJson(),
            stepUp = true,
        )
    }

    suspend fun socialLinkUrl(
        provider: String,
        returnUrl: String,
        currentPassword: String?,
    ): String {
        val returnState = login.random.randomString()
        val answer =
            login.own(
                "POST",
                "social-links/${DirectLogin.segment(provider)}/start",
                body = IdentitySocialLinkStart(returnUrl, returnState, currentPassword).toJson(),
                stepUp = true,
            ) {
                IdentitySocialLinkStartResponse.fromJson(it)
            }

        if (!DirectLogin.isAddress(answer.authorizationUrl)) {
            throw CanopyError.Unreachable(
                login.configuration.url("social-links"),
                "The response could not be read: its authorization_url is not an address.",
            )
        }

        session.confined {
            login.state.keepPending(
                DirectState.Pending(
                    DirectState.Pending.Kind.LINK,
                    null,
                    provider,
                    login.clock.now(),
                ),
                returnState,
            )
        }

        return answer.authorizationUrl
    }

    suspend fun linkSocialAccount(
        provider: String,
        returnUrl: String,
        currentPassword: String?,
    ): DirectSignInResult =
        login.openAndFinish(socialLinkUrl(provider, returnUrl, currentPassword), returnUrl)

    // Internals

    private suspend fun <T> items(route: String, read: (JSONObject) -> T): List<T> {
        val response = login.own("GET", route)

        return HttpReading.decode(response, login.configuration.url(route)) { json ->
                ItemsEnvelope.fromJson(json, read)
            }
            .items
    }

    private fun identity(profile: AccountProfile): DirectIdentity =
        DirectIdentity(profile.id, profile.email, profile.firstName, profile.lastName)
}
