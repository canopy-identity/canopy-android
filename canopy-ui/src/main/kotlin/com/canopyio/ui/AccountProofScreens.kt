package com.canopyio.ui

import com.canopyio.AccountSecurity

/** The words of the "Verify it's you" in front of a purpose. */
internal data class PurposeCopy(
    val heading: String,
    val subtitle: String,
    val callout: String,
    val submit: String,
    val noFactor: String,
)

internal fun AccountScreens.purposeCopy(purpose: AccountPurpose): PurposeCopy =
    when (purpose) {
        is AccountPurpose.Remove -> {
            val named = mapOf("label" to WordValue.of(purpose.label))

            PurposeCopy(
                heading =
                    m(
                        if (purpose.passkey) AccountWordingKey.REMOVE_FACTOR_PASSKEY_PAGE_TITLE
                        else AccountWordingKey.REMOVE_FACTOR_PAGE_TITLE
                    ),
                subtitle =
                    m(
                        if (purpose.passkey) AccountWordingKey.REMOVE_FACTOR_PASSKEY_SUBTITLE
                        else AccountWordingKey.REMOVE_FACTOR_SUBTITLE,
                        named,
                    ),
                callout = m(AccountWordingKey.REMOVE_FACTOR_CALLOUT, named),
                submit = m(AccountWordingKey.REMOVE_FACTOR_SUBMIT),
                noFactor =
                    m(
                        if (purpose.passkey)
                            AccountWordingKey.REMOVE_FACTOR_PASSKEY_NO_STEP_UP_PROOF
                        else AccountWordingKey.REMOVE_FACTOR_NO_STEP_UP_FACTOR
                    ),
            )
        }
        AccountPurpose.Regenerate ->
            PurposeCopy(
                heading = m(AccountWordingKey.REGENERATE_CODES_PAGE_TITLE),
                subtitle = m(AccountWordingKey.REGENERATE_CODES_SUBTITLE),
                callout = m(AccountWordingKey.REGENERATE_CODES_CALLOUT),
                submit = m(AccountWordingKey.REGENERATE_CODES_SUBMIT),
                noFactor = m(AccountWordingKey.REGENERATE_CODES_NO_STEP_UP_FACTOR),
            )
        AccountPurpose.Add,
        AccountPurpose.AddPasskey ->
            PurposeCopy(
                heading = m(AccountWordingKey.ADD_FACTOR_STEP_UP_TITLE),
                subtitle = m(AccountWordingKey.ADD_FACTOR_STEP_UP_SUBTITLE),
                callout = m(AccountWordingKey.ADD_FACTOR_STEP_UP_CALLOUT),
                submit = m(AccountWordingKey.ADD_FACTOR_STEP_UP_SUBMIT),
                noFactor = m(AccountWordingKey.ADD_FACTOR_NO_STEP_UP_FACTOR),
            )
    }

/**
 * The second factors a "Verify it's you" offers: those the person may prove with, and for new
 * recovery codes an unused recovery code even when no other is accepted.
 */
internal fun AccountScreens.stepUpFactors(purpose: AccountPurpose): List<SecondProof> {
    val proof = proof

    if (proof is AccountProof.Factors) {
        return proof.factors
    }

    if (purpose == AccountPurpose.Regenerate && (security?.recoveryCodesRemaining ?: 0) > 0) {
        return listOf(SecondProof.RECOVERY_CODE)
    }

    return emptyList()
}

// Verify it's you

/**
 * "Verify it's you" with a second factor: the callout, then under the legend the chosen factor's
 * panel and a row for each factor to choose another. With no factor this device can prove with,
 * why, and the first method to set up where one can be.
 */
