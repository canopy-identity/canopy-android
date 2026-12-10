package com.canopyio.ui

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What each change screen of the account form draws, state by state: the password, the address,
 * linked accounts, "Verify it's you", adding a method, the recovery codes and the confirmations,
 * each read from the `ScreenContent` its describer makes.
 */
class AccountChangeScreensTest {
    private fun said(key: AccountWordingKey, vararg values: String): String =
        AccountFixtures.said(key, *values)

    private fun error(key: AccountWordingKey, vararg values: String): FormMessage =
        FormMessage(FormMessage.Tone.ERROR, said(key, *values))

    private fun held(proofs: List<String>, change: Map<String, Any?> = emptyMap()) =
        AccountFixtures.held(proofs, change)

    private fun draw(
        state: AccountState,
        data: AccountOverview,
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
        passkeys: Boolean = true,
        webAuthn: Boolean = true,
    ): ScreenContent =
        AccountScreens(
                config = AccountFixtures.config(),
                words = AccountFixtures.words,
                fields = fields,
                activity = activity?.let { Activity(it) },
                platform = FormPlatform(passkeys = passkeys, webAuthn = webAuthn),
                hasReturnUrl = true,
                timeZone = TimeZone.getTimeZone("UTC"),
                data = data,
            )
            .describe(state)

    private fun page(page: AccountPage, alert: FormMessage? = null) = AccountState(page, alert)

    private fun keys(content: ScreenContent): List<FieldKey> = content.textFields.map { it.key }

    private fun fieldset(content: ScreenContent): FieldsetBlock? =
        content.sections
            .flatten()
            .flatMap { block ->
                when (block) {
                    is Block.Group -> block.group.blocks
                    is Block.Section -> block.section.blocks
                    else -> listOf(block)
                }
            }
            .filterIsInstance<Block.Fieldset>()
            .firstOrNull()
            ?.fieldset

    // The password

    @Test
    fun changePasswordAsksTheCurrentTheNewAndTheConfirmationWithCancelBesideChange() {
        val content = draw(page(AccountPage.Password(ChangeForm())), held(listOf("password")))

        assertEquals(said(AccountWordingKey.PASSWORD_PAGE_TITLE), content.heading)
        assertEquals(said(AccountWordingKey.PASSWORD_SUBTITLE), content.subtitle)
        assertEquals(FormAction.BackToSecurity, content.back?.action)
        assertTrue(content.wide)
        assertEquals(
            listOf(FieldKey.CURRENT_PASSWORD, FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD),
            keys(content),
        )
        assertFalse(content.textField(FieldKey.CONFIRM_PASSWORD)?.note.isNullOrEmpty())
        assertEquals(
            listOf(FormAction.BackToSecurity, FormAction.SavePassword),
            content.buttons.map { it.action },
        )
        assertEquals(said(AccountWordingKey.CANCEL), content.buttons.first().label)
        assertEquals(FocusTarget.Field(FieldKey.CURRENT_PASSWORD), content.focus)
        assertNull(content.alert)
    }

    @Test
    fun aRefusedPasswordPutsTheLineUnderItsFieldWithFocusOnIt() {
        val cases =
            listOf(
                Triple(
                    AccountField.CURRENT_PASSWORD,
                    FieldKey.CURRENT_PASSWORD,
                    AccountWordingKey.ACCOUNT_CHECK_CURRENT,
                ),
                Triple(
                    AccountField.NEW_PASSWORD,
                    FieldKey.PASSWORD,
                    AccountWordingKey.ACCOUNT_CHOOSE_DIFFERENT,
                ),
                Triple(
                    AccountField.CONFIRM_PASSWORD,
                    FieldKey.CONFIRM_PASSWORD,
                    AccountWordingKey.ACCOUNT_ENTER_SAME_TWICE,
                ),
            )

        for ((field, key, hint) in cases) {
            val alert = error(AccountWordingKey.ACCOUNT_CURRENT_INCORRECT)
            val content =
                draw(
                    page(
                        AccountPage.Password(ChangeForm(errorField = field, codeSent = true)),
                        alert,
                    ),
                    held(listOf("password")),
                )

            assertEquals("$field", said(hint), content.textField(key)?.error)
            assertEquals("$field", 1, content.textFields.count { it.error != null })
            assertEquals("$field", FocusTarget.Field(key), content.focus)
            assertEquals("$field", alert, content.alert)
        }
    }

