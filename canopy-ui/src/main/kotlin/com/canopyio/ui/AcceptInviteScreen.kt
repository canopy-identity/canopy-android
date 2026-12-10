package com.canopyio.ui

import com.canopyio.AcceptedInvitation
import com.canopyio.InvitationInfo

/**
 * "Accept your invitation", as `#acceptInvite`, chosen by the invitation: `activate` asks for the
 * names, the Environment's sign-up fields and a new password twice; `password_reset` for a new
 * password twice; `add_to_app` and `grant` for the person's own password, or for nothing while they
 * are signed in here as the invited address. Accept is never drawn where the API would refuse it.
 */
internal fun Screens.acceptInvite(page: AcceptInvitePage, alert: FormMessage?): ScreenContent {
    val invite = page.invite

    if (page.refusal != null || invite == null) {
        return inviteRefusal(page.refusal ?: InviteRefusal.INVALID, page.endedAt)
    }

    page.accepted?.let {
        return inviteAccepted(it)
    }

    val intent = invite.intent
    val isReset = intent == InvitationInfo.Intent.PASSWORD_RESET
    val heading =
        t(if (isReset) WordingKey.ACCEPT_INVITE_RESET_TITLE else WordingKey.ACCEPT_INVITE_TITLE)
    val context =
        if (!isReset && invite.appName.isNotEmpty())
            t(WordingKey.ACCEPT_INVITE_INVITED_TO, mapOf("app" to WordValue.of(invite.appName)))
        else null
    val summary = offerSummary(invite)
    val consent =
        if (intent == InvitationInfo.Intent.GRANT)
            invite.organizationName?.let {
                Block.Consent(t(WordingKey.ACCEPT_INVITE_CONSENT, mapOf("org" to WordValue.of(it))))
            }
        else null
    // Shown, not sent: the invitation already names the address.
    val readOnlyEmail =
        field(
            FieldKey.EMAIL,
            FieldRole.EMAIL,
            t(WordingKey.ACCEPT_INVITE_EMAIL_LABEL),
            readOnly = true,
        )
    val submit =
        Block.Button(button(t(WordingKey.ACCEPT_INVITE_SUBMIT), FormAction.AcceptInvitation))
    val shared = SharedInvite(heading, context, summary, consent, readOnlyEmail, submit)

    if (intent == InvitationInfo.Intent.GRANT || intent == InvitationInfo.Intent.ADD_TO_APP) {
        return proveItIsYou(page, invite, alert, shared)
    }

    val password =
        field(
            FieldKey.PASSWORD,
            FieldRole.NEW_PASSWORD,
            t(WordingKey.ACCEPT_INVITE_PASSWORD_LABEL),
            error =
                if (page.errorField == PasswordField.PASSWORD)
                    t(WordingKey.ACCEPT_INVITE_CHOOSE_DIFFERENT)
                else null,
            submit = FormAction.AcceptInvitation,
        )
    val confirm =
        field(
            FieldKey.CONFIRM_PASSWORD,
            FieldRole.NEW_PASSWORD,
            t(WordingKey.ACCEPT_INVITE_CONFIRM_LABEL),
            note = t(WordingKey.ACCEPT_INVITE_POLICY_HINT, policy()),
            error =
                if (page.errorField == PasswordField.CONFIRM_PASSWORD)
                    t(WordingKey.ACCEPT_INVITE_ENTER_SAME_TWICE)
                else null,
            submit = FormAction.AcceptInvitation,
        )
    // A new person is asked what the invitation's Environment asks at sign-up, the address shown
    // and not typed; a reset asks a password. Where the list places the password, both password
    // fields go there; a list without one, and a reset, ask them last.
    val asked =
        if (intent == InvitationInfo.Intent.ACTIVATE)
            askFields(
                invite.signupFields.orEmpty(),
                page.problems,
                t(WordingKey.ACCEPT_INVITE_FIRST_NAME_LABEL),
                t(WordingKey.ACCEPT_INVITE_LAST_NAME_LABEL),
                email = readOnlyEmail,
                password = password,
                confirm = confirm,
                submit = FormAction.AcceptInvitation,
            )
        else null
    val placed = asked?.blocks?.contains(Block.Field(password)) == true
    val blocks = mutableListOf<Block>()

    asked?.summary?.let { blocks += Block.ErrorSummary(it) }

    if (asked != null && summary != null) {
        blocks += summary
    }

    blocks += asked?.blocks.orEmpty()

    if (!placed) {
        blocks += listOf(Block.Field(password), Block.Field(confirm))
    }

    blocks +=
        Block.Button(
            button(
                t(
                    if (isReset) WordingKey.ACCEPT_INVITE_RESET_SUBMIT
                    else WordingKey.ACCEPT_INVITE_SUBMIT
                ),
                FormAction.AcceptInvitation,
            )
        )

    val focus =
        when (page.errorField) {
            PasswordField.CONFIRM_PASSWORD -> FocusTarget.Field(FieldKey.CONFIRM_PASSWORD)
            PasswordField.PASSWORD -> FocusTarget.Field(FieldKey.PASSWORD)
            null ->
                if (asked?.summary != null) FocusTarget.ErrorSummary
                else
                    FocusTarget.Field(
                        asked?.refused?.firstOrNull() ?: asked?.opening ?: FieldKey.PASSWORD
                    )
        }

    return ScreenContent(
        heading = heading,
        subtitle =
            t(
                if (isReset) WordingKey.ACCEPT_INVITE_SUBTITLE_PASSWORD_RESET
                else WordingKey.ACCEPT_INVITE_SUBTITLE_ACTIVATE
            ),
        context = context,
        alert = if (asked?.stray == true) genericError() else alert,
        focus = focus,
        sections = listOf(blocks),
    )
}

