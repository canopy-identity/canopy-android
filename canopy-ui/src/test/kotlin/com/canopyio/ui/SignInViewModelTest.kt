@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import androidx.lifecycle.SavedStateHandle
import com.canopyio.CanopyDirectClient
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignInStep
import com.canopyio.directlogin.DirectConfiguration
import com.canopyio.support.DirectReplayWorld
import com.canopyio.support.RandomSource
import com.canopyio.support.SessionClock
import com.canopyio.support.SharedTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the form's holder keeps: through a rotation and the process ending, and nothing after. */
class SignInViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val client: CanopyDirectClient by lazy {
        val world =
            DirectReplayWorld(mapOf("client" to mapOf("base_url" to "https://example.test"))) {
                0.0
            }

        CanopyDirectClient(
            DirectConfiguration("https://example.test", "pk_test"),
            SharedTokenStore(),
            SharedTokenStore(),
            world,
            world,
            world,
            object : SessionClock {
                override fun now(): Long = 0

                override suspend fun batchWindow() = Unit
            },
            RandomSource.system,
            dispatcher,
            null,
        )
    }

    private fun SignInViewModel.form(): SignInModel =
        model(client, CanopySignInStart.SignIn, CanopySignInOptions())

    @Test
    fun aRotationGetsTheSameForm() {
        val holder = SignInViewModel(SavedStateHandle()) { listOf("en") }
        val first = holder.form()

        holder.startedAt = CanopySignInStart.SignIn

        assertSame(first, holder.form())
        assertEquals(CanopySignInStart.SignIn, holder.startedAt)
    }

    @Test
    fun aFinishedFormIsReplacedByAFreshOne() {
        val holder = SignInViewModel(SavedStateHandle()) { listOf("en") }
        val first = holder.form()

        holder.startedAt = CanopySignInStart.SignIn
        first.onSave?.invoke(
            SignInModel.Restored(
                SignInModel.SavedScreen.Login(LoginPage(LoginView.CODE)),
                "ada@example.com",
            )
        )
        holder.finish()

        assertFalse(holder.holds)
        assertNull(holder.startedAt)

        val second = holder.form()

        assertNotSame(first, second)
        assertNull(second.state)
    }

    @Test
    fun aFinishedFormsOutcomeGoesNowhere() {
        val holder = SignInViewModel(SavedStateHandle()) { listOf("en") }
        val first = holder.form()
        val outcomes = mutableListOf<CanopySignInOutcome>()

        first.onOutcome = { outcomes += it }
        holder.finish()
        first.cancel()

        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun theSignInScreenAndAddressAreKeptForTheProcessEnding() {
        val handle = SavedStateHandle()
        val holder = SignInViewModel(handle) { listOf("en") }

        holder
            .form()
            .onSave
            ?.invoke(
                SignInModel.Restored(
                    SignInModel.SavedScreen.Login(
                        LoginPage(LoginView.SSO, ssoEmail = "ada@corp.example")
                    ),
                    "ada@corp.example",
                )
            )

        // A new process: a new holder over the saved handle.
        val restored = SignInViewModel(handle) { listOf("en") }
        val form = restored.form()

        assertEquals(
            setOf(
                "screen",
                "login.view",
                "login.otpSent",
                "login.signupView",
                "login.ssoEmail",
                "login.ssoRecoveryOpen",
                "email",
            ),
            handle.keys(),
        )
        assertNull(form.state)
        assertEquals("sso", handle.get<String>("login.view"))
    }

    /** `saved` kept in a handle, and read back by a holder made over it as a new process would. */
    private fun roundTrip(saved: SignInModel.Restored): SignInModel.Restored? {
        val handle = SavedStateHandle()

        SignInViewModel(handle) { listOf("en") }.form().onSave?.invoke(saved)

        return SignInViewModel(handle) { listOf("en") }.restored()
    }

    @Test
    fun everySavedScreenComesBackAfterTheProcessEnding() {
        val screens =
            listOf(
                SignInModel.Restored(
                    SignInModel.SavedScreen.Login(
                        LoginPage(
                            LoginView.CODE,
                            otpSent = true,
                            signupView = true,
                            ssoEmail = "ada@corp.example",
                            ssoRecoveryOpen = true,
                        )
                    ),
                    "ada@example.test",
                ),
                SignInModel.Restored(
                    SignInModel.SavedScreen.SignUp,
                    "ada@example.test",
                    "Ada",
                    "Lovelace",
                    mapOf("company" to "Analytical Engines", "terms" to FormFields.TICKED),
                ),
                SignInModel.Restored(
                    SignInModel.SavedScreen.VerifyFirst(VerifyFirstPage.Reason.SIGN_UP),
                    "ada@example.test",
                ),
                SignInModel.Restored(
                    SignInModel.SavedScreen.VerifyFirst(VerifyFirstPage.Reason.SIGN_IN),
                    "ada@example.test",
                ),
                SignInModel.Restored(SignInModel.SavedScreen.ForgotPassword, "ada@example.test"),
                SignInModel.Restored(
                    SignInModel.SavedScreen.ResetPasswordCode(updated = false),
                    "ada@example.test",
                ),
                SignInModel.Restored(
                    SignInModel.SavedScreen.ResetPasswordCode(updated = true),
                    "ada@example.test",
                ),
            )

        for (saved in screens) {
            assertEquals(saved, roundTrip(saved))
        }
    }

    @Test
    fun aHandleWithNoScreenOrAnUnknownOneRestoresNothing() {
        val handle = SavedStateHandle(mapOf("screen" to "somewhere", "email" to "ada@example.test"))

        assertNull(SignInViewModel(SavedStateHandle()) { listOf("en") }.restored())
        assertNull(SignInViewModel(handle) { listOf("en") }.restored())
    }

    /** Every value in `handle`, as text. */
    private fun SavedStateHandle.dump(): String = keys().joinToString { "$it=${get<Any?>(it)}" }

    @Test
    fun noPasswordCodeOrTokenIsEverSaved() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val sink = SignInViewModel(handle) { listOf("en") }.form().onSave
            val calls = FakeCalls()
            val secrets = listOf("Secret-Password-1", "654321", "hold-secret", "link-secret")
            val dumps = mutableListOf<String>()
            val company =
                mapOf(
                    "key" to "company",
                    "type" to "short_text",
                    "required" to true,
                    "label" to "Company",
                    "person_can_see" to true,
                )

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
                                        "key" to "email",
                                        "type" to "built_in",
                                        "required" to true,
                                    ),
                                    mapOf(
                                        "key" to "password",
                                        "type" to "built_in",
                                        "required" to true,
                                    ),
                                    company,
                                )
                        )
                )

            fun opened(start: CanopySignInStart): SignInModel =
                FormModels.model(this, calls, start).also { model ->
                    model.onSave = {
                        sink?.invoke(it)
                        dumps += handle.dump()
                    }
                }

            fun SignInModel.typeSecrets() {
                edit(FieldKey.PASSWORD, secrets[0])
                edit(FieldKey.CONFIRM_PASSWORD, secrets[0])
                edit(FieldKey.CODE, secrets[1])
                dumps += handle.dump()
            }

            // Signing up, then the code that verifies the address.
            val signUp = opened(CanopySignInStart.SignUp)

            calls.signUpStep = { SignInStep.VerifyEmail("ada@example.test") }
            calls.emailVerification = {
                throw FormFixtures.refused("auth.verification_code_invalid")
            }
            signUp.load()
            advanceUntilIdle()
            signUp.edit(FieldKey.EMAIL, "ada@example.test")
            signUp.edit(FieldKey.FIRST_NAME, "Ada")
            signUp.edit(FieldKey.Profile("company"), "Analytical Engines")
            signUp.typeSecrets()
            signUp.run(FormAction.SubmitSignUp)
            signUp.typeSecrets()
            signUp.run(FormAction.VerifyEmailCode)

            assertEquals("verifyFirst", handle.get<String>("screen"))

            // The reset by code, refused so the code typed stays on screen.
            signUp.perform(FormAction.OpenSignIn)
            signUp.perform(FormAction.ShowForgotPassword)
            signUp.edit(FieldKey.EMAIL, "ada@example.test")
            signUp.run(FormAction.RequestPasswordReset)
            calls.resetWithCode = { throw FormFixtures.refused("request.rate_limited", 429) }
            signUp.typeSecrets()
            signUp.run(FormAction.ResetPasswordWithCode)

            assertEquals("resetPasswordCode", handle.get<String>("screen"))
            assertEquals(secrets[1], signUp.fields.code)

            // A held sign-in, whose token is a secret.
            calls.signIn = {
                SignInStep.ProfileCompletionRequired(
                    secrets[2],
                    FormFixtures.signupFields(company),
                    "",
                    FormFixtures.identity,
                    null,
                )
            }
            signUp.perform(FormAction.OpenSignIn)
            signUp.edit(FieldKey.EMAIL, FormFixtures.identity.email)
            signUp.typeSecrets()
            signUp.run(FormAction.SignInWithPassword)
            advanceUntilIdle()

            assertTrue(signUp.state?.page is SignInPage.FinishProfile)

            // Each emailed link, whose token is a secret.
            for (page in
                listOf(LinkParts.VERIFY_EMAIL, LinkParts.RESET_PASSWORD, LinkParts.ACCEPT_INVITE)) {
                val linked = opened(FormModels.link(page, secrets[3]))

                linked.load()
                advanceUntilIdle()
                linked.typeSecrets()
            }

            assertTrue(dumps.size > 10)

            for (dump in dumps) {
                for (secret in secrets) {
                    assertFalse(dump, dump.contains(secret))
                }
            }
        }

    @Test
    fun aLinkScreenSavesNothingSoTheLinkIsReadAgain() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val sink = SignInViewModel(handle) { listOf("en") }.form().onSave

            sink?.invoke(
                SignInModel.Restored(SignInModel.SavedScreen.ForgotPassword, "ada@example.test")
            )

            for (page in
                listOf(LinkParts.VERIFY_EMAIL, LinkParts.RESET_PASSWORD, LinkParts.ACCEPT_INVITE)) {
                val model = FormModels.model(this, FakeCalls(), FormModels.link(page, "abc"))

                model.onSave = sink
                model.load()
                advanceUntilIdle()

                assertTrue(page, handle.keys().all { handle.get<Any?>(it) == null })
                assertNull(SignInViewModel(handle) { listOf("en") }.restored())
            }
        }

    @Test
    fun aHeldSignInFallsBackToSigningInWithItsAddress() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val calls = FakeCalls()
            val model = FormModels.model(this, calls, CanopySignInStart.SignIn)

            model.onSave = SignInViewModel(handle) { listOf("en") }.form().onSave
            calls.signIn = {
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
                    null,
                )
            }
            model.load()
            advanceUntilIdle()
            model.edit(FieldKey.EMAIL, "someone-typed@example.test")
            model.edit(FieldKey.PASSWORD, "secret")
            model.run(FormAction.SignInWithPassword)
            advanceUntilIdle()

            assertTrue(model.state?.page is SignInPage.FinishProfile)
            assertEquals(
                SignInModel.Restored(
                    SignInModel.SavedScreen.Login(LoginPage(model.flow!!.openingView())),
                    FormFixtures.identity.email,
                ),
                SignInViewModel(handle) { listOf("en") }.restored(),
            )
        }

    @Test
    fun aSecondFactorOrItsSetupFallsBackToSigningInWithItsAddress() =
        runTest(dispatcher) {
            val totp =
                MfaEnrollmentTotp.fromJson(
                    JSONObject()
                        .put("otpauth_uri", "otpauth://totp/Example:ada?secret=SETUPSECRET")
                        .put("manual_entry_key", "SETUPSECRET")
                )

            for (step in
                listOf(
                    SignInStep.MfaRequired("challenge", listOf("totp"), "", FormFixtures.identity),
                    SignInStep.MfaEnrollmentRequired(
                        "enrol",
                        listOf("totp"),
                        totp,
                        FormFixtures.identity,
                    ),
                )) {
                val handle = SavedStateHandle()
                val calls = FakeCalls()
                val model = FormModels.model(this, calls, CanopySignInStart.SignIn)

                model.onSave = SignInViewModel(handle) { listOf("en") }.form().onSave
                calls.signIn = { step }
                model.load()
                advanceUntilIdle()
                model.edit(FieldKey.EMAIL, "someone-typed@example.test")
                model.edit(FieldKey.PASSWORD, "secret")
                model.run(FormAction.SignInWithPassword)
                advanceUntilIdle()
                model.edit(FieldKey.CODE, "654321")

                assertTrue(
                    model.state?.page is SignInPage.MfaChallenge ||
                        model.state?.page is SignInPage.MfaEnroll
                )
                // The address the person signed in with, as typed: the challenge and the setup
                // hold no identity of their own.
                assertEquals(
                    SignInModel.Restored(
                        SignInModel.SavedScreen.Login(LoginPage(model.flow!!.openingView())),
                        "someone-typed@example.test",
                    ),
                    SignInViewModel(handle) { listOf("en") }.restored(),
                )

                val dump = handle.dump()

                for (secret in listOf("challenge", "enrol", "SETUPSECRET", "654321", "secret")) {
                    assertFalse(dump, dump.contains(secret))
                }
            }
        }

    @Test
    fun recoveryCodesSaveNothing() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val calls = FakeCalls()
            val model = FormModels.model(this, calls, CanopySignInStart.SignIn)

            model.onSave = SignInViewModel(handle) { listOf("en") }.form().onSave
            calls.signIn = {
                SignInStep.MfaEnrollmentRequired(
                    "enrol",
                    listOf("totp"),
                    MfaEnrollmentTotp.fromJson(
                        JSONObject()
                            .put("otpauth_uri", "otpauth://totp/Example:ada?secret=KEY")
                            .put("manual_entry_key", "KEY")
                    ),
                    FormFixtures.identity,
                )
            }
            calls.enrollStep = {
                SignInStep.SignedIn(FormFixtures.identity, null, listOf("AAAA-BBBB"), null)
            }
            model.load()
            advanceUntilIdle()
            model.edit(FieldKey.EMAIL, "ada@example.test")
            model.edit(FieldKey.PASSWORD, "secret")
            model.run(FormAction.SignInWithPassword)
            advanceUntilIdle()
            model.edit(FieldKey.CODE, "123456")
            model.run(FormAction.EnrollTotp)
            advanceUntilIdle()

            assertTrue(model.state?.page is SignInPage.MfaEnrollmentCodes)
            assertTrue(handle.dump(), handle.keys().all { handle.get<Any?>(it) == null })
            assertNull(SignInViewModel(handle) { listOf("en") }.restored())
        }

    @Test
    fun signedInSavesNothing() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val model = FormModels.model(this, FakeCalls(), CanopySignInStart.SignIn)

            model.onSave = SignInViewModel(handle) { listOf("en") }.form().onSave
            model.load()
            advanceUntilIdle()
            model.edit(FieldKey.EMAIL, "ada@example.test")
            model.edit(FieldKey.PASSWORD, "secret")

            assertEquals("login", handle.get<String>("screen"))

            model.run(FormAction.SignInWithPassword)
            advanceUntilIdle()

            assertTrue(model.state?.page is SignInPage.SignedIn)
            assertTrue(handle.keys().all { handle.get<Any?>(it) == null })
        }

    @Test
    fun nothingIsKeptForTheProcessEndingAfterAFinish() {
        val handle = SavedStateHandle()
        val holder = SignInViewModel(handle) { listOf("en") }

        holder
            .form()
            .onSave
            ?.invoke(
                SignInModel.Restored(
                    SignInModel.SavedScreen.Login(LoginPage(LoginView.CODE)),
                    "ada@example.com",
                )
            )
        holder.finish()

        assertTrue(handle.keys().all { handle.get<Any?>(it) == null })
    }
}