internal fun AccountScreens.stepUp(page: StepUpPage, alert: FormMessage?): ScreenContent {
    val copy = purposeCopy(page.purpose)
    val factors =
        stepUpFactors(page.purpose).filter { it != SecondProof.WEBAUTHN || platform.webAuthn }
    val first =
        factors.firstOrNull()
            ?: return changeScreen(
                heading = copy.heading,
                subtitle = copy.subtitle,
                alert = FormMessage(FormMessage.Tone.ERROR, copy.noFactor),
                sections =
                    if (security?.canAddSecondFactor == true) {
                        listOf(
                            listOf(
                                Block.Links(
                                    listOf(
                                        link(
                                            m(AccountWordingKey.ADD_FACTOR_ADD_FIRST_BUTTON),
                                            FormAction.OpenChange(AccountChange.AddSecondFactor),
                                        )
                                    )
                                )
                            )
                        )
                    } else {
                        emptyList()
                    },
            )
    val active =
        page.active?.takeIf { it in factors }
            ?: factors.firstOrNull { it != SecondProof.WEBAUTHN }
            ?: first
    val rows = factors.map { factor ->
        MethodRow(
            title = t(AccountScreens.methodTitle(factor)),
            detail = t(AccountScreens.methodDetail(factor)),
            icon = AccountScreens.proofIcon(factor),
            selected = factor == active,
            action = FormAction.ChooseStepUpProof(factor),
        )
    }
    val fieldset =
        mutableListOf(
            Block.Hint(m(AccountWordingKey.STEP_UP_INTRO)),
            Block.Body(panel(active, page, copy)),
        )

    if (rows.size > 1) {
        fieldset += Block.MethodRows(MethodRowsBlock(rows, m(AccountWordingKey.STEP_UP_HEADING)))
    }

    return changeScreen(
        heading = copy.heading,
        subtitle = copy.subtitle,
        alert = alert,
        focus =
            if (active == SecondProof.WEBAUTHN) FocusTarget.Button(FormAction.ProveWithPasskey)
            else FocusTarget.Field(FieldKey.CODE),
        sections =
            listOf(
                listOf(
                    Block.Notice(FormMessage(FormMessage.Tone.WARNING, copy.callout)),
                    Block.Fieldset(
                        FieldsetBlock(m(AccountWordingKey.STEP_UP_HEADING), fieldset.toList())
                    ),
                )
            ),
    )
}

/** The chosen factor's panel: the passkey's prompt, or the code and Cancel beside the submit. */
private fun AccountScreens.panel(
    factor: SecondProof,
    page: StepUpPage,
    copy: PurposeCopy,
): List<Block> {
    if (factor == SecondProof.WEBAUTHN) {
        return listOf<Block>(Block.Paragraph(m(AccountWordingKey.STEP_UP_WEBAUTHN_HINT))) +
            (if (page.webauthnFailed) {
                listOf(
                    Block.Notice(
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            m(AccountWordingKey.STEP_UP_WEBAUTHN_ERROR),
                        )
                    )
                )
            } else {
                emptyList()
            }) +
            Block.Button(button(copy.submit, FormAction.ProveWithPasskey, icon = FormIcon.KEY))
    }

    val totp = factor == SecondProof.TOTP

    return listOf(
        Block.CodeField(
            field(
                FieldKey.CODE,
                if (totp) FieldRole.ONE_TIME_CODE else FieldRole.RECOVERY_CODE,
                label =
                    m(
                        if (totp) AccountWordingKey.STEP_UP_TOTP_LABEL
                        else AccountWordingKey.STEP_UP_RECOVERY_LABEL
                    ),
                hint =
                    m(
                        if (totp) AccountWordingKey.STEP_UP_TOTP_HINT
                        else AccountWordingKey.STEP_UP_RECOVERY_HINT
                    ),
                error = if (page.fieldError) m(AccountWordingKey.STEP_UP_CHECK_CODE) else null,
                maxLength = if (totp) ACCOUNT_TOTP_LENGTH else ACCOUNT_RECOVERY_CODE_LENGTH,
                submit = FormAction.ProveStepUp,
            )
        ),
        submitWithCancel(button(copy.submit, FormAction.ProveStepUp)),
    )
}

/**
 * "Verify it's you" for a person with no second factor: the current password, or with none a code
 * emailed to their address; with neither, why.
 */
