package com.canopyio

import android.content.Context
import com.canopyio.directlogin.DirectAccount
import com.canopyio.directlogin.DirectApi
import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.directlogin.DirectLogin
import com.canopyio.directlogin.DirectRefresher
import com.canopyio.directlogin.DirectState
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.directlogin.SystemPasskeyAuthenticator
import com.canopyio.generated.IdentityMfaStepUp
import com.canopyio.generated.IdentityMfaWebAuthnEnrollOptions
import com.canopyio.hostedlogin.CustomTabAuthenticator
import com.canopyio.hostedlogin.WebAuthenticator
import com.canopyio.session.Session
import com.canopyio.session.SessionPersistence
import com.canopyio.session.permissionState
import com.canopyio.support.HttpTransport
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.UrlConnectionTransport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow

/**
 * A client for an Android app that draws its own sign-in form and signs people in through Canopy's
 * Direct API (`/v1/identity/auth/…`), with a publishable key marked native.
 *
 * The app sends what the person types; Canopy answers each step, and the client keeps the session
 * one opens. The refresh token is kept in a [KeystoreTokenStore] by default, so the session
 * survives the app's process ending: call [start] when the app launches, which trades it for a new
 * access token. The access token is refreshed when it is about to expire, and the session ends on
 * its own only when Canopy refuses a refresh or says the session is over. Create one client for the
 * app and keep it. Every method is safe to call from any coroutine on any thread, including the
 * main thread: the work runs off it.
 */
public class CanopyDirectClient private constructor(wiring: DirectWiring) {
    internal val session: Session = wiring.session
    internal val login: DirectLogin = wiring.login
    private val account: DirectAccount = DirectAccount(wiring.login)

    /** The client over the given stand-ins, as the tests make it. */
    internal constructor(
        configuration: DirectConfiguration,
        store: TokenStore,
        stateStore: TokenStore,
        transport: HttpTransport,
        authenticator: WebAuthenticator,
        passkeys: PasskeyAuthenticator,
        clock: SessionClock,
        random: RandomSource,
        dispatcher: CoroutineDispatcher,
        onSessionEnd: ((CanopyError) -> Unit)?,
    ) : this(
        DirectWiring(
            configuration,
            store,
            stateStore,
            transport,
            authenticator,
            passkeys,
            clock,
            random,
            dispatcher,
            onSessionEnd,
        )
    )

    /**
     * A client for the Environment whose publishable key is `publishableKey`.
     *
     * @param context Any context of the app; the client keeps only the application context. A
     *   single sign-on, social sign-in or account link opens in a Custom Tab from it, and the
     *   passkey and security key prompt opens over the app's screen from it.
     * @param publishableKey The Environment's publishable key (`pk_…`) marked native. It is not a
     *   secret.
     * @param baseUrl Where the Direct API is: `https://auth.canopy-io.com`, or your custom auth
     *   domain.
     * @param tokenStore Where the refresh token is kept between launches. The client takes it over.
     *   Defaults to a [KeystoreTokenStore] named after the base URL and the publishable key. The
     *   remembered device ([verifyMfaCode]'s `rememberDevice`) and the `state` of a single sign-on,
     *   social sign-in or account link waiting for its return are kept together in a
     *   [KeystoreTokenStore] of their own beside it.
     * @param onSessionEnd Called once when the session ends on its own: Canopy refused a refresh,
     *   the person ended every session in the Environment (`session_revoked`), or Canopy refused a
     *   call because the session is over. A refresh that could not finish (no answer, a server
     *   fault, a rate limit) ends nothing. Called on a background thread.
     */
    public constructor(
        context: Context,
        publishableKey: String,
        baseUrl: String,
        tokenStore: TokenStore? = null,
        onSessionEnd: ((CanopyError) -> Unit)? = null,
    ) : this(
        DirectConfiguration(baseUrl, publishableKey),
        tokenStore
            ?: KeystoreTokenStore(
                context.applicationContext,
                "direct ${baseUrl.trimEnd('/')} $publishableKey",
            ),
        KeystoreTokenStore(
            context.applicationContext,
            "direct-device ${baseUrl.trimEnd('/')} $publishableKey",
        ),
        UrlConnectionTransport,
        CustomTabAuthenticator(context.applicationContext),
        SystemPasskeyAuthenticator(context.applicationContext),
        SessionClock.system,
        RandomSource.system,
        Dispatchers.IO.limitedParallelism(1),
        onSessionEnd,
    )

