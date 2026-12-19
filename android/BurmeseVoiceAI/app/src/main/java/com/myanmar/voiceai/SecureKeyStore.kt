package com.myanmar.voiceai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keeps the user's Gemini API key encrypted with a non-exportable Android Keystore key. */
object SecureKeyStore {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "BurmeseVoiceAI.GeminiKey"
    private const val PREFS_NAME = "voice_ai_secure_prefs"
    private const val PREF_API_KEY = "encrypted_gemini_api_key"
    private const val GCM_TAG_BITS = 128

    fun hasKey(context: Context): Boolean = read(context).isNotBlank()

    fun save(context: Context, apiKey: String) {
        require(apiKey.isNotBlank()) { "API key is empty" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(apiKey.toByteArray(StandardCharsets.UTF_8))
        val iv = cipher.iv
        val payload = ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(iv.size.toByte())
            .put(iv)
            .put(encrypted)
            .array()

        preferences(context).edit()
            .putString(PREF_API_KEY, Base64.encodeToString(payload, Base64.NO_WRAP))
            .apply()
    }

    fun read(context: Context): String {
        val encoded = preferences(context).getString(PREF_API_KEY, null) ?: return ""
        return try {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            require(payload.isNotEmpty())
            val ivLength = payload[0].toInt() and 0xff
            require(ivLength in 12..16 && payload.size > 1 + ivLength)

            val iv = payload.copyOfRange(1, 1 + ivLength)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            val plaintext = cipher.doFinal(payload, 1 + ivLength, payload.size - 1 - ivLength)
            String(plaintext, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            // A restored/corrupt ciphertext cannot be decrypted with this device's Keystore key.
            clear(context)
            ""
        }
    }

    fun clear(context: Context) {
        preferences(context).edit().remove(PREF_API_KEY).apply()
        runCatching {
            KeyStore.getInstance(KEYSTORE).apply {
                load(null)
                if (containsAlias(KEY_ALIAS)) deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }
}
