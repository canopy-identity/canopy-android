package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectIdentity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sign-up screen, the screens that confirm an address, finishing a profile and the signed-in
 * screen, state by state, as the describers make them from the recorded configuration and words.
 */
class SignUpScreensTest {
    private val email = "ada@example.test"

    private val builtIns: List<Map<String, Any?>> =
        listOf(
            mapOf("key" to "email", "type" to "built_in", "required" to true),
            mapOf("key" to "password", "type" to "built_in", "required" to true),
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

    private val everyKind: List<Map<String, Any?>> =
        listOf(
            mapOf("key" to "first_name", "type" to "built_in", "required" to true),
            mapOf("key" to "last_name", "type" to "built_in", "required" to false),
            mapOf("key" to "email", "type" to "built_in", "required" to true),
            own(
                "company",
                "short_text",
                true,
                mapOf("max_length" to 80, "help_text" to "Where you work"),
            ),
            mapOf("key" to "password", "type" to "built_in", "required" to true),
            own("about", "long_text", more = mapOf("max_length" to 500)),
            own(
                "team",
                "dropdown",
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
            own(
                "terms",
                "checkbox",
                true,
                mapOf("label" to "I accept the [terms](https://example.test/terms)"),
            ),
        )

    private fun config(
        fields: List<Map<String, Any?>> = builtIns,
        signup: Boolean = true,
        providers: List<Map<String, Any?>> = emptyList(),
    ): DirectAuthConfig =
        FormFixtures.config(
            FormFixtures.everyWay +
                mapOf(
                    "allow_self_signup" to signup,
                    "social_providers" to providers,
                    "signup_fields" to fields,
                )
        )

    private fun flow(
        config: DirectAuthConfig = config(),
        words: Words = FormFixtures.words,
    ): SignInFlow = SignInFlow(config, words, FormPlatform(passkeys = true, webAuthn = true), true)

    private fun screens(
        flow: SignInFlow = flow(),
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
    ): Screens = FormFixtures.screens(flow, fields, activity?.let { Activity(it) })

    private fun draw(
        page: SignInPage,
        flow: SignInFlow = flow(),
        fields: FormFields = FormFields(),
        activity: FormAction? = null,
        alert: FormMessage? = null,
    ): ScreenContent = screens(flow, fields, activity).describe(SignInState(page, alert))

    private fun register(
        fields: List<Map<String, Any?>> = builtIns,
        problems: List<com.canopyio.SignupFieldProblem> = emptyList(),
        activity: FormAction? = null,
        typed: FormFields = FormFields(),
    ): ScreenContent =
        draw(
            SignInPage.Register(RegisterPage(problems = problems)),
            flow(config(fields)),
            typed,
            activity,
        )

    private val words = FormFixtures.words

    private fun t(key: WordingKey, vararg vars: Pair<String, Any>): String =
        words.get(
            key,
            vars.associate { (name, value) ->
                name to
                    when (value) {
                        is Int -> WordValue.of(value)
                        else -> WordValue.of(value.toString())
                    }
            },
        )

    private val ScreenContent.fields: List<FieldBlock>
        get() = blocks.mapNotNull {
            when (it) {
                is Block.Field -> it.field
                is Block.CodeField -> it.field
                else -> null
            }
        }

    private fun ScreenContent.field(key: FieldKey): FieldBlock = fields.first { it.key == key }

    private val ScreenContent.signupFields: List<SignupFieldBlock>
        get() = blocks.mapNotNull { (it as? Block.SignupField)?.field }

    private fun ScreenContent.signupField(key: String): SignupFieldBlock = signupFields.first {
        it.key == FieldKey.Profile(key)
    }

    private val ScreenContent.buttons: List<ButtonBlock>
        get() = blocks.flatMap {
            when (it) {
                is Block.Button -> listOf(it.button)
                is Block.Providers -> it.providers.buttons
                else -> emptyList()
            }
        }

    private fun ScreenContent.button(action: FormAction): ButtonBlock = buttons.first {
        it.action == action
    }

    private val ScreenContent.actions: List<FormAction>
        get() = blocks.flatMap {
            when (it) {
                is Block.Links -> it.links.map { link -> link.action }
                is Block.Footnote -> listOf(it.footnote.link.action)
                else -> emptyList()
            }
        }

    // Sign up

    @Test
    fun signUpWithNoFieldsOfItsOwnAsksTheEmailAndPassword() {
        val content = register()
        val screens = screens()

        assertEquals(t(WordingKey.REGISTER_HEADING), content.heading)
        assertEquals(listOf(FieldKey.EMAIL, FieldKey.PASSWORD), content.fields.map { it.key })
        assertTrue(content.signupFields.isEmpty())
        assertEquals(FieldRole.NEW_PASSWORD, content.field(FieldKey.PASSWORD).role)
        assertEquals(
            words.get(WordingKey.REGISTER_POLICY_HINT, screens.policy()),
            content.field(FieldKey.PASSWORD).note,
        )
        assertEquals(FocusTarget.Field(FieldKey.EMAIL), content.focus)
        assertEquals(
            t(WordingKey.REGISTER_CREATE_ACCOUNT_BUTTON),
            content.button(FormAction.SubmitSignUp).label,
        )
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun signUpDrawsTheNamesSideBySide() {
        val content =
            register(
                listOf(
                    mapOf("key" to "first_name", "type" to "built_in", "required" to true),
                    mapOf("key" to "last_name", "type" to "built_in", "required" to true),
                ) + builtIns
            )
        val pair = content.sections.flatten().first() as Block.Pair

        assertEquals(FieldKey.FIRST_NAME, pair.start.key)
        assertEquals(FieldRole.GIVEN_NAME, pair.start.role)
        assertEquals(t(WordingKey.REGISTER_FIRST_NAME_LABEL), pair.start.label)
        assertEquals(FieldKey.LAST_NAME, pair.end.key)
        assertEquals(FieldRole.FAMILY_NAME, pair.end.role)
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), content.focus)
    }

    @Test
    fun signUpDrawsEveryKindOfControlInTheCustomersOrder() {
        val order =
            register(everyKind).blocks.mapNotNull {
                when (it) {
                    is Block.Field -> it.field.key
                    is Block.SignupField -> it.field.key
                    else -> null
                }
            }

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
            order,
        )
    }

