package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What takes focus as each screen is drawn, where Return moves on from each field, and what the
 * checks made before sending find and mark: the first thing to type into, or the field a refusal is
 * about.
 */
class ScreenFocusTest {
    private val email = "ada@example.test"
    private val words = FormFixtures.words

    private val everyKind: List<Map<String, Any?>> =
        listOf(
            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
            mapOf("key" to "email", "type" to "built_in", "required" to true),
            own("company", "short_text", required = true),
            mapOf("key" to "password", "type" to "built_in", "required" to true),
            own("about", "long_text"),
            own(
                "team",
                "dropdown",
                required = true,
                more =
                    mapOf(
                        "choices" to
                            listOf(
                                mapOf("value" to "eng", "label" to "Engineering"),
                                mapOf("value" to "ops", "label" to "Operations"),
                            )
                    ),
            ),
            own("seats", "number", more = mapOf("min" to 1, "max" to 50)),
            own("terms", "checkbox", required = true),
        )

    private fun own(
        key: String,
        type: String,
        required: Boolean = false,
        more: Map<String, Any?> = emptyMap(),
    ): Map<String, Any?> =
        mapOf(
            "key" to key,
            "type" to type,
            "required" to required,
            "label" to key.replaceFirstChar { it.uppercase() },
            "person_can_see" to true,
        ) + more

    private val screens =
        FormFixtures.screens(
            FormFixtures.flow(
                FormFixtures.config(
                    FormFixtures.everyWay +
                        mapOf("social_providers" to emptyList<Any>(), "signup_fields" to everyKind)
                )
            )
        )

    private fun content(
        page: SignInPage,
        invalid: List<InvalidInput> = emptyList(),
    ): ScreenContent = screens.describe(SignInState(page, invalid = invalid))

    private fun focus(page: SignInPage): FocusTarget? = content(page).focus

    /** Each field Return moves on from, in the order drawn, with the field it moves to. */
    private fun next(page: SignInPage): List<Pair<FieldKey, FieldKey?>> =
        nextFields(content(page).sections.flatten()).map { (field, next) -> field.key to next }

    private val register = SignInPage.Register(RegisterPage())

    private val resetCode = SignInPage.ResetPasswordCode(ResetPasswordCodePage(email))

    private fun invite(fields: Map<String, Any?> = emptyMap()): SignInPage =
        SignInPage.AcceptInvite(AcceptInvitePage("invite", FormFixtures.invitation(fields)))

    // What each screen opens on

    @Test
    fun verifyingTheAddressFocusesTheCodeAndAskingForAResetTheEmail() {
        assertEquals(
            FocusTarget.Field(FieldKey.CODE),
            focus(SignInPage.VerifyFirst(VerifyFirstPage(email, VerifyFirstPage.Reason.SIGN_UP))),
        )
        assertEquals(FocusTarget.Field(FieldKey.EMAIL), focus(SignInPage.ForgotPassword))
    }

    @Test
    fun aResetByCodeFocusesTheCodeThenTheNewPasswordAfterAMismatchOrABreach() {
        assertEquals(FocusTarget.Field(FieldKey.CODE), focus(resetCode))

        for (error in
            listOf(
                ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD,
                ResetPasswordCodePage.ErrorField.PASSWORD,
            )) {
            assertEquals(
                FocusTarget.Field(FieldKey.PASSWORD),
                focus(
                    SignInPage.ResetPasswordCode(ResetPasswordCodePage(email, errorField = error))
                ),
            )
        }
    }

    @Test
    fun aResetByLinkFocusesTheNewPasswordThenTheSecondAfterAMismatch() {
        assertEquals(
            FocusTarget.Field(FieldKey.PASSWORD),
            focus(SignInPage.ResetPassword(ResetPasswordPage("t"))),
        )
        assertEquals(
            FocusTarget.Field(FieldKey.CONFIRM_PASSWORD),
            focus(
                SignInPage.ResetPassword(
                    ResetPasswordPage("t", errorField = PasswordField.CONFIRM_PASSWORD)
                )
            ),
        )
    }

