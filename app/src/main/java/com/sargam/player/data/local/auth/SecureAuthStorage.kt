package com.sargam.player.data.local.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SecureAuthStorage stores YouTube Music session cookies and SAPISID tokens
 * using hardware-backed AES-256-GCM encryption via AndroidKeyStore.
 *
 * Plaintext credentials are never written to disk, Room, DataStore, logs,
 * or backup files. The backing SharedPreferences file ("sargam_secure_auth.xml")
 * contains only IVs and ciphertexts and is excluded from system backups.
 */
@Singleton
class SecureAuthStorage(
    private val context: Context?,
    private val customPrefs: SharedPreferences? = null,
    private val customFilesDir: File? = null
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(context, null, null)

    companion object {
        const val PREFS_NAME = "sargam_secure_auth"
        private const val KEY_ALIAS = "sargam_yt_auth_aes_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128

        private const val KEY_ENCRYPTED_COOKIES = "enc_cookies"
        private const val KEY_ENCRYPTED_SAPISID = "enc_sapisid"
    }

    private val prefs: SharedPreferences by lazy {
        customPrefs ?: requireNotNull(context) { "Context cannot be null when customPrefs is not provided" }
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val filesDirectory: File by lazy {
        customFilesDir ?: requireNotNull(context) { "Context cannot be null when customFilesDir is not provided" }
            .filesDir
    }

    @Volatile
    private var cachedKey: SecretKey? = null

    /**
     * Resolves an AES-256 secret key from AndroidKeyStore, or falls back to
     * a local keyfile during JVM unit test environments.
     */
    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }

        val hasAndroidKeyStore = try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            true
        } catch (_: Exception) {
            false
        }

        val key = if (hasAndroidKeyStore) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
                entry?.secretKey ?: generateAndroidKeyStoreKey()
            } else {
                generateAndroidKeyStoreKey()
            }
        } else {
            getOrCreateFallbackKey()
        }

        cachedKey = key
        return key
    }

    private fun generateAndroidKeyStoreKey(): SecretKey {
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun getOrCreateFallbackKey(): SecretKey {
        val fallbackFile = File(filesDirectory, ".sargam_auth_fallback.key")
        if (fallbackFile.exists() && fallbackFile.length() == 32L) {
            val bytes = fallbackFile.readBytes()
            return SecretKeySpec(bytes, "AES")
        }

        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        try {
            fallbackFile.parentFile?.mkdirs()
            fallbackFile.writeBytes(randomBytes)
        } catch (_: Exception) {}
        return SecretKeySpec(randomBytes, "AES")
    }

    private fun encrypt(plainText: String): String {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    private fun decrypt(encryptedBase64: String): String? {
        return try {
            val combined = Base64.getDecoder().decode(encryptedBase64)
            if (combined.size <= GCM_IV_LENGTH_BYTES) return null

            val iv = ByteArray(GCM_IV_LENGTH_BYTES)
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH_BYTES)

            val cipherBytes = ByteArray(combined.size - GCM_IV_LENGTH_BYTES)
            System.arraycopy(combined, GCM_IV_LENGTH_BYTES, cipherBytes, 0, cipherBytes.size)

            val secretKey = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plainBytes = cipher.doFinal(cipherBytes)
            String(plainBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Stores session cookies and SAPISID encrypted on disk.
     */
    fun saveCredentials(cookies: String, sapisid: String) {
        val encCookies = encrypt(cookies)
        val encSapisid = encrypt(sapisid)
        prefs.edit()
            .putString(KEY_ENCRYPTED_COOKIES, encCookies)
            .putString(KEY_ENCRYPTED_SAPISID, encSapisid)
            .commit()
    }

    /**
     * Retrieves decrypted session cookies.
     */
    fun getCookies(): String? {
        val enc = prefs.getString(KEY_ENCRYPTED_COOKIES, null) ?: return null
        return decrypt(enc)
    }

    /**
     * Retrieves decrypted SAPISID token.
     */
    fun getSapisid(): String? {
        val enc = prefs.getString(KEY_ENCRYPTED_SAPISID, null) ?: return null
        return decrypt(enc)
    }

    /**
     * Returns true if encrypted credentials exist in storage.
     */
    fun hasCredentials(): Boolean {
        return prefs.contains(KEY_ENCRYPTED_COOKIES) && prefs.contains(KEY_ENCRYPTED_SAPISID)
    }

    /**
     * Permanently wipes stored credentials from disk.
     */
    fun clear() {
        prefs.edit().clear().commit()
    }

    /**
     * Returns the backing SharedPreferences instance (for unit test inspection).
     */
    fun getRawPreferences(): SharedPreferences = prefs
}
