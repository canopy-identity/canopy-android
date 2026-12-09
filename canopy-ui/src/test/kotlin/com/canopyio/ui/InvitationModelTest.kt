@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.InvitationInfo
import com.canopyio.SessionSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the model does with an invitation link: reading it, accepting it every way, and following
 * the client's session while the form is shown, and no longer.
 */
class InvitationModelTest {
    private val link = FormModels.link(LinkParts.ACCEPT_INVITE, "invite")
    private val password = "Analytical-Engine-1843"

    private fun signedIn(email: String): SessionSnapshot =
        FormFixtures.snapshot(SessionSnapshot.Status.SIGNED_IN, email)

    private fun grant(change: Map<String, Any?> = emptyMap()): InvitationInfo =
        FormFixtures.invitation(
            mapOf(
                "intent" to "grant",
                "organization_name" to "Initrode",
                "role_name" to "Member",
                "proof_methods" to listOf("password", "session"),
                "signup_fields" to null,
            ) + change
        )

    /** A form opened on the invitation link, with `invitation` to read. */
    private suspend fun TestScope.opened(
        calls: FakeCalls,
        invitation: InvitationInfo? = FormFixtures.invitation(),
        start: CanopySignInStart = link,
        scope: CoroutineScope = this,
    ): SignInModel {
        invitation?.let { invite -> calls.invitation = { invite } }

        val model = FormModels.model(scope, calls, start)

        model.load()
        model.followingSettled()
        advanceUntilIdle()

        return model
    }

    private val SignInModel.page: AcceptInvitePage?
        get() = (state?.page as? SignInPage.AcceptInvite)?.page

    private fun FakeCalls.reads(): Int = made.count { it.startsWith("getInvitation(") }

    private fun FakeCalls.acceptances(): List<String> = made.filter {
        it.startsWith("acceptInvitation(")
    }

    private fun SignInModel.typePasswords(second: String = password) {
        edit(FieldKey.PASSWORD, password)
        edit(FieldKey.CONFIRM_PASSWORD, second)
    }

    // Reading

    @Test
    fun readOnOpeningWithWhoWasSignedInAndTheNamesFilledIn() = runTest {
        val calls = FakeCalls()
        val invite = FormFixtures.invitation()
        val model = opened(calls, invite)

        assertEquals(
            SignInState(SignInPage.AcceptInvite(AcceptInvitePage("invite", invite))),
            model.state,
        )
        assertEquals(1, calls.reads())
        assertEquals("Grace", model.fields.firstName)
        assertEquals("Hopper", model.fields.lastName)
    }

    @Test
    fun theReadOnlyEmailHoldsTheInvitedAddressForEveryIntent() = runTest {
        assertEquals("grace@example.test", opened(FakeCalls()).fields.email)

        val forGrant = grant(mapOf("email" to "ada@example.test"))
        val forApp = grant(mapOf("intent" to "add_to_app", "email" to "alan@example.test"))

        for (invite in listOf(forGrant, forApp)) {
            assertEquals(invite.email, opened(FakeCalls(), invite).fields.email)
        }
    }

    @Test
    fun aReReadForAnotherInvitationShowsThatInvitationsAddress() = runTest {
        val calls = FakeCalls()

        calls.snapshot = signedIn("someone@example.test")

        val model = opened(calls, grant(mapOf("signed_in_as_invitee" to false)))

        assertEquals("grace@example.test", model.fields.email)

        calls.invitation = { grant(mapOf("email" to "ada@example.test")) }
        model.run(FormAction.SignOutForInvitation)

        assertEquals(2, calls.reads())
        assertEquals("ada@example.test", model.fields.email)
    }

    @Test
    fun whileTheSessionIsStillRestoredTheReadWaitsForItAndIsMadeAsItsPerson() = runTest {
        val calls = FakeCalls()

        calls.invitation = { grant() }
        calls.snapshot = FormFixtures.snapshot(SessionSnapshot.Status.LOADING)

        val model = FormModels.model(this, calls, link)
        val loading = launch { model.load() }

        runCurrent()

        assertEquals(1, calls.sessionChanges.subscriptionCount.value)
        assertEquals(0, calls.reads())

        calls.snapshot = signedIn("ada@example.test")
        calls.sessionChanges.emit(Unit)
        loading.join()
        model.followingSettled()
        advanceUntilIdle()

        assertEquals("ada@example.test", model.page?.readAs)
        assertEquals(1, calls.reads())
        assertEquals(0, calls.sessionChanges.subscriptionCount.value)
    }

