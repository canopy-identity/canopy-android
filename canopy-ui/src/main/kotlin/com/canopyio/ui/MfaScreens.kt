package com.canopyio.ui

import com.canopyio.MfaEnrollmentTotp

/**
 * The second factor, as `#mfaChallenge`: the panel of the factor chosen, and a row for each factor
 * offered to choose another. A locked or expired challenge leaves only the way back.
 */
internal fun Screens.mfaChallenge(page: MfaChallengePage, alert: FormMessage?): ScreenContent {
    val back = backToSignIn()

    // A challenge that offers only a security key, on a device that cannot use one, leaves
    // nothing to answer with: the way back, and why.
    if (page.ended || page.factors.isEmpty()) {
        return ScreenContent(
            heading = t(WordingKey.MFA_CHALLENGE_TITLE),
            subtitle = t(WordingKey.MFA_CHALLENGE_SUBTITLE),
            alert =
                if (page.ended) alert
                else
                    FormMessage(
                        FormMessage.Tone.ERROR,
                        t(WordingKey.MFA_ENROLL_WEBAUTHN_UNSUPPORTED_DEVICE),
                    ),
            sections = listOf(listOf(back)),
        )
    }

    val (panel, focus) = challengePanel(page)
    val rows =
        page.factors.map { factor ->
            MethodRow(
                title = t(factorTitle(factor)),
                detail = t(factorDetail(factor)),
                icon = factorIcon(factor),
                selected = factor == page.active,
                action = FormAction.ChooseFactor(factor),
            )
        }
    val choice =
        if (rows.size < 2) emptyList()
        else listOf(Block.MethodRows(MethodRowsBlock(rows, t(WordingKey.MFA_CHALLENGE_TABS_LABEL))))

    return ScreenContent(
        heading = t(WordingKey.MFA_CHALLENGE_TITLE),
        subtitle = t(WordingKey.MFA_CHALLENGE_SUBTITLE),
        alert = alert,
        focus = focus,
        sections = listOf(panel + choice),
    )
}

/** The chosen factor's panel, and what takes focus in it. */
private fun Screens.challengePanel(page: MfaChallengePage): kotlin.Pair<List<Block>, FocusTarget> {
    val checkCode = if (page.fieldError) t(WordingKey.MFA_CHALLENGE_CHECK_CODE) else null
    val verify = Block.Button(button(t(WordingKey.MFA_CHALLENGE_VERIFY), FormAction.VerifyMfaCode))

    return when (page.active) {
        MfaFactor.TOTP,
        MfaFactor.RECOVERY_CODE -> {
            val totp = page.active == MfaFactor.TOTP
            val code =
                field(
                    FieldKey.CODE,
                    if (totp) FieldRole.ONE_TIME_CODE else FieldRole.RECOVERY_CODE,
                    label =
                        t(
                            if (totp) WordingKey.MFA_CHALLENGE_TOTP_LABEL
                            else WordingKey.MFA_CHALLENGE_RECOVERY_LABEL
                        ),
                    hint =
                        t(
                            if (totp) WordingKey.MFA_CHALLENGE_TOTP_HINT
                            else WordingKey.MFA_CHALLENGE_RECOVERY_HINT
                        ),
                    error = checkCode,
                    maxLength = if (totp) TOTP_LENGTH else RECOVERY_CODE_LENGTH,
                    submit = FormAction.VerifyMfaCode,
                )

            (listOf(Block.CodeField(code)) + remember() + verify) to
                FocusTarget.Field(FieldKey.CODE)
        }
        MfaFactor.EMAIL_OTP -> {
            if (!page.emailOtpSent) {
                return listOf(
                    Block.Paragraph(t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SEND_HINT)),
                    Block.Button(
                        button(
                            t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SEND),
                            FormAction.SendMfaEmailCode,
                        )
                    ),
                ) to FocusTarget.Button(FormAction.SendMfaEmailCode)
            }

            val code =
                field(
                    FieldKey.CODE,
                    FieldRole.ONE_TIME_CODE,
                    label = t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_LABEL),
                    hint = t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_SENT_HINT),
                    error = checkCode,
                    maxLength = EMAIL_CODE_LENGTH,
                    submit = FormAction.VerifyMfaCode,
                )
            val resend =
                Block.Button(
                    button(
                        t(WordingKey.MFA_CHALLENGE_EMAIL_OTP_RESEND),
                        FormAction.ResendMfaEmailCode,
                        style = ButtonStyle.SECONDARY,
                        isMain = false,
                    )
                )

            (listOf(Block.CodeField(code)) + remember() + verify + resend) to
                FocusTarget.Field(FieldKey.CODE)
        }
        MfaFactor.WEBAUTHN -> {
            val failed =
                if (page.webauthnFailed)
                    listOf(
                        Block.Notice(
                            FormMessage(
                                FormMessage.Tone.ERROR,
                                t(WordingKey.MFA_CHALLENGE_WEBAUTHN_ERROR),
                            )
                        )
                    )
                else emptyList()

            (listOf(Block.Paragraph(t(WordingKey.MFA_CHALLENGE_WEBAUTHN_HINT))) +
                failed +
                remember() +
                Block.Button(
                    button(
                        t(WordingKey.MFA_CHALLENGE_WEBAUTHN_CTA),
                        FormAction.VerifyMfaWebAuthn,
                    )
                )) to FocusTarget.Button(FormAction.VerifyMfaWebAuthn)
        }
    }
}