    @Test
    fun aPasswordFoundInABreachIsSaidInTheAlertWithTheLineUnderTheNewPassword() {
        val content =
            draw(
                page(
                    AccountPage.Password(
                        ChangeForm(errorField = AccountField.NEW_PASSWORD, codeSent = true)
                    ),
                    error(AccountWordingKey.ACCOUNT_BREACHED),
                ),
                held(listOf("password")),
            )

        assertEquals(error(AccountWordingKey.ACCOUNT_BREACHED), content.alert)
        assertEquals(
            said(AccountWordingKey.ACCOUNT_CHOOSE_DIFFERENT),
            content.textField(FieldKey.PASSWORD)?.error,
        )
    }

    @Test
    fun aSavedPasswordIsSaidOnTheSecuritySettings() {
        val data = held(listOf("password"))
        val notice =
            FormMessage(FormMessage.Tone.SUCCESS, said(AccountWordingKey.NOTICE_PASSWORD_CHANGED))

        assertEquals(notice, draw(page(AccountPage.Security(data), notice), data).alert)
    }

    @Test
    fun aPasswordSetByEmailedCodeAsksForTheCodeFirstThenTheCodeUnderThePasswords() {
        val data = AccountFixtures.emailOnly()
        val intro = draw(page(AccountPage.Password(ChangeForm())), data)

        assertEquals(said(AccountWordingKey.PASSWORD_SET_PAGE_TITLE), intro.heading)
        assertEquals(FocusTarget.Button(FormAction.SendStepUpCode), intro.focus)
        assertEquals(listOf<FormAction>(FormAction.SendStepUpCode), intro.buttons.map { it.action })
        assertTrue(intro.textFields.isEmpty())

        val sent = draw(page(AccountPage.Password(ChangeForm(codeSent = true))), data)

        assertEquals(
            listOf(FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD, FieldKey.CODE),
            keys(sent),
        )
        assertEquals(said(AccountWordingKey.EMAIL_CODE_LABEL), sent.textField(FieldKey.CODE)?.label)
        assertEquals(FormMessage.Tone.SUCCESS, sent.alert?.tone)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), sent.focus)
        assertEquals(listOf<Block>(Block.Button(sent.buttons.last())), sent.sections.last())
        assertEquals(FormAction.ResendStepUpCode, sent.buttons.last().action)
        assertTrue(
            sent.buttons.map { it.label }.contains(said(AccountWordingKey.PASSWORD_SET_SUBMIT))
        )
    }

    @Test
    fun withSecondFactorsVerifyItsYouIsAFieldsetWithAPasskeyChosenFirst() {
        val data = held(listOf("webauthn", "totp", "recovery_code"))
        val content = draw(page(AccountPage.Password(ChangeForm())), data)
        val radios = content.radios!!

        assertEquals(said(AccountWordingKey.STEP_UP_HEADING), fieldset(content)?.legend)
        assertEquals(
            listOf(
                FormAction.ChooseStepUpProof(SecondProof.WEBAUTHN),
                FormAction.ChooseStepUpProof(SecondProof.TOTP),
                FormAction.ChooseStepUpProof(SecondProof.RECOVERY_CODE),
            ),
            radios.items.map { it.action },
        )
        assertEquals(listOf(true, false, false), radios.items.map { it.selected })
        assertNull(content.textField(FieldKey.CODE))
        assertTrue(
            content.blocks.contains(Block.Hint(said(AccountWordingKey.STEP_UP_WEBAUTHN_HINT)))
        )

        val typed = draw(page(AccountPage.Password(ChangeForm(selected = SecondProof.TOTP))), data)

        assertEquals(listOf(false, true, false), typed.radios?.items?.map { it.selected })
        assertEquals(
            said(AccountWordingKey.STEP_UP_CODE_LABEL),
            typed.textField(FieldKey.CODE)?.label,
        )
        assertEquals(19, typed.textField(FieldKey.CODE)?.maxLength)

        val failed =
            draw(
                page(
                    AccountPage.Password(
                        ChangeForm(
                            selected = SecondProof.WEBAUTHN,
                            codeSent = true,
                            webauthnFailed = true,
                        )
                    )
                ),
                data,
            )

        assertEquals(
            listOf(error(AccountWordingKey.STEP_UP_WEBAUTHN_ERROR)),
            failed.notices,
        )
    }

    @Test
    fun oneFactorHasNoChoiceAndAPasskeyThisDeviceCannotUseSaysSo() {
        val one = draw(page(AccountPage.Password(ChangeForm())), held(listOf("totp")))

        assertNull(one.radios)
        assertTrue(
            one.blocks.contains(
                Block.Hint(
                    "${said(AccountWordingKey.STEP_UP_INTRO)} " +
                        said(AccountWordingKey.STEP_UP_TOTP_HINT)
                )
            )
        )

        val unusable =
            draw(
                page(AccountPage.Password(ChangeForm())),
                held(listOf("webauthn")),
                passkeys = false,
                webAuthn = false,
            )

        assertEquals(listOf(error(AccountWordingKey.STEP_UP_WEBAUTHN_ERROR)), unusable.notices)
        assertNull(unusable.textField(FieldKey.CODE))
    }

    // The address

    @Test
    fun theEmailFormAsksTheNewAddressAndThePasswordWithCancelBesideSendCode() {
        val content = draw(page(AccountPage.Email(EmailPage())), held(listOf("password")))

        assertEquals(said(AccountWordingKey.EMAIL_PAGE_TITLE), content.heading)
        assertEquals(listOf(FieldKey.EMAIL, FieldKey.CURRENT_PASSWORD), keys(content))
        assertEquals(
            listOf(FormAction.BackToSecurity, FormAction.RequestEmailChange),
            content.buttons.map { it.action },
        )
        assertEquals(FocusTarget.Field(FieldKey.EMAIL), content.focus)
    }

    @Test
    fun theCodeSentToTheNewAddressAndConfirm() {
        val content =
            draw(page(AccountPage.EmailCode("new@example.test")), held(listOf("password")))

        assertEquals(said(AccountWordingKey.FORM_EMAIL_CHANGE_HEADING), content.heading)
        assertEquals(
            said(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_BODY, "new@example.test"),
            content.subtitle,
        )
        assertEquals(listOf(FieldKey.CODE), keys(content))
        assertEquals(6, content.textField(FieldKey.CODE)?.maxLength)
        assertEquals(
            listOf<FormAction>(FormAction.ConfirmEmailChange),
            content.buttons.map { it.action },
        )
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
    }

    @Test
    fun aWrongCodeIsSaidInTheAlertAndTheCodeAskedAgain() {
        val alert = error(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_INVALID)
        val content =
            draw(page(AccountPage.EmailCode("new@example.test"), alert), held(listOf("password")))

        assertEquals(alert, content.alert)
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
    }

    @Test
    fun aChangedAddressIsSaidAndOneManagedElsewhereSaysWhyWithNothingToFill() {
        val data = held(listOf("password"))
        val notice =
            FormMessage(FormMessage.Tone.SUCCESS, said(AccountWordingKey.NOTICE_EMAIL_CHANGED))

        assertEquals(notice, draw(page(AccountPage.Security(data), notice), data).alert)

        val managed =
            draw(
                page(
                    AccountPage.Email(
                        EmailPage(form = ChangeForm(codeSent = true), ssoManaged = true)
                    )
                ),
                data,
            )

        assertEquals(error(AccountWordingKey.ACCOUNT_SSO_MANAGED), managed.alert)
        assertTrue(managed.sections.isEmpty())
    }

    // Linked accounts

    @Test
    fun linkingAsksThePasswordThenLinkWithTheProviderNamedBusyWhileTheCustomTabIsOpen() {
        val link = LinkedPage(LinkedPage.Action.LINK, "github", "GitHub")
        val data = held(listOf("password"))
        val content = draw(page(AccountPage.Linked(link)), data)

        assertEquals(said(AccountWordingKey.LINKED_ACCOUNTS_LINK_TITLE, "GitHub"), content.heading)
        assertEquals(listOf(FieldKey.CURRENT_PASSWORD), keys(content))
        assertEquals(
            said(AccountWordingKey.LINKED_ACCOUNTS_LINK_SUBMIT, "GitHub"),
            content.buttons.last().label,
        )

        val busy = draw(page(AccountPage.Linked(link)), data, activity = FormAction.SubmitLinked)

        assertTrue(busy.buttons.last().busy)
    }

    @Test
    fun unlinkingNamesTheAccountAndTheLastWayToSignInIsSaidInTheAlert() {
        val sent = LinkedPage(LinkedPage.Action.UNLINK, "l1", "Google", ChangeForm(codeSent = true))
        val alert = error(AccountWordingKey.LINKED_ACCOUNTS_REFUSALS_LAST_SIGN_IN_METHOD)
        val content = draw(page(AccountPage.Linked(sent), alert), AccountFixtures.emailOnly())

        assertEquals(
            said(AccountWordingKey.LINKED_ACCOUNTS_UNLINK_TITLE, "Google"),
            content.heading,
        )
        assertTrue(
            content.buttons
                .map { it.label }
                .contains(said(AccountWordingKey.LINKED_ACCOUNTS_UNLINK_SUBMIT, "Google"))
        )
        assertEquals(listOf(FieldKey.CODE), keys(content))
        assertEquals(alert, content.alert)
    }

    // Verify it's you

    @Test
    fun verifyItsYouHasTheCalloutTheFieldsetTheCodeAndARowPerFactor() {
        val data = held(listOf("webauthn", "totp", "recovery_code"))
        val content = draw(page(AccountPage.StepUp(StepUpPage(AccountPurpose.Add))), data)

        assertEquals(said(AccountWordingKey.ADD_FACTOR_STEP_UP_TITLE), content.heading)
        assertEquals(
            FormMessage(
                FormMessage.Tone.WARNING,
                said(AccountWordingKey.ADD_FACTOR_STEP_UP_CALLOUT),
            ),
            content.notices.first(),
        )
        assertEquals(said(AccountWordingKey.STEP_UP_HEADING), fieldset(content)?.legend)
        assertEquals(
            said(AccountWordingKey.STEP_UP_TOTP_LABEL),
            content.textField(FieldKey.CODE)?.label,
        )
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)

        val rows = content.blocks.filterIsInstance<Block.MethodRows>().first().rows

        assertEquals(listOf(false, true, false), rows.rows.map { it.selected })

        val passkey =
            draw(
                page(
                    AccountPage.StepUp(
                        StepUpPage(
                            AccountPurpose.Add,
                            active = SecondProof.WEBAUTHN,
                            webauthnFailed = true,
                        )
                    )
                ),
                data,
            )

        assertNull(passkey.textField(FieldKey.CODE))
        assertEquals(FocusTarget.Button(FormAction.ProveWithPasskey), passkey.focus)
        assertEquals(
            listOf<FormAction>(FormAction.ProveWithPasskey),
            passkey.buttons.map { it.action },
        )
        assertEquals(error(AccountWordingKey.STEP_UP_WEBAUTHN_ERROR), passkey.notices.last())
    }

    @Test
    fun removingRemovingAPasskeyAndNewCodesEachHaveTheirOwnWords() {
        val data = held(listOf("totp"))
        val remove =
            draw(
                page(
                    AccountPage.StepUp(
                        StepUpPage(AccountPurpose.Remove("f2", "Authenticator", passkey = false))
                    )
                ),
                data,
            )

        assertEquals(said(AccountWordingKey.REMOVE_FACTOR_PAGE_TITLE), remove.heading)
        assertEquals(said(AccountWordingKey.REMOVE_FACTOR_SUBMIT), remove.buttons.last().label)

        val passkey =
            draw(
                page(
                    AccountPage.StepUp(
                        StepUpPage(AccountPurpose.Remove("f1", "MacBook", passkey = true))
                    )
                ),
                data,
            )

        assertEquals(said(AccountWordingKey.REMOVE_FACTOR_PASSKEY_PAGE_TITLE), passkey.heading)

        val codes =
            draw(
                page(AccountPage.StepUp(StepUpPage(AccountPurpose.Regenerate))),
                held(listOf("password"), mapOf("recovery_codes_remaining" to 4)),
            )

        assertEquals(said(AccountWordingKey.REGENERATE_CODES_PAGE_TITLE), codes.heading)
        assertEquals(
            said(AccountWordingKey.STEP_UP_RECOVERY_LABEL),
            codes.textField(FieldKey.CODE)?.label,
        )
    }

    @Test
    fun noFactorToProveWithSaysWhyAndOffersAddingAMethod() {
        val content =
            draw(page(AccountPage.StepUp(StepUpPage(AccountPurpose.Add))), held(emptyList()))

        assertEquals(error(AccountWordingKey.ADD_FACTOR_NO_STEP_UP_FACTOR), content.alert)
        assertEquals(
            listOf<FormAction>(FormAction.OpenChange(AccountChange.AddSecondFactor)),
            content.linkActions,
        )
        assertEquals(1, content.blocks.size)
    }

    @Test
    fun theFirstProofIsThePasswordOrAnEmailedCodeOrWhyNeitherCanBeGiven() {
        val password =
            draw(
                page(AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add))),
                held(listOf("password")),
            )

        assertEquals(listOf(FieldKey.CURRENT_PASSWORD), keys(password))
        assertEquals(FocusTarget.Field(FieldKey.CURRENT_PASSWORD), password.focus)

        val email =
            draw(
                page(AccountPage.FirstProof(FirstProofPage(AccountPurpose.AddPasskey))),
                AccountFixtures.emailOnly(),
            )

        assertEquals(said(AccountWordingKey.ADD_FACTOR_PASSKEY_STEP_UP_SUBTITLE), email.subtitle)
        assertEquals(FocusTarget.Button(FormAction.SendStepUpCode), email.focus)

        val none =
            draw(
                page(AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add))),
                held(emptyList()),
            )

        assertEquals(error(AccountWordingKey.ADD_FACTOR_NO_FIRST_STEP_UP_PROOF), none.alert)
        assertTrue(none.sections.isEmpty())
    }

    // Adding a method

    @Test
    fun addingASecondFactorOffersACardForEachKindTheEnvironmentAllows() {
        val content = draw(page(AccountPage.AddMethod), held(listOf("totp")))
        val cards = content.blocks.filterIsInstance<Block.Choice>().map { it.choice }

        assertEquals(said(AccountWordingKey.ADD_FACTOR_PAGE_TITLE), content.heading)
        assertEquals(
            listOf(FormAction.StartAuthenticatorSetup, FormAction.OpenSecurityKeySetup),
            cards.map { it.action },
        )
        assertEquals(
            listOf(
                said(AccountWordingKey.ADD_FACTOR_TOTP_CARD_TITLE),
                said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_CARD_TITLE),
            ),
            cards.map { it.title },
        )
    }

    @Test
    fun anAuthenticatorAppIsOpenedOrItsKeyCopiedWithNoQrCodeThenTheNameAndTheCode() {
        val enrollment = AccountFixtures.enrollment("KEY")
        val data = held(listOf("totp"))
        val content = draw(page(AccountPage.AddTotp(TotpSetupPage(enrollment))), data)
        val groups = content.sections.flatten().filterIsInstance<Block.Group>().map { it.group }

        assertEquals(listOf(false, true), groups.map { it.ruled })
        assertEquals(said(AccountWordingKey.ADD_FACTOR_TOTP_OPEN_SUBTITLE), content.subtitle)
        assertTrue(
            content.buttons.any {
                it.action == FormAction.OpenAuthenticator("otpauth://totp/Example:ada")
            }
        )
        assertTrue(
            content.blocks.any {
                it is Block.CopyBox &&
                    it.box.value == "KEY" &&
                    it.box.label == said(AccountWordingKey.ADD_FACTOR_TOTP_MANUAL_KEY)
            }
        )
        assertEquals(listOf(FieldKey.FACTOR_LABEL, FieldKey.CODE), keys(content))
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
        assertFalse(content.toString().contains("QR", ignoreCase = false))
        assertFalse(content.blocks.any { it.javaClass.simpleName.contains("Qr") })

        val noApp =
            draw(
                page(AccountPage.AddTotp(TotpSetupPage(enrollment, appNotOpened = true))),
                data,
            )

        assertEquals(
            listOf(
                FormMessage(
                    FormMessage.Tone.WARNING,
                    said(AccountWordingKey.ADD_FACTOR_TOTP_NO_APP),
                )
            ),
            noApp.notices,
        )

        val wrong =
            draw(
                page(AccountPage.AddTotp(TotpSetupPage(enrollment, codeRejected = true))),
                data,
            )

        assertEquals(error(AccountWordingKey.ADD_FACTOR_TOTP_INVALID_CODE), wrong.alert)
        assertEquals(
            said(AccountWordingKey.ADD_FACTOR_TOTP_ENTER_CURRENT),
            wrong.textField(FieldKey.CODE)?.error,
        )
    }

    @Test
    fun addingAKeyAsksTheNameAFailedPromptSaysSoAndNoWebAuthnSaysWhy() {
        val data = held(listOf("totp"))
        val key = draw(page(AccountPage.AddWebAuthn(passkey = false)), data)

        assertEquals(said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_PAGE_TITLE), key.heading)
        assertEquals(listOf(FieldKey.FACTOR_LABEL), keys(key))
        assertEquals(
            listOf<FormAction>(FormAction.AddKey(passkey = false)),
            key.buttons.map { it.action },
        )
        assertEquals(FocusTarget.Field(FieldKey.FACTOR_LABEL), key.focus)

        val failed = draw(page(AccountPage.AddWebAuthn(passkey = false, failed = true)), data)

        assertEquals(
            listOf(error(AccountWordingKey.ADD_FACTOR_WEBAUTHN_CEREMONY_FAILED)),
            failed.notices,
        )

        val unsupported =
            draw(
                page(AccountPage.AddWebAuthn(passkey = false)),
                data,
                passkeys = false,
                webAuthn = false,
            )

        assertEquals(
            listOf(
                FormMessage(
                    FormMessage.Tone.WARNING,
                    said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_DEVICE_UNSUPPORTED),
                )
            ),
            unsupported.notices,
        )
        assertTrue(unsupported.textFields.isEmpty())
        assertEquals(
            listOf<FormAction>(FormAction.StartAuthenticatorSetup),
            unsupported.linkActions,
        )
    }

    @Test
    fun addingAPasskeyIsBusyWithItsWaitingWordsAndAbsentWithoutPasskeys() {
        val data = held(listOf("password"))
        val adding =
            draw(
                page(AccountPage.AddWebAuthn(passkey = true)),
                data,
                activity = FormAction.AddKey(passkey = true),
            )
        val button = adding.buttons.last()

        assertEquals(said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_PAGE_TITLE), adding.heading)
        assertTrue(button.busy)
        assertEquals(said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_WAITING), button.busyLabel)

        val notice =
            FormMessage(
                FormMessage.Tone.SUCCESS,
                said(AccountWordingKey.NOTICE_PASSKEY_ADDED, "Pixel"),
            )

        assertEquals(notice, draw(page(AccountPage.Security(data), notice), data).alert)

        val unsupported =
            draw(page(AccountPage.AddWebAuthn(passkey = true)), data, passkeys = false)

        assertEquals(
            listOf(
                FormMessage(
                    FormMessage.Tone.WARNING,
                    said(AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_DEVICE_UNSUPPORTED),
                )
            ),
            unsupported.notices,
        )
        assertTrue(unsupported.buttons.isEmpty())
    }

    @Test
    fun anEnvironmentThatRunsNoPasskeyForAPhoneAppOffersNoPasskeyNoKeyNoPrompt() {
        val config = AccountFixtures.config(mapOf("native_passkeys_available" to false))
        val screens =
            AccountScreens(
                config = config,
                words = AccountFixtures.words,
                fields = FormFields(),
                platform = FormPlatform(passkeys = true, webAuthn = true),
                hasReturnUrl = true,
                timeZone = TimeZone.getTimeZone("UTC"),
                data = held(listOf("webauthn", "totp")),
            )

        assertEquals(FormPlatform(passkeys = false, webAuthn = false), screens.platform)

        val security = screens.describe(AccountState(AccountPage.Security(AccountFixtures.plain())))

        assertFalse(security.blocks.toString().contains("AddSignInPasskey"))

        val stepUp =
            screens.describe(AccountState(AccountPage.StepUp(StepUpPage(AccountPurpose.Add))))

        assertNotNull(stepUp.textField(FieldKey.CODE))
        assertFalse(stepUp.blocks.toString().contains("ProveWithPasskey"))
    }

    // Codes and confirming

    @Test
    fun recoveryCodesOfferCopyBesideSaveOrShareThenContinueWithNoWayBack() {
        val data = held(listOf("totp"))
        val content = draw(page(AccountPage.Codes(CodesPage(listOf("aaaa-bbbb")))), data)

        assertNull(content.back)
        assertEquals(
            listOf(
                FormAction.Copy("aaaa-bbbb"),
                FormAction.Share("aaaa-bbbb"),
                FormAction.ContinueFromCodes,
            ),
            content.buttons.map { it.action },
        )
        assertEquals(
            listOf(FormIcon.COPY, FormIcon.SHARE),
            content.buttons.take(2).map { it.icon },
        )

        val unticked =
            draw(page(AccountPage.Codes(CodesPage(listOf("aaaa-bbbb"), ackError = true))), data)

        assertEquals(FocusTarget.Field(FieldKey.ACKNOWLEDGEMENT), unticked.focus)
    }

    @Test
    fun signOutEverywhereHasTheBoxForThisDeviceAndCancelBesideTheRedButton() {
        val data = held(listOf("password"))
        val content = draw(page(AccountPage.Confirm(ConfirmKind.SIGN_OUT_EVERYWHERE)), data)

        assertEquals(said(AccountWordingKey.CONFIRM_SIGN_OUT_EVERYWHERE_TITLE), content.heading)
        assertNotNull(content.signupField(FieldKey.INCLUDE_THIS_DEVICE))
        assertEquals(
            listOf(ButtonStyle.SECONDARY, ButtonStyle.DANGER),
            content.buttons.map { it.style },
        )
        assertEquals(FormAction.BackToSecurity, content.buttons.first().action)

        val devices = draw(page(AccountPage.Confirm(ConfirmKind.REVOKE_ALL_DEVICES)), data)

        assertEquals(said(AccountWordingKey.CONFIRM_REVOKE_ALL_DEVICES_TITLE), devices.heading)
        assertFalse(devices.blocks.any { it is Block.SignupField })
    }

    @Test
    fun addMethodKeyUnusable() {
        val cards = { data: AccountOverview ->
            draw(page(AccountPage.AddMethod), data, passkeys = false, webAuthn = false)
                .sections
                .flatten()
                .filterIsInstance<Block.Choice>()
                .map { it.choice.action }
        }

        assertEquals(listOf(FormAction.StartAuthenticatorSetup), cards(held(listOf("totp"))))
        assertTrue(
            cards(held(listOf("totp"), mapOf("second_factor_kinds" to listOf("webauthn"))))
                .isEmpty()
        )
    }
}
