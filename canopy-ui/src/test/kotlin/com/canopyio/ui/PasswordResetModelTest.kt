@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The model resetting a password: asking for the code, the reset by code, the reset by an emailed
 * link, and the marks the input checks leave on each.
 */
class PasswordResetModelTest {
    private val calls = FakeCalls()

    private suspend fun TestScope.opened(
        start: CanopySignInStart = CanopySignInStart.SignIn
    ): SignInModel {
        val model = FormModels.model(this, calls, start)

        model.load()
        advanceUntilIdle()

        return model
    }

    /** The reset-by-code screen for Ada, with the code and two passwords typed. */
    private suspend fun TestScope.resetCodeTyped(confirm: String = "new-secret"): SignInModel {
        val model = codeScreen()

        model.edit(FieldKey.CODE, "123456")
        model.edit(FieldKey.PASSWORD, "new-secret")
        model.edit(FieldKey.CONFIRM_PASSWORD, confirm)

        return model
    }

    private suspend fun TestScope.codeScreen(): SignInModel {
        val model = opened()

        model.perform(FormAction.ShowForgotPassword)
        model.edit(FieldKey.EMAIL, "ada@example.test")
        model.run(FormAction.RequestPasswordReset)

        return model
    }

    private fun resets(): Int = calls.made.count { it.startsWith("resetPasswordWithCode") }

    // Asking for the code

    @Test
    fun forgotPasswordWithTheEmailEmptyMarksIt() = runTest {
        val model = opened()

        model.perform(FormAction.ShowForgotPassword)
        model.run(FormAction.RequestPasswordReset)

        assertEquals(SignInPage.ForgotPassword, model.state?.page)
        assertEquals(model.word(WordingKey.FIELDS_REQUIRED), model.field(FieldKey.EMAIL).error)
        assertFalse(calls.made.any { it.startsWith("requestPasswordResetCode") })
    }

    @Test
    fun aCodeAskedForLeadsToTheScreenThatTakesIt() = runTest {
        val model = codeScreen()

        assertTrue(calls.made.contains("requestPasswordResetCode(ada@example.test, en)"))
        assertEquals(
            SignInState(SignInPage.ResetPasswordCode(ResetPasswordCodePage("ada@example.test"))),
            model.state,
        )
    }

    @Test
    fun aCodeRefusedKeepsTheAddressAndSaysWhy() = runTest {
        val refusal = FormFixtures.refused("request.rate_limited", 429)

        calls.resetRequest = { throw refusal }

        val model = codeScreen()

        assertEquals(SignInPage.ForgotPassword, model.state?.page)
        assertEquals(model.flow?.refusal(refusal), model.state?.alert)
        assertEquals("ada@example.test", model.fields.email)
    }

    // The reset by code

