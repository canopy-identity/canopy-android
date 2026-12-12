package com.canopyio.ui

import com.canopyio.DirectAuthConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every state of the sign-in screen, as the web form draws it, built from the configuration. */
class LoginScreenTest {
    private val words = FormFixtures.words

    private fun t(key: WordingKey) = words.get(key)

    private fun config(vararg changes: Pair<String, Any?>): DirectAuthConfig =
        FormFixtures.config(FormFixtures.everyWay + changes.toMap())

    private fun draw(
        page: LoginPage,
        config: DirectAuthConfig = config(),
        fields: FormFields = FormFields(),
        returnUrl: Boolean = true,
        passkeys: Boolean = true,
        alert: FormMessage? = null,
        showsCancel: Boolean = false,
    ): ScreenContent {
        val flow = FormFixtures.flow(config, returnUrl, FormPlatform(passkeys, passkeys))

        return FormFixtures.screens(flow, fields, showsCancel = showsCancel)
            .describe(SignInState(SignInPage.Login(page), alert))
    }

    private val ScreenContent.buttons: List<ButtonBlock>
        get() = blocks.flatMap { block ->
            when (block) {
                is Block.Button -> listOf(block.button)
                is Block.Providers -> block.providers.buttons
                else -> emptyList()
            }
        }

    private val ScreenContent.fields: List<FieldBlock>
        get() = blocks.mapNotNull { block ->
            when (block) {
                is Block.Field -> block.field
                is Block.CodeField -> block.field
                else -> null
            }
        }

    private val ScreenContent.links: List<LinkBlock>
        get() =
            blocks.flatMap { block ->
                when (block) {
                    is Block.Links -> block.links
                    is Block.Footnote -> listOf(block.footnote.link)
                    is Block.Field -> listOfNotNull(block.field.under)
                    else -> emptyList()
                }
            } + listOfNotNull(cancel)

    @Test
    fun theFormOpensOnThePasswordWhenItIsOn() {
        assertEquals(LoginView.PASSWORD, FormFixtures.flow(config()).openingView())
        assertEquals(
            LoginView.CODE,
            FormFixtures.flow(config("password_login_enabled" to false)).openingView(),
        )
        assertEquals(
            LoginView.PROVIDERS,
            FormFixtures.flow(
                    config(
                        "password_login_enabled" to false,
                        "email_otp_login_enabled" to false,
                        "sso_login_enabled" to false,
                    )
                )
                .openingView(),
        )
        assertEquals(
            LoginView.SSO,
            FormFixtures.flow(
                    config("password_login_enabled" to false, "email_otp_login_enabled" to false)
                )
                .openingView(),
        )
    }

    @Test
    fun passwordView() {
        val content = draw(LoginPage(LoginView.PASSWORD))

        assertEquals(t(WordingKey.LOGIN_SIGN_IN_HEADING), content.heading)
        assertEquals(listOf(FieldKey.EMAIL, FieldKey.PASSWORD), content.fields.map { it.key })
        assertEquals(FieldRole.CURRENT_PASSWORD, content.fields[1].role)
        assertNotNull(content.fields[1].reveal)
        assertEquals(
            listOf(
                FormAction.SignInWithPasskey,
                FormAction.SignInWithProvider("google"),
                FormAction.SignInWithPassword,
            ),
            content.buttons.map { it.action },
        )
        assertEquals(
            listOf(
                FormAction.ShowForgotPassword,
                FormAction.ShowLogin(LoginView.CODE),
                FormAction.ShowLogin(LoginView.SSO),
                FormAction.OpenSignUp,
            ),
            content.links.map { it.action },
        )
        assertEquals(FocusTarget.Field(FieldKey.EMAIL), content.focus)
    }

    @Test
    fun passwordViewFocusesThePasswordOnceTheAddressIsTyped() {
        val content =
            draw(LoginPage(LoginView.PASSWORD), fields = FormFields(email = "ada@example.com"))

        assertEquals(FocusTarget.Field(FieldKey.PASSWORD), content.focus)
    }

