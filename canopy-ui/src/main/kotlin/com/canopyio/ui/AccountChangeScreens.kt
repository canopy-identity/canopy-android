package com.canopyio.ui

/** A refused field's line. */
internal fun hint(field: AccountField): AccountWordingKey =
    when (field) {
        AccountField.CURRENT_PASSWORD -> AccountWordingKey.ACCOUNT_CHECK_CURRENT
        AccountField.NEW_PASSWORD -> AccountWordingKey.ACCOUNT_CHOOSE_DIFFERENT
        AccountField.CONFIRM_PASSWORD -> AccountWordingKey.ACCOUNT_ENTER_SAME_TWICE
        AccountField.NEW_EMAIL -> AccountWordingKey.ACCOUNT_ENTER_DIFFERENT_ADDRESS
        AccountField.CODE -> AccountWordingKey.STEP_UP_CHECK_CODE
    }

/** The line under `field` when the last refusal was about it. */
internal fun AccountScreens.fieldError(form: ChangeForm, field: AccountField): String? =
    if (form.errorField == field) m(hint(field)) else null

/**
 * Cancel and the form's main button side by side, each half the row: Cancel saves nothing and goes
 * back to the security settings.
 */
internal fun AccountScreens.submitWithCancel(submit: ButtonBlock): Block =
    Block.Actions(
        listOf(
            button(
                m(AccountWordingKey.CANCEL),
                FormAction.BackToSecurity,
                style = ButtonStyle.SECONDARY,
                isMain = false,
            ),
            submit,
        )
    )

/** The code emailed to confirm it's them. */
internal fun AccountScreens.emailCodeField(errorField: AccountField?, submit: FormAction): Block =
    Block.CodeField(
        field(
            FieldKey.CODE,
            FieldRole.ONE_TIME_CODE,
            label = m(AccountWordingKey.EMAIL_CODE_LABEL),
            error =
                if (errorField == AccountField.CODE) m(AccountWordingKey.STEP_UP_CHECK_CODE)
                else null,
            maxLength = ACCOUNT_EMAIL_CODE_LENGTH,
            submit = submit,
        )
    )

/** "Send another code", as its own part under a form that takes an emailed code. */
internal fun AccountScreens.resendPart(): List<Block> =
    listOf(
        Block.Button(
            button(
                m(AccountWordingKey.EMAIL_CODE_RESEND),
                FormAction.ResendStepUpCode,
                style = ButtonStyle.SECONDARY,
                isMain = false,
            )
        )
    )

/**
 * The first step of a change for a person who proves it's them with an emailed code: what will
 * happen, and "Email me a code", which takes focus.
 */
internal fun AccountScreens.emailCodeIntro(
    heading: String,
    subtitle: String?,
    alert: FormMessage?,
): ScreenContent =
    changeScreen(
        heading = heading,
        subtitle = subtitle,
        alert = alert,
        focus = FocusTarget.Button(FormAction.SendStepUpCode),
        sections =
            listOf(
                listOf(
                    Block.Paragraph(
                        m(
                            AccountWordingKey.EMAIL_CODE_INTRO,
                            mapOf("email" to WordValue.of(data?.profile?.email ?: "")),
                        )
                    )
                ),
                listOf(
                    Block.Button(
                        button(m(AccountWordingKey.EMAIL_CODE_SEND), FormAction.SendStepUpCode)
                    )
                ),
            ),
    )

/** "We sent a 6-digit code to …", while a change form takes an emailed code. */
internal fun AccountScreens.codeSentAlert(): FormMessage =
    FormMessage(
        FormMessage.Tone.SUCCESS,
        m(
            AccountWordingKey.EMAIL_CODE_SENT,
            mapOf("email" to WordValue.of(data?.profile?.email ?: "")),
        ),
    )

/** A change screen: the wide column and the way back above the heading. */
internal fun AccountScreens.changeScreen(
    heading: String,
    subtitle: String? = null,
    alert: FormMessage?,
    focus: FocusTarget? = null,
    sections: List<List<Block>> = emptyList(),
): ScreenContent =
    ScreenContent(
        heading = heading,
        subtitle = subtitle,
        alert = alert,
        focus = focus,
        sections = sections,
        back = link(m(AccountWordingKey.BACK_TO_SECURITY), FormAction.BackToSecurity, back = true),
        wide = true,
    )

/** The "Verify it's you" fieldset a change form carries, and what takes focus. */
internal data class StepUpFields(val block: Block, val focus: FocusTarget?)

