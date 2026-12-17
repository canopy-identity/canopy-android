package com.canopyio

import java.io.File
import java.io.IOException
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The file store and its AES-GCM sealing, with a software key in place of the Keystore's: the
 * Keystore exists only on a device.
 */
class KeystoreTokenStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun softwareKey(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun store(file: File, key: SecretKey = softwareKey()) =
        KeystoreTokenStore(file, AesGcmCipher { key })

    @Test
    fun writesReadsReplacesAndDeletes() {
        val file = File(folder.root, "sessions/one")
        val store = store(file)

        assertNull(store.read())

        store.write("first".toByteArray())

        assertArrayEquals("first".toByteArray(), store.read())

        store.write("second".toByteArray())

        assertArrayEquals("second".toByteArray(), store.read())
        assertFalse(File(file.parentFile, "one.new").exists())

        store.delete()
        store.delete()

        assertNull(store.read())
        assertFalse(file.exists())
    }

    /**
     * A file that cannot be removed (its directory refuses it) is emptied before the store throws,
     * and an empty file reads as no session, so the session is not restored at the next launch.
     */
    @Test
    fun aFileThatCannotBeDeletedIsEmptiedAndReadsAsNoSession() {
        val directory = File(folder.root, "sessions")
        val file = File(directory, "one")
        val store = store(file)

        store.write("refresh-token-value".toByteArray())
        assertTrue(directory.setWritable(false))

        try {
            try {
                store.delete()
                fail("Expected the delete to throw")
            } catch (_: IOException) {
                // The caller is told.
            }

            assertTrue(file.exists())
            assertEquals(0L, file.length())
            assertNull(store.read())
        } finally {
            directory.setWritable(true)
        }
    }

    @Test
    fun fileHoldsNoPlainText() {
        val file = File(folder.root, "session")

        store(file).write("refresh-token-value".toByteArray())

        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("refresh-token-value"))
    }

    @Test
    fun eachValueGetsAFreshIv() {
        val cipher = AesGcmCipher(softwareKey().let { key -> { key } })
        val one = cipher.encrypt("same".toByteArray())
        val two = cipher.encrypt("same".toByteArray())

        assertEquals(12, one[0].toInt())
        assertFalse(one.contentEquals(two))
        assertArrayEquals("same".toByteArray(), cipher.decrypt(two))
    }

    /** A file another key sealed, as after the app's data is restored elsewhere, reads as none. */
    @Test
    fun fileThatNoLongerDecryptsIsDeleted() {
        val file = File(folder.root, "session")

        store(file).write("value".toByteArray())

        assertNull(store(file).read())
        assertFalse(file.exists())
    }

    @Test
    fun truncatedOrTamperedFileIsDeleted() {
        val file = File(folder.root, "session")
        val key = softwareKey()

        store(file, key).write("value".toByteArray())

        val sealed = file.readBytes()

        sealed[sealed.size - 1] = (sealed[sealed.size - 1] + 1).toByte()
        file.writeBytes(sealed)

        assertNull(store(file, key).read())
        assertFalse(file.exists())

        file.writeBytes(byteArrayOf(12, 1, 2))

        assertNull(store(file, key).read())
        assertFalse(file.exists())

        file.writeBytes(ByteArray(0))

        assertNull(store(file, key).read())
        assertFalse(file.exists())
    }

    @Test
    fun tamperingIsDetectedByTheCipher() {
        val cipher = AesGcmCipher(softwareKey().let { key -> { key } })
        val sealed = cipher.encrypt("value".toByteArray())

        sealed[1] = (sealed[1] + 1).toByte()

        try {
            cipher.decrypt(sealed)
            fail("A changed IV decrypted.")
        } catch (_: AEADBadTagException) {
            assertTrue(true)
        }
    }
}