    // Starting

    /**
     * Restore the session when the app starts, and finish a single sign-on, social sign-in or
     * account link the app was opened from.
     *
     * Given no `url`, or one carrying no return: the refresh token kept from an earlier launch is
     * traded once. The result is a [SignInStep.SignedIn] step with the person, or
     * [DirectSignInResult.SignedOut] when nothing was kept or Canopy refused it, which ends
     * nothing, as no session was open.
     *
     * Given the address a return came back to (its query carries `state`, and `sso_token`,
     * `link_code` or `error`): the `state` is checked against the one kept when the person left,
     * and forgotten. A sign-in's `sso_token` is redeemed, which can still ask for a second factor;
     * a link's `link_code` is claimed for the person signed in. A refusal, or a `state` this client
     * did not keep (`state_mismatch`, sending nothing), is [DirectSignInResult.Error], not a thrown
     * error; after a mismatch the session is restored as on any start.
     *
     * Throws when a restore could not finish (no answer, a server fault, a rate limit), settling
     * nothing, so the next call tries again; and the store's error when it cannot be read.
     */
    public suspend fun start(url: String? = null): DirectSignInResult = login.start(url)

    // The Environment's configuration

    /**
     * The Environment's sign-in methods, branding, sign-up fields and languages. Read once and
     * held; a read that failed is asked again by the next call.
     */
    public suspend fun getConfig(): DirectAuthConfig = login.getConfig()

    /**
     * The words of an embedded form in `language` (the Environment's default when `null`), with the
     * Environment's own wording laid over Canopy's. Held with its `ETag`, one copy for each
     * language and form, and asked for again with it: an unchanged answer returns the copy held.
     */
    public suspend fun getText(
        language: String? = null,
        form: EmbeddedForm? = null,
    ): DirectAuthText = login.getText(language, form)

    /**
     * The embedded form's look as values (colors, fonts, sizes, the logo) for drawing it with the
     * platform's own views. Held with its `ETag` and asked for again with it, as [getText] is.
     */
    public suspend fun getTheme(): DirectAuthTheme = login.getTheme()

    /**
     * Solve a CAPTCHA challenge for a call that takes `captchaToken`: read one from Canopy and work
     * out its answer on this device. Needed when the configuration's `requireCaptchaLogin` (signing
     * in, emailed codes) or `requireCaptchaSignup` (signing up) is on. The work takes a moment, off
     * the main thread; cancelling the coroutine stops it. A challenge the client cannot answer
     * throws [CanopyError.Refused] with the code `captcha_unsupported`.
     */
    public suspend fun solveCaptcha(): String = login.solveCaptcha()

    // Signing in

    /**
     * Sign in with an email address and password. `captchaToken` is [solveCaptcha]'s answer, when
     * the Environment requires one; `organization` (its id) starts the session inside that
     * organization. An unverified address is [SignInStep.VerifyEmail], not an error.
     */
    public suspend fun signInWithPassword(
        email: String,
        password: String,
        captchaToken: String? = null,
        organization: String? = null,
    ): SignInStep = login.signInWithPassword(email, password, captchaToken, organization)

    /**
     * Sign an organization's administrator in with one of its SSO recovery codes, while its
     * identity provider is unavailable.
     */
    public suspend fun signInWithSsoRecoveryCode(email: String, code: String): SignInStep =
        login.signInWithSsoRecoveryCode(email, code)

    /**
     * Register a new person. `profile` answers the Environment's own sign-up fields, by key. The
     * person confirms their address before they can sign in, and Canopy answers the same whether or
     * not the address already had an account, so the result of an accepted sign-up is always
     * [SignInStep.VerifyEmail] with the address given. `language` is the language the form is shown
     * in: the person keeps it, and their emails are written in it. A refused field throws
     * [CanopyError.Refused] whose [CanopyError.signupFieldProblems] name each one.
     */
    public suspend fun signUp(
        email: String,
        password: String,
        firstName: String? = null,
        lastName: String? = null,
        profile: Map<String, SignupAnswer>? = null,
        captchaToken: String? = null,
        language: String? = null,
    ): SignInStep =
        login.signUp(email, password, firstName, lastName, profile, captchaToken, language)