    @Test
    fun codeViewAsksForTheAddress() {
        val content = draw(LoginPage(LoginView.CODE))

        assertEquals(listOf(FieldKey.EMAIL), content.fields.map { it.key })
        assertEquals(FormAction.RequestCode, content.buttons.last().action)
        assertTrue(content.links.any { it.action == FormAction.ShowLogin(LoginView.PASSWORD) })
    }

    @Test
    fun codeViewOnceSentTakesTheCode() {
        val content =
            draw(
                LoginPage(LoginView.CODE, otpSent = true),
                fields = FormFields(email = "ada@example.com"),
            )

        assertEquals(FormMessage.Tone.SUCCESS, content.alert?.tone)
        assertTrue(content.fields[0].readOnly)
        assertEquals(FieldRole.ONE_TIME_CODE, content.fields[1].role)
        assertEquals(6, content.fields[1].maxLength)
        assertEquals(
            listOf(FormAction.SubmitCode, FormAction.ResendCode),
            content.buttons.map { it.action },
        )
        assertEquals(listOf(FormAction.ChangeEmailForCode), content.links.map { it.action })
        assertEquals(FocusTarget.Field(FieldKey.CODE), content.focus)
    }

    @Test
    fun ssoViewWithItsRecoveryClosedAndOpen() {
        val closed = draw(LoginPage(LoginView.SSO))
        val open = draw(LoginPage(LoginView.SSO, ssoRecoveryOpen = true))

        assertEquals(t(WordingKey.LOGIN_WORK_EMAIL_LABEL), closed.fields[0].label)
        assertTrue(closed.links.any { it.action == FormAction.OpenSignIn })

        val drawn = { content: ScreenContent ->
            nextFields(content.drawnSections.flatten()).keys.map { it.key }
        }

        assertEquals(listOf(FieldKey.EMAIL), drawn(closed))
        assertEquals(listOf(FieldKey.EMAIL, FieldKey.EMAIL, FieldKey.CODE), drawn(open))
        assertEquals(FieldRole.RECOVERY_CODE, open.fields.last().role)
    }

    @Test
    fun ssoViewForAnAddressThatRequiresIt() {
        val content = draw(LoginPage(LoginView.SSO, ssoEmail = "ada@corp.example"))

        assertEquals(t(WordingKey.LOGIN_SSO_REQUIRED_HINT), content.fields[0].note)
        assertEquals(listOf(FormAction.UseDifferentEmail), content.links.map { it.action })
    }

    @Test
    fun ssoViewForAnAddressWithNoConnection() {
        val content = draw(LoginPage(LoginView.SSO, ssoNotFound = true))

        assertEquals(t(WordingKey.LOGIN_SSO_NOT_SET_UP), content.fields[0].error)
    }

    @Test
    fun ssoViewFocusesWorkEmailOnlyWhileItIsEmptyOrRefused() {
        val filled = FormFields(email = "ada@corp.example")

        assertEquals(FocusTarget.Field(FieldKey.EMAIL), draw(LoginPage(LoginView.SSO)).focus)
        assertEquals(
            FocusTarget.Button(FormAction.ContinueWithSso),
            draw(LoginPage(LoginView.SSO, ssoEmail = "ada@corp.example"), fields = filled).focus,
        )
        assertEquals(
            FocusTarget.Field(FieldKey.EMAIL),
            draw(LoginPage(LoginView.SSO, ssoNotFound = true), fields = filled).focus,
        )
        assertEquals(
            FocusTarget.Field(FieldKey.CODE),
            draw(LoginPage(LoginView.SSO, ssoRecoveryOpen = true), fields = filled).focus,
        )
    }

