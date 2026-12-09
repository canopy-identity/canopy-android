package com.canopyio.ui

import com.canopyio.SsoRoute

/** The ways in an address's organization allows, as the email lookup found them. */
internal data class Narrowing(
    /** The sign-in methods the organization allows, by the names its policy uses. */
    val allowed: List<String>,
    /** Whether the address has a single sign-on connection. */
    val ssoAvailable: Boolean,
    /** The way on screen was ruled out: the screen says so and offers "Use a different email". */
    val ruledOutShown: Boolean = false,
) {
    /**
     * Whether `way` stays offered. Single sign-on stays offered to an address with no connection:
     * its step answers for the address typed there.
     */
    fun allows(way: String): Boolean = allowed.contains(way) || (way == "sso" && !ssoAvailable)
}

/**
 * What an organization's allowed ways do to the sign-in screen: the state it moves to, the address
 * it keeps, and whether that is a screen drawn anew (which looks the address up again) rather than
 * the same one with ways hidden.
 */
internal data class AllowedWaysOutcome(
    val state: SignInState,
    val email: String?,
    val redrawn: Boolean,
)

/**
 * What the lookup's answer does to the sign-in screen at `state`, as `#applyAllowedMethods`: single
 * sign-on alone, with a connection, opens its step with the address; otherwise every way the
 * organization rules out is hidden, and when that is the way on screen, the screen says so
 * (`#narrow`). `null` when the answer names no allowed ways, which changes nothing.
 */
internal fun Screens.applyAllowedMethods(
    route: SsoRoute,
    email: String,
    state: SignInState,
): AllowedWaysOutcome? {
    val allowed = route.allowedMethods ?: return null
    val login = state.page as? SignInPage.Login ?: return null
    val ssoOnly = allowed.isNotEmpty() && allowed.all { it == "sso" }

    if (ssoOnly && route.ssoAvailable) {
        val next =
            if (ways.sso) {
                SignInState(SignInPage.Login(LoginPage(LoginView.SSO, ssoEmail = email)))
            } else {
                flow.opening(CanopySignInStart.SignIn)
            }

        return AllowedWaysOutcome(next, email, redrawn = true)
    }

    val narrowing = Narrowing(allowed, route.ssoAvailable)
    val page = login.page.copy(narrowing = narrowing)
    val shown = shownWay(page)

    if (shown != null && !narrowing.allows(shown)) {
        return narrow(page, state.alert, email)
    }

    return AllowedWaysOutcome(
        SignInState(SignInPage.Login(page), state.alert),
        null,
        redrawn = false,
    )
}

/** The way of the form on screen: the password form, or the form that asks for a code. */
private fun Screens.shownWay(page: LoginPage): String? {
    if (ways.none) {
        return null
    }

    return when {
        page.view == LoginView.PASSWORD -> "password"
        page.view == LoginView.CODE && !page.otpSent -> "email_otp"
        else -> null
    }
}

/**
 * The form on screen is ruled out, as `#narrow`: say so, naming the ways left on the screen, and
 * show the way back for another address. With none left here but one on the opening view, open that
 * with the address.
 */
private fun Screens.narrow(
    page: LoginPage,
    alert: FormMessage?,
    email: String,
): AllowedWaysOutcome {
    val narrowing =
        page.narrowing
            ?: return AllowedWaysOutcome(SignInState(SignInPage.Login(page), alert), null, false)
    val passwordlessSignup = !config.passwordLoginEnabled && page.signupView
    val offered = wayNames(passwordlessSignup)
    val drawn =
        loginPieces(page.copy(narrowing = null))
            .first
            .flatMap { (it as? LoginPiece.Blocks)?.ways ?: emptyList() }
            .toSet()
    val showing = drawn.filter { narrowing.allows(it) }.toSet()
    val names =
        offered
            .filter { narrowing.allowed.contains(it.first) && showing.contains(it.first) }
            .map { it.second }
    val elsewhere = offered.any {
        narrowing.allowed.contains(it.first) && !drawn.contains(it.first)
    }
    val offersProviders = ways.social || (ways.passkey && !passwordlessSignup)

    if (names.isEmpty() && elsewhere && offersProviders && !opensOnProviders(page)) {
        return AllowedWaysOutcome(flow.opening(CanopySignInStart.SignIn), email, redrawn = true)
    }

    val said = page.copy(narrowing = narrowing.copy(ruledOutShown = true))
    val text =
        if (names.isEmpty()) {
            t(WordingKey.REFUSALS_NO_METHOD_ALLOWED)
        } else {
            t(
                WordingKey.REFUSALS_METHOD_NOT_ALLOWED_USE,
                mapOf("methods" to WordValue.of(orListOf(names))),
            )
        }

    return AllowedWaysOutcome(
        SignInState(SignInPage.Login(said), FormMessage(FormMessage.Tone.ERROR, text)),
        email,
        redrawn = false,
    )
}

/**
 * Each way in the screen offers, as its sign-in method and the name a sentence calls it by, in the
 * order the sentence lists them.
 */
internal fun Screens.wayNames(passwordlessSignup: Boolean): List<Pair<String, String>> {
    val names = mutableListOf<Pair<String, String>>()

    if (ways.password) {
        names.add("password" to t(WordingKey.LOGIN_WAYS_PASSWORD))
    }

    if (ways.emailCode) {
        names.add("email_otp" to t(WordingKey.LOGIN_WAYS_EMAIL_OTP))
    }

    if (ways.passkey && !passwordlessSignup) {
        names.add("passkey" to t(WordingKey.LOGIN_WAYS_PASSKEY))
    }

    if (ways.social) {
        for (provider in config.socialProviders) {
            names.add(way(provider) to provider.displayName)
        }
    }

    if (ways.sso) {
        names.add("sso" to t(WordingKey.LOGIN_WAYS_SSO))
    }

    return names
}

/** `names` as one "or" list in the form's language. */
internal fun Screens.orListOf(names: List<String>): String =
    Formats(words.text.language, t(WordingKey.LOGIN_OR)).orList(names)