    /**
     * Email a sign-in code to `email`; finish with [signInWithEmailCode]. Canopy answers the same
     * whether or not a code was sent.
     */
    public suspend fun requestEmailCode(
        email: String,
        captchaToken: String? = null,
        language: String? = null,
    ) {
        login.requestEmailCode(email, captchaToken, language)
    }

    /** Sign in with the code [requestEmailCode] emailed. */
    public suspend fun signInWithEmailCode(
        email: String,
        code: String,
        organization: String? = null,
    ): SignInStep = login.signInWithEmailCode(email, code, organization)

    /**
     * Answer a [SignInStep.MfaRequired] step with a code: the authenticator app's, a recovery code,
     * or the one [sendMfaEmailCode] emailed.
     *
     * `rememberDevice` asks Canopy to skip the second factor on this device for the Environment's
     * trusted-device days. The client keeps the remembered device for the app, apart from the
     * session, and sends it with every password, emailed-code, passkey and single sign-on sign-in,
     * whoever signs in. Signing out, the session ending and the app's process ending leave it. It
     * is forgotten when its time runs out, when another remembered device replaces it, and when
     * [revokeAllTrustedDevices] succeeds.
     */
    public suspend fun verifyMfaCode(
        challengeToken: String,
        factor: MfaCodeFactor,
        code: String,
        rememberDevice: Boolean? = null,
    ): SignInStep = login.verifyMfaCode(challengeToken, factor, code, rememberDevice)

    /**
     * Answer a [SignInStep.MfaRequired] step that offers `webauthn` with a security key or passkey:
     * the system's prompt asks the person for one of the keys Canopy names. `rememberDevice` asks
     * Canopy to skip the second factor on this device for the Environment's trusted-device days;
     * the client keeps the remembered device as [verifyMfaCode] describes. The person dismissing
     * the prompt, or holding no key that answers, throws [CanopyError.Refused] with the code
     * `passkey_cancelled`; a device that cannot run it throws `passkey_failed`. Nothing is sent
     * after a refused prompt.
     */
    public suspend fun verifyMfaWebAuthn(
        challengeToken: String,
        rememberDevice: Boolean? = null,
    ): SignInStep = login.verifyMfaWebAuthn(challengeToken, rememberDevice)

    /** Email a code for a [SignInStep.MfaRequired] step that offers `email_otp`. */
    public suspend fun sendMfaEmailCode(challengeToken: String, language: String? = null) {
        login.sendMfaEmailCode(challengeToken, language)
    }

    /**
     * Finish a [SignInStep.MfaEnrollmentRequired] step with the authenticator app: the `code` it
     * shows for the step's `totp` secret. Signed in on success, with the new factor's recovery
     * codes, or [SignInStep.ProfileCompletionRequired] carrying them.
     */
    public suspend fun enrollTotp(
        enrollmentToken: String,
        code: String,
        label: String? = null,
    ): SignInStep = login.enrollTotp(enrollmentToken, code, label)

    /**
     * Finish a [SignInStep.MfaEnrollmentRequired] step that offers `webauthn` with a new security
     * key or passkey: the system's prompt asks the person to create one. `label` names it in the
     * person's list of factors. Signed in on success, as [enrollTotp] is. The person dismissing the
     * prompt throws [CanopyError.Refused] with the code `passkey_cancelled`; a device that cannot
     * run it throws `passkey_failed`.
     */
    public suspend fun enrollWebAuthn(enrollmentToken: String, label: String? = null): SignInStep =
        login.enrollWebAuthn(enrollmentToken, label)

    /**
     * Sign in with a passkey, no address typed: the system's prompt offers the passkeys the person
     * saved for the Environment's relying party. A passkey proves both factors, so the result is
     * never [SignInStep.MfaRequired]. `organization` (its id) starts the session inside that
     * organization. An unverified address is [SignInStep.VerifyEmail] with no `email`. The person
     * dismissing the prompt, or holding no passkey for the relying party, throws
     * [CanopyError.Refused] with the code `passkey_cancelled`; a device that cannot run it throws
     * `passkey_failed`.
     */
    public suspend fun signInWithPasskey(organization: String? = null): SignInStep =
        login.signInWithPasskey(organization)