/** "Remember this device", where the Environment trusts a device for some days. */
private fun Screens.remember(): List<Block> {
    val days = config.mfaTrustedDeviceDays

    if (days <= 0) {
        return emptyList()
    }

    val label =
        t(WordingKey.MFA_CHALLENGE_REMEMBER_DEVICE_LABEL, mapOf("days" to WordValue.of(days)))

    return listOf(Block.SignupField(checkbox(FieldKey.REMEMBER_DEVICE, label, required = false)))
}

/**
 * A box to tick, as the sign-up fields draw one: changed by tapping, disabled while a request is
 * out, and never checked by the form's own checks (it submits nothing).
 */
internal fun Describing.checkbox(
    key: FieldKey,
    label: String,
    required: Boolean,
    error: String? = null,
): SignupFieldBlock =
    SignupFieldBlock(
        key = key,
        role = FieldRole.CHECK,
        control = SignupFieldBlock.Control.Checkbox,
        label = label,
        error = error,
        required = required,
        disabled = activity != null,
        accessibilityLabel = label,
        accessibilityHint = Screens.described(error),
    )

internal fun factorIcon(factor: MfaFactor): FormIcon =
    when (factor) {
        MfaFactor.WEBAUTHN -> FormIcon.KEY
        MfaFactor.TOTP -> FormIcon.PHONE
        MfaFactor.EMAIL_OTP -> FormIcon.MAIL
        MfaFactor.RECOVERY_CODE -> FormIcon.LOCK
    }

private fun factorTitle(factor: MfaFactor): WordingKey =
    when (factor) {
        MfaFactor.WEBAUTHN -> WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_TITLE
        MfaFactor.TOTP -> WordingKey.MFA_CHALLENGE_METHODS_TOTP_TITLE
        MfaFactor.EMAIL_OTP -> WordingKey.MFA_CHALLENGE_METHODS_EMAIL_OTP_TITLE
        MfaFactor.RECOVERY_CODE -> WordingKey.MFA_CHALLENGE_METHODS_RECOVERY_CODE_TITLE
    }

private fun factorDetail(factor: MfaFactor): WordingKey =
    when (factor) {
        MfaFactor.WEBAUTHN -> WordingKey.MFA_CHALLENGE_METHODS_WEBAUTHN_DETAIL
        MfaFactor.TOTP -> WordingKey.MFA_CHALLENGE_METHODS_TOTP_DETAIL
        MfaFactor.EMAIL_OTP -> WordingKey.MFA_CHALLENGE_METHODS_EMAIL_OTP_DETAIL
        MfaFactor.RECOVERY_CODE -> WordingKey.MFA_CHALLENGE_METHODS_RECOVERY_CODE_DETAIL
    }

/**
 * Setting up the second factor the Environment requires, as `#mfaEnroll`, in the phone's words: the
 * authenticator app on this device is opened with its link, or given the key to copy, rather than
 * shown a QR code to scan; or a security key or passkey is added. An expired setup leaves only the
 * way back.
 */