internal fun AccountScreens.firstProof(page: FirstProofPage, alert: FormMessage?): ScreenContent {
    val purpose = page.purpose
    val passkeyAdd = purpose == AccountPurpose.AddPasskey
    var heading = m(AccountWordingKey.ADD_FACTOR_STEP_UP_TITLE)
    var subtitle =
        m(
            if (passkeyAdd) AccountWordingKey.ADD_FACTOR_PASSKEY_STEP_UP_SUBTITLE
            else AccountWordingKey.ADD_FACTOR_FIRST_STEP_UP_SUBTITLE
        )
    var noProof =
        m(
            if (passkeyAdd) AccountWordingKey.ADD_FACTOR_PASSKEY_NO_STEP_UP_PROOF
            else AccountWordingKey.ADD_FACTOR_NO_FIRST_STEP_UP_PROOF
        )
    var submit = m(AccountWordingKey.ADD_FACTOR_STEP_UP_SUBMIT)

    if (purpose is AccountPurpose.Remove) {
        val copy = purposeCopy(purpose)

        heading = copy.heading
        subtitle = copy.subtitle
        noProof =
            m(
                if (purpose.passkey) AccountWordingKey.REMOVE_FACTOR_PASSKEY_NO_STEP_UP_PROOF
                else AccountWordingKey.REMOVE_FACTOR_NO_FIRST_STEP_UP_PROOF
            )
        submit = m(AccountWordingKey.REMOVE_FACTOR_SUBMIT)
    }

    return when (proof) {
        AccountProof.Password ->
            changeScreen(
                heading = heading,
                subtitle = subtitle,
                alert = alert,
                focus = FocusTarget.Field(FieldKey.CURRENT_PASSWORD),
                sections =
                    listOf(
                        listOf(
                            Block.Field(
                                field(
                                    FieldKey.CURRENT_PASSWORD,
                                    FieldRole.CURRENT_PASSWORD,
                                    label = m(AccountWordingKey.PASSWORD_CURRENT_LABEL),
                                    error =
                                        if (page.errorField == AccountField.CURRENT_PASSWORD) {
                                            m(AccountWordingKey.ACCOUNT_CHECK_CURRENT)
                                        } else {
                                            null
                                        },
                                    submit = FormAction.SubmitFirstProof,
                                )
                            ),
                            submitWithCancel(button(submit, FormAction.SubmitFirstProof)),
                        )
                    ),
            )
        AccountProof.EmailCode ->
            if (!page.codeSent) {
                emailCodeIntro(heading, subtitle, alert)
            } else {
                changeScreen(
                    heading = heading,
                    subtitle = subtitle,
                    alert = alert ?: codeSentAlert(),
                    focus = FocusTarget.Field(FieldKey.CODE),
                    sections =
                        listOf(
                            listOf(
                                emailCodeField(page.errorField, FormAction.SubmitFirstProof),
                                submitWithCancel(button(submit, FormAction.SubmitFirstProof)),
                            ),
                            resendPart(),
                        ),
                )
            }
        is AccountProof.Factors,
        AccountProof.None ->
            changeScreen(
                heading = heading,
                alert = FormMessage(FormMessage.Tone.ERROR, noProof),
            )
    }
}

// Adding a method

/** Choosing the method to add: a card for each kind the Environment allows. */
internal fun AccountScreens.addMethod(alert: FormMessage?): ScreenContent {
    val kinds = security?.secondFactorKinds.orEmpty()
    val cards = mutableListOf<Block>()

    if (AccountSecurity.SecondFactorKind.TOTP in kinds) {
        cards +=
            Block.Choice(
                ChoiceBlock(
                    icon = FormIcon.PHONE,
                    title = m(AccountWordingKey.ADD_FACTOR_TOTP_CARD_TITLE),
                    detail = m(AccountWordingKey.ADD_FACTOR_TOTP_CARD_BODY),
                    action = FormAction.StartAuthenticatorSetup,
                )
            )
    }

    if (AccountSecurity.SecondFactorKind.WEBAUTHN in kinds && platform.webAuthn) {
        cards +=
            Block.Choice(
                ChoiceBlock(
                    icon = FormIcon.KEY,
                    title = m(AccountWordingKey.ADD_FACTOR_WEBAUTHN_CARD_TITLE),
                    detail = m(AccountWordingKey.ADD_FACTOR_WEBAUTHN_CARD_BODY),
                    action = FormAction.OpenSecurityKeySetup,
                )
            )
    }

    return changeScreen(
        heading = m(AccountWordingKey.ADD_FACTOR_PAGE_TITLE),
        subtitle = m(AccountWordingKey.ADD_FACTOR_PICKER_SUBTITLE),
        alert = alert,
        sections = listOf(cards.toList()),
    )
}

/**
 * Setting up an authenticator app, in the phone's words: the app on this device opened with its
 * link, or given the key to copy, rather than a QR code to scan; then the name and the first code
 * it shows. An expired setup says so and offers nothing more.
 */
