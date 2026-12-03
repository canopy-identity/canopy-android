package com.canopyio.support

import java.security.SecureRandom
import kotlinx.coroutines.delay

/** Time, as the SDK reads it. Injected so a test moves it by hand. */
internal interface SessionClock {
    /** The current time, in milliseconds since the epoch. */
    fun now(): Long

    /**
     * How long the permission checks a screen asks for wait to share one request. It starts when
     * the first check is queued and does not grow with the checks that follow, so a steady stream
     * of checks is still sent.
     *
     * The system clock waits 8 milliseconds. A screen's composables each start their check from
     * their own coroutine, and the main thread runs those coroutines one after another, so there is
     * no single moment at which a screen has asked for everything. A timed window gathers the whole
     * screen as long as starting its composables takes less than the window, and 8 milliseconds
     * stays under one frame at 120 Hz. A cancelled wait ends early rather than stranding the queued
     * checks.
     */
    suspend fun batchWindow()

    companion object {
        /** The batching window the system clock waits, in milliseconds. */
        const val SYSTEM_BATCH_WINDOW_MILLIS: Long = 8

        /** The device's clock. */
        val system: SessionClock =
            object : SessionClock {
                override fun now(): Long = System.currentTimeMillis()

                override suspend fun batchWindow() {
                    delay(SYSTEM_BATCH_WINDOW_MILLIS)
                }
            }
    }
}

/** The random bytes a sign-in needs: the PKCE verifier, `state` and `nonce`. */
internal fun interface RandomSource {
    fun bytes(count: Int): ByteArray

    /** A high-entropy random string: 32 bytes, 43 characters once encoded. */
    fun randomString(): String = Base64Url.encode(bytes(32))

    companion object {
        private val secureRandom by lazy { SecureRandom() }

        /** `SecureRandom`, which is cryptographically secure on Android. */
        val system: RandomSource = RandomSource { count ->
            ByteArray(count).also { secureRandom.nextBytes(it) }
        }
    }
}
