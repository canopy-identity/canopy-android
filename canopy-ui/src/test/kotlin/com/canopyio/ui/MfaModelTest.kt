@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignInStep
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The model on the screens after the first sign-in step: answering the second factor, setting one
 * up, and the recovery codes of a factor just set up.
 */
class MfaModelTest {
    private val calls = FakeCalls()
    private val outcomes = mutableListOf<CanopySignInOutcome>()

    private val challenge: SignInStep =
        SignInStep.MfaRequired(
            "challenge",
            listOf("totp", "email_otp", "recovery_code"),
            "",
            FormFixtures.identity,
        )

    private val enrolment: SignInStep =
        SignInStep.MfaEnrollmentRequired(
            "enrol",
            listOf("totp"),
            MfaEnrollmentTotp.fromJson(
                JSONObject()
                    .put("otpauth_uri", "otpauth://totp/Example:ada?secret=JBSWY3DPEHPK3PXP")
                    .put("manual_entry_key", "JBSWY3DPEHPK3PXP")
            ),
            FormFixtures.identity,
        )

    private fun signedIn(codes: List<String>? = null): SignInStep =
        SignInStep.SignedIn(FormFixtures.identity, null, codes, null)

    /** A model signed in with a password whose answer is `first`. */
    private suspend fun TestScope.after(first: SignInStep, days: Int = 0): SignInModel {
        calls.config =
            FormFixtures.config(FormFixtures.everyWay + mapOf("mfa_trusted_device_days" to days))
        calls.signIn = { first }

        val model = FormModels.model(this, calls, outcomes = outcomes)

        model.load()
        advanceUntilIdle()
        model.edit(FieldKey.EMAIL, "ada@example.test")
        model.edit(FieldKey.PASSWORD, "secret")
        model.run(FormAction.SignInWithPassword)
        advanceUntilIdle()
        calls.made.clear()

        return model
    }

    private val SignInModel.challengePage: MfaChallengePage
        get() = (state?.page as SignInPage.MfaChallenge).page

    private val SignInModel.enrollPage: MfaEnrollPage
        get() = (state?.page as SignInPage.MfaEnroll).page

    // The second factor

    @Test
    fun aCodeSignsInWithRememberThisDeviceSentWhenTicked() = runTest {
        val model = after(challenge, days = 30)

        calls.mfaStep = { signedIn() }
        model.edit(FieldKey.CODE, "123456")
        model.edit(FieldKey.REMEMBER_DEVICE, FormFields.TICKED)
        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()

        assertEquals(listOf("verifyMfaCode(challenge, totp, 123456, true)"), calls.made)
        assertEquals(SignInState(SignInPage.SignedIn(FormFixtures.identity)), model.state)
        assertTrue(outcomes.last() is CanopySignInOutcome.SignedIn)
    }

    @Test
    fun anEmptyCodeIsMarkedAndNothingSent() = runTest {
        val model = after(challenge)

        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()

        assertTrue(calls.made.isEmpty())
        assertEquals(listOf(FieldKey.CODE), model.state?.invalid?.map { it.key })
    }

    @Test
    fun aWrongCodeMarksTheFieldAndKeepsTheChallenge() = runTest {
        val model = after(challenge)

        calls.mfaStep = { throw FormFixtures.refused("mfa.totp_code_invalid", 401) }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()

        assertTrue(model.challengePage.fieldError)
        assertFalse(model.challengePage.ended)
        assertEquals(
            model.flow?.refusal(FormFixtures.refused("mfa.totp_code_invalid", 401)),
            model.state?.alert,
        )
        assertEquals("", model.fields.code)
    }

    @Test
    fun aLockedChallengeEnds() = runTest {
        val model = after(challenge)

        calls.mfaStep = { throw FormFixtures.refused("mfa.challenge_locked", 401) }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()

        assertTrue(model.challengePage.ended)
        assertEquals(
            model.flow!!.words.get(WordingKey.MFA_CHALLENGE_LOCKED),
            model.state?.alert?.text,
        )
    }