    @Test
    fun theCodeAndBothPasswordsEmptyAreMarkedTheCodeFocused() = runTest {
        val model = codeScreen()

        model.run(FormAction.ResetPasswordWithCode)

        val required = model.word(WordingKey.FIELDS_REQUIRED)

        assertEquals(required, model.field(FieldKey.CODE).error)
        assertEquals(required, model.field(FieldKey.PASSWORD).error)
        assertEquals(required, model.field(FieldKey.CONFIRM_PASSWORD).error)
        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)
        assertNull(model.state?.alert)
        assertEquals(0, resets())
    }

    @Test
    fun twoPasswordsThatDifferSendNothingKeepTheCodeAndAskThePasswordsAgain() = runTest {
        val model = resetCodeTyped(confirm = "other-secret")

        model.run(FormAction.ResetPasswordWithCode)

        assertEquals(0, resets())
        assertEquals(model.word(WordingKey.RESET_PASSWORD_MISMATCH), model.state?.alert?.text)
        assertNotNull(model.field(FieldKey.CONFIRM_PASSWORD).error)
        assertEquals("123456", model.fields.code)
        assertEquals("", model.fields.password)
        assertEquals("", model.fields.confirmPassword)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), model.content?.focus)
    }

    @Test
    fun aRefusalNotAboutTheCodeKeepsTheCodeAndAsksThePasswordsAgain() = runTest {
        for (code in
            listOf("auth.password_breached", "request.rate_limited", "request.validation_failed")) {
            calls.made.clear()

            val model = resetCodeTyped()

            calls.resetWithCode = { throw FormFixtures.refused(code) }
            model.run(FormAction.ResetPasswordWithCode)

            assertEquals(code, 1, resets())
            assertEquals(code, "123456", model.fields.code)
            assertEquals(code, "", model.fields.password)
            assertEquals(code, "", model.fields.confirmPassword)
            calls.resetWithCode = {}
        }
    }

    @Test
    fun theCodeRefusedIsForgottenWithThePasswordsAndFocused() = runTest {
        val model = resetCodeTyped()

        calls.resetWithCode = { throw FormFixtures.refused("auth.reset_code_invalid") }
        model.run(FormAction.ResetPasswordWithCode)

        assertEquals("", model.fields.code)
        assertEquals("", model.fields.password)
        assertEquals(model.word(WordingKey.FORM_RESET_CODE_INVALID), model.state?.alert?.text)
        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)
    }

    @Test
    fun aCodeThatResetsSaysThePasswordChanged() = runTest {
        val model = resetCodeTyped()

        model.run(FormAction.ResetPasswordWithCode)

        assertTrue(calls.made.contains("resetPasswordWithCode(ada@example.test, 123456)"))
        assertEquals(
            SignInPage.ResetPasswordCode(ResetPasswordCodePage("ada@example.test", updated = true)),
            model.state?.page,
        )
        assertEquals(FormFields(email = "ada@example.test"), model.fields)
    }

    @Test
    fun aNewCodeGoesToTheSameAddressAndTheCodeTypedGoesWithThePasswords() = runTest {
        val model = resetCodeTyped()

        calls.made.clear()
        model.run(FormAction.ResendPasswordResetCode)

        assertEquals(listOf("requestPasswordResetCode(ada@example.test, en)"), calls.made)
        assertEquals(FormMessage.Tone.SUCCESS, model.state?.alert?.tone)
        assertTrue(
            model.state
                ?.alert
                ?.text
                .orEmpty()
                .startsWith(
                    model.words!!.get(
                        WordingKey.FORM_RESET_CODE_RESENT,
                        mapOf("email" to WordValue.of("ada@example.test")),
                    )
                )
        )
        assertEquals("", model.fields.code)
        assertEquals("", model.fields.password)
        assertEquals("", model.fields.confirmPassword)
    }

    @Test
    fun aNewCodeRefusedSaysWhyAndForgetsTheCodeTyped() = runTest {
        val model = resetCodeTyped()
        val refusal = FormFixtures.refused("request.rate_limited", 429)

        calls.resetRequest = { throw refusal }
        model.run(FormAction.ResendPasswordResetCode)

        assertEquals(model.flow?.refusal(refusal), model.state?.alert)
        assertEquals("", model.fields.code)
    }

    // The marks the input checks leave

    @Test
    fun aMarkGoesWhenItsFieldIsEditedAndOnlyThatOne() = runTest {
        val model = codeScreen()

        model.run(FormAction.ResetPasswordWithCode)

        assertNotNull(model.field(FieldKey.CODE).error)

        model.edit(FieldKey.CODE, "1")

        assertNull(model.field(FieldKey.CODE).error)
        assertEquals(model.word(WordingKey.FIELDS_REQUIRED), model.field(FieldKey.PASSWORD).error)
        assertEquals(
            model.word(WordingKey.FIELDS_REQUIRED),
            model.field(FieldKey.CONFIRM_PASSWORD).error,
        )
    }

    @Test
    fun anAddressTheChecksRefusedIsUnmarkedAsItIsCorrected() = runTest {
        val model = opened()

        model.perform(FormAction.ShowForgotPassword)
        model.edit(FieldKey.EMAIL, "ada")
        model.run(FormAction.RequestPasswordReset)

        assertNotNull(model.field(FieldKey.EMAIL).error)

        model.edit(FieldKey.EMAIL, "ada@")

        assertNull(model.field(FieldKey.EMAIL).error)
    }

    @Test
    fun anErrorTheApiGaveStaysWhileTheFieldIsEdited() = runTest {
        val model = resetCodeTyped()

        calls.resetWithCode = { throw FormFixtures.refused("auth.password_breached") }
        model.run(FormAction.ResetPasswordWithCode)
        model.edit(FieldKey.PASSWORD, "another")

        assertNotNull(model.field(FieldKey.PASSWORD).error)
    }

    // The reset by link

    @Test
    fun aResetLinkWithNoTokenOpensAsNotValidAskingNothing() = runTest {
        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD))

        assertEquals(
            SignInState(
                SignInPage.ResetPassword(
                    ResetPasswordPage("", ResetPasswordPage.Outcome.Refused(LinkRefusal.INVALID))
                )
            ),
            model.state,
        )
        assertFalse(calls.made.any { it.startsWith("checkPasswordResetLink") })
    }

    @Test
    fun anExpiredResetLinkOpensOnWhy() = runTest {
        calls.resetLink = { FormFixtures.resetLink("expired") }

        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        assertEquals(
            SignInState(
                SignInPage.ResetPassword(
                    ResetPasswordPage("abc", ResetPasswordPage.Outcome.Refused(LinkRefusal.EXPIRED))
                )
            ),
            model.state,
        )
    }

    @Test
    fun theSecondPasswordEmptyIsMarkedAndFocused() = runTest {
        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        model.edit(FieldKey.PASSWORD, "new-secret")
        model.run(FormAction.ResetPasswordWithLink)

        assertEquals(
            model.word(WordingKey.FIELDS_REQUIRED),
            model.field(FieldKey.CONFIRM_PASSWORD).error,
        )
        assertNull(model.field(FieldKey.PASSWORD).error)
        assertEquals(FocusTarget.Field(FieldKey.CONFIRM_PASSWORD), model.content?.focus)
        assertFalse(calls.made.any { it.startsWith("resetPassword(") })
    }

    @Test
    fun aResetLinkSetsThePasswordTypedTwice() = runTest {
        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        model.edit(FieldKey.PASSWORD, "new-secret")
        model.edit(FieldKey.CONFIRM_PASSWORD, "new-secret")
        model.run(FormAction.ResetPasswordWithLink)

        assertTrue(calls.made.contains("resetPassword(abc)"))
        assertEquals(
            SignInPage.ResetPassword(ResetPasswordPage("abc", ResetPasswordPage.Outcome.Updated)),
            model.state?.page,
        )
    }

    @Test
    fun aResetLinkWithPasswordsThatDifferSendsNothing() = runTest {
        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        model.edit(FieldKey.PASSWORD, "new-secret")
        model.edit(FieldKey.CONFIRM_PASSWORD, "other-secret")
        model.run(FormAction.ResetPasswordWithLink)

        assertFalse(calls.made.any { it.startsWith("resetPassword(") })
        assertEquals(
            SignInPage.ResetPassword(
                ResetPasswordPage("abc", errorField = PasswordField.CONFIRM_PASSWORD)
            ),
            model.state?.page,
        )
        assertEquals("", model.fields.password)
    }

    @Test
    fun aResetLinkSpentMeanwhileSaysSo() = runTest {
        calls.linkReset = { throw FormFixtures.refused("auth.reset_token_used") }

        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        model.edit(FieldKey.PASSWORD, "new-secret")
        model.edit(FieldKey.CONFIRM_PASSWORD, "new-secret")
        model.run(FormAction.ResetPasswordWithLink)

        assertEquals(
            SignInPage.ResetPassword(
                ResetPasswordPage("abc", ResetPasswordPage.Outcome.Refused(LinkRefusal.USED))
            ),
            model.state?.page,
        )
    }

    @Test
    fun aBreachedPasswordOnALinkIsMarkedBesideIt() = runTest {
        val refusal = FormFixtures.refused("auth.password_breached")

        calls.linkReset = { throw refusal }

        val model = opened(FormModels.link(LinkParts.RESET_PASSWORD, "abc"))

        model.edit(FieldKey.PASSWORD, "password123")
        model.edit(FieldKey.CONFIRM_PASSWORD, "password123")
        model.run(FormAction.ResetPasswordWithLink)

        assertEquals(
            SignInPage.ResetPassword(ResetPasswordPage("abc", errorField = PasswordField.PASSWORD)),
            model.state?.page,
        )
        assertEquals(model.flow?.refusal(refusal), model.state?.alert)
    }
}