/**
 * The "Verify it's you" fieldset a change form carries for a person with a second factor: the
 * choice when there are several, the code, and a passkey answered through Credential Manager,
 * chosen first where this device can use one. What takes focus is the code, unless the passkey is
 * chosen.
 */
internal fun AccountScreens.stepUpFields(
    factors: List<SecondProof>,
    form: ChangeForm,
    submit: FormAction,
): StepUpFields {
    val usable = platform.webAuthn
    val offered = factors.filter { it != SecondProof.WEBAUTHN || usable }
    val codeFactors = factors.filter { it != SecondProof.WEBAUTHN }
    val hasPasskey = SecondProof.WEBAUTHN in factors
    val active = AccountScreens.activeProof(factors, form.selected, usable)
    val passkey = active == SecondProof.WEBAUTHN
    var intro = m(AccountWordingKey.STEP_UP_INTRO)

    if (factors.size == 1) {
        intro += " ${m(AccountScreens.proofHint(factors.first()))}"
    }

    val blocks = mutableListOf<Block>(Block.Hint(intro))

    if (factors.size > 1) {
        blocks +=
            Block.Radios(
                RadioChoicesBlock(
                    items =
                        offered.map { factor ->
                            RadioChoicesBlock.Item(
                                m(AccountScreens.proofTab(factor)),
                                factor == active,
                                FormAction.ChooseStepUpProof(factor),
                            )
                        },
                    accessibilityLabel = m(AccountWordingKey.STEP_UP_HEADING),
                    disabled = activity != null,
                )
            )
    }

    if (codeFactors.isNotEmpty() && !passkey) {
        blocks +=
            Block.CodeField(
                field(
                    FieldKey.CODE,
                    FieldRole.RECOVERY_CODE,
                    label = m(AccountWordingKey.STEP_UP_CODE_LABEL),
                    error = fieldError(form, AccountField.CODE),
                    maxLength = ACCOUNT_RECOVERY_CODE_LENGTH,
                    submit = submit,
                )
            )
    }

    if (hasPasskey && passkey) {
        blocks += Block.Hint(m(AccountWordingKey.STEP_UP_WEBAUTHN_HINT))
    }

    if (hasPasskey && ((passkey && form.webauthnFailed) || (!usable && codeFactors.isEmpty()))) {
        blocks +=
            Block.Notice(
                FormMessage(FormMessage.Tone.ERROR, m(AccountWordingKey.STEP_UP_WEBAUTHN_ERROR))
            )
    }

    return StepUpFields(
        Block.Fieldset(FieldsetBlock(m(AccountWordingKey.STEP_UP_HEADING), blocks)),
        if (passkey) null else FocusTarget.Field(FieldKey.CODE),
    )
}

/** The proof part of a change form, and what takes focus for a refused code. */
private data class ProofBlocks(val blocks: List<Block>, val codeFocus: FocusTarget?)

/** The fieldset for a second factor or the emailed code. */
private fun AccountScreens.proofBlocks(form: ChangeForm, submit: FormAction): ProofBlocks =
    when (val proof = proof) {
        is AccountProof.Factors -> {
            val fieldset = stepUpFields(proof.factors, form, submit)

            ProofBlocks(listOf(fieldset.block), fieldset.focus)
        }
        AccountProof.EmailCode ->
            ProofBlocks(
                listOf(emailCodeField(form.errorField, submit)),
                FocusTarget.Field(FieldKey.CODE),
            )
        AccountProof.Password,
        AccountProof.None -> ProofBlocks(emptyList(), null)
    }

// The password

