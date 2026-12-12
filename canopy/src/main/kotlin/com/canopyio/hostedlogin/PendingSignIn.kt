package com.canopyio.hostedlogin

import org.json.JSONException
import org.json.JSONObject

/**
 * What a sign-in under way needs to finish from the address the browser is sent back to, kept while
 * its Custom Tab is open. Android may end the app's process behind the tab; the process the
 * redirect then starts finishes the sign-in from this.
 */
internal data class PendingSignIn(val state: String, val nonce: String, val verifier: String) {
    fun encode(): ByteArray =
        JSONObject()
            .put("state", state)
            .put("nonce", nonce)
            .put("code_verifier", verifier)
            .toString()
            .toByteArray(Charsets.UTF_8)

    companion object {
        /** The sign-in `data` holds, or `null` when it is not one. */
        fun decode(data: ByteArray): PendingSignIn? =
            try {
                val json = JSONObject(String(data, Charsets.UTF_8))
                val state = json.opt("state") as? String
                val nonce = json.opt("nonce") as? String
                val verifier = json.opt("code_verifier") as? String

                if (state == null || nonce == null || verifier == null) {
                    null
                } else {
                    PendingSignIn(state, nonce, verifier)
                }
            } catch (_: JSONException) {
                null
            }
    }
}

/**
 * Redirects that reached the app with no call waiting for them, because the process that opened
 * their Custom Tab has ended. Each Hosted Login client registers when it is made and is handed
 * every such address, including one that arrived before it was made; the client whose kept sign-in
 * the address answers finishes it and claims the address.
 */
internal class ReturnedRedirects {
    private var held: String? = null
    private val receivers = ArrayList<(String) -> Unit>()

    /** An address arrived with no call waiting: hand it to every client, and hold it for more. */
    fun receive(address: String) {
        val current =
            synchronized(this) {
                held = address
                receivers.toList()
            }

        current.forEach { it(address) }
    }

    /** Receive every address from now on, and the one held, if any, at once. */
    fun register(receiver: (String) -> Unit) {
        val address =
            synchronized(this) {
                receivers += receiver
                held
            }

        address?.let(receiver)
    }

    /** A client finished the sign-in `address` answers: nobody else is handed it. */
    @Synchronized
    fun claim(address: String) {
        if (held == address) {
            held = null
        }
    }

    companion object {
        /** The process's own, which the redirect activities hand addresses to. */
        val process: ReturnedRedirects = ReturnedRedirects()
    }
}
