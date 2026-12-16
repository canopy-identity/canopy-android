package com.canopyio.hostedlogin

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent

/**
 * The invisible activity that holds a sign-in or sign-out's place in the app's task while the
 * Custom Tab is open.
 *
 * It opens the tab when it first resumes. The redirect activity brings it back to the front with
 * the address the browser was sent to, clearing the tab above it, and it hands the address to the
 * waiting call, or, when the process that opened the tab has ended, to the clients made in this one
 * ([ReturnedRedirects]). When it resumes with no address, the tab was closed without finishing, and
 * the call is told so. Either way it then finishes, and the app's own screen shows again.
 */
internal class AuthorizationManagementActivity : Activity() {
    private var tabOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabOpened = savedInstanceState?.getBoolean(KEY_TAB_OPENED) ?: false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onResume() {
        super.onResume()

        val redirect = intent.data

        if (redirect != null) {
            val address = redirect.toString()

            // No call waits when Android ended the process that opened the tab: the client made in
            // this one finishes the sign-in it kept.
            if (!BrowserFlow.finish(BrowserOutcome.Redirected(address))) {
                ReturnedRedirects.process.receive(address)
            }

            finish()

            return
        }

        if (tabOpened) {
            BrowserFlow.finish(BrowserOutcome.Closed)
            finish()

            return
        }

        val url = intent.getStringExtra(EXTRA_URL)

        if (url == null || !BrowserFlow.isWaiting) {
            BrowserFlow.finish(BrowserOutcome.Closed)
            finish()

            return
        }

        tabOpened = true

        try {
            CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
        } catch (error: ActivityNotFoundException) {
            BrowserFlow.finish(
                BrowserOutcome.Failed(CustomTabAuthenticator.couldNotOpen(url, error))
            )
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_TAB_OPENED, tabOpened)
    }

    companion object {
        private const val EXTRA_URL = "com.canopyio.extra.URL"
        private const val KEY_TAB_OPENED = "com.canopyio.tabOpened"

        /** Open the Custom Tab at `url` from any context. */
        fun start(context: Context, url: String) {
            val intent =
                Intent(context, AuthorizationManagementActivity::class.java)
                    .putExtra(EXTRA_URL, url)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            context.startActivity(intent)
        }

        /**
         * Bring the waiting activity back to the front with the address the browser was sent to.
         */
        fun forward(context: Context, redirect: Uri?): Intent =
            Intent(context, AuthorizationManagementActivity::class.java)
                .setData(redirect)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
