package com.canopyio.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The colors the form draws with an accent the app sets: every state the theme derives from its own
 * button color is derived again from the app's, as the hosted pages' palette derives it, and the
 * fields' selection follows the color in use.
 */
class ResolvedThemeTest {
    private val teal = Color(0xFF0F766E)
    private val white = Color(0xFFFFFFFF)

    private fun resolved(appearance: CanopyFormAppearance): ResolvedTheme =
        ResolvedTheme(FormFixtures.theme, systemDark = false, width = 400f, appearance)

    @Test
    fun aDarkAccentIsPressedLightenedTowardWhite() {
        val theme =
            resolved(
                CanopyFormAppearance(
                    colorScheme = CanopyColorScheme.LIGHT,
                    accent = CanopyColorPair(teal),
                )
            )

        // `brandPalette("#0f766e")` gives the hover `#358c85`.
        assertEquals(Color(0xFF358C85), theme.colors.buttonPressed)
        assertNotEquals(
            hexColor(FormFixtures.theme.light.buttonHover),
            theme.colors.buttonPressed,
        )
    }

    @Test
    fun aLightAccentIsPressedDarkenedTowardBlack() {
        val theme =
            resolved(
                CanopyFormAppearance(
                    colorScheme = CanopyColorScheme.LIGHT,
                    accent = CanopyColorPair(Color(0xFF5EEAD4)),
                )
            )

        // `brandPalette("#5eead4")` gives the hover `#53cebb`.
        assertEquals(Color(0xFF53CEBB), theme.colors.buttonPressed)
    }

    @Test
    fun theLinksFocusRingAndSelectedTintsFollowTheAccentOnTheCardInUse() {
        val theme =
            resolved(
                CanopyFormAppearance(
                    colorScheme = CanopyColorScheme.LIGHT,
                    accent = CanopyColorPair(teal),
                    surface = CanopyColorPair(white),
                )
            )

        assertEquals(teal, theme.colors.button)
        assertEquals(teal, theme.colors.link)
        assertEquals(teal, theme.colors.focus)
        // The palette's tints of `#0f766e` on a white card: `#eef5f5` and `#cfe4e2`.
        assertEquals(Color(0xFFEEF5F5), theme.colors.tint)
        assertEquals(Color(0xFFCFE4E2), theme.colors.tintStrong)
    }

    @Test
    fun theTintsAreMixedWithTheAppsCard() {
        val theme =
            resolved(
                CanopyFormAppearance(
                    colorScheme = CanopyColorScheme.LIGHT,
                    accent = CanopyColorPair(teal),
                    surface = CanopyColorPair(Color(0xFFFEF3C7)),
                )
            )

        assertEquals(Color(0xFFEDEAC1), theme.colors.tint)
    }

    @Test
    fun withNoAccentEveryStateIsTheEnvironments() {
        val theme = resolved(CanopyFormAppearance(colorScheme = CanopyColorScheme.LIGHT))
        val light = FormFixtures.theme.light

        assertEquals(hexColor(light.buttonHover), theme.colors.buttonPressed)
        assertEquals(hexColor(light.tint), theme.colors.tint)
        assertEquals(hexColor(light.tintStrong), theme.colors.tintStrong)
    }

    @Test
    fun theSelectionIsDrawnInTheFocusColor() {
        val theme =
            resolved(
                CanopyFormAppearance(
                    colorScheme = CanopyColorScheme.LIGHT,
                    accent = CanopyColorPair(teal),
                )
            )

        assertEquals(teal, theme.selectionColors.handleColor)
        assertEquals(
            teal.copy(alpha = ResolvedTheme.SELECTION_OPACITY),
            theme.selectionColors.backgroundColor,
        )
    }

    @Test
    fun withNoAccentTheSelectionIsTheEnvironmentsFocusColor() {
        val theme = resolved(CanopyFormAppearance(colorScheme = CanopyColorScheme.LIGHT))

        assertEquals(hexColor(FormFixtures.theme.light.focus), theme.selectionColors.handleColor)
    }
}
