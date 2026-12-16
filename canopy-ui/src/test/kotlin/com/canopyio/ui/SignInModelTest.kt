@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectSignInResult
import com.canopyio.SignInStep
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

/** The form's model over calls the test answers: loading, every way in, and what it reports. */
class SignInModelTest {
    private val calls = FakeCalls()
    private val outcomes = mutableListOf<CanopySignInOutcome>()
    private val screens = mutableListOf<CanopySignInScreen>()
    private val logged = mutableListOf<String>()

    private fun TestScope.model(
        start: CanopySignInStart = CanopySignInStart.SignIn,
        returnUrl: String? = "com.example.app://signed-in",
        language: String? = null,
        restored: SignInModel.Restored? = null,
        device: List<String> = emptyList(),
    ): SignInModel =
        SignInModel(
            scope = this,
            calls = calls,
            start = start,
            options =
                CanopySignInOptions(
                    language = language,
                    returnUrl = returnUrl,
                    onScreenChange = { screens += it },
                ),
            platform = FormPlatform(passkeys = true, webAuthn = true),
            deviceLanguages = device,
            missingReturnUrl = { logged += it },
            onOutcome = { outcomes += it },
            restored = restored,
        )

    private suspend fun TestScope.loaded(model: SignInModel): SignInModel {
        model.begin(CanopySignInStart.SignIn)
        advanceUntilIdle()

        return model
    }

    private val SignInModel.login: LoginPage?
        get() = (state?.page as? SignInPage.Login)?.page

    @Test
    fun loadsTheConfigurationThenTheWordsAndTheLook() = runTest {
        val model = loaded(model())

        assertEquals(SignInModel.Phase.Ready, model.phase)
        assertEquals(
            listOf("getConfig", "getText(en)", "getTheme"),
            calls.made.take(3).sortedBy { it != "getConfig" },
        )
        assertEquals(LoginView.PASSWORD, model.login?.view)
        assertEquals(listOf(CanopySignInScreen.LOGIN), screens)
        assertNotNull(model.content)
    }

    @Test
    fun theDevicesLanguageIsShownWhenOffered() = runTest {
        calls.config =
            FormFixtures.config(FormFixtures.everyWay + mapOf("languages" to listOf("en", "fr")))

        loaded(model(device = listOf("fr-FR")))

        assertTrue(calls.made.contains("getText(fr)"))
    }

