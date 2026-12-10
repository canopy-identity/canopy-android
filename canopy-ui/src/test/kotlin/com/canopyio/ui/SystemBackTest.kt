@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyError
import java.util.TimeZone
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The system's back in both forms: it is taken on exactly the screens that show a way back, the
 * link drawn with the back arrow, and runs what that link runs; Cancel is never one.
 */
class SystemBackTest {
    private val catalog =
        SignInCatalog(
            FormFixtures.configJson(),
            FormFixtures.text.toJson().toString(),
            FormFixtures.theme.toJson().toString(),
            accountJson = AccountCatalogTest.WORDS.text.toJson().toString(),
        )

    /** What every catalog state draws, by its name; `null` for the load drawn with no screen. */
    private fun drawn(entry: CatalogEntry): ScreenContent? =
        when (entry) {
            is CatalogEntry.Screen -> {
                val screens =
                    Screens(
                        SignInFlow(
                            entry.config ?: catalog.config,
                            FormFixtures.words,
                            FormPlatform(passkeys = true, webAuthn = true),
                            entry.returnUrl,
                        ),
                        entry.fields,
                        entry.activity,
                        entry.showsCancel,
                        entry.signedInEmail,
                        entry.now ?: CatalogStates.NOW,
                    )

                screens.marked(screens.describe(entry.state), entry.state.invalid)
            }
            is CatalogEntry.Account -> entry.entry.content()
            is CatalogEntry.AccountFailed -> entry.failure.content(false)
            is CatalogEntry.Failed ->
                LoadFailure(
                        CanopyError.Unreachable("https://example.test", "offline"),
                        FallbackWords.MESSAGE,
                        FallbackWords.RETRY,
                        FallbackWords.CANCEL,
                        null,
                    )
                    .content(true)
            is CatalogEntry.Loading -> null
        }

    /** Every link a screen draws, wherever it stands, Cancel included. */
    private fun links(content: ScreenContent): List<LinkBlock> =
        listOfNotNull(content.back, content.cancel) +
            content.blocks.flatMap { block ->
                when (block) {
                    is Block.Links -> block.links
                    is Block.Footnote -> listOf(block.footnote.link)
                    is Block.WhoLine -> listOfNotNull(block.who.link)
                    is Block.Field -> listOfNotNull(block.field.under)
                    is Block.CodeField -> listOfNotNull(block.field.under)
                    else -> emptyList()
                }
            }

    @Test
    fun backIsTakenOnEveryStateThatShowsAWayBackAndOnNoOther() {
        val states = catalog.groups.flatMap { it.second }
        var taken = 0

        for (entry in states) {
            val content = drawn(entry)
            val shown = content?.let { links(it).filter { link -> link.back } }.orEmpty()
            val expected =
                when {
                    shown.isEmpty() -> null
                    entry is CatalogEntry.Account -> FormAction.BackToSecurity
                    else -> FormAction.OpenSignIn
                }

            assertTrue("${entry.id} shows ${shown.size} ways back", shown.size <= 1)
            assertEquals(entry.id, shown.firstOrNull()?.action, expected)
            assertEquals(entry.id, expected, content?.backAction)

            if (expected != null) {
                taken += 1
            }
        }

        assertTrue("no state takes back", taken > 0)
        assertTrue("every state takes back", taken < states.size)
    }

    @Test
    fun cancelAloneLeavesBackToTheApp() {
        val entry =
            catalog.groups
                .flatMap { it.second }
                .filterIsInstance<CatalogEntry.Screen>()
                .first { it.showsCancel }
        val content = drawn(entry)!!

        assertEquals(FormAction.Cancel, content.cancel?.action)
        assertNull(content.backAction)
    }

    // The sign-in form

    private val calls = FakeCalls()

