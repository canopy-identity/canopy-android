package com.canopyio.directlogin

import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import com.canopyio.TokenStore
import com.canopyio.support.SessionClock
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import org.json.JSONException
import org.json.JSONObject

/**
 * What the client keeps for the device, apart from the session, in one durable store of its own:
 * the remembered device, and the returns it is waiting for.
 *
 * The remembered device is the token a second factor answered with `rememberDevice` gave this
 * device, so a later sign-in from it skips the second factor. As a browser keeps its cookie,
 * signing out and every session ending leave it. One is kept, whoever signs in.
 *
 * A return is the `state` of each single sign-on, social sign-in and account link the client sent
 * the person away for, kept so the return finds it after the app was quit and opened again, with a
 * sign-in's PKCE verifier. A state answers one return, and one a day old is dropped.
 *
 * A store that cannot be read is read as empty: the sign-in goes ahead without the remembered
 * device, and the person is asked for their second factor. Used only on the session's dispatcher.
 */
internal class DirectState(private val store: TokenStore, private val clock: SessionClock) {
    /** A return the client is waiting for. */
    data class Pending(
        val kind: Kind,
        val organization: String?,
        /** For a link: the provider it names. */
        val provider: String?,
        /** When the person was sent away, in milliseconds since the epoch. */
        val createdAt: Long,
        /**
         * For a sign-in: the PKCE verifier whose challenge the start carried, sent to redeem the
         * return. A link has none: the API redeems its code only for the person who started it.
         */
        val codeVerifier: String? = null,
    ) {
        enum class Kind(val rawValue: String) {
            SIGN_IN("sign_in"),
            LINK("link"),
        }

        /** Names whether a verifier is kept, never the verifier. */
        override fun toString(): String {
            val verifier = if (codeVerifier == null) "null" else "<redacted>"

            return "Pending(kind=$kind, organization=$organization, provider=$provider, " +
                "createdAt=$createdAt, codeVerifier=$verifier)"
        }
    }

    /** The remembered device's token and its expiry as the API wrote it (`null`: none named). */
    private class Device(val token: String, val expiresAt: String?)

    private class Kept(val device: Device?, val pending: Map<String, Pending>)

    // The remembered device

    /**
     * The token to send with a sign-in, or `null` for none. One whose expiry the clock has reached
     * is forgotten here and not sent.
     */
    fun deviceToken(): String? {
        val kept = read()
        val device = kept.device ?: return null
        val expiresAt = device.expiresAt?.let { IsoTime.parse(it) }

        if (expiresAt != null && clock.now() >= expiresAt) {
            bestEffort { write(Kept(null, kept.pending)) }

            return null
        }

        return device.token
    }

    /**
     * Keep what an answer carried in place of any token kept. An answer carrying none changes
     * nothing.
     */
    fun keepDevice(token: String?, expiresAt: String?) {
        if (token.isNullOrEmpty()) {
            return
        }

        bestEffort { write(Kept(Device(token, expiresAt), read().pending)) }
    }

    /** Forget the token: the person revoked every remembered device. */
    fun forgetDevice() {
        bestEffort { write(Kept(null, read().pending)) }
    }

    // Returns

    /** Keep `pending` for the return carrying `state`. Throws the store's error. */
    fun keepPending(pending: Pending, state: String) {
        val kept = read()

        write(Kept(kept.device, kept.pending + (state to pending)))
    }

    /** The pending return for `state`, forgotten as it is taken. */
    fun takePending(state: String): Pending? {
        val kept = read()
        val pending = kept.pending[state] ?: return null

        bestEffort { write(Kept(kept.device, kept.pending - state)) }

        return pending
    }

    // Internals

    private fun read(): Kept {
        val data =
            try {
                store.read()
            } catch (_: Exception) {
                null
            } ?: return Kept(null, emptyMap())

        return try {
            val json = JSONObject(String(data, Charsets.UTF_8))
            val token = json.optString(DEVICE_TOKEN, "")
            val device =
                if (token.isEmpty()) {
                    null
                } else {
                    Device(token, json.opt(DEVICE_EXPIRES_AT) as? String)
                }
            val now = clock.now()
            val pending = LinkedHashMap<String, Pending>()
            val states = json.optJSONObject(PENDING)

            if (states != null) {
                for (state in states.keys()) {
                    val entry = decodePending(states.optJSONObject(state)) ?: continue

                    if (now - entry.createdAt < PENDING_LIFETIME_MILLIS) {
                        pending[state] = entry
                    }
                }
            }

            Kept(device, pending)
        } catch (_: JSONException) {
            Kept(null, emptyMap())
        }
    }

