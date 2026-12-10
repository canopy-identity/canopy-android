package com.canopyio.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.AttributeSet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.canopyio.CanopyDirectClient
import com.canopyio.DirectAuthText
import kotlinx.coroutines.launch

/**
 * The sign-in and sign-up form, drawn in Compose in the Environment's look and wording, signing
 * people in through a [CanopyDirectClient].
 *
 * The form fills the space it is given, draws its own background and scrolls above the keyboard, so
 * it can be a destination, a dialog or part of a layout. It never closes itself: when it reports
 * [CanopySignInOutcome.SignedIn] or [CanopySignInOutcome.Cancelled], the app moves on. It keeps its
 * place through a rotation, and through the process being ended the screen, the address typed and
 * what a sign-up asked, never a password or a code; a screen opened from a link reads the link
 * again. It must be drawn inside an activity or fragment, whose view model store holds it. Taken
 * out of composition for any other reason (the person signed in and the app moved on), it is
 * finished, and the next form starts fresh.
 *
 * The form's background fills the space it is given, and its content keeps clear of the system
 * bars, the display cutout and the keyboard through the window insets no ancestor has consumed.
 * Nothing is needed in an edge-to-edge activity that leaves insets to its content, or under a
 * parent that keeps clear with `windowInsetsPadding`, `safeDrawingPadding` or `imePadding`. A
 * parent that pads the form by hand with `PaddingValues` (a `Scaffold`'s inner padding) also calls
 * `consumeWindowInsets` with them, so the form does not keep clear of the same bars twice.
 *
 * ```kotlin
 * CanopySignIn(client) { outcome ->
 *     if (outcome is CanopySignInOutcome.SignedIn) {
 *         showHome()
 *     }
 * }
 * ```
 *
 * @param client the client the form signs people in with. The session it opens is the client's:
 *   follow `client.changes()` or call `client.getIdentity()` as for any other sign-in.
 * @param modifier the form's layout.
 * @param start where the form opens. Changing it starts the form over there.
 * @param options the language, organization and return address the form signs in with. A new
 *   language shows the form's words in it, on the screen it is on.
 * @param appearance what the app lays over the Environment's look.
 * @param onOutcome called on the main thread when the person is signed in, presses Cancel, or the
 *   form could not load.
 */
@Composable
public fun CanopySignIn(
    client: CanopyDirectClient,
    modifier: Modifier = Modifier,
    start: CanopySignInStart = CanopySignInStart.SignIn,
    options: CanopySignInOptions = CanopySignInOptions(),
    appearance: CanopyFormAppearance = CanopyFormAppearance(),
    onOutcome: (CanopySignInOutcome) -> Unit,
) {
    val holder = signInViewModel(currentCompositeKeyHashCode.toString())
    val model = holder.model(client, start, options)

    val application = LocalContext.current.applicationContext

    SideEffect {
        model.options = options
        model.onOutcome = onOutcome
        // The authenticator app's `otpauth://` link, opened from the application so the form's
        // holder never keeps an activity.
        model.openUrl = { url -> SystemHandOffs.open(application, url) }
    }

    // On the holder's scope, so a rotation does not cancel a load or a sign-in under way.
    LaunchedEffect(start) {
        if (holder.startedAt != start) {
            holder.startedAt = start
            holder.viewModelScope.launch { model.begin(start) }
        }
    }

    // While the form is shown, a session that changes re-reads an invitation read for another.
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

    Box(modifier.fillMaxSize()) { FormBody(model, appearance) }
}

/** The activity `this` context belongs to, through any wrappers around it. */
internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/** The view model holding the form drawn at `key`, from the activity's or fragment's store. */
@Composable
private fun signInViewModel(key: String): SignInViewModel {
    val view = LocalView.current

    return remember(view, key) {
        val owner =
            checkNotNull(view.findViewTreeViewModelStoreOwner()) {
                "CanopySignIn is drawn outside an activity or fragment: it has no view model store."
            }
        val extras =
            (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
                ?: CreationExtras.Empty
        val factory = viewModelFactory { initializer { SignInViewModel(createSavedStateHandle()) } }

        ViewModelProvider.create(owner.viewModelStore, factory, extras)[
                "com.canopyio.ui.CanopySignIn:$key", SignInViewModel::class]
    }
}

/** The form at whatever phase the model is in, in its words' direction. */
@Composable
private fun FormBody(model: SignInModel, appearance: CanopyFormAppearance) {
    val words = model.words

    WordsDirection(words?.text) {
        when (val phase = model.phase) {
            is SignInModel.Phase.Failed ->
                FormStatusView(
                    phase.failure,
                    model.options.showsCancel,
                    model.theme,
                    appearance,
                    model::perform,
                )
            SignInModel.Phase.Ready -> {
                val content = model.content
                val theme = model.theme

                if (content != null && theme != null) {
                    ScreenView(
                        content,
                        theme,
                        appearance,
                        model.fields,
                        model.focusRequest,
                        model::edit,
                        model::perform,
                    )
                } else {
                    FormStatusView(
                        null,
                        model.options.showsCancel,
                        theme,
                        appearance,
                        model::perform,
                    )
                }
            }
            SignInModel.Phase.Loading ->
                FormStatusView(
                    null,
                    model.options.showsCancel,
                    model.theme,
                    appearance,
                    model::perform,
                )
        }
    }
}

/**
 * The words' direction, set on the form's views only: a right-to-left language mirrors the form.
 */
@Composable
internal fun WordsDirection(text: DirectAuthText?, content: @Composable () -> Unit) {
    if (text == null) {
        content()

        return
    }

    val direction =
        if (text.direction == DirectAuthText.Direction.RTL) LayoutDirection.Rtl
        else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

/**
 * The sign-in form as an Android view, for a layout built from views: set [client] and [onOutcome],
 * and the form draws itself as [CanopySignIn] does. Set the other properties before it is attached,
 * or change them later to change the form.
 *
 * ```kotlin
 * val form = CanopySignInView(context)
 * form.client = client
 * form.onOutcome = { outcome -> if (outcome is CanopySignInOutcome.SignedIn) showHome() }
 * container.addView(form)
 * ```
 */
public class CanopySignInView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    AbstractComposeView(context, attrs, defStyleAttr) {
    /** The client the form signs people in with; nothing is drawn until it is set. */
    public var client: CanopyDirectClient? by mutableStateOf(null)

    /** Where the form opens. Changing it starts the form over there. */
    public var start: CanopySignInStart by mutableStateOf(CanopySignInStart.SignIn)

    /** The language, organization and return address the form signs in with. */
    public var options: CanopySignInOptions by mutableStateOf(CanopySignInOptions())

    /** What the app lays over the Environment's look. */
    public var appearance: CanopyFormAppearance by mutableStateOf(CanopyFormAppearance())

    /**
     * Called on the main thread when the person is signed in, presses Cancel, or the form could not
     * load.
     */
    public var onOutcome: (CanopySignInOutcome) -> Unit by mutableStateOf({})

    @Composable
    override fun Content() {
        val client = client ?: return

        CanopySignIn(
            client,
            start = start,
            options = options,
            appearance = appearance,
            onOutcome = onOutcome,
        )
    }
}
