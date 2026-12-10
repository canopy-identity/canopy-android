package com.canopyio.ui

import com.canopyio.AccountFactor
import com.canopyio.AccountSecurity
import com.canopyio.AccountSession
import com.canopyio.TrustedDevice

/**
 * The security settings: how you sign in, two-step verification while it is on or can be set up,
 * where you're signed in, and the trusted devices while there are any.
 */
internal fun AccountScreens.security(data: AccountOverview, alert: FormMessage?): ScreenContent {
    val security = data.security
    val secondFactors = data.factors.filter { it.countsAsSecondFactor }
    val twoStepOn = secondFactors.isNotEmpty()
    val twoStepShown = twoStepOn || security.canAddSecondFactor
    val sections =
        mutableListOf(
            SectionBlock(
                title = m(AccountWordingKey.SIGN_IN_SECTION_TITLE),
                detail = m(AccountWordingKey.SIGN_IN_SECTION_DETAIL),
                icon = FormIcon.LOCK,
                blocks = listOf(Block.Rows(RowsBlock(signInRows(data)))),
            )
        )

    if (twoStepShown) {
        sections +=
            SectionBlock(
                title = m(AccountWordingKey.TWO_STEP_SECTION_TITLE),
                detail =
                    m(
                        if (twoStepOn) AccountWordingKey.TWO_STEP_SECTION_DETAIL
                        else AccountWordingKey.TWO_STEP_OFF_DETAIL
                    ),
                icon = FormIcon.KEY,
                badge =
                    if (twoStepOn) BadgeBlock(m(AccountWordingKey.TWO_STEP_STATE_ON))
                    else
                        BadgeBlock(
                            m(AccountWordingKey.TWO_STEP_STATE_OFF),
                            BadgeBlock.Tone.WARNING,
                        ),
                blocks = listOf(twoStep(security, secondFactors)),
            )
    }

    sections +=
        SectionBlock(
            title = m(AccountWordingKey.SIGNED_IN_SECTION_TITLE),
            detail = m(AccountWordingKey.SIGNED_IN_SECTION_DETAIL),
            icon = FormIcon.LAPTOP,
            blocks = listOf(Block.Rows(sessions(data.sessions, data.sessionsTotal))),
        )

    if (data.devices.isNotEmpty()) {
        sections +=
            SectionBlock(
                title = m(AccountWordingKey.SIGNED_IN_TRUSTED_TITLE),
                detail = m(AccountWordingKey.SIGNED_IN_TRUSTED_DETAIL),
                icon = FormIcon.SHIELD,
                blocks = listOf(Block.Rows(trusted(data.devices))),
            )
    }

    return ScreenContent(
        heading = m(AccountWordingKey.TITLE),
        subtitle = m(AccountWordingKey.SUBTITLE),
        alert = alert,
        sections = sections.map { listOf(Block.Section(it)) },
        tabs = tabs(CanopyAccountStart.SECURITY),
        wide = true,
        sectionsOnCard = true,
    )
}

/**
 * How you sign in: the address, the password, the passkeys that are not a second factor, and the
 * providers. A row is left out only when there is nothing the person could do or know there; on
 * this device, adding a passkey needs passkeys, and linking a provider needs the app's return
 * address.
 */
