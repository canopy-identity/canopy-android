package com.canopyio.ui

import com.canopyio.SocialProvider

/**
 * One part of the sign-in screen before the dividers are tidied: blocks that offer the ways in
 * named (none for a part that offers no way), drawn as one part of the screen; or an "or" divider
 * between two of them, drawn as a part of its own, or, `heading` the next part, as the first block
 * of the other ways' links.
 */
internal sealed class LoginPiece {
    data class Blocks(val blocks: List<Block>, val ways: List<String>) : LoginPiece()

    data class Or(val divider: Block, val heading: Boolean = false) : LoginPiece()
}

/**
 * The sign-in screen, as the web form's `#login` draws it: the opening view the configuration picks
 * (password, emailed code, single sign-on or the providers), the passkey and provider buttons above
 * it on the view it opens on, the other ways in as links, and the sign-up footnote.
 */
internal fun Screens.login(page: LoginPage, alert: FormMessage?): ScreenContent {
    val passwordlessSignup = !config.passwordLoginEnabled && page.signupView
    val (pieces, focus) = loginPieces(page)
    var shown = alert

    if (ways.none) {
        shown = FormMessage(FormMessage.Tone.ERROR, t(WordingKey.LOGIN_UNAVAILABLE))
    } else if (shown == null && page.otpSent) {
        shown = FormMessage(FormMessage.Tone.SUCCESS, t(WordingKey.LOGIN_CODE_SENT))
    }

    return ScreenContent(
        heading =
            t(
                if (passwordlessSignup) WordingKey.LOGIN_SIGNUP_HEADING
                else WordingKey.LOGIN_SIGN_IN_HEADING
            ),
        subtitle =
            t(
                if (passwordlessSignup) WordingKey.LOGIN_SIGNUP_SUBTITLE
                else WordingKey.LOGIN_SIGN_IN_SUBTITLE
            ),
        alert = shown,
        focus = focus,
        sections = tidy(pieces),
    )
}

/**
 * The sign-in screen's parts, each way the organization rules out left out, and what takes focus.
 */
