package com.swifra.browser.core.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String,
    val keyVersion: Int = 1
)

data class WrappedDekBundle(
    val wrappedDekBase64: String,
    val wrapIvBase64: String,
    val saltBase64: String,
    val kdfAlgorithm: String = "PBKDF2WithHmacSHA256",
    val kdfIterations: Int = SyncCryptoManager.PBKDF2_ITERATIONS
)

/**
 * Zero-Knowledge End-to-End Encryption (E2EE) manager for Swifra Cloud Sync.
 *
 * Key Hierarchy:
 * 1. User Sync Passphrase + random 16-byte salt -> 256-bit KEK via PBKDF2WithHmacSHA256
 *    (600,000 iterations; KDF metadata stored in [WrappedDekBundle] for future Argon2id migration).
 * 2. Random 256-bit Data Encryption Key (DEK) wrapped by KEK using AES-256-GCM.
 *    Only the wrapped DEK + salt are uploaded to Cloud Firestore — Firebase never sees the DEK.
 * 3. All synced records (bookmarks, history, tabs, settings, passwords) are encrypted with DEK
 *    using AES-256-GCM, a fresh 96-bit CSPRNG nonce per write, and AAD (uid + recordId).
 * 4. For convenience, the unwrapped DEK can be locally cached encrypted under an
 *    Android Keystore hardware-backed AES-256-GCM key.
 */
@Singleton
class SyncCryptoManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val secureRandom = SecureRandom()

    @Volatile
    private var activeDek: SecretKey? = null

    fun isUnlocked(): Boolean = activeDek != null

    fun lock() {
        activeDek = null
    }

    /**
     * Generates a fresh 256-bit DEK and wraps it with a KEK derived from [passphrase].
     * Also caches the DEK locally in Android Keystore so the user doesn't re-enter
     * their passphrase on every app launch.
     */
    fun initializeNewSyncVault(passphrase: CharArray): WrappedDekBundle {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val kek = deriveKek(passphrase, salt, PBKDF2_ITERATIONS)

        val dekBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val dek = SecretKeySpec(dekBytes, "AES")

        val wrapIv = ByteArray(GCM_NONCE_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
        val wrappedDek = cipher.doFinal(dekBytes)

        activeDek = dek
        cacheDekInAndroidKeystore(dekBytes)

        return WrappedDekBundle(
            wrappedDekBase64 = Base64.encodeToString(wrappedDek, Base64.NO_WRAP),
            wrapIvBase64 = Base64.encodeToString(wrapIv, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        )
    }

    /**
     * Unwraps an existing [WrappedDekBundle] fetched from Cloud Firestore on a new device
     * using the user's Sync Passphrase.
     */
    fun unlockWithPassphrase(passphrase: CharArray, bundle: WrappedDekBundle): Boolean {
        return try {
            val salt = Base64.decode(bundle.saltBase64, Base64.NO_WRAP)
            val wrapIv = Base64.decode(bundle.wrapIvBase64, Base64.NO_WRAP)
            val wrappedDek = Base64.decode(bundle.wrappedDekBase64, Base64.NO_WRAP)

            val kek = deriveKek(passphrase, salt, bundle.kdfIterations)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
            val dekBytes = cipher.doFinal(wrappedDek)

            activeDek = SecretKeySpec(dekBytes, "AES")
            cacheDekInAndroidKeystore(dekBytes)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Restores the locally cached DEK using the device's Android Keystore master key.
     */
    fun unlockFromLocalKeystore(): Boolean {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val encDekB64 = prefs.getString(KEY_CACHED_DEK, null) ?: return false
            val ivB64 = prefs.getString(KEY_CACHED_DEK_IV, null) ?: return false

            val ksKey = getOrCreateKeystoreKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                ksKey,
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            val dekBytes = cipher.doFinal(Base64.decode(encDekB64, Base64.NO_WRAP))
            activeDek = SecretKeySpec(dekBytes, "AES")
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearLocalKeystoreCache() {
        activeDek = null
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Encrypts [plaintext] using AES-256-GCM with a fresh 96-bit nonce and optional [aad]
     * (e.g., "$firebaseUid:$recordId") to prevent ciphertext swapping across records.
     */
    fun encrypt(plaintext: String, aad: String = ""): EncryptedPayload {
        val dek = activeDek ?: throw IllegalStateException("Sync vault is locked.")
        val iv = ByteArray(GCM_NONCE_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    /**
     * Decrypts an [EncryptedPayload] using AES-256-GCM and verifies the [aad] authentication tag.
     */
    fun decrypt(payload: EncryptedPayload, aad: String = ""): String {
        val dek = activeDek ?: throw IllegalStateException("Sync vault is locked.")
        val iv = Base64.decode(payload.ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP)

        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        }
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun deriveKek(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun cacheDekInAndroidKeystore(dekBytes: ByteArray) {
        val ksKey = getOrCreateKeystoreKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, ksKey)
        val encryptedDek = cipher.doFinal(dekBytes)
        val iv = cipher.iv

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CACHED_DEK, Base64.encodeToString(encryptedDek, Base64.NO_WRAP))
            .putString(KEY_CACHED_DEK_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val PBKDF2_ITERATIONS = 600_000
        private const val GCM_NONCE_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "swifra_sync_local_dek_wrapper"
        private const val PREFS_NAME = "swifra_crypto_cache"
        private const val KEY_CACHED_DEK = "cached_dek"
        private const val KEY_CACHED_DEK_IV = "cached_dek_iv"
    }
}
