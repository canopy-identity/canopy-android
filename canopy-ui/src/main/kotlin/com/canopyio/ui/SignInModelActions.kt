package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.InvitationInfo
import com.canopyio.SignupAnswer
import com.canopyio.SignupField

// Signing up, verifying an address, resetting a password, finishing a profile and accepting an
// invitation: the actions of the screens beyond signing in. Each checks the inputs its screen
// draws before anything is sent, and runs as the one request out.

private fun nonEmpty(value: String): String? = value.trim().ifEmpty { null }

private fun List<SignupField>.asks(key: String): Boolean = any { it.key == key }

/**
 * Signs up with what the sign-up screen holds: each name and answer the Environment's list asks
 * for, and nothing it does not, since the API refuses it.
 */
internal suspend fun SignInModel.submitSignUp() {
    val page = (state?.page as? SignInPage.Register)?.page ?: return
    val list = config?.signupFields ?: return

    if (page.unavailable) {
        return
    }

    val typed = fields
    val answers = signupAnswers(list, typed.profile)

    if (!inputsPass(FormAction.SubmitSignUp)) {
        return
    }

    act(FormAction.SubmitSignUp) {
        val flow = flow ?: return@act

        try {
            val step =
                calls.signUp(
                    typed.email,
                    typed.password,
                    if (list.asks("first_name")) nonEmpty(typed.firstName) else null,
                    if (list.asks("last_name")) nonEmpty(typed.lastName) else null,
                    answers.ifEmpty { null },
                    captcha(signUp = true),
                    language,
                )

            afterStep(step, typed.email, fromSignUp = true)?.let { apply(it) }
        } catch (error: CanopyError) {
            val problems = error.signupFieldProblems

            go(
                if (problems.isEmpty())
                    SignInState(SignInPage.Register(RegisterPage()), flow.refusal(error))
                else SignInState(SignInPage.Register(RegisterPage(problems = problems)))
            )
        }
    }
}

/** Verifies the address with the emailed code typed, then back to signing in with it filled in. */
internal suspend fun SignInModel.verifyEmailCode() {
    val page = (state?.page as? SignInPage.VerifyFirst)?.page ?: return
    val code = fields.code

    if (!inputsPass(FormAction.VerifyEmailCode)) {
        return
    }

    act(FormAction.VerifyEmailCode) {
        val flow = flow ?: return@act
        val words = flow.words

        try {
            calls.verifyEmailCode(page.email, code)
            fields = fields.copy(email = page.email)
            go(
                SignInState(
                    SignInPage.Login(LoginPage(flow.openingView())),
                    FormMessage(
                        FormMessage.Tone.SUCCESS,
                        words.get(WordingKey.VERIFY_EMAIL_SUCCESS),
                    ),
                )
            )
        } catch (error: CanopyError) {
            val invalid = error.code == "auth.verification_code_invalid"

            go(
                SignInState(
                    SignInPage.VerifyFirst(page),
                    if (invalid)
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            words.get(WordingKey.FORM_VERIFY_CODE_INVALID),
                        )
                    else flow.refusal(error),
                )
            )
        }
    }
}

/** Emails the address a new verification code. */
internal suspend fun SignInModel.resendVerificationCode() {
    val page = (state?.page as? SignInPage.VerifyFirst)?.page ?: return

    act(FormAction.ResendVerificationCode) {
        val flow = flow ?: return@act
        val words = flow.words

        try {
            calls.resendVerificationEmail(page.email, language)

            val sent =
                words.get(
                    if (flow.config.authLinksBaseUrl != null)
                        WordingKey.FORM_VERIFY_CODE_AND_LINK_RESENT
                    else WordingKey.FORM_VERIFY_CODE_RESENT,
                    mapOf("email" to WordValue.of(page.email)),
                )

            go(
                SignInState(
                    SignInPage.VerifyFirst(page),
                    FormMessage(
                        FormMessage.Tone.SUCCESS,
                        "$sent ${words.get(WordingKey.DELIVERY_TIP)}",
                    ),
                )
            )
        } catch (error: CanopyError) {
            go(SignInState(SignInPage.VerifyFirst(page), flow.refusal(error)))
        }
    }
}