    @Test
    fun aNewLanguageRedrawsTheSameScreen() = runTest {
        calls.config =
            FormFixtures.config(FormFixtures.everyWay + mapOf("languages" to listOf("en", "fr")))

        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.CODE))
        model.changeLanguage("fr")

        assertEquals("fr", model.language)
        assertEquals(LoginView.CODE, model.login?.view)
    }

    @Test
    fun aFailedLoadReportsOnceAndRetries() = runTest {
        calls.configError = CanopyError.Unreachable("https://example.test", "offline")

        val model = loaded(model())

        assertTrue(model.phase is SignInModel.Phase.Failed)
        assertEquals(FallbackWords.RETRY, (model.phase as SignInModel.Phase.Failed).failure.retry)

        model.run(FormAction.RetryLoad)

        assertEquals(1, outcomes.size)
        assertTrue(outcomes.single() is CanopySignInOutcome.Failed)

        calls.configError = null
        model.run(FormAction.RetryLoad)
        advanceUntilIdle()

        assertEquals(SignInModel.Phase.Ready, model.phase)
        assertEquals(1, outcomes.size)
    }

    @Test
    fun aMissingReturnAddressIsLogged() = runTest {
        loaded(model(returnUrl = null))

        assertEquals(listOf(SignInModel.MISSING_RETURN_URL), logged)
    }

    @Test
    fun signsInWithAPasswordAndReports() = runTest {
        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.edit(FieldKey.PASSWORD, "correct horse")
        model.run(FormAction.SignInWithPassword)

        assertTrue(calls.made.contains("signInWithPassword(ada@example.com, null, null)"))
        assertTrue(model.state?.page is SignInPage.SignedIn)
        assertEquals(CanopySignInOutcome.SignedIn(FormFixtures.identity, null), outcomes.single())
        assertEquals("", model.fields.password)
    }

    @Test
    fun emptyFieldsAreMarkedAndNothingIsSent() = runTest {
        val model = loaded(model())
        val before = calls.made.size

        model.edit(FieldKey.EMAIL, "not an address")
        model.run(FormAction.SignInWithPassword)

        assertEquals(before, calls.made.size)
        assertEquals(
            listOf(
                FieldKey.EMAIL to InputProblem.FORMAT,
                FieldKey.PASSWORD to InputProblem.REQUIRED,
            ),
            model.state?.invalid?.map { it.key to it.problem },
        )

        model.edit(FieldKey.EMAIL, "ada@example.com")

        assertEquals(listOf(FieldKey.PASSWORD), model.state?.invalid?.map { it.key })
        assertEquals(
            FormFixtures.words.get(WordingKey.FIELDS_REQUIRED),
            model.content
                ?.blocks
                ?.filterIsInstance<Block.Field>()
                ?.first { it.field.key == FieldKey.PASSWORD }
                ?.field
                ?.error,
        )
    }

    @Test
    fun aRefusedPasswordSaysWhyAndForgetsIt() = runTest {
        calls.signIn = { throw FormFixtures.refused("auth.invalid_credentials", 401) }

        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.edit(FieldKey.PASSWORD, "wrong")
        model.run(FormAction.SignInWithPassword)

        assertEquals(FormMessage.Tone.ERROR, model.state?.alert?.tone)
        assertEquals("ada@example.com", model.fields.email)
        assertEquals("", model.fields.password)
        assertNull(model.activity)
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun anOrganizationThatRequiresSsoOpensItsStep() = runTest {
        calls.signIn = { throw FormFixtures.refused("organization.sso_required", 403) }

        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@corp.example")
        model.edit(FieldKey.PASSWORD, "secret")
        model.run(FormAction.SignInWithPassword)

        assertEquals(LoginView.SSO, model.login?.view)
        assertEquals("ada@corp.example", model.login?.ssoEmail)
    }

    @Test
    fun anEmailedCodeIsRequestedThenTaken() = runTest {
        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.CODE))
        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.run(FormAction.RequestCode)

        assertTrue(calls.made.contains("requestEmailCode(ada@example.com, null, en)"))
        assertEquals(true, model.login?.otpSent)

        model.edit(FieldKey.CODE, "123456")
        model.run(FormAction.SubmitCode)

        assertTrue(calls.made.contains("signInWithEmailCode(ada@example.com, 123456, null)"))
        assertTrue(outcomes.single() is CanopySignInOutcome.SignedIn)
    }

    @Test
    fun aRefusedCodeKeepsTheScreenTakingACode() = runTest {
        calls.signIn = { throw FormFixtures.refused("auth.invalid_code") }

        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.CODE))
        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.run(FormAction.RequestCode)
        model.edit(FieldKey.CODE, "000000")
        model.run(FormAction.SubmitCode)

        assertEquals(true, model.login?.otpSent)
        assertNotNull(model.state?.alert)
    }

    @Test
    fun changingTheAddressForACodeStartsOver() = runTest {
        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.CODE))
        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.run(FormAction.RequestCode)
        model.perform(FormAction.ChangeEmailForCode)

        assertEquals(false, model.login?.otpSent)
    }

    @Test
    fun singleSignOnOpensTheConnection() = runTest {
        calls.route = {
            FormFixtures.route(
                mapOf("sso_available" to true, "connection_id" to "conn-1", "type" to "oidc")
            )
        }

        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.SSO))
        model.edit(FieldKey.EMAIL, "ada@corp.example")
        model.run(FormAction.ContinueWithSso)

        assertTrue(
            calls.made.contains("signInWithSso(conn-1, oidc, com.example.app://signed-in, en)")
        )
        assertTrue(outcomes.single() is CanopySignInOutcome.SignedIn)
    }

    @Test
    fun singleSignOnWithNoConnectionSaysSo() = runTest {
        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.SSO))
        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.run(FormAction.ContinueWithSso)

        assertEquals(true, model.login?.ssoNotFound)
    }

    @Test
    fun aClosedCustomTabLeavesThePersonWhereTheyWere() = runTest {
        calls.redirect = { throw CanopyError.Cancelled() }

        val model = loaded(model())
        val before = model.state

        model.run(FormAction.SignInWithProvider("google"))

        assertEquals(before, model.state)
        assertTrue(outcomes.isEmpty())
        assertNull(model.activity)
    }

    @Test
    fun aSocialRefusalShowsOnTheSignInScreen() = runTest {
        calls.redirect = { DirectSignInResult.Error(FormFixtures.refused("social.denied")) }

        val model = loaded(model())

        model.run(FormAction.SignInWithProvider("google"))

        assertNotNull(model.state?.alert)
    }

    @Test
    fun aPasskeyTheEnvironmentCannotRunIsWithdrawn() = runTest {
        calls.passkey = { throw FormFixtures.refused(SignInModel.PASSKEYS_UNAVAILABLE) }

        val model = loaded(model())

        model.run(FormAction.SignInWithPasskey)

        assertFalse(model.platform.passkeys)
        assertFalse(
            model.content!!.blocks.filterIsInstance<Block.Providers>().any { block ->
                block.providers.buttons.any { it.action == FormAction.SignInWithPasskey }
            }
        )
    }

    @Test
    fun aCancelledPasskeySaysItFailed() = runTest {
        calls.passkey = { throw FormFixtures.refused("passkey_cancelled") }

        val model = loaded(model())

        model.run(FormAction.SignInWithPasskey)

        assertEquals(
            FormFixtures.words.get(WordingKey.REFUSALS_PASSKEY_FAILED),
            model.state?.alert?.text,
        )
    }

    @Test
    fun theSsoRecoveryCodeSignsIn() = runTest {
        val model = loaded(model())

        model.perform(FormAction.ShowLogin(LoginView.SSO))
        model.perform(FormAction.ToggleSsoRecovery)
        model.edit(FieldKey.EMAIL, "admin@corp.example")
        model.edit(FieldKey.CODE, "ABCD-1234")
        model.run(FormAction.SignInWithSsoRecoveryCode)

        assertTrue(calls.made.contains("signInWithSsoRecoveryCode(admin@corp.example, ABCD-1234)"))
    }

    @Test
    fun anUnverifiedSignInSendsACodeAndShowsTheVerifyScreen() = runTest {
        calls.signIn = { SignInStep.VerifyEmail(null) }

        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.edit(FieldKey.PASSWORD, "secret")
        model.run(FormAction.SignInWithPassword)

        assertTrue(model.state?.page is SignInPage.VerifyFirst)
        assertTrue(calls.made.contains("resendVerificationEmail(ada@example.com, en)"))
        assertEquals(CanopySignInScreen.VERIFY_FIRST, screens.last())
    }

    @Test
    fun cancelIsReported() = runTest {
        val model = loaded(model())

        model.perform(FormAction.Cancel)

        assertEquals(listOf(CanopySignInOutcome.Cancelled), outcomes)
    }

    @Test
    fun leavingTheEmailFieldLooksItUpAndNarrowsTheWays() = runTest {
        calls.route = {
            FormFixtures.route(
                mapOf("sso_available" to false, "allowed_methods" to listOf("email_otp"))
            )
        }

        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.perform(FormAction.LeftEmail)
        advanceUntilIdle()

        assertTrue(calls.made.contains("resolveSso(ada@example.com)"))
        assertEquals(LoginView.PASSWORD, model.login?.view)
        assertNotNull(model.login?.narrowing)
        assertEquals(FormMessage.Tone.ERROR, model.state?.alert?.tone)
    }

    @Test
    fun anOrganizationThatAllowsOnlySsoOpensItsStepOnLookup() = runTest {
        calls.route = {
            FormFixtures.route(
                mapOf(
                    "sso_available" to true,
                    "connection_id" to "c",
                    "type" to "saml",
                    "allowed_methods" to listOf("sso"),
                )
            )
        }

        val model = loaded(model())

        model.edit(FieldKey.EMAIL, "ada@corp.example")
        model.perform(FormAction.LeftEmail)
        advanceUntilIdle()

        assertEquals(LoginView.SSO, model.login?.view)
        assertEquals("ada@corp.example", model.login?.ssoEmail)
        // The password the person goes on to type must not land in the plain-text Work email.
        assertEquals(FocusTarget.Button(FormAction.ContinueWithSso), model.content?.focus)
    }

    @Test
    fun theSignInScreenAndAddressSurviveTheProcessEnding() = runTest {
        var saved: SignInModel.Restored? = null
        val first = model()

        first.onSave = { saved = it }
        loaded(first)
        first.perform(FormAction.ShowLogin(LoginView.CODE))
        first.edit(FieldKey.EMAIL, "ada@example.com")

        assertEquals(LoginView.CODE, (saved?.screen as? SignInModel.SavedScreen.Login)?.page?.view)

        val second = loaded(model(restored = saved))

        assertEquals(LoginView.CODE, second.login?.view)
        assertEquals("ada@example.com", second.fields.email)
    }

    @Test
    fun signUpStartsOnTheRegisterScreen() = runTest {
        val model = model(start = CanopySignInStart.SignUp)

        model.begin(CanopySignInStart.SignUp)
        advanceUntilIdle()

        assertTrue(model.state?.page is SignInPage.Register)
        assertEquals(CanopySignInScreen.REGISTER, screens.single())
    }
}
