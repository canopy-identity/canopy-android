package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectSignInResult
import kotlin.coroutines.cancellation.CancellationException

/**
 * What a refused change says, and where: the message, the field it belongs under, a passkey that
 * did not prove it, an address the identity provider manages.
 */
internal data class ChangeRefusal(
    val message: FormMessage? = null,
    val field: AccountField? = null,
    val webauthnFailed: Boolean = false,
    val ssoManaged: Boolean = false,
)

/** A passkey or security key that did not prove it's them. */
internal class PasskeyFailed : Exception("The passkey or security key did not prove it.")

/** The codes a link or unlink is refused with, and the refusal each names. */
internal val LINK_REFUSALS: Map<String, AccountWordingKey> =
    mapOf(
        "social.link_taken" to AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LINK_TAKEN,
        "social.provider_already_linked" to
            AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_ALREADY_LINKED,
        "social.identity_sso_managed" to AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_SSO_MANAGED,
        "social.provider_not_enabled" to AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_PROVIDER_OFF,
        "social.provider_unavailable" to
            AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_PROVIDER_UNREACHABLE,
        "social.last_sign_in_method" to
            AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LAST_SIGN_IN_METHOD,
        "social.link_not_found" to AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_NOT_FOUND,
        "mfa.step_up_email_code_not_offered" to
            AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_CODE_NOT_OFFERED,
        "mfa.email_otp_rate_limited" to AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_CODE_TOO_SOON,
    )

/**
 * The link refusals that name the provider: with no name to give, the form says only that something
 * went wrong.
 */
internal val NAMED_LINK_REFUSALS: Set<AccountWordingKey> =
    setOf(
        AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LINK_TAKEN,
        AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_ALREADY_LINKED,
        AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_PROVIDER_OFF,
        AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_PROVIDER_UNREACHABLE,
        AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_FAILED,
    )

/** The most characters of a name a notice gives. */
internal const val NOTICE_NAME_LENGTH: Int = 80

/** Whether `error` ends the form, or the form went away: either is thrown on, never shown. */
private fun passesThrough(error: Throwable): Boolean =
    SessionOver.ends(error) || error is CancellationException

// What a refusal says

/** What a change form says about a refusal, and the field it belongs to. */
internal fun AccountModel.accountRefusal(error: Throwable): ChangeRefusal {
    val words = words ?: return ChangeRefusal()
    val own = { key: AccountWordingKey, field: AccountField? ->
        ChangeRefusal(FormMessage(FormMessage.Tone.ERROR, words.get(key)), field)
    }

    return when ((error as? CanopyError)?.code) {
        "auth.current_password_incorrect" ->
            own(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT, AccountField.CURRENT_PASSWORD)
        "auth.password_breached" ->
            own(AccountWordingKey.ACCOUNT_BREACHED, AccountField.NEW_PASSWORD)
        "auth.password_length" -> {
            val policy = config?.passwordPolicy

            ChangeRefusal(
                FormMessage(
                    FormMessage.Tone.ERROR,
                    words.get(
                        AccountWordingKey.ACCOUNT_LENGTH,
                        mapOf(
                            "min" to WordValue.of(policy?.minLength ?: 0),
                            "max" to WordValue.of(policy?.maxLength ?: 0),
                        ),
                    ),
                ),
                AccountField.NEW_PASSWORD,
            )
        }
        "mfa.step_up_required",
        "mfa.step_up_invalid" -> own(AccountWordingKey.STEP_UP_INVALID, AccountField.CODE)
        "auth.email_change_same_email" ->
            own(AccountWordingKey.ACCOUNT_SAME_EMAIL, AccountField.NEW_EMAIL)
        "auth.email_change_sso_managed" ->
            own(AccountWordingKey.ACCOUNT_SSO_MANAGED, null).copy(ssoManaged = true)
        else -> ChangeRefusal(words.refusal(error))
    }
}

/** What the security settings say about a refused link or unlink. */
internal fun AccountModel.linkRefusal(error: Throwable, name: String): FormMessage? {
    val words = words ?: return null
    val key =
        (error as? CanopyError)?.code?.let { LINK_REFUSALS[it] }
            ?: AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_FAILED

    if (key in NAMED_LINK_REFUSALS && name.isBlank()) {
        return FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.COMMON_GENERIC_ERROR))
    }

    return FormMessage(FormMessage.Tone.ERROR, words.get(key, mapOf("name" to WordValue.of(name))))
}