/** Verifies the address with the link the app was opened with. */
internal suspend fun SignInModel.verifyEmailLink() {
    val page = (state?.page as? SignInPage.VerifyEmail)?.page ?: return

    if (page.outcome != null) {
        return
    }

    act(FormAction.VerifyEmailLink) {
        val flow = flow ?: return@act

        try {
            calls.verifyEmail(page.token)
            go(
                SignInState(
                    SignInPage.VerifyEmail(page.copy(outcome = VerifyEmailPage.Outcome.VERIFIED))
                )
            )
        } catch (error: CanopyError) {
            val refusal = SignInFlow.VERIFY_REFUSALS[error.code]

            if (error.code == "auth.email_already_verified" || refusal != null) {
                go(
                    SignInState(
                        SignInPage.VerifyEmail(
                            page.copy(outcome = refusal ?: VerifyEmailPage.Outcome.ALREADY)
                        )
                    )
                )
            } else {
                go(SignInState(SignInPage.VerifyEmail(page), flow.refusal(error)))
            }
        }
    }
}

/** Emails a new verification link in place of the expired or replaced one. */
internal suspend fun SignInModel.resendVerificationLink() {
    val page = (state?.page as? SignInPage.VerifyEmail)?.page ?: return

    if (
        page.outcome != VerifyEmailPage.Outcome.EXPIRED &&
            page.outcome != VerifyEmailPage.Outcome.REPLACED
    ) {
        return
    }

    act(FormAction.ResendVerificationLink) {
        calls.resendVerificationLink(page.token, language)
        go(SignInState(SignInPage.VerifyEmail(page.copy(outcome = VerifyEmailPage.Outcome.RESENT))))
    }
}

/** Asks for a password reset code for the address typed. */
internal suspend fun SignInModel.requestPasswordReset() {
    if (state?.page != SignInPage.ForgotPassword) {
        return
    }

    val address = fields.email

    if (!inputsPass(FormAction.RequestPasswordReset)) {
        return
    }

    act(FormAction.RequestPasswordReset) {
        val flow = flow ?: return@act

        try {
            calls.requestPasswordResetCode(address, language)
            go(SignInState(SignInPage.ResetPasswordCode(ResetPasswordCodePage(address))))
        } catch (error: CanopyError) {
            go(SignInState(SignInPage.ForgotPassword, flow.refusal(error)))
        }
    }
}

/**
 * Emails a new password reset code to the address the last one went to. The code typed goes with
 * the passwords, as the web form's code fields start empty after every answer: the new code
 * replaces the one typed.
 */
internal suspend fun SignInModel.resendPasswordResetCode() {
    val page = (state?.page as? SignInPage.ResetPasswordCode)?.page ?: return

    if (page.updated) {
        return
    }

    act(FormAction.ResendPasswordResetCode) {
        val flow = flow ?: return@act
        val words = flow.words

        try {
            calls.requestPasswordResetCode(page.email, language)

            val sent =
                words.get(
                    WordingKey.FORM_RESET_CODE_RESENT,
                    mapOf("email" to WordValue.of(page.email)),
                )

            go(
                SignInState(
                    SignInPage.ResetPasswordCode(ResetPasswordCodePage(page.email)),
                    FormMessage(
                        FormMessage.Tone.SUCCESS,
                        "$sent ${words.get(WordingKey.DELIVERY_TIP)}",
                    ),
                )
            )
        } catch (error: CanopyError) {
            go(
                SignInState(
                    SignInPage.ResetPasswordCode(ResetPasswordCodePage(page.email)),
                    flow.refusal(error),
                )
            )
        }
    }
}

/** Sets the new password typed twice, with the emailed code typed. */
internal suspend fun SignInModel.resetPasswordWithCode() {
    val page = (state?.page as? SignInPage.ResetPasswordCode)?.page ?: return
    val words = words ?: return

    if (page.updated || busy) {
        return
    }

    val typed = fields

    if (!inputsPass(FormAction.ResetPasswordWithCode)) {
        return
    }

    if (typed.password != typed.confirmPassword) {
        go(
            SignInState(
                SignInPage.ResetPasswordCode(
                    ResetPasswordCodePage(
                        page.email,
                        errorField = ResetPasswordCodePage.ErrorField.CONFIRM_PASSWORD,
                    )
                ),
                FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.RESET_PASSWORD_MISMATCH)),
            )
        )
        // Checked here, with nothing sent: only the two passwords are asked again.
        fields = fields.forgetPasswords()

        return
    }

    // The code stands through every refusal but the one about the code.
    var codeStands = false

    act(FormAction.ResetPasswordWithCode, keepsCode = { codeStands }) {
        val flow = flow ?: return@act

        try {
            calls.resetPasswordWithCode(page.email, typed.code, typed.password)
            go(
                SignInState(
                    SignInPage.ResetPasswordCode(ResetPasswordCodePage(page.email, updated = true))
                )
            )
        } catch (error: CanopyError) {
            var next = ResetPasswordCodePage(page.email)
            var alert = flow.refusal(error)

            if (error.code == "auth.reset_code_invalid") {
                next = next.copy(errorField = ResetPasswordCodePage.ErrorField.CODE)
                alert =
                    FormMessage(
                        FormMessage.Tone.ERROR,
                        words.get(WordingKey.FORM_RESET_CODE_INVALID),
                    )
            } else {
                codeStands = true

                if (error.code == "auth.password_breached") {
                    next = next.copy(errorField = ResetPasswordCodePage.ErrorField.PASSWORD)
                }
            }

            go(SignInState(SignInPage.ResetPasswordCode(next), alert))
        }
    }
}