    /**
     * Finish a [SignInStep.ProfileCompletionRequired] step with the answers it asked for: the
     * names, and `profile` for the Environment's own fields, by key. A refused answer leaves the
     * sign-in held, so the same token can be sent again.
     */
    public suspend fun completeProfile(
        completionToken: String,
        firstName: String? = null,
        lastName: String? = null,
        profile: Map<String, SignupAnswer>? = null,
    ): SignInStep = login.completeProfile(completionToken, firstName, lastName, profile)

    /**
     * Move the session into another of the person's organizations, by its id:
     * [SignInStep.SignedIn], or [SignInStep.MfaRequired] when the organization asks a second factor
     * first, which [verifyMfaCode] answers; until then the session stays where it is. A refusal
     * leaves the session as it was.
     */
    public suspend fun switchOrganization(organizationId: String): SignInStep =
        login.switchOrganization(organizationId)

    /**
     * Sign out: forget the session here first, then ask Canopy to end it. Whatever Canopy answers,
     * the client is signed out; no answer at all throws [CanopyError.Unreachable], since the
     * session may still stand at Canopy. The remembered device is kept. A refresh still in flight
     * keeps nothing, and its session is ended at Canopy too. A store that cannot be read or cannot
     * delete the session does not keep the person signed in; the store's error is thrown once
     * Canopy has answered.
     */
    public suspend fun signOut() {
        login.signOut()
    }

    // Email verification and password reset

    /**
     * Verify the address with the token from the verification email's link. An address already
     * verified is answered as verified again.
     */
    public suspend fun verifyEmail(token: String) {
        login.verifyEmail(token)
    }

    /** Verify the address with the six-digit code from the verification email. */
    public suspend fun verifyEmailCode(email: String, code: String) {
        login.verifyEmailCode(email, code)
    }

    /** Send the verification email again. Canopy answers the same whether or not one was sent. */
    public suspend fun resendVerificationEmail(email: String, language: String? = null) {
        login.resendVerificationEmail(email, language)
    }

    /**
     * What the verification link with `token` would do if it were followed now, without following
     * it: `valid`, `verified`, `invalid`, `expired` or `replaced`. An `expired` or `replaced` link
     * can ask for a new one with [resendVerificationLink].
     */
    public suspend fun checkEmailVerificationLink(token: String): EmailVerificationLink =
        login.checkEmailVerificationLink(token)

    /** Email a new verification link in place of the expired or replaced one with `token`. */
    public suspend fun resendVerificationLink(token: String, language: String? = null) {
        login.resendVerificationLink(token, language)
    }

    /**
     * Email a password reset link. Canopy answers the same whether or not the address has an
     * account.
     */
    public suspend fun requestPasswordReset(email: String, language: String? = null) {
        login.requestPasswordReset(email, language)
    }

    /** Email a six-digit password reset code; finish with [resetPasswordWithCode]. */
    public suspend fun requestPasswordResetCode(email: String, language: String? = null) {
        login.requestPasswordResetCode(email, language)
    }

    /**
     * What the reset link with `token` would do if it were followed now, without following it:
     * `valid`, `invalid`, `expired`, `used` or `replaced`. Every state but `valid` means asking for
     * a new reset email.
     */
    public suspend fun checkPasswordResetLink(token: String): PasswordResetLink =
        login.checkPasswordResetLink(token)

    /**
     * Set a new password with the token from the reset link. Nobody is signed in by it, and every
     * session of the person ends at Canopy, so a session held here is refused at its next refresh.
     */
    public suspend fun resetPassword(token: String, password: String) {
        login.resetPassword(token, password)
    }

    /** Set a new password with the code [requestPasswordResetCode] emailed, as [resetPassword]. */
    public suspend fun resetPasswordWithCode(email: String, code: String, password: String) {
        login.resetPasswordWithCode(email, code, password)
    }

    // The session

    /**
     * A current access token for `Authorization: Bearer`, refreshed first when it is within 60
     * seconds of expiring. `null` when nobody is signed in, or the session has ended. A refresh
     * that could not finish (no answer, a server fault, a rate limit) throws its error and keeps
     * the session, so the next call tries again.
     */
    public suspend fun getAccessToken(): String? = session.callAccessToken()

