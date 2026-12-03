package com.canopyio

import android.app.Activity
import android.os.Bundle
import com.canopyio.hostedlogin.AuthorizationManagementActivity
import com.canopyio.hostedlogin.BrowserFlow

/**
 * Receives the address Canopy's hosted pages send the browser back to, and hands it to the sign-in
 * or sign-out waiting for it.
 *
 * The SDK declares it with an intent filter for the scheme your app sets in the
 * `canopyRedirectScheme` manifest placeholder, which covers a private-use scheme redirect such as
 * `com.example.app:/callback`. To receive an `https` App Link instead, declare this activity in
 * your own manifest with an intent filter for that address, as the README shows. It shows nothing
 * and finishes at once.
 */
public class CanopyRedirectActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val redirect = intent?.data

        // With no sign-in waiting (the app's process ended while the tab was open, or the address
        // was opened from elsewhere) there is nothing to hand it to.
        if (redirect != null && BrowserFlow.isWaiting) {
            startActivity(AuthorizationManagementActivity.forward(this, redirect))
        }

        finish()
    }
}