internal fun Screens.loginPieces(page: LoginPage): Pair<List<LoginPiece>, FocusTarget?> {
    val passwordless = !config.passwordLoginEnabled
    val passwordlessSignup = passwordless && page.signupView
    val narrowing = page.narrowing
    val shows = { way: String -> narrowing?.allows(way) ?: true }
    val codeLink =
        if (config.emailOtpLoginEnabled) {
            link(t(WordingKey.LOGIN_SIGN_IN_WITH_CODE), FormAction.ShowLogin(LoginView.CODE)) to
                "email_otp"
        } else {
            null
        }
    val passwordLink =
        if (passwordless) {
            null
        } else {
            link(
                t(WordingKey.LOGIN_USE_PASSWORD_INSTEAD),
                FormAction.ShowLogin(LoginView.PASSWORD),
            ) to "password"
        }
    val ssoLink =
        if (ways.sso)
            link(t(WordingKey.LOGIN_SIGN_IN_WITH_SSO), FormAction.ShowLogin(LoginView.SSO)) to "sso"
        else null
    // The way back to every way in, for someone with another address: only once the ways are
    // narrowed to one address's organization and the way on screen was ruled out.
    val differentEmail =
        if (narrowing?.ruledOutShown == true) {
            link(t(WordingKey.LOGIN_USE_DIFFERENT_EMAIL), FormAction.UseDifferentEmail)
        } else {
            null
        }
    val otherWays = { others: List<Pair<LinkBlock, String>?>, or: Boolean ->
        val present = others.filterNotNull()
        val showing = present.filter { shows(it.second) }
        val links = showing.map { it.first } + listOfNotNull(differentEmail)
        val pieces = mutableListOf<LoginPiece>()

        // The divider and the links are one group (`data-hp-ways`), as the web form draws them.
        if (or && present.isNotEmpty()) {
            pieces.add(LoginPiece.Or(Block.Divider(t(WordingKey.LOGIN_OR)), heading = true))
        }

        if (links.isNotEmpty()) {
            pieces.add(LoginPiece.Blocks(listOf(Block.Links(links)), showing.map { it.second }))
        }

        pieces.toList()
    }
    val way = { blocks: List<Block>, name: String ->
        if (shows(name)) listOf<LoginPiece>(LoginPiece.Blocks(blocks, listOf(name)))
        else emptyList()
    }
    val signupFootnote: List<LoginPiece> =
        if (!config.allowSelfSignup) {
            emptyList()
        } else {
            val footnote =
                if (page.signupView) {
                    FootnoteBlock(
                        t(WordingKey.LOGIN_HAVE_ACCOUNT),
                        link(t(WordingKey.LOGIN_SIGN_IN_LINK), FormAction.OpenSignIn),
                    )
                } else {
                    FootnoteBlock(
                        t(WordingKey.LOGIN_NO_ACCOUNT),
                        link(t(WordingKey.LOGIN_CREATE_ACCOUNT), FormAction.OpenSignUp),
                    )
                }

            listOf(LoginPiece.Blocks(listOf(Block.Footnote(footnote)), emptyList()))
        }
    var focus: FocusTarget? = null
    var viewPieces: List<LoginPiece>

    when (page.view) {
        LoginView.PASSWORD -> {
            val email =
                field(
                    FieldKey.EMAIL,
                    FieldRole.USERNAME,
                    t(WordingKey.LOGIN_EMAIL_LABEL),
                    submit = FormAction.SignInWithPassword,
                )
            val password =
                field(
                    FieldKey.PASSWORD,
                    FieldRole.CURRENT_PASSWORD,
                    t(WordingKey.LOGIN_PASSWORD_LABEL),
                    under =
                        link(t(WordingKey.LOGIN_FORGOT_PASSWORD), FormAction.ShowForgotPassword),
                    submit = FormAction.SignInWithPassword,
                )

            focus =
                FocusTarget.Field(if (fields.email.isEmpty()) FieldKey.EMAIL else FieldKey.PASSWORD)
            viewPieces =
                way(
                    listOf(
                        Block.Field(email),
                        Block.Field(password),
                        Block.Button(
                            button(
                                t(WordingKey.LOGIN_SIGN_IN_BUTTON),
                                FormAction.SignInWithPassword,
                            )
                        ),
                    ),
                    "password",
                ) + otherWays(listOf(codeLink, ssoLink), true) + signupFootnote
        }
        LoginView.CODE -> {
            val (pieces, target) =
                codeView(page, otherWays(listOf(passwordLink, ssoLink), false), way)

            focus = target
            viewPieces = pieces + if (page.otpSent) emptyList() else signupFootnote
        }
        LoginView.SSO -> {
            val (pieces, target) = ssoView(page, way)

            focus = target
            viewPieces = pieces
        }
        LoginView.PROVIDERS -> viewPieces = signupFootnote
    }

    // The provider buttons show on the view the form opens on, not on a step the person chose
    // from it or one a form led to.
    val providers = if (opensOnProviders(page)) providerButtons(passwordlessSignup, shows) else null
    val providerPieces =
        providers?.let {
            listOf<LoginPiece>(LoginPiece.Blocks(listOf(Block.Providers(it.first)), it.second))
        } ?: emptyList()

    if (ways.none) {
        return emptyList<LoginPiece>() to focus
    }

    if (providers != null && page.view != LoginView.PROVIDERS) {
        return providerPieces + LoginPiece.Or(Block.Divider(t(WordingKey.LOGIN_OR))) + viewPieces to
            focus
    }

    return providerPieces + viewPieces to focus
}

/**
 * The emailed-code view, as `#codeView`: the address and "Email me a code", then, once it is sent,
 * the address read-only, the code and the way to send it again.
 */
