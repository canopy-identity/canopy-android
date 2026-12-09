package com.canopyio.ui

/**
 * The sign-up screen, as `#register`: the provider buttons above, then the Environment's sign-up
 * fields in its order with the email and password where it places them, and the way back to signing
 * in.
 */
internal fun Screens.register(page: RegisterPage, alert: FormMessage?): ScreenContent {
    if (page.unavailable) {
        return ScreenContent(
            heading = t(WordingKey.REGISTER_HEADING),
            subtitle = t(WordingKey.REGISTER_SUBTITLE),
            alert = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.REGISTER_UNAVAILABLE)),
            sections =
                listOf(
                    listOf(
                        Block.Links(
                            listOf(
                                link(
                                    t(WordingKey.REGISTER_BACK_TO_SIGN_IN),
                                    FormAction.OpenSignIn,
                                    back = true,
                                )
                            )
                        )
                    )
                ),
        )
    }

    val submit = FormAction.SubmitSignUp
    val email =
        field(FieldKey.EMAIL, FieldRole.EMAIL, t(WordingKey.REGISTER_EMAIL_LABEL), submit = submit)
    val password =
        field(
            FieldKey.PASSWORD,
            FieldRole.NEW_PASSWORD,
            t(WordingKey.REGISTER_PASSWORD_LABEL),
            note = t(WordingKey.REGISTER_POLICY_HINT, policy()),
            submit = submit,
        )
    val asked =
        askFields(
            config.signupFields,
            page.problems,
            t(WordingKey.REGISTER_FIRST_NAME_LABEL),
            t(WordingKey.REGISTER_LAST_NAME_LABEL),
            email = email,
            password = password,
            submit = submit,
        )
    val providers = if (ways.social) providerButtons(true)?.first else null
    val sections = mutableListOf<List<Block>>()

    if (providers != null) {
        sections += listOf(Block.Providers(providers))
        sections += listOf(Block.Divider(t(WordingKey.LOGIN_OR)))
    }

    sections +=
        listOfNotNull(asked.summary?.let { Block.ErrorSummary(it) }) +
            asked.blocks +
            Block.Button(button(t(WordingKey.REGISTER_CREATE_ACCOUNT_BUTTON), submit))
    sections +=
        listOf(
            Block.Footnote(
                FootnoteBlock(
                    t(WordingKey.REGISTER_HAVE_ACCOUNT),
                    link(t(WordingKey.REGISTER_SIGN_IN_LINK), FormAction.OpenSignIn),
                )
            )
        )

    return ScreenContent(
        heading = t(WordingKey.REGISTER_HEADING),
        subtitle = t(WordingKey.REGISTER_SUBTITLE),
        alert = if (asked.stray) genericError() else alert,
        focus = asked.focus,
        sections = sections,
    )
}

/**
 * "Check your email", for an address waiting to be verified, as `#verifyFirst`: the API emails a
 * six-digit code, and beside it a link to the customer's site when the Environment's links point
 * there, so the screen says which the email holds and takes the code.
 */
internal fun Screens.verifyFirst(page: VerifyFirstPage, alert: FormMessage?): ScreenContent {
    val withLink = config.authLinksBaseUrl != null
    val code =
        field(
            FieldKey.CODE,
            FieldRole.ONE_TIME_CODE,
            t(WordingKey.FORM_VERIFY_CODE_LABEL),
            maxLength = CODE_LENGTH,
            submit = FormAction.VerifyEmailCode,
        )

    return ScreenContent(
        heading =
            t(
                if (page.reason == VerifyFirstPage.Reason.SIGN_UP)
                    WordingKey.FORM_VERIFY_SIGN_UP_HEADING
                else WordingKey.FORM_VERIFY_SIGN_IN_HEADING
            ),
        subtitle =
            t(
                if (withLink) WordingKey.FORM_VERIFY_CODE_AND_LINK_BODY
                else WordingKey.FORM_VERIFY_CODE_BODY,
                mapOf("email" to WordValue.of(page.email)),
            ),
        alert = alert,
        focus = FocusTarget.Field(FieldKey.CODE),
        sections =
            listOf(
                listOf(
                    Block.CodeField(code),
                    Block.Button(
                        button(t(WordingKey.FORM_VERIFY_VERIFY), FormAction.VerifyEmailCode)
                    ),
                ),
                listOf(
                    Block.Button(
                        button(
                            t(WordingKey.FORM_VERIFY_RESEND),
                            FormAction.ResendVerificationCode,
                            style = ButtonStyle.SECONDARY,
                            isMain = false,
                        )
                    )
                ),
                listOf(backToSignIn()),
            ),
    )
}