internal fun Screens.mfaEnroll(page: MfaEnrollPage, alert: FormMessage?): ScreenContent {
    if (page.expired) {
        return ScreenContent(
            heading = t(WordingKey.MFA_ENROLL_TITLE),
            subtitle = t(WordingKey.MFA_ENROLL_SUBTITLE),
            alert = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_ENROLL_EXPIRED)),
            sections = listOf(listOf(backToSignIn())),
        )
    }

    val totp = if (page.factors.contains(MfaEnrollmentFactor.TOTP)) page.totp else null
    val keyOffered = page.factors.contains(MfaEnrollmentFactor.WEBAUTHN)
    val keyUsable = keyOffered && flow.platform.webAuthn
    val blocks = mutableListOf<Block>()
    var focus: FocusTarget? = null

    if (totp != null && (page.active == MfaEnrollmentFactor.TOTP || !keyUsable)) {
        blocks += authenticatorSteps(totp, page)
        focus = FocusTarget.Field(FieldKey.CODE)
    }

    if (keyOffered && !keyUsable && totp == null) {
        blocks +=
            Block.Notice(
                FormMessage(
                    FormMessage.Tone.ERROR,
                    t(WordingKey.MFA_ENROLL_WEBAUTHN_UNSUPPORTED_DEVICE),
                )
            )
    }

    if (keyUsable && (totp == null || page.active == MfaEnrollmentFactor.WEBAUTHN)) {
        blocks += securityKeyPanel(page)
        focus = FocusTarget.Button(FormAction.EnrollWebAuthn)
    }

    if (totp != null && keyUsable) {
        blocks +=
            Block.MethodRows(
                MethodRowsBlock(
                    listOf(
                        MethodRow(
                            t(WordingKey.MFA_ENROLL_METHODS_TOTP_TITLE),
                            t(WordingKey.MFA_ENROLL_METHODS_TOTP_OPEN_DETAIL),
                            FormIcon.PHONE,
                            page.active == MfaEnrollmentFactor.TOTP,
                            FormAction.ChooseEnrollFactor(MfaEnrollmentFactor.TOTP),
                        ),
                        MethodRow(
                            t(WordingKey.MFA_ENROLL_METHODS_WEBAUTHN_TITLE),
                            t(WordingKey.MFA_ENROLL_METHODS_WEBAUTHN_DETAIL),
                            FormIcon.KEY,
                            page.active == MfaEnrollmentFactor.WEBAUTHN,
                            FormAction.ChooseEnrollFactor(MfaEnrollmentFactor.WEBAUTHN),
                        ),
                    ),
                    t(WordingKey.MFA_ENROLL_TABS_LABEL),
                )
            )
    }

    return ScreenContent(
        heading = t(WordingKey.MFA_ENROLL_TITLE),
        subtitle = t(WordingKey.MFA_ENROLL_SUBTITLE),
        alert = alert,
        focus = focus,
        sections = listOf(blocks),
    )
}

/**
 * The authenticator app's steps: add the account to the app on this device by its link or by the
 * key, then name the factor and type the first code it shows.
 */
private fun Screens.authenticatorSteps(totp: MfaEnrollmentTotp, page: MfaEnrollPage): List<Block> {
    val adding =
        mutableListOf<Block>(
            Block.Step(1, t(WordingKey.MFA_ENROLL_OPEN_STEP)),
            Block.Paragraph(t(WordingKey.MFA_ENROLL_OPEN_BODY)),
        )

    if (totp.otpauthUri.isNotEmpty()) {
        adding +=
            Block.Button(
                button(
                    t(WordingKey.MFA_ENROLL_OPEN_APP),
                    FormAction.OpenAuthenticator(totp.otpauthUri),
                    style = ButtonStyle.SECONDARY,
                    isMain = false,
                )
            )
    }

    if (page.appNotOpened) {
        adding +=
            Block.Notice(FormMessage(FormMessage.Tone.WARNING, t(WordingKey.MFA_ENROLL_NO_APP)))
    }

    // The key with the line that names it, as one block: the line is a label, the box under it.
    if (totp.manualEntryKey.isNotEmpty()) {
        adding +=
            Block.CopyBox(
                CopyBoxBlock(
                    totp.manualEntryKey,
                    t(WordingKey.SHELL_COPY),
                    t(WordingKey.SHELL_COPIED),
                    t(WordingKey.MFA_ENROLL_MANUAL_KEY),
                )
            )
    }

    val verifying =
        listOf(
            Block.Step(2, t(WordingKey.MFA_ENROLL_VERIFY_STEP)),
            Block.Field(
                field(
                    FieldKey.FACTOR_LABEL,
                    FieldRole.TEXT,
                    t(WordingKey.MFA_ENROLL_NAME_LABEL),
                    maxLength = FACTOR_LABEL_LENGTH,
                    submit = FormAction.EnrollTotp,
                )
            ),
            Block.CodeField(
                field(
                    FieldKey.CODE,
                    FieldRole.ONE_TIME_CODE,
                    t(WordingKey.MFA_ENROLL_CODE_LABEL),
                    maxLength = TOTP_LENGTH,
                    submit = FormAction.EnrollTotp,
                )
            ),
            Block.Button(
                button(t(WordingKey.MFA_ENROLL_VERIFY_AND_CONTINUE), FormAction.EnrollTotp)
            ),
        )

    return listOf(
        Block.Group(GroupBlock(adding, ruled = false)),
        Block.Group(GroupBlock(verifying, ruled = true)),
    )
}

