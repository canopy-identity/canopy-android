package com.canopyio.hostedlogin

import android.content.Context
import com.canopyio.CanopyError
import com.canopyio.support.HttpReading
import java.net.URI
import kotlinx.coroutines.CompletableDeferred

/**
 * The browser a sign-in and a sign-out open: the page at `url`, until it is sent back to the app.
 * Tests replace it with a scripted browser.
 */
internal interface WebAuthenticator {
    /**
     * Open `url` and return the address the browser was sent back to. Throws
     * [CanopyError.Cancelled] when the person closes it, and [CanopyError.UnsupportedRedirectUri]
     * when `callback` cannot be received on Android.
     */
    suspend fun authenticate(url: String, callback: String): String
}

/** How the app recognises the address that ends a sign-in. */
internal sealed class CallbackTarget {
    /** A private-use scheme, such as `com.example.app` for `com.example.app:/callback`. */
    data class Scheme(val scheme: String) : CallbackTarget()

    /** An `https` App Link on a host the app is verified for. */
    data class Https(val host: String, val path: String) : CallbackTarget()

    companion object {
        /**
         * The target for the redirect address `address`. Throws
         * [CanopyError.UnsupportedRedirectUri] naming it for an `http` address, an `https` address
         * with no host, or something that is not an absolute address.
         */
        fun of(address: String): CallbackTarget {
            val uri =
                try {
                    URI(address)
                } catch (_: Exception) {
                    throw CanopyError.UnsupportedRedirectUri(address)
                }
            val scheme =
                uri.scheme?.lowercase() ?: throw CanopyError.UnsupportedRedirectUri(address)

            if (scheme == "http") {
                throw CanopyError.UnsupportedRedirectUri(address)
            }

            if (scheme == "https") {
                val host = uri.host

                if (host.isNullOrEmpty()) {
                    throw CanopyError.UnsupportedRedirectUri(address)
                }

                return Https(host, uri.path?.ifEmpty { "/" } ?: "/")
            }

            return Scheme(scheme)
        }
    }
}

/**
 * What the browser handed back: the redirect address, the person closing it, or a failure to open
 * it at all.
 */
internal sealed class BrowserOutcome {
    data class Redirected(val address: String) : BrowserOutcome()

    data object Closed : BrowserOutcome()

    data class Failed(val error: CanopyError) : BrowserOutcome()
}

/**
 * The one browser flow under way in the process, waiting for its outcome. The activities that run
 * the Custom Tab are created by the system, not by the SDK, so they reach the waiting call through
 * here. A flow begun while another waits ends the other as closed: only one Custom Tab is in front
 * of the person at a time.
 */
internal object BrowserFlow {
    private var pending: CompletableDeferred<BrowserOutcome>? = null

    @Synchronized
    fun begin(): CompletableDeferred<BrowserOutcome> {
        pending?.complete(BrowserOutcome.Closed)

        return CompletableDeferred<BrowserOutcome>().also { pending = it }
    }

    /** Hand `outcome` to the waiting call. Returns whether one was waiting. */
    @Synchronized
    fun finish(outcome: BrowserOutcome): Boolean {
        val waiting = pending ?: return false

        pending = null

        return waiting.complete(outcome)
    }

    /** Stop waiting for `flow`, when its caller has gone. */
    @Synchronized
    fun abandon(flow: CompletableDeferred<BrowserOutcome>) {
        if (pending === flow) {
            pending = null
        }
    }

    /** Whether a call is waiting. */
    val isWaiting: Boolean
        @Synchronized get() = pending != null
}

/**
 * The browser an app gets: a Custom Tab, sharing the person's browser cookies so their Canopy
 * session carries from one sign-in to the next and a sign-out can end it. `launch` opens the
 * activity that presents the tab; tests replace it.
 */
internal class CustomTabAuthenticator(private val launch: (String) -> Unit) : WebAuthenticator {
    constructor(
        context: Context
    ) : this({ url -> AuthorizationManagementActivity.start(context.applicationContext, url) })

    override suspend fun authenticate(url: String, callback: String): String {
        CallbackTarget.of(callback)

        val flow = BrowserFlow.begin()

        try {
            try {
                launch(url)
            } catch (error: RuntimeException) {
                BrowserFlow.finish(BrowserOutcome.Failed(couldNotOpen(url, error)))
            }

            return when (val outcome = flow.await()) {
                is BrowserOutcome.Redirected -> outcome.address
                BrowserOutcome.Closed -> throw CanopyError.Cancelled()
                is BrowserOutcome.Failed -> throw outcome.error
            }
        } finally {
            BrowserFlow.abandon(flow)
        }
    }

    companion object {
        /**
         * The page's address without its query: the query carries this sign-in's state and PKCE
         * challenge, which an error that may be logged has no use for.
         */
        fun couldNotOpen(url: String, error: Throwable?): CanopyError =
            CanopyError.Unreachable(
                url.substringBefore('?'),
                "The Custom Tab could not open" +
                    (error?.let { ": ${HttpReading.failureKind(it)}" } ?: "."),
            )
    }
}