/** What every invitation screen for someone holding an account shares. */
private data class SharedInvite(
    val heading: String,
    val context: String?,
    val summary: Block?,
    val consent: Block?,
    val email: FieldBlock,
    val submit: Block,
)

/**
 * Someone already holding an account proves it is them. Which way is open to them decides what the
 * screen draws: nothing to type while signed in here as the invited address; Sign out while signed
 * in as someone else; their password; or, where the invitation takes no password, signing in first.
 */
private fun Screens.proveItIsYou(
    page: AcceptInvitePage,
    invite: InvitationInfo,
    alert: FormMessage?,
    shared: SharedInvite,
): ScreenContent {
    val email = WordValue.of(invite.email)
    val isGrant = invite.intent == InvitationInfo.Intent.GRANT
    // The API says whether the person signed in here is the invitee, from the token the
    // invitation was read with; absent, nobody is.
    val invitee = if (page.preferPassword) null else invite.signedInAsInvitee
    val passwordAllowed = InvitationInfo.ProofMethod.PASSWORD in invite.proofMethods

    if (invitee == true) {
        return ScreenContent(
            heading = shared.heading,
            subtitle = t(WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT_SESSION, mapOf("email" to email)),
            context = shared.context,
            alert = alert,
            sections =
                listOf(
                    listOfNotNull(
                        shared.summary,
                        Block.Field(shared.email),
                        Block.WhoLine(
                            WhoLineBlock(
                                t(WordingKey.ACCEPT_INVITE_SIGNED_IN_AS, mapOf("email" to email)),
                                FormIcon.USER,
                                ok = true,
                            )
                        ),
                        shared.consent,
                        shared.submit,
                    )
                ),
        )
    }

    if (invitee == false) {
        // The API never names who is signed in; the client knows it when the session is its own.
        val who = signedInEmail?.let {
            Block.WhoLine(
                WhoLineBlock(
                    t(
                        WordingKey.ACCEPT_INVITE_SIGNED_IN_AS_OTHER,
                        mapOf("signedIn" to WordValue.of(it), "email" to email),
                    ),
                    FormIcon.USER,
                    ok = false,
                )
            )
        }

        return ScreenContent(
            heading = shared.heading,
            subtitle = t(WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT),
            context = shared.context,
            alert = alert,
            sections =
                listOf(
                    listOfNotNull(
                        shared.summary,
                        who,
                        Block.Button(
                            button(
                                t(WordingKey.ACCEPT_INVITE_SIGN_OUT),
                                FormAction.SignOutForInvitation,
                                style = ButtonStyle.SECONDARY,
                                isMain = false,
                                icon = FormIcon.SIGN_OUT,
                            )
                        ),
                        if (passwordAllowed)
                            Block.Links(
                                listOf(
                                    link(
                                        t(WordingKey.ACCEPT_INVITE_USE_PASSWORD),
                                        FormAction.UseInvitePassword,
                                    )
                                )
                            )
                        else
                            Block.Paragraph(
                                t(
                                    WordingKey.ACCEPT_INVITE_SIGN_OUT_THEN_REOPEN,
                                    mapOf("email" to email),
                                )
                            ),
                    )
                ),
        )
    }

    if (!passwordAllowed) {
        val required =
            if (invite.requiresSso)
                invite.organizationName?.let {
                    t(
                        WordingKey.ACCEPT_INVITE_SIGN_IN_REQUIRED_SSO,
                        mapOf("org" to WordValue.of(it)),
                    )
                }
            else null

        return ScreenContent(
            heading = shared.heading,
            subtitle = t(WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT),
            context = shared.context,
            alert = alert,
            sections =
                listOf(
                    listOfNotNull(
                        shared.summary,
                        Block.WhoLine(
                            WhoLineBlock(
                                required ?: t(WordingKey.ACCEPT_INVITE_SIGN_IN_REQUIRED),
                                FormIcon.SSO,
                                ok = false,
                            )
                        ),
                        shared.consent,
                        Block.Button(
                            button(
                                t(WordingKey.ACCEPT_INVITE_SIGN_IN_TO_ACCEPT),
                                FormAction.SignInFromInvitation,
                            )
                        ),
                        Block.Paragraph(t(WordingKey.ACCEPT_INVITE_SIGN_IN_THEN_REOPEN)),
                    )
                ),
        )
    }

    val password =
        field(
            FieldKey.PASSWORD,
            FieldRole.CURRENT_PASSWORD,
            t(WordingKey.ACCEPT_INVITE_PASSWORD_LABEL),
            note = if (isGrant) t(WordingKey.ACCEPT_INVITE_EXISTING_PASSWORD_HINT) else null,
            error =
                if (page.errorField == PasswordField.PASSWORD)
                    t(WordingKey.ACCEPT_INVITE_CHECK_PASSWORD)
                else null,
            submit = FormAction.AcceptInvitation,
        )

    return ScreenContent(
        heading = shared.heading,
        subtitle =
            t(
                if (isGrant) WordingKey.ACCEPT_INVITE_SUBTITLE_GRANT
                else WordingKey.ACCEPT_INVITE_SUBTITLE_ADD_TO_APP
            ),
        context = shared.context,
        alert = alert,
        focus = FocusTarget.Field(FieldKey.PASSWORD),
        sections =
            listOf(
                listOfNotNull(
                    shared.summary,
                    Block.Field(shared.email),
                    Block.Field(password),
                    shared.consent,
                    shared.submit,
                )
            ),
    )
}