/**
 * A change form's refusal: the proof is dropped, a session that ended ends the form, and a passkey
 * that did not prove it shows in the fieldset.
 */
internal suspend fun AccountModel.changeRefused(error: Throwable): ChangeRefusal {
    calls.clearStepUp()

    if (passesThrough(error)) {
        throw error
    }

    if (error is PasskeyFailed) {
        return ChangeRefusal(webauthnFailed = true)
    }

    return accountRefusal(error)
}

/**
 * The success alert for what an action did: one that names something is said only with a name,
 * trimmed and kept short.
 */
internal fun AccountModel.notice(key: AccountWordingKey, name: String? = null): FormMessage? {
    val words = words ?: return null

    if (name == null) {
        return FormMessage(FormMessage.Tone.SUCCESS, words.get(key))
    }

    val named = name.trim().take(NOTICE_NAME_LENGTH)

    if (named.isEmpty()) {
        return null
    }

    return FormMessage(
        FormMessage.Tone.SUCCESS,
        words.get(key, mapOf("name" to WordValue.of(named))),
    )
}

/**
 * Back to the security settings, read afresh, saying what the action did; the proof is dropped on
 * the way.
 */
internal suspend fun AccountModel.done(key: AccountWordingKey, name: String? = null) {
    calls.clearStepUp()

    val said = notice(key, name)

    go(overview { said })
}

// Proving it's them

/**
 * Proves it's them with a second factor; a passkey that did not prove it throws [PasskeyFailed],
 * unless the session ended.
 */
internal suspend fun AccountModel.stepUp(factor: SecondProof, code: String) {
    when (factor) {
        SecondProof.WEBAUTHN ->
            try {
                calls.stepUpWithPasskey()
            } catch (error: Throwable) {
                if (passesThrough(error)) {
                    throw error
                }

                withdrawPasskeysIfUnavailable(error)

                throw PasskeyFailed()
            }
        SecondProof.TOTP -> calls.stepUpWithTotp(code)
        SecondProof.RECOVERY_CODE -> calls.stepUpWithRecoveryCode(code)
    }
}

/**
 * Gives the proof a change form carried: the second factor chosen, or the emailed code. A password
 * rides along with the change itself.
 */
internal suspend fun AccountModel.proveForm(form: ChangeForm, code: String) {
    val security = data?.security ?: return

    when (val proof = AccountModel.proof(security)) {
        is AccountProof.Factors -> stepUp(chosen(proof.factors, form), code)
        AccountProof.EmailCode -> calls.stepUpWithEmailCode(code)
        AccountProof.Password,
        AccountProof.None -> Unit
    }
}

/** The factor a change form proves with: the only one, or the one its choice shows. */
internal fun AccountModel.chosen(factors: List<SecondProof>, form: ChangeForm): SecondProof {
    if (factors.size == 1) {
        return factors.first()
    }

    return AccountScreens.activeProof(
        factors,
        form.selected,
        passkeyUsable = screens?.platform?.webAuthn == true,
    )
}

/**
 * "Email me a code" and "Send another code": the code that confirms it's them, then the screen with
 * the code sent, or with why it was not.
 */
internal suspend fun AccountModel.sendStepUpCode(action: FormAction) {
    val current = state ?: return

    act(action) {
        var alert: FormMessage? = null

        try {
            calls.sendStepUpEmailCode(language)
        } catch (error: Throwable) {
            if (passesThrough(error)) {
                throw error
            }

            alert = accountRefusal(error).message
        }

        go(current.copy(page = codeSent(current.page), alert = alert))
    }
}

/** `page` once its code is sent, with nothing refused: the screen to type it in. */
internal fun codeSent(page: AccountPage): AccountPage =
    when (page) {
        is AccountPage.Password -> AccountPage.Password(ChangeForm(codeSent = true))
        is AccountPage.Email -> AccountPage.Email(EmailPage(ChangeForm(codeSent = true)))
        is AccountPage.Linked ->
            AccountPage.Linked(page.page.copy(form = ChangeForm(codeSent = true)))
        is AccountPage.FirstProof ->
            AccountPage.FirstProof(FirstProofPage(page.page.purpose, codeSent = true))
        else -> page
    }