    @Test
    fun signUpDrawsNoFieldThePersonCannotSee() {
        val content =
            register(builtIns + own("ref", "short_text", more = mapOf("person_can_see" to false)))

        assertTrue(content.signupFields.isEmpty())
    }

    @Test
    fun shortTextHasItsLabelHelpTextAndCount() {
        val company = register(everyKind).signupField("company")

        assertEquals(SignupFieldBlock.Control.Text, company.control)
        assertEquals(FieldRole.TEXT, company.role)
        assertEquals("Company", company.label)
        assertEquals("Where you work", company.hint)
        assertEquals(CharacterCount(80, t(WordingKey.FIELDS_LIMIT, "max" to 80)), company.count)
        assertEquals("Where you work", company.accessibilityHint)
    }

    @Test
    fun longTextHasSeveralLinesAndTheCount() {
        val about = register(everyKind).signupField("about")

        assertEquals(SignupFieldBlock.Control.LongText, about.control)
        assertEquals(FieldRole.LONG_TEXT, about.role)
        assertEquals(500, about.count?.max)
    }

    @Test
    fun dropdownHasItsChoicesAndThePlaceholder() {
        val team = register(everyKind).signupField("team")

        assertEquals(
            SignupFieldBlock.Control.Dropdown(
                listOf(ChoiceOption("eng", "Engineering"), ChoiceOption("ops", "Operations")),
                t(WordingKey.FIELDS_CHOOSE),
            ),
            team.control,
        )
        assertEquals(FieldRole.CHOICE, team.role)
    }

