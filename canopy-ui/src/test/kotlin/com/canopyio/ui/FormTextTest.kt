package com.canopyio.ui

import com.canopyio.CanopyError
import com.canopyio.DirectAuthBranding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words, the language and the footer, as the web form reads them. */
class FormTextTest {
    @Test
    fun everyKeyTheFormReadsIsInTheEnvironmentsText() {
        val missing =
            WordingKey.entries.filter { FormFixtures.text.texts[it.key] == null }.map { it.key }

        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun aKeyWithNoTextShowsTheKey() {
        assertEquals("no.such.key", FormFixtures.words.get("no.such.key"))
    }

    @Test
    fun placeholdersAreFilledAndUnknownOnesKept() {
        val vars = mapOf("name" to WordValue.of("Ada"))

        assertEquals("Hello Ada, {{other}}", interpolate("Hello {{name}}, {{other}}", vars))
    }

    @Test
    fun pluralsTakeTheExactCaseElseOther() {
        val text = "{days, plural, =1 {# day} other {# days}}"

        assertEquals("1 day", interpolate(text, mapOf("days" to WordValue.of(1))))
        assertEquals("3 days", interpolate(text, mapOf("days" to WordValue.of(3))))
        assertEquals(text, interpolate(text, emptyMap()))
    }

    @Test
    fun aRefusalIsWordedByItsCode() {
        val words =
            Words(
                FormFixtures.text(
                    refusals = mapOf("auth.invalid_credentials" to "Wrong address or password.")
                )
            )

        assertEquals(
            "Wrong address or password.",
            words.refusal(FormFixtures.refused("auth.invalid_credentials")).text,
        )
        assertEquals(
            words.get(WordingKey.COMMON_GENERIC_ERROR),
            words.refusal(FormFixtures.refused("nothing.known")).text,
        )
    }

    @Test
    fun tooManyAttemptsSaysTheMinutesRoundedUp() {
        val words =
            Words(
                FormFixtures.text(
                    mapOf(WordingKey.ERRORS_TOO_MANY_ATTEMPTS_BODY.key to "Wait {{minutes}}.")
                )
            )

        assertEquals("Wait 2.", words.refusal(FormFixtures.refused("rate_limited", 429, 61.0)).text)
        assertEquals("Wait 1.", words.refusal(FormFixtures.refused("rate_limited", 429, 5.0)).text)
        assertEquals("Wait 1.", words.refusal(FormFixtures.refused("rate_limited", 429)).text)
    }

    @Test
    fun anUnansweredRequestSaysTheDeviceIsOffline() {
        val flow = FormFixtures.flow()
        val message = flow.refusal(CanopyError.Unreachable("https://example.test", "offline"))

        assertEquals(FormFixtures.words.get(WordingKey.COMMON_OFFLINE), message.text)
    }

    @Test
    fun theLanguageIsTheAppsThenTheDevicesThenTheDefault() {
        val offered = listOf("en", "fr", "pt-BR")

        assertEquals("fr", chooseLanguage("fr", offered, "en", listOf("pt-BR")))
        assertEquals("pt-BR", chooseLanguage(null, offered, "en", listOf("de", "pt-br")))
        assertEquals("fr", chooseLanguage(null, offered, "en", listOf("fr-CA")))
        assertEquals("en", chooseLanguage("de", offered, "en", listOf("es")))
    }

    @Test
    fun theFooterDrawsOnlyAddressesTheApiTakes() {
        val footer =
            FormFooter.of(
                branding(
                    "support_url" to "mailto:help@example.com",
                    "terms_url" to "http://example.com/terms",
                    "privacy_url" to "https://example.com/privacy",
                    "attribution" to true,
                ),
                FormFixtures.words,
            )

        assertEquals(
            listOf("mailto:help@example.com", "https://example.com/privacy"),
            footer?.links?.map { it.url },
        )
        assertEquals(FormFixtures.words.get(WordingKey.SHELL_ATTRIBUTION), footer?.attribution)
    }

    @Test
    fun noFooterWithNothingToDraw() {
        assertNull(FormFooter.of(branding(), FormFixtures.words))
        assertTrue(FooterAddress.POLICY.admits("HTTPS://example.com/terms"))
    }

    private fun branding(vararg changes: Pair<String, Any?>): DirectAuthBranding =
        FormFixtures.config(branding = changes.toMap()).branding
}
