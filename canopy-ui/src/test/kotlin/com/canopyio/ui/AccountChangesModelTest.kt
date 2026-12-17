@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectSignInResult
import com.canopyio.SessionSnapshot
import java.util.TimeZone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The account form's change screens, call by call: the proof given first, then the change, what a
 * refusal leaves on the screen, what the security settings say after, and the proof dropped
 * whatever the answer.
 */
class AccountChangesModelTest {
    private val outcomes = mutableListOf<CanopyAccountOutcome>()
    private val opened = mutableListOf<String>()

    private fun TestScope.model(
        calls: FakeAccountCalls,
        webAuthn: Boolean = true,
        opens: Boolean = true,
        returnUrl: String? = RETURN_URL,
    ): AccountModel =
        AccountModel(
            scope = this,
            calls = calls,
            options = CanopyAccountOptions(returnUrl = returnUrl),
            platform = FormPlatform(passkeys = webAuthn, webAuthn = webAuthn),
            deviceLanguages = listOf("en"),
            timeZone = TimeZone.getTimeZone("UTC"),
            openUrl = { url ->
                opened += url
                opens
            },
            onOutcome = { outcomes += it },
        )

    private suspend fun TestScope.loaded(
        overview: AccountOverview = AccountFixtures.held(listOf("password")),
        webAuthn: Boolean = true,
        opens: Boolean = true,
        returnUrl: String? = RETURN_URL,
    ): Pair<AccountModel, FakeAccountCalls> {
        val calls = FakeAccountCalls(overview)
        val model = model(calls, webAuthn, opens, returnUrl)

        model.load()

        return model to calls
    }

    private fun success(key: AccountWordingKey, vararg values: String): FormMessage =
        FormMessage(FormMessage.Tone.SUCCESS, AccountFixtures.said(key, *values))

    private fun error(key: AccountWordingKey, vararg values: String): FormMessage =
        FormMessage(FormMessage.Tone.ERROR, AccountFixtures.said(key, *values))

    private val AccountModel.alert: FormMessage?
        get() = state?.alert

    private val AccountModel.onSecurity: Boolean
        get() = state?.page is AccountPage.Security

    private fun AccountModel.typePasswords(current: String = "old", new: String = "new secret") {
        fields = fields.copy(currentPassword = current, password = new, confirmPassword = new)
    }

    private fun AccountModel.type(change: (FormFields) -> FormFields) {
        fields = change(fields)
    }

    // The password

    @Test
    fun changingThePasswordSendsTheCurrentAndTheNewThenTheSettingsSaySo() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords("old secret")
        model.run(FormAction.SavePassword)