    @Test
    fun dropdownReadsTheChoicesInTheFormsLanguageWhereTheTextWordsThem() {
        val french =
            Words(
                FormFixtures.text(
                    mapOf(
                        "signupFields.team.label" to "Équipe",
                        "signupFields.team.choices.eng" to "Ingénierie",
                    )
                )
            )
        val team =
            draw(SignInPage.Register(RegisterPage()), flow(config(everyKind), french))
                .signupField("team")

        assertEquals("Équipe", team.label)
        assertEquals(
            SignupFieldBlock.Control.Dropdown(
                listOf(ChoiceOption("eng", "Ingénierie"), ChoiceOption("ops", "Operations")),
                french.get(WordingKey.FIELDS_CHOOSE),
            ),
            team.control,
        )
    }

    @Test
    fun checkboxIsNamedByItsWordsWithoutTheLinkAddress() {
        val terms = register(everyKind).signupField("terms")

        assertEquals(SignupFieldBlock.Control.Checkbox, terms.control)
        assertEquals(FieldRole.CHECK, terms.role)
        assertEquals("I accept the [terms](https://example.test/terms)", terms.label)
        assertEquals("I accept the terms", terms.accessibilityLabel)
    }

    @Test
    fun numberStatesItsRangeUnderIt() {
        val seats = register(everyKind).signupField("seats")

        assertEquals(SignupFieldBlock.Control.Number, seats.control)
        assertEquals(FieldRole.NUMBER, seats.role)
        assertEquals(t(WordingKey.FIELDS_RANGE_BETWEEN, "min" to "1", "max" to "50"), seats.note)
    }

    @Test
    fun theScreenIsTheSameEmptyOrFilled() {
        val filled =
            FormFields(
                email = email,
                password = "secret",
                firstName = "Ada",
                lastName = "Lovelace",
                profile =
                    mapOf(
                        "company" to "Analytical",
                        "about" to "Notes",
                        "team" to "eng",
                        "seats" to "3",
                        "terms" to FormFields.TICKED,
                    ),
            )

        assertEquals(register(everyKind).sections, register(everyKind, typed = filled).sections)
    }

    @Test
    fun submittingDisablesEveryControlAndCreateAccountIsBusy() {
        val content = register(everyKind, activity = FormAction.SubmitSignUp)

        assertTrue(content.signupFields.all { it.disabled })
        assertTrue(content.fields.all { it.disabled })
        assertTrue(content.button(FormAction.SubmitSignUp).busy)
    }

    @Test
    fun onlyAnOptionalFieldSaysSo() {
        val content = register(everyKind)
        val company = content.signupField("company")
        val about = content.signupField("about")
        val last = content.signupFields.first { it.key == FieldKey.LAST_NAME }
        val optional = t(WordingKey.COMMON_OPTIONAL)

        assertTrue(company.required)
        assertNull(company.optional)
        assertEquals("Company", company.accessibilityLabel)
        assertFalse(about.required)
        assertEquals(optional, about.optional)
        assertEquals("About, $optional", about.accessibilityLabel)
        assertEquals(optional, last.optional)
    }

    @Test
    fun oneErrorStandsBesideItsFieldWhichTakesFocus() {
        val content = register(everyKind, FormFixtures.problems("company" to "required"))
        val company = content.signupField("company")
        val required = t(WordingKey.FIELDS_REQUIRED)

        assertEquals(required, company.error)
        assertEquals("$required Where you work", company.accessibilityHint)
        assertEquals(FocusTarget.Field(FieldKey.Profile("company")), content.focus)
        assertFalse(content.blocks.any { it is Block.ErrorSummary })
        assertNull(content.alert)
    }

