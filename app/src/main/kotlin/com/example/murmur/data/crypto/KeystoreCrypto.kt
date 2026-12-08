package com.example.murmur.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface TextEncryptor {
  fun encrypt(plaintext: String): String
  fun decrypt(ciphertext: String): String
}

/**
 * Encrypts note content at rest using a hardware-backed AES-256-GCM key stored in AndroidKeyStore.
 * Falls back gracefully if a legacy plaintext string is encountered during migration/restore.
 */
class AndroidKeystoreEncryptor(
  private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : TextEncryptor {

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(keyAlias, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      keyAlias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  override fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
    val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
    return "$PREFIX$ivB64:$dataB64"
  }

  override fun decrypt(ciphertext: String): String {
    if (ciphertext.isEmpty()) return ""
    if (!ciphertext.startsWith(PREFIX)) return ciphertext
    val payload = ciphertext.removePrefix(PREFIX)
    val sep = payload.indexOf(':')
    if (sep <= 0) return ""
    return runCatching {
      val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
      val data = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
      String(cipher.doFinal(data), Charsets.UTF_8)
    }.getOrDefault("")
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val DEFAULT_KEY_ALIAS = "murmur_notes_master_key_v1"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val PREFIX = "enc1:"
  }
}

class PassThroughEncryptor : TextEncryptor {
  override fun encrypt(plaintext: String): String = plaintext
  override fun decrypt(ciphertext: String): String = ciphertext
}