    @Test
    fun theEmailedCodeIsChosenSentThenTyped() = runTest {
        val model = after(challenge)

        model.perform(FormAction.ChooseFactor(MfaFactor.EMAIL_OTP))
        model.run(FormAction.SendMfaEmailCode)
        advanceUntilIdle()

        assertEquals(MfaFactor.EMAIL_OTP, model.challengePage.active)
        assertTrue(model.challengePage.emailOtpSent)
        assertEquals(FocusTarget.Field(FieldKey.CODE), model.content?.focus)

        model.edit(FieldKey.CODE, "12345678")
        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()

        assertEquals(
            listOf(
                "sendMfaEmailCode(challenge, en)",
                "verifyMfaCode(challenge, email_otp, 12345678, null)",
            ),
            calls.made,
        )
    }

    @Test
    fun choosingAnotherFactorClearsWhatTheLastOneMarked() = runTest {
        val model = after(challenge)

        calls.mfaStep = { throw FormFixtures.refused("mfa.totp_code_invalid", 401) }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.VerifyMfaCode)
        advanceUntilIdle()
        model.perform(FormAction.ChooseFactor(MfaFactor.RECOVERY_CODE))

        assertEquals(MfaFactor.RECOVERY_CODE, model.challengePage.active)
        assertFalse(model.challengePage.fieldError)
    }

    @Test
    fun aStepHeldPartwayAndRefusedKeepsTheStepWithTheRefusal() = runTest {
        listOf(
                FormFixtures.refused("auth.organization_membership_required", 403),
                FormFixtures.refused("organization.staff_entry_refused", 403),
                FormFixtures.refused("auth.account_deactivated", 401),
                FormFixtures.refused("request.rate_limited", 429, retryAfter = 60.0),
                FormFixtures.refused("request.validation_failed", 400),
            )
            .forEach { refused ->
                val held = after(challenge)

                calls.mfaStep = { throw refused }
                held.edit(FieldKey.CODE, "123456")
                held.run(FormAction.VerifyMfaCode)
                advanceUntilIdle()

                assertTrue(held.challengePage.fieldError && !held.challengePage.ended)
                assertEquals(held.flow?.refusal(refused), held.state?.alert)

                val enrol = after(enrolment)

                calls.enrollStep = { throw refused }
                enrol.edit(FieldKey.CODE, "123456")
                enrol.run(FormAction.EnrollTotp)
                advanceUntilIdle()

                assertFalse(enrol.enrollPage.expired)
                assertEquals(enrol.flow?.refusal(refused), enrol.state?.alert)
            }
    }

    // Setting up a second factor

    @Test
    fun settingUpSignsInAfterTheFirstCodeThroughTheRecoveryCodes() = runTest {
        val model = after(enrolment)
        val name = model.flow!!.words.get(WordingKey.MFA_ENROLL_TOTP_DEFAULT_NAME)

        assertEquals(name, model.fields.factorLabel)

        calls.enrollStep = { signedIn(listOf("AAAA-BBBB")) }
        model.edit(FieldKey.CODE, "123456")
        model.run(FormAction.EnrollTotp)
        advanceUntilIdle()

        assertEquals(listOf("enrollTotp(enrol, 123456, $name)"), calls.made)
        assertTrue(model.state?.page is SignInPage.MfaEnrollmentCodes)
        assertTrue(outcomes.none { it is CanopySignInOutcome.SignedIn })

        model.run(FormAction.AcknowledgeRecoveryCodes)
        advanceUntilIdle()

        assertTrue((model.state?.page as SignInPage.MfaEnrollmentCodes).page.ackError)
        assertTrue(outcomes.none { it is CanopySignInOutcome.SignedIn })

        model.edit(FieldKey.ACKNOWLEDGEMENT, FormFields.TICKED)
        model.run(FormAction.AcknowledgeRecoveryCodes)
        advanceUntilIdle()

        assertEquals(SignInState(SignInPage.SignedIn(FormFixtures.identity)), model.state)
        assertTrue(outcomes.last() is CanopySignInOutcome.SignedIn)
    }

    @Test
    fun anEmptyFactorNameIsMarkedAndNothingSent() = runTest {
        val model = after(enrolment)

        model.edit(FieldKey.FACTOR_LABEL, "")
        model.edit(FieldKey.CODE, "123456")
        model.run(FormAction.EnrollTotp)
        advanceUntilIdle()

        assertTrue(calls.made.isEmpty())
        assertEquals(listOf(FieldKey.FACTOR_LABEL), model.state?.invalid?.map { it.key })
    }

    @Test
    fun aRejectedCodeIsRefusedWithTheSameKey() = runTest {
        val model = after(enrolment)
        val before = model.state

        calls.enrollStep = { throw FormFixtures.refused("mfa.totp_code_invalid") }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.EnrollTotp)
        advanceUntilIdle()

        assertEquals(before?.page, model.state?.page)
        assertEquals(
            model.flow?.refusal(FormFixtures.refused("mfa.totp_code_invalid")),
            model.state?.alert,
        )
    }

    @Test
    fun anExpiredSetupEnds() = runTest {
        val model = after(enrolment)

        calls.enrollStep = { throw FormFixtures.refused("mfa.enrollment_token_invalid", 401) }
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.EnrollTotp)
        advanceUntilIdle()

        assertTrue(model.enrollPage.expired)
    }

    @Test
    fun noAuthenticatorAppOpenedIsSaidAndGoneOnceOneOpens() = runTest {
        val model = after(enrolment)
        val opened = mutableListOf<String>()
        var answer = false

        model.openUrl = { url ->
            opened += url
            answer
        }
        model.run(FormAction.OpenAuthenticator("otpauth://totp/x"))
        advanceUntilIdle()

        assertEquals(listOf("otpauth://totp/x"), opened)
        assertTrue(model.enrollPage.appNotOpened)

        answer = true
        model.run(FormAction.OpenAuthenticator("otpauth://totp/x"))
        advanceUntilIdle()

        assertFalse(model.enrollPage.appNotOpened)
    }

    @Test
    fun aRefusedKeyIsSaidInItsPanelNotTheAlert() = runTest {
        calls.config = FormFixtures.config(FormFixtures.everyWay)

        val model =
            after(
                SignInStep.MfaEnrollmentRequired(
                    "enrol",
                    listOf("webauthn"),
                    null,
                    FormFixtures.identity,
                )
            )

        calls.enrollStep = { throw CanopyError.Cancelled() }
        model.run(FormAction.EnrollWebAuthn)
        advanceUntilIdle()

        assertTrue(model.enrollPage.webauthnFailed)
        assertEquals(null, model.state?.alert)
    }

    // Recovery codes

    @Test
    fun theProfileFollowsTheRecoveryCodesOfAFactorSetUpOnTheWay() = runTest {
        val model = after(enrolment)
        val hold =
            SignInStep.ProfileCompletionRequired(
                "hold",
                FormFixtures.signupFields(
                    mapOf(
                        "key" to "company",
                        "type" to "short_text",
                        "required" to true,
                        "label" to "Company",
                        "person_can_see" to true,
                    )
                ),
                "",
                FormFixtures.identity,
                listOf("AAAA-BBBB"),
            )

        calls.enrollStep = { hold }
        model.edit(FieldKey.CODE, "123456")
        model.run(FormAction.EnrollTotp)
        advanceUntilIdle()
        model.edit(FieldKey.ACKNOWLEDGEMENT, FormFields.TICKED)
        model.run(FormAction.AcknowledgeRecoveryCodes)
        advanceUntilIdle()

        val page = (model.state?.page as SignInPage.FinishProfile).page

        assertEquals(null, page.hold.recoveryCodes)
    }
}