/**
 * Another factor chosen to prove it's them: a change form keeps what was typed; "Verify it's you"
 * draws the factor's panel afresh.
 */
internal fun AccountModel.chooseStepUpProof(factor: SecondProof) {
    val current = state ?: return

    if (busy || ending) {
        return
    }

    val next =
        when (val page = current.page) {
            is AccountPage.Password ->
                current.copy(page = AccountPage.Password(page.form.copy(selected = factor)))
            is AccountPage.Email ->
                current.copy(
                    page =
                        AccountPage.Email(
                            page.page.copy(form = page.page.form.copy(selected = factor))
                        )
                )
            is AccountPage.Linked ->
                current.copy(
                    page =
                        AccountPage.Linked(
                            page.page.copy(form = page.page.form.copy(selected = factor))
                        )
                )
            is AccountPage.StepUp -> {
                fields = fields.copy(code = "")
                current.copy(
                    page =
                        AccountPage.StepUp(
                            page.page.copy(
                                active = factor,
                                fieldError = false,
                                webauthnFailed = false,
                            )
                        ),
                    alert = null,
                )
            }
            else -> return
        }

    redraw(next)
}

// The password and the address

/** Changes the password, or sets a first one: two new passwords that differ say so unsent. */
internal suspend fun AccountModel.savePassword() {
    val form = (state?.page as? AccountPage.Password)?.form ?: return
    val security = data?.security ?: return

    if (!drawnInputsPass(FormAction.SavePassword)) {
        return
    }

    val typed = fields
    val setting = !security.canChangePassword
    val redrawn = { refusal: ChangeRefusal ->
        AccountState(
            AccountPage.Password(
                ChangeForm(
                    errorField = refusal.field,
                    selected = form.selected,
                    codeSent = true,
                    webauthnFailed = refusal.webauthnFailed,
                )
            ),
            refusal.message,
        )
    }

    if (typed.password != typed.confirmPassword) {
        val words = words ?: return

        if (busy || ending) {
            return
        }

        fields = fields.forgetSecrets()
        go(
            redrawn(
                ChangeRefusal(
                    FormMessage(
                        FormMessage.Tone.ERROR,
                        words.get(AccountWordingKey.PASSWORD_MISMATCH),
                    ),
                    AccountField.CONFIRM_PASSWORD,
                )
            )
        )

        return
    }

    act(FormAction.SavePassword) {
        try {
            proveForm(form, typed.code)

            if (setting) {
                calls.setPassword(typed.password)
            } else {
                calls.changePassword(typed.currentPassword, typed.password)
            }
        } catch (error: Throwable) {
            go(redrawn(changeRefused(error)))

            return@act
        }

        done(
            if (setting) AccountWordingKey.NOTICE_PASSWORD_SET
            else AccountWordingKey.NOTICE_PASSWORD_CHANGED
        )
    }
}

/** Asks for the new address: the code goes to it, and the screen to type it follows. */
internal suspend fun AccountModel.requestEmailChange() {
    val page = (state?.page as? AccountPage.Email)?.page ?: return
    val security = data?.security ?: return

    if (!drawnInputsPass(FormAction.RequestEmailChange)) {
        return
    }

    val typed = fields

    act(FormAction.RequestEmailChange) {
        try {
            proveForm(page.form, typed.code)
            calls.requestEmailChange(
                typed.email,
                if (security.canChangePassword) typed.currentPassword else null,
                language,
            )
        } catch (error: Throwable) {
            val refusal = changeRefused(error)

            go(
                AccountState(
                    AccountPage.Email(
                        EmailPage(
                            ChangeForm(
                                errorField = refusal.field,
                                selected = page.form.selected,
                                codeSent = true,
                                webauthnFailed = refusal.webauthnFailed,
                            ),
                            newEmail = typed.email,
                            ssoManaged = refusal.ssoManaged,
                        )
                    ),
                    if (refusal.ssoManaged) null else refusal.message,
                )
            )

            return@act
        }

        calls.clearStepUp()
        go(AccountState(AccountPage.EmailCode(typed.email.lowercase().trim())))
    }
}

