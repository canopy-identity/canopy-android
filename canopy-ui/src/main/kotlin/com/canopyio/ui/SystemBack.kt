package com.canopyio.ui

import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * The system's back, taken by the form while the screen shows its way back: back then runs [action]
 * through [perform], as pressing the link does, so a press while a request is out does nothing and
 * leaves the form where it is. With no way back on the screen ([action] `null`) the form takes no
 * back at all, so the app's own back, and its predictive back animation, apply.
 */
@Composable
internal fun SystemBack(action: FormAction?, perform: (FormAction) -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val owner =
        remember(view, context) {
            view.findViewTreeOnBackPressedDispatcherOwner()
                ?: context.findActivity() as? OnBackPressedDispatcherOwner
        } ?: return
    val current by rememberUpdatedState(action)
    val run by rememberUpdatedState(perform)
    val callback = remember {
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                current?.let(run)
            }
        }
    }

    SideEffect { callback.isEnabled = action != null }

    DisposableEffect(owner, lifecycle) {
        owner.onBackPressedDispatcher.addCallback(lifecycle, callback)

        onDispose { callback.remove() }
    }
}
