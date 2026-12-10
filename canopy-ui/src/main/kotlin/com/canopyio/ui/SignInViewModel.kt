package com.canopyio.ui

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canopyio.CanopyDirectClient
import kotlinx.coroutines.cancelChildren

/**
 * Holds the form's model across configuration changes, and across the process being ended, in
 * `handle`: the screen, the address typed, and on the sign-up screen the names and answers.
 * Passwords, codes and the tokens of links are never saved.
 */
internal class SignInViewModel(
    private val handle: SavedStateHandle,
    private val languages: () -> List<String> = ::deviceLanguages,
) : ViewModel() {
    private var model: SignInModel? = null

    /**
     * Where the form was last opened, so a recomposition after a rotation does not open it again.
     */
    var startedAt: CanopySignInStart? = null

    /** The model, made the first time with `client`. */
    fun model(
        client: CanopyDirectClient,
        start: CanopySignInStart,
        options: CanopySignInOptions,
    ): SignInModel =
        model
            ?: SignInModel(
                    scope = viewModelScope,
                    calls = DirectSignInCalls(client),
                    start = start,
                    options = options,
                    deviceLanguages = languages(),
                    missingReturnUrl = { Log.w(TAG, it) },
                    restored = restored(),
                )
                .also { made ->
                    made.onSave = { save(it) }
                    model = made
                }

    /**
     * The form left composition for good: its requests are cancelled, its outcome goes nowhere, and
     * what was saved for the process being ended is dropped, so the next form starts fresh.
     */
    fun finish() {
        model?.onOutcome = {}
        model?.onSave = null
        model = null
        startedAt = null
        viewModelScope.coroutineContext.cancelChildren()
        save(null)
    }

    /** Whether a form is held: one drawn, or one kept through a rotation. */
    val holds: Boolean
        get() = model != null

    /** What was saved for the process being ended, as the next form opens on it. */
    internal fun restored(): SignInModel.Restored? {
        val screen = savedScreen() ?: return null

        return SignInModel.Restored(
            screen,
            handle[EMAIL] ?: "",
            firstName = handle[FIRST_NAME] ?: "",
            lastName = handle[LAST_NAME] ?: "",
            profile = handle.get<HashMap<String, String>>(PROFILE) ?: emptyMap(),
        )
    }

    private fun savedScreen(): SignInModel.SavedScreen? =
        when (handle.get<String>(SCREEN)) {
            LOGIN -> {
                val view =
                    handle.get<String>(VIEW)?.let { saved ->
                        LoginView.entries.firstOrNull { it.rawValue == saved }
                    }

                view?.let {
                    SignInModel.SavedScreen.Login(
                        LoginPage(
                            view = it,
                            otpSent = handle[OTP_SENT] ?: false,
                            signupView = handle[SIGNUP_VIEW] ?: false,
                            ssoEmail = handle[SSO_EMAIL],
                            ssoRecoveryOpen = handle[SSO_RECOVERY_OPEN] ?: false,
                        )
                    )
                }
            }
            SIGN_UP -> SignInModel.SavedScreen.SignUp
            VERIFY_FIRST ->
                VerifyFirstPage.Reason.entries
                    .firstOrNull { it.rawValue == handle.get<String>(REASON) }
                    ?.let { SignInModel.SavedScreen.VerifyFirst(it) }
            FORGOT_PASSWORD -> SignInModel.SavedScreen.ForgotPassword
            RESET_PASSWORD_CODE ->
                SignInModel.SavedScreen.ResetPasswordCode(handle[UPDATED] ?: false)
            else -> null
        }

    private fun save(restored: SignInModel.Restored?) {
        val screen = restored?.screen
        val page = (screen as? SignInModel.SavedScreen.Login)?.page
        val name =
            when (screen) {
                is SignInModel.SavedScreen.Login -> LOGIN
                SignInModel.SavedScreen.SignUp -> SIGN_UP
                is SignInModel.SavedScreen.VerifyFirst -> VERIFY_FIRST
                SignInModel.SavedScreen.ForgotPassword -> FORGOT_PASSWORD
                is SignInModel.SavedScreen.ResetPasswordCode -> RESET_PASSWORD_CODE
                null -> null
            }

        put(SCREEN, name)
        put(VIEW, page?.view?.rawValue)
        put(OTP_SENT, page?.otpSent)
        put(SIGNUP_VIEW, page?.signupView)
        put(SSO_EMAIL, page?.ssoEmail)
        put(SSO_RECOVERY_OPEN, page?.ssoRecoveryOpen)
        put(REASON, (screen as? SignInModel.SavedScreen.VerifyFirst)?.reason?.rawValue)
        put(UPDATED, (screen as? SignInModel.SavedScreen.ResetPasswordCode)?.updated)
        put(EMAIL, restored?.email)
        put(FIRST_NAME, restored?.firstName?.takeIf { it.isNotEmpty() })
        put(LAST_NAME, restored?.lastName?.takeIf { it.isNotEmpty() })
        put(PROFILE, restored?.profile?.takeIf { it.isNotEmpty() }?.let { HashMap(it) })
    }

    /** Keeps `value` under `key`, or nothing there for `null`. */
    private fun put(key: String, value: Any?) {
        if (value == null) {
            handle.remove<Any>(key)
        } else {
            handle[key] = value
        }
    }

    private companion object {
        const val TAG = "CanopySignIn"
        const val VIEW = "login.view"
        const val OTP_SENT = "login.otpSent"
        const val SIGNUP_VIEW = "login.signupView"
        const val SSO_EMAIL = "login.ssoEmail"
        const val SSO_RECOVERY_OPEN = "login.ssoRecoveryOpen"
        const val EMAIL = "email"
        const val SCREEN = "screen"
        const val LOGIN = "login"
        const val SIGN_UP = "signUp"
        const val VERIFY_FIRST = "verifyFirst"
        const val FORGOT_PASSWORD = "forgotPassword"
        const val RESET_PASSWORD_CODE = "resetPasswordCode"
        const val REASON = "verifyFirst.reason"
        const val UPDATED = "resetPasswordCode.updated"
        const val FIRST_NAME = "firstName"
        const val LAST_NAME = "lastName"
        const val PROFILE = "profile"
    }
}