    private fun write(kept: Kept) {
        if (kept.device == null && kept.pending.isEmpty()) {
            store.delete()

            return
        }

        val json = JSONObject()

        kept.device?.let { device ->
            json.put(DEVICE_TOKEN, device.token)

            if (device.expiresAt != null) {
                json.put(DEVICE_EXPIRES_AT, device.expiresAt)
            }
        }

        if (kept.pending.isNotEmpty()) {
            val states = JSONObject()

            for ((state, pending) in kept.pending) {
                val entry = JSONObject()

                entry.put("kind", pending.kind.rawValue)
                entry.put("created_at", pending.createdAt)
                pending.organization?.let { entry.put("organization", it) }
                pending.provider?.let { entry.put("provider", it) }
                pending.codeVerifier?.let { entry.put(CODE_VERIFIER, it) }
                states.put(state, entry)
            }

            json.put(PENDING, states)
        }

        store.write(json.toString().toByteArray(Charsets.UTF_8))
    }

    private fun decodePending(json: JSONObject?): Pending? {
        if (json == null) {
            return null
        }

        val kind = Pending.Kind.entries.firstOrNull { it.rawValue == json.opt("kind") }
        val createdAt = json.opt("created_at") as? Number

        if (kind == null || createdAt == null) {
            return null
        }

        return Pending(
            kind,
            json.opt("organization") as? String,
            json.opt("provider") as? String,
            createdAt.toLong(),
            json.opt(CODE_VERIFIER) as? String,
        )
    }

    private inline fun bestEffort(block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // A store that cannot be written loses what it would have kept, and nothing more.
        }
    }

    companion object {
        /** How long a return is waited for. */
        const val PENDING_LIFETIME_MILLIS: Long = 24 * 60 * 60 * 1000

        const val DEVICE_TOKEN: String = "trusted_device_token"
        const val DEVICE_EXPIRES_AT: String = "trusted_device_expires_at"
        private const val PENDING = "pending"
        private const val CODE_VERIFIER = "code_verifier"
    }
}

/** A value the API answered, with the `ETag` it was answered with. */
internal class Tagged<T>(val etag: String?, val value: T)

/**
 * The public reads the client holds: the configuration once answered, and the words and the look
 * with the `ETag` each was answered with, asked for again with `If-None-Match`. Used only on the
 * session's dispatcher.
 */
internal class PublicReads {
    private var config: Deferred<DirectAuthConfig>? = null
    private val texts = HashMap<String, Tagged<DirectAuthText>>()

    var theme: Tagged<DirectAuthTheme>? = null

    /** The configuration: read once, and asked for again only after a read that failed. */
    suspend fun config(
        scope: CoroutineScope,
        read: suspend () -> DirectAuthConfig,
    ): DirectAuthConfig {
        val running = config ?: scope.async { read() }.also { config = it }

        try {
            return running.await()
        } catch (cancelled: CancellationException) {
            if (running.isCancelled && config === running) {
                config = null
            }

            throw cancelled
        } catch (error: Exception) {
            if (config === running) {
                config = null
            }

            throw error
        }
    }

    fun text(key: String): Tagged<DirectAuthText>? = texts[key]

    fun holdText(key: String, text: Tagged<DirectAuthText>) {
        texts[key] = text
    }
}

/** Times as the API writes them: ISO 8601, with or without fractions of a second. */
internal object IsoTime {
    private val pattern =
        Regex(
            """(\d{4})-(\d{2})-(\d{2})[Tt](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?([Zz]|[+-]\d{2}:\d{2})"""
        )

    /** `text` in milliseconds since the epoch, or `null` when it is not such a time. */
    fun parse(text: String): Long? {
        val match = pattern.matchEntire(text.trim()) ?: return null
        val parts = match.groupValues
        val year = parts[1].toLong()
        val month = parts[2].toInt()
        val day = parts[3].toInt()
        val hour = parts[4].toInt()
        val minute = parts[5].toInt()
        val second = parts[6].toInt()

        if (month !in 1..12 || day !in 1..31 || hour > 23 || minute > 59 || second > 60) {
            return null
        }

        val millis = parts[7].padEnd(3, '0').take(3).ifEmpty { "0" }.toLong()
        val offset = parts[8]
        val offsetMinutes =
            if (offset.equals("Z", ignoreCase = true)) {
                0
            } else {
                val sign = if (offset.startsWith("-")) -1 else 1

                sign * (offset.substring(1, 3).toInt() * 60 + offset.substring(4, 6).toInt())
            }
        val seconds =
            daysFromCivil(year, month, day) * 86_400 + hour * 3_600L + minute * 60L + second -
                offsetMinutes * 60L

        return seconds * 1000 + millis
    }

    /** Days since 1970-01-01 of a date in the proleptic Gregorian calendar. */
    private fun daysFromCivil(year: Long, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = y.floorDiv(400L)
        val yearOfEra = y - era * 400
        val shifted = if (month > 2) month - 3 else month + 9
        val dayOfYear = (153 * shifted + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear

        return era * 146_097 + dayOfEra - 719_468
    }
}
