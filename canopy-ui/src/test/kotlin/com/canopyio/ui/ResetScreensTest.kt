package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Asking for a password reset, and resetting it by an emailed code or by a link, state by state.
 */
class ResetScreensTest {
    private val email = "ada@example.test"
    private val words = FormFixtures.words

    private fun t(key: WordingKey, vars: WordVars = emptyMap()): String = words.get(key, vars)

    private fun screens(fields: FormFields = FormFields(), activity: FormAction? = null): Screens =
        FormFixtures.screens(FormFixtures.flow(), fields, activity?.let { Activity(it) })

    private fun draw(
        page: SignInPage,
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
        alert: FormMessage? = null,
    ): ScreenContent = screens(fields, activity).describe(SignInState(page, alert))

    private fun resetCode(
        updated: Boolean = false,
        errorField: ResetPasswordCodePage.ErrorField? = null,
    ): SignInPage = SignInPage.ResetPasswordCode(ResetPasswordCodePage(email, updated, errorField))

    private val ScreenContent.fields: List<FieldBlock>
        get() = blocks.mapNotNull {
            when (it) {
                is Block.Field -> it.field
                is Block.CodeField -> it.field
                else -> null
            }
        }

    private fun ScreenContent.field(key: FieldKey): FieldBlock = fields.first { it.key == key }

    private fun ScreenContent.button(action: FormAction): ButtonBlock =
        blocks.filterIsInstance<Block.Button>().map { it.button }.first { it.action == action }

    private val ScreenContent.actions: List<FormAction>
        get() = blocks.filterIsInstance<Block.Links>().flatMap { it.links }.map { it.action }