/** Adding a security key or passkey: Credential Manager asks the person to confirm. */
private fun Screens.securityKeyPanel(page: MfaEnrollPage): List<Block> {
    val blocks =
        mutableListOf<Block>(Block.Paragraph(t(WordingKey.MFA_ENROLL_WEBAUTHN_BODY_DEVICE)))

    if (config.passkeyLoginEnabled) {
        blocks += Block.Paragraph(t(WordingKey.MFA_ENROLL_WEBAUTHN_SIGNS_IN))
    }

    blocks +=
        Block.Field(
            field(
                FieldKey.FACTOR_LABEL,
                FieldRole.TEXT,
                t(WordingKey.MFA_ENROLL_NAME_LABEL),
                maxLength = FACTOR_LABEL_LENGTH,
            )
        )

    if (page.webauthnFailed) {
        blocks +=
            Block.Notice(
                FormMessage(FormMessage.Tone.ERROR, t(WordingKey.MFA_ENROLL_WEBAUTHN_ERROR))
            )
    }

    blocks += Block.Button(button(t(WordingKey.MFA_ENROLL_WEBAUTHN_CTA), FormAction.EnrollWebAuthn))

    return blocks
}

/**
 * The recovery codes of a factor just set up, shown once, as `#recoveryCodes`: the warning, the
 * codes, Copy and "Save or share" side by side, and the box that says they were saved, which is
 * checked when Continue is pressed rather than by the form's own checks.
 */
internal fun Screens.recoveryCodes(
    page: MfaEnrollmentCodesPage,
    alert: FormMessage?,
): ScreenContent {
    val codes = recoveryCodesOf(page.next)
    val text = codes.joinToString("\n")
    val error = if (page.ackError) t(WordingKey.RECOVERY_CODES_ACKNOWLEDGE_REQUIRED) else null
    val copy =
        button(
                t(WordingKey.SHELL_COPY),
                FormAction.Copy(text),
                style = ButtonStyle.SECONDARY,
                isMain = false,
                icon = FormIcon.COPY,
            )
            .copy(doneLabel = t(WordingKey.SHELL_COPIED))
    val share =
        button(
            t(WordingKey.RECOVERY_CODES_SHARE),
            FormAction.Share(text),
            style = ButtonStyle.SECONDARY,
            isMain = false,
            icon = FormIcon.SHARE,
        )

    return ScreenContent(
        heading = t(WordingKey.RECOVERY_CODES_TITLE),
        subtitle = t(WordingKey.RECOVERY_CODES_SUBTITLE),
        alert = alert,
        focus = if (page.ackError) FocusTarget.Field(FieldKey.ACKNOWLEDGEMENT) else null,
        sections =
            listOf(
                listOf(
                    Block.Notice(
                        FormMessage(FormMessage.Tone.WARNING, t(WordingKey.RECOVERY_CODES_WARNING))
                    ),
                    Block.CodeGrid(CodeGridBlock(codes, t(WordingKey.RECOVERY_CODES_LIST_LABEL))),
                    Block.Actions(listOf(copy, share)),
                    Block.SignupField(
                        checkbox(
                            FieldKey.ACKNOWLEDGEMENT,
                            t(WordingKey.RECOVERY_CODES_ACKNOWLEDGE),
                            required = true,
                            error = error,
                        )
                    ),
                    Block.Button(
                        button(
                            t(WordingKey.RECOVERY_CODES_CONTINUE),
                            FormAction.AcknowledgeRecoveryCodes,
                        )
                    ),
                )
            ),
    )
}

/** The codes the step that follows carries. */
internal fun recoveryCodesOf(next: AfterCodes): List<String> =
    when (next) {
        is AfterCodes.SignedIn -> next.step.recoveryCodes ?: emptyList()
        is AfterCodes.Profile -> next.hold.recoveryCodes ?: emptyList()
    }

/** The longest code each field takes, as the web form's `maxlength`. */
private const val TOTP_LENGTH = 6
private const val RECOVERY_CODE_LENGTH = 19
private const val EMAIL_CODE_LENGTH = 8
private const val FACTOR_LABEL_LENGTH = 80
