@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.DirectIdentity
import com.canopyio.SignInStep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The model on the screens beyond signing in: signing up, verifying the address by code or by link,
 * finishing a profile, and what a request out does to the screens it leads to.
 */
class SignUpModelTest {
    private val calls = FakeCalls()
    private val outcomes = mutableListOf<CanopySignInOutcome>()

    private suspend fun TestScope.opened(
        start: CanopySignInStart = CanopySignInStart.SignIn
    ): SignInModel {
        val model = FormModels.model(this, calls, start, outcomes)

        model.load()
        advanceUntilIdle()

        return model
    }

    private fun signUpFields(vararg extra: Map<String, Any?>) {
        calls.config =
            FormFixtures.config(
                FormFixtures.everyWay +
                    mapOf(
                        "signup_fields" to
                            listOf(
                                mapOf(
                                    "key" to "first_name",
                                    "type" to "built_in",
                                    "required" to true,
                                ),
                                mapOf(
                                    "key" to "last_name",
                                    "type" to "built_in",
                                    "required" to false,
                                ),
                                mapOf("key" to "email", "type" to "built_in", "required" to true),
                                mapOf(
                                    "key" to "password",
                                    "type" to "built_in",
                                    "required" to true,
                                ),
                            ) + extra
                    )
            )
    }

    private val company: Map<String, Any?> =
        mapOf(
            "key" to "company",
            "type" to "short_text",
            "required" to true,
            "label" to "Company",
            "person_can_see" to true,
        )

    private fun SignInModel.typeSignUp() {
        edit(FieldKey.EMAIL, "ada@example.test")
        edit(FieldKey.PASSWORD, "Analytical-Engine-1843")
        edit(FieldKey.FIRST_NAME, "Ada")
        edit(FieldKey.Profile("company"), "Analytical Engines")
    }

    // Signing up

    @Test
    fun signingUpSendsTheNamesAndAnswersTheListAsksForThenTheCode() = runTest {
        signUpFields(company)
        calls.signUpStep = { SignInStep.VerifyEmail("ada@example.test") }

        val model = opened(CanopySignInStart.SignUp)

        model.typeSignUp()
        model.run(FormAction.SubmitSignUp)

        val signUp = calls.made.single { it.startsWith("signUp(") }

        assertTrue(signUp, signUp.startsWith("signUp(ada@example.test, Ada, null, "))
        assertEquals(setOf("company"), calls.answers?.keys)
        assertEquals(
            SignInState(
                SignInPage.VerifyFirst(
                    VerifyFirstPage("ada@example.test", VerifyFirstPage.Reason.SIGN_UP)
                )
            ),
            model.state,
        )
        // Signing up sends the first code itself: nothing is resent.
        assertFalse(calls.made.any { it.startsWith("resendVerificationEmail") })
        assertEquals("", model.fields.password)
    }

