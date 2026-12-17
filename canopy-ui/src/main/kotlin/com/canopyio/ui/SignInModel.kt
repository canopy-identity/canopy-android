package com.canopyio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectSignInResult
import com.canopyio.EmailVerificationLink
import com.canopyio.InvitationInfo
import com.canopyio.PasswordResetLink
import com.canopyio.SessionSnapshot
import com.canopyio.SignInStep
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The form's state and every action it takes, over [SignInCalls]: it loads the configuration, the
 * words and the look, moves between screens as the web form does, and reports the outcome. The
 * views read its state and call [perform]; nothing here draws. Its state is Compose snapshot state,
 * read by the views as it changes and by the tests as plain values.
 *
 * @param scope where its requests run: the view model's, on the main thread.
 * @param restored the sign-in screen and address saved before the process was ended, to open on.
 */
internal class SignInModel(
    private val scope: CoroutineScope,
    internal val calls: SignInCalls,
    private var start: CanopySignInStart = CanopySignInStart.SignIn,
    var options: CanopySignInOptions = CanopySignInOptions(),
    platform: FormPlatform = FormPlatform.current(),
    private val deviceLanguages: List<String> = emptyList(),
    private val missingReturnUrl: (String) -> Unit = {},
    /**
     * Opens an `otpauth://` link in the app that handles it, saying whether one did: the view's,
     * which starts an intent for it.
     */
    var openUrl: suspend (String) -> Boolean = { false },
    var onOutcome: (CanopySignInOutcome) -> Unit = {},
    private var restored: Restored? = null,
) {
    /** What the form draws before it has a screen, and once it has one. */
    sealed class Phase {
        data object Loading : Phase()

        data class Failed(val failure: LoadFailure) : Phase()

        data object Ready : Phase()
    }

    /**
     * What survives the process being ended: the screen, and what was typed that is not a secret
     * (the address, the names and the answers). No password, code or token is ever saved, so a
     * screen that holds one is not saved at all: an emailed link is read again from the start the
     * app passes, and a held sign-in is signed into again.
     */
    data class Restored(
        val screen: SavedScreen,
        val email: String,
        val firstName: String = "",
        val lastName: String = "",
        val profile: Map<String, String> = emptyMap(),
    )

    /** A screen as it is saved for the process being ended. */
    sealed class SavedScreen {
        /** The sign-in screen, as it was. */
        data class Login(val page: LoginPage) : SavedScreen()

        /** The screen signing up opens on. */
        data object SignUp : SavedScreen()

        /** The emailed code that verifies the address. */
        data class VerifyFirst(val reason: VerifyFirstPage.Reason) : SavedScreen()

        data object ForgotPassword : SavedScreen()

        /** The reset by an emailed code, before or after the password changed. */
        data class ResetPasswordCode(val updated: Boolean) : SavedScreen()
    }

    var phase: Phase by mutableStateOf(Phase.Loading)
        private set

    var state: SignInState? by mutableStateOf(null)
        private set

    var activity: Activity? by mutableStateOf(null)
        private set

    var fields: FormFields by mutableStateOf(FormFields())
        internal set

    /** Raised each time a screen is drawn anew or an action ends, which moves focus. */
    var focusRequest: Int by mutableIntStateOf(0)
        private set

    var config: DirectAuthConfig? by mutableStateOf(null)
        private set

    var words: Words? by mutableStateOf(null)
        private set

    var theme: DirectAuthTheme? by mutableStateOf(null)
        private set

    /** What the device and the app let the form offer; passkeys are withdrawn when refused. */
    var platform: FormPlatform by mutableStateOf(platform)
        private set

    /** Who the client holds a session for, as the invitation screen names them. */
    var signedInEmail: String? by mutableStateOf(null)
        private set

    /** Called with what to save each time the screen or the address changes. */
    var onSave: ((Restored?) -> Unit)? = null

    private var reportedFailure = false
    private var loaded = false
    private var lookups = 0
    private var lookUpDue = false
    private var lookedUp: String? = null
    private var actedOn: SignInPage? = null
    private var rereading = false
    private var check: Job? = null

    /** The lookup out, for the tests to wait on. */
    internal var lookupJob: Job? = null
        private set

    val busy: Boolean
        get() = activity != null

    val flow: SignInFlow?
        get() {
            val config = config ?: return null
            val words = words ?: return null

            return SignInFlow(config, words, platform, options.returnUrl != null)
        }

    /**
     * The describers over what was loaded and typed. The request out shows busy only on the screen
     * it was made from: a screen it led to is drawn ready, though nothing on it runs until the
     * request ends.
     */
    val screens: Screens?
        get() = flow?.let {
            Screens(
                it,
                fields,
                activity?.takeIf { state?.page == actedOn },
                options.showsCancel,
                signedInEmail,
            )
        }

    /** The screen drawn now, or `null` while loading. */
    val content: ScreenContent?
        get() =
            when (val phase = phase) {
                Phase.Loading -> null
                is Phase.Failed -> phase.failure.content(options.showsCancel)
                Phase.Ready -> state?.let { screens?.describe(it) }
            }

    /**
     * What the system's back runs on the screen drawn now: its way back, the link drawn with the
     * back arrow, or `null` when it has none and back is the app's.
     */
    val backAction: FormAction?
        get() = content?.backAction

    val language: String?
        get() = words?.text?.language

    // Loading

    /** Opens the form at `start`: loads it the first time, else starts over there. */
    suspend fun begin(start: CanopySignInStart) {
        this.start = start

        val flow = flow

        if (!loaded || flow == null) {
            load()

            return
        }

        fields = FormFields()

        try {
            signedInEmail = heldEmail()
            go(arrival(flow))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            fail(error)
        }
    }

    /**
     * Reads the configuration, then the words and the look together, and opens the first screen.
     */
    suspend fun load() {
        phase = Phase.Loading

        try {
            val config = calls.getConfig()
            val language =
                chooseLanguage(
                    options.language,
                    config.languages,
                    config.defaultLanguage,
                    deviceLanguages,
                )
            val (text, theme) =
                coroutineScope {
                    val text = async { calls.getText(language) }
                    val theme = async { calls.getTheme() }

                    text.await() to theme.await()
                }

            this.config = config
            words = Words(text)
            this.theme = theme
            loaded = true
            checkReturnUrl(config)

            val flow = flow ?: return

            signedInEmail = heldEmail()

            val opening = arrival(flow)

            phase = Phase.Ready
            go(opening)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            fail(error)
        }
    }

    /** Loads the form again after its first load failed. */
    suspend fun retry() {
        if (phase !is Phase.Failed) {
            return
        }

        load()
    }

    /** Shows the form's words in `requested`, on the screen it is on, when it changed. */
    suspend fun changeLanguage(requested: String?) {
        val config = config ?: return
        val words = words ?: return
        val chosen =
            chooseLanguage(requested, config.languages, config.defaultLanguage, deviceLanguages)

        if (!loaded || chosen == words.text.language) {
            return
        }

        val text =
            try {
                calls.getText(chosen)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // The words shown stay: a language that could not be read is not worth an alert.
                return
            }

        this.words = Words(text)
    }

    private fun fail(error: Throwable) {
        val failure =
            error as? CanopyError
                ?: CanopyError.Refused(
                    "server_error",
                    // Its kind alone: an exception's message can hold what it was reading.
                    "Failed with ${error.javaClass.name}.",
                    null,
                    null,
                    null,
                )
        val words = words

        phase =
            Phase.Failed(
                LoadFailure(
                    error = failure,
                    message = words?.get(WordingKey.COMMON_GENERIC_ERROR) ?: FallbackWords.MESSAGE,
                    retry = words?.get(WordingKey.CAPTCHA_RELOAD) ?: FallbackWords.RETRY,
                    cancel = words?.get(WordingKey.COMMON_CANCEL) ?: FallbackWords.CANCEL,
                    footer = FormFooter.of(config?.branding, words),
                )
            )

        if (!reportedFailure) {
            reportedFailure = true
            onOutcome(CanopySignInOutcome.Failed(failure))
        }
    }

    /** Who the client holds a session for, from its snapshot: no request is made. */
    private suspend fun heldEmail(): String? {
        val snapshot = calls.getSnapshot()

        return if (snapshot.status == SessionSnapshot.Status.SIGNED_IN) snapshot.identity?.email
        else null
    }

    /**
     * The first screen: the one saved before the process ended; else an emailed link the app was
     * opened with, asked about first so a spent or refused one says so before anyone presses
     * anything; else the one `start` opens on. A link's page with no token is a link nobody issued,
     * answered as an invalid one. An invitation link is read, with the session held now.
     */
    private suspend fun arrival(flow: SignInFlow): SignInState {
        val saved = restored

        restored = null

        if (saved != null) {
            fields =
                FormFields(
                    email = saved.email,
                    firstName = saved.firstName,
                    lastName = saved.lastName,
                    profile = saved.profile,
                )

            return when (val screen = saved.screen) {
                is SavedScreen.Login -> SignInState(SignInPage.Login(screen.page))
                SavedScreen.SignUp -> flow.opening(CanopySignInStart.SignUp)
                is SavedScreen.VerifyFirst ->
                    SignInState(SignInPage.VerifyFirst(VerifyFirstPage(saved.email, screen.reason)))
                SavedScreen.ForgotPassword -> SignInState(SignInPage.ForgotPassword)
                is SavedScreen.ResetPasswordCode ->
                    SignInState(
                        SignInPage.ResetPasswordCode(
                            ResetPasswordCodePage(saved.email, updated = screen.updated)
                        )
                    )
            }
        }

        val link = start as? CanopySignInStart.Link ?: return flow.opening(start)

        return linkArrival(flow, LinkParts.of(link.url))
    }

    /** An emailed link's screen: asked about without spending it. */
    private suspend fun linkArrival(flow: SignInFlow, link: LinkParts): SignInState {
        val token = link.token

        return when (link.page) {
            LinkParts.VERIFY_EMAIL ->
                if (token.isEmpty())
                    SignInState(
                        SignInPage.VerifyEmail(VerifyEmailPage("", VerifyEmailPage.Outcome.INVALID))
                    )
                else verifyLinkArrival(flow, token)
            LinkParts.RESET_PASSWORD ->
                if (token.isEmpty())
                    SignInState(
                        SignInPage.ResetPassword(
                            ResetPasswordPage(
                                "",
                                ResetPasswordPage.Outcome.Refused(LinkRefusal.INVALID),
                            )
                        )
                    )
                else resetLinkArrival(flow, token)
            LinkParts.ACCEPT_INVITE ->
                if (token.isEmpty())
                    SignInState(
                        SignInPage.AcceptInvite(
                            AcceptInvitePage("", refusal = InviteRefusal.INVALID)
                        )
                    )
                else readInvitation(token)
            else -> flow.opening(CanopySignInStart.SignIn)
        }
    }

    private suspend fun verifyLinkArrival(flow: SignInFlow, token: String): SignInState =
        try {
            val outcome =
                when (calls.checkEmailVerificationLink(token).state) {
                    EmailVerificationLink.State.VALID -> null
                    EmailVerificationLink.State.VERIFIED -> VerifyEmailPage.Outcome.ALREADY
                    EmailVerificationLink.State.EXPIRED -> VerifyEmailPage.Outcome.EXPIRED
                    EmailVerificationLink.State.REPLACED -> VerifyEmailPage.Outcome.REPLACED
                    else -> VerifyEmailPage.Outcome.INVALID
                }

            SignInState(SignInPage.VerifyEmail(VerifyEmailPage(token, outcome)))
        } catch (refused: CanopyError.Refused) {
            SignInState(SignInPage.VerifyEmail(VerifyEmailPage(token)), flow.refusal(refused))
        }

    private suspend fun resetLinkArrival(flow: SignInFlow, token: String): SignInState =
        try {
            val outcome =
                when (calls.checkPasswordResetLink(token).state) {
                    PasswordResetLink.State.VALID -> null
                    PasswordResetLink.State.EXPIRED ->
                        ResetPasswordPage.Outcome.Refused(LinkRefusal.EXPIRED)
                    PasswordResetLink.State.USED ->
                        ResetPasswordPage.Outcome.Refused(LinkRefusal.USED)
                    PasswordResetLink.State.REPLACED ->
                        ResetPasswordPage.Outcome.Refused(LinkRefusal.REPLACED)
                    else -> ResetPasswordPage.Outcome.Refused(LinkRefusal.INVALID)
                }

            SignInState(SignInPage.ResetPassword(ResetPasswordPage(token, outcome)))
        } catch (refused: CanopyError.Refused) {
            SignInState(SignInPage.ResetPassword(ResetPasswordPage(token)), flow.refusal(refused))
        }

    // Moving between screens

    fun open(start: CanopySignInStart) {
        val flow = flow ?: return

        if (busy) {
            return
        }

        go(flow.opening(start))
    }

    fun showLogin(view: LoginView) {
        if (busy) {
            return
        }

        go(SignInState(SignInPage.Login(LoginPage(view))))
    }

    fun useDifferentEmail() {
        val flow = flow ?: return

        if (busy) {
            return
        }

        fields = fields.copy(email = "")
        go(flow.opening(CanopySignInStart.SignIn))
    }

    fun changeEmailForCode() {
        val page = (state?.page as? SignInPage.Login)?.page ?: return

        if (busy) {
            return
        }

        go(SignInState(SignInPage.Login(LoginPage(LoginView.CODE, signupView = page.signupView))))
    }

    fun showForgotPassword() {
        if (busy) {
            return
        }

        go(SignInState(SignInPage.ForgotPassword))
    }

    fun toggleSsoRecovery() {
        val state = state ?: return
        val page = (state.page as? SignInPage.Login)?.page ?: return

        if (busy || page.view != LoginView.SSO) {
            return
        }

        go(
            SignInState(
                SignInPage.Login(page.copy(ssoRecoveryOpen = !page.ssoRecoveryOpen)),
                state.alert,
            ),
            redrawn = false,
        )
    }

    fun cancel() {
        onOutcome(CanopySignInOutcome.Cancelled)
    }

    /**
     * Moves to `next`. A new screen keeps only the address typed and tells the app; a screen drawn
     * anew takes focus again and looks the typed address up.
     */
    fun go(next: SignInState, redrawn: Boolean = true) {
        val previous = state

        if (previous != null && previous.screen != next.screen) {
            fields = fields.keepOnlyEmail()
        }

        val invitation = next.page as? SignInPage.AcceptInvite
        val invite = invitation?.page?.invite

        // The address an invitation screen shows, read-only, is the invitation's own, on every
        // draw: a screen kept only the address typed before it, and a re-read may be another
        // invitation.
        if (invite != null) {
            fields = fields.copy(email = invite.email)
        }

        // The name a factor is set up under starts as the method's own, as the web form fills it.
        val enroll = next.page as? SignInPage.MfaEnroll

        if (enroll != null && previous?.screen != next.screen) {
            fields = fields.copy(factorLabel = defaultFactorLabel(enroll.page.active))
        }

        // A new person's names start as the invitation names them, on opening its screen.
        if (
            invite != null &&
                invite.intent == InvitationInfo.Intent.ACTIVATE &&
                inviteToken(previous) != invitation.page.token
        ) {
            fields = fields.copy(firstName = invite.firstName, lastName = invite.lastName)
        }

        state = next
        save()

        if (previous?.screen != next.screen) {
            options.onScreenChange?.invoke(next.screen)
        }

        if (redrawn) {
            focusRequest += 1
            lookUpDue = takesEmail(next)
            startDueLookup()
        }

        if (invitation != null) {
            checkSessionAfterDraw()
        }
    }

    /** The person typed `value` into the field `key`; a mark on that field clears. */
    fun edit(key: FieldKey, value: String) {
        if (fields[key] == value) {
            return
        }

        fields = fields.with(key, value)

        if (
            key !is FieldKey.Password && key !is FieldKey.ConfirmPassword && key !is FieldKey.Code
        ) {
            save()
        }

        val current = state ?: return

        if (current.invalid.isEmpty()) {
            return
        }

        val kept = current.invalid.filter { it.key != key }

        if (kept != current.invalid) {
            state = current.copy(invalid = kept)
        }
    }

    private fun save() {
        val page = state?.page
        val hold = (page as? SignInPage.FinishProfile)?.page?.hold
        val screen =
            when (page) {
                is SignInPage.Login -> SavedScreen.Login(page.page.copy(narrowing = null))
                is SignInPage.Register -> SavedScreen.SignUp
                is SignInPage.VerifyFirst -> SavedScreen.VerifyFirst(page.page.reason)
                SignInPage.ForgotPassword -> SavedScreen.ForgotPassword
                is SignInPage.ResetPasswordCode -> SavedScreen.ResetPasswordCode(page.page.updated)
                // The hold's token is a secret: signing in again is the way back to it.
                is SignInPage.FinishProfile ->
                    SavedScreen.Login(LoginPage(flow?.openingView() ?: LoginView.PASSWORD))
                // A challenge or a setup holds its token, which is never saved: signing in again,
                // with the address filled in, is the way back to it.
                is SignInPage.MfaChallenge,
                is SignInPage.MfaEnroll ->
                    SavedScreen.Login(LoginPage(flow?.openingView() ?: LoginView.PASSWORD))
                // The recovery codes are shown once and never saved; the session they came with
                // is the client's to restore.
                else -> null
            }
        val email =
            when (page) {
                is SignInPage.VerifyFirst -> page.page.email
                is SignInPage.ResetPasswordCode -> page.page.email
                else -> hold?.identity?.email ?: fields.email
            }
        val typed = page is SignInPage.Register

        onSave?.invoke(
            screen?.let {
                Restored(
                    it,
                    email,
                    if (typed) fields.firstName else "",
                    if (typed) fields.lastName else "",
                    if (typed) fields.profile else emptyMap(),
                )
            }
        )
    }

    // The ways an address's organization allows

    /** Looks the typed address up, and narrows the screen to the ways its organization allows. */
    suspend fun lookUp() {
        val asked = state ?: return

        if (phase != Phase.Ready || !takesEmail(asked)) {
            return
        }

        val email = fields.email.trim()

        if (email.isEmpty()) {
            return
        }

        lookups += 1
        lookedUp = email

        val mine = lookups
        val route =
            try {
                calls.resolveSso(email)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // A lookup that fails narrows nothing: every way stays offered, as on the web.
                return
            }

        if (mine != lookups || state != asked || busy) {
            return
        }

        val outcome = screens?.applyAllowedMethods(route, email, asked) ?: return

        outcome.email?.let { fields = fields.copy(email = it) }
        go(outcome.state, outcome.redrawn)
    }

    /** The email field lost focus: look its address up, unless it was looked up already. */
    fun emailLeft() {
        val shown = state ?: return

        if (!takesEmail(shown)) {
            return
        }

        val email = fields.email.trim()

        if (email.isEmpty() || email == lookedUp) {
            return
        }

        lookUpDue = true
        startDueLookup()
    }

    private fun startDueLookup() {
        if (!lookUpDue || busy || phase != Phase.Ready) {
            return
        }

        lookUpDue = false
        lookupJob = scope.launch { lookUp() }
    }

    private fun takesEmail(state: SignInState): Boolean {
        val page = (state.page as? SignInPage.Login)?.page ?: return false

        return page.view == LoginView.PASSWORD || (page.view == LoginView.CODE && !page.otpSent)
    }

    // Running an action

    /**
     * Runs `task` as the one request out, with `action`'s button busy: a refusal it does not handle
     * shows in the alert slot, the secrets typed are forgotten (the code too, unless `keepsCode`),
     * and focus moves again. Nothing runs while another request is out.
     */
    suspend fun act(
        action: FormAction,
        keepsCode: () -> Boolean = { false },
        task: suspend () -> Unit,
    ) {
        val flow = flow ?: return

        if (busy || phase != Phase.Ready) {
            return
        }

        activity = Activity(action)
        actedOn = state?.page

        try {
            task()
        } catch (cancelled: CancellationException) {
            activity = null
            actedOn = null

            throw cancelled
        } catch (error: Throwable) {
            state = state?.copy(alert = flow.refusal(error))
        }

        fields = if (keepsCode()) fields.forgetPasswords() else fields.forgetSecrets()
        activity = null
        actedOn = null
        focusRequest += 1
        startDueLookup()
    }

    /**
     * Whether the fields drawn for `action` hold what it needs. When they do not, each one that
     * does not is marked and focus moves to the first, as the browser's checks stop a form.
     */
    fun inputsPass(action: FormAction): Boolean {
        val current = state ?: return false

        if (busy || phase != Phase.Ready) {
            return false
        }

        val rules = content?.rules(action, fields) ?: emptyList()
        val invalid = InputRule.check(rules, action)

        if (current.invalid != invalid) {
            state = current.copy(invalid = invalid)
        }

        if (invalid.isNotEmpty()) {
            focusRequest += 1
        }

        return invalid.isEmpty()
    }

    /** Moves to the step's screen, after doing what the step asks on the way. */
    suspend fun apply(step: FlowStep) {
        when (val effect = step.effect) {
            FlowEffect.None -> go(step.state)
            is FlowEffect.ResendVerification -> {
                calls.resendVerificationEmail(effect.email, language)
                go(step.state)
            }
            is FlowEffect.ReportSignedIn -> {
                fields = FormFields()
                go(step.state)
                onOutcome(
                    CanopySignInOutcome.SignedIn(
                        effect.step.identity,
                        effect.step.mfaEnrollmentPending,
                    )
                )
            }
        }
    }

    fun afterStep(step: SignInStep, email: String?, fromSignUp: Boolean = false): FlowStep? =
        flow?.afterStep(
            step,
            email,
            fromSignUp = fromSignUp,
            verifyShown = SignInFlow.verifyShown(state),
        )

    /** A CAPTCHA solution, when the Environment asks for one on signing up or signing in. */
    suspend fun captcha(signUp: Boolean = false): String? {
        val config = config ?: return null

        if (!(if (signUp) config.requireCaptchaSignup else config.requireCaptchaLogin)) {
            return null
        }

        activity = activity?.copy(solvingCaptcha = true)

        try {
            return calls.solveCaptcha()
        } finally {
            activity = activity?.copy(solvingCaptcha = false)
        }
    }

    // Dispatching

    /** Runs what a control does. */
    fun perform(action: FormAction) {
        when (action) {
            FormAction.OpenSignIn -> open(CanopySignInStart.SignIn)
            FormAction.OpenSignUp -> open(CanopySignInStart.SignUp)
            is FormAction.ShowLogin -> showLogin(action.view)
            FormAction.ShowForgotPassword -> showForgotPassword()
            FormAction.UseDifferentEmail -> useDifferentEmail()
            FormAction.ChangeEmailForCode -> changeEmailForCode()
            FormAction.ToggleSsoRecovery -> toggleSsoRecovery()
            FormAction.Cancel -> cancel()
            FormAction.LeftEmail -> emailLeft()
            FormAction.SignOutOfProfile -> signOutOfProfile()
            FormAction.UseInvitePassword -> useInvitePassword()
            FormAction.SignInFromInvitation -> signInFromInvitation()
            is FormAction.ChooseFactor -> chooseFactor(action.factor)
            is FormAction.ChooseEnrollFactor -> chooseEnrollFactor(action.factor)
            // The views move focus, copy and offer the share sheet themselves.
            is FormAction.Focus,
            is FormAction.Copy,
            is FormAction.Share -> Unit
            else -> scope.launch { run(action) }
        }
    }

    /** Runs an action that sends a request. */
    suspend fun run(action: FormAction) {
        when (action) {
            FormAction.RetryLoad -> retry()
            FormAction.SignInWithPassword -> signInWithPassword()
            FormAction.RequestCode,
            FormAction.ResendCode -> requestCode()
            FormAction.SubmitCode -> submitCode()
            FormAction.ContinueWithSso -> continueWithSso()
            FormAction.SignInWithSsoRecoveryCode -> signInWithSsoRecoveryCode()
            FormAction.SignInWithPasskey -> signInWithPasskey()
            is FormAction.SignInWithProvider -> signInWithProvider(action.slug)
            FormAction.SubmitSignUp -> submitSignUp()
            FormAction.VerifyEmailCode -> verifyEmailCode()
            FormAction.ResendVerificationCode -> resendVerificationCode()
            FormAction.VerifyEmailLink -> verifyEmailLink()
            FormAction.ResendVerificationLink -> resendVerificationLink()
            FormAction.RequestPasswordReset -> requestPasswordReset()
            FormAction.ResendPasswordResetCode -> resendPasswordResetCode()
            FormAction.ResetPasswordWithCode -> resetPasswordWithCode()
            FormAction.ResetPasswordWithLink -> resetPasswordWithLink()
            FormAction.CompleteProfile -> completeProfile()
            FormAction.AcceptInvitation -> acceptInvitation()
            FormAction.SignOutForInvitation -> signOutForInvitation()
            FormAction.VerifyMfaCode -> verifyMfaCode()
            FormAction.SendMfaEmailCode,
            FormAction.ResendMfaEmailCode -> sendMfaEmailCode()
            FormAction.VerifyMfaWebAuthn -> verifyMfaWebAuthn()
            is FormAction.OpenAuthenticator -> openAuthenticator(action.url)
            FormAction.EnrollTotp -> enrollTotp()
            FormAction.EnrollWebAuthn -> enrollWebAuthn()
            FormAction.AcknowledgeRecoveryCodes -> acknowledgeRecoveryCodes()
            else -> perform(action)
        }
    }

    // Signing in

    suspend fun signInWithPassword() {
        if (state?.page !is SignInPage.Login) {
            return
        }

        val address = fields.email
        val password = fields.password

        if (!inputsPass(FormAction.SignInWithPassword)) {
            return
        }

        act(FormAction.SignInWithPassword) {
            val flow = flow ?: return@act

            try {
                val step =
                    calls.signInWithPassword(address, password, captcha(), options.organization)

                afterStep(step, address)?.let { apply(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                go(flow.loginRefused(error, address, LoginView.PASSWORD))
            }
        }
    }

    suspend fun requestCode() {
        val page = (state?.page as? SignInPage.Login)?.page ?: return
        val address = fields.email

        // Sending the code again is a form with only its button.
        if (!page.otpSent && !inputsPass(FormAction.RequestCode)) {
            return
        }

        act(if (page.otpSent) FormAction.ResendCode else FormAction.RequestCode) {
            val flow = flow ?: return@act

            try {
                calls.requestEmailCode(address, captcha(), language)
                go(SignInState(SignInPage.Login(page.copy(otpSent = true))))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                go(flow.loginRefused(error, address, LoginView.CODE))
            }
        }
    }

    suspend fun submitCode() {
        val page = (state?.page as? SignInPage.Login)?.page ?: return

        if (!page.otpSent) {
            return
        }

        val address = fields.email
        val code = fields.code

        if (!inputsPass(FormAction.SubmitCode)) {
            return
        }

        act(FormAction.SubmitCode) {
            val flow = flow ?: return@act

            try {
                val step = calls.signInWithEmailCode(address, code, options.organization)

                afterStep(step, address)?.let { apply(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                var next = flow.loginRefused(error, address, LoginView.CODE)
                val refused = (next.page as? SignInPage.Login)?.page

                // A refused code leaves the screen taking a code, as sent.
                if (refused != null && refused.view == LoginView.CODE) {
                    next = next.copy(page = SignInPage.Login(refused.copy(otpSent = true)))
                }

                go(next)
            }
        }
    }

    suspend fun continueWithSso() {
        val page = (state?.page as? SignInPage.Login)?.page ?: return

        if (page.view != LoginView.SSO) {
            return
        }

        val typed = fields.email

        if (!inputsPass(FormAction.ContinueWithSso)) {
            return
        }

        act(FormAction.ContinueWithSso) {
            val flow = flow ?: return@act

            try {
                val route = calls.resolveSso(typed)
                val connectionId = route.connectionId
                val type = route.type

                if (route.ssoAvailable && connectionId != null && type != null) {
                    // A connection of a kind this client cannot open says what any failure the
                    // form has no sentence for says.
                    val kind = com.canopyio.SsoType.entries.firstOrNull { it.rawValue == type }

                    if (kind == null) {
                        go(
                            SignInState(
                                SignInPage.Login(page.copy(ssoNotFound = false)),
                                flow.refusal(null),
                            )
                        )

                        return@act
                    }

                    signInWithSso(connectionId, kind, typed)

                    return@act
                }

                go(SignInState(SignInPage.Login(page.copy(ssoNotFound = true))))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                go(
                    SignInState(
                        SignInPage.Login(page.copy(ssoNotFound = false)),
                        flow.refusal(error),
                    )
                )
            }
        }
    }

    suspend fun signInWithSsoRecoveryCode() {
        val page = (state?.page as? SignInPage.Login)?.page ?: return

        if (page.view != LoginView.SSO) {
            return
        }

        val address = fields.email
        val code = fields.code

        if (!inputsPass(FormAction.SignInWithSsoRecoveryCode)) {
            return
        }

        act(FormAction.SignInWithSsoRecoveryCode) {
            val flow = flow ?: return@act

            try {
                val step = calls.signInWithSsoRecoveryCode(address, code)

                afterStep(step, address)?.let { apply(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                go(
                    SignInState(
                        SignInPage.Login(page.copy(ssoNotFound = false, ssoRecoveryOpen = true)),
                        flow.refusal(error),
                    )
                )
            }
        }
    }

    // Hand-offs: passkeys, social and single sign-on

    suspend fun signInWithPasskey() {
        if (state?.page !is SignInPage.Login) {
            return
        }

        act(FormAction.SignInWithPasskey) {
            val flow = flow ?: return@act

            try {
                val step = calls.signInWithPasskey(options.organization)

                afterStep(step, null)?.let { apply(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                withdrawPasskeysIfUnavailable(error)
                go(flow.passkeyRefused(error))
            }
        }
    }

    /**
     * Whether `error` says the Environment cannot run passkeys for this app; if so, the passkey
     * button is withdrawn from every screen.
     */
    fun withdrawPasskeysIfUnavailable(error: Throwable): Boolean {
        if ((error as? CanopyError)?.code != PASSKEYS_UNAVAILABLE) {
            return false
        }

        platform = FormPlatform(passkeys = false, webAuthn = false)

        return true
    }

    suspend fun signInWithProvider(slug: String) {
        val returnUrl = options.returnUrl ?: return

        if (state?.page !is SignInPage.Login) {
            return
        }

        act(FormAction.SignInWithProvider(slug)) {
            try {
                finish(
                    calls.signInWithSocial(slug, returnUrl, options.organization, language),
                    null,
                )
            } catch (_: CanopyError.Cancelled) {
                // The person closed the Custom Tab: they stay where they were.
            }
        }
    }

    private suspend fun signInWithSso(
        connectionId: String,
        type: com.canopyio.SsoType,
        email: String,
    ) {
        val returnUrl = options.returnUrl ?: return

        try {
            finish(
                calls.signInWithSso(connectionId, type, returnUrl, options.organization, language),
                email,
            )
        } catch (_: CanopyError.Cancelled) {
            // The person closed the Custom Tab: they stay where they were.
        }
    }

    private suspend fun finish(result: DirectSignInResult, email: String?) {
        when (result) {
            is DirectSignInResult.Step -> afterStep(result.step, email)?.let { apply(it) }
            is DirectSignInResult.Error -> throw result.error
            else -> Unit
        }
    }

    /** Says, once, that social and single sign-on are left out for want of a return address. */
    private fun checkReturnUrl(config: DirectAuthConfig) {
        if (
            options.returnUrl == null &&
                (config.ssoLoginEnabled || config.socialProviders.isNotEmpty())
        ) {
            missingReturnUrl(MISSING_RETURN_URL)
        }
    }

    // Following the session

    /**
     * Follows the client's session while the form is shown: each change reads an invitation again
     * when it was read for someone else. The view runs this while it is shown; it ends when the
     * view goes.
     */
    suspend fun followSession() {
        calls.changes().collect { sessionChanged() }
    }

    /** Waits for the check made after an invitation screen was drawn, if one is out. */
    suspend fun followingSettled() {
        while (true) {
            val job = check ?: return

            check = null
            job.join()
        }
    }

    /** Each invitation screen drawn asks whether it was read for the session held now. */
    private fun checkSessionAfterDraw() {
        if (rereading) {
            return
        }

        check?.cancel()
        check = scope.launch { sessionChanged() }
    }

    /**
     * An invitation read for one session while another is held now is read again, once, and shown;
     * a session that changes while it is read leads to one more read, and none is dropped. Only an
     * invitation for someone who already holds an account asks who is signed in, and nothing is
     * read while the session is still being restored.
     */
    internal suspend fun sessionChanged() {
        val asked = state ?: return
        val page = (asked.page as? SignInPage.AcceptInvite)?.page ?: return
        val invite = page.invite ?: return
        val holder =
            invite.intent == InvitationInfo.Intent.GRANT ||
                invite.intent == InvitationInfo.Intent.ADD_TO_APP

        if (page.refusal != null || page.accepted != null || !holder || busy || rereading) {
            return
        }

        val snapshot = calls.getSnapshot()

        if (snapshot.status == SessionSnapshot.Status.LOADING) {
            return
        }

        val held =
            if (snapshot.status == SessionSnapshot.Status.SIGNED_IN) snapshot.identity?.email
            else null

        if (held == page.readAs) {
            return
        }

        rereading = true

        val next =
            try {
                readInvitation(page.token)
            } catch (cancelled: CancellationException) {
                rereading = false

                throw cancelled
            } catch (_: Throwable) {
                // An invitation that cannot be read again leaves the one read on screen.
                null
            }

        rereading = false

        if (next == null) {
            return
        }

        if (state == asked && !busy) {
            go(next)

            return
        }

        // The screen moved on while this was read: ask again of what it shows now.
        sessionChanged()
    }

    /**
     * The invitation, read with the session held now, and who that was. A refusal names why it can
     * no longer be accepted, `invalid` when it names no reason of its own; an invitation that could
     * not be read at all is thrown. A session still being restored as the form opens decides who
     * the invitation is read as, so the read waits for it to settle.
     */
    internal suspend fun readInvitation(token: String): SignInState {
        if (calls.getSnapshot().status == SessionSnapshot.Status.LOADING) {
            withTimeoutOrNull(SESSION_SETTLE_MILLIS) {
                calls
                    .changes()
                    .onStart { emit(Unit) }
                    .first { calls.getSnapshot().status != SessionSnapshot.Status.LOADING }
            }
        }

        val readAs = heldEmail()

        signedInEmail = readAs

        return try {
            val invite = calls.getInvitation(token)

            SignInState(SignInPage.AcceptInvite(AcceptInvitePage(token, invite, readAs = readAs)))
        } catch (refused: CanopyError.Refused) {
            invitationRefused(
                token,
                null,
                SignInFlow.INVITE_REFUSALS[refused.code] ?: InviteRefusal.INVALID,
                refused,
            )
        }
    }

    companion object {
        /** How long reading an invitation waits for a session still being restored. */
        const val SESSION_SETTLE_MILLIS: Long = 10_000

        /** The token of the invitation `state` shows, if it shows one. */
        fun inviteToken(state: SignInState?): String? =
            (state?.page as? SignInPage.AcceptInvite)?.page?.token

        /**
         * An invitation refused, with the day its access ended when that is the reason, from the
         * date the refusal carries.
         */
        fun invitationRefused(
            token: String,
            invite: InvitationInfo?,
            refusal: InviteRefusal,
            error: CanopyError,
        ): SignInState {
            val ended =
                if (refusal == InviteRefusal.WINDOW_ENDED)
                    (error as? CanopyError.Refused)?.details?.effectiveTo
                else null

            return SignInState(
                SignInPage.AcceptInvite(
                    AcceptInvitePage(token, invite, refusal = refusal, endedAt = ended)
                )
            )
        }

        /** The refusal that says the Environment runs no passkeys for this app. */
        const val PASSKEYS_UNAVAILABLE: String = "auth.native_passkeys_unavailable"

        /** What the app's log is told when social or single sign-on has nowhere to come back to. */
        const val MISSING_RETURN_URL: String =
            "The Environment offers single sign-on or social sign-in, but CanopySignInOptions.returnUrl" +
                " is null, so those buttons are left out. Set returnUrl to one of the Environment's SSO" +
                " return URLs."
    }
}
