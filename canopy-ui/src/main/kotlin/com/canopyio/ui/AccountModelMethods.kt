package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.FactorEnrolled
import com.canopyio.KeyEnrolled
import com.canopyio.RecoveryCodes
import kotlin.coroutines.cancellation.CancellationException

// Verify it's you

/** Proves it's them on "Verify it's you" with the code typed for the factor shown. */
internal suspend fun AccountModel.proveStepUp() {
    val page = (state?.page as? AccountPage.StepUp)?.page ?: return
    val screens = screens ?: return
    val factors =
        screens.stepUpFactors(page.purpose).filter {
            it != SecondProof.WEBAUTHN || screens.platform.webAuthn
        }
    val factor =
        page.active?.takeIf { it in factors }
            ?: factors.firstOrNull { it != SecondProof.WEBAUTHN }
            ?: factors.firstOrNull()

    if (
        factor == null || factor == SecondProof.WEBAUTHN || !drawnInputsPass(FormAction.ProveStepUp)
    ) {
        return
    }

    prove(page, factor, fields.code, FormAction.ProveStepUp)
}

/** Proves it's them on "Verify it's you" with a passkey or security key, through the system. */
internal suspend fun AccountModel.proveWithPasskey() {
    val page = (state?.page as? AccountPage.StepUp)?.page ?: return

    prove(page, SecondProof.WEBAUTHN, "", FormAction.ProveWithPasskey)
}

/**
 * Proves it's them with `factor`, then makes the change it was in front of; a refusal stays on the
 * screen with the factor chosen.
 */
private suspend fun AccountModel.prove(
    page: StepUpPage,
    factor: SecondProof,
    code: String,
    action: FormAction,
) {
    act(action) {
        try {
            stepUp(factor, code)
        } catch (error: Throwable) {
            if (SessionOver.ends(error) || error is CancellationException) {
                throw error
            }

            if (error is PasskeyFailed) {
                go(
                    AccountState(
                        AccountPage.StepUp(page.copy(active = factor, webauthnFailed = true))
                    )
                )
            } else {
                go(
                    AccountState(
                        AccountPage.StepUp(
                            page.copy(active = factor, fieldError = true, webauthnFailed = false)
                        ),
                        accountRefusal(error).message,
                    )
                )
            }

            return@act
        }

        afterProof(page.purpose)
    }
}

/** Proves it's them with the password or the emailed code, for a person with no second factor. */
internal suspend fun AccountModel.submitFirstProof() {
    val page = (state?.page as? AccountPage.FirstProof)?.page ?: return
    val security = data?.security ?: return
    val words = words ?: return

    if (!drawnInputsPass(FormAction.SubmitFirstProof)) {
        return
    }

    val byPassword = AccountModel.proof(security) == AccountProof.Password
    val typed = fields

    act(FormAction.SubmitFirstProof) {
        try {
            if (byPassword) {
                calls.stepUpWithPassword(typed.currentPassword)
            } else {
                calls.stepUpWithEmailCode(typed.code)
            }
        } catch (error: Throwable) {
            if (SessionOver.ends(error) || error is CancellationException) {
                throw error
            }

            val refusal =
                if (byPassword) {
                    ChangeRefusal(
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            words.get(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
                        ),
                        AccountField.CURRENT_PASSWORD,
                    )
                } else {
                    accountRefusal(error)
                }

            go(
                AccountState(
                    AccountPage.FirstProof(
                        FirstProofPage(page.purpose, codeSent = true, errorField = refusal.field)
                    ),
                    refusal.message,
                )
            )

            return@act
        }

        afterProof(page.purpose)
    }
}

/**
 * What follows a proof: the change it was in front of. A removal or new recovery codes use the
 * proof once, done or refused.
 */
internal suspend fun AccountModel.afterProof(purpose: AccountPurpose) {
    when (purpose) {
        AccountPurpose.Add -> go(AccountState(AccountPage.AddMethod))
        AccountPurpose.AddPasskey -> go(AccountState(AccountPage.AddWebAuthn(passkey = true)))
        is AccountPurpose.Remove -> {
            try {
                calls.removeMfaFactor(purpose.id, language)
            } catch (error: Throwable) {
                calls.clearStepUp()

                throw error
            }

            done(AccountWordingKey.NOTICE_METHOD_REMOVED, purpose.label)
        }
        AccountPurpose.Regenerate -> {
            val batch: RecoveryCodes =
                try {
                    calls.regenerateRecoveryCodes(language)
                } catch (error: Throwable) {
                    calls.clearStepUp()

                    throw error
                }

            calls.clearStepUp()
            go(
                AccountState(
                    AccountPage.Codes(
                        CodesPage(
                            batch.recoveryCodes,
                            notice(AccountWordingKey.NOTICE_CODES_REGENERATED),
                        )
                    )
                )
            )
        }
    }
}

// Adding a method

/** Starts setting up an authenticator app: the setup the screen shows. */
internal suspend fun AccountModel.startAuthenticatorSetup() {
    act(FormAction.StartAuthenticatorSetup) {
        go(AccountState(AccountPage.AddTotp(TotpSetupPage(calls.startTotpEnrollment()))))
    }
}

/** A security key or passkey chosen as the method to add. */
internal fun AccountModel.openSecurityKeySetup() {
    if (busy || ending) {
        return
    }

    go(AccountState(AccountPage.AddWebAuthn(passkey = false)))
}