internal fun AccountScreens.addTotp(page: TotpSetupPage, alert: FormMessage?): ScreenContent {
    val heading = m(AccountWordingKey.ADD_FACTOR_TOTP_PAGE_TITLE)

    if (page.expired) {
        return changeScreen(
            heading = heading,
            alert =
                FormMessage(
                    FormMessage.Tone.ERROR,
                    m(AccountWordingKey.ADD_FACTOR_TOTP_SESSION_EXPIRED),
                ),
        )
    }

    val enrollment = page.enrollment
    val adding = mutableListOf<Block>()

    if (enrollment.otpauthUri.isNotEmpty()) {
        adding +=
            Block.Button(
                button(
                    m(AccountWordingKey.ADD_FACTOR_TOTP_OPEN_APP),
                    FormAction.OpenAuthenticator(enrollment.otpauthUri),
                    style = ButtonStyle.SECONDARY,
                    isMain = false,
                )
            )
    }

    if (page.appNotOpened) {
        adding +=
            Block.Notice(
                FormMessage(FormMessage.Tone.WARNING, m(AccountWordingKey.ADD_FACTOR_TOTP_NO_APP))
            )
    }

    if (enrollment.manualEntryKey.isNotEmpty()) {
        adding +=
            Block.CopyBox(
                CopyBoxBlock(
                    value = enrollment.manualEntryKey,
                    copy = t(WordingKey.SHELL_COPY),
                    copied = t(WordingKey.SHELL_COPIED),
                    label = m(AccountWordingKey.ADD_FACTOR_TOTP_MANUAL_KEY),
                )
            )
    }

    val verifying =
        listOf(
            Block.Field(
                field(
                    FieldKey.FACTOR_LABEL,
                    FieldRole.TEXT,
                    label = m(AccountWordingKey.ADD_FACTOR_TOTP_LABEL_FIELD),
                    hint = m(AccountWordingKey.ADD_FACTOR_TOTP_LABEL_HINT),
                    maxLength = ACCOUNT_FACTOR_LABEL_LENGTH,
                    submit = FormAction.VerifyAuthenticator,
                )
            ),
            Block.CodeField(
                field(
                    FieldKey.CODE,
                    FieldRole.ONE_TIME_CODE,
                    label = m(AccountWordingKey.ADD_FACTOR_TOTP_CODE_FIELD),
                    error =
                        if (page.codeRejected) m(AccountWordingKey.ADD_FACTOR_TOTP_ENTER_CURRENT)
                        else null,
                    maxLength = ACCOUNT_TOTP_LENGTH,
                    submit = FormAction.VerifyAuthenticator,
                )
            ),
            submitWithCancel(
                button(m(AccountWordingKey.ADD_FACTOR_TOTP_SUBMIT), FormAction.VerifyAuthenticator)
            ),
        )
    val groups =
        if (adding.isEmpty()) {
            listOf<Block>(Block.Group(GroupBlock(verifying, ruled = false)))
        } else {
            listOf(
                Block.Group(GroupBlock(adding.toList(), ruled = false)),
                Block.Group(GroupBlock(verifying, ruled = true)),
            )
        }

    return changeScreen(
        heading = heading,
        subtitle = m(AccountWordingKey.ADD_FACTOR_TOTP_OPEN_SUBTITLE),
        alert =
            if (page.codeRejected) {
                FormMessage(
                    FormMessage.Tone.ERROR,
                    m(AccountWordingKey.ADD_FACTOR_TOTP_INVALID_CODE),
                )
            } else {
                alert
            },
        focus = FocusTarget.Field(FieldKey.CODE),
        sections = listOf(groups),
    )
}

/**
 * Adding a security key, or a passkey to sign in with: Credential Manager does the work; a device
 * that cannot run it says so, with the authenticator app in its place where that is allowed.
 */