/**
 * What the invitation offers in an organization: the organization, the access, when it starts and
 * ends, and who sent it.
 */
private fun Screens.offerSummary(invite: InvitationInfo): Block? {
    val organization = invite.organizationName ?: return null
    val formats = ValueFormats(words.text.language)
    val window =
        listOfNotNull(
                startsLater(invite.effectiveFrom)?.let {
                    t(
                        WordingKey.ACCEPT_INVITE_STARTS,
                        mapOf("date" to WordValue.of(formats.inviteDate(it))),
                    )
                },
                invite.effectiveTo?.let {
                    t(
                        WordingKey.ACCEPT_INVITE_ENDS,
                        mapOf("date" to WordValue.of(formats.inviteDate(it))),
                    )
                },
            )
            .joinToString(" · ")
    val items =
        mutableListOf(
            SummaryBlock.Item(t(WordingKey.ACCEPT_INVITE_SUMMARY_ORGANIZATION), organization),
            SummaryBlock.Item(
                t(WordingKey.ACCEPT_INVITE_SUMMARY_ACCESS),
                accessLine(organization, invite.nodeName, invite.roleName),
            ),
        )

    if (window.isNotEmpty()) {
        items += SummaryBlock.Item(t(WordingKey.ACCEPT_INVITE_SUMMARY_WHEN), window)
    }

    invite.inviterName?.let {
        items += SummaryBlock.Item(t(WordingKey.ACCEPT_INVITE_SUMMARY_FROM), it)
    }

    return Block.Summary(SummaryBlock(items, t(WordingKey.ACCEPT_INVITE_SUMMARY_LABEL)))
}

