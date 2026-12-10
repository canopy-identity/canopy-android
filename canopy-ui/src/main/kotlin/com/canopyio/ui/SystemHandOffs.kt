package com.canopyio.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle

/**
 * What the form hands to the system: a value to the clipboard, text to the share sheet, and a link
 * to the app that opens it. The web form copies and downloads; a phone copies and shares.
 */
internal object SystemHandOffs {
    /**
     * Puts `text` on the clipboard, marked sensitive so the system does not show it in its preview:
     * it is a secret key or recovery codes.
     */
    fun copy(context: Context, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(null, text)

        clip.description.extras = PersistableBundle().apply { putBoolean(SENSITIVE, true) }
        clipboard.setPrimaryClip(clip)
    }

    /** Offers `text` to the system's share sheet, to save or send where the person chooses. */
    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType(PLAIN_TEXT).putExtra(Intent.EXTRA_TEXT, text)

        start(context, Intent.createChooser(send, null))
    }

    /**
     * Opens `url` in the app that handles it; `false` when no app does. `Uri.parse` rather than
     * core-ktx's `toUri`, which the form does not declare.
     */
    @SuppressLint("UseKtx")
    fun open(context: Context, url: String): Boolean =
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun start(context: Context, intent: Intent): Boolean =
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }

    private const val PLAIN_TEXT = "text/plain"

    /** `ClipDescription.EXTRA_IS_SENSITIVE`, named from Android 13; earlier versions ignore it. */
    private const val SENSITIVE = "android.content.extra.IS_SENSITIVE"
}
