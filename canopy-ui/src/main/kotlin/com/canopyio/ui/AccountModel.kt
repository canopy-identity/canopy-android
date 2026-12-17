package com.canopyio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.canopyio.AccountSecurity
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthTheme
import com.canopyio.EmbeddedForm
import com.canopyio.SessionSnapshot
import java.util.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The account form's state and every action the person can take, over [AccountCalls], as the web
 * account form holds them: one state at a time, one request at a time, and the session followed so
 * the form says when it ended. The views read its state and call [perform]; nothing here draws. Its
 * state is Compose snapshot state, read by the views as it changes and by the tests as plain
 * values.
 *
 * @param scope where its requests run: the view model's, on the main thread.
 * @param restored the tab saved before the process was ended, to open on.
 */
internal class AccountModel(
    private val scope: CoroutineScope,
    internal val calls: AccountCalls,
    var options: CanopyAccountOptions = CanopyAccountOptions(),
    platform: FormPlatform = FormPlatform.current(),
    private val deviceLanguages: List<String> = emptyList(),
    /** The zone dates are written in: the device's own. */
    val timeZone: TimeZone = TimeZone.getDefault(),
    /**
     * Opens an `otpauth://` link in the app that handles it, saying whether one did: the view's,
     * which starts an intent for it.
     */
    var openUrl: suspend (String) -> Boolean = { false },
    var onOutcome: (CanopyAccountOutcome) -> Unit = {},
    private var restored: CanopyAccountStart? = null,
) {
    /** What the form draws before it has a screen, and once it has one. */
    sealed class Phase {
        data object Loading : Phase()

        data class Failed(val failure: LoadFailure) : Phase()

        data object Ready : Phase()
    }

    var phase: Phase by mutableStateOf(Phase.Loading)
        private set

    /** The screen and what it shows, once loaded. */
    var state: AccountState? by mutableStateOf(null)
        private set

    /** The request out, if any: every action is refused until it is answered. */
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

    /** The security settings as last read, which the screens they open act on. */
    var data: AccountOverview? by mutableStateOf(null)
        private set

    /** Called with the tab to reopen on each time the screen changes, `null` once it ended. */
    var onSave: ((CanopyAccountStart?) -> Unit)? = null

    /** Signing out everywhere, which ends this session on purpose. */
    internal var signingOut = false

    /**
     * The form is showing that the session ended, and has told the app. From then on nothing
     * changes the screen, the data or the tab saved: an answer still out when the session ended
     * (new recovery codes, a refusal, a profile read) arrives to a form that no longer shows it.
     */
    var ending = false
        private set

    /** The screen last reported to the app. */
    private var shown: CanopyAccountScreen? = null

    /**
     * The request out has moved to the screen that answers it. The web form draws that screen only
     * once the request is done, so it is never drawn busy: its fields and buttons arrive live, and
     * one pressed before the request ends does nothing, as [busy] still holds.
     */
    private var arrived by mutableStateOf(false)

    /** A request is out. */
    val busy: Boolean
        get() = activity != null

    /** The language the form is shown in, which the emails it sends are written in. */
    val language: String?
        get() = words?.text?.language

    /** The describers over what was loaded and typed, or `null` before the form has loaded. */
    val screens: AccountScreens?
        get() {
            val config = config ?: return null
            val words = words ?: return null

            return AccountScreens(
                config,
                words,
                fields,
                if (arrived) null else activity,
                platform,
                options.returnUrl != null,
                timeZone,
                data,
            )
        }

    /**
     * What the form draws now: nothing while it loads, the failure and Try again when the first
     * load failed, else the screen.
     */
    val content: ScreenContent?
        get() =
            when (val phase = phase) {
                Phase.Loading -> null
                is Phase.Failed -> phase.failure.content(false)
                Phase.Ready -> state?.let { screens?.describe(it) }
            }

    /**
     * What the system's back runs on the screen drawn now: its way back, "Back to Security
     * settings", or `null` when it has none and back is the app's.
     */
    val backAction: FormAction?
        get() = content?.backAction

    // Loading

    /**
     * Reads the configuration, then the account form's words and the look together, then the screen
     * the form opens on. A session that is over shows so; any other failure shows the failure and
     * Try again.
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
                    val text = async { calls.getText(language, EmbeddedForm.ACCOUNT) }
                    val theme = async { calls.getTheme() }

                    text.await() to theme.await()
                }

            this.config = config
            words = Words(text)
            this.theme = theme
            platform = platform.allowing(config)

            val opening = arrival()

            phase = Phase.Ready
            go(opening)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (SessionOver.ends(error)) {
                phase = Phase.Ready
                end(CanopyAccountOutcome.SESSION_ENDED)

                return
            }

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

    /**
     * Shows the words in `requested` when the Environment offers it, else in the device's first
     * language it offers, else in its default, keeping the screen where it is.
     */
    suspend fun changeLanguage(requested: String?) {
        val config = config ?: return
        val words = words ?: return
        val chosen =
            chooseLanguage(requested, config.languages, config.defaultLanguage, deviceLanguages)

        if (chosen == words.text.language) {
            return
        }

        val text =
            try {
                calls.getText(chosen, EmbeddedForm.ACCOUNT)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // The words shown stay: a language that could not be read is not worth an alert.
                return
            }

        this.words = Words(text)
    }

    /** One plain message and Try again, in the words held when there are any, else in English. */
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
                    message =
                        words?.get(WordingKey.COMMON_GENERIC_ERROR)
                            ?: FallbackWords.ACCOUNT_MESSAGE,
                    retry = FallbackWords.RETRY,
                    cancel = FallbackWords.CANCEL,
                    footer = FormFooter.of(config?.branding, words),
                )
            )
    }

    /**
     * The screen the form opens on, once the session is known: the session is restored first when
     * the client is still restoring it. A tab saved before the process was ended wins over the
     * screen the options name.
     */
    private suspend fun arrival(): AccountState {
        if (calls.getSnapshot().status == SessionSnapshot.Status.LOADING) {
            calls.start(null)
        }

        val tab = restored ?: options.initialScreen

        restored = null

        return if (tab == CanopyAccountStart.PROFILE) profilePage() else overview()
    }

    /** The security settings, read afresh, with the message `alert` writes from them. */
    suspend fun overview(alert: (AccountOverview) -> FormMessage? = { null }): AccountState {
        val read = coroutineScope {
            val security = async { calls.getSecurity() }
            val profile = async { calls.getProfile() }
            val factors = async { calls.listMfaFactors() }
            val devices = async { calls.listTrustedDevices() }
            val sessions = async { calls.listSessions(null, null) }
            val links = async { calls.listLinkedAccounts() }
            val page = sessions.await()

            AccountOverview(
                security = security.await(),
                profile = profile.await(),
                factors = factors.await(),
                devices = devices.await(),
                sessions = page.sessions,
                sessionsTotal = page.pagination.itemCount,
                links = links.await(),
            )
        }

        if (!ending) {
            data = read
        }

        return AccountState(AccountPage.Security(read), alert(read))
    }

    /** The profile, read afresh. */
    suspend fun profilePage(alert: FormMessage? = null): AccountState =
        AccountState(AccountPage.Profile(ProfilePage(calls.getProfile())), alert)

    // The session ending

    /**
     * Follows the client's session while the form is shown: one that was signed in and now is not
     * has ended, unless the person signed out everywhere here. The view runs this while it is
     * shown; it ends when the view goes.
     */
    suspend fun followSession() {
        var was = calls.getSnapshot().status

        calls.changes().collect {
            val now = calls.getSnapshot().status

            if (
                was == SessionSnapshot.Status.SIGNED_IN &&
                    now == SessionSnapshot.Status.SIGNED_OUT &&
                    !signingOut &&
                    words != null
            ) {
                end(CanopyAccountOutcome.SESSION_ENDED)
            }

            was = now
        }
    }

    /** Shows that the session has ended, and tells the app, once. */
    fun end(outcome: CanopyAccountOutcome) {
        if (ending) {
            return
        }

        data = null
        go(
            AccountState(
                if (outcome == CanopyAccountOutcome.SESSION_ENDED) AccountPage.Ended
                else AccountPage.SignedOut
            )
        )
        // Set once the ended page is shown: from here on go and redraw change nothing.
        ending = true
        onOutcome(outcome)
    }

    // Moving between screens

    /**
     * The name a method set up on `page` starts with, as sign-in's setup names it: an authenticator
     * app's and a security key's; a passkey's starts empty, for the person to say which device
     * holds it.
     */
    private fun defaultFactorLabel(page: AccountPage, words: Words?): String =
        when {
            words == null -> ""
            page is AccountPage.AddTotp -> words.get(WordingKey.MFA_ENROLL_TOTP_DEFAULT_NAME)
            page is AccountPage.AddWebAuthn && !page.passkey ->
                words.get(WordingKey.MFA_ENROLL_WEBAUTHN_DEFAULT_NAME)
            else -> ""
        }

    /**
     * Shows `next`. A new screen starts with nothing typed but a new method's name; the profile
     * opens on what is saved, unless `keepTyped` keeps what the person had after a refused save.
     */
    fun go(next: AccountState, keepTyped: Boolean = false) {
        if (ending) {
            return
        }

        val previous = state
        val profile = (next.page as? AccountPage.Profile)?.page
        val config = config
        val words = words

        if (profile != null && !keepTyped && config != null && words != null) {
            fields = ProfileForm(config, words, profile.profile).fields
        } else if ((previous == null || screen(previous) != screen(next)) && !keepTyped) {
            fields = FormFields(factorLabel = defaultFactorLabel(next.page, words))
        }

        arrived = busy
        state = next
        focusRequest += 1
        save()

        val name = screen(next)

        if (shown != name) {
            shown = name
            options.onScreenChange?.invoke(name)
        }
    }

    /**
     * The tab to reopen on after the process is ended: the profile, or the security settings for
     * every other screen, as a change screen's proof does not survive; nothing once it ended.
     */
    private fun save() {
        val tab =
            when (state?.page) {
                is AccountPage.Profile -> CanopyAccountStart.PROFILE
                AccountPage.Ended,
                AccountPage.SignedOut,
                null -> null
                else -> CanopyAccountStart.SECURITY
            }

        onSave?.invoke(tab)
    }

    /** The screen `state` is, by its web name. */
    fun screen(state: AccountState): CanopyAccountScreen =
        state.screen(data?.let { !it.security.canChangePassword } ?: false)

    /**
     * Shows `next` as it changed in place, keeping what is typed and where focus is, as the web
     * form's controls that change only what is shown.
     */
    fun redraw(next: AccountState) {
        if (ending) {
            return
        }

        state = next
    }

    /** Moves focus to the screen's focus target again, as a press that sends nothing does. */
    fun requestFocus() {
        focusRequest += 1
    }

    /** Shows `next` with no request: nothing happens while a request is out. */
    fun show(next: AccountState) {
        if (busy || ending) {
            return
        }

        go(next)
    }

    /**
     * The security settings or the profile, read afresh, leaving whatever was open; the step-up the
     * client holds is dropped on the way.
     */
    suspend fun goTo(tab: CanopyAccountStart, action: FormAction) {
        act(action) {
            calls.clearStepUp()
            go(if (tab == CanopyAccountStart.PROFILE) profilePage() else overview())
        }
    }

    /**
     * The screen a change opens, as the security settings route each row and button: adding proves
     * who it is first, with a second factor when the person holds one, else the first proof;
     * removing asks for the proof every time.
     */
    suspend fun open(change: AccountChange) {
        val data = data ?: return

        if (busy || ending) {
            return
        }

        when (change) {
            AccountChange.ChangeEmail -> show(AccountState(AccountPage.Email(EmailPage())))
            AccountChange.Password -> show(AccountState(AccountPage.Password(ChangeForm())))
            AccountChange.AddSignInPasskey,
            AccountChange.AddSecondFactor -> {
                calls.clearStepUp()
                show(
                    proving(
                        if (change == AccountChange.AddSignInPasskey) AccountPurpose.AddPasskey
                        else AccountPurpose.Add,
                        data,
                    )
                )
            }
            is AccountChange.RemoveFactor -> {
                val factor = data.factors.firstOrNull { it.id == change.id } ?: return

                show(
                    proving(
                        AccountPurpose.Remove(
                            factor.id,
                            factor.label,
                            passkey = !factor.countsAsSecondFactor,
                        ),
                        data,
                    )
                )
            }
            AccountChange.RegenerateCodes ->
                show(AccountState(AccountPage.StepUp(StepUpPage(AccountPurpose.Regenerate))))
            is AccountChange.Link -> {
                val name =
                    data.security.linkableSocialProviders
                        .firstOrNull { it.slug == change.slug }
                        ?.label ?: change.slug

                show(
                    AccountState(
                        AccountPage.Linked(LinkedPage(LinkedPage.Action.LINK, change.slug, name))
                    )
                )
            }
            is AccountChange.Unlink -> {
                val name = data.links.firstOrNull { it.id == change.id }?.label ?: ""

                show(
                    AccountState(
                        AccountPage.Linked(LinkedPage(LinkedPage.Action.UNLINK, change.id, name))
                    )
                )
            }
            AccountChange.SignOutEverywhere ->
                show(AccountState(AccountPage.Confirm(ConfirmKind.SIGN_OUT_EVERYWHERE)))
            AccountChange.StopTrustingDevices ->
                show(AccountState(AccountPage.Confirm(ConfirmKind.REVOKE_ALL_DEVICES)))
        }
    }

    /**
     * "Verify it's you" in front of `purpose`: with a second factor when the person holds one, else
     * the first proof.
     */
    private fun proving(purpose: AccountPurpose, data: AccountOverview): AccountState =
        if (proof(data.security) is AccountProof.Factors) {
            AccountState(AccountPage.StepUp(StepUpPage(purpose)))
        } else {
            AccountState(AccountPage.FirstProof(FirstProofPage(purpose)))
        }

    // Running an action

    /**
     * Runs `task` as the one request out, with `action`'s button busy: a second press while a
     * request is out does nothing, a session that ended on the way shows so, and any other error
     * keeps the screen and shows the refusal in its alert. Afterwards the passwords and the code
     * typed are forgotten, as the web form draws its fields again empty.
     */
    suspend fun act(action: FormAction, task: suspend () -> Unit) {
        val words = words ?: return

        if (busy || phase != Phase.Ready || ending) {
            return
        }

        activity = Activity(action)
        arrived = false

        try {
            task()
        } catch (cancelled: CancellationException) {
            activity = null
            arrived = false

            throw cancelled
        } catch (error: Throwable) {
            if (SessionOver.ends(error)) {
                activity = null
                arrived = false
                end(CanopyAccountOutcome.SESSION_ENDED)

                return
            }

            withdrawPasskeysIfUnavailable(error)

            if (!ending) {
                state = state?.copy(alert = words.refusal(error))
            }
        }

        fields = fields.forgetSecrets()
        activity = null
        arrived = false
        focusRequest += 1
    }

    /**
     * Whether `error` says the Environment cannot run passkeys for this app; if so, every passkey
     * and security key control is withdrawn.
     */
    fun withdrawPasskeysIfUnavailable(error: Throwable): Boolean {
        if ((error as? CanopyError)?.code != SignInModel.PASSKEYS_UNAVAILABLE) {
            return false
        }

        platform = FormPlatform(passkeys = false, webAuthn = false)

        return true
    }

    /**
     * Whether the inputs of `action`'s form pass the form's own checks. When one does not, nothing
     * is sent, the screen marks each failing input and focuses the first.
     */
    fun inputsPass(action: FormAction, rules: List<InputRule>): Boolean {
        val current = state ?: return false

        if (busy || phase != Phase.Ready) {
            return false
        }

        val invalid = InputRule.check(rules, action)

        if (current.invalid != invalid) {
            state = current.copy(invalid = invalid)
        }

        if (invalid.isNotEmpty()) {
            focusRequest += 1
        }

        return invalid.isEmpty()
    }

    /** Whether the inputs the screen draws in `action`'s form pass the form's own checks. */
    fun drawnInputsPass(action: FormAction): Boolean =
        inputsPass(action, content?.rules(action, fields) ?: emptyList())

    /**
     * The person typed `value` into the field `key`: a mark the input checks left on that field
     * goes, and the profile's save bar from then on says where the changes stand.
     */
    fun edit(key: FieldKey, value: String) {
        if (fields[key] == value) {
            return
        }

        fields = fields.with(key, value)

        var current = state ?: return
        val kept = current.invalid.filter { it.key != key }

        current = current.copy(invalid = kept)

        val profile = current.page as? AccountPage.Profile

        if (profile != null && !profile.page.edited) {
            current = current.copy(page = AccountPage.Profile(profile.page.copy(edited = true)))
        }

        if (current != state) {
            state = current
        }
    }

    // Sessions and devices

    /** Signs out one other session, then back to the security settings saying so. */
    suspend fun signOutSession(id: String) {
        act(FormAction.SignOutSession(id)) {
            calls.revokeSession(id)
            done(AccountWordingKey.NOTICE_SESSION_SIGNED_OUT)
        }
    }

    /** Stops trusting one device, then back to the security settings saying so. */
    suspend fun stopTrustingDevice(id: String) {
        act(FormAction.StopTrustingDevice(id)) {
            calls.revokeTrustedDevice(id)
            done(AccountWordingKey.NOTICE_DEVICE_REVOKED)
        }
    }

    // The profile

    /**
     * Saves the profile with the version read: refused fields show beside them with what was typed
     * kept; a profile changed elsewhere is read again, showing its current values, and says so; a
     * name now managed elsewhere is read again, read-only.
     */
    suspend fun saveProfile() {
        val page = (state?.page as? AccountPage.Profile)?.page ?: return
        val config = config ?: return
        val words = words ?: return
        val form = ProfileForm(config, words, page.profile)

        if (!inputsPass(FormAction.SaveProfile, form.rules(fields))) {
            return
        }

        val typed = fields

        act(FormAction.SaveProfile) {
            try {
                val next =
                    calls.updateProfile(
                        if (form.managed) null else typed.firstName.trim(),
                        if (form.managed) null else typed.lastName.trim(),
                        form.change(typed),
                        page.profile.version,
                    )

                go(AccountState(AccountPage.Profile(ProfilePage(next, saved = true))))
            } catch (refused: CanopyError) {
                when (refused.code) {
                    FIELDS_INVALID ->
                        go(
                            AccountState(
                                AccountPage.Profile(
                                    ProfilePage(page.profile, refused.signupFieldProblems)
                                )
                            ),
                            keepTyped = true,
                        )
                    VERSION_MISMATCH ->
                        go(
                            profilePage(
                                FormMessage(
                                    FormMessage.Tone.ERROR,
                                    words.get(AccountWordingKey.PROFILE_CONFLICT),
                                )
                            )
                        )
                    NAME_MANAGED -> go(profilePage())
                    else -> throw refused
                }
            }
        }
    }

    /** Puts back what is saved, with no request. */
    fun discardProfile() {
        val page = (state?.page as? AccountPage.Profile)?.page ?: return

        show(AccountState(AccountPage.Profile(ProfilePage(page.profile))))
    }

    // Dispatching

    /** Runs what a control does. */
    fun perform(action: FormAction) {
        when (action) {
            FormAction.DiscardProfile -> discardProfile()
            is FormAction.ChooseStepUpProof -> chooseStepUpProof(action.proof)
            FormAction.OpenSecurityKeySetup -> openSecurityKeySetup()
            // The views move focus, copy and offer the share sheet themselves.
            is FormAction.Focus,
            is FormAction.Copy,
            is FormAction.Share -> Unit
            else -> scope.launch { run(action) }
        }
    }

    /** Runs an action that may send a request. */
    suspend fun run(action: FormAction) {
        when (action) {
            FormAction.RetryLoad -> retry()
            is FormAction.ShowAccountTab -> goTo(action.tab, action)
            FormAction.BackToSecurity -> goTo(CanopyAccountStart.SECURITY, action)
            is FormAction.OpenChange -> open(action.change)
            is FormAction.SignOutSession -> signOutSession(action.id)
            is FormAction.StopTrustingDevice -> stopTrustingDevice(action.id)
            FormAction.SaveProfile -> saveProfile()
            FormAction.SendStepUpCode,
            FormAction.ResendStepUpCode -> sendStepUpCode(action)
            FormAction.SavePassword -> savePassword()
            FormAction.RequestEmailChange -> requestEmailChange()
            FormAction.ConfirmEmailChange -> confirmEmailChange()
            FormAction.SubmitLinked -> submitLinked()
            FormAction.ProveStepUp -> proveStepUp()
            FormAction.ProveWithPasskey -> proveWithPasskey()
            FormAction.SubmitFirstProof -> submitFirstProof()
            FormAction.StartAuthenticatorSetup -> startAuthenticatorSetup()
            is FormAction.OpenAuthenticator -> openAuthenticator(action.url)
            FormAction.VerifyAuthenticator -> verifyAuthenticator()
            is FormAction.AddKey -> addKey(action.passkey)
            FormAction.ContinueFromCodes -> continueFromCodes()
            FormAction.ConfirmChange -> confirmChange()
            FormAction.DiscardProfile,
            is FormAction.ChooseStepUpProof,
            FormAction.OpenSecurityKeySetup -> perform(action)
            else -> Unit
        }
    }

    companion object {
        /** The code a save refused for its fields carries. */
        const val FIELDS_INVALID: String = "auth.signup_fields_invalid"

        /** The code a save of a profile changed since it was read carries. */
        const val VERSION_MISMATCH: String = "version_mismatch"

        /** The code a save of a name now managed elsewhere carries. */
        const val NAME_MANAGED: String = "auth.name_managed"

        /** The proof the person gives before a change, from what they hold. */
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
    }
}