    @Test
    fun forgotPasswordAsksTheEmailAndSendsACode() {
        val content = draw(SignInPage.ForgotPassword)

        assertEquals(t(WordingKey.FORGOT_PASSWORD_TITLE), content.heading)
        assertEquals(t(WordingKey.FORM_RESET_SUBTITLE), content.subtitle)
        assertEquals(FieldRole.EMAIL, content.field(FieldKey.EMAIL).role)
        assertEquals(
            t(WordingKey.FORM_RESET_SEND),
            content.button(FormAction.RequestPasswordReset).label,
        )
        assertEquals(FocusTarget.Field(FieldKey.EMAIL), content.focus)
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun aCodeSentAsksTheCodeAndTheNewPasswordForTheAddressItWentTo() {
        val screens = screens()
        val content = screens.describe(SignInState(resetCode()))

        assertEquals(
            t(WordingKey.FORM_RESET_CODE_BODY, mapOf("email" to WordValue.of(email))),
            content.subtitle,
        )
        assertTrue(content.subtitle.orEmpty().contains(email))
        assertEquals(t(WordingKey.FORM_RESET_CODE_LABEL), content.field(FieldKey.CODE).label)
        assertEquals(
            listOf(FieldKey.CODE, FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD),
            content.fields.map { it.key },
        )
        assertEquals(
            t(WordingKey.RESET_PASSWORD_POLICY_HINT, screens.policy()),
            content.field(FieldKey.CONFIRM_PASSWORD).note,
        )
        assertEquals(
            t(WordingKey.FORM_RESET_RESEND),
            content.button(FormAction.ResendPasswordResetCode).label,
        )
    }

    @Test
    fun resetByCodeEmptyOrTypedFocusesTheCodeAndRefusesNothing() {
        val empty = draw(resetCode())
        val typed =
            draw(
                resetCode(),
                FormFields(email = email, password = "new-secret", code = "123456"),
            )

        assertEquals(empty, typed)
        assertEquals(FocusTarget.Field(FieldKey.CODE), empty.focus)
        assertTrue(empty.fields.all { it.error == null })
        assertEquals(FieldRole.NEW_PASSWORD, empty.field(FieldKey.PASSWORD).role)
        assertEquals(FieldRole.ONE_TIME_CODE, empty.field(FieldKey.CODE).role)
        assertEquals(CODE_LENGTH, empty.field(FieldKey.CODE).maxLength)
    }

    @Test
    fun resetByCodeMismatchIsSaidBesideTheSecondPasswordAndTheFirstTakesFocus() {
        val content =
            draw(resetCode(errorField = ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD))

        assertEquals(
            t(WordingKey.RESET_PASSWORD_ENTER_SAME_TWICE),
            content.field(FieldKey.CONFIRM_PASSWORD).error,
        )
        assertNull(content.field(FieldKey.PASSWORD).error)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
    }

    @Test
    fun resetByCodeBreachedIsSaidBesideTheFirstPassword() {
        val words =
            Words(FormFixtures.text(refusals = mapOf("auth.password_breached" to "Breached.")))
        val flow =
            SignInFlow(
                FormFixtures.config(FormFixtures.everyWay),
                words,
                FormPlatform(true, true),
                true,
            )
        val alert = flow.refusal(FormFixtures.refused("auth.password_breached"))
        val content =
            FormFixtures.screens(flow)
                .describe(
                    SignInState(
                        resetCode(errorField = ResetPasswordCodePage.ErrorField.PASSWORD),
                        alert,
                    )
                )

        assertEquals(
            words.get(WordingKey.RESET_PASSWORD_CHOOSE_DIFFERENT),
            content.field(FieldKey.PASSWORD).error,
        )
        assertEquals(FormMessage(FormMessage.Tone.ERROR, "Breached."), content.alert)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
    }

    @Test
    fun resetByCodeSavingMakesTheButtonBusy() {
        val content = draw(resetCode(), activity = FormAction.ResetPasswordWithCode)

        assertTrue(content.button(FormAction.ResetPasswordWithCode).busy)
        assertTrue(content.fields.all { it.disabled })
    }

    @Test
    fun resetByCodeUpdatedSaysSoWithTheWayToSignIn() {
        val content = draw(resetCode(updated = true))

        assertEquals(t(WordingKey.RESET_PASSWORD_SUCCESS_TITLE), content.heading)
        assertEquals(
            FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.RESET_PASSWORD_SUCCESS)),
            content.alert,
        )
        assertTrue(content.fields.isEmpty())
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun resetByCodeNotValidIsSaidInTheAlertAndTheCodeTakesFocus() {
        val alert = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.FORM_RESET_CODE_INVALID))
        val content =
            draw(resetCode(errorField = ResetPasswordCodePage.ErrorField.CODE), alert = alert)

        assertEquals(alert, content.alert)
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
    }

    @Test
    fun resetByLinkAsksTheNewPasswordTwice() {
        val content = draw(SignInPage.ResetPassword(ResetPasswordPage("t")))

        assertEquals(t(WordingKey.RESET_PASSWORD_SUBTITLE), content.subtitle)
        assertEquals(
            listOf(FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD),
            content.fields.map { it.key },
        )
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
        assertEquals(
            t(WordingKey.RESET_PASSWORD_SUBMIT),
            content.button(FormAction.ResetPasswordWithLink).label,
        )
    }

    @Test
    fun resetByLinkMismatchMarksAndFocusesTheSecondPassword() {
        val content =
            draw(
                SignInPage.ResetPassword(
                    ResetPasswordPage("t", errorField = PasswordField.CONFIRM_PASSWORD)
                )
            )

        assertEquals(
            t(WordingKey.RESET_PASSWORD_ENTER_SAME_TWICE),
            content.field(FieldKey.CONFIRM_PASSWORD).error,
        )
        assertEquals(FocusTarget.Field(FieldKey.CONFIRM_PASSWORD), content.focus)
    }

    @Test
    fun resetByLinkUpdatedSaysSoWithTheWayToSignIn() {
        val content =
            draw(
                SignInPage.ResetPassword(ResetPasswordPage("t", ResetPasswordPage.Outcome.Updated))
            )

        assertEquals(t(WordingKey.RESET_PASSWORD_SUCCESS_TITLE), content.heading)
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun aRefusedResetLinkSaysWhyAndOffersANewOne() {
        for ((refusal, title, icon) in
            listOf(
                Triple(
                    LinkRefusal.EXPIRED,
                    WordingKey.RESET_PASSWORD_REFUSED_EXPIRED_TITLE,
                    FormIcon.CLOCK,
                ),
                Triple(
                    LinkRefusal.USED,
                    WordingKey.RESET_PASSWORD_REFUSED_USED_TITLE,
                    FormIcon.LOCK,
                ),
                Triple(
                    LinkRefusal.REPLACED,
                    WordingKey.RESET_PASSWORD_REFUSED_REPLACED_TITLE,
                    FormIcon.MAIL,
                ),
                Triple(
                    LinkRefusal.INVALID,
                    WordingKey.RESET_PASSWORD_REFUSED_INVALID_TITLE,
                    FormIcon.LOCK,
                ),
            )) {
            val content =
                draw(
                    SignInPage.ResetPassword(
                        ResetPasswordPage("t", ResetPasswordPage.Outcome.Refused(refusal))
                    )
                )

            assertEquals(t(title), content.heading)
            assertEquals(ScreenMark(icon, ScreenMark.Tone.QUIET), content.mark)
            assertEquals(listOf(FormAction.ShowForgotPassword), content.actions)
            assertTrue(content.fields.isEmpty())
        }
    }
}