    @Test
    fun aVerificationLinkFocusesItsButton() {
        assertEquals(
            FocusTarget.Button(FormAction.VerifyEmailLink),
            focus(SignInPage.VerifyEmail(VerifyEmailPage("t"))),
        )
    }

    @Test
    fun signUpFocusesTheFirstFieldThatTakesTyping() {
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), focus(register))
    }

    @Test
    fun anInvitationFocusesTheFirstNameForANewPersonAndThePasswordForAnAccount() {
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), focus(invite()))
        assertEquals(
            FocusTarget.Field(FieldKey.PASSWORD),
            focus(invite(mapOf("intent" to "grant", "proof_methods" to listOf("password")))),
        )
        assertEquals(
            FocusTarget.Field(FieldKey.PASSWORD),
            focus(invite(mapOf("intent" to "password_reset"))),
        )
    }

    // Where Return moves on

    @Test
    fun signUpMovesOnThroughEveryOneLineFieldBothNamesIncluded() {
        assertEquals(
            listOf(
                FieldKey.FIRST_NAME to FieldKey.LAST_NAME,
                FieldKey.LAST_NAME to FieldKey.EMAIL,
                FieldKey.EMAIL to FieldKey.Profile("company"),
                FieldKey.Profile("company") to FieldKey.PASSWORD,
                FieldKey.PASSWORD to FieldKey.Profile("seats"),
                FieldKey.Profile("seats") to null,
            ),
            next(register),
        )
    }

    @Test
    fun aResetByCodeMovesFromTheCodeThroughBothPasswords() {
        assertEquals(
            listOf(
                FieldKey.CODE to FieldKey.PASSWORD,
                FieldKey.PASSWORD to FieldKey.CONFIRM_PASSWORD,
                FieldKey.CONFIRM_PASSWORD to null,
            ),
            next(resetCode),
        )
    }

    @Test
    fun aLoneFieldSubmits() {
        assertEquals(
            listOf(FieldKey.CODE to null),
            next(SignInPage.VerifyFirst(VerifyFirstPage(email, VerifyFirstPage.Reason.SIGN_UP))),
        )
        assertEquals(listOf(FieldKey.EMAIL to null), next(SignInPage.ForgotPassword))
    }

    @Test
    fun anInvitationSkipsTheAddressItShows() {
        assertEquals(
            listOf(
                FieldKey.FIRST_NAME to FieldKey.LAST_NAME,
                FieldKey.LAST_NAME to FieldKey.PASSWORD,
                FieldKey.PASSWORD to FieldKey.CONFIRM_PASSWORD,
                FieldKey.CONFIRM_PASSWORD to null,
            ),
            next(invite()),
        )
        assertEquals(
            listOf(FieldKey.PASSWORD to null),
            next(invite(mapOf("intent" to "grant", "proof_methods" to listOf("password")))),
        )
    }

    // The checks before sending

    @Test
    fun signUpChecksEveryFieldItDrawsInTheOrderDrawn() {
        val rules = content(register).rules(FormAction.SubmitSignUp, FormFields())

        assertEquals(
            listOf(
                FieldKey.FIRST_NAME,
                FieldKey.LAST_NAME,
                FieldKey.EMAIL,
                FieldKey.Profile("company"),
                FieldKey.PASSWORD,
                FieldKey.Profile("about"),
                FieldKey.Profile("team"),
                FieldKey.Profile("seats"),
                FieldKey.Profile("terms"),
            ),
            rules.map { it.key },
        )
        assertEquals(
            listOf(true, false, true, true, true, false, true, false, true),
            rules.map { it.required },
        )
        assertEquals(listOf(FieldKey.EMAIL), rules.filter { it.email }.map { it.key })
        assertTrue(content(register).rules(FormAction.SignInWithPassword, FormFields()).isEmpty())
    }

    @Test
    fun signUpEmptyIsStoppedAtEveryRequiredFieldAndAnUntickedBox() {
        val invalid =
            InputRule.check(
                content(register).rules(FormAction.SubmitSignUp, FormFields()),
                FormAction.SubmitSignUp,
            )

        assertEquals(
            listOf(
                FieldKey.FIRST_NAME,
                FieldKey.EMAIL,
                FieldKey.Profile("company"),
                FieldKey.PASSWORD,
                FieldKey.Profile("team"),
                FieldKey.Profile("terms"),
            ),
            invalid.map { it.key },
        )
        assertTrue(invalid.all { it.problem == InputProblem.REQUIRED })
    }

    @Test
    fun signUpFilledIsStoppedOnlyByAnAddressThatIsNotOne() {
        val filled =
            FormFields(
                email = "not an address",
                password = "secret",
                firstName = "Ada",
                profile =
                    mapOf("company" to "Analytical", "team" to "eng", "terms" to FormFields.TICKED),
            )
        val invalid =
            InputRule.check(
                content(register).rules(FormAction.SubmitSignUp, filled),
                FormAction.SubmitSignUp,
            )

        assertEquals(
            listOf(InvalidInput(FieldKey.EMAIL, InputProblem.FORMAT, FormAction.SubmitSignUp)),
            invalid,
        )
    }

    @Test
    fun theFieldsStoppedAreMarkedEachInItsOwnWordsAndTheFirstTakesFocus() {
        val action = FormAction.SubmitSignUp
        val invalid =
            listOf(
                InvalidInput(FieldKey.FIRST_NAME, InputProblem.REQUIRED, action),
                InvalidInput(FieldKey.EMAIL, InputProblem.FORMAT, action),
                InvalidInput(FieldKey.Profile("team"), InputProblem.REQUIRED, action),
                InvalidInput(FieldKey.Profile("seats"), InputProblem.REQUIRED, action),
                InvalidInput(FieldKey.Profile("terms"), InputProblem.REQUIRED, action),
            )
        val content = content(register, invalid)
        val signup = content.blocks.mapNotNull { (it as? Block.SignupField)?.field }
        val error = { key: FieldKey -> signup.first { it.key == key }.error }
        val drawn = content.blocks.mapNotNull { (it as? Block.Field)?.field }

        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), content.focus)
        assertEquals(words.get(WordingKey.FIELDS_REQUIRED), error(FieldKey.FIRST_NAME))
        assertEquals(
            words.get(WordingKey.FIELDS_FORMAT),
            drawn.first { it.key == FieldKey.EMAIL }.error,
        )
        assertNull(drawn.first { it.key == FieldKey.PASSWORD }.error)
        assertEquals(words.get(WordingKey.FIELDS_REQUIRED_CHOICE), error(FieldKey.Profile("team")))
        assertEquals(words.get(WordingKey.FIELDS_REQUIRED_CHECK), error(FieldKey.Profile("terms")))
        // The range is what an error stands beside, so it is not said under the field too.
        assertNull(signup.first { it.key == FieldKey.Profile("seats") }.note)
        assertNull(error(FieldKey.LAST_NAME))
    }

    @Test
    fun theAddressAnInvitationShowsIsNeitherCheckedNorMarked() {
        val page = invite()
        val rules = content(page).rules(FormAction.AcceptInvitation, FormFields())
        val marked =
            content(
                page,
                listOf(
                    InvalidInput(FieldKey.EMAIL, InputProblem.REQUIRED, FormAction.AcceptInvitation)
                ),
            )

        assertTrue(rules.none { it.key == FieldKey.EMAIL })
        assertEquals(
            listOf(
                FieldKey.FIRST_NAME,
                FieldKey.LAST_NAME,
                FieldKey.PASSWORD,
                FieldKey.CONFIRM_PASSWORD,
            ),
            rules.map { it.key },
        )
        assertNull(
            marked.blocks
                .mapNotNull { (it as? Block.Field)?.field }
                .first { it.key == FieldKey.EMAIL }
                .error
        )
    }

    @Test
    fun aMarkForAnotherActionLeavesAFieldAlone() {
        val content =
            content(
                SignInPage.ForgotPassword,
                listOf(
                    InvalidInput(
                        FieldKey.EMAIL,
                        InputProblem.REQUIRED,
                        FormAction.SignInWithPassword,
                    )
                ),
            )
        val field = content.blocks.mapNotNull { (it as? Block.Field)?.field }.single()

        assertNull(field.error)
    }
}
