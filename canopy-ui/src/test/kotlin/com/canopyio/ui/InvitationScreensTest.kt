package com.canopyio.ui

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The invitation screen, state by state: every refusal, every way an invitation is accepted, and
 * what accepting did.
 */
class InvitationScreensTest {
    /** The moment the screens are drawn at, so a start date is to come or past. */
    private val now = Date(1_800_000_000_000)
    private val later = "2030-01-01T00:00:00.000Z"
    private val earlier = "2020-01-01T00:00:00.000Z"
    private val invitee = "grace@example.test"
    private val words = FormFixtures.words

    private fun t(key: WordingKey, vararg vars: Pair<String, String>): String =
        words.get(key, vars.associate { (name, value) -> name to WordValue.of(value) })

    private val flow =
        FormFixtures.flow(
            FormFixtures.config(),
            platform = FormPlatform(passkeys = false, webAuthn = true),
        )

    private fun draw(
        page: AcceptInvitePage,
        alert: FormMessage? = null,
        signedIn: String? = null,
        activity: FormAction? = null,
    ): ScreenContent =
        Screens(flow, FormFields(), activity?.let { Activity(it) }, false, signedIn, now)
            .describe(SignInState(SignInPage.AcceptInvite(page), alert))

    private fun page(
        fields: Map<String, Any?> = emptyMap(),
        edit: (AcceptInvitePage) -> AcceptInvitePage = { it },
    ): AcceptInvitePage = edit(AcceptInvitePage("invite", FormFixtures.invitation(fields)))

    /** An invitation for someone who holds an account, into an organization. */
    private fun joining(intent: String, vararg more: Pair<String, Any?>): Map<String, Any?> =
        mapOf(
            "intent" to intent,
            "organization_name" to "Initrode",
            "role_name" to "Member",
            "proof_methods" to listOf("password", "session"),
            "signup_fields" to null,
        ) + more

    private fun date(value: String): String = ValueFormats(words.text.language).inviteDate(value)

    private val ScreenContent.fields: List<FieldBlock>
        get() = blocks.mapNotNull { (it as? Block.Field)?.field }

    private val ScreenContent.buttons: List<ButtonBlock>
        get() = blocks.mapNotNull { (it as? Block.Button)?.button }

    private val ScreenContent.links: List<LinkBlock>
        get() = blocks.filterIsInstance<Block.Links>().flatMap { it.links }

    private val ScreenContent.whoLines: List<WhoLineBlock>
        get() = blocks.mapNotNull { (it as? Block.WhoLine)?.who }

    private val ScreenContent.summary: SummaryBlock?
        get() = blocks.firstNotNullOfOrNull { (it as? Block.Summary)?.summary }

    private val ScreenContent.keys: List<FieldKey>
        get() = blocks.mapNotNull {
            when (it) {
                is Block.SignupField -> it.field.key
                is Block.Field -> it.field.key
                else -> null
            }
        }

    // Refused

    @Test
    fun eachRefusalIsSaidInItsOwnWordsWithItsMark() {
        for ((refusal, title, body) in
            listOf(
                Triple(
                    InviteRefusal.INVALID,
                    WordingKey.ACCEPT_INVITE_INVALID_TITLE,
                    WordingKey.ACCEPT_INVITE_INVALID_BODY,
                ),
                Triple(
                    InviteRefusal.EXPIRED,
                    WordingKey.ACCEPT_INVITE_EXPIRED_TITLE,
                    WordingKey.ACCEPT_INVITE_EXPIRED_BODY,
                ),
                Triple(
                    InviteRefusal.REVOKED,
                    WordingKey.ACCEPT_INVITE_REVOKED_TITLE,
                    WordingKey.ACCEPT_INVITE_REVOKED_BODY,
                ),
                Triple(
                    InviteRefusal.SUPERSEDED,
                    WordingKey.ACCEPT_INVITE_SUPERSEDED_TITLE,
                    WordingKey.ACCEPT_INVITE_SUPERSEDED_BODY,
                ),
                Triple(
                    InviteRefusal.UNAVAILABLE,
                    WordingKey.ACCEPT_INVITE_UNAVAILABLE_TITLE,
                    WordingKey.ACCEPT_INVITE_UNAVAILABLE_BODY,
                ),
                Triple(
                    InviteRefusal.INACTIVE,
                    WordingKey.ACCEPT_INVITE_UNAVAILABLE_TITLE,
                    WordingKey.ACCEPT_INVITE_INACTIVE_BODY,
                ),
            )) {
            val content = draw(AcceptInvitePage("invite", refusal = refusal))

            assertEquals(t(title), content.heading)
            assertEquals(t(body), content.subtitle)
            assertEquals(inviteRefusalMark(refusal), content.mark)
            assertTrue(content.blocks.isEmpty())
        }
    }

