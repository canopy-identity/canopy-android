package com.canopyio.directlogin

import com.canopyio.CanopyError
import com.canopyio.support.Json
import com.canopyio.support.get
import java.security.MessageDigest
import kotlin.io.encoding.Base64
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Canopy's CAPTCHA: a proof-of-work challenge the API signs (ALTCHA, `PBKDF2/SHA-256`). The answer
 * is the counter whose derived key starts with the challenge's key prefix; finding it takes the
 * device some work, and checking it takes the API one derivation.
 */
internal object CaptchaSolver {
    /** The one algorithm the API issues. */
    const val ALGORITHM: String = "PBKDF2/SHA-256"

    private const val UNSUPPORTED = "captcha_unsupported"
    private const val MAX_COST = 10_000_000L
    private const val MAX_KEY_LENGTH = 1024L

    /**
     * The `captcha_token` that answers `challenge` (the answer's `data`, read loosely): standard
     * base64 of the JSON `{ "challenge": { "parameters", "signature" }, "solution": { "counter",
     * "derivedKey" } }`, with the parameters sent back as they arrived, since the API checks their
     * signature.
     *
     * Checks for cancellation at each counter tried.
     */
    suspend fun token(challenge: Any?): String {
        val parameters = challenge["parameters"]
        val signature = challenge["signature"]
        val algorithm = parameters["algorithm"] as? String
        val nonce = (parameters["nonce"] as? String)?.let { hexBytes(it) }
        val salt = (parameters["salt"] as? String)?.let { hexBytes(it) }
        val prefix = (parameters["keyPrefix"] as? String)?.let { hexBytes(it) }
        val cost = parameters["cost"] as? Long
        val keyLength = parameters["keyLength"] as? Long

        if (
            parameters !is Map<*, *> ||
                signature == null ||
                algorithm == null ||
                nonce == null ||
                salt == null ||
                prefix == null ||
                cost == null ||
                keyLength == null ||
                cost !in 1..MAX_COST ||
                keyLength !in 1..MAX_KEY_LENGTH ||
                prefix.isEmpty() ||
                prefix.size > keyLength
        ) {
            throw CanopyError.clientRefusal(UNSUPPORTED, "The CAPTCHA challenge could not be read.")
        }

        if (algorithm != ALGORITHM) {
            throw CanopyError.clientRefusal(
                UNSUPPORTED,
                "The CAPTCHA challenge uses $algorithm, which is not handled.",
            )
        }

        val (counter, derivedKey) =
            solve(nonce, salt, cost.toInt(), keyLength.toInt(), prefix) {
                currentCoroutineContext().ensureActive()
            }
        val payload =
            mapOf(
                "challenge" to mapOf("parameters" to parameters, "signature" to signature),
                "solution" to mapOf("counter" to counter, "derivedKey" to hex(derivedKey)),
            )

        return Base64.Default.encode(Json.write(payload).toByteArray(Charsets.UTF_8))
    }

    /**
     * The first counter, from zero, whose key derived from `nonce` followed by the counter as a
     * big-endian 32-bit number starts with `prefix`, and that key. `checkCancelled` runs before
     * each counter is tried.
     */
    suspend fun solve(
        nonce: ByteArray,
        salt: ByteArray,
        cost: Int,
        keyLength: Int,
        prefix: ByteArray,
        checkCancelled: suspend () -> Unit = {},
    ): Pair<Long, ByteArray> {
        val password = nonce.copyOf(nonce.size + 4)

        for (counter in 0L..0xFFFF_FFFFL) {
            checkCancelled()

            password[nonce.size] = (counter ushr 24).toByte()
            password[nonce.size + 1] = (counter ushr 16).toByte()
            password[nonce.size + 2] = (counter ushr 8).toByte()
            password[nonce.size + 3] = counter.toByte()

            val key = pbkdf2(password, salt, cost, keyLength)

            if (key.size >= prefix.size && prefix.indices.all { key[it] == prefix[it] }) {
                return counter to key
            }
        }

        throw CanopyError.clientRefusal(UNSUPPORTED, "No answer to the CAPTCHA was found.")
    }

    /**
     * PBKDF2 with HMAC-SHA256 (RFC 8018), built on `MessageDigest` so it runs the same on every API
     * level.
     */
    fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int, length: Int): ByteArray {
        val hmac = HmacSha256(password)
        val output = ByteArray(length)
        var filled = 0
        var block = 1

        while (filled < length) {
            val first =
                salt +
                    byteArrayOf(
                        (block ushr 24).toByte(),
                        (block ushr 16).toByte(),
                        (block ushr 8).toByte(),
                        block.toByte(),
                    )
            var previous = hmac.mac(first)
            val result = previous.copyOf()

            repeat(maxOf(iterations, 1) - 1) {
                previous = hmac.mac(previous)

                for (index in result.indices) {
                    result[index] = (result[index].toInt() xor previous[index].toInt()).toByte()
                }
            }

            val count = minOf(result.size, length - filled)

            result.copyInto(output, filled, 0, count)
            filled += count
            block += 1
        }

        return output
    }

    /** The bytes of a hex string, or `null` when it is not one. */
    fun hexBytes(text: String): ByteArray? {
        if (text.length % 2 != 0) {
            return null
        }

        val bytes = ByteArray(text.length / 2)

        for (index in bytes.indices) {
            val high = Character.digit(text[index * 2], 16)
            val low = Character.digit(text[index * 2 + 1], 16)

            if (high < 0 || low < 0) {
                return null
            }

            bytes[index] = (high shl 4 or low).toByte()
        }

        return bytes
    }

    fun hex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val out = StringBuilder(bytes.size * 2)

        for (byte in bytes) {
            val value = byte.toInt() and 0xFF

            out.append(digits[value ushr 4]).append(digits[value and 0x0F])
        }

        return out.toString()
    }

    /** HMAC-SHA256 (RFC 2104) under one key, its padded key states hashed once. */
    private class HmacSha256(key: ByteArray) {
        private val inner: MessageDigest
        private val outer: MessageDigest

        init {
            val block = ByteArray(BLOCK_SIZE)
            val shortened = if (key.size > BLOCK_SIZE) sha256().digest(key) else key

            shortened.copyInto(block)
            inner = sha256().also { digest -> digest.update(pad(block, 0x36)) }
            outer = sha256().also { digest -> digest.update(pad(block, 0x5c)) }
        }

        fun mac(message: ByteArray): ByteArray {
            val innerHash = copy(inner).also { it.update(message) }.digest()

            return copy(outer).also { it.update(innerHash) }.digest()
        }

        private fun pad(block: ByteArray, value: Int): ByteArray =
            ByteArray(block.size) { (block[it].toInt() xor value).toByte() }

        private fun copy(digest: MessageDigest): MessageDigest = digest.clone() as MessageDigest

        companion object {
            private const val BLOCK_SIZE = 64

            fun sha256(): MessageDigest = MessageDigest.getInstance("SHA-256")
        }
    }
}