    @Test
    fun severalErrorsStandBesideTheirFieldsWithTheListFirst() {
        val content =
            register(
                everyKind,
                FormFixtures.problems(
                    "first_name" to "required",
                    "seats" to "too_high",
                    "terms" to "required",
                    "team" to "not_a_choice",
                ),
            )
        val error = { key: FieldKey -> content.signupFields.first { it.key == key }.error }

        assertEquals(FocusTarget.ErrorSummary, content.focus)
        assertEquals(
            Block.ErrorSummary(
                ErrorSummaryBlock(
                    t(WordingKey.FIELDS_SUMMARY),
                    listOf(
                        ErrorSummaryBlock.Item(
                            t(WordingKey.REGISTER_FIRST_NAME_LABEL),
                            FieldKey.FIRST_NAME,
                        ),
                        ErrorSummaryBlock.Item("Team", FieldKey.Profile("team")),
                        ErrorSummaryBlock.Item("Seats", FieldKey.Profile("seats")),
                        ErrorSummaryBlock.Item("I accept the terms", FieldKey.Profile("terms")),
                    ),
                )
            ),
            content.blocks.first(),
        )
        assertEquals(t(WordingKey.FIELDS_FIRST_NAME_REQUIRED), error(FieldKey.FIRST_NAME))
        assertEquals(
            t(WordingKey.FIELDS_NUMBER_BETWEEN, "min" to "1", "max" to "50"),
            error(FieldKey.Profile("seats")),
        )
        assertEquals(t(WordingKey.FIELDS_REQUIRED_CHECK), error(FieldKey.Profile("terms")))
        assertEquals(t(WordingKey.FIELDS_NOT_A_CHOICE), error(FieldKey.Profile("team")))
        // The range is what the error says, so the line under the number is not said twice.
        assertNull(content.signupField("seats").note)
    }