/** "Agent at EU Office", "Agent at Acme", or the access with no role, as `#accessLine`. */
internal fun Screens.accessLine(organization: String?, node: String?, role: String?): String {
    if (role == null) {
        return t(WordingKey.ACCEPT_INVITE_ACCESS_NO_ROLE)
    }

    return t(
        WordingKey.ACCEPT_INVITE_ACCESS_AT,
        mapOf("role" to WordValue.of(role), "place" to WordValue.of(node ?: organization ?: "")),
    )
}

/** `value` when it is a time still to come. */
private fun Screens.startsLater(value: String?): String? {
    val date = value?.let { ValueFormats.parse(it) } ?: return null

    return if (date.after(now)) value else null
}

/**
 * Why the invitation can no longer be accepted, each reason in its own words, as `#inviteRefusal`.
 * Signing in is the way on for someone who now holds an account.
 */
internal fun Screens.inviteRefusal(refusal: InviteRefusal, endedAt: String?): ScreenContent {
    val mark = inviteRefusalMark(refusal)

    return when (refusal) {
        InviteRefusal.WINDOW_ENDED ->
            ScreenContent(
                heading = t(WordingKey.ACCEPT_INVITE_WINDOW_ENDED_TITLE),
                subtitle =
                    endedAt?.let {
                        t(
                            WordingKey.ACCEPT_INVITE_WINDOW_ENDED_BODY,
                            mapOf(
                                "date" to
                                    WordValue.of(ValueFormats(words.text.language).inviteDate(it))
                            ),
                        )
                    } ?: t(WordingKey.ACCEPT_INVITE_UNAVAILABLE_BODY),
                mark = mark,
            )
        InviteRefusal.UNAVAILABLE,
        InviteRefusal.INACTIVE ->
            ScreenContent(
                heading = t(WordingKey.ACCEPT_INVITE_UNAVAILABLE_TITLE),
                subtitle =
                    t(
                        if (refusal == InviteRefusal.INACTIVE)
                            WordingKey.ACCEPT_INVITE_INACTIVE_BODY
                        else WordingKey.ACCEPT_INVITE_UNAVAILABLE_BODY
                    ),
                mark = mark,
            )
        else -> {
            val (title, body) =
                when (refusal) {
                    InviteRefusal.EXPIRED ->
                        WordingKey.ACCEPT_INVITE_EXPIRED_TITLE to
                            WordingKey.ACCEPT_INVITE_EXPIRED_BODY
                    InviteRefusal.REVOKED ->
                        WordingKey.ACCEPT_INVITE_REVOKED_TITLE to
                            WordingKey.ACCEPT_INVITE_REVOKED_BODY
                    InviteRefusal.ACCEPTED ->
                        WordingKey.ACCEPT_INVITE_ACCEPTED_TITLE to
                            WordingKey.ACCEPT_INVITE_ACCEPTED_BODY
                    InviteRefusal.SUPERSEDED ->
                        WordingKey.ACCEPT_INVITE_SUPERSEDED_TITLE to
                            WordingKey.ACCEPT_INVITE_SUPERSEDED_BODY
                    else ->
                        WordingKey.ACCEPT_INVITE_INVALID_TITLE to
                            WordingKey.ACCEPT_INVITE_INVALID_BODY
                }

            ScreenContent(
                heading = t(title),
                subtitle = t(body),
                mark = mark,
                sections =
                    listOf(
                        if (refusal == InviteRefusal.ACCEPTED)
                            listOf(
                                Block.Links(
                                    listOf(
                                        link(
                                            t(WordingKey.COMMON_SIGN_IN),
                                            FormAction.SignInFromInvitation,
                                        )
                                    )
                                )
                            )
                        else emptyList()
                    ),
            )
        }
    }
}

