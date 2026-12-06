package com.example.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts provider API keys with a hardware-backed AES-256-GCM key that never leaves the
 * Android Keystore. Only the ciphertext is written to DataStore, so a backup file, a rooted
 * file browser or a crash dump can never reveal a working credential in clear text.
 */
object SecureStore {
  private const val TAG = "SecureStore"
  private const val KEY_ALIAS = "gemi_secrets_v1"
  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val IV_BYTES = 12
  private const val TAG_BITS = 128

  private fun secretKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    generator.init(
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return generator.generateKey()
  }

  /** Returns `base64(iv).base64(ciphertext)` or null when the platform Keystore is unavailable. */
  fun encrypt(plain: String): String? {
    if (plain.isEmpty()) return null
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, secretKey())
      val payload = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
      val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
      val body = Base64.encodeToString(payload, Base64.NO_WRAP)
      "$iv.$body"
    } catch (e: Exception) {
      Log.w(TAG, "encrypt failed", e)
      null
    }
  }

  fun decrypt(encoded: String?): String? {
    if (encoded.isNullOrBlank()) return null
    val parts = encoded.split('.')
    if (parts.size != 2) return null
    return try {
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val body = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
      String(cipher.doFinal(body), Charsets.UTF_8)
    } catch (e: Exception) {
      // Key invalidated (backup restore, lock screen reset): drop the stale value.
      Log.w(TAG, "decrypt failed", e)
      null
    }
  }
}