    /**
     * Trade the refresh token for new tokens now. Concurrent calls share one request. A refresh
     * Canopy refuses ends the session and calls `onSessionEnd`; one that could not finish throws
     * and keeps the session. With no refresh token kept, nothing is sent and the call throws
     * [CanopyError.Refused].
     */
    public suspend fun refresh() {
        session.callRefresh()
    }

    /**
     * The session now. Read it again when [changes] emits. Its `identity` names the person while
     * signed in.
     */
    public suspend fun getSnapshot(): SessionSnapshot = session.confined { snapshot }

    /** Whether a session is held. */
    public suspend fun isSignedIn(): Boolean = session.confined { isSignedIn }

    /** The signed-in person, or `null`. */
    public suspend fun getIdentity(): DirectIdentity? = session.confined { identity }

    /** The current access token's claims, or `null`. For display and gating only. */
    public suspend fun getAccessTokenClaims(): AccessTokenClaims? = session.confined {
        accessClaims
    }

    /**
     * Emits each time the session, a permission answer or the organizations change. Read what you
     * render again when it does. Changes made before a collector starts are not replayed to it, so
     * read the state once after you start collecting.
     */
    public fun changes(): Flow<Unit> = session.changes()

    // Permissions and organizations

    /**
     * Whether the signed-in person holds `permission`: at `nodeId` (walking its ancestors), or
     * anywhere in the Environment without one. Answered and held as [CanopyClient]'s is: from the
     * access token when it can say, else by the API, with every check asked within 8 milliseconds
     * in one request. With nobody signed in the answer is `false`.
     */
    public suspend fun checkPermission(permission: String, nodeId: String? = null): Boolean =
        session.callCheckPermission(PermissionCheck(permission, nodeId))

    /** [checkPermission] for several checks at once, in one request, answered in their order. */
    public suspend fun checkPermissions(checks: List<PermissionCheck>): List<Boolean> =
        session.callCheckPermissions(checks)

    /**
     * What is known about a check now, without asking for it: `Loading` until an answer arrives.
     */
    public suspend fun getPermissionState(
        permission: String,
        nodeId: String? = null,
    ): PermissionState = session.confined { permissionState(PermissionCheck(permission, nodeId)) }

    /**
     * Every permission key the signed-in person holds anywhere in the Environment, held like a
     * check. Empty when nobody is signed in.
     */
    public suspend fun listPermissions(): List<String> = session.callListPermissions()

    /**
     * The organizations the signed-in person belongs to, for an organization switcher; empty when
     * nobody is signed in. Read once and held, until the token is refreshed, the organization
     * changes or the person signs out. Switch with [switchOrganization].
     */
    public suspend fun listOrganizations(): List<Organization> = session.callListOrganizations()

    /**
     * What is known about the person's organizations now, without asking: `Loading` until
     * [listOrganizations] answers.
     */
    public suspend fun getOrganizationsState(): OrganizationsState = session.confined {
        organizations.state
    }

    // Invitations

    /**
     * The invitation with `token`, from its email's link: what it grants, and how it may be
     * accepted. While someone is signed in, their access token goes with it, so `signedInAsInvitee`
     * says whether they are the invited person.
     */
    public suspend fun getInvitation(token: String): InvitationInfo = login.getInvitation(token)

    /**
     * Accept the invitation with `token`. A new person (`intent` `activate`) gives their names,
     * `profile` answers and `password`; a signed-in person proves it is theirs with the session.
     * Accepting opens no session: the person signs in afterwards. `language` is the language the
     * form is shown in.
     */
    public suspend fun acceptInvitation(
        token: String,
        firstName: String? = null,
        lastName: String? = null,
        profile: Map<String, SignupAnswer>? = null,
        password: String? = null,
        language: String? = null,
    ): AcceptedInvitation =
        login.acceptInvitation(token, firstName, lastName, profile, password, language)

    // The account

    /**
     * The signed-in person's profile. Throws [CanopyError.Refused] with the code `login_required`,
     * sending nothing, when nobody is signed in; every account call does.
     */
    public suspend fun getProfile(): AccountProfile = account.getProfile()