/** The mark each refused invitation wears. */
internal fun inviteRefusalMark(refusal: InviteRefusal): ScreenMark =
    when (refusal) {
        InviteRefusal.EXPIRED,
        InviteRefusal.WINDOW_ENDED -> ScreenMark(FormIcon.CLOCK, ScreenMark.Tone.QUIET)
        InviteRefusal.ACCEPTED -> ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS)
        InviteRefusal.SUPERSEDED -> ScreenMark(FormIcon.MAIL, ScreenMark.Tone.QUIET)
        else -> ScreenMark(FormIcon.LOCK, ScreenMark.Tone.QUIET)
    }

/**
 * The invitation accepted, said from what accepting did, with the way on, as `#inviteAccepted`.
 * Accepting opens no session: signing in follows, with the address in.
 */
internal fun Screens.inviteAccepted(accepted: AcceptedInvitation): ScreenContent {
    val isReset = accepted.intent == AcceptedInvitation.Intent.PASSWORD_RESET
    val organization = accepted.organizationName
    val success = { key: WordingKey -> FormMessage(FormMessage.Tone.SUCCESS, t(key)) }

    if (organization == null) {
        // An Account invitation into no Environment names no application, and leaves nowhere to
        // sign in yet.
        if (accepted.appName == null && !isReset) {
            return ScreenContent(
                heading = t(WordingKey.ACCEPT_INVITE_TITLE),
                alert = success(WordingKey.ACCEPT_INVITE_SUCCESS_DIRECTORY_ONLY),
            )
        }

        return ScreenContent(
            heading =
                t(
                    if (isReset) WordingKey.ACCEPT_INVITE_RESET_TITLE
                    else WordingKey.ACCEPT_INVITE_TITLE
                ),
            alert = success(WordingKey.ACCEPT_INVITE_SUCCESS),
            sections =
                listOf(
                    listOf(
                        Block.Links(
                            listOf(
                                link(t(WordingKey.COMMON_SIGN_IN), FormAction.SignInFromInvitation)
                            )
                        )
                    )
                ),
        )
    }

    val access = accessLine(organization, accepted.nodeName, accepted.roleName)
    val exit =
        Block.Button(button(t(WordingKey.ACCEPT_INVITE_CONTINUE), FormAction.SignInFromInvitation))
    val mark = ScreenMark(FormIcon.SUCCESS, ScreenMark.Tone.SUCCESS)
    val org = mapOf("org" to WordValue.of(organization))

    if (accepted.alreadyMember) {
        return ScreenContent(
            heading = t(WordingKey.ACCEPT_INVITE_ALREADY_MEMBER_TITLE, org),
            subtitle =
                if (accepted.roleName == null) null
                else
                    t(
                        WordingKey.ACCEPT_INVITE_ALREADY_MEMBER_ACCESS,
                        mapOf("access" to WordValue.of(access)),
                    ),
            mark = mark,
            sections = listOf(listOf(exit)),
        )
    }

    val line =
        startsLater(accepted.effectiveFrom)?.let {
            t(
                WordingKey.ACCEPT_INVITE_JOINED_STARTS,
                mapOf(
                    "access" to WordValue.of(access),
                    "date" to WordValue.of(ValueFormats(words.text.language).inviteDate(it)),
                ),
            )
        } ?: t(WordingKey.ACCEPT_INVITE_JOINED_ACCESS, mapOf("access" to WordValue.of(access)))

    return ScreenContent(
        heading = t(WordingKey.ACCEPT_INVITE_JOINED_TITLE, org),
        subtitle =
            if (accepted.intent == AcceptedInvitation.Intent.GRANT)
                "$line ${t(WordingKey.ACCEPT_INVITE_JOINED_OTHERS_UNCHANGED)}"
            else line,
        mark = mark,
        sections = listOf(listOf(exit)),
    )
}
