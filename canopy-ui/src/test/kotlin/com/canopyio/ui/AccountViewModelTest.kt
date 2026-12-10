@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * What the account form's holder keeps: the model through a rotation, only the tab through the
 * process ending, and nothing typed ever.
 */
class AccountViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun holder(handle: SavedStateHandle = SavedStateHandle()) =
        AccountViewModel(handle) { listOf("en") }

    private fun profileCalls(): FakeAccountCalls {
        val calls = FakeAccountCalls()

        calls.configure = mapOf("signup_fields" to AccountFixtures.profileFields())
        calls.profile = AccountFixtures.profile(mapOf("profile" to AccountFixtures.answers))

        return calls
    }

    /** Every key saved for the process being ended, with its value. */
    private fun saved(handle: SavedStateHandle): Map<String, Any?> =
        handle.keys().associateWith { handle.get<Any?>(it) }

    @Test
    fun aRotationGetsTheSameModel() =
        runTest(dispatcher) {
            val holder = holder()
            val calls = FakeAccountCalls()
            val first = holder.model(calls, CanopyAccountOptions())

            first.load()
            holder.started = true

            assertSame(first, holder.model(FakeAccountCalls(), CanopyAccountOptions()))
            assertTrue(holder.started)
            assertTrue(holder.holds)
            assertTrue(first.state?.page is AccountPage.Security)
        }

    @Test
    fun theProcessEndingRestoresTheTabTheFormWasOn() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val before = holder(handle).model(profileCalls(), CanopyAccountOptions())

            before.load()
            before.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

            assertEquals(mapOf<String, Any?>("account.tab" to "PROFILE"), saved(handle))

            val restoredHandle = SavedStateHandle(saved(handle))
            val calls = profileCalls()
            val after = holder(restoredHandle).model(calls, CanopyAccountOptions())

            after.load()

            assertTrue(after.state?.page is AccountPage.Profile)
            assertEquals(listOf("get_config", "get_profile"), calls.made)
        }

    @Test
    fun aChangeScreenRestoresAsTheSecuritySettings() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val before = holder(handle).model(FakeAccountCalls(), CanopyAccountOptions())

            before.load()
            before.run(FormAction.OpenChange(AccountChange.Password))

            assertTrue(before.state?.page is AccountPage.Password)
            assertEquals(mapOf<String, Any?>("account.tab" to "SECURITY"), saved(handle))

            val after =
                holder(SavedStateHandle(saved(handle)))
                    .model(FakeAccountCalls(), CanopyAccountOptions())

            after.load()

            assertTrue(after.state?.page is AccountPage.Security)
        }

    @Test
    fun nothingTypedIsEverSavedOnAnyScreen() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val calls = profileCalls()

            calls.enrolledCodes = listOf("rc-1111-aaaa", "rc-2222-bbbb")

            val model = holder(handle).model(calls, CanopyAccountOptions(returnUrl = "app:/sso"))
            val secrets =
                listOf(
                    "old-pass-1",
                    "new-pass-2",
                    "123987",
                    "rc-1111-aaaa",
                    "rc-2222-bbbb",
                    "otpauth://",
                    "K",
                    "Augusta",
                    "new@example.test",
                )
            val seen = mutableListOf<Map<String, Any?>>()

            fun look() {
                seen += saved(handle)
            }

            model.load()
            look()

            model.run(FormAction.OpenChange(AccountChange.Password))
            model.fields =
                model.fields.copy(
                    currentPassword = "old-pass-1",
                    password = "new-pass-2",
                    confirmPassword = "new-pass-2",
                    code = "123987",
                )
            look()
            model.run(FormAction.SavePassword)
            look()

            model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
            model.fields =
                model.fields.copy(email = "new@example.test", currentPassword = "old-pass-1")
            model.run(FormAction.RequestEmailChange)
            model.fields = model.fields.copy(code = "123987")
            look()
            model.run(FormAction.BackToSecurity)

            model.run(FormAction.OpenChange(AccountChange.Link("github")))
            model.fields = model.fields.copy(currentPassword = "old-pass-1")
            look()
            model.run(FormAction.BackToSecurity)

            model.run(FormAction.OpenChange(AccountChange.AddSecondFactor))
            model.fields = model.fields.copy(code = "123987")
            model.run(FormAction.ProveStepUp)
            look()
            model.run(FormAction.StartAuthenticatorSetup)
            model.fields = model.fields.copy(factorLabel = "Pixel", code = "123987")
            look()
            model.run(FormAction.VerifyAuthenticator)
            look()

            assertTrue(model.state?.page is AccountPage.Codes)

            model.run(FormAction.OpenChange(AccountChange.SignOutEverywhere))
            model.fields = model.fields.copy(includeThisDevice = true)
            look()
            model.run(FormAction.BackToSecurity)

            model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))
            model.edit(FieldKey.FIRST_NAME, "Augusta")
            look()

            assertTrue(seen.isNotEmpty())

            for (state in seen) {
                assertEquals(setOf("account.tab"), state.keys)

                for ((key, value) in state) {
                    assertTrue("$key = $value", value in setOf("SECURITY", "PROFILE"))

                    for (secret in secrets) {
                        assertFalse("$key holds $secret", key.contains(secret))
                        assertFalse("$key holds $secret", value.toString().contains(secret))
                    }
                }
            }
        }

    @Test
    fun theFormEndingDropsTheSavedTab() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val calls = FakeAccountCalls()

            calls.readError = AccountFixtures.refusal("auth.invalid_token", 401)

            val model = holder(handle).model(calls, CanopyAccountOptions())

            model.load()

            assertEquals(AccountPage.Ended, model.state?.page)
            assertTrue(saved(handle).isEmpty())
        }

    @Test
    fun aFinishedFormDropsTheProofAndTheSavedTabAndIsReplacedByAFreshOne() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val holder = holder(handle)
            val calls = FakeAccountCalls()
            val outcomes = mutableListOf<CanopyAccountOutcome>()
            val first = holder.model(calls, CanopyAccountOptions())

            first.onOutcome = { outcomes += it }
            first.load()
            holder.started = true

            val before = calls.calls("clear_step_up").size

            holder.finish()
            advanceUntilIdle()

            assertEquals(before + 1, calls.calls("clear_step_up").size)
            assertFalse(holder.holds)
            assertFalse(holder.started)
            assertTrue(saved(handle).isEmpty())
            assertNull(first.onSave)

            first.end(CanopyAccountOutcome.SESSION_ENDED)

            assertTrue(outcomes.isEmpty())
            assertNotSame(first, holder.model(FakeAccountCalls(), CanopyAccountOptions()))
        }
}
