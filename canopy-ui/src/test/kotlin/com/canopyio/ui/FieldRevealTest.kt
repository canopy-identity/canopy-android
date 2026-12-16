package com.canopyio.ui

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The part of a focused field the form brings above the keyboard: the most of it that fits in the
 * room the page shows, the focus halo around the box included while there is room for it. The field
 * here has a 40-pixel label line, an 88-pixel box under it, an error line under the box and a link
 * under that.
 */
class FieldRevealTest {
    private val whole = Rect(0f, 0f, 576f, 200f)
    private val box = Rect(0f, 45f, 576f, 133f)
    private val error = Rect(0f, 141f, 576f, 170f)
    private val halo = 8f

    /** The screen's alert, 300 pixels above the field. */
    private val banner = Rect(0f, -300f, 576f, -220f)

    private fun reveal(room: Float, error: Rect? = this.error, banner: Rect? = null) =
        revealRect(whole, box, error, banner, room, halo)

    @Test
    fun aFieldThatFitsIsShownWholeWithTheHaloAboveAndBelow() {
        assertEquals(Rect(0f, -8f, 576f, 208f), reveal(room = 216f))
    }

    @Test
    fun withoutRoomForTheWholeFieldTheBoxAndItsErrorAreShown() {
        // 216 pixels would hold it all; the box, its error and the halo need 141.
        assertEquals(Rect(0f, 37f, 576f, 178f), reveal(room = 215f))
        assertEquals(Rect(0f, 37f, 576f, 178f), reveal(room = 141f))
    }

    @Test
    fun withoutAnErrorTheBoxStandsForTheBoxAndItsError() {
        assertEquals(Rect(0f, 37f, 576f, 141f), reveal(room = 120f, error = null))
    }

    @Test
    fun withoutRoomForTheErrorTheBoxIsCentredInWhatHaloFits() {
        // 98 pixels: the 88-pixel box and five pixels of halo above and below it.
        assertEquals(Rect(0f, 40f, 576f, 138f), reveal(room = 98f))
        assertEquals(box, reveal(room = 88f))
    }

    @Test
    fun aBoxTallerThanTheRoomShowsItsTop() {
        assertEquals(Rect(0f, 45f, 576f, 105f), reveal(room = 60f))
    }

    @Test
    fun theScreensAlertIsShownWithTheFieldWhereBothFit() {
        assertEquals(
            Rect(0f, -300f, 576f, 208f),
            reveal(room = 508f, error = null, banner = banner),
        )
    }

    @Test
    fun withoutRoomForTheAlertAndTheWholeFieldTheAlertIsShownWithTheBox() {
        assertEquals(
            Rect(0f, -300f, 576f, 141f),
            reveal(room = 441f, error = null, banner = banner),
        )
    }

    @Test
    fun withoutRoomForTheAlertTheFieldIsShownAlone() {
        assertEquals(Rect(0f, -8f, 576f, 208f), reveal(room = 440f, error = null, banner = banner))
    }

    @Test
    fun aFieldWithItsOwnErrorLeavesTheAlertOut() {
        assertEquals(Rect(0f, -8f, 576f, 208f), reveal(room = 600f, banner = banner))
    }
}