/** Sets the new password typed twice, with the reset link the app was opened with. */
internal suspend fun SignInModel.resetPasswordWithLink() {
    val page = (state?.page as? SignInPage.ResetPassword)?.page ?: return
    val words = words ?: return

    if (page.outcome != null || busy) {
        return
    }

    val typed = fields

    if (!inputsPass(FormAction.ResetPasswordWithLink)) {
        return
    }

    if (typed.password != typed.confirmPassword) {
        go(
            SignInState(
                SignInPage.ResetPassword(
                    ResetPasswordPage(page.token, errorField = PasswordField.CONFIRM_PASSWORD)
                ),
                FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.RESET_PASSWORD_MISMATCH)),
            )
        )
        fields = fields.forgetPasswords()

        return
    }

    act(FormAction.ResetPasswordWithLink) {
        val flow = flow ?: return@act

        try {
            calls.resetPassword(page.token, typed.password)
            go(
                SignInState(
                    SignInPage.ResetPassword(
                        ResetPasswordPage(page.token, ResetPasswordPage.Outcome.Updated)
                    )
                )
            )
        } catch (error: CanopyError) {
            val refusal = SignInFlow.RESET_REFUSALS[error.code]

            if (refusal != null) {
                go(
                    SignInState(
                        SignInPage.ResetPassword(
                            ResetPasswordPage(
                                page.token,
                                ResetPasswordPage.Outcome.Refused(refusal),
                            )
                        )
                    )
                )
            } else {
                go(
                    SignInState(
                        SignInPage.ResetPassword(
                            ResetPasswordPage(
                                page.token,
                                errorField =
                                    if (error.code == "auth.password_breached")
                                        PasswordField.PASSWORD
                                    else null,
                            )
                        ),
                        flow.refusal(error),
                    )
                )
            }
        }
    }
}

/** Answers the sign-up fields the held sign-in still owes. */
internal suspend fun SignInModel.completeProfile() {
    val page = (state?.page as? SignInPage.FinishProfile)?.page ?: return
    val hold = page.hold
    val typed = fields
    val answers = signupAnswers(hold.fields, typed.profile)

    if (!inputsPass(FormAction.CompleteProfile)) {
        return
    }

    act(FormAction.CompleteProfile) {
        val flow = flow ?: return@act
        val words = flow.words

        try {
            val step =
                calls.completeProfile(
                    hold.completionToken,
                    if (hold.fields.asks("first_name")) nonEmpty(typed.firstName) else null,
                    if (hold.fields.asks("last_name")) nonEmpty(typed.lastName) else null,
                    answers.ifEmpty { null },
                )

            afterStep(step, hold.identity.email)?.let { apply(it) }
        } catch (error: CanopyError) {
            val problems = error.signupFieldProblems

            if (problems.isNotEmpty()) {
                go(
                    SignInState(SignInPage.FinishProfile(page.copy(problems = problems))),
                    redrawn = false,
                )

                return@act
            }

            // The hold expired, was used, or its person can no longer sign in: signing in again
            // is the way on.
            if (
                error.code == "auth.profile_completion_invalid" ||
                    error.code == "auth.account_deactivated"
            ) {
                val alert =
                    if (error.code == "auth.account_deactivated") flow.refusal(error)
                    else
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            words.get(WordingKey.MFA_CHALLENGE_EXPIRED),
                        )

                go(flow.opening(CanopySignInStart.SignIn).copy(alert = alert))
                fields = fields.copy(email = hold.identity.email)

                return@act
            }

            go(
                SignInState(
                    SignInPage.FinishProfile(page.copy(problems = emptyList())),
                    if (error.code == "version_mismatch")
                        FormMessage(FormMessage.Tone.ERROR, words.get(WordingKey.PROFILE_CHANGED))
                    else flow.refusal(error),
                ),
                redrawn = false,
            )
        }
    }
}

/** Leaves the held sign-in to lapse and signs in again, with the address filled in. */
internal fun SignInModel.signOutOfProfile() {
    val page = (state?.page as? SignInPage.FinishProfile)?.page ?: return
    val flow = flow ?: return

    if (busy) {
        return
    }

    go(flow.opening(CanopySignInStart.SignIn))
    fields = fields.copy(email = page.hold.identity.email)
}