/** Changing the password, or setting a first one. */
internal fun AccountScreens.password(form: ChangeForm, alert: FormMessage?): ScreenContent {
    val setting = security?.let { !it.canChangePassword } ?: false
    val heading =
        m(
            if (setting) AccountWordingKey.PASSWORD_SET_PAGE_TITLE
            else AccountWordingKey.PASSWORD_PAGE_TITLE
        )
    val subtitle =
        m(
            if (setting) AccountWordingKey.PASSWORD_SET_SUBTITLE
            else AccountWordingKey.PASSWORD_SUBTITLE
        )
    val emailCode = proof == AccountProof.EmailCode

    if (emailCode && !form.codeSent) {
        return emailCodeIntro(heading, subtitle, alert)
    }

    val policy = config.passwordPolicy
    val proven = proofBlocks(form, FormAction.SavePassword)
    val blocks = mutableListOf<Block>()

    if (!setting) {
        blocks +=
            Block.Field(
                field(
                    FieldKey.CURRENT_PASSWORD,
                    FieldRole.CURRENT_PASSWORD,
                    label = m(AccountWordingKey.PASSWORD_CURRENT_LABEL),
                    error = fieldError(form, AccountField.CURRENT_PASSWORD),
                    submit = FormAction.SavePassword,
                )
            )
    }

    blocks +=
        Block.Field(
            field(
                FieldKey.PASSWORD,
                FieldRole.NEW_PASSWORD,
                label = m(AccountWordingKey.PASSWORD_NEW_LABEL),
                error = fieldError(form, AccountField.NEW_PASSWORD),
                submit = FormAction.SavePassword,
            )
        )
    blocks +=
        Block.Field(
            field(
                FieldKey.CONFIRM_PASSWORD,
                FieldRole.NEW_PASSWORD,
                label = m(AccountWordingKey.PASSWORD_CONFIRM_LABEL),
                note =
                    t(
                        WordingKey.RESET_PASSWORD_POLICY_HINT,
                        mapOf(
                            "min" to WordValue.of(policy.minLength),
                            "max" to WordValue.of(policy.maxLength),
                        ),
                    ),
                error = fieldError(form, AccountField.CONFIRM_PASSWORD),
                submit = FormAction.SavePassword,
            )
        )
    blocks += proven.blocks
    blocks +=
        submitWithCancel(
            button(
                m(
                    if (setting) AccountWordingKey.PASSWORD_SET_SUBMIT
                    else AccountWordingKey.PASSWORD_SUBMIT
                ),
                FormAction.SavePassword,
            )
        )

    val focus =
        when (form.errorField) {
            AccountField.CURRENT_PASSWORD -> FocusTarget.Field(FieldKey.CURRENT_PASSWORD)
            AccountField.NEW_PASSWORD -> FocusTarget.Field(FieldKey.PASSWORD)
            AccountField.CONFIRM_PASSWORD -> FocusTarget.Field(FieldKey.CONFIRM_PASSWORD)
            AccountField.CODE -> proven.codeFocus
            AccountField.NEW_EMAIL,
            null -> FocusTarget.Field(if (setting) FieldKey.PASSWORD else FieldKey.CURRENT_PASSWORD)
        }

    return changeScreen(
        heading = heading,
        subtitle = subtitle,
        alert = alert ?: if (emailCode) codeSentAlert() else null,
        focus = focus,
        sections = listOf(blocks.toList()) + if (emailCode) listOf(resendPart()) else emptyList(),
    )
}

// The address

/**
 * Changing the address: an address the identity provider manages says so and offers nothing more.
 */
internal fun AccountScreens.email(page: EmailPage, alert: FormMessage?): ScreenContent {
    val heading = m(AccountWordingKey.EMAIL_PAGE_TITLE)
    val subtitle = m(AccountWordingKey.FORM_EMAIL_CHANGE_SUBTITLE)

    if (page.ssoManaged) {
        return changeScreen(
            heading = heading,
            subtitle = subtitle,
            alert = FormMessage(FormMessage.Tone.ERROR, m(AccountWordingKey.ACCOUNT_SSO_MANAGED)),
        )
    }

    val emailCode = proof == AccountProof.EmailCode

    if (emailCode && !page.form.codeSent) {
        return emailCodeIntro(heading, subtitle, alert)
    }

    val proven = proofBlocks(page.form, FormAction.RequestEmailChange)
    val blocks =
        mutableListOf<Block>(
            Block.Field(
                field(
                    FieldKey.EMAIL,
                    FieldRole.EMAIL,
                    label = m(AccountWordingKey.EMAIL_NEW_LABEL),
                    error = fieldError(page.form, AccountField.NEW_EMAIL),
                    submit = FormAction.RequestEmailChange,
                )
            )
        )

    if (security?.canChangePassword == true) {
        blocks +=
            Block.Field(
                field(
                    FieldKey.CURRENT_PASSWORD,
                    FieldRole.CURRENT_PASSWORD,
                    label = m(AccountWordingKey.EMAIL_PASSWORD_LABEL),
                    error = fieldError(page.form, AccountField.CURRENT_PASSWORD),
                    submit = FormAction.RequestEmailChange,
                )
            )
    }

    blocks += proven.blocks
    blocks +=
        submitWithCancel(
            button(m(AccountWordingKey.FORM_EMAIL_CHANGE_SEND), FormAction.RequestEmailChange)
        )

    val focus =
        when (page.form.errorField) {
            AccountField.CURRENT_PASSWORD -> FocusTarget.Field(FieldKey.CURRENT_PASSWORD)
            AccountField.CODE -> proven.codeFocus
            AccountField.NEW_EMAIL,
            AccountField.NEW_PASSWORD,
            AccountField.CONFIRM_PASSWORD,
            null -> FocusTarget.Field(FieldKey.EMAIL)
        }

    return changeScreen(
        heading = heading,
        subtitle = subtitle,
        alert = alert ?: if (emailCode) codeSentAlert() else null,
        focus = focus,
        sections = listOf(blocks.toList()) + if (emailCode) listOf(resendPart()) else emptyList(),
    )
}

