package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A button's, a link's, a method row's or a heading's words at the largest text size: they wrap
 * between words, and a word wider than the space shrinks the words until it fits, never breaking
 * inside it; a tab's label stays whole on its one line, shrinking as far as it must. The words are
 * measured here in a face that draws every letter a square of its size, as the view measures them
 * in the real face.
 */
class WholeWordsTest {
    /** A button's words at the default text size, in pixels at a density of 1. */
    private val size = 15f

    /** Android's largest text size: twice the default. */
    private val largest = 2f

    /** The space a button's words have, inside its padding. */
    private val space = 180f

    /** How wide [word] is in the square face at [textSize]. */
    private fun width(word: String, textSize: Float): Float = word.length * textSize

    /** How wide the longest word of [label] is at [textSize]. */
    private fun longest(label: String, textSize: Float): Float =
        label.split(' ').maxOf { width(it, textSize) }

    /** The scale [label] is set at in [space] at [textSize]. */
    private fun scale(label: String, textSize: Float): Float =
        WholeWords.scale(space) { longest(label, textSize * it) }

    @Test
    fun aWordWiderThanItsButtonShrinksToStayOnOneLine() {
        val scale = scale("Continue", size * largest)

        // 240 pixels of word in 180: set at 0.75 of its size, it is 180 wide and stays whole.
        assertEquals(0.75f, scale)
        assertTrue(longest("Continue", size * largest * scale) <= space)
        assertTrue(scale > Stylesheet.Button.LEAST_SCALE)
    }

    @Test
    fun wordsThatEachFitWrapBetweenThemAtTheirSize() {
        // "Use a code" is 300 pixels on one line, more than the space, so it takes two lines;
        // its longest word, "code", is 120 and fits, so it breaks only between words.
        assertTrue(width("Use a code", size * largest) > space)
        assertEquals(1f, scale("Use a code", size * largest))
    }

    @Test
    fun atTheDefaultSizeNothingChanges() {
        assertEquals(1f, scale("Continue", size))
        assertEquals(1f, scale("Use a code", size))
        assertEquals(1f, WholeWords.scale(longest = 120f, width = 120f))
    }

    @Test
    fun aWordShrinksNoFurtherThanTheLeastScale() {
        assertEquals(Stylesheet.Button.LEAST_SCALE, scale("Authentication", size * largest))
    }

    /** A phone's width, in dp. */
    private val phone = 360f

    /** The form as a phone draws it. */
    private val theme =
        ResolvedTheme(FormFixtures.theme, systemDark = false, phone, CanopyFormAppearance())

    /** The space a line of the card has on the phone: the page's and the card's padding taken. */
    private val cardSpace = phone - 2 * (theme.card.pagePaddingInline + theme.card.paddingInline)

    @Test
    fun aHeadingWithALongWordKeepsItWholeAtTheLargestSize() {
        val heading = "Two-step verification"
        val textSize = theme.headingFontSize * largest
        val scale = WholeWords.scale(cardSpace) { longest(heading, textSize * it) }

        // "verification" is wider than the card at twice its size: the heading is set smaller, so
        // the word fits whole, and wraps only between words.
        assertTrue(longest(heading, textSize) > cardSpace)
        assertTrue(scale < 1f)
        assertTrue(longest(heading, textSize * scale) <= cardSpace)
        assertEquals(
            1f,
            WholeWords.scale(cardSpace) { longest(heading, theme.headingFontSize * it) },
        )
    }

    /** The account form's tab labels in English. */
    private val tabLabels = listOf("Security", "Profile")

    /** The space a tab's label has on the phone at [textScale]: past its padding and its icon. */
    private fun tabLabelSpace(textScale: Float): Float {
        val tabs = theme.metrics.tabs
        val tab = (cardSpace - 2 * tabs.padding.toFloat() - tabs.gap.toFloat()) / 2

        return tab -
            2 * Stylesheet.Tabs.PADDING_INLINE -
            Stylesheet.Tabs.ICON_SIZE * textScale -
            Stylesheet.Tabs.ICON_GAP
    }

    /** The scale [label] is set at on its tab at [textScale]. */
    private fun tabScale(label: String, textScale: Float): Float {
        val textSize = theme.metrics.tabs.fontSize.toFloat() * textScale

        return WholeWords.scale(tabLabelSpace(textScale), oneLine = true) {
            width(label, textSize * it)
        }
    }

    @Test
    fun bothTabLabelsAreWholeOnAPhoneAtTheLargestSize() {
        val textSize = theme.metrics.tabs.fontSize.toFloat() * largest

        for (label in tabLabels) {
            val scale = tabScale(label, largest)

            // The whole label fits on its one line, however small that takes.
            assertTrue(label, width(label, textSize * scale) <= tabLabelSpace(largest))
            assertTrue(label, scale > 0f)
        }

        // In the square face, "Security" needs more than the wrapping words' least scale allows.
        assertTrue(tabScale("Security", largest) < Stylesheet.Button.LEAST_SCALE)
    }

    @Test
    fun tabLabelsAreSetAtTheirSizeAtTheDefaultSize() {
        val textSize = theme.metrics.tabs.fontSize.toFloat()

        for (label in tabLabels) {
            // In a face whose letters are on average 0.6 of their size wide, as the real face's
            // are, rather than the square face's whole size.
            val scale =
                WholeWords.scale(tabLabelSpace(1f), oneLine = true) {
                    width(label, textSize * it) * 0.6f
                }

            assertEquals(label, 1f, scale)
        }
    }

    @Test
    fun oneLineWordsShrinkTogetherBelowTheLeastScale() {
        // "Sign out" would wrap between its words; kept on one line it shrinks as one.
        assertEquals(1f, scale("Sign out", size * largest))

        val kept =
            WholeWords.scale(space, oneLine = true) { width("Sign out", size * largest * it) }

        assertTrue(width("Sign out", size * largest * kept) <= space)
        assertTrue(kept < 1f)

        val tight = WholeWords.scale(60f, oneLine = true) { width("Security", size * largest * it) }

        assertTrue(tight < Stylesheet.Button.LEAST_SCALE)
        assertTrue(width("Security", size * largest * tight) <= 60f)
    }

    @Test
    fun aWordStillAFractionTooWideAtItsScaleIsSetSmallerUntilItFits() {
        // A face whose words round half a pixel wider than their size alone makes them.
        val scale = WholeWords.scale(space) { width("Continue", size * largest * it) + 0.5f }

        assertTrue(width("Continue", size * largest * scale) + 0.5f <= space)
        assertTrue(scale < 0.75f)
        assertTrue(scale > 0.73f)
    }
}
