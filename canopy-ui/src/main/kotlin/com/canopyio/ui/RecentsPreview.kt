package com.canopyio.ui

import android.app.Activity
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import java.util.WeakHashMap

/**
 * Keeps the activity's Recents preview off while this is on the screen: a view showing recovery
 * codes or an authenticator app's key calls it, so the picture Android keeps for the Recents screen
 * does not show them. A screenshot the person takes still does: this is not `FLAG_SECURE`. Recents
 * opened straight from the form shows the app live, secret included, until the person moves on;
 * only `FLAG_SECURE` hides that.
 *
 * Android 13 (API 33) and later; earlier versions have no way to turn the preview off alone, and
 * show the secret in Recents. Nothing happens when the form is not in an activity.
 */
@Composable
internal fun HiddenFromRecents() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return
    }

    val activity = LocalContext.current.findActivity() ?: return

    DisposableEffect(activity) {
        RecentsPreview.system.hide(activity)

        onDispose { RecentsPreview.system.show(activity) }
    }
}

/**
 * Turns an activity's Recents preview off while at least one secret is shown in it, and back on
 * when the last one leaves, counting each activity on its own, so two forms in one activity, or a
 * screen replaced by another that shows a secret too, never turn it on early.
 *
 * Android has no way to read the setting back, so the preview is turned on again when the last
 * secret leaves even if the app had turned it off itself before; the README says so. Used on the
 * main thread only.
 */
internal class RecentsPreview(private val set: (activity: Any, enabled: Boolean) -> Unit) {
    private val holders = WeakHashMap<Any, Int>()

    /** A secret appeared in `activity`. */
    fun hide(activity: Any) {
        val count = holders[activity] ?: 0

        if (count == 0) {
            set(activity, false)
        }

        holders[activity] = count + 1
    }

    /** A secret left `activity`. */
    fun show(activity: Any) {
        val count = holders[activity] ?: return

        if (count > 1) {
            holders[activity] = count - 1

            return
        }

        holders.remove(activity)
        set(activity, true)
    }

    companion object {
        /** The preview of the app's activities. */
        val system: RecentsPreview = RecentsPreview { activity, enabled ->
            if (activity is Activity && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.setRecentsScreenshotEnabled(enabled)
            }
        }
    }
}
