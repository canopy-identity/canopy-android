package com.canopyio.ui

import android.app.Application
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * A composable drawn on the phone Robolectric runs, in an activity of its own, into a PNG: the
 * screen's width at twice its density, and the screen's height or, where the content scrolls
 * further, as tall as everything it scrolls to. Compose's test clock runs it, which holds every
 * repeating animation at its start, so a busy button's spinner stands still; no field keeps focus,
 * so no cursor or focus ring is drawn.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal class ScreenCapture(private val compose: ComposeTestRule) {
    /** How the device is set while a composable is drawn. */
    data class Traits(val dark: Boolean = false, val largestText: Boolean = false)

    /**
     * The brand mark a screen leads with, whose logo loads after the screen is first drawn: its
     * name, drawn beside the logo, moves `shift` dp from the middle once the logo is in.
     */
    data class Brand(val name: String, val shift: Float)

    init {
        val application = ApplicationProvider.getApplicationContext<Application>()
        // The activity the states are drawn in, with no action bar over them.
        val activity =
            ActivityInfo().apply {
                name = ComponentActivity::class.java.name
                packageName = application.packageName
                theme = android.R.style.Theme_Material_Light_NoActionBar
            }

        shadowOf(application.packageManager).addOrUpdateActivity(activity)
    }

    /** `content` drawn with `traits`, as PNG bytes, once `brand`'s logo, where it shows, is in. */
    fun png(traits: Traits, brand: Brand?, content: @Composable () -> Unit): ByteArray {
        var height = HEIGHT

        for (attempt in 1..ATTEMPTS) {
            val shown = show(height, traits, content)

            try {
                brand?.let { waitForLogo(it) }

                val needed = max(HEIGHT, contentHeight(height))

                if (needed == height || attempt == ATTEMPTS) {
                    compose.runOnUiThread { shown.sink.requestFocus() }
                    compose.waitForIdle()

                    return capture()
                }

                height = needed
            } finally {
                shown.scenario.close()
            }
        }

        error("unreachable")
    }

    /**
     * An activity showing `content`, and an empty element beside it that focus is moved to before
     * the capture: Robolectric's window never holds a view's focus, so the composition cannot let
     * go of a field's, and a field that takes focus as its screen opens would otherwise be drawn
     * with its cursor and focus ring.
     */
    private class Shown(val scenario: ActivityScenario<ComponentActivity>) {
        val sink = FocusRequester()
    }

    /** A new activity, on a screen `height` dp tall set with `traits`, showing `content`. */
    private fun show(height: Int, traits: Traits, content: @Composable () -> Unit): Shown {
        RuntimeEnvironment.setQualifiers(qualifiers(height, traits.dark))
        RuntimeEnvironment.setFontScale(if (traits.largestText) LARGEST_FONT_SCALE else 1f)

        val shown = Shown(ActivityScenario.launch(ComponentActivity::class.java))

        shown.scenario.onActivity { activity ->
            activity.setContentView(
                ComposeView(activity).apply {
                    setContent {
                        Box(Modifier.focusRequester(shown.sink).focusable())
                        content()
                    }
                }
            )
        }
        compose.waitForIdle()

        return shown
    }

    /**
     * Waits until `brand`'s name stands `shift` dp from the middle, beside its logo, or is not
     * drawn: the logo is read off the main thread after the first frame, and nothing else on the
     * screen says when it is in.
     */
    private fun waitForLogo(brand: Brand) {
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val middle = WIDTH * density / 2

        compose.waitUntil(LOGO_TIMEOUT_MILLIS) {
            val name =
                compose
                    .onAllNodes(hasText(brand.name), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .minByOrNull { it.boundsInRoot.top }

            name == null || abs(name.boundsInRoot.center.x - middle) > brand.shift * density / 2
        }
    }

    /**
     * The height, in dp, the screen needs to show everything its largest vertical scroller holds,
     * now that it is `height` dp tall; `height` where nothing scrolls.
     */
    private fun contentHeight(height: Int): Int {
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val scroller =
            compose
                .onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
                    useUnmergedTree = true,
                )
                .fetchSemanticsNodes()
                .maxByOrNull { it.size.height } ?: return height
        val further = scroller.config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

        return height + ceil(further / density).toInt()
    }

    /** Every window on the screen, drawn as the device composites them, as PNG bytes. */
    private fun capture(): ByteArray {
        val file = File.createTempFile("screen", ".png")

        try {
            captureScreenRoboImage(file, OPTIONS)

            return file.readBytes()
        } finally {
            file.delete()
        }
    }

    companion object {
        /** The screen's width, in dp: an iPhone SE's, so the images line up with iOS's. */
        const val WIDTH: Int = 375

        /** The screen's height, in dp, before it grows to a taller state's content. */
        const val HEIGHT: Int = 667

        /** Pixels to the dp: `xhdpi`. */
        const val DENSITY: String = "xhdpi"

        /** The largest text size Android's settings offer. */
        const val LARGEST_FONT_SCALE: Float = 2f

        /** The language and region every state is drawn in. */
        const val LOCALE: String = "en-rUS"

        /** How many times the screen is grown to the content before its height is taken. */
        private const val ATTEMPTS = 4

        /** How long a logo is given to load before the capture fails. */
        private const val LOGO_TIMEOUT_MILLIS = 5_000L

        /** The screen at the moment: `height` dp tall, light or dark. */
        fun qualifiers(height: Int, dark: Boolean): String =
            "$LOCALE-w${WIDTH}dp-h${height}dp-port-${if (dark) "night" else "notnight"}-$DENSITY"

        private val OPTIONS =
            RoborazziOptions(
                taskType = RoborazziTaskType.Record,
                recordOptions = RoborazziOptions.RecordOptions(resizeScale = 1.0),
            )
    }
}