private fun Screens.codeView(
    page: LoginPage,
    others: List<LoginPiece>,
    way: (List<Block>, String) -> List<LoginPiece>,
): Pair<List<LoginPiece>, FocusTarget?> {
    if (page.otpSent) {
        val email =
            field(
                FieldKey.EMAIL,
                FieldRole.USERNAME,
                t(WordingKey.LOGIN_EMAIL_LABEL),
                readOnly = true,
            )
        val code =
            field(
                FieldKey.CODE,
                FieldRole.ONE_TIME_CODE,
                t(WordingKey.LOGIN_SIGN_IN_CODE_LABEL),
                hint = t(WordingKey.LOGIN_SIGN_IN_CODE_HINT),
                maxLength = 6,
                submit = FormAction.SubmitCode,
            )

        // The code, sending it again and another address are three forms, as `#codeView` draws
        // them.
        return listOf<LoginPiece>(
            LoginPiece.Blocks(
                listOf(
                    Block.Field(email),
                    Block.CodeField(code),
                    Block.Button(
                        button(t(WordingKey.LOGIN_VERIFY_AND_SIGN_IN), FormAction.SubmitCode)
                    ),
                ),
                emptyList(),
            ),
            LoginPiece.Blocks(
                listOf(
                    Block.Button(
                        button(
                            t(WordingKey.LOGIN_RESEND_CODE),
                            FormAction.ResendCode,
                            style = ButtonStyle.SECONDARY,
                            isMain = false,
                        )
                    )
                ),
                emptyList(),
            ),
            LoginPiece.Blocks(
                listOf(
                    Block.Links(
                        listOf(
                            link(
                                t(WordingKey.LOGIN_USE_DIFFERENT_EMAIL),
                                FormAction.ChangeEmailForCode,
                            )
                        )
                    )
                ),
                emptyList(),
            ),
        ) to FocusTarget.Field(FieldKey.CODE)
    }

    val email =
        field(
            FieldKey.EMAIL,
            FieldRole.USERNAME,
            t(WordingKey.LOGIN_EMAIL_LABEL),
            submit = FormAction.RequestCode,
        )

    return way(
        listOf(
            Block.Field(email),
            Block.Button(button(t(WordingKey.LOGIN_EMAIL_ME_A_CODE), FormAction.RequestCode)),
        ),
        "email_otp",
    ) + others to FocusTarget.Field(FieldKey.EMAIL)
}

/**
 * The single sign-on view, as `#ssoView`: the work email and Continue, and the recovery code an
 * administrator signs in with while single sign-on is down.
 */
private fun Screens.ssoView(
    page: LoginPage,
    way: (List<Block>, String) -> List<LoginPiece>,
): Pair<List<LoginPiece>, FocusTarget?> {
    val required = page.ssoEmail != null
    val hasOtherWays = config.passwordLoginEnabled || config.emailOtpLoginEnabled
    val notFound =
        if (page.ssoNotFound) {
            t(
                if (required) WordingKey.LOGIN_SSO_REQUIRED_UNAVAILABLE
                else WordingKey.LOGIN_SSO_NOT_SET_UP
            )
        } else {
            null
        }
    val email =
        field(
            FieldKey.EMAIL,
            FieldRole.USERNAME,
            t(WordingKey.LOGIN_WORK_EMAIL_LABEL),
            placeholder = t(WordingKey.LOGIN_WORK_EMAIL_PLACEHOLDER),
            note =
                if (notFound == null && required) t(WordingKey.LOGIN_SSO_REQUIRED_HINT) else null,
            error = notFound,
            submit = FormAction.ContinueWithSso,
        )
    val recovery =
        DisclosureBlock(
            title = t(WordingKey.LOGIN_SSO_RECOVERY_TOGGLE),
            isOpen = page.ssoRecoveryOpen,
            toggle = FormAction.ToggleSsoRecovery,
            blocks =
                listOf(
                    Block.Paragraph(t(WordingKey.LOGIN_SSO_RECOVERY_HINT)),
                    Block.Field(
                        field(
                            FieldKey.EMAIL,
                            FieldRole.USERNAME,
                            t(WordingKey.LOGIN_EMAIL_LABEL),
                            submit = FormAction.SignInWithSsoRecoveryCode,
                        )
                    ),
                    Block.CodeField(
                        field(
                            FieldKey.CODE,
                            FieldRole.RECOVERY_CODE,
                            t(WordingKey.LOGIN_SSO_RECOVERY_CODE_LABEL),
                            submit = FormAction.SignInWithSsoRecoveryCode,
                        )
                    ),
                    Block.Button(
                        button(
                            t(WordingKey.LOGIN_SSO_RECOVERY_SUBMIT),
                            FormAction.SignInWithSsoRecoveryCode,
                            isMain = false,
                        )
                    ),
                ),
        )
    val links =
        listOfNotNull(
            if (hasOtherWays && !required)
                link(t(WordingKey.LOGIN_USE_ANOTHER_WAY), FormAction.OpenSignIn)
            else null,
            if (required)
                link(t(WordingKey.LOGIN_USE_DIFFERENT_EMAIL), FormAction.UseDifferentEmail)
            else null,
        )

    // An address already filled in, by the lookup or a refused password, is not typed again: focus
    // goes to the button, so whatever the person types next (often the password they were about
    // to type) lands in no field, never shown in the plain-text Work email.
    val focus =
        when {
            page.ssoRecoveryOpen -> FocusTarget.Field(FieldKey.CODE)
            fields.email.isEmpty() || notFound != null -> FocusTarget.Field(FieldKey.EMAIL)
            else -> FocusTarget.Button(FormAction.ContinueWithSso)
        }

    return way(
        listOf(
            Block.Field(email),
            Block.Button(button(t(WordingKey.LOGIN_CONTINUE_WITH_SSO), FormAction.ContinueWithSso)),
        ),
        "sso",
    ) +
        LoginPiece.Blocks(
            listOf<Block>(Block.Disclosure(recovery)) +
                if (links.isEmpty()) emptyList() else listOf(Block.Links(links)),
            emptyList(),
        ) to focus
}

