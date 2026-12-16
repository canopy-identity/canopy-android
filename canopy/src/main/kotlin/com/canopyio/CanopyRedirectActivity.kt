package com.canopyio

import android.app.Activity
import android.os.Bundle
import com.canopyio.hostedlogin.AuthorizationManagementActivity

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

        // Forwarded even with no sign-in waiting: when Android ended the app's process while the
        // tab was open, the activity under the tab is made again, closes the tab and hands the
        // address to the client that kept the sign-in. An address opened from elsewhere answers no
        // kept sign-in and changes nothing.
        if (redirect != null) {
            startActivity(AuthorizationManagementActivity.forward(this, redirect))
        }

        finish()
    }
}