/**
 * Opens the authenticator app with the setup's `otpauth://` link; when nothing opens it, the screen
 * says so beside the key to copy.
 */
internal suspend fun AccountModel.openAuthenticator(url: String) {
    val opened = openUrl(url)
    val current = state ?: return
    val page = (current.page as? AccountPage.AddTotp)?.page ?: return

    if (opened) {
        return
    }

    redraw(current.copy(page = AccountPage.AddTotp(page.copy(appNotOpened = true))))
}

/**
 * Saves the authenticator app with the code it shows: a setup that expired says so, a wrong code
 * says so under the field, and anything else keeps the screen with the refusal.
 */
internal suspend fun AccountModel.verifyAuthenticator() {
    val page = (state?.page as? AccountPage.AddTotp)?.page ?: return
    val words = words ?: return

    if (!drawnInputsPass(FormAction.VerifyAuthenticator)) {
        return
    }

    val typed = fields

    act(FormAction.VerifyAuthenticator) {
        val result: FactorEnrolled =
            try {
                calls.verifyTotpEnrollment(
                    page.enrollment.enrollmentToken,
                    typed.code,
                    typed.factorLabel,
                    language,
                )
            } catch (refused: CanopyError) {
                when (refused.code) {
                    "mfa.enrollment_token_invalid",
                    "mfa.enrollment_token_mismatch" -> {
                        go(AccountState(AccountPage.AddTotp(page.copy(expired = true))))

                        return@act
                    }
                    "mfa.totp_code_invalid" -> {
                        go(AccountState(AccountPage.AddTotp(page.copy(codeRejected = true))))

                        return@act
                    }
                    else -> {
                        go(AccountState(AccountPage.AddTotp(page.copy(codeRejected = false))))

                        throw refused
                    }
                }
            }
        val name = typed.factorLabel.trim()

        added(
            result.recoveryCodes,
            AccountWordingKey.NOTICE_METHOD_ADDED,
            name.ifEmpty { words.get(AccountWordingKey.FACTORS_TYPE_TOTP) },
        )
    }
}

/**
 * Adds a security key, or a passkey to sign in with, through Credential Manager: with no name typed
 * the name field takes focus and nothing is sent; a prompt that did not add it says so.
 */
internal suspend fun AccountModel.addKey(passkey: Boolean) {
    val page = state?.page as? AccountPage.AddWebAuthn ?: return

    if (page.passkey != passkey) {
        return
    }

    val name = fields.factorLabel.trim()

    if (name.isEmpty()) {
        if (!busy) {
            requestFocus()
        }

        return
    }

    act(FormAction.AddKey(passkey)) {
        val result: KeyEnrolled =
            try {
                if (passkey) {
                    calls.addSignInPasskey(name, language)
                } else {
                    calls.addSecurityKey(name, language)
                }
            } catch (error: Throwable) {
                if (SessionOver.ends(error) || error is CancellationException) {
                    throw error
                }

                withdrawPasskeysIfUnavailable(error)
                go(AccountState(AccountPage.AddWebAuthn(passkey, failed = true)))

                return@act
            }

        added(
            result.recoveryCodes.orEmpty(),
            if (result.factor.secondFactor) AccountWordingKey.NOTICE_METHOD_ADDED
            else AccountWordingKey.NOTICE_PASSKEY_ADDED,
            result.factor.label,
        )
    }
}

/**
 * A method added: its recovery codes first when it was the first, else back to the security
 * settings saying so.
 */
private suspend fun AccountModel.added(codes: List<String>, key: AccountWordingKey, name: String) {
    calls.clearStepUp()

    if (codes.isNotEmpty()) {
        go(
            AccountState(
                AccountPage.Codes(
                    CodesPage(codes, notice(AccountWordingKey.NOTICE_METHOD_ADDED, name))
                )
            )
        )

        return
    }

    done(key, name)
}

// The recovery codes

/** Back to the security settings once the codes are saved: an unticked box says so unsent. */
internal suspend fun AccountModel.continueFromCodes() {
    val page = (state?.page as? AccountPage.Codes)?.page ?: return

    if (!fields.acknowledged) {
        if (busy || ending) {
            return
        }

        go(AccountState(AccountPage.Codes(page.copy(ackError = true))))

        return
    }

    act(FormAction.ContinueFromCodes) { go(overview { page.done }) }
}

// Confirming

/**
 * Does what the confirmation asks: stop trusting every device, sign out every other session, or
 * with this device too, every session, which ends the form.
 */
internal suspend fun AccountModel.confirmChange() {
    val kind = (state?.page as? AccountPage.Confirm)?.kind ?: return
    val everywhere = fields.includeThisDevice

    act(FormAction.ConfirmChange) {
        if (kind == ConfirmKind.REVOKE_ALL_DEVICES) {
            calls.revokeAllTrustedDevices()
            done(AccountWordingKey.NOTICE_DEVICES_REVOKED)

            return@act
        }

        if (!everywhere) {
            calls.revokeOtherSessions()
            done(AccountWordingKey.NOTICE_OTHER_SESSIONS_SIGNED_OUT)

            return@act
        }

        // The client ends this session as it ends them all; the form says so itself rather than
        // as a session that ran out.
        signingOut = true

        try {
            calls.revokeAllSessions()
            end(CanopyAccountOutcome.SIGNED_OUT_EVERYWHERE)
        } finally {
            signingOut = false
        }
    }
}
