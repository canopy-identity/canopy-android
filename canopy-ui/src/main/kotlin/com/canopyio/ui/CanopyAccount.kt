package com.canopyio.ui

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.canopyio.CanopyDirectClient
import kotlinx.coroutines.launch

/**
 * The account form: the person's security settings and profile, drawn in Compose in the
 * Environment's look and wording, for the person signed in on a [CanopyDirectClient].
 *
 * The form fills the space it is given, draws its own background and scrolls above the keyboard, so
 * it can be a destination, a dialog or part of a layout, and keeps clear of the system bars, the
 * display cutout and the keyboard as [CanopySignIn] does. It never closes itself: when it reports
 * that the session ended, the app moves on. It keeps its place through a rotation, and through the
 * process being ended the tab it was on (a change screen reopens on the security settings, as the
 * proof it was opened behind does not survive), never anything typed. It must be drawn inside an
 * activity or fragment, whose view model store holds it. Taken out of composition for any other
 * reason, it is finished: the proof of who the person is that the client holds is dropped, and the
 * next form starts fresh.
 *
 * ```kotlin
 * CanopyAccount(client) { outcome ->
 *     showSignIn()
 * }
 * ```
 *
 * @param client the client the person is signed in with, the one the rest of the app reads the
 *   session from.
 * @param modifier the form's layout.
 * @param options the language, the screen it opens on and the return address linking a social
 *   account comes back to. A new language shows the form's words in it, on the screen it is on.
 * @param appearance what the app lays over the Environment's look.
 * @param onOutcome called on the main thread, once, when there is no session to show, the session
 *   ends while the form is open, or the person signs out everywhere.
 */
@Composable
public fun CanopyAccount(
    client: CanopyDirectClient,
    modifier: Modifier = Modifier,
    options: CanopyAccountOptions = CanopyAccountOptions(),
    appearance: CanopyFormAppearance = CanopyFormAppearance(),
    onOutcome: (CanopyAccountOutcome) -> Unit,
) {
    val holder = accountViewModel(currentCompositeKeyHashCode.toString())
    val model = holder.model(client, options)

    val application = LocalContext.current.applicationContext

    SideEffect {
        model.options = options
        model.onOutcome = onOutcome
        // The authenticator app's `otpauth://` link, opened from the application so the form's
        // holder never keeps an activity.
        model.openUrl = { url -> SystemHandOffs.open(application, url) }
    }

    // On the holder's scope, so a rotation does not cancel a load under way.
    LaunchedEffect(holder) {
        if (!holder.started) {
            holder.started = true
            holder.viewModelScope.launch { model.load() }
        }
    }

    // While the form is shown, a session that ends while it is open ends the form.
    LaunchedEffect(model) { model.followSession() }

    LaunchedEffect(options.language) {
        holder.viewModelScope.launch { model.changeLanguage(options.language) }
    }

    // Leaving composition while the activity is recreated (a rotation, a new language) keeps the
    // form's place; leaving it for any other reason finishes the form.
    val activity = LocalContext.current.findActivity()

    DisposableEffect(holder) {
        onDispose {
            if (activity?.isChangingConfigurations != true) {
                holder.finish()
            }
        }
    }

    // The system's back runs the screen's way back while it shows one.
    SystemBack(model.backAction, model::perform)

    Box(modifier.fillMaxSize()) { AccountBody(model, appearance) }
}

/** The view model holding the form drawn at `key`, from the activity's or fragment's store. */
@Composable
private fun accountViewModel(key: String): AccountViewModel {
    val view = LocalView.current

    return remember(view, key) {
        val owner =
            checkNotNull(view.findViewTreeViewModelStoreOwner()) {
                "CanopyAccount is drawn outside an activity or fragment: it has no view model store."
            }
        val extras =
            (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
                ?: CreationExtras.Empty
        val factory = viewModelFactory {
            initializer { AccountViewModel(createSavedStateHandle()) }
        }

        ViewModelProvider.create(owner.viewModelStore, factory, extras)[
                "com.canopyio.ui.CanopyAccount:$key", AccountViewModel::class]
    }
}

/** The form at whatever phase the model is in, in its words' direction. */
@Composable
private fun AccountBody(model: AccountModel, appearance: CanopyFormAppearance) {
    WordsDirection(model.words?.text) {
        val phase = model.phase
        val content = model.content
        val theme = model.theme

        when {
            phase is AccountModel.Phase.Failed ->
                FormStatusView(phase.failure, false, theme, appearance, model::perform)
            phase == AccountModel.Phase.Ready && content != null && theme != null ->
                ScreenView(
                    content,
                    theme,
                    appearance,
                    model.fields,
                    model.focusRequest,
                    model::edit,
                    model::perform,
                )
            else -> FormStatusView(null, false, theme, appearance, model::perform)
        }
    }
}

/**
 * The account form as an Android view, for a layout built from views: set [client] and [onOutcome],
 * and the form draws itself as [CanopyAccount] does. Set the other properties before it is
 * attached, or change them later to change the form.
 *
 * ```kotlin
 * val form = CanopyAccountView(context)
 * form.client = client
 * form.onOutcome = { showSignIn() }
 * container.addView(form)
 * ```
 */
public class CanopyAccountView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    AbstractComposeView(context, attrs, defStyleAttr) {
    /** The client the person is signed in with; nothing is drawn until it is set. */
    public var client: CanopyDirectClient? by mutableStateOf(null)

    /** The language, the screen it opens on and the return address linking comes back to. */
    public var options: CanopyAccountOptions by mutableStateOf(CanopyAccountOptions())

    /** What the app lays over the Environment's look. */
    public var appearance: CanopyFormAppearance by mutableStateOf(CanopyFormAppearance())

    /**
     * Called on the main thread, once, when there is no session to show, the session ends while the
     * form is open, or the person signs out everywhere.
     */
    public var onOutcome: (CanopyAccountOutcome) -> Unit by mutableStateOf({})

    @Composable
    override fun Content() {
        val client = client ?: return

        CanopyAccount(client, options = options, appearance = appearance, onOutcome = onOutcome)
    }
}