    @Test
    fun aRestoreThatNeverSettlesIsWaitedForOnlySoLong() = runTest {
        val calls = FakeCalls()

        calls.snapshot = FormFixtures.snapshot(SessionSnapshot.Status.LOADING)

        val model = FormModels.model(this, calls, link)
        val loading = launch { model.load() }

        advanceTimeBy(SignInModel.SESSION_SETTLE_MILLIS - 1)

        assertEquals(0, calls.reads())

        advanceTimeBy(2)
        loading.join()

        assertEquals(1, calls.reads())
        assertNull(model.page?.readAs)
        assertEquals(0, calls.sessionChanges.subscriptionCount.value)
    }

    @Test
    fun withTheSessionSettledItIsReadAtOnceNoRestoreWaitedFor() = runTest {
        val calls = FakeCalls()

        opened(calls)

        assertEquals(1, calls.reads())
        assertEquals(0L, currentTime)
    }

    @Test
    fun anInvitationLinkWithNoTokenIsNotValidNothingAsked() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, null, FormModels.link(LinkParts.ACCEPT_INVITE))

        assertEquals(InviteRefusal.INVALID, model.page?.refusal)
        assertEquals(0, calls.reads())
    }

    @Test
    fun anInvitationRefusedOnReadingSaysWhyAnyOtherRefusalNotValid() = runTest {
        for ((code, refusal) in
            listOf(
                "invite.expired" to InviteRefusal.EXPIRED,
                "invite.superseded" to InviteRefusal.SUPERSEDED,
                "invite.identity_inactive" to InviteRefusal.INACTIVE,
                "request.rate_limited" to InviteRefusal.INVALID,
            )) {
            val calls = FakeCalls()

            calls.invitation = { throw FormFixtures.refused(code) }

            val model = opened(calls, null)

            assertEquals(code, AcceptInvitePage("invite", refusal = refusal), model.page)
        }
    }

    @Test
    fun anInvitationWhoseWindowEndedSaysTheDayFromTheRefusal() = runTest {
        val calls = FakeCalls()

        calls.invitation = {
            throw FormFixtures.refused(
                "invite.window_ended",
                emptyList(),
                effectiveTo = "2020-01-01T00:00:00.000Z",
            )
        }

        val model = opened(calls, null)

        assertEquals(InviteRefusal.WINDOW_ENDED, model.page?.refusal)
        assertEquals("2020-01-01T00:00:00.000Z", model.page?.endedAt)
    }

    @Test
    fun anInvitationThatCouldNotBeReadAtAllIsTheFormsFailure() = runTest {
        val calls = FakeCalls()

        calls.invitation = { throw CanopyError.Unreachable("https://example.test", "offline") }

        val model = opened(calls, null)

        assertTrue(model.phase is SignInModel.Phase.Failed)
    }

    // A new person

    @Test
    fun activateSendsTheNamesAndThePasswordThenAccepted() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)

        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertEquals(
            listOf("acceptInvitation(invite, Grace, Hopper, true, en)"),
            calls.acceptances(),
        )
        assertNull(calls.answers)
        assertEquals(FormFixtures.accepted(), model.page?.accepted)
    }

    @Test
    fun activateWithThePasswordEmptyMarksBothTheFirstFocused() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)

        model.run(FormAction.AcceptInvitation)

        assertTrue(calls.acceptances().isEmpty())
        assertEquals(
            listOf(FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD),
            model.state?.invalid?.map { it.key },
        )
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), model.content?.focus)
    }

    @Test
    fun activateWithTheFirstNameEmptiedMarksItNothingSent() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)

        model.edit(FieldKey.FIRST_NAME, "")
        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertTrue(calls.acceptances().isEmpty())
        assertEquals(listOf(FieldKey.FIRST_NAME), model.state?.invalid?.map { it.key })
    }

    @Test
    fun activateWithPasswordsNotTheSameMarksTheSecondNothingSent() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)

        model.typePasswords(second = "Analytical-Engine-1844")
        model.run(FormAction.AcceptInvitation)

        assertTrue(calls.acceptances().isEmpty())
        assertEquals(PasswordField.CONFIRM_PASSWORD, model.page?.errorField)
        assertEquals(model.word(WordingKey.ACCEPT_INVITE_MISMATCH), model.state?.alert?.text)
        assertEquals("", model.fields.password)
    }

    @Test
    fun activateWithTheCustomersFieldsSendsAnswersWithTheNamesTheyAskFor() = runTest {
        val calls = FakeCalls()
        val invite =
            FormFixtures.invitation(
                mapOf(
                    "signup_fields" to
                        listOf(
                            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
                            mapOf("key" to "email", "type" to "built_in", "required" to true),
                            mapOf(
                                "key" to "company",
                                "type" to "short_text",
                                "required" to true,
                                "label" to "Company",
                                "person_can_see" to true,
                                "person_can_edit" to true,
                            ),
                        )
                )
            )
        val model = opened(calls, invite)

        model.edit(FieldKey.Profile("company"), "Analytical Engines")
        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf("acceptInvitation(invite, Grace, null, true, en)"), calls.acceptances())
        assertEquals(setOf("company"), calls.answers?.keys)
    }

    @Test
    fun activateWithFieldsRefusedMarksEachNoAlertThePasswordFormKept() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)
        val problems = FormFixtures.problems("first_name" to "required")

        calls.acceptance = { throw FormFixtures.refused("auth.signup_fields_invalid", problems) }
        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf("first_name"), model.page?.problems?.map { it.key })
        assertNull(model.state?.alert)
        assertEquals(true, model.page?.preferPassword)
    }

    @Test
    fun activateWithThePasswordRefusedSaysSoBesideItAndAbove() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)
        val refusal = FormFixtures.refused("auth.password_breached")

        calls.acceptance = { throw refusal }
        model.edit(FieldKey.PASSWORD, "password123")
        model.edit(FieldKey.CONFIRM_PASSWORD, "password123")
        model.run(FormAction.AcceptInvitation)

        assertEquals(PasswordField.PASSWORD, model.page?.errorField)
        assertEquals(model.flow?.refusal(refusal), model.state?.alert)
    }

    @Test
    fun acceptingRefusedAsExpiredShowsTheRefusalWithTheInvitationKept() = runTest {
        val calls = FakeCalls()
        val invite = FormFixtures.invitation()
        val model = opened(calls, invite)

        calls.acceptance = { throw FormFixtures.refused("invite.expired") }
        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertEquals(
            AcceptInvitePage("invite", invite, refusal = InviteRefusal.EXPIRED),
            model.page,
        )
    }

    // A password reset

    @Test
    fun aPasswordResetSendsTheNewPasswordOnly() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, FormFixtures.invitation(mapOf("intent" to "password_reset")))

        model.typePasswords()
        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf("acceptInvitation(invite, null, null, true, en)"), calls.acceptances())
    }

    // Someone who holds an account

    @Test
    fun aGrantSignedInAsTheInviteeIsAcceptedWithTheSessionNoPassword() = runTest {
        val calls = FakeCalls()

        calls.snapshot = signedIn("grace@example.test")

        val model = opened(calls, grant(mapOf("signed_in_as_invitee" to true)))

        assertEquals("grace@example.test", model.page?.readAs)

        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf("acceptInvitation(invite, null, null, false, en)"), calls.acceptances())
    }

    @Test
    fun aGrantsOwnPasswordEmptyIsMarkedTypedItIsSent() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, grant())

        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf(FieldKey.PASSWORD), model.state?.invalid?.map { it.key })
        assertTrue(calls.acceptances().isEmpty())

        model.edit(FieldKey.PASSWORD, "Lovelace-1815")
        model.run(FormAction.AcceptInvitation)

        assertEquals(listOf("acceptInvitation(invite, null, null, true, en)"), calls.acceptances())
    }

    @Test
    fun aGrantsPasswordRefusedIsMarkedBesideItThePasswordFormKept() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, grant())

        calls.acceptance = { throw FormFixtures.refused("invite.grant_password_mismatch", 409) }
        model.edit(FieldKey.PASSWORD, "Not-Lovelace")
        model.run(FormAction.AcceptInvitation)

        assertEquals(PasswordField.PASSWORD, model.page?.errorField)
        assertEquals(true, model.page?.preferPassword)
    }

    @Test
    fun aGrantSignedInAsSomeoneElseHasNothingToAcceptSignOutReadsItAgain() = runTest {
        val calls = FakeCalls()

        calls.snapshot = signedIn("ada@example.test")

        val model = opened(calls, grant(mapOf("signed_in_as_invitee" to false)))

        model.run(FormAction.AcceptInvitation)

        assertTrue(calls.acceptances().isEmpty())

        calls.invitation = { grant() }
        model.run(FormAction.SignOutForInvitation)

        assertEquals(1, calls.made.count { it == "signOut" })
        assertEquals(2, calls.reads())
        assertNull(model.page?.readAs)
        assertNull(model.page?.invite?.signedInAsInvitee)
    }

    @Test
    fun aGrantSignedInAsSomeoneElseCanUseThePasswordFormInstead() = runTest {
        val model = opened(FakeCalls(), grant(mapOf("signed_in_as_invitee" to false)))

        model.perform(FormAction.UseInvitePassword)

        assertEquals(true, model.page?.preferPassword)
    }

    @Test
    fun signingInFromAnInvitationFillsInTheAddress() = runTest {
        val model = opened(FakeCalls(), grant(mapOf("proof_methods" to listOf("session"))))

        model.perform(FormAction.SignInFromInvitation)

        assertEquals(CanopySignInScreen.LOGIN, model.state?.screen)
        assertEquals("grace@example.test", model.fields.email)
    }

    // Following the session

    @Test
    fun aSessionForSomeoneElseIsReadAgainTheSameSessionNot() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, grant())
        val following = backgroundScope.launch { model.followSession() }

        runCurrent()
        calls.sessionChanges.emit(Unit)
        advanceUntilIdle()

        assertEquals(1, calls.reads())

        calls.invitation = { grant(mapOf("signed_in_as_invitee" to true)) }
        calls.snapshot = signedIn("grace@example.test")
        calls.sessionChanges.emit(Unit)
        advanceUntilIdle()

        assertEquals(2, calls.reads())
        assertEquals("grace@example.test", model.page?.readAs)
        assertEquals(true, model.page?.invite?.signedInAsInvitee)
        assertEquals("grace@example.test", model.signedInEmail)

        following.cancel()
    }

    @Test
    fun aNewPersonsInvitationIsNeverReadAgain() = runTest {
        val calls = FakeCalls()
        val model = opened(calls)
        val following = backgroundScope.launch { model.followSession() }

        runCurrent()
        calls.snapshot = signedIn("grace@example.test")
        calls.sessionChanges.emit(Unit)
        advanceUntilIdle()

        assertEquals(1, calls.reads())

        following.cancel()
    }

    @Test
    fun aSessionThatChangedBeforeTheScreenWasDrawnIsCaughtAfterIt() = runTest {
        val calls = FakeCalls()

        calls.invitation = { grant() }

        val model = FormModels.model(this, calls, link)

        model.load()
        calls.snapshot = signedIn("grace@example.test")
        model.perform(FormAction.UseInvitePassword)
        model.followingSettled()
        advanceUntilIdle()

        assertEquals(2, calls.reads())
    }

    @Test
    fun followingStopsWhenTheViewGoes() = runTest {
        val calls = FakeCalls()
        val model = opened(calls, grant())
        val following = backgroundScope.launch { model.followSession() }

        runCurrent()

        assertEquals(1, calls.sessionChanges.subscriptionCount.value)

        following.cancel()
        runCurrent()

        assertEquals(0, calls.sessionChanges.subscriptionCount.value)
    }

    @Test
    fun followingStopsWhenTheFormsScopeEnds() = runTest {
        val calls = FakeCalls()
        val formScope = CoroutineScope(coroutineContext + Job(coroutineContext[Job]))
        val model = opened(calls, grant(), scope = formScope)

        formScope.launch { model.followSession() }
        runCurrent()

        assertEquals(1, calls.sessionChanges.subscriptionCount.value)

        formScope.cancel()
        runCurrent()

        assertEquals(0, calls.sessionChanges.subscriptionCount.value)
    }
}
