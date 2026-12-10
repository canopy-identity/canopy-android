package com.canopyio.ui

import com.canopyio.DirectAuthConfig
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignInStep
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screens after the first sign-in step, state by state: the second factor, setting one up and
 * the recovery codes of a factor just set up, as the describers make them from the recorded
 * configuration and words.
 */
class MfaScreensTest {
    private val words = FormFixtures.words

    private val otpauth =
        "otpauth://totp/Example:ada%40example.test?secret=JBSWY3DPEHPK3PXP&issuer=Example"

    private fun config(days: Int = 0, passkeyLogin: Boolean = false): DirectAuthConfig =
        FormFixtures.config(
            FormFixtures.everyWay +
                mapOf(
                    "mfa_trusted_device_days" to days,
                    "passkey_login_enabled" to passkeyLogin,
                    "native_passkeys_available" to true,
                )
        )

    private fun flow(
        days: Int = 0,
        passkeyLogin: Boolean = false,
        webAuthn: Boolean = true,
    ): SignInFlow =
        SignInFlow(
            config(days, passkeyLogin),
            words,
            FormPlatform(passkeys = false, webAuthn = webAuthn),
            true,
        )

    private fun draw(
        state: SignInState,
        flow: SignInFlow = flow(),
        activity: FormAction? = null,
    ): ScreenContent =
        FormFixtures.screens(flow, FormFields(), activity?.let { Activity(it) }).describe(state)

    private fun t(key: WordingKey, vararg vars: Pair<String, Int>): String =
        words.get(key, vars.associate { (name, value) -> name to WordValue.of(value) })

    // Reading what is drawn

    private val ScreenContent.fields: List<FieldBlock>
        get() = blocks.mapNotNull {
            when (it) {
                is Block.Field -> it.field
                is Block.CodeField -> it.field
                else -> null
            }
        }

    private fun ScreenContent.field(key: FieldKey): FieldBlock = fields.first { it.key == key }

    private val ScreenContent.buttons: List<ButtonBlock>
        get() = blocks.flatMap {
            when (it) {
                is Block.Button -> listOf(it.button)
                is Block.Actions -> it.buttons
                else -> emptyList()
            }
        }

    private fun ScreenContent.button(action: FormAction): ButtonBlock = buttons.first {
        it.action == action
    }

    private val ScreenContent.notices: List<FormMessage>
        get() = blocks.mapNotNull { (it as? Block.Notice)?.message }

    private val ScreenContent.rows: List<MethodRow>
        get() = blocks.flatMap { (it as? Block.MethodRows)?.rows?.rows.orEmpty() }

    private val ScreenContent.checkboxes: List<SignupFieldBlock>
        get() = blocks.mapNotNull { block ->
            (block as? Block.SignupField)?.field?.takeIf {
                it.control == SignupFieldBlock.Control.Checkbox
            }
        }

    private val ScreenContent.links: List<FormAction>
        get() = blocks.flatMap {
            when (it) {
                is Block.Links -> it.links.map { link -> link.action }
                is Block.Footnote -> listOf(it.footnote.link.action)
                else -> emptyList()
            }
        }

    // The second factor

    private fun challenge(
        factors: List<MfaFactor> =
            listOf(MfaFactor.TOTP, MfaFactor.EMAIL_OTP, MfaFactor.RECOVERY_CODE),
        active: MfaFactor = MfaFactor.TOTP,
        change: (MfaChallengePage) -> MfaChallengePage = { it },
    ): SignInState =
        SignInState(SignInPage.MfaChallenge(change(MfaChallengePage("challenge", factors, active))))

    @Test
    fun anAuthenticatorCodeHasItsFieldFocusedAndVerify() {
        val content = draw(challenge())
        val code = content.field(FieldKey.CODE)

        assertEquals(t(WordingKey.MFA_CHALLENGE_TITLE), content.heading)
        assertEquals(t(WordingKey.MFA_CHALLENGE_TOTP_LABEL), code.label)
        assertEquals(t(WordingKey.MFA_CHALLENGE_TOTP_HINT), code.hint)
        assertEquals(FieldRole.ONE_TIME_CODE, code.role)
        assertEquals(6, code.maxLength)
        assertEquals(FormAction.VerifyMfaCode, code.submit)
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
        assertEquals(
            t(WordingKey.MFA_CHALLENGE_VERIFY),
            content.button(FormAction.VerifyMfaCode).label,
        )
    }