/** The mark each refused link wears. */
internal fun refusalIcon(refusal: LinkRefusal): FormIcon =
    when (refusal) {
        LinkRefusal.INVALID,
        LinkRefusal.USED -> FormIcon.LOCK
        LinkRefusal.EXPIRED -> FormIcon.CLOCK
        LinkRefusal.REPLACED -> FormIcon.MAIL
    }

/**
 * An email verification link the app was opened with, as `#verifyEmail`: a button to verify rather
 * than verifying on arrival, so a mail scanner that opens the link does not spend it; then what
 * became of it.
 */
internal fun Screens.verifyEmail(page: VerifyEmailPage, alert: FormMessage?): ScreenContent {
    val signIn = Block.Links(listOf(link(t(WordingKey.COMMON_SIGN_IN), FormAction.OpenSignIn)))

    return when (page.outcome) {
        VerifyEmailPage.Outcome.RESENT ->
            ScreenContent(
                heading = t(WordingKey.VERIFY_EMAIL_RESENT_TITLE),
                subtitle =
                    "${t(WordingKey.VERIFY_EMAIL_RESENT_BODY)} ${t(WordingKey.DELIVERY_TIP)}",
                mark = ScreenMark(FormIcon.MAIL),
            )
        VerifyEmailPage.Outcome.VERIFIED,
        VerifyEmailPage.Outcome.ALREADY ->
            ScreenContent(
                heading =
                    t(
                        if (page.outcome == VerifyEmailPage.Outcome.ALREADY)
                            WordingKey.VERIFY_EMAIL_ALREADY_VERIFIED_TITLE
                        else WordingKey.VERIFY_EMAIL_SUCCESS_TITLE
                    ),
                alert = FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.VERIFY_EMAIL_SUCCESS)),
                sections = listOf(listOf(signIn)),
            )
        VerifyEmailPage.Outcome.INVALID,
        VerifyEmailPage.Outcome.EXPIRED,
        VerifyEmailPage.Outcome.REPLACED -> {
            val refusal =
                when (page.outcome) {
                    VerifyEmailPage.Outcome.EXPIRED -> LinkRefusal.EXPIRED
                    VerifyEmailPage.Outcome.REPLACED -> LinkRefusal.REPLACED
                    else -> LinkRefusal.INVALID
                }
            val (title, body) =
                when (refusal) {
                    LinkRefusal.EXPIRED ->
                        WordingKey.VERIFY_EMAIL_REFUSED_EXPIRED_TITLE to
                            WordingKey.VERIFY_EMAIL_REFUSED_EXPIRED_BODY
                    LinkRefusal.REPLACED ->
                        WordingKey.VERIFY_EMAIL_REFUSED_REPLACED_TITLE to
                            WordingKey.VERIFY_EMAIL_REFUSED_REPLACED_BODY
                    else ->
                        WordingKey.VERIFY_EMAIL_REFUSED_INVALID_TITLE to
                            WordingKey.VERIFY_EMAIL_REFUSED_INVALID_BODY
                }

            // An expired or replaced link still names its address, so the screen offers a fresh
            // one in one press. An invalid link names nobody: signing in is the way to a new one.
            ScreenContent(
                heading = t(title),
                subtitle = t(body),
                mark = ScreenMark(refusalIcon(refusal), ScreenMark.Tone.QUIET),
                alert = alert,
                sections =
                    listOf(
                        listOf(
                            if (refusal == LinkRefusal.INVALID) signIn
                            else
                                Block.Button(
                                    button(
                                        t(WordingKey.VERIFY_EMAIL_RESEND_BUTTON),
                                        FormAction.ResendVerificationLink,
                                    )
                                )
                        )
                    ),
            )
        }
        null ->
            ScreenContent(
                heading = t(WordingKey.VERIFY_EMAIL_TITLE),
                subtitle = t(WordingKey.VERIFY_EMAIL_BODY),
                mark = ScreenMark(FormIcon.MAIL),
                alert = alert,
                focus = FocusTarget.Button(FormAction.VerifyEmailLink),
                sections =
                    listOf(
                        listOf(
                            Block.Button(
                                button(
                                    t(WordingKey.VERIFY_EMAIL_VERIFY),
                                    FormAction.VerifyEmailLink,
                                )
                            )
                        )
                    ),
            )
    }
}