        assertEquals(
            listOf("change_password old secret new secret"),
            calls.calls("change_password"),
        )
        assertTrue(model.onSecurity)
        assertEquals(success(AccountWordingKey.NOTICE_PASSWORD_CHANGED), model.alert)
        assertTrue(calls.calls("clear_step_up").isNotEmpty())
        assertTrue(model.fields.currentPassword.isEmpty() && model.fields.password.isEmpty())
    }

    @Test
    fun passwordsThatDoNotMatchAreSaidUnderTheConfirmationWithNoRequest() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.type {
            it.copy(
                currentPassword = "old secret",
                password = "new secret",
                confirmPassword = "other secret",
            )
        }
        model.run(FormAction.SavePassword)

        assertTrue(calls.calls("change_password").isEmpty())
        assertEquals(
            AccountState(
                AccountPage.Password(
                    ChangeForm(errorField = AccountField.CONFIRM_PASSWORD, codeSent = true)
                ),
                error(AccountWordingKey.PASSWORD_MISMATCH),
            ),
            model.state,
        )
        assertTrue(model.fields.password.isEmpty() && model.fields.confirmPassword.isEmpty())
    }

    @Test
    fun aRefusedPasswordSaysWhyUnderItsField() = runTest {
        val cases =
            listOf(
                Triple(
                    "auth.current_password_incorrect",
                    AccountField.CURRENT_PASSWORD,
                    AccountWordingKey.ACCOUNT_CURRENT_INCORRECT,
                ),
                Triple(
                    "auth.password_breached",
                    AccountField.NEW_PASSWORD,
                    AccountWordingKey.ACCOUNT_BREACHED,
                ),
            )

        for ((code, field, key) in cases) {
            val (model, calls) = loaded()

            calls.refusals["change_password"] = AccountFixtures.refusal(code)
            model.run(FormAction.OpenChange(AccountChange.Password))
            model.typePasswords()
            model.run(FormAction.SavePassword)

            assertEquals(
                code,
                AccountState(
                    AccountPage.Password(ChangeForm(errorField = field, codeSent = true)),
                    error(key),
                ),
                model.state,
            )
            assertEquals(code, 1, calls.calls("clear_step_up").size)
        }
    }

    @Test
    fun aPasswordTooLongOrShortNamesThePolicysBounds() = runTest {
        val (model, calls) = loaded()
        val policy = model.config!!.passwordPolicy

        calls.refusals["change_password"] = AccountFixtures.refusal("auth.password_length")
        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords("secret", "x")
        model.run(FormAction.SavePassword)

        assertEquals(
            error(
                AccountWordingKey.ACCOUNT_LENGTH,
                "${policy.minLength}",
                "${policy.maxLength}",
            ),
            model.alert,
        )
    }

    @Test
    fun aFirstPasswordIsSetWithAnEmailedCode() = runTest {
        val (model, calls) = loaded(AccountFixtures.emailOnly())

        model.run(FormAction.OpenChange(AccountChange.Password))

        assertEquals(FocusTarget.Button(FormAction.SendStepUpCode), model.content?.focus)

        model.run(FormAction.SendStepUpCode)

        assertEquals(listOf("send_step_up_email_code en"), calls.calls("send_step_up_email_code"))
        assertEquals(AccountState(AccountPage.Password(ChangeForm(codeSent = true))), model.state)

        model.type {
            it.copy(code = "123456", password = "first secret", confirmPassword = "first secret")
        }
        model.run(FormAction.SavePassword)

        assertEquals(listOf("step_up_email_code 123456"), calls.calls("step_up_email_code"))
        assertEquals(listOf("set_password first secret"), calls.calls("set_password"))
        assertEquals(success(AccountWordingKey.NOTICE_PASSWORD_SET), model.alert)
    }

    @Test
    fun aCodeAskedForTooSoonKeepsTheFormWithWhy() = runTest {
        val (model, calls) = loaded(AccountFixtures.emailOnly())

        calls.refusals["send_step_up_email_code"] =
            AccountFixtures.refusal("mfa.email_otp_rate_limited", 429)
        model.run(FormAction.OpenChange(AccountChange.Password))
        model.run(FormAction.SendStepUpCode)

        val form = (model.state?.page as AccountPage.Password).form

        assertTrue(form.codeSent)
        assertEquals(FormMessage.Tone.ERROR, model.alert?.tone)
    }

    @Test
    fun withSecondFactorsThePasskeyGoesFirstOrTheFactorChosenWithItsCode() = runTest {
        val (model, calls) =
            loaded(AccountFixtures.held(listOf("webauthn", "totp", "recovery_code")))

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords()
        model.run(FormAction.SavePassword)

        assertEquals(1, calls.calls("step_up_passkey").size)
        assertEquals(1, calls.calls("change_password").size)

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.perform(FormAction.ChooseStepUpProof(SecondProof.TOTP))
        model.type { it.copy(code = "654321") }
        model.perform(FormAction.ChooseStepUpProof(SecondProof.RECOVERY_CODE))

        assertEquals("654321", model.fields.code)

        model.typePasswords()
        model.run(FormAction.SavePassword)

        assertEquals(
            listOf("step_up_recovery_code 654321"),
            calls.calls("step_up_recovery_code"),
        )
    }

    @Test
    fun aPasskeyThatDoesNotProveItIsSaidInTheFieldsetWithNothingChanged() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("webauthn", "totp")))

        calls.refusals["step_up_passkey"] = AccountFixtures.refusal("passkey_cancelled", 0)
        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords()
        model.run(FormAction.SavePassword)

        assertTrue(calls.calls("change_password").isEmpty())
        assertEquals(
            AccountState(AccountPage.Password(ChangeForm(codeSent = true, webauthnFailed = true))),
            model.state,
        )
    }

    @Test
    fun aStepUpDemandedMidChangeIsAnsweredInsideTheFormAndTheChangeDone() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("totp")))

        calls.refusals["change_password"] = AccountFixtures.refusal("mfa.step_up_required", 403)
        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords()
        model.type { it.copy(code = "111111") }
        model.run(FormAction.SavePassword)

        assertEquals(
            AccountState(
                AccountPage.Password(ChangeForm(errorField = AccountField.CODE, codeSent = true)),
                error(AccountWordingKey.STEP_UP_INVALID),
            ),
            model.state,
        )
        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)
        assertTrue(model.fields.code.isEmpty())

        calls.refusals.clear()
        model.typePasswords()
        model.type { it.copy(code = "222222") }
        model.run(FormAction.SavePassword)

        assertEquals(
            listOf("step_up_totp 111111", "step_up_totp 222222"),
            calls.calls("step_up_totp"),
        )
        assertEquals(success(AccountWordingKey.NOTICE_PASSWORD_CHANGED), model.alert)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun theSessionEndingUnderAChangeEndsTheForm() = runTest {
        val (model, calls) = loaded()

        calls.refusals["change_password"] = AccountFixtures.refusal("auth.invalid_token", 401)
        model.run(FormAction.OpenChange(AccountChange.Password))
        model.typePasswords()
        model.run(FormAction.SavePassword)

        assertEquals(AccountPage.Ended, model.state?.page)
        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)
    }

    // The address

    @Test
    fun changingTheAddressSendsItWithThePasswordThenItsCode() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.type { it.copy(email = "Ada@Analytical.Example ", currentPassword = "secret") }
        model.run(FormAction.RequestEmailChange)

        assertEquals(
            listOf("request_email_change Ada@Analytical.Example  secret en"),
            calls.calls("request_email_change"),
        )
        assertEquals(AccountState(AccountPage.EmailCode("ada@analytical.example")), model.state)
        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)

        calls.refusals["confirm_email_change"] =
            AccountFixtures.refusal("auth.email_change_code_invalid")
        model.type { it.copy(code = "000000") }
        model.run(FormAction.ConfirmEmailChange)

        assertEquals(
            AccountState(
                AccountPage.EmailCode("ada@analytical.example"),
                error(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_INVALID),
            ),
            model.state,
        )

        calls.refusals.clear()
        model.type { it.copy(code = "123456") }
        model.run(FormAction.ConfirmEmailChange)

        assertEquals("confirm_email_change 123456", calls.calls("confirm_email_change").last())
        assertEquals(success(AccountWordingKey.NOTICE_EMAIL_CHANGED), model.alert)
    }

    @Test
    fun theSameAddressIsSaidUnderItAndKept() = runTest {
        val (model, calls) = loaded()

        calls.refusals["request_email_change"] =
            AccountFixtures.refusal("auth.email_change_same_email")
        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.type { it.copy(email = AccountFixtures.EMAIL, currentPassword = "secret") }
        model.run(FormAction.RequestEmailChange)

        assertEquals(
            AccountState(
                AccountPage.Email(
                    EmailPage(
                        form = ChangeForm(errorField = AccountField.NEW_EMAIL, codeSent = true),
                        newEmail = AccountFixtures.EMAIL,
                    )
                ),
                error(AccountWordingKey.ACCOUNT_SAME_EMAIL),
            ),
            model.state,
        )
        assertEquals(AccountFixtures.EMAIL, model.fields.email)
    }

    @Test
    fun anAddressTheIdentityProviderManagesIsSaidWithNothingMoreOffered() = runTest {
        val (model, calls) = loaded()

        calls.refusals["request_email_change"] =
            AccountFixtures.refusal("auth.email_change_sso_managed")
        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.type { it.copy(email = "new@example.test", currentPassword = "secret") }
        model.run(FormAction.RequestEmailChange)

        assertNull(model.alert)
        assertEquals(error(AccountWordingKey.ACCOUNT_SSO_MANAGED), model.content?.alert)
        assertTrue(model.content!!.sections.isEmpty())
    }

    // Linked accounts

    @Test
    fun linkingGoesThroughTheCustomTabThenTheSettingsSayItIsLinked() = runTest {
        val (model, calls) = loaded()
        val linked = AccountFixtures.link("l2", "github", "GitHub")

        calls.linkResult = DirectSignInResult.Linked(linked)
        calls.overview = calls.overview.copy(links = calls.overview.links + linked)

        assertTrue(model.content.toString().contains("change=Link("))

        model.run(FormAction.OpenChange(AccountChange.Link("github")))

        assertEquals(
            AccountFixtures.said(AccountWordingKey.LINKED_ACCOUNTS_LINK_TITLE, "GitHub"),
            model.content?.heading,
        )

        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertEquals(
            listOf("link_social_account github secret"),
            calls.calls("link_social_account"),
        )
        assertEquals(success(AccountWordingKey.NOTICE_ACCOUNT_LINKED, "GitHub"), model.alert)
    }

    @Test
    fun aLinkTheProviderRefusedOnItsReturnIsSaidOnTheSettings() = runTest {
        val (model, calls) = loaded()

        calls.linkResult = DirectSignInResult.Error(AccountFixtures.refusal("social.link_taken"))
        model.run(FormAction.OpenChange(AccountChange.Link("github")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertTrue(model.onSecurity)
        assertEquals(
            error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LINK_TAKEN, "GitHub"),
            model.alert,
        )
    }

    @Test
    fun aLinkRefusedBeforeTheCustomTabKeepsTheScreenAndOneClosedSaysNothing() = runTest {
        val (model, calls) = loaded()

        calls.refusals["link_social_account"] =
            AccountFixtures.refusal("social.provider_already_linked", 409)
        model.run(FormAction.OpenChange(AccountChange.Link("github")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertEquals(
            AccountState(
                AccountPage.Linked(
                    LinkedPage(
                        LinkedPage.Action.LINK,
                        "github",
                        "GitHub",
                        ChangeForm(codeSent = true),
                    )
                ),
                error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_ALREADY_LINKED, "GitHub"),
            ),
            model.state,
        )

        calls.refusals["link_social_account"] = CanopyError.Cancelled()
        model.run(FormAction.BackToSecurity)
        model.run(FormAction.OpenChange(AccountChange.Link("github")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        val page = (model.state?.page as AccountPage.Linked).page

        assertEquals("github", page.id)
        assertNull(model.alert)
        assertNull(page.form.errorField)
        assertFalse(model.busy)
    }

    @Test
    fun unlinkingIsSaidAndTheLastWayToSignInCannotBeUnlinked() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.Unlink("l1")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertEquals(
            listOf("unlink_social_account l1 secret"),
            calls.calls("unlink_social_account"),
        )
        assertEquals(success(AccountWordingKey.NOTICE_ACCOUNT_UNLINKED, "Google"), model.alert)

        calls.refusals["unlink_social_account"] =
            AccountFixtures.refusal("social.last_sign_in_method", 409)
        model.run(FormAction.OpenChange(AccountChange.Unlink("l1")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertEquals(
            error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LAST_SIGN_IN_METHOD),
            model.alert,
        )
        assertEquals(CanopyAccountScreen.UNLINK_ACCOUNT, model.screen(model.state!!))
    }

    @Test
    fun withNoReturnAddressNothingIsLinkedAndNoLinkIsOffered() = runTest {
        val (model, calls) = loaded(returnUrl = null)
        val security = model.content!!

        assertFalse(security.toString().contains("change=Link("))

        model.run(FormAction.OpenChange(AccountChange.Link("github")))
        model.type { it.copy(currentPassword = "secret") }
        model.run(FormAction.SubmitLinked)

        assertTrue(calls.calls("link_social_account").isEmpty())
    }

    // Verify it's you

    @Test
    fun addingAMethodAsksTheCodeOfTheFactorShownThenTheMethodsToAdd() = runTest {
        val (model, calls) =
            loaded(AccountFixtures.held(listOf("webauthn", "totp", "recovery_code")))

        model.run(FormAction.OpenChange(AccountChange.AddSecondFactor))

        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)

        model.type { it.copy(code = "999999") }
        calls.refusals["step_up_totp"] = AccountFixtures.refusal("mfa.step_up_invalid", 403)
        model.run(FormAction.ProveStepUp)

        assertEquals(
            AccountState(
                AccountPage.StepUp(
                    StepUpPage(AccountPurpose.Add, active = SecondProof.TOTP, fieldError = true)
                ),
                error(AccountWordingKey.STEP_UP_INVALID),
            ),
            model.state,
        )

        calls.refusals.clear()
        model.type { it.copy(code = "123456") }
        model.run(FormAction.ProveStepUp)

        assertEquals("step_up_totp 123456", calls.calls("step_up_totp").last())
        assertEquals(AccountState(AccountPage.AddMethod), model.state)
    }

    @Test
    fun aPasskeyOnVerifyItsYouIsChosenProvenAndOnToAddingAPasskey() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("webauthn", "totp")))

        model.run(FormAction.OpenChange(AccountChange.AddSignInPasskey))
        model.type { it.copy(code = "12") }
        model.perform(FormAction.ChooseStepUpProof(SecondProof.WEBAUTHN))

        assertTrue(model.fields.code.isEmpty())
        assertEquals(FocusTarget.Button(FormAction.ProveWithPasskey), model.content?.focus)

        calls.refusals["step_up_passkey"] = AccountFixtures.refusal("passkey_failed", 0)
        model.run(FormAction.ProveWithPasskey)

        assertEquals(
            AccountState(
                AccountPage.StepUp(
                    StepUpPage(
                        AccountPurpose.AddPasskey,
                        active = SecondProof.WEBAUTHN,
                        webauthnFailed = true,
                    )
                )
            ),
            model.state,
        )

        calls.refusals.clear()
        model.run(FormAction.ProveWithPasskey)

        assertEquals(AccountState(AccountPage.AddWebAuthn(passkey = true)), model.state)
    }

    @Test
    fun anEnvironmentWithNoPasskeysForThisAppWithdrawsEveryPasskeyControl() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("webauthn", "totp")))

        calls.refusals["step_up_passkey"] =
            AccountFixtures.refusal(SignInModel.PASSKEYS_UNAVAILABLE, 400)
        model.run(FormAction.OpenChange(AccountChange.AddSecondFactor))
        model.perform(FormAction.ChooseStepUpProof(SecondProof.WEBAUTHN))
        model.run(FormAction.ProveWithPasskey)

        assertEquals(FormPlatform(passkeys = false, webAuthn = false), model.platform)
        assertFalse(model.content.toString().contains("ProveWithPasskey"))
        assertTrue(model.content!!.textField(FieldKey.CODE) != null)
    }

    @Test
    fun removingAMethodIsProvenRemovedAndSaidWithTheProofDropped() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("totp")))

        model.run(FormAction.OpenChange(AccountChange.RemoveFactor("f2")))
        model.type { it.copy(code = "123456") }
        model.run(FormAction.ProveStepUp)

        assertEquals(listOf("remove_mfa_factor f2"), calls.calls("remove_mfa_factor"))
        assertEquals(success(AccountWordingKey.NOTICE_METHOD_REMOVED, "Authenticator"), model.alert)

        val removed = calls.made.indexOf("remove_mfa_factor f2")

        assertTrue(calls.made.drop(removed).contains("clear_step_up"))
    }

    @Test
    fun newRecoveryCodesAreShownOnceTheBoxAskedForThenTheSettingsSaySo() = runTest {
        val (model, calls) =
            loaded(AccountFixtures.held(listOf("password"), mapOf("recovery_codes_remaining" to 3)))

        calls.enrolledCodes = listOf("aaaa-bbbb", "cccc-dddd")
        model.run(FormAction.OpenChange(AccountChange.RegenerateCodes))

        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)

        model.type { it.copy(code = "abcd-efgh") }
        model.run(FormAction.ProveStepUp)

        assertEquals(
            listOf("step_up_recovery_code abcd-efgh"),
            calls.calls("step_up_recovery_code"),
        )
        assertEquals(
            AccountState(
                AccountPage.Codes(
                    CodesPage(
                        listOf("aaaa-bbbb", "cccc-dddd"),
                        done = success(AccountWordingKey.NOTICE_CODES_REGENERATED),
                    )
                )
            ),
            model.state,
        )

        val reads = calls.calls("get_security").size

        model.run(FormAction.ContinueFromCodes)

        assertEquals(reads, calls.calls("get_security").size)
        assertEquals(FocusTarget.Field(FieldKey.ACKNOWLEDGEMENT), model.content?.focus)

        model.type { it.copy(acknowledged = true) }
        model.run(FormAction.ContinueFromCodes)

        assertEquals(success(AccountWordingKey.NOTICE_CODES_REGENERATED), model.alert)
    }

    /**
     * New recovery codes answered after the session ended: the ended page stays, and no code is
     * anywhere in what the form holds, nor is a tab saved to reopen on.
     */
    @Test
    fun recoveryCodesAnsweredAfterTheSessionEndedAreNeverShown() = runTest {
        val (model, calls) =
            loaded(AccountFixtures.held(listOf("password"), mapOf("recovery_codes_remaining" to 3)))
        val saved = mutableListOf<CanopyAccountStart?>()

        model.onSave = { saved += it }
        calls.enrolledCodes = listOf("aaaa-bbbb", "cccc-dddd")
        model.run(FormAction.OpenChange(AccountChange.RegenerateCodes))
        model.type { it.copy(code = "abcd-efgh") }
        calls.regenerateGate = kotlinx.coroutines.CompletableDeferred()

        val proving = launch { model.run(FormAction.ProveStepUp) }

        runCurrent()
        model.end(CanopyAccountOutcome.SESSION_ENDED)
        calls.regenerateGate?.complete(Unit)
        proving.join()

        assertEquals(AccountState(AccountPage.Ended), model.state)
        assertNull(model.data)
        assertFalse(model.state.toString().contains("aaaa-bbbb"))
        assertNull(saved.last())
        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)
    }

    /** A refusal answered after the session ended leaves the ended page as it is. */
    @Test
    fun aRefusalAnsweredAfterTheSessionEndedIsNeverShown() = runTest {
        val (model, calls) =
            loaded(AccountFixtures.held(listOf("password"), mapOf("recovery_codes_remaining" to 3)))

        model.run(FormAction.OpenChange(AccountChange.RegenerateCodes))
        model.type { it.copy(code = "abcd-efgh") }
        calls.regenerateGate = kotlinx.coroutines.CompletableDeferred()

        val proving = launch { model.run(FormAction.ProveStepUp) }

        runCurrent()
        model.end(CanopyAccountOutcome.SESSION_ENDED)
        calls.refusals["regenerate_recovery_codes"] =
            AccountFixtures.refusal("request.rate_limited", 429)
        calls.regenerateGate?.complete(Unit)
        proving.join()

        assertEquals(AccountState(AccountPage.Ended), model.state)
    }

    @Test
    fun theFirstProofByPasswordIsRefusedUnderTheFieldThenOnToAdding() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.AddSecondFactor))

        assertEquals(
            AccountState(AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add))),
            model.state,
        )

        calls.refusals["step_up_password"] =
            AccountFixtures.refusal("auth.current_password_incorrect")
        model.type { it.copy(currentPassword = "wrong") }
        model.run(FormAction.SubmitFirstProof)

        assertEquals(
            AccountState(
                AccountPage.FirstProof(
                    FirstProofPage(
                        AccountPurpose.Add,
                        codeSent = true,
                        errorField = AccountField.CURRENT_PASSWORD,
                    )
                ),
                error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT),
            ),
            model.state,
        )

        calls.refusals.clear()
        model.type { it.copy(currentPassword = "right") }
        model.run(FormAction.SubmitFirstProof)

        assertEquals("step_up_password right", calls.calls("step_up_password").last())
        assertEquals(AccountState(AccountPage.AddMethod), model.state)
    }

    @Test
    fun theFirstProofByEmailedCodeInFrontOfAPasskey() = runTest {
        val (model, calls) = loaded(AccountFixtures.emailOnly())

        model.run(FormAction.OpenChange(AccountChange.AddSignInPasskey))
        model.run(FormAction.SendStepUpCode)

        assertEquals(
            AccountState(
                AccountPage.FirstProof(FirstProofPage(AccountPurpose.AddPasskey, codeSent = true))
            ),
            model.state,
        )

        model.type { it.copy(code = "123456") }
        model.run(FormAction.SubmitFirstProof)

        assertEquals(listOf("step_up_email_code 123456"), calls.calls("step_up_email_code"))
        assertEquals(AccountState(AccountPage.AddWebAuthn(passkey = true)), model.state)
    }

    // Required inputs

    /**
     * `action` sent nothing: each input in `keys` is marked, in the form's order, and the first
     * takes focus.
     */
    private fun stopped(
        model: AccountModel,
        action: FormAction,
        keys: List<FieldKey>,
        problem: InputProblem = InputProblem.REQUIRED,
    ) {
        assertEquals(
            "$action",
            keys.map { InvalidInput(it, problem, action) },
            model.state?.invalid,
        )
        assertEquals(
            "$action",
            keys.firstOrNull()?.let { FocusTarget.Field(it) },
            model.content?.focus,
        )
        assertNull("$action", model.alert)
    }

    @Test
    fun aPasswordChangeLeftEmptyIsStoppedBeforeThePasswordsAreCompared() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.run(FormAction.SavePassword)

        stopped(
            model,
            FormAction.SavePassword,
            listOf(FieldKey.CURRENT_PASSWORD, FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD),
        )
        assertTrue(calls.calls("change_password").isEmpty())

        model.type { it.copy(currentPassword = "old", password = "new secret") }
        model.run(FormAction.SavePassword)

        stopped(model, FormAction.SavePassword, listOf(FieldKey.CONFIRM_PASSWORD))
    }

    @Test
    fun aFirstPasswordAsksForTheNewTwoAndTheCodeNeverACurrentOne() = runTest {
        val (model, calls) = loaded(AccountFixtures.emailOnly())

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.run(FormAction.SendStepUpCode)
        model.run(FormAction.SavePassword)

        stopped(
            model,
            FormAction.SavePassword,
            listOf(FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD, FieldKey.CODE),
        )
        assertTrue(calls.calls("step_up_email_code").isEmpty())
        assertTrue(calls.calls("set_password").isEmpty())
    }

    @Test
    fun aFactorsCodeIsRequiredOnlyWhileItIsDrawn() = runTest {
        val (model, calls) = loaded(AccountFixtures.held(listOf("webauthn", "totp")))

        model.run(FormAction.OpenChange(AccountChange.Password))
        model.perform(FormAction.ChooseStepUpProof(SecondProof.TOTP))
        model.typePasswords()
        model.run(FormAction.SavePassword)

        stopped(model, FormAction.SavePassword, listOf(FieldKey.CODE))
        assertTrue(calls.calls("step_up_totp").isEmpty())

        val code = model.content!!.textField(FieldKey.CODE)

        assertEquals(AccountFixtures.said(WordingKey.FIELDS_REQUIRED), code?.error)

        model.perform(FormAction.ChooseStepUpProof(SecondProof.WEBAUTHN))
        model.run(FormAction.SavePassword)

        assertEquals(1, calls.calls("step_up_passkey").size)
        assertEquals(1, calls.calls("change_password").size)
    }

    @Test
    fun aNewAddressIsRequiredAndMustBeAnAddressWithThePassword() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.run(FormAction.RequestEmailChange)

        stopped(
            model,
            FormAction.RequestEmailChange,
            listOf(FieldKey.EMAIL, FieldKey.CURRENT_PASSWORD),
        )

        model.type { it.copy(email = "not an address", currentPassword = "secret") }
        model.run(FormAction.RequestEmailChange)

        stopped(
            model,
            FormAction.RequestEmailChange,
            listOf(FieldKey.EMAIL),
            InputProblem.FORMAT,
        )
        assertTrue(calls.calls("request_email_change").isEmpty())
    }

    @Test
    fun theCodeSentToANewAddressIsRequired() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.type { it.copy(email = "new@example.test", currentPassword = "secret") }
        model.run(FormAction.RequestEmailChange)
        model.run(FormAction.ConfirmEmailChange)

        stopped(model, FormAction.ConfirmEmailChange, listOf(FieldKey.CODE))
        assertTrue(calls.calls("confirm_email_change").isEmpty())
    }

    @Test
    fun linkingAsksForThePasswordItDraws() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.Link("github")))
        model.run(FormAction.SubmitLinked)

        stopped(model, FormAction.SubmitLinked, listOf(FieldKey.CURRENT_PASSWORD))
        assertTrue(calls.calls("link_social_account").isEmpty())
    }

    @Test
    fun verifyItsYouAsksForTheCodeAndTheFirstProofForThePasswordOrTheCode() = runTest {
        val (held, heldCalls) = loaded(AccountFixtures.held(listOf("totp")))

        held.run(FormAction.OpenChange(AccountChange.RemoveFactor("f2")))
        held.run(FormAction.ProveStepUp)

        stopped(held, FormAction.ProveStepUp, listOf(FieldKey.CODE))
        assertTrue(heldCalls.calls("remove_mfa_factor").isEmpty())

        val (byPassword, passwordCalls) = loaded()

        byPassword.run(FormAction.OpenChange(AccountChange.AddSecondFactor))
        byPassword.run(FormAction.SubmitFirstProof)

        stopped(byPassword, FormAction.SubmitFirstProof, listOf(FieldKey.CURRENT_PASSWORD))
        assertTrue(passwordCalls.calls("step_up_password").isEmpty())

        val (byCode, codeCalls) = loaded(AccountFixtures.emailOnly())

        byCode.run(FormAction.OpenChange(AccountChange.AddSignInPasskey))
        byCode.run(FormAction.SendStepUpCode)
        byCode.run(FormAction.SubmitFirstProof)

        stopped(byCode, FormAction.SubmitFirstProof, listOf(FieldKey.CODE))
        assertTrue(codeCalls.calls("step_up_email_code").isEmpty())
    }

    // Adding a method

    private suspend fun AccountModel.toAuthenticatorSetup() {
        run(FormAction.OpenChange(AccountChange.AddSecondFactor))
        fields = fields.copy(currentPassword = "secret")
        run(FormAction.SubmitFirstProof)
        run(FormAction.StartAuthenticatorSetup)
    }

    @Test
    fun anAuthenticatorAppIsOpenedOrSaidNotToOpenThenSavedWithItsFirstCodes() = runTest {
        val (model, calls) = loaded(opens = false)

        model.toAuthenticatorSetup()

        val setup = (model.state?.page as AccountPage.AddTotp).page

        model.run(FormAction.OpenAuthenticator(setup.enrollment.otpauthUri))

        assertEquals(listOf("otpauth://totp/Example:ada"), opened)
        assertNull(model.content?.alert)
        assertTrue((model.state?.page as AccountPage.AddTotp).page.appNotOpened)

        calls.enrolledCodes = listOf("aaaa-bbbb")
        model.type { it.copy(factorLabel = "Pixel", code = "123456") }
        model.run(FormAction.VerifyAuthenticator)

        assertEquals(
            listOf("verify_totp_enrollment e 123456 Pixel"),
            calls.calls("verify_totp_enrollment"),
        )
        assertEquals(
            AccountState(
                AccountPage.Codes(
                    CodesPage(
                        listOf("aaaa-bbbb"),
                        done = success(AccountWordingKey.NOTICE_METHOD_ADDED, "Pixel"),
                    )
                )
            ),
            model.state,
        )
    }

    @Test
    fun anAuthenticatorAppOpenedSaysNothingMore() = runTest {
        val (model, _) = loaded(opens = true)

        model.toAuthenticatorSetup()

        val setup = (model.state?.page as AccountPage.AddTotp).page

        model.run(FormAction.OpenAuthenticator(setup.enrollment.otpauthUri))

        assertEquals(listOf("otpauth://totp/Example:ada"), opened)
        assertFalse((model.state?.page as AccountPage.AddTotp).page.appNotOpened)
    }

    @Test
    fun anAuthenticatorAppRefusedSaysAWrongCodeUnderItsFieldOrTheSetupExpired() = runTest {
        for ((code, expired) in
            listOf("mfa.totp_code_invalid" to false, "mfa.enrollment_token_invalid" to true)) {
            val (model, calls) = loaded()

            model.toAuthenticatorSetup()
            calls.refusals["verify_totp_enrollment"] = AccountFixtures.refusal(code)
            model.type { it.copy(factorLabel = "Pixel", code = "000000") }
            model.run(FormAction.VerifyAuthenticator)

            val setup = (model.state?.page as AccountPage.AddTotp).page

            assertEquals(code, expired, setup.expired)
            assertEquals(code, !expired, setup.codeRejected)
            assertEquals(code, "Pixel", model.fields.factorLabel)
            assertTrue(code, model.fields.code.isEmpty())
        }
    }

    @Test
    fun aNewMethodIsNamedAsSignInNamesItAndAPasskeyStartsEmpty() = runTest {
        val (model, _) = loaded()

        model.toAuthenticatorSetup()

        assertEquals(
            AccountFixtures.said(WordingKey.MFA_ENROLL_TOTP_DEFAULT_NAME),
            model.fields.factorLabel,
        )

        model.show(AccountState(AccountPage.AddMethod))
        model.perform(FormAction.OpenSecurityKeySetup)

        assertEquals(
            AccountFixtures.said(WordingKey.MFA_ENROLL_WEBAUTHN_DEFAULT_NAME),
            model.fields.factorLabel,
        )

        model.show(AccountState(AccountPage.AddMethod))
        model.go(AccountState(AccountPage.AddWebAuthn(passkey = true)))

        assertEquals("", model.fields.factorLabel)
    }

    @Test
    fun anAppWithNoNameOrNoCodeIsStoppedBeforeItIsSent() = runTest {
        val (model, calls) = loaded()

        model.toAuthenticatorSetup()
        model.type { it.copy(factorLabel = "", code = "123456") }
        model.run(FormAction.VerifyAuthenticator)

        assertTrue(calls.calls("verify_totp_enrollment").isEmpty())
        assertEquals(
            listOf(
                InvalidInput(
                    FieldKey.FACTOR_LABEL,
                    InputProblem.REQUIRED,
                    FormAction.VerifyAuthenticator,
                )
            ),
            model.state?.invalid,
        )
        assertEquals(FocusTarget.Field(FieldKey.FACTOR_LABEL), model.content?.focus)

        model.type { it.copy(factorLabel = "Phone", code = "") }
        model.run(FormAction.VerifyAuthenticator)

        assertTrue(calls.calls("verify_totp_enrollment").isEmpty())
        assertEquals(
            listOf(
                InvalidInput(FieldKey.CODE, InputProblem.REQUIRED, FormAction.VerifyAuthenticator)
            ),
            model.state?.invalid,
        )

        model.type { it.copy(code = "123456") }
        model.run(FormAction.VerifyAuthenticator)

        assertEquals(
            listOf("verify_totp_enrollment e 123456 Phone"),
            calls.calls("verify_totp_enrollment"),
        )
        assertEquals(success(AccountWordingKey.NOTICE_METHOD_ADDED, "Phone"), model.alert)
    }

    @Test
    fun aSecurityKeyAsksANameFirstThenIsAddedAndAFailedPromptSaysSo() = runTest {
        val (model, calls) = loaded()

        model.show(AccountState(AccountPage.AddMethod))
        model.perform(FormAction.OpenSecurityKeySetup)
        model.type { it.copy(factorLabel = "") }
        model.run(FormAction.AddKey(passkey = false))

        assertTrue(calls.calls("add_security_key").isEmpty())

        calls.refusals["add_security_key"] = AccountFixtures.refusal("passkey_cancelled", 0)
        model.type { it.copy(factorLabel = "YubiKey 5C") }
        model.run(FormAction.AddKey(passkey = false))

        assertEquals(
            AccountState(AccountPage.AddWebAuthn(passkey = false, failed = true)),
            model.state,
        )

        calls.refusals.clear()
        model.type { it.copy(factorLabel = "YubiKey 5C") }
        model.run(FormAction.AddKey(passkey = false))

        assertEquals("add_security_key YubiKey 5C", calls.calls("add_security_key").last())
        assertEquals(success(AccountWordingKey.NOTICE_METHOD_ADDED, "YubiKey 5C"), model.alert)
    }

    @Test
    fun aPasskeyToSignInWithIsAddedAndSaidAsAPasskey() = runTest {
        val (model, calls) = loaded()

        calls.keyIsSecondFactor = false
        model.show(AccountState(AccountPage.AddWebAuthn(passkey = true)))
        model.type { it.copy(factorLabel = "Pixel") }
        model.run(FormAction.AddKey(passkey = true))

        assertEquals(listOf("add_sign_in_passkey Pixel"), calls.calls("add_sign_in_passkey"))
        assertEquals(success(AccountWordingKey.NOTICE_PASSKEY_ADDED, "Pixel"), model.alert)
    }

    // Confirming

    @Test
    fun stopTrustingAllDevicesAndSignOutEverywhereElse() = runTest {
        val (model, calls) = loaded()

        model.run(FormAction.OpenChange(AccountChange.StopTrustingDevices))
        model.run(FormAction.ConfirmChange)

        assertEquals(1, calls.calls("revoke_all_trusted_devices").size)
        assertEquals(success(AccountWordingKey.NOTICE_DEVICES_REVOKED), model.alert)

        model.run(FormAction.OpenChange(AccountChange.SignOutEverywhere))
        model.run(FormAction.ConfirmChange)

        assertEquals(1, calls.calls("revoke_other_sessions").size)
        assertEquals(success(AccountWordingKey.NOTICE_OTHER_SESSIONS_SIGNED_OUT), model.alert)
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun signingOutEverywhereWithThisDeviceEndsTheFormSayingSoOnce() = runTest {
        val (model, calls) = loaded()
        val following = launch { model.followSession() }

        runCurrent()
        model.run(FormAction.OpenChange(AccountChange.SignOutEverywhere))
        model.type { it.copy(includeThisDevice = true) }
        model.run(FormAction.ConfirmChange)
        calls.sessionChanged(SessionSnapshot.Status.SIGNED_OUT)
        runCurrent()

        assertEquals(1, calls.calls("revoke_all_sessions").size)
        assertEquals(AccountPage.SignedOut, model.state?.page)
        assertEquals(listOf(CanopyAccountOutcome.SIGNED_OUT_EVERYWHERE), outcomes)
        following.cancel()
    }

    @Test
    fun theOnlyOutcomesAreTheSessionEndingAndSigningOutEverywhere() {
        assertEquals(
            setOf("SESSION_ENDED", "SIGNED_OUT_EVERYWHERE"),
            CanopyAccountOutcome.entries.map { it.name }.toSet(),
        )
    }

    private companion object {
        const val RETURN_URL = "com.example.app:/sso"
    }
}