    @Test
    fun refusalMarksAreAClockForTimeALetterForANewerOneAndALockForTheRest() {
        val quiet = ScreenMark.Tone.QUIET

        assertEquals(ScreenMark(FormIcon.CLOCK, quiet), inviteRefusalMark(InviteRefusal.EXPIRED))
        assertEquals(
            ScreenMark(FormIcon.CLOCK, quiet),
            inviteRefusalMark(InviteRefusal.WINDOW_ENDED),
        )
        assertEquals(ScreenMark(FormIcon.MAIL, quiet), inviteRefusalMark(InviteRefusal.SUPERSEDED))
        assertEquals(
            ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS),
            inviteRefusalMark(InviteRefusal.ACCEPTED),
        )

        for (refusal in
            listOf(
                InviteRefusal.INVALID,
                InviteRefusal.REVOKED,
                InviteRefusal.UNAVAILABLE,
                InviteRefusal.INACTIVE,
            )) {
            assertEquals(ScreenMark(FormIcon.LOCK, quiet), inviteRefusalMark(refusal))
        }
    }

    @Test
    fun alreadyAcceptedSaysSoWithSignIn() {
        val content = draw(AcceptInvitePage("invite", refusal = InviteRefusal.ACCEPTED))

        assertEquals(t(WordingKey.ACCEPT_INVITE_ACCEPTED_TITLE), content.heading)
        assertEquals(listOf(FormAction.SignInFromInvitation), content.links.map { it.action })
        assertEquals(t(WordingKey.COMMON_SIGN_IN), content.links.first().label)
    }

    @Test
    fun windowEndedNamesTheDayItEnded() {
        val content =
            draw(
                AcceptInvitePage("invite", refusal = InviteRefusal.WINDOW_ENDED, endedAt = earlier)
            )

        assertEquals("1 January 2020", date(earlier))
        assertEquals(t(WordingKey.ACCEPT_INVITE_WINDOW_ENDED_TITLE), content.heading)
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_WINDOW_ENDED_BODY, "date" to "1 January 2020"),
            content.subtitle,
        )
    }

    @Test
    fun windowEndedWithNoDayNamedSaysTheAccessIsUnavailable() {
        val content = draw(AcceptInvitePage("invite", refusal = InviteRefusal.WINDOW_ENDED))

        assertEquals(t(WordingKey.ACCEPT_INVITE_UNAVAILABLE_BODY), content.subtitle)
    }

    @Test
    fun noInvitationAndNoReasonIsNotValid() {
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_INVALID_TITLE),
            draw(AcceptInvitePage("")).heading,
        )
    }

    // A new person

    @Test
    fun activateAsksTheNamesShowsTheAddressAndTakesThePasswordTwice() {
        val content = draw(page())
        val email = content.fields.first { it.key == FieldKey.EMAIL }
        val confirm = content.fields.first { it.key == FieldKey.CONFIRM_PASSWORD }
        val screens = FormFixtures.screens(flow)

        assertEquals(t(WordingKey.ACCEPT_INVITE_TITLE), content.heading)
        assertEquals(t(WordingKey.ACCEPT_INVITE_SUBTITLE_ACTIVATE), content.subtitle)
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_INVITED_TO, "app" to "Analytical Engine"),
            content.context,
        )
        assertEquals(
            listOf(
                FieldKey.FIRST_NAME,
                FieldKey.LAST_NAME,
                FieldKey.EMAIL,
                FieldKey.PASSWORD,
                FieldKey.CONFIRM_PASSWORD,
            ),
            content.keys,
        )
        assertTrue(email.readOnly)
        assertEquals(
            words.get(WordingKey.ACCEPT_INVITE_POLICY_HINT, screens.policy()),
            confirm.note,
        )
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), content.focus)
        assertEquals(listOf(FormAction.AcceptInvitation), content.buttons.map { it.action })
        assertEquals(t(WordingKey.ACCEPT_INVITE_SUBMIT), content.buttons.first().label)
        assertNull(content.summary)
    }

    @Test
    fun activateAsksTheCustomersFieldsWhereTheListPlacesThemWithThePasswordsLast() {
        val content =
            draw(
                page(
                    mapOf(
                        "signup_fields" to
                            listOf(
                                mapOf(
                                    "key" to "first_name",
                                    "type" to "built_in",
                                    "required" to true,
                                ),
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
            )

        assertEquals(
            listOf(
                FieldKey.FIRST_NAME,
                FieldKey.EMAIL,
                FieldKey.Profile("company"),
                FieldKey.PASSWORD,
                FieldKey.CONFIRM_PASSWORD,
            ),
            content.keys,
        )
    }

    @Test
    fun activateWithFieldsRefusedPutsTheListFirstAndFocusesIt() {
        val content =
            draw(
                page(
                    mapOf(
                        "signup_fields" to
                            listOf(
                                mapOf(
                                    "key" to "first_name",
                                    "type" to "built_in",
                                    "required" to true,
                                ),
                                mapOf("key" to "email", "type" to "built_in", "required" to true),
                                mapOf(
                                    "key" to "company",
                                    "type" to "short_text",
                                    "required" to true,
                                    "label" to "Company",
                                    "person_can_see" to true,
                                    "person_can_edit" to true,
                                ),
                                mapOf(
                                    "key" to "password",
                                    "type" to "built_in",
                                    "required" to true,
                                ),
                            )
                    )
                ) {
                    it.copy(
                        problems =
                            FormFixtures.problems(
                                "first_name" to "required",
                                "company" to "required",
                            )
                    )
                }
            )

        assertEquals(FocusTarget.ErrorSummary, content.focus)
        assertTrue(content.blocks.first() is Block.ErrorSummary)
    }

    @Test
    fun activateWithARefusalNamingNoFieldDrawnSaysTheGeneralSentence() {
        val content =
            draw(page { it.copy(problems = FormFixtures.problems("nickname" to "required")) })

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.COMMON_GENERIC_ERROR)),
            content.alert,
        )
    }

    @Test
    fun activateWithPasswordsNotTheSameMarksAndFocusesTheSecond() {
        val alert = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.ACCEPT_INVITE_MISMATCH))
        val content =
            draw(page { it.copy(errorField = PasswordField.CONFIRM_PASSWORD) }, alert = alert)

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_ENTER_SAME_TWICE),
            content.fields.first { it.key == FieldKey.CONFIRM_PASSWORD }.error,
        )
        assertEquals(FocusTarget.Field(FieldKey.CONFIRM_PASSWORD), content.focus)
        assertEquals(alert, content.alert)
    }

    @Test
    fun activateWithThePasswordRefusedAsksForADifferentOne() {
        val content = draw(page { it.copy(errorField = PasswordField.PASSWORD) })

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_CHOOSE_DIFFERENT),
            content.fields.first { it.key == FieldKey.PASSWORD }.error,
        )
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
    }

    @Test
    fun activateIntoAnOrganizationPutsTheSummaryAboveTheFields() {
        val content = draw(page(mapOf("organization_name" to "Initrode", "role_name" to "Member")))

        assertEquals(
            listOf(
                t(WordingKey.ACCEPT_INVITE_SUMMARY_ORGANIZATION),
                t(WordingKey.ACCEPT_INVITE_SUMMARY_ACCESS),
                t(WordingKey.ACCEPT_INVITE_SUMMARY_FROM),
            ),
            content.summary?.items?.map { it.term },
        )
        assertTrue(
            content.blocks.indexOfFirst { it is Block.Summary } <
                content.blocks.indexOfFirst { it is Block.Field }
        )
    }

    @Test
    fun activateAcceptPressedIsBusyWithNothingElsePressable() {
        val content = draw(page(), activity = FormAction.AcceptInvitation)

        assertTrue(content.buttons.first().busy)
        assertTrue(content.fields.all { it.disabled })
        assertTrue(
            content.blocks.mapNotNull { (it as? Block.SignupField)?.field }.all { it.disabled }
        )
    }

    // A password reset

    @Test
    fun aPasswordResetAsksThePasswordTwiceWithItsOwnHeadingAndButton() {
        val content = draw(page(mapOf("intent" to "password_reset")))

        assertEquals(t(WordingKey.ACCEPT_INVITE_RESET_TITLE), content.heading)
        assertEquals(t(WordingKey.ACCEPT_INVITE_SUBTITLE_PASSWORD_RESET), content.subtitle)
        assertNull(content.context)
        assertEquals(listOf(FieldKey.PASSWORD, FieldKey.CONFIRM_PASSWORD), content.keys)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
        assertEquals(t(WordingKey.ACCEPT_INVITE_RESET_SUBMIT), content.buttons.first().label)
    }

    // Someone who holds an account

    @Test
    fun grantSignedInAsTheInviteeAsksNothingAndShowsWhoAndConsent() {
        val content = draw(page(joining("grant", "signed_in_as_invitee" to true)))

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT_SESSION, "email" to invitee),
            content.subtitle,
        )
        assertEquals(listOf(FieldKey.EMAIL), content.fields.map { it.key })
        assertEquals(
            listOf(
                WhoLineBlock(
                    t(WordingKey.ACCEPT_INVITE_SIGNED_IN_AS, "email" to invitee),
                    FormIcon.USER,
                    ok = true,
                )
            ),
            content.whoLines,
        )
        assertTrue(
            content.blocks.contains(
                Block.Consent(t(WordingKey.ACCEPT_INVITE_CONSENT, "org" to "Initrode"))
            )
        )
        assertEquals(listOf(FormAction.AcceptInvitation), content.buttons.map { it.action })
    }

    @Test
    fun grantSignedInAsSomeoneElseShowsWhoSignOutAndThePasswordInstead() {
        val content =
            draw(
                page(joining("grant", "signed_in_as_invitee" to false)),
                signedIn = "ada@example.test",
            )
        val signOut = content.buttons.single()

        assertEquals(t(WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT), content.subtitle)
        assertEquals(
            t(
                WordingKey.ACCEPT_INVITE_SIGNED_IN_AS_OTHER,
                "signedIn" to "ada@example.test",
                "email" to invitee,
            ),
            content.whoLines.first().text,
        )
        assertEquals(FormAction.SignOutForInvitation, signOut.action)
        assertEquals(FormIcon.SIGN_OUT, signOut.icon)
        assertEquals(ButtonStyle.SECONDARY, signOut.style)
        assertEquals(listOf(FormAction.UseInvitePassword), content.links.map { it.action })
        assertTrue(content.fields.isEmpty())
    }

    @Test
    fun grantSignedInAsSomeoneTheClientCannotNameDrawsNoLineSayingWho() {
        val content = draw(page(joining("grant", "signed_in_as_invitee" to false)))

        assertTrue(content.whoLines.isEmpty())
    }

    @Test
    fun grantSignedInAsSomeoneElseWithNoPasswordTakenSaysSignOutThenReopen() {
        val content =
            draw(
                page(
                    joining(
                        "grant",
                        "signed_in_as_invitee" to false,
                        "proof_methods" to listOf("session"),
                    )
                ),
                signedIn = "ada@example.test",
            )

        assertEquals(
            Block.Paragraph(t(WordingKey.ACCEPT_INVITE_SIGN_OUT_THEN_REOPEN, "email" to invitee)),
            content.blocks.last(),
        )
        assertTrue(content.links.isEmpty())
    }

    @Test
    fun grantSignedOutWithNoPasswordTakenAsksToSignInFirstNamingSingleSignOn() {
        val content =
            draw(
                page(joining("grant", "proof_methods" to listOf("session"), "requires_sso" to true))
            )

        assertEquals(
            listOf(
                WhoLineBlock(
                    t(WordingKey.ACCEPT_INVITE_SIGN_IN_REQUIRED_SSO, "org" to "Initrode"),
                    FormIcon.SSO,
                    ok = false,
                )
            ),
            content.whoLines,
        )
        assertEquals(listOf(FormAction.SignInFromInvitation), content.buttons.map { it.action })
        assertEquals(t(WordingKey.ACCEPT_INVITE_SIGN_IN_TO_ACCEPT), content.buttons.first().label)
        assertEquals(
            Block.Paragraph(t(WordingKey.ACCEPT_INVITE_SIGN_IN_THEN_REOPEN)),
            content.blocks.last(),
        )
        assertTrue(content.fields.isEmpty())
    }

    @Test
    fun addToAppSignedOutWithNoPasswordTakenAsksToSignInFirst() {
        val content = draw(page(joining("add_to_app", "proof_methods" to listOf("session"))))

        assertEquals(t(WordingKey.ACCEPT_INVITE_SIGN_IN_REQUIRED), content.whoLines.first().text)
        assertFalse(content.blocks.any { it is Block.Consent })
    }

    @Test
    fun grantSignedOutAsksThePersonsOwnPasswordWithItsHintAndConsent() {
        val content = draw(page(joining("grant")))
        val password = content.fields.first { it.key == FieldKey.PASSWORD }

        assertEquals(FieldRole.CURRENT_PASSWORD, password.role)
        assertEquals(t(WordingKey.ACCEPT_INVITE_EXISTING_PASSWORD_HINT), password.note)
        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
        assertTrue(
            content.blocks.contains(
                Block.Consent(t(WordingKey.ACCEPT_INVITE_CONSENT, "org" to "Initrode"))
            )
        )
    }

    @Test
    fun addToAppSignedOutAsksThePasswordWithNoHintAndItsOwnSubtitle() {
        val content = draw(page(joining("add_to_app", "organization_name" to null)))
        val password = content.fields.first { it.key == FieldKey.PASSWORD }

        assertEquals(t(WordingKey.ACCEPT_INVITE_SUBTITLE_ADD_TO_APP), content.subtitle)
        assertNull(password.note)
        assertNull(content.summary)
    }

    @Test
    fun aPasswordRefusedAsksToCheckIt() {
        val content = draw(page(joining("grant")) { it.copy(errorField = PasswordField.PASSWORD) })

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_CHECK_PASSWORD),
            content.fields.first { it.key == FieldKey.PASSWORD }.error,
        )
    }

    @Test
    fun usingThePasswordInsteadDrawsThePasswordFormDespiteTheSession() {
        val content =
            draw(
                page(joining("grant", "signed_in_as_invitee" to false)) {
                    it.copy(preferPassword = true)
                },
                signedIn = "ada@example.test",
            )

        assertEquals(listOf(FieldKey.EMAIL, FieldKey.PASSWORD), content.fields.map { it.key })
    }

    @Test
    fun theSummaryNamesTheOrganizationAccessWindowAndSender() {
        val content =
            draw(
                page(
                    joining(
                        "grant",
                        "node_name" to "EU Office",
                        "effective_from" to later,
                        "effective_to" to later,
                        "inviter_name" to "Ada Lovelace",
                    )
                )
            )

        assertEquals(
            listOf(
                "Initrode",
                t(WordingKey.ACCEPT_INVITE_ACCESS_AT, "role" to "Member", "place" to "EU Office"),
                "${t(WordingKey.ACCEPT_INVITE_STARTS, "date" to date(later))} · " +
                    t(WordingKey.ACCEPT_INVITE_ENDS, "date" to date(later)),
                "Ada Lovelace",
            ),
            content.summary?.items?.map { it.value },
        )
    }

    @Test
    fun theSummarySaysNoStartAlreadyPastAndThePlainAccessWithNoRole() {
        val content =
            draw(
                page(
                    joining(
                        "grant",
                        "role_name" to null,
                        "effective_from" to earlier,
                        "inviter_name" to null,
                    )
                )
            )

        assertEquals(
            listOf("Initrode", t(WordingKey.ACCEPT_INVITE_ACCESS_NO_ROLE)),
            content.summary?.items?.map { it.value },
        )
    }

    // Accepted

    private fun accepted(vararg fields: Pair<String, Any?>): ScreenContent =
        draw(page { it.copy(accepted = FormFixtures.accepted(fields.toMap())) })

    @Test
    fun acceptedIsDoneWithSignIn() {
        val content = accepted()

        assertEquals(t(WordingKey.ACCEPT_INVITE_TITLE), content.heading)
        assertEquals(
            FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.ACCEPT_INVITE_SUCCESS)),
            content.alert,
        )
        assertEquals(listOf(FormAction.SignInFromInvitation), content.links.map { it.action })
    }

    @Test
    fun acceptedPasswordResetHasItsOwnHeading() {
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_RESET_TITLE),
            accepted("intent" to "password_reset").heading,
        )
    }

    @Test
    fun acceptedIntoNoApplicationLeavesNowhereToSignInYet() {
        val content = accepted("app_name" to null)

        assertEquals(
            FormMessage(
                FormMessage.Tone.SUCCESS,
                t(WordingKey.ACCEPT_INVITE_SUCCESS_DIRECTORY_ONLY),
            ),
            content.alert,
        )
        assertTrue(content.blocks.isEmpty())
    }

    @Test
    fun acceptedAlreadyAMemberSaysTheAccessAddedWithContinue() {
        val content =
            accepted(
                "intent" to "grant",
                "organization_name" to "Initrode",
                "role_name" to "Member",
                "already_member" to true,
            )
        val access =
            t(WordingKey.ACCEPT_INVITE_ACCESS_AT, "role" to "Member", "place" to "Initrode")

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_ALREADY_MEMBER_TITLE, "org" to "Initrode"),
            content.heading,
        )
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_ALREADY_MEMBER_ACCESS, "access" to access),
            content.subtitle,
        )
        assertEquals(ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS), content.mark)
        assertEquals(listOf(FormAction.SignInFromInvitation), content.buttons.map { it.action })
        assertEquals(t(WordingKey.ACCEPT_INVITE_CONTINUE), content.buttons.first().label)
    }

    @Test
    fun acceptedAlreadyAMemberWithNoRoleHasNoAccessLine() {
        val content = accepted("organization_name" to "Initrode", "already_member" to true)

        assertNull(content.subtitle)
    }

    @Test
    fun acceptedByAGrantSaysTheAccessAndOtherOrganizationsUnchanged() {
        val content =
            accepted(
                "intent" to "grant",
                "organization_name" to "Initrode",
                "role_name" to "Member",
            )
        val access =
            t(WordingKey.ACCEPT_INVITE_ACCESS_AT, "role" to "Member", "place" to "Initrode")

        assertEquals(t(WordingKey.ACCEPT_INVITE_JOINED_TITLE, "org" to "Initrode"), content.heading)
        assertEquals(
            "${t(WordingKey.ACCEPT_INVITE_JOINED_ACCESS, "access" to access)} " +
                t(WordingKey.ACCEPT_INVITE_JOINED_OTHERS_UNCHANGED),
            content.subtitle,
        )
    }

    @Test
    fun acceptedWithAccessToComeNamesTheDayItStarts() {
        val content =
            accepted(
                "intent" to "add_to_app",
                "organization_name" to "Initrode",
                "role_name" to "Member",
                "effective_from" to later,
            )
        val access =
            t(WordingKey.ACCEPT_INVITE_ACCESS_AT, "role" to "Member", "place" to "Initrode")

        assertEquals(
            t(WordingKey.ACCEPT_INVITE_JOINED_STARTS, "access" to access, "date" to date(later)),
            content.subtitle,
        )
    }
}