    @Test
    fun providersViewOffersTheButtonsAndSignUp() {
        val content =
            draw(
                LoginPage(LoginView.PROVIDERS),
                config(
                    "password_login_enabled" to false,
                    "email_otp_login_enabled" to false,
                    "sso_login_enabled" to false,
                ),
            )

        assertTrue(content.fields.isEmpty())
        assertEquals(
            listOf(FormAction.SignInWithPasskey, FormAction.SignInWithProvider("google")),
            content.buttons.map { it.action },
        )
        assertEquals(ProviderMark.GOOGLE, content.buttons[1].mark)
    }

    @Test
    fun noPasskeyWhereTheDeviceOrAppCannotUseOne() {
        val noDevice = draw(LoginPage(LoginView.PASSWORD), passkeys = false)
        val noApp =
            draw(LoginPage(LoginView.PASSWORD), config("native_passkeys_available" to false))

        assertFalse(noDevice.buttons.any { it.action == FormAction.SignInWithPasskey })
        assertFalse(noApp.buttons.any { it.action == FormAction.SignInWithPasskey })
    }

    @Test
    fun noSocialOrSsoWithoutAReturnAddress() {
        val content = draw(LoginPage(LoginView.PASSWORD), returnUrl = false)

        assertFalse(content.buttons.any { it.action is FormAction.SignInWithProvider })
        assertFalse(content.links.any { it.action == FormAction.ShowLogin(LoginView.SSO) })
    }

    @Test
    fun nothingToSignInWith() {
        val content =
            draw(
                LoginPage(LoginView.SSO),
                config(
                    "password_login_enabled" to false,
                    "email_otp_login_enabled" to false,
                    "passkey_login_enabled" to false,
                    "sso_login_enabled" to false,
                    "social_providers" to emptyList<Any>(),
                ),
            )

        assertEquals(t(WordingKey.LOGIN_UNAVAILABLE), content.alert?.text)
        assertTrue(content.drawnSections.isEmpty())
    }

    @Test
    fun passwordlessSignUpIsTheCodeView() {
        val flow = FormFixtures.flow(config("password_login_enabled" to false))
        val opening = flow.opening(CanopySignInStart.SignUp)
        val page = (opening.page as SignInPage.Login).page
        val content = draw(page, config("password_login_enabled" to false))

        assertTrue(page.signupView)
        assertEquals(t(WordingKey.LOGIN_SIGNUP_HEADING), content.heading)
        assertEquals(FormAction.OpenSignIn, content.links.last().action)
    }

    @Test
    fun signUpWithoutSelfSignUpIsUnavailable() {
        val opening =
            FormFixtures.flow(config("allow_self_signup" to false))
                .opening(CanopySignInStart.SignUp)

        assertEquals(SignInPage.Register(RegisterPage(unavailable = true)), opening.page)
    }

    @Test
    fun cancelOnlyWhenTheAppAsks() {
        assertNull(draw(LoginPage(LoginView.PASSWORD)).cancel)
        assertEquals(
            FormAction.Cancel,
            draw(LoginPage(LoginView.PASSWORD), showsCancel = true).cancel?.action,
        )
    }

    @Test
    fun theAlertIsKept() {
        val alert = FormMessage(FormMessage.Tone.ERROR, "No.")

        assertEquals(alert, draw(LoginPage(LoginView.PASSWORD), alert = alert).alert)
    }

    @Test
    fun aBusyButtonSaysWhatItIsDoing() {
        val flow = FormFixtures.flow(config())
        val content =
            FormFixtures.screens(flow, activity = Activity(FormAction.SignInWithPassword))
                .describe(SignInState(SignInPage.Login(LoginPage(LoginView.PASSWORD))))
        val busy = content.buttons.first { it.action == FormAction.SignInWithPassword }

        assertTrue(busy.busy)
        assertTrue(content.buttons.filter { it !== busy }.all { it.disabled })
    }

    @Test
    fun theEmailFieldsReturnKeyMovesToThePassword() {
        val content = draw(LoginPage(LoginView.PASSWORD))
        val next = nextFields(content.drawnSections.flatten())

        assertEquals(FieldKey.PASSWORD, next[content.fields[0]])
        assertNull(next[content.fields[1]])
    }
}