    @Test
    fun anErrorForAFieldNotDrawnSaysTheGenericSentence() {
        val content = register(problems = FormFixtures.problems("nickname" to "required"))

        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.COMMON_GENERIC_ERROR)),
            content.alert,
        )
    }

    @Test
    fun aPasswordTooShortOrBreachedIsSaidInTheAlert() {
        val words =
            Words(
                FormFixtures.text(
                    refusals =
                        mapOf(
                            "auth.password_length" to "Too short.",
                            "auth.password_breached" to "Found in a breach.",
                        )
                )
            )
        val flow = flow(words = words)

        for ((code, said) in
            listOf(
                "auth.password_length" to "Too short.",
                "auth.password_breached" to "Found in a breach.",
            )) {
            val alert = flow.refusal(FormFixtures.refused(code))

            assertEquals(FormMessage(FormMessage.Tone.ERROR, said), alert)
            assertEquals(
                alert,
                draw(SignInPage.Register(RegisterPage()), flow, alert = alert).alert,
            )
        }
    }

    @Test
    fun signUpUnavailableSaysSoWithTheWayBack() {
        val flow = flow(config(signup = false))
        val state = flow.opening(CanopySignInStart.SignUp)
        val content = screens(flow).describe(state)

        assertEquals(SignInState(SignInPage.Register(RegisterPage(unavailable = true))), state)
        assertEquals(
            FormMessage(FormMessage.Tone.ERROR, t(WordingKey.REGISTER_UNAVAILABLE)),
            content.alert,
        )
        assertTrue(content.fields.isEmpty())
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun socialProvidersStandAboveTheFields() {
        val flow =
            flow(
                config(
                    providers =
                        listOf(
                            mapOf(
                                "slug" to "google",
                                "kind" to "google",
                                "display_name" to "Google",
                            )
                        )
                )
            )
        val content = draw(SignInPage.Register(RegisterPage()), flow)
        val providers = content.sections.first().single() as Block.Providers

        assertEquals(
            listOf(FormAction.SignInWithProvider("google")),
            providers.providers.buttons.map { it.action },
        )
        assertEquals(listOf(Block.Divider(t(WordingKey.LOGIN_OR))), content.sections[1])
    }

    // Confirm the email

    private val verifyFirst =
        SignInPage.VerifyFirst(VerifyFirstPage(email, VerifyFirstPage.Reason.SIGN_UP))

    @Test
    fun confirmingTheEmailNamesTheAddressAndTakesTheCode() {
        val flow = flow()
        val content = draw(verifyFirst, flow)
        val body =
            if (flow.config.authLinksBaseUrl != null) WordingKey.FORM_VERIFY_CODE_AND_LINK_BODY
            else WordingKey.FORM_VERIFY_CODE_BODY

        assertEquals(t(WordingKey.FORM_VERIFY_SIGN_UP_HEADING), content.heading)
        assertEquals(t(body, "email" to email), content.subtitle)
        assertTrue(content.subtitle.orEmpty().contains(email))
        assertEquals(FieldRole.ONE_TIME_CODE, content.field(FieldKey.CODE).role)
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
        assertEquals(
            t(WordingKey.FORM_VERIFY_VERIFY),
            content.button(FormAction.VerifyEmailCode).label,
        )
        assertEquals(
            ButtonStyle.SECONDARY,
            content.button(FormAction.ResendVerificationCode).style,
        )
    }

    @Test
    fun confirmingTheEmailWithALinkToTheCustomersSiteSaysTheEmailHoldsBoth() {
        val config =
            FormFixtures.config(
                FormFixtures.everyWay + mapOf("auth_links_base_url" to "https://example.test/auth")
            )
        val content = draw(verifyFirst, flow(config))

        assertEquals(
            t(WordingKey.FORM_VERIFY_CODE_AND_LINK_BODY, "email" to email),
            content.subtitle,
        )
    }

    @Test
    fun confirmingTheEmailAfterSigningInHasItsOwnHeading() {
        val content =
            draw(SignInPage.VerifyFirst(VerifyFirstPage(email, VerifyFirstPage.Reason.SIGN_IN)))

        assertEquals(t(WordingKey.FORM_VERIFY_SIGN_IN_HEADING), content.heading)
    }

    @Test
    fun confirmingTheEmailShowsAWrongCodeOrACodeSentAgainInTheAlert() {
        val wrong = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.FORM_VERIFY_CODE_INVALID))
        val sent =
            FormMessage(
                FormMessage.Tone.SUCCESS,
                "${t(WordingKey.FORM_VERIFY_CODE_RESENT, "email" to email)} ${t(WordingKey.DELIVERY_TIP)}",
            )

        assertEquals(wrong, draw(verifyFirst, alert = wrong).alert)
        assertEquals(sent, draw(verifyFirst, alert = sent).alert)
    }

    @Test
    fun aConfirmedEmailSignsInWithTheSuccessMessage() {
        val flow = flow()
        val success = FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.VERIFY_EMAIL_SUCCESS))
        val content = draw(SignInPage.Login(LoginPage(flow.openingView())), flow, alert = success)

        assertEquals(success, content.alert)
    }

    @Test
    fun aVerificationLinkWaitsForAPressThenSaysItIsVerified() {
        val waiting = draw(SignInPage.VerifyEmail(VerifyEmailPage("t")))
        val verified =
            draw(SignInPage.VerifyEmail(VerifyEmailPage("t", VerifyEmailPage.Outcome.VERIFIED)))
        val already =
            draw(SignInPage.VerifyEmail(VerifyEmailPage("t", VerifyEmailPage.Outcome.ALREADY)))

        assertEquals(FocusTarget.Button(FormAction.VerifyEmailLink), waiting.focus)
        assertEquals(
            t(WordingKey.VERIFY_EMAIL_VERIFY),
            waiting.button(FormAction.VerifyEmailLink).label,
        )
        assertEquals(t(WordingKey.VERIFY_EMAIL_SUCCESS_TITLE), verified.heading)
        assertEquals(listOf(FormAction.OpenSignIn), verified.actions)
        assertEquals(t(WordingKey.VERIFY_EMAIL_ALREADY_VERIFIED_TITLE), already.heading)
        assertEquals(listOf(FormAction.OpenSignIn), already.actions)
    }

    @Test
    fun anExpiredOrReplacedLinkOffersAFreshOneInOnePress() {
        for ((outcome, title, icon) in
            listOf(
                Triple(
                    VerifyEmailPage.Outcome.EXPIRED,
                    WordingKey.VERIFY_EMAIL_REFUSED_EXPIRED_TITLE,
                    FormIcon.CLOCK,
                ),
                Triple(
                    VerifyEmailPage.Outcome.REPLACED,
                    WordingKey.VERIFY_EMAIL_REFUSED_REPLACED_TITLE,
                    FormIcon.MAIL,
                ),
            )) {
            val content = draw(SignInPage.VerifyEmail(VerifyEmailPage("t", outcome)))

            assertEquals(t(title), content.heading)
            assertEquals(ScreenMark(icon, ScreenMark.Tone.QUIET), content.mark)
            assertEquals(
                t(WordingKey.VERIFY_EMAIL_RESEND_BUTTON),
                content.button(FormAction.ResendVerificationLink).label,
            )
        }
    }

    @Test
    fun aLinkNotValidOffersOnlySigningIn() {
        val content =
            draw(SignInPage.VerifyEmail(VerifyEmailPage("", VerifyEmailPage.Outcome.INVALID)))

        assertEquals(t(WordingKey.VERIFY_EMAIL_REFUSED_INVALID_TITLE), content.heading)
        assertTrue(content.buttons.isEmpty())
        assertEquals(listOf(FormAction.OpenSignIn), content.actions)
    }

    @Test
    fun aFreshLinkSentSaysSoWithNothingToPress() {
        val content =
            draw(SignInPage.VerifyEmail(VerifyEmailPage("t", VerifyEmailPage.Outcome.RESENT)))

        assertEquals(t(WordingKey.VERIFY_EMAIL_RESENT_TITLE), content.heading)
        assertEquals(ScreenMark(FormIcon.MAIL), content.mark)
        assertTrue(content.blocks.isEmpty())
    }

    // Finish the profile

    private val identity =
        DirectIdentity.fromJson(
            JSONObject()
                .put("id", "id-1")
                .put("email", email)
                .put("first_name", "Ada")
                .put("last_name", "Lovelace")
        )

    private fun finishProfile(
        fields: List<Map<String, Any?>>,
        verify: Boolean = false,
        problems: List<com.canopyio.SignupFieldProblem> = emptyList(),
    ): ScreenContent =
        draw(
            SignInPage.FinishProfile(
                FinishProfilePage(
                    ProfileHold(
                        "completion",
                        FormFixtures.signupFields(*fields.toTypedArray()),
                        "2030-01-01T00:00:00.000Z",
                        identity,
                        null,
                    ),
                    verify,
                    problems,
                )
            )
        )

    @Test
    fun finishingTheProfileAsksOnlyTheFieldsOwedWithContinueAndSignOut() {
        val content = finishProfile(listOf(own("company", "short_text", true)))
        val who = content.blocks.filterIsInstance<Block.WhoLine>().single().who
        val app = flow().config.productDisplayName

        assertEquals(t(WordingKey.PROFILE_TITLE), content.heading)
        assertEquals(t(WordingKey.PROFILE_SUBTITLE_ONE, "app" to app), content.subtitle)
        assertEquals(listOf(FieldKey.Profile("company")), content.signupFields.map { it.key })
        assertTrue(content.fields.isEmpty())
        assertEquals(FocusTarget.Field(FieldKey.Profile("company")), content.focus)
        assertEquals(
            t(WordingKey.ACCEPT_INVITE_CONTINUE),
            content.button(FormAction.CompleteProfile).label,
        )
        assertEquals(t(WordingKey.PROFILE_SIGNED_IN_AS, "email" to email), who.text)
        assertEquals(FormAction.SignOutOfProfile, who.link?.action)
        assertEquals(listOf(who), content.sections.last().map { (it as Block.WhoLine).who })
    }

    @Test
    fun finishingTheProfileWithSeveralFieldsSaysSo() {
        val content =
            finishProfile(
                listOf(
                    mapOf("key" to "first_name", "type" to "built_in", "required" to true),
                    own("company", "short_text", true),
                )
            )

        assertEquals(
            t(WordingKey.PROFILE_SUBTITLE_MANY, "app" to flow().config.productDisplayName),
            content.subtitle,
        )
        assertEquals(FocusTarget.Field(FieldKey.FIRST_NAME), content.focus)
    }

    @Test
    fun finishingTheProfileShowsTheStepsThisSignInTook() {
        val direct = finishProfile(listOf(own("company", "short_text", true))).progress!!
        val verified =
            finishProfile(listOf(own("company", "short_text", true)), verify = true).progress!!

        assertEquals(
            listOf(t(WordingKey.COMMON_SIGN_IN), t(WordingKey.PROFILE_STEP_LABEL)),
            direct.steps.map { it.title },
        )
        assertEquals(
            listOf(StepProgress.Step.Status.DONE, StepProgress.Step.Status.CURRENT),
            direct.steps.map { it.status },
        )
        assertEquals(
            listOf(
                t(WordingKey.COMMON_SIGN_IN),
                t(WordingKey.MFA_ENROLL_VERIFY_STEP),
                t(WordingKey.PROFILE_STEP_LABEL),
            ),
            verified.steps.map { it.title },
        )
    }

    @Test
    fun finishingTheProfileShowsARefusalBesideItsField() {
        val content =
            finishProfile(
                listOf(own("company", "short_text", true)),
                problems = FormFixtures.problems("company" to "required"),
            )

        assertEquals(t(WordingKey.FIELDS_REQUIRED), content.signupField("company").error)
        assertNull(content.alert)
    }

    // Signed in and offline

    @Test
    fun signedInSaysWhoWithTheSuccessMark() {
        val content = draw(SignInPage.SignedIn(identity))

        assertEquals(t(WordingKey.PROFILE_SIGNED_IN_AS, "email" to email), content.heading)
        assertEquals(ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS), content.mark)
        assertTrue(content.blocks.isEmpty())
    }

    @Test
    fun noConnectionIsSaidInTheAlertOnEveryScreen() {
        val flow = flow()
        val alert = flow.refusal(CanopyError.Unreachable("/v1/identity/auth/login", "offline"))

        assertEquals(FormMessage(FormMessage.Tone.ERROR, t(WordingKey.COMMON_OFFLINE)), alert)

        for (page in
            listOf(
                SignInPage.Register(RegisterPage()),
                SignInPage.ForgotPassword,
                SignInPage.VerifyFirst(VerifyFirstPage(email, VerifyFirstPage.Reason.SIGN_IN)),
                SignInPage.ResetPasswordCode(ResetPasswordCodePage(email)),
                SignInPage.ResetPassword(ResetPasswordPage("t")),
                SignInPage.VerifyEmail(VerifyEmailPage("t")),
            )) {
            assertEquals(alert, draw(page, flow, alert = alert).alert)
        }
    }

    @Test
    fun cancelIsDrawnOnTheseScreensWhenTheAppAskedForIt() {
        val flow = flow()
        val state = SignInState(SignInPage.Register(RegisterPage()))

        assertEquals(
            t(WordingKey.COMMON_CANCEL),
            FormFixtures.screens(flow, showsCancel = true).describe(state).cancel?.label,
        )
        assertNull(FormFixtures.screens(flow).describe(state).cancel)
    }
}