    @Test
    fun signUpRequiredFieldsEmptyAreEachMarkedByTheirKindTheFirstFocused() = runTest {
        signUpFields(
            mapOf(
                "key" to "team",
                "type" to "dropdown",
                "required" to true,
                "label" to "Team",
                "person_can_see" to true,
                "choices" to listOf(mapOf("value" to "eng", "label" to "Engineering")),
            ),
            mapOf(
                "key" to "seats",
                "type" to "number",
                "required" to true,
                "label" to "Seats",
                "person_can_see" to true,
                "min" to 1,
                "max" to 9,
            ),
            mapOf(
                "key" to "about",
                "type" to "long_text",
                "required" to false,
                "label" to "About",
                "person_can_see" to true,
            ),
            mapOf(
                "key" to "terms",
                "type" to "checkbox",
                "required" to true,
                "label" to "Terms",
                "person_can_see" to true,
            ),
        )

        val model = opened(CanopySignInStart.SignUp)

        model.edit(FieldKey.EMAIL, "ada@example.test")
        model.edit(FieldKey.Profile("terms"), "false")
        model.run(FormAction.SubmitSignUp)

        val required = model.word(WordingKey.FIELDS_REQUIRED)

        assertEquals(required, model.signupField(FieldKey.FIRST_NAME).error)
        assertNull(model.signupField(FieldKey.LAST_NAME).error)
        assertNull(model.field(FieldKey.EMAIL).error)
        assertEquals(required, model.field(FieldKey.PASSWORD).error)
        assertEquals(
            model.word(WordingKey.FIELDS_REQUIRED_CHOICE),
            model.signupField(FieldKey.Profile("team")).error,
        )
        assertEquals(required, model.signupField(FieldKey.Profile("seats")).error)
        assertNull(model.signupField(FieldKey.Profile("seats")).note)
        assertNull(model.signupField(FieldKey.Profile("about")).error)
        assertEquals(
            model.word(WordingKey.FIELDS_REQUIRED_CHECK),
            model.signupField(FieldKey.Profile("terms")).error,
        )
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), model.content?.focus)
        assertEquals(SignInPage.Register(RegisterPage()), model.state?.page)
        assertFalse(calls.made.any { it.startsWith("signUp(") })
    }

    @Test
    fun signUpFieldsRefusedAreEachMarkedWithNoAlert() = runTest {
        signUpFields(company)

        val problems = FormFixtures.problems("company" to "required")

        calls.signUpStep = { throw FormFixtures.refused("auth.signup_fields_invalid", problems) }

        val model = opened(CanopySignInStart.SignUp)

        model.typeSignUp()
        model.run(FormAction.SubmitSignUp)

        assertEquals(SignInPage.Register(RegisterPage(problems = problems)), model.state?.page)
        assertNull(model.state?.alert)
        assertEquals("Analytical Engines", model.fields.profile["company"])
    }

    @Test
    fun signUpRefusedOtherwiseSaysWhyAbove() = runTest {
        signUpFields(company)

        val refusal = FormFixtures.refused("request.rate_limited", 429)

        calls.signUpStep = { throw refusal }

        val model = opened(CanopySignInStart.SignUp)

        model.typeSignUp()
        model.run(FormAction.SubmitSignUp)

        assertEquals(SignInPage.Register(RegisterPage()), model.state?.page)
        assertEquals(model.flow?.refusal(refusal), model.state?.alert)
    }

    // Verifying the address first

    /** Signed in with a password to an address not verified yet: the screen that takes the code. */
    private suspend fun TestScope.verifyFirst(): SignInModel {
        calls.signIn = { SignInStep.VerifyEmail("ada@example.test") }

        val model = opened()

        model.edit(FieldKey.EMAIL, "ada@example.test")
        model.edit(FieldKey.PASSWORD, "secret")
        model.run(FormAction.SignInWithPassword)
        advanceUntilIdle()

        return model
    }

    @Test
    fun anUnverifiedSignInSendsAFreshCodeAndTakesIt() = runTest {
        val model = verifyFirst()

        assertEquals(
            SignInPage.VerifyFirst(
                VerifyFirstPage("ada@example.test", VerifyFirstPage.Reason.SIGN_IN)
            ),
            model.state?.page,
        )
        assertTrue(calls.made.contains("resendVerificationEmail(ada@example.test, en)"))
    }

    @Test
    fun confirmTheEmailWithTheCodeEmptyMarksIt() = runTest {
        val model = verifyFirst()

        model.run(FormAction.VerifyEmailCode)

        assertEquals(model.word(WordingKey.FIELDS_REQUIRED), model.field(FieldKey.CODE).error)
        assertFalse(calls.made.any { it.startsWith("verifyEmailCode") })
    }

    @Test
    fun aCodeThatVerifiesLeadsToSigningInWithTheAddressFilledIn() = runTest {
        val model = verifyFirst()

        model.edit(FieldKey.CODE, "123456")
        model.run(FormAction.VerifyEmailCode)

        assertTrue(calls.made.contains("verifyEmailCode(ada@example.test, 123456)"))
        assertEquals(SignInPage.Login(LoginPage(LoginView.PASSWORD)), model.state?.page)
        assertEquals(model.word(WordingKey.VERIFY_EMAIL_SUCCESS), model.state?.alert?.text)
        assertEquals(FormMessage.Tone.SUCCESS, model.state?.alert?.tone)
        assertEquals("ada@example.test", model.fields.email)
        assertEquals("", model.fields.code)
    }

    @Test
    fun aWrongCodeSaysSoAndKeepsTheScreen() = runTest {
        val model = verifyFirst()

        calls.emailVerification = { throw FormFixtures.refused("auth.verification_code_invalid") }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.VerifyEmailCode)

        assertTrue(model.state?.page is SignInPage.VerifyFirst)
        assertEquals(model.word(WordingKey.FORM_VERIFY_CODE_INVALID), model.state?.alert?.text)
        assertEquals("", model.fields.code)
    }

    @Test
    fun aNewCodeIsSentToTheSameAddress() = runTest {
        val model = verifyFirst()

        calls.made.clear()
        model.run(FormAction.ResendVerificationCode)

        assertEquals(listOf("resendVerificationEmail(ada@example.test, en)"), calls.made)
        assertEquals(FormMessage.Tone.SUCCESS, model.state?.alert?.tone)
        assertTrue(model.state?.page is SignInPage.VerifyFirst)

        val text = model.state?.alert?.text.orEmpty()

        // The sentence names the address the code went to, with no placeholder left.
        assertTrue(text, text.contains("ada@example.test"))
        assertFalse(text, text.contains("{{"))
    }

    // An emailed verification link

    @Test
    fun aVerificationLinkOpensOnTheButtonWithoutSpendingIt() = runTest {
        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL, "abc"))

        assertEquals(SignInState(SignInPage.VerifyEmail(VerifyEmailPage("abc"))), model.state)
        assertTrue(calls.made.contains("checkEmailVerificationLink(abc)"))
        assertFalse(calls.made.contains("verifyEmail(abc)"))

        model.run(FormAction.VerifyEmailLink)

        assertTrue(calls.made.contains("verifyEmail(abc)"))
        assertEquals(
            SignInState(
                SignInPage.VerifyEmail(VerifyEmailPage("abc", VerifyEmailPage.Outcome.VERIFIED))
            ),
            model.state,
        )
    }

    @Test
    fun aVerificationLinkAlreadyUsedOpensOnVerified() = runTest {
        calls.verifyLink = { FormFixtures.verifyLink("verified") }

        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL, "abc"))

        assertEquals(
            SignInState(
                SignInPage.VerifyEmail(VerifyEmailPage("abc", VerifyEmailPage.Outcome.ALREADY))
            ),
            model.state,
        )
    }

    @Test
    fun aVerificationLinkWithNoTokenOpensAsNotValidAskingNothing() = runTest {
        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL))

        assertEquals(
            SignInState(
                SignInPage.VerifyEmail(VerifyEmailPage("", VerifyEmailPage.Outcome.INVALID))
            ),
            model.state,
        )
        assertFalse(calls.made.any { it.startsWith("checkEmailVerificationLink") })
    }

    @Test
    fun anExpiredVerificationLinkOffersANewOne() = runTest {
        calls.verifyLink = { FormFixtures.verifyLink("expired") }

        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL, "abc"))

        assertEquals(
            SignInPage.VerifyEmail(VerifyEmailPage("abc", VerifyEmailPage.Outcome.EXPIRED)),
            model.state?.page,
        )

        model.run(FormAction.ResendVerificationLink)

        assertTrue(calls.made.contains("resendVerificationLink(abc, en)"))
        assertEquals(
            SignInPage.VerifyEmail(VerifyEmailPage("abc", VerifyEmailPage.Outcome.RESENT)),
            model.state?.page,
        )
    }

    @Test
    fun aVerificationLinkRefusedOnPressingSaysWhy() = runTest {
        calls.linkVerification = { throw FormFixtures.refused("auth.verification_token_replaced") }

        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL, "abc"))

        model.run(FormAction.VerifyEmailLink)

        assertEquals(
            SignInPage.VerifyEmail(VerifyEmailPage("abc", VerifyEmailPage.Outcome.REPLACED)),
            model.state?.page,
        )
    }

    @Test
    fun aValidVerificationLinkIsNotResent() = runTest {
        val model = opened(FormModels.link(LinkParts.VERIFY_EMAIL, "abc"))

        model.run(FormAction.ResendVerificationLink)

        assertFalse(calls.made.any { it.startsWith("resendVerificationLink") })
    }

    @Test
    fun aLinkToNoPageOpensOnSigningIn() = runTest {
        val model = opened(FormModels.link("somewhere-else", "abc"))

        assertEquals(model.flow?.opening(CanopySignInStart.SignIn), model.state)
    }

    // Finishing a profile

    private val ada =
        DirectIdentity.fromJson(
            JSONObject()
                .put("id", "00000000-0000-4000-8000-000000000001")
                .put("email", "ada@example.test")
                .put("first_name", "Ada")
                .put("last_name", "Lovelace")
        )

    /** Signed in with a password, held for the answers the Environment's list still asks for. */
    private suspend fun TestScope.held(): SignInModel {
        calls.signIn = {
            SignInStep.ProfileCompletionRequired(
                "hold",
                FormFixtures.signupFields(company),
                "",
                ada,
                null,
            )
        }

        val model = opened()

        model.edit(FieldKey.EMAIL, "ada@example.test")
        model.edit(FieldKey.PASSWORD, "secret")
        model.run(FormAction.SignInWithPassword)
        advanceUntilIdle()
        calls.made.clear()

        return model
    }

    @Test
    fun finishingTheProfileSignsInAfterTheAnswers() = runTest {
        val model = held()

        assertTrue(model.state?.page is SignInPage.FinishProfile)

        model.edit(FieldKey.Profile("company"), "Analytical Engines")
        model.run(FormAction.CompleteProfile)

        assertEquals(listOf("completeProfile(hold, null, null)"), calls.made)
        assertEquals(setOf("company"), calls.answers?.keys)
        assertEquals(
            listOf(FormFixtures.identity.email),
            outcomes.filterIsInstance<CanopySignInOutcome.SignedIn>().map { it.identity.email },
        )
    }

    @Test
    fun aRequiredAnswerEmptyIsMarkedAndNothingSent() = runTest {
        val model = held()

        model.run(FormAction.CompleteProfile)

        assertTrue(calls.made.isEmpty())
        assertEquals(listOf(FieldKey.Profile("company")), model.state?.invalid?.map { it.key })
    }

    @Test
    fun aProfileChangedMeanwhileSaysSoAndKeepsTheHold() = runTest {
        val model = held()

        calls.profileStep = { throw FormFixtures.refused("version_mismatch", 409) }
        model.edit(FieldKey.Profile("company"), "Analytical Engines")
        model.run(FormAction.CompleteProfile)

        assertTrue(model.state?.page is SignInPage.FinishProfile)
        assertEquals(model.word(WordingKey.PROFILE_CHANGED), model.state?.alert?.text)
    }

    @Test
    fun answersRefusedAreEachMarkedOnTheHold() = runTest {
        val model = held()
        val problems = FormFixtures.problems("company" to "too_long")

        calls.profileStep = { throw FormFixtures.refused("auth.signup_fields_invalid", problems) }
        model.edit(FieldKey.Profile("company"), "Analytical Engines")
        model.run(FormAction.CompleteProfile)

        assertEquals(problems, (model.state?.page as? SignInPage.FinishProfile)?.page?.problems)
        assertNull(model.state?.alert)
    }

    @Test
    fun anExpiredHoldLeadsToSigningInAgainWithTheAddressFilledIn() = runTest {
        val model = held()

        calls.profileStep = { throw FormFixtures.refused("auth.profile_completion_invalid", 401) }
        model.edit(FieldKey.Profile("company"), "Analytical Engines")
        model.run(FormAction.CompleteProfile)

        assertEquals(model.flow?.opening(CanopySignInStart.SignIn)?.page, model.state?.page)
        assertEquals(model.word(WordingKey.MFA_CHALLENGE_EXPIRED), model.state?.alert?.text)
        assertEquals("ada@example.test", model.fields.email)
    }

    @Test
    fun signingOutOfTheProfileSignsInAgainWithTheAddressAndNothingSent() = runTest {
        val model = held()

        model.perform(FormAction.SignOutOfProfile)

        assertEquals(model.flow?.opening(CanopySignInStart.SignIn), model.state)
        assertEquals("ada@example.test", model.fields.email)
        assertTrue(calls.made.isEmpty())
    }

    // A request out

    @Test
    fun aScreenARequestLedToIsDrawnReadyWhileASecondPressIsStillRefused() = runTest {
        val model = opened()
        val release = CompletableDeferred<Unit>()

        model.perform(FormAction.ShowForgotPassword)

        // A request that moves to the code screen and is still out there.
        val out = launch {
            model.act(FormAction.RequestPasswordReset) {
                model.go(
                    SignInState(
                        SignInPage.ResetPasswordCode(ResetPasswordCodePage("ada@example.test"))
                    )
                )
                release.await()
            }
        }

        runCurrent()

        assertTrue(model.busy)
        assertTrue(model.state?.page is SignInPage.ResetPasswordCode)
        assertTrue(model.buttons.none { it.busy })

        model.edit(FieldKey.CODE, "123456")
        model.edit(FieldKey.PASSWORD, "new-secret")
        model.edit(FieldKey.CONFIRM_PASSWORD, "new-secret")
        model.run(FormAction.ResetPasswordWithCode)
        model.run(FormAction.ResendPasswordResetCode)

        assertFalse(calls.made.any { it.startsWith("resetPasswordWithCode") })
        assertFalse(calls.made.any { it.startsWith("requestPasswordResetCode") })

        release.complete(Unit)
        out.join()

        assertFalse(model.busy)
    }

    @Test
    fun theScreenARequestWasMadeFromIsDrawnBusy() = runTest {
        val model = opened()
        val release = CompletableDeferred<Unit>()

        model.perform(FormAction.ShowForgotPassword)
        model.edit(FieldKey.EMAIL, "ada@example.test")
        calls.resetRequest = { release.await() }
        model.perform(FormAction.RequestPasswordReset)
        runCurrent()

        val main = model.buttons.firstOrNull { it.action == FormAction.RequestPasswordReset }

        assertNotNull(main)
        assertTrue(main!!.busy)

        release.complete(Unit)
        advanceUntilIdle()

        assertTrue(model.state?.page is SignInPage.ResetPasswordCode)
    }
}
