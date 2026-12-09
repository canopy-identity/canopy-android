@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.SessionSnapshot
import java.util.TimeZone
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The account form's model: the first load and Try again, the screens it moves between, the session
 * ending, one request at a time, and the profile's saves.
 */
class AccountModelTest {
    private val outcomes = mutableListOf<CanopyAccountOutcome>()
    private val screens = mutableListOf<CanopyAccountScreen>()

    private fun TestScope.model(
        calls: FakeAccountCalls,
        start: CanopyAccountStart = CanopyAccountStart.SECURITY,
    ): AccountModel =
        AccountModel(
            scope = this,
            calls = calls,
            options =
                CanopyAccountOptions(initialScreen = start, onScreenChange = { screens += it }),
            platform = FormPlatform(passkeys = true, webAuthn = true),
            deviceLanguages = listOf("en"),
            timeZone = TimeZone.getTimeZone("UTC"),
            onOutcome = { outcomes += it },
        )

    private fun profileCalls(): FakeAccountCalls {
        val calls = FakeAccountCalls()

        calls.configure = mapOf("signup_fields" to AccountFixtures.profileFields())
        calls.profile = AccountFixtures.profile(mapOf("profile" to AccountFixtures.answers))

        return calls
    }

    private val AccountModel.profilePage: ProfilePage?
        get() = (state?.page as? AccountPage.Profile)?.page

    private fun said(key: AccountWordingKey, vararg values: String): String =
        AccountFixtures.said(key, *values)

    // Loading