/**
 * The passkey and provider buttons the opening view leads with, as `#providerButtons`, and the ways
 * they offer; each way `shows` rules out is left out. `null` when there are none.
 */
internal fun Screens.providerButtons(
    passwordlessSignup: Boolean,
    shows: (String) -> Boolean = { true },
): Pair<ProvidersBlock, List<String>>? {
    val buttons = mutableListOf<Pair<ButtonBlock, String>>()

    // A first passkey is added after signing in another way, so signing up offers none.
    if (ways.passkey && !passwordlessSignup) {
        buttons.add(
            button(
                t(WordingKey.LOGIN_SIGN_IN_WITH_PASSKEY),
                FormAction.SignInWithPasskey,
                style = ButtonStyle.SOCIAL,
                isMain = false,
                mark = ProviderMark.PASSKEY,
            ) to "passkey"
        )
    }

    if (ways.social) {
        for (provider in config.socialProviders) {
            buttons.add(
                button(
                    t(
                        WordingKey.LOGIN_CONTINUE_WITH_PROVIDER,
                        mapOf("name" to WordValue.of(provider.displayName)),
                    ),
                    FormAction.SignInWithProvider(provider.slug),
                    style = ButtonStyle.SOCIAL,
                    isMain = false,
                    mark = providerMark(provider.kind),
                ) to way(provider)
            )
        }
    }

    val showing = buttons.filter { shows(it.second) }

    if (showing.isEmpty()) {
        return null
    }

    return ProvidersBlock(showing.map { it.first }, t(WordingKey.LOGIN_SOCIAL_GROUP_LABEL)) to
        showing.map { it.second }
}

/**
 * Whether the passkey and provider buttons show: on the view the form opens on, not on a step the
 * person chose from it or one a form led to.
 */
internal fun Screens.opensOnProviders(page: LoginPage): Boolean =
    (ways.social || ways.passkey) &&
        page.view == flow.openingView() &&
        !page.otpSent &&
        page.ssoEmail == null &&
        !page.ssoRecoveryOpen

/**
 * A provider's mark: its own for the providers Canopy knows, the generic one for a custom provider.
 */
internal fun providerMark(kind: SocialProvider.Kind): ProviderMark =
    when (kind) {
        SocialProvider.Kind.GOOGLE -> ProviderMark.GOOGLE
        SocialProvider.Kind.GITHUB -> ProviderMark.GITHUB
        SocialProvider.Kind.MICROSOFT -> ProviderMark.MICROSOFT
        SocialProvider.Kind.APPLE -> ProviderMark.APPLE
        else -> ProviderMark.GENERIC
    }

/** A social provider's sign-in method, as an organization's policy names it. */
internal fun way(provider: SocialProvider): String =
    if (provider.kind == SocialProvider.Kind.OIDC) "oidc:${provider.slug}"
    else provider.kind.rawValue

/**
 * The parts drawn: a part that offers ways only while one of them shows, and a divider only between
 * two shown ways, as `#tidy` leaves them. A divider that heads the next part is drawn in it; any
 * other is a part of its own.
 */
internal fun tidy(pieces: List<LoginPiece>): List<List<Block>> {
    val sections = mutableListOf<List<Block>>()
    var heading: Block? = null
    var wayBefore = false

    for ((index, piece) in pieces.withIndex()) {
        when (piece) {
            is LoginPiece.Blocks -> {
                sections.add(listOfNotNull(heading) + piece.blocks)
                heading = null
                wayBefore = wayBefore || piece.ways.isNotEmpty()
            }
            is LoginPiece.Or -> {
                val later = pieces.drop(index + 1)
                val wayAfter = later.any { it is LoginPiece.Blocks && it.ways.isNotEmpty() }

                if (!wayBefore || !wayAfter) {
                    continue
                }

                wayBefore = false

                if (piece.heading && later.firstOrNull() is LoginPiece.Blocks) {
                    heading = piece.divider
                } else {
                    sections.add(listOf(piece.divider))
                }
            }
        }
    }

    return sections
}
