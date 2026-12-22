package com.example.data.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts user-provided SMTP app password with an AES-256-GCM key stored in Android Keystore.
 * No personal password is ever embedded in source code or stored in plaintext.
 */
class SecureCredentialStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveSmtpPassword(password: String) {
        if (password.isEmpty()) {
            prefs.edit().remove(KEY_SMTP_CIPHER).remove(KEY_SMTP_IV).apply()
            return
        }
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString(KEY_SMTP_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_SMTP_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        }
    }

    fun getSmtpPassword(): String {
        val cipherB64 = prefs.getString(KEY_SMTP_CIPHER, null) ?: return ""
        val ivB64 = prefs.getString(KEY_SMTP_IV, null) ?: return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val decrypted = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
            String(decrypted, Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun hasSmtpPassword(): Boolean = prefs.contains(KEY_SMTP_CIPHER)

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "sentinelle_secure_smtp"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "sentinelle_smtp_master_key"
        private const val KEY_SMTP_CIPHER = "smtp_cipher"
        private const val KEY_SMTP_IV = "smtp_iv"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