    /**
     * Change the person's names or their answers to the Environment's own fields (`null` in
     * `profile` clears an answer; a field not named stays as it is). `version` is the profile's
     * `version` as read: a save made since is refused with `409` and the code `version_mismatch`,
     * so read the profile again and reapply the change.
     */
    public suspend fun updateProfile(
        firstName: String? = null,
        lastName: String? = null,
        profile: Map<String, SignupAnswer?>? = null,
        version: Int,
    ): AccountProfile = account.updateProfile(firstName, lastName, profile, version)

    /**
     * What the person's account security allows now: second factors, passkeys, the password and the
     * address, and the step-up proofs each change asks for.
     */
    public suspend fun getSecurity(): AccountSecurity = account.getSecurity()

    /** Change the password. Needs a step-up proof when the Environment asks for one. */
    public suspend fun changePassword(currentPassword: String, newPassword: String) {
        account.changePassword(currentPassword, newPassword)
    }

    /**
     * Set a password for a person who has none (one who signs in by code, passkey or a provider).
     * Needs a step-up proof.
     */
    public suspend fun setPassword(newPassword: String) {
        account.setPassword(newPassword)
    }

    /** Ask to change the address: a code goes to `newEmail`, which [confirmEmailChange] takes. */
    public suspend fun requestEmailChange(
        newEmail: String,
        currentPassword: String? = null,
        language: String? = null,
    ) {
        account.requestEmailChange(newEmail, currentPassword, language)
    }

    /** Finish an address change with the code sent to the new address. */
    public suspend fun confirmEmailChange(code: String) {
        account.confirmEmailChange(code)
    }

    /** One page of the person's sessions in this Environment, on every device. */
    public suspend fun listSessions(page: Int? = null, take: Int? = null): AccountSessionPage =
        account.listSessions(page, take)

    /** End one of the person's sessions, by its `id`. */
    public suspend fun revokeSession(id: String) {
        account.revokeSession(id)
    }

    /** End every session of the person in this Environment but this one. Returns how many ended. */
    public suspend fun revokeOtherSessions(): Int = account.revokeOtherSessions()

    /**
     * End every session of the person in this Environment, this one with them. Their sessions in
     * the Account's other Environments go on. Once Canopy accepts it the session here ends too, and
     * `onSessionEnd` is called with the code `session_revoked`.
     */
    public suspend fun revokeAllSessions() {
        account.revokeAllSessions()
    }

    /** The person's second factors and passkeys. */
    public suspend fun listMfaFactors(): List<AccountFactor> = account.listMfaFactors()

    /**
     * Begin adding an authenticator app: show its secret, then [verifyTotpEnrollment]. Needs a
     * step-up proof.
     */
    public suspend fun startTotpEnrollment(): TotpEnrollmentStart = account.startTotpEnrollment()

    /**
     * Finish adding an authenticator app with the code it shows. Returns the factor and, for a
     * first factor, its recovery codes; show them once.
     */
    public suspend fun verifyTotpEnrollment(
        enrollmentToken: String,
        code: String,
        label: String,
        language: String? = null,
    ): FactorEnrolled = account.verifyTotpEnrollment(enrollmentToken, code, label, language)

    /** Remove a second factor or passkey, by its `id`. Needs a step-up proof. */
    public suspend fun removeMfaFactor(id: String, language: String? = null) {
        account.removeMfaFactor(id, language)
    }

    /**
     * Add a security key or passkey as a second factor: the system's prompt asks the person to
     * create one, and `label` names it in their list of factors ([listMfaFactors]; remove it with
     * [removeMfaFactor]). Returns the factor and, for a first factor, its recovery codes; show them
     * once. Needs a step-up proof. The person dismissing the prompt throws [CanopyError.Refused]
     * with the code `passkey_cancelled`; a device that cannot run it throws `passkey_failed`.
     */
    public suspend fun addSecurityKey(label: String, language: String? = null): KeyEnrolled =
        account.addKey(IdentityMfaWebAuthnEnrollOptions.Use.SECOND_FACTOR, label, language)