    @Test
    fun theFirstLoadReadsTheConfigurationTheAccountWordsThenTheSettings() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        assertEquals(AccountModel.Phase.Ready, model.phase)
        assertEquals(listOf("en account"), calls.texts)
        assertEquals("get_config", calls.made.first())
        assertEquals(
            setOf(
                "get_security",
                "get_profile",
                "list_mfa_factors",
                "list_trusted_devices",
                "list_sessions",
                "list_linked_accounts",
            ),
            calls.made.drop(1).toSet(),
        )
        assertEquals(AccountState(AccountPage.Security(AccountFixtures.full())), model.state)
        assertEquals(listOf(CanopyAccountScreen.SECURITY), screens)
        assertEquals(said(AccountWordingKey.TITLE), model.content?.heading)
    }

    @Test
    fun openingOnTheProfileReadsTheProfileAloneAndFillsTheFields() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()

        assertEquals(listOf("get_config", "get_profile"), calls.made)
        assertEquals(listOf(CanopyAccountScreen.PROFILE), screens)
        assertEquals("Ada", model.fields.firstName)
        assertEquals("Analytical Engines", model.fields.profile["company"])
        assertEquals(FormFields.TICKED, model.fields.profile["newsletter"])
        assertEquals(false, model.profilePage?.edited)
    }

    @Test
    fun aSessionStillBeingRestoredIsRestoredBeforeTheFirstRead() = runTest {
        val calls = FakeAccountCalls()

        calls.snapshot = FormFixtures.snapshot(SessionSnapshot.Status.LOADING)

        val model = model(calls)

        model.load()

        assertEquals(listOf("get_config", "start"), calls.made.take(2))
        assertEquals(AccountModel.Phase.Ready, model.phase)
    }

    @Test
    fun aFailedFirstLoadShowsThePlainMessageAndTryAgainWhichLoadsAgain() = runTest {
        val calls = FakeAccountCalls(configFailures = 1)
        val model = model(calls)

        model.load()

        val failure = (model.phase as AccountModel.Phase.Failed).failure

        assertEquals(FallbackWords.ACCOUNT_MESSAGE, failure.message)
        assertEquals(FallbackWords.RETRY, failure.retry)
        assertNull(model.content?.cancel)
        assertTrue(model.content!!.blocks.contains(Block.Paragraph(FallbackWords.ACCOUNT_MESSAGE)))

        model.run(FormAction.RetryLoad)

        assertEquals(AccountModel.Phase.Ready, model.phase)
        assertNotNull(model.state)
    }

    @Test
    fun aFailureOnceTheWordsAreReadIsSaidInThem() = runTest {
        val calls = FakeAccountCalls()

        calls.readError = AccountFixtures.unreachable

        val model = model(calls)

        model.load()

        val failure = (model.phase as AccountModel.Phase.Failed).failure

        assertEquals(AccountFixtures.said(WordingKey.COMMON_GENERIC_ERROR), failure.message)
    }

    @Test
    fun aSessionAlreadyOverWhenTheFormLoadsShowsThatItEndedAndTellsTheAppOnce() = runTest {
        val calls = FakeAccountCalls()

        calls.readError = AccountFixtures.refusal("auth.invalid_token", 401)

        val model = model(calls)

        model.load()

        assertEquals(AccountModel.Phase.Ready, model.phase)
        assertEquals(AccountPage.Ended, model.state?.page)
        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)
        assertEquals(listOf(CanopyAccountScreen.SESSION_ENDED), screens)
        assertEquals(said(AccountWordingKey.EXPIRED_TITLE), model.content?.heading)
    }

    @Test
    fun everyCodeThatSaysTheSessionIsOverEndsTheForm() {
        for (code in
            listOf(
                "login_required",
                "auth.invalid_token",
                "auth.missing_token",
                "auth.no_account_context",
                "auth.account_deactivated",
            )) {
            assertTrue(code, SessionOver.ends(AccountFixtures.refusal(code, 401)))
        }

        assertFalse(SessionOver.ends(AccountFixtures.refusal("auth.step_up_required", 403)))
        assertFalse(SessionOver.ends(AccountFixtures.unreachable))
    }

    // The session ending

    @Test
    fun aSessionThatEndsWhileTheFormIsOpenShowsSoAndTellsTheAppOnce() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        val following = launch { model.followSession() }

        runCurrent()
        calls.sessionChanged(SessionSnapshot.Status.SIGNED_OUT)
        runCurrent()

        assertEquals(AccountPage.Ended, model.state?.page)
        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)

        calls.sessionChanged(SessionSnapshot.Status.SIGNED_IN)
        runCurrent()
        calls.sessionChanged(SessionSnapshot.Status.SIGNED_OUT)
        runCurrent()

        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)
        following.cancel()
    }

    @Test
    fun aRequestRefusedBecauseTheSessionEndedShowsThatItEnded() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()
        calls.changeError = AccountFixtures.refusal("login_required", 401)
        calls.refusals["revoke_session"] = AccountFixtures.refusal("login_required", 401)
        model.run(FormAction.SignOutSession("s2"))

        assertEquals(AccountPage.Ended, model.state?.page)
        assertEquals(listOf(CanopyAccountOutcome.SESSION_ENDED), outcomes)
        assertFalse(model.busy)

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        assertEquals(AccountPage.Ended, model.state?.page)
    }

    // Moving between screens

    @Test
    fun theTabsReadTheOtherPageAfreshDroppingTheStepUpHeld() = runTest {
        val calls = profileCalls()
        val model = model(calls)

        model.load()
        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        assertEquals(1, calls.calls("clear_step_up").size)
        assertNotNull(model.profilePage)
        assertEquals("Analytical Engines", model.fields.profile["company"])

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.SECURITY))

        assertEquals(
            listOf(
                CanopyAccountScreen.SECURITY,
                CanopyAccountScreen.PROFILE,
                CanopyAccountScreen.SECURITY,
            ),
            screens,
        )
        assertEquals(2, calls.calls("get_security").size)
    }

    /** Whether each profile the model moved to had its names live the moment it arrived. */
    private class Arrivals(model: AccountModel) {
        val drawn = mutableListOf<Boolean>()
        val busy = mutableListOf<Boolean>()

        init {
            model.onSave = {
                val names =
                    model.content
                        ?.blocks
                        .orEmpty()
                        .filterIsInstance<Block.SignupField>()
                        .map { it.field }
                        .filter { it.key == FieldKey.FIRST_NAME || it.key == FieldKey.LAST_NAME }

                if (names.isNotEmpty()) {
                    drawn += names.all { !it.disabled }
                    busy += model.busy
                }
            }
        }
    }

    /**
     * Every way onto the profile holds the shown name in the fields the screen edits, never draws
     * them busy on arrival, and adds what the person types to it.
     */
    private fun editsShownName(model: AccountModel, arrivals: Arrivals, route: String) {
        assertTrue(route, arrivals.drawn.isNotEmpty())
        assertTrue("$route: drawn busy on arrival", arrivals.drawn.all { it })
        assertEquals(route, "Ada", model.fields.firstName)
        assertEquals(route, "Lovelace", model.fields.lastName)

        model.edit(FieldKey.LAST_NAME, model.fields.lastName + "-X")

        assertEquals(route, "Lovelace-X", model.fields.lastName)
        assertEquals(route, true, model.profilePage?.edited)
    }

    @Test
    fun aDraftLeftByATabIsDroppedWithNoQuestionAndNoSave() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        model.edit(FieldKey.LAST_NAME, "Byron")

        assertEquals(true, model.profilePage?.edited)

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.SECURITY))

        assertTrue(model.fields.lastName.isEmpty())

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        assertEquals("Lovelace", model.fields.lastName)
        assertEquals(false, model.profilePage?.edited)
        assertTrue(calls.calls("update_profile").isEmpty())
        assertEquals(
            listOf(
                CanopyAccountScreen.PROFILE,
                CanopyAccountScreen.SECURITY,
                CanopyAccountScreen.PROFILE,
            ),
            screens,
        )
    }

    @Test
    fun theProfileOpenedAtTheStartEditsTheNameShown() = runTest {
        val model = model(profileCalls(), CanopyAccountStart.PROFILE)
        val arrivals = Arrivals(model)

        model.load()

        editsShownName(model, arrivals, "start")
    }

    @Test
    fun theProfileOpenedFromItsTabEditsTheNameShown() = runTest {
        val model = model(profileCalls())

        model.load()

        val arrivals = Arrivals(model)

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        editsShownName(model, arrivals, "tab")
        // It arrived with the request still out, which refuses a second press until it is done.
        assertEquals(true, arrivals.busy.firstOrNull())
    }

    @Test
    fun theProfileOpenedAfterLeavingAChangeScreenEditsTheNameShown() = runTest {
        val model = model(profileCalls())

        model.load()
        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.edit(FieldKey.EMAIL, "ada@example.com")
        model.run(FormAction.BackToSecurity)

        val arrivals = Arrivals(model)

        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        editsShownName(model, arrivals, "back from a change")
    }

    @Test
    fun theProfileReadAgainAfterAVersionMismatchEditsTheNameShown() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        calls.saveErrors += AccountFixtures.refusal("version_mismatch", 409)
        model.edit(FieldKey.LAST_NAME, "Byron")

        val arrivals = Arrivals(model)

        model.run(FormAction.SaveProfile)

        editsShownName(model, arrivals, "mismatch")
    }

    @Test
    fun eachChangeIsRoutedToItsScreenWithItsHeadingAndTheWayBack() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        val routes =
            listOf(
                AccountChange.ChangeEmail to CanopyAccountScreen.CHANGE_EMAIL,
                AccountChange.Password to CanopyAccountScreen.CHANGE_PASSWORD,
                AccountChange.AddSignInPasskey to CanopyAccountScreen.VERIFY,
                AccountChange.AddSecondFactor to CanopyAccountScreen.VERIFY,
                AccountChange.RemoveFactor("f2") to CanopyAccountScreen.REMOVE_METHOD,
                AccountChange.RegenerateCodes to CanopyAccountScreen.REGENERATE_CODES,
                AccountChange.Link("github") to CanopyAccountScreen.LINK_ACCOUNT,
                AccountChange.Unlink("l1") to CanopyAccountScreen.UNLINK_ACCOUNT,
                AccountChange.SignOutEverywhere to CanopyAccountScreen.SIGN_OUT_EVERYWHERE,
                AccountChange.StopTrustingDevices to CanopyAccountScreen.STOP_TRUSTING_DEVICES,
            )

        for ((change, screen) in routes) {
            model.run(FormAction.OpenChange(change))

            assertEquals("$change", screen, model.screen(model.state!!))
            assertNotNull("$change has no heading", model.content?.heading)
            assertEquals(FormAction.BackToSecurity, model.content?.back?.action)

            model.run(FormAction.BackToSecurity)

            assertEquals(CanopyAccountScreen.SECURITY, model.screen(model.state!!))
        }

        assertEquals(
            routes.map { it.second },
            screens.filter { it != CanopyAccountScreen.SECURITY },
        )
    }

    @Test
    fun provingIsWithASecondFactorWhenThePersonHoldsOneElseTheFirstProof() = runTest {
        val model = model(FakeAccountCalls())

        model.load()
        model.run(FormAction.OpenChange(AccountChange.AddSecondFactor))

        assertEquals(AccountPage.StepUp(StepUpPage(AccountPurpose.Add)), model.state?.page)

        val first = model(FakeAccountCalls(AccountFixtures.plain()))

        first.load()
        first.run(FormAction.OpenChange(AccountChange.AddSecondFactor))

        assertEquals(AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add)), first.state?.page)

        first.run(FormAction.OpenChange(AccountChange.RemoveFactor("unknown")))

        assertEquals(AccountPage.FirstProof(FirstProofPage(AccountPurpose.Add)), first.state?.page)
    }

    @Test
    fun thePasswordScreenIsNamedForSettingOneWhenThePersonHasNone() = runTest {
        val plain =
            AccountFixtures.plain()
                .copy(
                    security =
                        AccountFixtures.security(
                            mapOf("can_change_password" to false, "can_set_password" to true)
                        )
                )
        val model = model(FakeAccountCalls(plain))

        model.load()
        model.run(FormAction.OpenChange(AccountChange.Password))

        assertEquals(CanopyAccountScreen.SET_PASSWORD, model.screen(model.state!!))
    }

    // Sessions and devices

    @Test
    fun signingOutAnotherSessionReadsTheSettingsAgainAndSaysItIsSignedOut() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()
        model.run(FormAction.SignOutSession("s2"))

        assertEquals(listOf("revoke_session s2"), calls.calls("revoke_session"))
        assertEquals(1, calls.calls("clear_step_up").size)

        val data = (model.state?.page as AccountPage.Security).overview

        assertFalse(data.sessions.any { it.id == "s2" })
        assertEquals(
            FormMessage(
                FormMessage.Tone.SUCCESS,
                said(AccountWordingKey.NOTICE_SESSION_SIGNED_OUT),
            ),
            model.state?.alert,
        )
    }

    @Test
    fun stoppingTrustingADeviceReadsTheSettingsAgainAndSaysWhatItDid() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()
        model.run(FormAction.StopTrustingDevice("d1"))

        assertEquals(listOf("revoke_trusted_device d1"), calls.calls("revoke_trusted_device"))
        assertEquals(
            FormMessage(FormMessage.Tone.SUCCESS, said(AccountWordingKey.NOTICE_DEVICE_REVOKED)),
            model.state?.alert,
        )
    }

    @Test
    fun aRefusedRequestKeepsTheScreenAndShowsTheRefusalInItsAlert() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        val before = model.state!!

        calls.changeError = AccountFixtures.unreachable
        model.run(FormAction.SignOutSession("s2"))

        assertEquals(before.page, model.state?.page)
        assertEquals(FormMessage.Tone.ERROR, model.state?.alert?.tone)
        assertEquals(
            AccountFixtures.said(WordingKey.COMMON_GENERIC_ERROR),
            model.state?.alert?.text,
        )
        assertFalse(model.busy)
    }

    @Test
    fun aSecondPressWhileARequestIsOutDoesNothing() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        val gate = CompletableDeferred<Unit>()

        calls.revokeGate = gate

        val first = launch { model.run(FormAction.SignOutSession("s2")) }

        runCurrent()

        assertTrue(model.busy)
        assertTrue(model.content!!.blocks.isNotEmpty())

        model.run(FormAction.SignOutSession("s3"))
        model.run(FormAction.OpenChange(AccountChange.ChangeEmail))
        model.run(FormAction.ShowAccountTab(CanopyAccountStart.PROFILE))

        gate.complete(Unit)
        first.join()

        assertEquals(listOf("revoke_session s2"), calls.calls("revoke_session"))
        assertFalse(model.busy)
        assertTrue(model.state?.page is AccountPage.Security)
    }

    // The profile

    @Test
    fun editingMarksTheProfileEditedAndSavingSendsTheChangeWithTheVersionRead() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        model.edit(FieldKey.FIRST_NAME, "Augusta")

        assertEquals(true, model.profilePage?.edited)

        model.run(FormAction.SaveProfile)

        assertEquals(
            listOf("update_profile Augusta Lovelace [company,newsletter,seats,team] v3"),
            calls.calls("update_profile"),
        )
        assertEquals(true, model.profilePage?.saved)
        assertEquals(false, model.profilePage?.edited)
        assertEquals(4, model.profilePage?.profile?.version)
        assertEquals("Augusta", model.fields.firstName)
    }

    @Test
    fun aSaveRefusedForItsFieldsShowsEachRefusalAndKeepsWhatWasTyped() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)
        val problem = AccountFixtures.problem("seats", "too_high", mapOf("max" to 50))

        model.load()
        calls.saveErrors +=
            AccountFixtures.refusal(AccountModel.FIELDS_INVALID, problems = listOf(problem))
        model.edit(FieldKey.Profile("seats"), "99")
        model.run(FormAction.SaveProfile)

        assertEquals(listOf(problem), model.profilePage?.problems)
        assertEquals("99", model.fields.profile["seats"])
        assertEquals(FocusTarget.Field(FieldKey.Profile("seats")), model.content?.focus)
    }

    @Test
    fun aProfileChangedElsewhereIsReadAgainShowingItsCurrentValuesAndSayingSo() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        calls.saveErrors += AccountFixtures.refusal("version_mismatch", 409)
        model.edit(FieldKey.FIRST_NAME, "Augusta")
        model.run(FormAction.SaveProfile)

        assertEquals(2, calls.calls("get_profile").size)
        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, said(AccountWordingKey.PROFILE_CONFLICT)),
            model.state?.alert,
        )
        assertEquals("Ada", model.fields.firstName)
        assertEquals(false, model.profilePage?.edited)
    }

    @Test
    fun aNameNowManagedElsewhereIsReadAgainReadOnly() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        calls.saveErrors += AccountFixtures.refusal("auth.name_managed", 409)
        calls.profile =
            AccountFixtures.profile(
                mapOf("profile" to AccountFixtures.answers, "name_managed" to true)
            )
        model.edit(FieldKey.FIRST_NAME, "Augusta")
        model.run(FormAction.SaveProfile)

        assertEquals(true, model.profilePage?.profile?.nameManaged)
        assertNull(model.state?.alert)
    }

    @Test
    fun aRequiredFieldEmptiedStopsTheSaveMarkedUntilItIsEdited() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        model.edit(FieldKey.Profile("company"), "")
        model.run(FormAction.SaveProfile)

        assertTrue(calls.calls("update_profile").isEmpty())
        assertEquals(
            listOf(
                InvalidInput(
                    FieldKey.Profile("company"),
                    InputProblem.REQUIRED,
                    FormAction.SaveProfile,
                )
            ),
            model.state?.invalid,
        )

        model.edit(FieldKey.Profile("about"), "Notes")

        assertEquals(1, model.state?.invalid?.size)

        model.edit(FieldKey.Profile("company"), "B")

        assertEquals(true, model.state?.invalid?.isEmpty())
    }

    @Test
    fun discardPutsBackWhatIsSavedWithNoRequest() = runTest {
        val calls = profileCalls()
        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        model.edit(FieldKey.FIRST_NAME, "Augusta")
        model.perform(FormAction.DiscardProfile)

        assertEquals("Ada", model.fields.firstName)
        assertEquals(false, model.profilePage?.edited)
        assertEquals(1, calls.calls("get_profile").size)
    }

    // Phone rules

    @Test
    fun aSaveSendsTheVersionTheProfileWasReadAt() = runTest {
        val calls = profileCalls()

        calls.profile =
            AccountFixtures.profile(mapOf("profile" to AccountFixtures.answers, "version" to 41))

        val model = model(calls, CanopyAccountStart.PROFILE)

        model.load()
        model.edit(FieldKey.FIRST_NAME, "Augusta")
        model.run(FormAction.SaveProfile)

        assertTrue(calls.calls("update_profile").single().endsWith(" v41"))
    }

    @Test
    fun noScreenTheFormReachesDrawsACancel() = runTest {
        val calls = FakeAccountCalls()
        val model = model(calls)

        model.load()

        assertNull(model.content?.cancel)

        for (change in
            listOf(
                AccountChange.ChangeEmail,
                AccountChange.Password,
                AccountChange.AddSecondFactor,
                AccountChange.Link("github"),
                AccountChange.SignOutEverywhere,
            )) {
            model.run(FormAction.OpenChange(change))

            assertNull("$change", model.content?.cancel)
            assertFalse(
                "$change",
                model.content!!.linkActions.contains(FormAction.Cancel) ||
                    model.content!!.buttons.any { it.action == FormAction.Cancel },
            )

            model.run(FormAction.BackToSecurity)
        }
    }
}