/**
 * Accepts the invitation with what its screen holds: nothing while signed in here as the invited
 * address, the person's own password, or a new person's names, answers and new password typed
 * twice, which are compared before anything is sent.
 */
internal suspend fun SignInModel.acceptInvitation() {
    val page = (state?.page as? SignInPage.AcceptInvite)?.page ?: return
    val invite = page.invite ?: return
    val words = words ?: return

    if (page.refusal != null || page.accepted != null) {
        return
    }

    val typed = fields
    var password: String? = null
    var firstName: String? = null
    var lastName: String? = null
    var profile: Map<String, SignupAnswer>? = null

    when (invite.intent) {
        InvitationInfo.Intent.GRANT,
        InvitationInfo.Intent.ADD_TO_APP -> {
            val invitee = if (page.preferPassword) null else invite.signedInAsInvitee

            if (invitee != true) {
                // Signed in as someone else, or with no password to give: the screen has no Accept.
                if (
                    invitee != null ||
                        InvitationInfo.ProofMethod.PASSWORD !in invite.proofMethods ||
                        !inputsPass(FormAction.AcceptInvitation)
                ) {
                    return
                }

                password = typed.password
            }
        }
        else -> {
            val list =
                if (invite.intent == InvitationInfo.Intent.ACTIVATE) invite.signupFields.orEmpty()
                else emptyList()

            if (!inputsPass(FormAction.AcceptInvitation)) {
                return
            }

            if (typed.password != typed.confirmPassword) {
                go(
                    SignInState(
                        SignInPage.AcceptInvite(
                            page.copy(errorField = PasswordField.CONFIRM_PASSWORD)
                        ),
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            words.get(WordingKey.ACCEPT_INVITE_MISMATCH),
                        ),
                    ),
                    redrawn = false,
                )
                fields = fields.forgetSecrets()

                return
            }

            password = typed.password
            firstName = if (list.asks("first_name")) typed.firstName else null
            lastName = if (list.asks("last_name")) typed.lastName else null
            profile =
                if (list.any { it.type != SignupField.Type.BUILT_IN })
                    signupAnswers(list, typed.profile)
                else null
        }
    }

    val sent = password

    act(FormAction.AcceptInvitation) {
        val flow = flow ?: return@act

        try {
            val accepted =
                calls.acceptInvitation(page.token, firstName, lastName, profile, sent, language)

            go(
                SignInState(
                    SignInPage.AcceptInvite(
                        AcceptInvitePage(page.token, invite, accepted = accepted)
                    )
                )
            )
        } catch (error: CanopyError) {
            val code = error.code
            val refusal = SignInFlow.INVITE_REFUSALS[code]

            if (refusal != null) {
                go(SignInModel.invitationRefused(page.token, invite, refusal, error))

                return@act
            }

            val problems = error.signupFieldProblems

            // A password that came in was the person choosing it: the password form stays in
            // front of them. Refused fields say so beside each.
            go(
                SignInState(
                    SignInPage.AcceptInvite(
                        AcceptInvitePage(
                            page.token,
                            invite,
                            readAs = page.readAs,
                            preferPassword = sent != null,
                            errorField =
                                if (code in SignInFlow.INVITE_PASSWORD_REFUSALS)
                                    PasswordField.PASSWORD
                                else null,
                            problems = problems,
                        )
                    ),
                    if (problems.isEmpty()) flow.refusal(error) else null,
                ),
                redrawn = false,
            )
        }
    }
}

/** "Use my password instead": the password form, despite the session held. */
internal fun SignInModel.useInvitePassword() {
    val page = (state?.page as? SignInPage.AcceptInvite)?.page ?: return

    if (busy || page.invite == null) {
        return
    }

    go(SignInState(SignInPage.AcceptInvite(page.copy(preferPassword = true))))
}

/**
 * Ends the session of someone other than the invited person, and reads the invitation again with
 * nobody signed in, as reopening the hosted page does.
 */
internal suspend fun SignInModel.signOutForInvitation() {
    val page = (state?.page as? SignInPage.AcceptInvite)?.page ?: return

    if (page.invite == null) {
        return
    }

    act(FormAction.SignOutForInvitation) {
        calls.signOut()
        go(readInvitation(page.token))
    }
}

/** Signing in, with the invited address filled in: accepting opens no session. */
internal fun SignInModel.signInFromInvitation() {
    val page = (state?.page as? SignInPage.AcceptInvite)?.page ?: return
    val flow = flow ?: return

    if (busy) {
        return
    }

    go(flow.opening(CanopySignInStart.SignIn))
    page.invite?.let { fields = fields.copy(email = it.email) }
}
