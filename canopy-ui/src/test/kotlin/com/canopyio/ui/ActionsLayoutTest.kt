package com.canopyio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The actions row (`.hp-actions .hp-button{flex:1}`, a flex row that never wraps): buttons side by
 * side take equal shares of the width, whatever their words, their words wrapping inside them, and
 * stack at the full width only when a button's longest word does not fit its share. The view gives
 * every button in a row the height of the tallest.
 */
class ActionsLayoutTest {
    @Test
    fun buttonsThatFitShareTheWidthEqually() {
        // Copy and Save or share on a 400 pixel card with an 8 pixel gap.
        assertEquals(
            ActionsLayout(inRow = true, width = 196),
            ActionsLayout.of(listOf(90, 150), 400, 8),
        )
    }

    @Test
    fun aShortLabelGetsTheSameShareAsALongOne() {
        val layout = ActionsLayout.of(listOf(10, 196), 400, 8)

        assertEquals(true, layout.inRow)
        assertEquals(196, layout.width)
    }

    @Test
    fun aLongestWordTooWideForAShareStacksTheButtons() {
        assertEquals(
            ActionsLayout(inRow = false, width = 400),
            ActionsLayout.of(listOf(90, 197), 400, 8),
        )
    }

    @Test
    fun oneButtonTakesTheWholeWidth() {
        assertEquals(
            ActionsLayout(inRow = true, width = 400),
            ActionsLayout.of(listOf(120), 400, 8),
        )
    }

    @Test
    fun aLabelLongerThanItsShareWrapsInsideItsButtonRatherThanStacking() {
        // Cancel beside Verify and regenerate: the longer label's one line would need 260 pixels,
        // but its longest word with the padding needs 150, which its 156 pixel share holds.
        assertEquals(
            ActionsLayout(inRow = true, width = 156),
            ActionsLayout.of(listOf(90, 150), 320, 8),
        )
    }
}