/**
 * Asking for a password reset, as `#forgotPassword`, by an emailed code: a reset link lands on
 * Canopy's hosted page when the Environment's links are not the app's, which a phone app cannot
 * return from.
 */
internal fun Screens.forgotPassword(alert: FormMessage?): ScreenContent {
    val email =
        field(
            FieldKey.EMAIL,
            FieldRole.EMAIL,
            t(WordingKey.FORGOT_PASSWORD_EMAIL_LABEL),
            submit = FormAction.RequestPasswordReset,
        )

    return ScreenContent(
        heading = t(WordingKey.FORGOT_PASSWORD_TITLE),
        subtitle = t(WordingKey.FORM_RESET_SUBTITLE),
        alert = alert,
        focus = FocusTarget.Field(FieldKey.EMAIL),
        sections =
            listOf(
                listOf(
                    Block.Field(email),
                    Block.Button(
                        button(t(WordingKey.FORM_RESET_SEND), FormAction.RequestPasswordReset)
                    ),
                ),
                listOf(backToSignIn()),
            ),
    )
}

/** The password updated, by a code or a link: said, with the way to sign in. */
private fun Screens.passwordUpdated(): ScreenContent =
    ScreenContent(
        heading = t(WordingKey.RESET_PASSWORD_SUCCESS_TITLE),
        alert = FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.RESET_PASSWORD_SUCCESS)),
        sections =
            listOf(
                listOf(
                    Block.Links(listOf(link(t(WordingKey.COMMON_SIGN_IN), FormAction.OpenSignIn)))
                )
            ),
    )

/**
 * A new password with the code emailed to the address, as `#resetPassword` draws the new password,
 * with the code before it; then the password updated.
 */
internal fun Screens.resetPasswordCode(
    page: ResetPasswordCodePage,
    alert: FormMessage?,
): ScreenContent {
    if (page.updated) {
        return passwordUpdated()
    }

    val submit = FormAction.ResetPasswordWithCode
    val code =
        field(
            FieldKey.CODE,
            FieldRole.ONE_TIME_CODE,
            t(WordingKey.FORM_RESET_CODE_LABEL),
            maxLength = CODE_LENGTH,
            submit = submit,
        )
    val (password, confirm) =
        newPasswordFields(
            page.errorField == ResetPasswordCodePage.ErrorField.PASSWORD,
            page.errorField == ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD,
            submit,
        )
    // Two passwords that did not match are both asked again, from the first, as the hosted reset
    // page focuses it.
    val focus =
        when (page.errorField) {
            ResetPasswordCodePage.ErrorField.PASSWORD,
            ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD -> FieldKey.PASSWORD
            else -> FieldKey.CODE
        }

    return ScreenContent(
        heading = t(WordingKey.RESET_PASSWORD_TITLE),
        subtitle = t(WordingKey.FORM_RESET_CODE_BODY, mapOf("email" to WordValue.of(page.email))),
        alert = alert,
        focus = FocusTarget.Field(focus),
        sections =
            listOf(
                listOf(
                    Block.CodeField(code),
                    Block.Field(password),
                    Block.Field(confirm),
                    Block.Button(button(t(WordingKey.RESET_PASSWORD_SUBMIT), submit)),
                ),
                listOf(
                    Block.Button(
                        button(
                            t(WordingKey.FORM_RESET_RESEND),
                            FormAction.ResendPasswordResetCode,
                            style = ButtonStyle.SECONDARY,
                            isMain = false,
                        )
                    )
                ),
                listOf(backToSignIn()),
            ),
    )
}