    private suspend fun TestScope.signIn(showsCancel: Boolean = false): SignInModel {
        val model =
            SignInModel(
                scope = this,
                calls = calls,
                start = CanopySignInStart.SignIn,
                options = CanopySignInOptions(showsCancel = showsCancel),
                platform = FormPlatform(passkeys = false, webAuthn = true),
                deviceLanguages = listOf("en"),
                onOutcome = {},
            )

        model.load()
        advanceUntilIdle()

        return model
    }

    @Test
    fun theFirstSignInScreenLeavesBackToTheAppWithOrWithoutCancel() = runTest {
        assertNull(signIn().backAction)
        assertNull(signIn(showsCancel = true).backAction)
    }

    @Test
    fun backOnASignInScreenWithAWayBackRunsItsLink() = runTest {
        val model = signIn(showsCancel = true)

        model.perform(FormAction.ShowForgotPassword)
        model.edit(FieldKey.EMAIL, "ada@example.test")

        assertEquals(SignInPage.ForgotPassword, model.state?.page)
        assertEquals(FormAction.OpenSignIn, model.backAction)

        model.perform(model.backAction!!)

        assertTrue(model.state?.page is SignInPage.Login)
        assertEquals("ada@example.test", model.fields.email)
        assertNull(model.backAction)
    }

    @Test
    fun backOnASignInScreenWhileARequestIsOutDoesNothing() = runTest {
        val model = signIn()
        val gate = CompletableDeferred<Unit>()

        calls.resetRequest = { gate.await() }
        model.perform(FormAction.ShowForgotPassword)
        model.edit(FieldKey.EMAIL, "ada@example.test")

        val request = launch { model.run(FormAction.RequestPasswordReset) }

        runCurrent()

        assertTrue(model.busy)
        assertEquals(FormAction.OpenSignIn, model.backAction)

        model.perform(model.backAction!!)
        runCurrent()

        assertEquals(SignInPage.ForgotPassword, model.state?.page)

        gate.complete(Unit)
        request.join()

        assertFalse(model.busy)
        assertTrue(model.state?.page is SignInPage.ResetPasswordCode)
    }

    // The account form

    private suspend fun TestScope.account(calls: FakeAccountCalls): AccountModel {
        val model =
            AccountModel(
                scope = this,
                calls = calls,
                options = CanopyAccountOptions(),
                platform = FormPlatform(passkeys = true, webAuthn = true),
                deviceLanguages = listOf("en"),
                timeZone = TimeZone.getTimeZone("UTC"),
                onOutcome = {},
            )

        model.load()

        return model
    }

    @Test
    fun theTabsLeaveBackToTheApp() = runTest {
        val model = account(FakeAccountCalls())

        assertNull(model.backAction)

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        assertTrue(model.state?.page is AccountPage.Profile)
        assertNull(model.backAction)
    }

    @Test
    fun backOnAChangeScreenRunsBackToSecuritySettings() = runTest {
        val model = account(FakeAccountCalls())

        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))

        assertTrue(model.state?.page is AccountPage.Email)
        assertEquals(FormAction.BackToSecurity, model.backAction)

        model.perform(model.backAction!!)
        advanceUntilIdle()

        assertTrue(model.state?.page is AccountPage.Security)
        assertNull(model.backAction)
    }

    @Test
    fun backOnAChangeScreenWhileARequestIsOutDoesNothing() = runTest {
        val calls = FakeAccountCalls()
        val model = account(calls)
        val gate = CompletableDeferred<Unit>()

        calls.emailChangeGate = gate
        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.edit(FieldKey.EMAIL, "ada@analytical.example")
        model.edit(FieldKey.CURRENT_PASSWORD, "secret")

        val request = launch { model.run(FormAction.RequestEmailChange) }

        runCurrent()

        assertTrue(model.busy)
        assertEquals(FormAction.BackToSecurity, model.backAction)

        model.perform(model.backAction!!)
        runCurrent()

        assertTrue(model.state?.page is AccountPage.Email)

        gate.complete(Unit)
        request.join()

        assertFalse(model.busy)
        assertTrue(model.state?.page is AccountPage.EmailCode)
    }
}
