package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A button's, a link's or a method row's words at the largest text size: they wrap between words,
 * and a word wider than the space shrinks the words until it fits, never breaking inside it. The
 * words are measured here in a face that draws every letter a square of its size, as the view
 * measures them in the real face.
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

    @Test
    fun aWordStillAFractionTooWideAtItsScaleIsSetSmallerUntilItFits() {
        // A face whose words round half a pixel wider than their size alone makes them.
        val scale = WholeWords.scale(space) { width("Continue", size * largest * it) + 0.5f }

        assertTrue(width("Continue", size * largest * scale) + 0.5f <= space)
        assertTrue(scale < 0.75f)
        assertTrue(scale > 0.73f)
    }
}