    @Test
    fun anEmailedCodeToSendSaysWhyAndFocusesTheButton() {
        val content = draw(challenge(active = MfaFactor.EMAIL_OTP))

        assertEquals(
            Block.Paragraph(t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SEND_HINT)),
            content.blocks.first(),
        )
        assertEquals(
            t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SEND),
            content.button(FormAction.SendMfaEmailCode).label,
        )
        assertTrue(content.fields.isEmpty())
        assertEquals(FocusTarget.Button(FormAction.SendMfaEmailCode), content.focus)
    }

    @Test
    fun anEmailedCodeSentTakesTheCodeAndOffersToSendItAgain() {
        val content = draw(challenge(active = MfaFactor.EMAIL_OTP) { it.copy(emailOtpSent = true) })
        val code = content.field(FieldKey.CODE)

        assertEquals(t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_LABEL), code.label)
        assertEquals(t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SENT_HINT), code.hint)
        assertEquals(8, code.maxLength)
        assertEquals(ButtonStyle.SECONDARY, content.button(FormAction.ResendMfaEmailCode).style)
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
    }

    @Test
    fun sendingTheEmailedCodeAgainBusiesSendAgain() {
        val content =
            draw(
                challenge(active = MfaFactor.EMAIL_OTP) { it.copy(emailOtpSent = true) },
                activity = FormAction.ResendMfaEmailCode,
            )

        assertTrue(content.button(FormAction.ResendMfaEmailCode).busy)
        assertTrue(content.button(FormAction.VerifyMfaCode).disabled)
    }

    @Test
    fun anEmailedCodeAskedTooSoonIsRefusedInTheAlert() {
        val flow = flow()
        val alert = flow.refusal(FormFixtures.refused("mfa.email_otp_rate_limited"))
        val state =
            challenge(active = MfaFactor.EMAIL_OTP) { it.copy(emailOtpSent = true) }
                .copy(alert = alert)

        assertEquals(alert, draw(state, flow).alert)
        assertEquals(FormMessage.Tone.ERROR, alert.tone)
    }

    @Test
    fun aSecurityKeyWaitingSaysSoOnItsButton() {
        val content =
            draw(
                challenge(listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP), MfaFactor.WEBAUTHN),
                activity = FormAction.VerifyMfaWebAuthn,
            )
        val button = content.button(FormAction.VerifyMfaWebAuthn)

        assertEquals(
            Block.Paragraph(t(WordingKey.MFA_CHALLENGE_WEBAUTHN_HINT)),
            content.blocks.first(),
        )
        assertEquals(t(WordingKey.MFA_CHALLENGE_WEBAUTHN_CTA), button.label)
        assertTrue(button.busy)
        assertEquals(t(WordingKey.MFA_CHALLENGE_WEBAUTHN_WAITING), button.busyLabel)
    }

    @Test
    fun aSecurityKeyThatFailedSaysSoInItsPanelNotTheAlert() {
        val content =
            draw(
                challenge(listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP), MfaFactor.WEBAUTHN) {
                    it.copy(webauthnFailed = true)
                }
            )

        assertEquals(
            listOf(FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_CHALLENGE_WEBAUTHN_ERROR))),
            content.notices,
        )
        assertNull(content.alert)
        assertEquals(FocusTarget.Button(FormAction.VerifyMfaWebAuthn), content.focus)
    }

    @Test
    fun aRecoveryCodeTakesLettersAndDigitsNineteenLong() {
        val code = draw(challenge(active = MfaFactor.RECOVERY_CODE)).field(FieldKey.CODE)

        assertEquals(t(WordingKey.MFA_CHALLENGE_RECOVERY_LABEL), code.label)
        assertEquals(t(WordingKey.MFA_CHALLENGE_RECOVERY_HINT), code.hint)
        assertEquals(FieldRole.RECOVERY_CODE, code.role)
        assertEquals(19, code.maxLength)
    }

    @Test
    fun aChoiceOfFactorsDrawsARowEachWithTheOneShownSelected() {
        val every =
            listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP, MfaFactor.EMAIL_OTP, MfaFactor.RECOVERY_CODE)
        val rows = draw(challenge(every, MfaFactor.EMAIL_OTP)).rows

        assertEquals(every.map { FormAction.ChooseFactor(it) }, rows.map { it.action })
        assertEquals(
            listOf(FormIcon.KEY, FormIcon.PHONE, FormIcon.MAIL, FormIcon.LOCK),
            rows.map { it.icon },
        )
        assertEquals(listOf(false, false, true, false), rows.map { it.selected })
        assertEquals(t(WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_TITLE), rows.first().title)
        assertEquals(t(WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_DETAIL), rows.first().detail)
    }

    @Test
    fun oneFactorOnlyDrawsNoRowsToChooseFrom() {
        assertTrue(draw(challenge(listOf(MfaFactor.TOTP))).rows.isEmpty())
    }

    @Test
    fun aWrongCodeForEachFactorIsMarkedBesideTheFieldAndRefusedAbove() {
        val flow = flow()

        listOf(
                MfaFactor.TOTP to "mfa.totp_code_invalid",
                MfaFactor.RECOVERY_CODE to "mfa.recovery_code_invalid",
                MfaFactor.EMAIL_OTP to "mfa.email_otp_code_invalid",
            )
            .forEach { (factor, code) ->
                val alert = flow.refusal(FormFixtures.refused(code, status = 401))
                val state =
                    challenge(active = factor) { it.copy(fieldError = true, emailOtpSent = true) }
                        .copy(alert = alert)
                val content = draw(state, flow)

                assertEquals(
                    t(WordingKey.MFA_CHALLENGE_CHECK_CODE),
                    content.field(FieldKey.CODE).error,
                )
                assertEquals(alert, content.alert)
            }
    }

    @Test
    fun aLockedChallengeSaysWhyAndLeavesOnlyTheWayBack() {
        val flow = flow()
        val page = MfaChallengePage("challenge", listOf(MfaFactor.TOTP), MfaFactor.TOTP)
        val state = flow.challengeEnded(FormFixtures.refused("mfa.challenge_locked", 401), page)!!
        val content = draw(state, flow)

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_CHALLENGE_LOCKED)),
            content.alert,
        )
        assertTrue(content.fields.isEmpty())
        assertTrue(content.buttons.isEmpty())
        assertEquals(listOf(FormAction.OpenSignIn), content.links)
    }

    @Test
    fun anExpiredChallengeSaysWhyAndLeavesOnlyTheWayBack() {
        val flow = flow()
        val page = MfaChallengePage("challenge", listOf(MfaFactor.TOTP), MfaFactor.TOTP)
        val state = flow.challengeEnded(FormFixtures.refused("mfa.challenge_invalid", 401), page)!!
        val content = draw(state, flow)

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_CHALLENGE_EXPIRED)),
            content.alert,
        )
        assertEquals(listOf(FormAction.OpenSignIn), content.links)
    }

    @Test
    fun onlyASecurityKeyOnADeviceThatCannotUseOneSaysWhyWithTheWayBack() {
        val flow = flow(webAuthn = false)
        val step =
            flow.afterStep(
                SignInStep.MfaRequired("c", listOf("webauthn"), "", FormFixtures.identity),
                null,
                fromSignUp = false,
                verifyShown = false,
            )
        val content = draw(step.state, flow)

        assertEquals(
            FormMessage(
                FormMessage.Tone.ERROR,
                t(WordingKey.MFA_ENROLL_WEBAUTHN_UNSUPPORTED_DEVICE),
            ),
            content.alert,
        )
        assertEquals(listOf(FormAction.OpenSignIn), content.links)
    }

    @Test
    fun rememberThisDeviceShowsWhereTheEnvironmentTrustsADevice() {
        val box = draw(challenge(), flow(days = 30)).checkboxes.single()

        assertEquals(FieldKey.REMEMBER_DEVICE, box.key)
        assertEquals(t(WordingKey.MFA_CHALLENGE_REMEMBER_DEVICE_LABEL, "days" to 30), box.label)
        assertFalse(box.required)
    }

    @Test
    fun rememberThisDeviceHidesWhereTheEnvironmentTrustsNoDevice() {
        listOf(MfaFactor.TOTP, MfaFactor.RECOVERY_CODE, MfaFactor.WEBAUTHN).forEach { active ->
            val content =
                draw(
                    challenge(
                        listOf(MfaFactor.WEBAUTHN, MfaFactor.TOTP, MfaFactor.RECOVERY_CODE),
                        active,
                    ),
                    flow(days = 0),
                )

            assertTrue(content.checkboxes.isEmpty())
        }
    }

    // Setting up a second factor

    private val totp: MfaEnrollmentTotp =
        MfaEnrollmentTotp.fromJson(
            JSONObject().put("otpauth_uri", otpauth).put("manual_entry_key", "JBSWY3DPEHPK3PXP")
        )

    private val bothWays = listOf(MfaEnrollmentFactor.TOTP, MfaEnrollmentFactor.WEBAUTHN)

    private fun enroll(
        factors: List<MfaEnrollmentFactor> = bothWays,
        active: MfaEnrollmentFactor = MfaEnrollmentFactor.TOTP,
        change: (MfaEnrollPage) -> MfaEnrollPage = { it },
    ): SignInState =
        SignInState(
            SignInPage.MfaEnroll(
                change(
                    MfaEnrollPage(
                        "enrol",
                        factors,
                        if (MfaEnrollmentFactor.TOTP in factors) totp else null,
                        active,
                    )
                )
            )
        )

    private val keyBox =
        Block.CopyBox(
            CopyBoxBlock(
                "JBSWY3DPEHPK3PXP",
                FormFixtures.words.get(WordingKey.SHELL_COPY),
                FormFixtures.words.get(WordingKey.SHELL_COPIED),
                FormFixtures.words.get(WordingKey.MFA_ENROLL_MANUAL_KEY),
            )
        )

    @Test
    fun settingUpOffersTheAuthenticatorAppOrASecurityKey() {
        val content = draw(enroll())
        val rows = content.rows

        assertEquals(t(WordingKey.MFA_ENROLL_TITLE), content.heading)
        assertEquals(bothWays.map { FormAction.ChooseEnrollFactor(it) }, rows.map { it.action })
        assertEquals(
            listOf(
                t(WordingKey.MFA_ENROLL_METHODS_TOTP_TITLE),
                t(WordingKey.MFA_ENROLL_METHODS_WEBAUTHN_TITLE),
            ),
            rows.map { it.title },
        )
        assertEquals(listOf(true, false), rows.map { it.selected })
    }

    @Test
    fun theAuthenticatorCardOnSetUpSaysToOpenTheAppOrCopyTheKey() {
        val rows = draw(enroll()).rows

        // A phone shows no QR code: the card reads the line written for a phone.
        assertEquals("Open your app, or copy the key into it", rows.first().detail)
        assertEquals(t(WordingKey.MFA_ENROLL_METHODS_TOTP_OPEN_DETAIL), rows.first().detail)
        assertEquals(t(WordingKey.MFA_ENROLL_METHODS_WEBAUTHN_DETAIL), rows.last().detail)
    }

    @Test
    fun theChallengeKeepsItsOwnAuthenticatorLine() {
        val row =
            draw(challenge()).rows.first { it.action == FormAction.ChooseFactor(MfaFactor.TOTP) }

        assertEquals(t(WordingKey.MFA_CHALLENGE_METHODS_TOTP_DETAIL), row.detail)
    }

    @Test
    fun theAuthenticatorAppStepsOpenItOrCopyTheKeyThenTakeTheFirstCode() {
        val content = draw(enroll(listOf(MfaEnrollmentFactor.TOTP)))

        assertEquals(
            listOf(
                Block.Step(1, t(WordingKey.MFA_ENROLL_OPEN_STEP)),
                Block.Paragraph(t(WordingKey.MFA_ENROLL_OPEN_BODY)),
                Block.Button(
                    ButtonBlock(
                        label = t(WordingKey.MFA_ENROLL_OPEN_APP),
                        action = FormAction.OpenAuthenticator(otpauth),
                        style = ButtonStyle.SECONDARY,
                        isMain = false,
                        accessibilityLabel = t(WordingKey.MFA_ENROLL_OPEN_APP),
                    )
                ),
                keyBox,
                Block.Step(2, t(WordingKey.MFA_ENROLL_VERIFY_STEP)),
            ),
            content.blocks.take(5),
        )
        assertEquals(
            listOf(false, true),
            content.sections.first().mapNotNull { (it as? Block.Group)?.group?.ruled },
        )
        assertEquals(
            t(WordingKey.MFA_ENROLL_NAME_LABEL),
            content.field(FieldKey.FACTOR_LABEL).label,
        )
        assertEquals(80, content.field(FieldKey.FACTOR_LABEL).maxLength)
        assertEquals(FieldRole.ONE_TIME_CODE, content.field(FieldKey.CODE).role)
        assertEquals(
            t(WordingKey.MFA_ENROLL_VERIFY_AND_CONTINUE),
            content.button(FormAction.EnrollTotp).label,
        )
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
        assertTrue(content.rows.isEmpty())
        assertFalse(content.blocks.any { it is Block.CodeGrid })
    }

    @Test
    fun theFactorNameMovesOnToTheCodeWhichSetsItUp() {
        val content = draw(enroll(listOf(MfaEnrollmentFactor.TOTP)))

        assertEquals(
            listOf(FieldKey.FACTOR_LABEL to FieldKey.CODE, FieldKey.CODE to null),
            nextFields(content.blocks).map { (field, next) -> field.key to next },
        )
    }

    @Test
    fun noAuthenticatorAppOpenedIsSaidUnderTheButton() {
        val content =
            draw(enroll(listOf(MfaEnrollmentFactor.TOTP)) { it.copy(appNotOpened = true) })

        assertEquals(
            listOf(FormMessage(FormMessage.Tone.WARNING, t(WordingKey.MFA_ENROLL_NO_APP))),
            content.notices,
        )
    }

    @Test
    fun aRejectedCodeIsRefusedWithTheSameKeyShown() {
        val flow = flow()
        val alert = flow.refusal(FormFixtures.refused("mfa.totp_code_invalid"))
        val content = draw(enroll(listOf(MfaEnrollmentFactor.TOTP)).copy(alert = alert), flow)

        assertEquals(alert, content.alert)
        assertTrue(keyBox in content.blocks)
    }

    @Test
    fun aSecurityKeySaysWhatItDoesAndTakesItsNameAndTheButton() {
        val content = draw(enroll(active = MfaEnrollmentFactor.WEBAUTHN), flow(passkeyLogin = true))

        assertEquals(
            Block.Paragraph(t(WordingKey.MFA_ENROLL_WEBAUTHN_BODY_DEVICE)),
            content.blocks.first(),
        )
        assertTrue(Block.Paragraph(t(WordingKey.MFA_ENROLL_WEBAUTHN_SIGNS_IN)) in content.blocks)
        assertNull(content.field(FieldKey.FACTOR_LABEL).submit)
        assertEquals(
            t(WordingKey.MFA_ENROLL_WEBAUTHN_CTA),
            content.button(FormAction.EnrollWebAuthn).label,
        )
        assertEquals(FocusTarget.Button(FormAction.EnrollWebAuthn), content.focus)
        assertEquals(listOf(false, true), content.rows.map { it.selected })
    }

    @Test
    fun aSecurityKeyWaitsAndFails() {
        val onlyKey = listOf(MfaEnrollmentFactor.WEBAUTHN)
        val busy =
            draw(
                    enroll(onlyKey, MfaEnrollmentFactor.WEBAUTHN),
                    activity = FormAction.EnrollWebAuthn,
                )
                .button(FormAction.EnrollWebAuthn)
        val failed =
            draw(enroll(onlyKey, MfaEnrollmentFactor.WEBAUTHN) { it.copy(webauthnFailed = true) })

        assertEquals(t(WordingKey.MFA_ENROLL_WEBAUTHN_WAITING), busy.busyLabel)
        assertEquals(
            listOf(FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_ENROLL_WEBAUTHN_ERROR))),
            failed.notices,
        )
    }

    @Test
    fun onlyAKeyOfferedOnADeviceThatCannotUseOneSaysWhyWithNoButton() {
        val flow = flow(webAuthn = false)
        val step =
            flow.afterStep(
                SignInStep.MfaEnrollmentRequired(
                    "e",
                    listOf("webauthn"),
                    null,
                    FormFixtures.identity,
                ),
                null,
                fromSignUp = false,
                verifyShown = false,
            )
        val content = draw(step.state, flow)

        assertEquals(
            listOf(
                FormMessage(
                    FormMessage.Tone.ERROR,
                    t(WordingKey.MFA_ENROLL_WEBAUTHN_UNSUPPORTED_DEVICE),
                )
            ),
            content.notices,
        )
        assertTrue(content.buttons.isEmpty())
    }

    @Test
    fun anExpiredSetupSaysWhyAndLeavesOnlyTheWayBack() {
        val content = draw(enroll { it.copy(expired = true) })

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_ENROLL_EXPIRED)),
            content.alert,
        )
        assertEquals(listOf(FormAction.OpenSignIn), content.links)
        assertTrue(content.fields.isEmpty())
    }

    // Recovery codes

    private val codes = listOf("AAAA-BBBB", "CCCC-DDDD")

    private fun recovery(ackError: Boolean = false): SignInState =
        SignInState(
            SignInPage.MfaEnrollmentCodes(
                MfaEnrollmentCodesPage(
                    AfterCodes.SignedIn(SignedInStep(FormFixtures.identity, null, codes, null)),
                    verify = true,
                    ackError = ackError,
                )
            )
        )

    @Test
    fun recoveryCodesShowTheWarningTheCodesCopyShareAndTheBox() {
        val content = draw(recovery())
        val text = codes.joinToString("\n")
        val box = content.checkboxes.single()

        assertEquals(t(WordingKey.RECOVERY_CODES_TITLE), content.heading)
        assertEquals(
            listOf(FormMessage(FormMessage.Tone.WARNING, t(WordingKey.RECOVERY_CODES_WARNING))),
            content.notices,
        )
        assertTrue(
            Block.CodeGrid(CodeGridBlock(codes, t(WordingKey.RECOVERY_CODES_LIST_LABEL))) in
                content.blocks
        )
        assertEquals(t(WordingKey.SHELL_COPY), content.button(FormAction.Copy(text)).label)
        assertEquals(t(WordingKey.SHELL_COPIED), content.button(FormAction.Copy(text)).doneLabel)
        assertEquals(
            t(WordingKey.RECOVERY_CODES_SHARE),
            content.button(FormAction.Share(text)).label,
        )
        assertEquals(t(WordingKey.RECOVERY_CODES_ACKNOWLEDGE), box.label)
        assertNull(box.error)
        assertEquals(
            t(WordingKey.RECOVERY_CODES_CONTINUE),
            content.button(FormAction.AcknowledgeRecoveryCodes).label,
        )
    }

    @Test
    fun copySaysCopiedBesideATickForAMomentAfterItCopied() {
        val copy = draw(recovery()).button(FormAction.Copy(codes.joinToString("\n")))

        assertEquals(
            ButtonFace(t(WordingKey.SHELL_COPY), FormIcon.COPY, false, copy.accessibilityLabel),
            ButtonFace.of(copy, done = false),
        )
        assertEquals(
            ButtonFace(t(WordingKey.SHELL_COPIED), null, true, t(WordingKey.SHELL_COPIED)),
            ButtonFace.of(copy, done = true),
        )
    }

    @Test
    fun aButtonWithNoDoneWordsKeepsItsLabelAfterItsWork() {
        val share = draw(recovery()).button(FormAction.Share(codes.joinToString("\n")))

        assertEquals(ButtonFace.of(share, done = false), ButtonFace.of(share, done = true))
    }

    @Test
    fun copyAndShareStandSideBySideAsEqualSecondaryButtons() {
        val actions = draw(recovery()).blocks.filterIsInstance<Block.Actions>().single()

        assertEquals(2, actions.buttons.size)
        assertTrue(actions.buttons.all { it.style == ButtonStyle.SECONDARY && !it.isMain })
        assertEquals(listOf(FormIcon.COPY, FormIcon.SHARE), actions.buttons.map { it.icon })
    }

    @Test
    fun anUntickedBoxShowsItsErrorAndTakesFocus() {
        val content = draw(recovery(ackError = true))

        assertEquals(
            t(WordingKey.RECOVERY_CODES_ACKNOWLEDGE_REQUIRED),
            content.checkboxes.single().error,
        )
        assertEquals(FocusTarget.Field(FieldKey.ACKNOWLEDGEMENT), content.focus)
    }
}