    /**
     * Add a passkey to sign in with ([signInWithPasskey]), which is not a second factor: it is
     * accepted wherever the Environment has passkey sign-in on. The system's prompt asks the person
     * to create one, and `label` names it ([listMfaFactors]; remove it with [removeMfaFactor]).
     * Needs a step-up proof. The person dismissing the prompt throws [CanopyError.Refused] with the
     * code `passkey_cancelled`; a device that cannot run it throws `passkey_failed`.
     */
    public suspend fun addSignInPasskey(label: String, language: String? = null): KeyEnrolled =
        account.addKey(IdentityMfaWebAuthnEnrollOptions.Use.SIGN_IN, label, language)

    /** Replace the person's recovery codes; the old ones stop working. Needs a step-up proof. */
    public suspend fun regenerateRecoveryCodes(language: String? = null): RecoveryCodes =
        account.regenerateRecoveryCodes(language)

    /** The devices that skip the second factor in this Environment. */
    public suspend fun listTrustedDevices(): List<TrustedDevice> = account.listTrustedDevices()

    /**
     * Stop one device skipping the second factor, by its `id`. The remembered device this client
     * keeps is kept, even when `id` names it: Canopy refuses it at the next sign-in, which asks for
     * the second factor.
     */
    public suspend fun revokeTrustedDevice(id: String) {
        account.revokeTrustedDevice(id)
    }

    /**
     * Stop every device skipping the second factor in this Environment, this one with them. Once
     * Canopy accepts it, the client forgets the remembered device it keeps, so its next sign-in
     * asks for the second factor; a refusal forgets nothing. The session is not touched.
     */
    public suspend fun revokeAllTrustedDevices() {
        account.revokeAllTrustedDevices()
    }

    // Step-up

    /** Prove the person again with the authenticator app's code, for the calls that ask for it. */
    public suspend fun stepUpWithTotp(code: String): StepUpHeld =
        account.stepUp(IdentityMfaStepUp.Factor.TOTP, code, null)

    /** Prove the person again with one of their recovery codes. */
    public suspend fun stepUpWithRecoveryCode(code: String): StepUpHeld =
        account.stepUp(IdentityMfaStepUp.Factor.RECOVERY_CODE, code, null)

    /** Prove the person again with their password. */
    public suspend fun stepUpWithPassword(password: String): StepUpHeld =
        account.stepUp(IdentityMfaStepUp.Factor.PASSWORD, null, password)

    /** Email a code that [stepUpWithEmailCode] takes. */
    public suspend fun sendStepUpEmailCode(language: String? = null) {
        account.sendStepUpEmailCode(language)
    }

    /** Prove the person again with the code [sendStepUpEmailCode] emailed. */
    public suspend fun stepUpWithEmailCode(code: String): StepUpHeld =
        account.stepUp(IdentityMfaStepUp.Factor.EMAIL_CODE, code, null)

    /**
     * Prove the person again with a security key or passkey: the system's prompt asks for one of
     * the keys Canopy names. The person dismissing the prompt, or holding no key that answers,
     * throws [CanopyError.Refused] with the code `passkey_cancelled`; a device that cannot run it
     * throws `passkey_failed`.
     */
    public suspend fun stepUpWithPasskey(): StepUpHeld = account.stepUpWithPasskey()

    /**
     * Whether a step-up proof is held now. It is held in memory only, until it expires, the person
     * signs out or the session ends.
     */
    public suspend fun hasStepUp(): Boolean = account.hasStepUp()

    /** Forget the step-up proof held. */
    public suspend fun clearStepUp() {
        account.clearStepUp()
    }

    // Single sign-on and social sign-in

    /**
     * Whether `email`'s domain signs in through an organization's identity provider, and the
     * connection to send the person to.
     */
    public suspend fun resolveSso(email: String): SsoRoute = login.resolveSso(email)

    /**
     * The address that starts a single sign-on through the connection [resolveSso] named. A fresh
     * `state` is kept for its return, with `organization` (its id, to start the session inside it)
     * and a PKCE verifier, whose S256 challenge the address carries; [start] sends the verifier to
     * redeem the return, so only this client can. Open the address in a Custom Tab yourself, then
     * pass the address it comes back to to [start]; or call [signInWithSso], which does both.
     *
     * @param returnUrl Where Canopy sends the person back: one of the Environment's SSO return
     *   URLs, exactly, such as `com.example.app:/sso`.
     * @param language The language Canopy's pages are shown in; a person the sign-in creates keeps
     *   it.
     */
    public suspend fun ssoSignInUrl(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String? = null,
        language: String? = null,
    ): String = login.ssoSignInUrl(connectionId, type, returnUrl, organization, language)