private fun AccountScreens.signInRows(data: AccountOverview): List<ListRow> {
    val security = data.security
    val profile = data.profile
    val rows =
        mutableListOf(
            ListRow(
                mark = RowMark.Icon(FormIcon.MAIL),
                title = m(AccountWordingKey.SIGN_IN_EMAIL_LABEL),
                detail =
                    if (security.canChangeEmail) profile.email
                    else "${profile.email} · ${m(AccountWordingKey.SIGN_IN_EMAIL_MANAGED)}",
                action =
                    if (security.canChangeEmail)
                        RowAction.Button(
                            m(AccountWordingKey.SIGN_IN_CHANGE),
                            FormAction.OpenChange(AccountChange.ChangeEmail),
                        )
                    else null,
            )
        )

    if (security.canChangePassword || security.canSetPassword) {
        rows +=
            ListRow(
                mark = RowMark.Icon(FormIcon.LOCK),
                title = m(AccountWordingKey.SIGN_IN_PASSWORD_LABEL),
                detail =
                    if (security.canChangePassword) m(AccountWordingKey.PASSWORD_SET)
                    else
                        "${m(AccountWordingKey.PASSWORD_NOT_SET)} · " +
                            m(AccountWordingKey.SIGN_IN_NOT_SET_DETAIL),
                action =
                    RowAction.Button(
                        m(
                            if (security.canChangePassword) AccountWordingKey.SIGN_IN_CHANGE
                            else AccountWordingKey.PASSWORD_SET_LINK
                        ),
                        FormAction.OpenChange(AccountChange.Password),
                    ),
            )
    }

    for (factor in data.factors.filter { !it.countsAsSecondFactor }) {
        rows +=
            ListRow(
                mark = RowMark.Icon(FormIcon.KEY),
                title = factor.label,
                detail = "${m(AccountWordingKey.SIGN_IN_PASSKEY_LABEL)} · ${lastUse(factor)}",
                action = removeMenu(factor),
            )
    }

    if (security.canAddSignInPasskey && platform.passkeys) {
        rows +=
            ListRow(
                mark = RowMark.Icon(FormIcon.KEY),
                title = m(AccountWordingKey.SIGN_IN_PASSKEY_LABEL),
                detail = m(AccountWordingKey.SIGN_IN_PASSKEY_ADD_DETAIL),
                action =
                    RowAction.Button(
                        m(AccountWordingKey.SIGN_IN_PASSKEY_ADD_LINK),
                        FormAction.OpenChange(AccountChange.AddSignInPasskey),
                    ),
            )
    }

    for (link in data.links) {
        rows +=
            ListRow(
                mark = RowMark.Provider(AccountScreens.mark(link.kind?.rawValue ?: "oidc")),
                title = link.label,
                detail =
                    listOfNotNull(
                            link.email,
                            m(
                                AccountWordingKey.LINKED_ACCOUNTS_LINKED_ON,
                                mapOf("date" to WordValue.of(date(link.linkedAt))),
                            ),
                        )
                        .filter { it.isNotEmpty() }
                        .joinToString(" · "),
                action =
                    RowAction.Menu(
                        actions(link.label),
                        listOf(
                            MenuItem(
                                label = m(AccountWordingKey.LINKED_ACCOUNTS_UNLINK_LINK),
                                action = FormAction.OpenChange(AccountChange.Unlink(link.id)),
                                danger = true,
                            )
                        ),
                    ),
            )
    }

    if (hasReturnUrl) {
        for (provider in security.linkableSocialProviders) {
            rows +=
                ListRow(
                    mark = RowMark.Provider(AccountScreens.mark(provider.kind)),
                    title = provider.label,
                    detail = m(AccountWordingKey.LINKED_ACCOUNTS_NOT_LINKED),
                    action =
                        RowAction.Button(
                            m(AccountWordingKey.LINKED_ACCOUNTS_LINK_LINK),
                            FormAction.OpenChange(AccountChange.Link(provider.slug)),
                        ),
                )
        }
    }

    return rows
}

/**
 * Two-step verification: the empty state with the first method to set up, or the second factors,
 * the recovery codes, and the footer.
 */
private fun AccountScreens.twoStep(
    security: AccountSecurity,
    secondFactors: List<AccountFactor>,
): Block {
    if (secondFactors.isEmpty()) {
        return Block.EmptyState(
            EmptyStateBlock(
                icon = FormIcon.KEY,
                title = m(AccountWordingKey.TWO_STEP_EMPTY_TITLE),
                detail = m(AccountWordingKey.TWO_STEP_EMPTY_DETAIL),
                action =
                    if (canAddMethod(security))
                        SectionButton(
                            m(AccountWordingKey.TWO_STEP_SET_UP_FIRST),
                            FormAction.OpenChange(AccountChange.AddSecondFactor),
                            SectionButtonStyle.PRIMARY,
                            FormIcon.PLUS,
                        )
                    else null,
            )
        )
    }

    val rows =
        secondFactors
            .map { factor ->
                ListRow(
                    mark =
                        RowMark.Icon(
                            if (factor.type == AccountFactor.Type.TOTP) FormIcon.PHONE
                            else FormIcon.KEY
                        ),
                    title = factor.label,
                    badges =
                        if (factor.allowed) emptyList()
                        else
                            listOf(
                                BadgeBlock(
                                    m(AccountWordingKey.FACTORS_NOT_ALLOWED),
                                    BadgeBlock.Tone.WARNING,
                                )
                            ),
                    detail = "${factorType(factor)} · ${lastUse(factor)}",
                    action = removeMenu(factor),
                )
            }
            .toMutableList()

    rows +=
        ListRow(
            mark = RowMark.Icon(FormIcon.CODES),
            title = m(AccountWordingKey.TWO_STEP_CODES_TITLE),
            detail =
                m(
                    AccountWordingKey.TWO_STEP_CODES_DETAIL,
                    mapOf("count" to WordValue.of(security.recoveryCodesRemaining)),
                ),
            action =
                RowAction.Link(
                    m(AccountWordingKey.TWO_STEP_NEW_CODES),
                    FormAction.OpenChange(AccountChange.RegenerateCodes),
                ),
        )

    val notAllowed = secondFactors.count { !it.allowed }
    val notes = note(AccountWordingKey.TWO_STEP_FOOTER_METHODS, "count" to secondFactors.size)

    val footerNote =
        if (notAllowed > 0) {
            notes +
                NoteRun(" · ", false) +
                note(AccountWordingKey.TWO_STEP_FOOTER_NOT_ALLOWED, "count" to notAllowed)
        } else {
            notes
        }

    return Block.Rows(
        RowsBlock(
            rows = rows,
            footer =
                RowsFooter(
                    note = footerNote,
                    actions =
                        if (canAddMethod(security))
                            listOf(
                                SectionButton(
                                    m(AccountWordingKey.TWO_STEP_ADD_METHOD),
                                    FormAction.OpenChange(AccountChange.AddSecondFactor),
                                    SectionButtonStyle.SECONDARY,
                                    FormIcon.PLUS,
                                )
                            )
                        else emptyList(),
                ),
        )
    )
}