/**
 * A password reset link the app was opened with, as `#resetPassword`: the new password twice, then
 * the password updated, or why the link can no longer be used.
 */
internal fun Screens.resetPassword(page: ResetPasswordPage, alert: FormMessage?): ScreenContent =
    when (val outcome = page.outcome) {
        ResetPasswordPage.Outcome.Updated -> passwordUpdated()
        is ResetPasswordPage.Outcome.Refused -> {
            val (title, body) =
                when (outcome.refusal) {
                    LinkRefusal.INVALID ->
                        WordingKey.RESET_PASSWORD_REFUSED_INVALID_TITLE to
                            WordingKey.RESET_PASSWORD_REFUSED_INVALID_BODY
                    LinkRefusal.EXPIRED ->
                        WordingKey.RESET_PASSWORD_REFUSED_EXPIRED_TITLE to
                            WordingKey.RESET_PASSWORD_REFUSED_EXPIRED_BODY
                    LinkRefusal.USED ->
                        WordingKey.RESET_PASSWORD_REFUSED_USED_TITLE to
                            WordingKey.RESET_PASSWORD_REFUSED_USED_BODY
                    LinkRefusal.REPLACED ->
                        WordingKey.RESET_PASSWORD_REFUSED_REPLACED_TITLE to
                            WordingKey.RESET_PASSWORD_REFUSED_REPLACED_BODY
                }

            ScreenContent(
                heading = t(title),
                subtitle = t(body),
                mark = ScreenMark(refusalIcon(outcome.refusal), ScreenMark.Tone.QUIET),
                sections =
                    listOf(
                        listOf(
                            Block.Links(
                                listOf(
                                    link(
                                        t(WordingKey.RESET_PASSWORD_REQUEST_NEW_LINK),
                                        FormAction.ShowForgotPassword,
                                    )
                                )
                            )
                        )
                    ),
            )
        }
        null -> {
            val submit = FormAction.ResetPasswordWithLink
            val (password, confirm) =
                newPasswordFields(
                    page.errorField == PasswordField.PASSWORD,
                    page.errorField == PasswordField.CONFIRM_PASSWORD,
                    submit,
                )

            ScreenContent(
                heading = t(WordingKey.RESET_PASSWORD_TITLE),
                subtitle = t(WordingKey.RESET_PASSWORD_SUBTITLE),
                alert = alert,
                focus =
                    FocusTarget.Field(
                        if (page.errorField == PasswordField.CONFIRM_PASSWORD)
                            FieldKey.CONFIRM_PASSWORD
                        else FieldKey.PASSWORD
                    ),
                sections =
                    listOf(
                        listOf(
                            Block.Field(password),
                            Block.Field(confirm),
                            Block.Button(button(t(WordingKey.RESET_PASSWORD_SUBMIT), submit)),
                        ),
                        listOf(backToSignIn()),
                    ),
            )
        }
    }

/**
 * The new password, twice: "Choose a different password." beside the first after a breach, "Enter
 * the same password in both fields." beside the second after a mismatch, and the policy under the
 * second.
 */
internal fun Screens.newPasswordFields(
    passwordError: Boolean,
    confirmError: Boolean,
    submit: FormAction,
): Pair<FieldBlock, FieldBlock> =
    field(
        FieldKey.PASSWORD,
        FieldRole.NEW_PASSWORD,
        t(WordingKey.RESET_PASSWORD_PASSWORD_LABEL),
        error = if (passwordError) t(WordingKey.RESET_PASSWORD_CHOOSE_DIFFERENT) else null,
        submit = submit,
    ) to
        field(
            FieldKey.CONFIRM_PASSWORD,
            FieldRole.NEW_PASSWORD,
            t(WordingKey.RESET_PASSWORD_CONFIRM_LABEL),
            note = t(WordingKey.RESET_PASSWORD_POLICY_HINT, policy()),
            error = if (confirmError) t(WordingKey.RESET_PASSWORD_ENTER_SAME_TWICE) else null,
            submit = submit,
        )