    /**
     * The address that starts a sign-in with a social provider, by its `slug` from the
     * configuration's `socialProviders`, kept and finished as [ssoSignInUrl]'s is.
     */
    public suspend fun socialSignInUrl(
        provider: String,
        returnUrl: String,
        organization: String? = null,
        language: String? = null,
    ): String = login.socialSignInUrl(provider, returnUrl, organization, language)

    /**
     * Sign in through an organization's identity provider in a Custom Tab: open [ssoSignInUrl],
     * then finish with [start]. Throws [CanopyError.Cancelled] when the person closes the tab, and
     * [CanopyError.UnsupportedRedirectUri] when `returnUrl` cannot receive the answer.
     */
    public suspend fun signInWithSso(
        connectionId: String,
        type: SsoType,
        returnUrl: String,
        organization: String? = null,
        language: String? = null,
    ): DirectSignInResult =
        login.openAndFinish(
            ssoSignInUrl(connectionId, type, returnUrl, organization, language),
            returnUrl,
        )

    /**
     * Sign in with a social provider in a Custom Tab: open [socialSignInUrl], then finish with
     * [start]. Throws as [signInWithSso] does.
     */
    public suspend fun signInWithSocial(
        provider: String,
        returnUrl: String,
        organization: String? = null,
        language: String? = null,
    ): DirectSignInResult =
        login.openAndFinish(
            socialSignInUrl(provider, returnUrl, organization, language),
            returnUrl,
        )

    // Linked social accounts

    /** The social accounts linked to the person. */
    public suspend fun listLinkedAccounts(): List<LinkedAccount> = account.listLinkedAccounts()

    /**
     * Unlink a social account, by its `id`. A person with a password sends it; one without gives a
     * step-up first. The last way in is never removed.
     */
    public suspend fun unlinkSocialAccount(id: String, currentPassword: String? = null) {
        account.unlinkSocialAccount(id, currentPassword)
    }

    /**
     * Start linking a social provider to the signed-in person and return the address to open. A
     * person with a password sends it as `currentPassword`; one without gives a step-up first. The
     * address comes back to `returnUrl` (one of the Environment's SSO return URLs), which [start]
     * finishes as [DirectSignInResult.Linked].
     */
    public suspend fun socialLinkUrl(
        provider: String,
        returnUrl: String,
        currentPassword: String? = null,
    ): String = account.socialLinkUrl(provider, returnUrl, currentPassword)

    /**
     * Link a social provider to the signed-in person in a Custom Tab: open [socialLinkUrl], then
     * finish with [start]. Throws as [signInWithSso] does.
     */
    public suspend fun linkSocialAccount(
        provider: String,
        returnUrl: String,
        currentPassword: String? = null,
    ): DirectSignInResult = account.linkSocialAccount(provider, returnUrl, currentPassword)
}

/** The session and the Direct API modules over it, made in the order they need each other. */
private class DirectWiring(
    configuration: DirectConfiguration,
    store: TokenStore,
    stateStore: TokenStore,
    transport: HttpTransport,
    authenticator: WebAuthenticator,
    passkeys: PasskeyAuthenticator,
    clock: SessionClock,
    random: RandomSource,
    dispatcher: CoroutineDispatcher,
    onSessionEnd: ((CanopyError) -> Unit)?,
) {
    private val api = DirectApi(configuration, transport)

    val session: Session =
        Session(
            apiOrigin = configuration.baseUrl,
            store = store,
            refresher = DirectRefresher(api),
            persistence = SessionPersistence.REFRESH_TOKEN,
            transport = transport,
            clock = clock,
            dispatcher = dispatcher,
            scope = CoroutineScope(SupervisorJob() + dispatcher),
            onSessionEnd = onSessionEnd,
        )

    val login: DirectLogin =
        DirectLogin(
            configuration,
            api,
            session,
            DirectState(stateStore, clock),
            authenticator,
            passkeys,
            random,
            clock,
        )
}
