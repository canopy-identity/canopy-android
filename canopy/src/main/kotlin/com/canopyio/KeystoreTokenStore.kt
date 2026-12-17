package com.canopyio

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.canopyio.support.Base64Url
import java.io.File
import java.io.IOException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * A store that keeps the session in a file in the app's private storage, encrypted with AES-GCM
 * under a key held in the Android Keystore.
 *
 * The key never leaves the Keystore, so the file alone cannot be decrypted, and the file lives in
 * the app's no-backup directory, so it is never copied to another device by a backup. A file that
 * no longer decrypts (the key was removed, for example when the app's data was restored onto
 * another device) is deleted and reads as no session.
 */
public class KeystoreTokenStore
internal constructor(private val file: File, private val cipher: TokenCipher) : TokenStore {
    /**
     * A store for the session named `name` in `context`'s app. Two clients that share a name share
     * one session.
     */
    public constructor(
        context: Context,
        name: String,
    ) : this(
        File(File(context.noBackupFilesDir, DIRECTORY), Base64Url.sha256(name)),
        AesGcmCipher(KeystoreKey(KEY_ALIAS)),
    )

    /**
     * The stored value, or `null` when there is none or it no longer decrypts. An empty file, which
     * a delete that could not remove the file leaves, does not decrypt.
     */
    override fun read(): ByteArray? {
        if (!file.exists()) {
            return null
        }

        val sealed = file.readBytes()

        return try {
            cipher.decrypt(sealed)
        } catch (_: AEADBadTagException) {
            file.delete()
            null
        } catch (_: IllegalArgumentException) {
            file.delete()
            null
        }
    }

    /** Replace the stored value: written to a new file, then moved over the old one. */
    override fun write(data: ByteArray) {
        val directory = file.parentFile

        if (directory != null && !directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Could not create $directory.")
        }

        val temporary = File(directory, "${file.name}.new")

        temporary.writeBytes(cipher.encrypt(data))

        if (!temporary.renameTo(file)) {
            temporary.delete()

            throw IOException("Could not replace $file.")
        }
    }

    /**
     * Remove the stored value. Removing one that is not there is not an error. A file that cannot
     * be removed is emptied first, so it reads as no session, and then the failure is thrown.
     */
    override fun delete() {
        if (file.exists() && !file.delete()) {
            try {
                file.writeBytes(ByteArray(0))
            } catch (_: IOException) {
                // The failure to remove it is what the caller is told.
            }

            throw IOException("Could not delete $file.")
        }
    }

    internal companion object {
        /** The directory under the no-backup directory that holds every session file. */
        const val DIRECTORY = "com.canopy-io.session"

        /** The Keystore alias of the key that encrypts every session file of the app. */
        const val KEY_ALIAS = "com.canopy-io.session"
    }
}

/**
 * How a [KeystoreTokenStore] seals its value. Tests replace the Keystore key with one in memory.
 */
internal interface TokenCipher {
    fun encrypt(plain: ByteArray): ByteArray

    /**
     * The value `sealed` holds. Throws `AEADBadTagException` or `IllegalArgumentException` when it
     * was not sealed with this key, and another `GeneralSecurityException` when the key cannot be
     * used now.
     */
    fun decrypt(sealed: ByteArray): ByteArray
}

/** Where the AES key comes from. */
internal fun interface KeyProvider {
    fun key(): SecretKey
}

/**
 * AES-256 in GCM with a 128-bit tag. A sealed value is the IV's length in one byte, the IV, then
 * the ciphertext and tag. Each value gets a fresh IV, chosen by the cipher.
 */
internal class AesGcmCipher(private val keys: KeyProvider) : TokenCipher {
    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(Cipher.ENCRYPT_MODE, keys.key())

        val iv = cipher.iv
        val sealed = cipher.doFinal(plain)

        return byteArrayOf(iv.size.toByte()) + iv + sealed
    }

    override fun decrypt(sealed: ByteArray): ByteArray {
        val ivLength = sealed.firstOrNull()?.toInt() ?: throw IllegalArgumentException("Empty.")

        if (ivLength !in 12..16 || sealed.size < 1 + ivLength + TAG_BYTES) {
            throw IllegalArgumentException("Not a sealed value.")
        }

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.DECRYPT_MODE,
            keys.key(),
            GCMParameterSpec(TAG_BYTES * 8, sealed, 1, ivLength),
        )

        return cipher.doFinal(sealed, 1 + ivLength, sealed.size - 1 - ivLength)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BYTES = 16
    }
}

/**
 * The app's AES key in the Android Keystore, made on first use. It is not bound to the person
 * unlocking the device, so the session can be refreshed while the app runs in the background.
 *
 * One thread at a time looks the key up: two clients making it at once would each generate one
 * under the same alias, and the session sealed with the first would no longer decrypt.
 */
internal class KeystoreKey(private val alias: String) : KeyProvider {
    override fun key(): SecretKey = synchronized(LOCK) { findOrGenerate() }

    private fun findOrGenerate(): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER)

        keyStore.load(null)

        val existing = keyStore.getKey(alias, null)

        if (existing is SecretKey) {
            return existing
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)

        generator.init(
            KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )

        return generator.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        val LOCK = Any()
    }
}