/** Where you're signed in: each session, this one marked, every other with Sign out. */
private fun AccountScreens.sessions(listed: List<AccountSession>, total: Int): RowsBlock {
    val rows = listed.map { session ->
        val name =
            DeviceNames.name(
                session.userAgent,
                m(AccountWordingKey.SESSIONS_UNKNOWN_DEVICE),
                words,
            )

        ListRow(
            mark = RowMark.Icon(DeviceNames.icon(session.userAgent)),
            title = name,
            badges =
                if (session.isCurrent) listOf(BadgeBlock(m(AccountWordingKey.SESSIONS_THIS_DEVICE)))
                else emptyList(),
            detail =
                listOfNotNull(
                        m(
                            AccountWordingKey.SESSIONS_SIGNED_IN,
                            mapOf("date" to WordValue.of(date(session.createdAt))),
                        ),
                        session.ipAddress,
                    )
                    .filter { it.isNotEmpty() }
                    .joinToString(" · "),
            action =
                if (session.isCurrent) null
                else
                    RowAction.Menu(
                        actions(name),
                        listOf(
                            MenuItem(
                                label = m(AccountWordingKey.SESSIONS_SIGN_OUT_LINK),
                                action = FormAction.SignOutSession(session.id),
                                acts = true,
                                danger = true,
                                disabled = activity != null,
                            )
                        ),
                    ),
        )
    }

    return RowsBlock(
        rows = rows,
        footer =
            RowsFooter(
                note =
                    if (total > listed.size)
                        note(
                            AccountWordingKey.SESSIONS_FOOTER_MORE,
                            "shown" to listed.size,
                            "total" to total,
                        )
                    else note(AccountWordingKey.SESSIONS_FOOTER_COUNT, "count" to listed.size),
                actions =
                    listOf(
                        SectionButton(
                            m(AccountWordingKey.SIGNED_IN_SIGN_OUT_EVERYWHERE_ELSE),
                            FormAction.OpenChange(AccountChange.SignOutEverywhere),
                            SectionButtonStyle.DANGER,
                            FormIcon.SIGN_OUT,
                        )
                    ),
            ),
    )
}

/** The trusted devices, each with Stop trusting. */
private fun AccountScreens.trusted(devices: List<TrustedDevice>): RowsBlock =
    RowsBlock(
        rows =
            devices.map { device ->
                val name =
                    DeviceNames.name(
                        device.label,
                        m(AccountWordingKey.TRUSTED_DEVICES_UNNAMED_DEVICE),
                        words,
                    )

                ListRow(
                    mark = RowMark.Icon(FormIcon.LAPTOP),
                    title = name,
                    detail =
                        m(
                            AccountWordingKey.TRUSTED_DEVICES_LAST_SEEN,
                            mapOf("date" to WordValue.of(date(device.lastSeenAt))),
                        ),
                    action =
                        RowAction.Menu(
                            actions(name),
                            listOf(
                                MenuItem(
                                    label = m(AccountWordingKey.SIGNED_IN_STOP_TRUSTING),
                                    action = FormAction.StopTrustingDevice(device.id),
                                    acts = true,
                                    danger = true,
                                    disabled = activity != null,
                                )
                            ),
                        ),
                )
            },
        footer =
            RowsFooter(
                note = note(AccountWordingKey.SIGNED_IN_FOOTER_TRUSTED, "count" to devices.size),
                actions =
                    listOf(
                        SectionButton(
                            m(AccountWordingKey.SIGNED_IN_STOP_TRUSTING_ALL),
                            FormAction.OpenChange(AccountChange.StopTrustingDevices),
                            SectionButtonStyle.SECONDARY,
                            FormIcon.SHIELD_OFF,
                        )
                    ),
            ),
    )

/** What a row's menu is called: "Pixel actions". */
private fun AccountScreens.actions(name: String): String =
    m(AccountWordingKey.TWO_STEP_ACTIONS, mapOf("name" to WordValue.of(name)))

/** A passkey's or a second factor's menu, which removes it. */
private fun AccountScreens.removeMenu(factor: AccountFactor): RowAction =
    RowAction.Menu(
        actions(factor.label),
        listOf(
            MenuItem(
                label = m(AccountWordingKey.FACTORS_REMOVE_LINK),
                action = FormAction.OpenChange(AccountChange.RemoveFactor(factor.id)),
                danger = true,
            )
        ),
    )

private fun AccountScreens.lastUse(factor: AccountFactor): String =
    factor.lastUsedAt?.let {
        m(AccountWordingKey.FACTORS_LAST_USED, mapOf("date" to WordValue.of(date(it))))
    } ?: m(AccountWordingKey.FACTORS_NEVER_USED)

/** A factor's type, by the key its type names (`factors.types.<type>`). */
private fun AccountScreens.factorType(factor: AccountFactor): String =
    words.get("authHosted.mfaManage.factors.types.${factor.type.rawValue}")