/**
 * "Finish your profile", as `#finishProfile`: every factor has cleared and the person owes answers
 * to required sign-up fields. It asks only those, drawn as sign-up draws them, with one way on
 * (Continue) and one way out (Sign out), which leaves the held sign-in to lapse.
 */
internal fun Screens.finishProfile(page: FinishProfilePage, alert: FormMessage?): ScreenContent {
    val hold = page.hold
    val asked =
        askFields(
            hold.fields,
            page.problems,
            t(WordingKey.REGISTER_FIRST_NAME_LABEL),
            t(WordingKey.REGISTER_LAST_NAME_LABEL),
            email = null,
            password = null,
            submit = FormAction.CompleteProfile,
        )
    val answers =
        listOfNotNull<Block>(asked.summary?.let { Block.ErrorSummary(it) }) +
            asked.blocks +
            Block.Button(button(t(WordingKey.ACCEPT_INVITE_CONTINUE), FormAction.CompleteProfile))
    // Who is signed in, with the way out, stands apart from the answers, as its own part.
    val who =
        Block.WhoLine(
            WhoLineBlock(
                t(
                    WordingKey.PROFILE_SIGNED_IN_AS,
                    mapOf("email" to WordValue.of(hold.identity.email)),
                ),
                FormIcon.USER,
                ok = false,
                link = link(t(WordingKey.ACCEPT_INVITE_SIGN_OUT), FormAction.SignOutOfProfile),
            )
        )

    return ScreenContent(
        heading = t(WordingKey.PROFILE_TITLE),
        subtitle =
            t(
                if (hold.fields.size == 1) WordingKey.PROFILE_SUBTITLE_ONE
                else WordingKey.PROFILE_SUBTITLE_MANY,
                mapOf("app" to WordValue.of(config.productDisplayName)),
            ),
        alert = if (asked.stray) genericError() else alert,
        progress = profileProgress(page.verify),
        focus = asked.focus,
        sections = listOf(answers, listOf(who)),
    )
}

/**
 * The steps this sign-in showed, as `#profileProgress` names them: signing in, a second factor
 * where one was asked, and this screen, the last.
 */
internal fun Screens.profileProgress(verify: Boolean): StepProgress {
    val titles =
        listOf(t(WordingKey.COMMON_SIGN_IN)) +
            (if (verify) listOf(t(WordingKey.MFA_ENROLL_VERIFY_STEP)) else emptyList()) +
            t(WordingKey.PROFILE_STEP_LABEL)

    return StepProgress(
        steps =
            titles.mapIndexed { index, title ->
                val done = index < titles.size - 1

                StepProgress.Step(
                    title,
                    if (done) StepProgress.Step.Status.DONE else StepProgress.Step.Status.CURRENT,
                    if (done) t(WordingKey.STEPS_DONE, mapOf("step" to WordValue.of(title)))
                    else title,
                )
            },
        count =
            t(
                WordingKey.STEPS_COUNT,
                mapOf("n" to WordValue.of(titles.size), "total" to WordValue.of(titles.size)),
            ),
        accessibilityLabel = t(WordingKey.STEPS_PROGRESS),
    )
}

/** The way back to signing in, with the back arrow. */
internal fun Screens.backToSignIn(): Block =
    Block.Links(listOf(link(t(WordingKey.COMMON_BACK), FormAction.OpenSignIn, back = true)))

/** The sentence for a refusal the form cannot place beside a field. */
internal fun Screens.genericError(): FormMessage =
    FormMessage(FormMessage.Tone.ERROR, t(WordingKey.COMMON_GENERIC_ERROR))

/** The password policy's bounds, as its hint names them. */
internal fun Screens.policy(): WordVars =
    mapOf(
        "min" to WordValue.of(config.passwordPolicy.minLength),
        "max" to WordValue.of(config.passwordPolicy.maxLength),
    )

/** How many digits an emailed code holds. */
internal const val CODE_LENGTH: Int = 6
