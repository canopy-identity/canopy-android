package com.canopyio.ui

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The form's menu (`.hp-menu__list{inset-inline-end:0;top:calc(100% + 4px)}`): placed against what
 * opened it, inside the window less its bars, and heard as a titled list of items.
 */
class FormMenuTest {
    /** A 1080 by 2400 window with a 100 pixel status bar and a 150 pixel navigation bar. */
    private val bounds = IntRect(0, 100, 1080, 2250)
    private val menu = IntSize(400, 300)

    private fun place(
        anchor: IntRect,
        edge: FormMenu.Edge = FormMenu.Edge.END,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ): IntOffset = FormMenu.place(anchor, bounds, menu, 10, edge, direction)

    @Test
    fun aRowMenuOpensUnderItsToggleWithTheirEndEdgesLinedUp() {
        val toggle = IntRect(900, 400, 980, 480)

        assertEquals(IntOffset(980 - 400, 490), place(toggle))
    }

    @Test
    fun inARightToLeftLanguageTheEndEdgeIsTheLeft() {
        val toggle = IntRect(100, 400, 180, 480)

        assertEquals(IntOffset(100, 490), place(toggle, direction = LayoutDirection.Rtl))
    }

    @Test
    fun aMenuWithNoRoomBelowFlipsAboveItsToggle() {
        val toggle = IntRect(900, 2100, 980, 2180)

        assertEquals(IntOffset(580, 2100 - 10 - 300), place(toggle))
    }

    @Test
    fun aMenuWithRoomNeitherBelowNorAboveStaysBelowInsideTheWindow() {
        val tall = IntSize(400, 2000)
        val toggle = IntRect(900, 1000, 980, 1080)

        assertEquals(
            IntOffset(580, 2250 - 2000),
            FormMenu.place(toggle, bounds, tall, 10, FormMenu.Edge.END, LayoutDirection.Ltr),
        )
    }

    @Test
    fun aMenuNeverCrossesTheWindowsSides() {
        // A toggle near the start edge whose menu, lined up with its end, would cross the left.
        assertEquals(IntOffset(0, 490), place(IntRect(20, 400, 100, 480)))
        // The same near the right in a right-to-left language.
        assertEquals(
            IntOffset(1080 - 400, 490),
            place(IntRect(1000, 400, 1070, 480), direction = LayoutDirection.Rtl),
        )
    }

    @Test
    fun aSelectsListStartsAtItsField() {
        val field = IntRect(60, 800, 1020, 900)

        assertEquals(IntOffset(60, 910), place(field, FormMenu.Edge.START))
        assertEquals(
            IntOffset(1020 - 400, 910),
            place(field, FormMenu.Edge.START, LayoutDirection.Rtl),
        )
    }

    @Test
    fun aScreenReaderHearsTheMenusTitleAndEachItemInItsPlace() {
        val spoken =
            FormMenu.spoken(
                "Pixel actions",
                listOf(
                    FormMenu.Item("Rename"),
                    FormMenu.Item("Remove", danger = true, enabled = false),
                ),
            )

        assertEquals("Pixel actions", spoken.title)
        assertEquals(
            listOf(
                FormMenu.SpokenItem("Rename", 0, 2, true),
                FormMenu.SpokenItem("Remove", 1, 2, false),
            ),
            spoken.items,
        )
    }

    @Test
    fun aFooterWithOnlyANoteIsNotDrawnWhereTheNoteHides() {
        val noteOnly =
            RowsFooter(listOf(NoteRun("Methods: ", false), NoteRun("1", true)), emptyList())
        val withAction =
            noteOnly.copy(
                actions =
                    listOf(
                        SectionButton(
                            "Add a method",
                            FormAction.OpenChange(AccountChange.AddSecondFactor),
                            SectionButtonStyle.SECONDARY,
                        )
                    )
            )

        assertFalse(RowsFooterLayout.drawn(noteOnly, 400f))
        assertTrue(RowsFooterLayout.drawn(noteOnly, 480f))
        assertTrue(RowsFooterLayout.drawn(withAction, 400f))
        assertFalse(RowsFooterLayout.drawn(RowsFooter(emptyList(), emptyList()), 600f))
    }
}
