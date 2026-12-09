package com.canopyio.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.canopyio.CanopyDirectClient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the account form's model across configuration changes, and across the process being ended,
 * in `handle`: only the tab, the security settings or the profile. A change screen reopens on the
 * security settings, as the proof it was opened behind does not survive; nothing typed, no
 * password, code, token or recovery code is ever saved.
 */
internal class AccountViewModel(
    private val handle: SavedStateHandle,
    private val languages: () -> List<String> = ::deviceLanguages,
) : ViewModel() {
    private var model: AccountModel? = null

    /**
     * Whether the form has been loaded, so a recomposition after a rotation does not load again.
     */
    var started: Boolean = false

    /** The model, made the first time with `client`. */
    fun model(client: CanopyDirectClient, options: CanopyAccountOptions): AccountModel =
        model(DirectAccountCalls(client), options)

    /** The model, made the first time over `calls`. */
    internal fun model(calls: AccountCalls, options: CanopyAccountOptions): AccountModel =
        model
            ?: AccountModel(
                    scope = viewModelScope,
                    calls = calls,
                    options = options,
                    deviceLanguages = languages(),
                    restored = restored(),
                )
                .also { made ->
                    made.onSave = { save(it) }
                    model = made
                }

    /**
     * The form left composition for good: its requests are cancelled, its outcome goes nowhere, the
     * step-up proof the client holds is dropped, and what was saved for the process being ended is
     * dropped, so the next form starts fresh.
     */
    fun finish() {
        val held = model

        held?.onOutcome = {}
        held?.onSave = null
        model = null
        started = false
        viewModelScope.coroutineContext.cancelChildren()
        save(null)

        if (held != null) {
            viewModelScope.launch { withContext(NonCancellable) { held.calls.clearStepUp() } }
        }
    }

    /** Whether a form is held: one drawn, or one kept through a rotation. */
    val holds: Boolean
        get() = model != null

    /** The tab saved for the process being ended, as the next form opens on it. */
    internal fun restored(): CanopyAccountStart? =
        handle.get<String>(TAB)?.let { saved ->
            CanopyAccountStart.entries.firstOrNull { it.name == saved }
        }

    private fun save(tab: CanopyAccountStart?) {
        if (tab == null) {
            handle.remove<String>(TAB)
        } else {
            handle[TAB] = tab.name
        }
    }

    private companion object {
        const val TAB = "account.tab"
    }
}
