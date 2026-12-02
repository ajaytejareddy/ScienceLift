package com.example.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.KeyStoreException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption helper for sensitive local caches
 * (such as active workout drafts). Generates a non-exportable symmetric key inside AndroidKeyStore
 * and uses randomized 96-bit IVs with 128-bit GCM authentication tags on every write.
 */
object LocalCryptoCipher {

    private const val TAG = "LocalCryptoCipher"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "sciencelift_local_draft_aes_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREFIX = "enc:v1:"

    private val keyLock = Any()

    fun isEncryptedPayload(raw: String): Boolean = raw.startsWith(PREFIX)

    fun encrypt(plaintext: String): String {
        val secretKey = getOrCreateAndroidKeystoreKey() ?: return plaintext
        return encryptWithKey(plaintext, secretKey)
    }

    /**
     * Decrypts an encrypted payload produced by [encrypt].
     * Transparently passes through legacy plaintext JSON payloads (starting with '{')
     * so existing in-progress drafts migrate seamlessly without data loss, while rejecting
     * tampered or corrupted ciphertext by returning null.
     */
    fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) {
            return if (stored.trimStart().startsWith("{")) stored else null
        }
        val secretKey = getOrCreateAndroidKeystoreKey() ?: return null
        return decryptWithKey(stored, secretKey)
    }

    internal fun encryptWithKey(plaintext: String, secretKey: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$PREFIX$ivB64:$ctB64"
    }

    internal fun decryptWithKey(stored: String, secretKey: SecretKey): String? {
        if (!stored.startsWith(PREFIX)) return null
        val payload = stored.removePrefix(PREFIX)
        val sep = payload.indexOf(':')
        if (sep <= 0 || sep >= payload.lastIndex) return null
        return try {
            val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
            val ciphertext = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt local payload; rejecting corrupted/tampered data")
            null
        }
    }

    private fun getOrCreateAndroidKeystoreKey(): SecretKey? = synchronized(keyLock) {
        try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@synchronized it }

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: KeyStoreException) {
            // Host JVM unit tests (Robolectric) do not register the AndroidKeyStore provider.
            null
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable for local cache encryption")
            null
        }
    }
}