internal fun AccountScreens.addWebAuthn(
    passkey: Boolean,
    failed: Boolean,
    alert: FormMessage?,
): ScreenContent {
    val heading =
        m(
            if (passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_PAGE_TITLE
            else AccountWordingKey.ADD_FACTOR_WEBAUTHN_PAGE_TITLE
        )
    val usable = if (passkey) platform.passkeys else platform.webAuthn

    if (!usable) {
        val offersApp =
            !passkey &&
                security?.secondFactorKinds?.contains(AccountSecurity.SecondFactorKind.TOTP) == true
        val unsupported =
            m(
                if (passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_DEVICE_UNSUPPORTED
                else AccountWordingKey.ADD_FACTOR_WEBAUTHN_DEVICE_UNSUPPORTED
            )

        return changeScreen(
            heading = heading,
            alert = alert,
            sections =
                listOf(
                    listOf<Block>(
                        Block.Notice(FormMessage(FormMessage.Tone.WARNING, unsupported))
                    ) +
                        if (offersApp) {
                            listOf(
                                Block.Links(
                                    listOf(
                                        link(
                                            m(
                                                AccountWordingKey
                                                    .ADD_FACTOR_WEBAUTHN_USE_AUTHENTICATOR
                                            ),
                                            FormAction.StartAuthenticatorSetup,
                                        )
                                    )
                                )
                            )
                        } else {
                            emptyList()
                        }
                ),
        )
    }

    val blocks =
        mutableListOf(
            Block.Paragraph(m(AccountWordingKey.ADD_FACTOR_WEBAUTHN_DEVICE_SUBTITLE)),
            Block.Field(
                field(
                    FieldKey.FACTOR_LABEL,
                    FieldRole.TEXT,
                    label =
                        m(
                            if (passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_LABEL_FIELD
                            else AccountWordingKey.ADD_FACTOR_WEBAUTHN_LABEL_FIELD
                        ),
                    hint = m(AccountWordingKey.ADD_FACTOR_WEBAUTHN_LABEL_HINT),
                    maxLength = ACCOUNT_FACTOR_LABEL_LENGTH,
                    submit = FormAction.AddKey(passkey),
                )
            ),
        )

    if (failed) {
        blocks +=
            Block.Notice(
                FormMessage(
                    FormMessage.Tone.ERROR,
                    m(
                        if (passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_CEREMONY_FAILED
                        else AccountWordingKey.ADD_FACTOR_WEBAUTHN_CEREMONY_FAILED
                    ),
                )
            )
    }

    blocks +=
        Block.Button(
            button(
                m(
                    if (passkey) AccountWordingKey.ADD_FACTOR_WEBAUTHN_PASSKEY_CTA
                    else AccountWordingKey.ADD_FACTOR_WEBAUTHN_CTA
                ),
                FormAction.AddKey(passkey),
            )
        )

    return changeScreen(
        heading = heading,
        alert = alert,
        focus = FocusTarget.Field(FieldKey.FACTOR_LABEL),
        sections = listOf(blocks.toList()),
    )
}

// The recovery codes

/**
 * The recovery codes, shown once: the warning, the codes, Copy and "Save or share" side by side,
 * and the box that says they were saved, checked when Continue is pressed. The screen has no way
 * back but Continue.
 */
internal fun AccountScreens.codes(page: CodesPage, alert: FormMessage?): ScreenContent {
    val text = page.codes.joinToString("\n")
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
                    Block.CodeGrid(
                        CodeGridBlock(page.codes, t(WordingKey.RECOVERY_CODES_LIST_LABEL))
                    ),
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
                        button(t(WordingKey.RECOVERY_CODES_CONTINUE), FormAction.ContinueFromCodes)
                    ),
                )
            ),
        wide = true,
    )
}

// Confirming

/**
 * Signing out everywhere else, or no longer trusting any device: signing out may take this device
 * too.
 */
internal fun AccountScreens.confirm(kind: ConfirmKind, alert: FormMessage?): ScreenContent {
    val signOut = kind == ConfirmKind.SIGN_OUT_EVERYWHERE
    val blocks = mutableListOf<Block>()

    if (signOut) {
        blocks +=
            Block.SignupField(
                checkbox(
                    FieldKey.INCLUDE_THIS_DEVICE,
                    m(AccountWordingKey.CONFIRM_SIGN_OUT_EVERYWHERE_INCLUDE_THIS_DEVICE),
                    required = false,
                )
            )
    }

    blocks +=
        submitWithCancel(
            button(
                m(
                    if (signOut) AccountWordingKey.CONFIRM_SIGN_OUT_EVERYWHERE_SUBMIT
                    else AccountWordingKey.CONFIRM_REVOKE_ALL_DEVICES_SUBMIT
                ),
                FormAction.ConfirmChange,
                style = ButtonStyle.DANGER,
            )
        )

    return changeScreen(
        heading =
            m(
                if (signOut) AccountWordingKey.CONFIRM_SIGN_OUT_EVERYWHERE_TITLE
                else AccountWordingKey.CONFIRM_REVOKE_ALL_DEVICES_TITLE
            ),
        subtitle =
            m(
                if (signOut) AccountWordingKey.CONFIRM_SIGN_OUT_EVERYWHERE_BODY
                else AccountWordingKey.CONFIRM_REVOKE_ALL_DEVICES_BODY
            ),
        alert = alert,
        sections = listOf(blocks.toList()),
    )
}

/**
 * Whether the person can add a second factor on this device: the Environment allows one, and an
 * authenticator app or a security key this device can run is among the kinds it offers. A security
 * key needs native passkeys, so without them it is not offered at all.
 */
internal fun AccountScreens.canAddMethod(security: AccountSecurity): Boolean {
    val kinds = security.secondFactorKinds

    return security.canAddSecondFactor &&
        (AccountSecurity.SecondFactorKind.TOTP in kinds ||
            (AccountSecurity.SecondFactorKind.WEBAUTHN in kinds && platform.webAuthn))
}
