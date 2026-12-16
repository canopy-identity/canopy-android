package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The debug catalog lists each state under the name the iOS catalog gives it, the sign-in form's
 * then the account form's, so one name opens the same screen on both phones, and draws no sentence
 * with a placeholder left in it.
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

    private val catalog =
        SignInCatalog(
            FormFixtures.configJson(),
            FormFixtures.text.toJson().toString(),
            FormFixtures.theme.toJson().toString(),
            accountJson = AccountCatalogTest.WORDS.text.toJson().toString(),
        )

    @Test
    fun theCatalogListsTheAccountGroupsAfterTheSignInOnesThenTheLoads() {
        val signIn = entries.map { it.id.substringBefore('/') }.distinct()

        assertEquals(
            signIn + AccountCatalogStates.GROUPS + "load",
            catalog.groups.map { it.first },
        )
    }

    @Test
    fun theAccountLoadsCarryTheIosNames() {
        val loads = catalog.groups.first { it.first == "load" }.second.map { it.id }

        assertEquals(
            listOf(
                "load/loading",
                "load/failed",
                "load/failed-no-cancel",
                "load/failed-footer",
                "load/failed-unthemed",
                "load/failed-unthemed-no-cancel",
                "load/account-failed",
                "load/account-failed-plain",
            ),
            loads,
        )
    }

    @Test
    fun theFailedLoadsDrawCancelAndTheFooterAsTheirNamesSay() {
        val failed =
            catalog.groups
                .first { it.first == "load" }
                .second
                .filterIsInstance<CatalogEntry.Failed>()
                .associateBy { it.id }

        for ((id, entry) in failed) {
            val content = catalog.failure(entry, FormFixtures.words).content(entry.showsCancel)

            assertEquals(
                id,
                !id.endsWith("-no-cancel") && id != "load/failed-footer",
                content.cancel != null,
            )
        }

        val footer =
            catalog.failure(failed.getValue("load/failed-footer"), FormFixtures.words).footer

        assertEquals(3, footer?.links?.size)
        assertTrue(footer?.attribution != null)
    }

    @Test
    fun noAccountSentenceKeepsAPlaceholder() {
        for ((_, group) in catalog.groups) {
            for (entry in group) {
                val drawn =
                    when (entry) {
                        is CatalogEntry.Account -> entry.entry.content().toString()
                        is CatalogEntry.AccountFailed -> entry.failure.content(false).toString()
                        else -> ""
                    }

                assertFalse(entry.id, drawn.contains("{{"))
            }
        }
    }
}
