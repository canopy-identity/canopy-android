package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The debug catalog lists each state under the name the iOS catalog gives it, so one name opens the
 * same screen on both phones, and draws no sentence with a placeholder left in it.
 */
class CatalogTest {
    private val entries =
        CatalogStates(org.json.JSONObject(FormFixtures.configJson()), FormFixtures.words).build()

    @Test
    fun everyStateIsNamedAsTheIosCatalogNamesIt() {
        for (entry in entries) {
            assertEquals(entry.id, catalogStateName(entry.state), entry.id.substringBefore('~'))
        }
    }

    @Test
    fun noTwoStatesShareAName() {
        val ids = entries.map { it.id }

        assertEquals(
            ids.groupBy { it }.filter { it.value.size > 1 }.keys.toString(),
            ids.size,
            ids.toSet().size,
        )
    }

    @Test
    fun theGroupsAreTheIosGroupsInOrder() {
        assertEquals(
            listOf(
                "sign-in",
                "sign-up",
                "verify",
                "reset",
                "second-factor",
                "set-up",
                "profile",
                "invitation",
                "signed-in",
            ),
            entries.map { it.id.substringBefore('/') }.distinct(),
        )
    }

    @Test
    fun theSignInStatesCarryTheIosNames() {
        val ids = entries.map { it.id }.toSet()

        for (id in
            listOf(
                "sign-in/login-password",
                "sign-in/login-password~every-way",
                "sign-in/login-password~footer",
                "sign-in/login-password~busy",
                "sign-in/login-password-alert-error",
                "sign-in/login-password-alert-success",
                "sign-in/login-password-invalid",
                "sign-in/login-password-narrowed",
                "sign-in/login-password-narrowed-ruled-out-alert-error",
                "sign-in/login-code",
                "sign-in/login-code-sent",
                "sign-in/login-providers",
                "sign-in/login-sso",
                "sign-in/login-sso~checking",
                "sign-in/login-sso-required-recovery",
            )) {
            assertTrue(id, id in ids)
        }
    }

    @Test
    fun noSentenceKeepsAPlaceholder() {
        for (entry in entries) {
            val flow =
                SignInFlow(entry.config!!, FormFixtures.words, FormPlatform(true, true), true)
            val screens =
                Screens(
                    flow,
                    entry.fields,
                    entry.activity,
                    entry.showsCancel,
                    entry.signedInEmail,
                    entry.now ?: CatalogStates.NOW,
                )
            val content = screens.marked(screens.describe(entry.state), entry.state.invalid)

            assertFalse(entry.id, entry.state.alert?.text.orEmpty().contains("{{"))
            assertFalse(entry.id, content.toString().contains("{{"))
        }
    }
}