/** Confirms the new address with the code sent to it. */
internal suspend fun AccountModel.confirmEmailChange() {
    val address = (state?.page as? AccountPage.EmailCode)?.email ?: return
    val words = words ?: return

    if (!drawnInputsPass(FormAction.ConfirmEmailChange)) {
        return
    }

    val code = fields.code

    act(FormAction.ConfirmEmailChange) {
        try {
            calls.confirmEmailChange(code)
        } catch (refused: CanopyError) {
            if (refused.code != "auth.email_change_code_invalid") {
                throw refused
            }

            go(
                AccountState(
                    AccountPage.EmailCode(address),
                    FormMessage(
                        FormMessage.Tone.ERROR,
                        words.get(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_INVALID),
                    ),
                )
            )

            return@act
        }

        done(AccountWordingKey.NOTICE_EMAIL_CHANGED)
    }
}

// Linked accounts

/**
 * Links or unlinks the social account the screen names. Linking opens the provider's sign-in in a
 * Custom Tab and comes back to the app's return address; the screen then says it is linked, or why
 * not. Closing the Custom Tab leaves the person on the screen, to prove it's them again.
 */
internal suspend fun AccountModel.submitLinked() {
    val page = (state?.page as? AccountPage.Linked)?.page ?: return
    val security = data?.security ?: return

    if (!drawnInputsPass(FormAction.SubmitLinked)) {
        return
    }

    val typed = fields
    val password = if (security.canChangePassword) typed.currentPassword else null
    val returnUrl = options.returnUrl

    act(FormAction.SubmitLinked) {
        var result: DirectSignInResult? = null

        try {
            proveForm(page.form, typed.code)

            if (page.action == LinkedPage.Action.LINK) {
                if (returnUrl == null) {
                    return@act
                }

                result = calls.linkSocialAccount(page.id, returnUrl, password)
            } else {
                calls.unlinkSocialAccount(page.id, password)
            }
        } catch (error: Throwable) {
            calls.clearStepUp()

            if (passesThrough(error)) {
                throw error
            }

            val code = (error as? CanopyError)?.code
            val refusal =
                when {
                    error is PasskeyFailed -> ChangeRefusal(webauthnFailed = true)
                    error is CanopyError.Cancelled -> ChangeRefusal()
                    code == "auth.current_password_incorrect" ||
                        code == "mfa.step_up_invalid" ||
                        code == "mfa.step_up_required" -> accountRefusal(error)
                    else -> ChangeRefusal(linkRefusal(error, page.name))
                }

            go(
                AccountState(
                    AccountPage.Linked(
                        page.copy(
                            form =
                                ChangeForm(
                                    errorField = refusal.field,
                                    selected = page.form.selected,
                                    codeSent = true,
                                    webauthnFailed = refusal.webauthnFailed,
                                )
                        )
                    ),
                    refusal.message,
                )
            )

            return@act
        }

        linkAnswered(result, page)
    }
}

/**
 * What the link's return said: linked, back to the security settings saying so; refused, back to
 * them saying why.
 */
private suspend fun AccountModel.linkAnswered(result: DirectSignInResult?, page: LinkedPage) {
    calls.clearStepUp()

    when (result) {
        null -> done(AccountWordingKey.NOTICE_ACCOUNT_UNLINKED, page.name)
        is DirectSignInResult.Linked -> {
            val linked = result.account

            go(
                overview { data ->
                    notice(
                        AccountWordingKey.NOTICE_ACCOUNT_LINKED,
                        linked.slug
                            ?.let { slug -> data.links.firstOrNull { it.slug == slug } }
                            ?.label ?: linked.label,
                    )
                }
            )
        }
        is DirectSignInResult.Error -> {
            if (SessionOver.ends(result.error)) {
                throw result.error
            }

            val said = linkRefusal(result.error, page.name)

            go(overview { said })
        }
        is DirectSignInResult.Step,
        DirectSignInResult.SignedOut -> go(overview())
    }
}