/** The code emailed to the new address, which makes it the sign-in address. */
internal fun AccountScreens.emailCode(address: String, alert: FormMessage?): ScreenContent =
    changeScreen(
        heading = m(AccountWordingKey.FORM_EMAIL_CHANGE_HEADING),
        subtitle =
            m(
                AccountWordingKey.FORM_EMAIL_CHANGE_CODE_BODY,
                mapOf("email" to WordValue.of(address)),
            ),
        alert = alert,
        focus = FocusTarget.Field(FieldKey.CODE),
        sections =
            listOf(
                listOf(
                    Block.CodeField(
                        field(
                            FieldKey.CODE,
                            FieldRole.ONE_TIME_CODE,
                            label = m(AccountWordingKey.FORM_EMAIL_CHANGE_CODE_LABEL),
                            maxLength = ACCOUNT_TOTP_LENGTH,
                            submit = FormAction.ConfirmEmailChange,
                        )
                    ),
                    Block.Button(
                        button(
                            m(AccountWordingKey.FORM_EMAIL_CHANGE_CONFIRM),
                            FormAction.ConfirmEmailChange,
                        )
                    ),
                )
            ),
    )

// Linked accounts

/** Linking or unlinking a social account. */
internal fun AccountScreens.linked(page: LinkedPage, alert: FormMessage?): ScreenContent {
    val link = page.action == LinkedPage.Action.LINK
    val name = mapOf("name" to WordValue.of(page.name))
    val heading =
        m(
            if (link) AccountWordingKey.LINKED_ACCOUNTS_LINK_TITLE
            else AccountWordingKey.LINKED_ACCOUNTS_UNLINK_TITLE,
            name,
        )
    val subtitle =
        m(
            if (link) AccountWordingKey.LINKED_ACCOUNTS_LINK_SUBTITLE
            else AccountWordingKey.LINKED_ACCOUNTS_UNLINK_SUBTITLE,
            name,
        )
    val emailCode = proof == AccountProof.EmailCode

    if (emailCode && !page.form.codeSent) {
        return emailCodeIntro(heading, subtitle, alert)
    }

    val proven = proofBlocks(page.form, FormAction.SubmitLinked)
    val password = security?.canChangePassword == true
    val blocks = mutableListOf<Block>()

    if (password) {
        blocks +=
            Block.Field(
                field(
                    FieldKey.CURRENT_PASSWORD,
                    FieldRole.CURRENT_PASSWORD,
                    label = m(AccountWordingKey.EMAIL_PASSWORD_LABEL),
                    error = fieldError(page.form, AccountField.CURRENT_PASSWORD),
                    submit = FormAction.SubmitLinked,
                )
            )
    }

    blocks += proven.blocks
    blocks +=
        submitWithCancel(
            button(
                m(
                    if (link) AccountWordingKey.LINKED_ACCOUNTS_LINK_SUBMIT
                    else AccountWordingKey.LINKED_ACCOUNTS_UNLINK_SUBMIT,
                    name,
                ),
                FormAction.SubmitLinked,
            )
        )

    val focus =
        when {
            page.form.errorField == AccountField.CODE -> proven.codeFocus
            password -> FocusTarget.Field(FieldKey.CURRENT_PASSWORD)
            else -> proven.codeFocus ?: FocusTarget.Button(FormAction.SubmitLinked)
        }

    return changeScreen(
        heading = heading,
        subtitle = subtitle,
        alert = alert ?: if (emailCode) codeSentAlert() else null,
        focus = focus,
        sections = listOf(blocks.toList()) + if (emailCode) listOf(resendPart()) else emptyList(),
    )
}

/** The longest code or name each account field takes, as the web account form's `maxlength`. */
internal const val ACCOUNT_TOTP_LENGTH: Int = 6
internal const val ACCOUNT_EMAIL_CODE_LENGTH: Int = 6
internal const val ACCOUNT_RECOVERY_CODE_LENGTH: Int = 19
internal const val ACCOUNT_FACTOR_LABEL_LENGTH: Int = 80
