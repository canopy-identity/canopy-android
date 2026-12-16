package com.canopyio.ui

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.DialogWindowProvider

/**
 * What a focused field needs of the page it is on: the height, in pixels, of what the scrolling
 * page shows ([room]: the room above the keyboard while it is up), where the screen's alert stands
 * ([banner]), the error a screen shows at the top of the form rather than under a field, and the
 * height kept at the foot of the room for a save bar pinned there ([pinned]).
 */
@Stable
internal class RevealPage {
    var room by mutableIntStateOf(Int.MAX_VALUE)
    var banner by mutableStateOf<LayoutCoordinates?>(null)

    /**
     * The save bar pinned to the foot of the room while there are changes to save, with its gap.
     */
    var pinned by mutableIntStateOf(0)

    /** What the scrolling page shows, and how far it is scrolled. */
    var viewport: LayoutCoordinates? = null
    var scroll: ScrollState? = null

    /** Marks the screen's alert. */
    val bannerMarker: Modifier = Modifier.onGloballyPositioned { banner = it }
}

/** The page a field is drawn on. Outside one, no limit and no alert. */
internal val LocalRevealPage = staticCompositionLocalOf { RevealPage() }

/**
 * The part of a focused field to bring into view, in the field's own coordinates: the most of it
 * that fits in [room]. In turn, while the field shows no error of its own and the screen shows one
 * at the top ([banner]), that error with the whole field, then with the box; then the whole field
 * ([whole]: its label, box, error and the lines under it), then the box with its error, each with
 * the focus halo ([halo]) drawn around the box; then the box with as much of the halo as fits. When
 * not even the box fits, its top, where the text starts.
 */
internal fun revealRect(
    whole: Rect,
    box: Rect,
    error: Rect?,
    banner: Rect?,
    room: Float,
    halo: Float,
): Rect {
    val core = if (error == null) box else Rect(box.left, box.top, box.right, error.bottom)
    val alone = listOf(whole.ringed(halo), core.ringed(halo))
    val withBanner =
        if (banner == null || error != null) emptyList() else alone.map { it.from(banner) }

    return (withBanner + alone).firstOrNull { it.height <= room }
        ?: if (box.height <= room) box.ringed(minOf(halo, (room - box.height) / 2))
        else Rect(box.left, box.top, box.right, box.top + room)
}

/** The rectangle stretched to take in [other]. */
private fun Rect.from(other: Rect) =
    Rect(left, minOf(top, other.top), right, maxOf(bottom, other.bottom))

/** The rectangle with the focus halo above and below it. */
private fun Rect.ringed(halo: Float) = Rect(left, top - halo, right, bottom + halo)

/**
 * Brings the most of a focused field that fits above the keyboard: [whole] marks the field, [box]
 * its box and [error] its error line, and [reveal] scrolls.
 */
internal class FieldReveal {
    private val requester = BringIntoViewRequester()
    private var field: LayoutCoordinates? = null
    private var boxAt: LayoutCoordinates? = null
    private var errorAt: LayoutCoordinates? = null

    val whole: Modifier =
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned { field = it }
    val box: Modifier = Modifier.onGloballyPositioned { boxAt = it }
    val error: Modifier = Modifier.onGloballyPositioned { errorAt = it }

    /**
     * Scrolls the field, and the page's banner when it fits, into the room the page shows above its
     * pinned save bar.
     */
    suspend fun reveal(page: RevealPage, halo: Float) {
        val pinned = page.pinned
        val room = (page.room - pinned).coerceAtLeast(0)
        val banner = page.banner
        val field = field?.takeIf { it.isAttached }
        val box = boxAt?.takeIf { it.isAttached }

        if (field == null || box == null) {
            requester.bringIntoView()
            return
        }

        val within = { part: LayoutCoordinates? ->
            part?.takeIf { it.isAttached }?.let { field.localBoundingBoxOf(it, false) }
        }
        val whole = Rect(Offset.Zero, field.size.toSize())

        val shown =
            revealRect(
                whole,
                field.localBoundingBoxOf(box, false),
                within(errorAt),
                within(banner),
                room.toFloat(),
                halo,
            )

        // Below what is shown, the room the pinned bar covers.
        requester.bringIntoView(shown.copy(bottom = shown.bottom + pinned))
    }
}

/**
 * Keeps the window from panning for the keyboard while the form is drawn, and restores what the app
 * set when the form leaves.
 *
 * The form keeps clear of the keyboard itself, through the window insets. A window left to pan
 * (`adjustPan`, or the default, which pans a window holding no scrolling view) is also slid up by
 * the system, so the form would make room for the keyboard twice: the field lands under the
 * keyboard and a blank band opens above it. With `adjustResize` the window stays where it is, and
 * the insets alone place the form, in an app that sets either mode.
 */
@Composable
internal fun ResizeForKeyboard() {
    val view = LocalView.current

    DisposableEffect(view) {
        val window = view.formWindow()
        val before = window?.attributes?.softInputMode

        if (window != null) {
            window.setAdjust(ADJUST_RESIZE)
        }

        onDispose {
            if (window != null && before != null) {
                window.setAdjust(before and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
            }
        }
    }
}

/** The window the form is drawn in: a dialog's own, or its activity's. */
private fun View.formWindow(): Window? =
    (parent as? DialogWindowProvider)?.window ?: context.findActivity()?.window

/**
 * `adjustResize`. Deprecated for an app that draws edge to edge, which keeps clear of the keyboard
 * through the insets, but it still decides whether the window pans: the form relies on the first
 * and needs the second.
 */
@Suppress("DEPRECATION")
private const val ADJUST_RESIZE = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

/** Sets how the window makes room for the keyboard, keeping the rest of its soft input mode. */
private fun Window.setAdjust(adjust: Int) {
    val mode = attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()

    setSoftInputMode(mode or adjust)
}
