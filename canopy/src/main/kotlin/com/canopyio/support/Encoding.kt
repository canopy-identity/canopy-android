package com.canopyio.support

import com.canopyio.CanopyError
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import kotlin.io.encoding.Base64

/** URL-safe base64 without padding, as RFC 7636 and JWTs use it. */
internal object Base64Url {
    private val codec = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    fun encode(bytes: ByteArray): String =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

    /** The bytes a URL-safe base64 value encodes, padded or not; `null` when it is not base64. */
    fun decode(value: String): ByteArray? =
        try {
            codec.decode(value)
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The SHA-256 of `value`'s UTF-8 bytes, encoded: a PKCE S256 challenge. */
    fun sha256(value: String): String =
        encode(MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)))
}

/**
 * Reading a JWT's claims, without checking its signature. The SDK reads claims only from tokens it
 * received straight from Canopy over TLS, or that it stored itself.
 */
internal object Jwt {
    /**
     * The claims of `token`, or an `invalid_token` refusal when it is not a JWT with an object of
     * claims.
     */
    fun claims(token: String): Map<String, Any?> {
        val segments = token.split(".")
        val payload =
            segments.getOrNull(1)?.takeIf { segments.size >= 2 && it.isNotEmpty() }
                ?: throw CanopyError.clientRefusal("invalid_token", "The token is not a JWT.")
        val bytes =
            Base64Url.decode(payload)
                ?: throw CanopyError.clientRefusal("invalid_token", "The token is not a JWT.")
        val claims = Json.parseOrNull(String(bytes, Charsets.UTF_8)) as? Map<*, *>

        if (claims == null) {
            throw CanopyError.clientRefusal("invalid_token", "The token has no claims.")
        }

        return claims.entries.associate { it.key.toString() to it.value }
    }
}

/**
 * `application/x-www-form-urlencoded`, also used for query strings. Everything but the unreserved
 * characters is percent-encoded, so a `+` in a value is never read as a space.
 */
internal object FormEncoding {
    private const val UNRESERVED =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private const val HEX = "0123456789ABCDEF"

    fun encode(pairs: List<Pair<String, String>>): String =
        pairs.joinToString("&") { "${escape(it.first)}=${escape(it.second)}" }

    fun escape(value: String): String {
        val out = StringBuilder()

        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val char = (byte.toInt() and 0xFF).toChar()

            if (char in UNRESERVED) {
                out.append(char)
            } else {
                val code = byte.toInt() and 0xFF

                out.append('%').append(HEX[code shr 4]).append(HEX[code and 0x0F])
            }
        }

        return out.toString()
    }

    /** The fields of an encoded form or query, decoded; the first of a repeated name. */
    fun decode(text: String): Map<String, String> {
        val fields = LinkedHashMap<String, String>()

        for (pair in text.split("&")) {
            if (pair.isEmpty()) {
                continue
            }

            val parts = pair.split("=", limit = 2)
            val name = unescape(parts[0])

            if (!fields.containsKey(name)) {
                fields[name] = if (parts.size > 1) unescape(parts[1]) else ""
            }
        }

        return fields
    }

    private fun unescape(value: String): String =
        try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: IllegalArgumentException) {
            value
        }
}

/** Addresses, as the SDK builds and reads them. */
internal object Addresses {
    /** `endpoint` with `query` as its query, replacing any it had. */
    fun withQuery(endpoint: String, query: List<Pair<String, String>>): String {
        val base = endpoint.substringBefore('#').substringBefore('?')

        return if (query.isEmpty()) base else "$base?${FormEncoding.encode(query)}"
    }

    /** An address's query parameters, decoded; the first of a repeated name. */
    fun queryParameters(address: String): Map<String, String> {
        val raw =
            try {
                URI(address).rawQuery
            } catch (_: Exception) {
                address.substringAfter('?', "").substringBefore('#')
            }

        return FormEncoding.decode(raw ?: "")
    }

    /**
     * Scheme, host, port and path: the address without its query, for errors that may be logged.
     */
    fun withoutQuery(address: String): String = address.substringBefore('#').substringBefore('?')

    /** The scheme, host and port of `address`, or `address` itself when it has none. */
    fun origin(address: String): String =
        try {
            val uri = URI(address)
            val scheme = uri.scheme
            val host = uri.host

            if (scheme == null || host == null) {
                address
            } else {
                "$scheme://$host" + if (uri.port >= 0) ":${uri.port}" else ""
            }
        } catch (_: Exception) {
            address
        }
}
