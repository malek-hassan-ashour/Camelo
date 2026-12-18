package com.camelo.browser.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface VaultKeyProvider {
    fun getOrCreateKey(): SecretKey
}

/**
 * Hardware-backed (where supported) AES-256-GCM key provider backed by Android Keystore.
 * No raw key material is ever written to disk, preferences, or logs.
 */
class AndroidKeystoreKeyProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : VaultKeyProvider {
    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { keyStore.getKey(keyAlias, null) as? SecretKey }.getOrNull()
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "camelo_vault_aes_gcm_v1"
    }
}

/**
 * Authenticated AES-256-GCM envelope helper: [1 byte version][12 byte IV][ciphertext + 16 byte tag].
 * Uses a fresh random IV per encryption (or Keystore-generated IV when randomizedEncryptionRequired is set).
 */
class CameloKeystoreCrypto(
    private val keyProvider: VaultKeyProvider = AndroidKeystoreKeyProvider(),
) {
    private val secureRandom = SecureRandom()

    fun encrypt(plainBytes: ByteArray): ByteArray {
        val key = keyProvider.getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Android Keystore requires provider-generated IV when randomizedEncryptionRequired = true.
        val isAndroidKeystore = keyProvider is AndroidKeystoreKeyProvider
        if (isAndroidKeystore) {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        } else {
            val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        }
        val iv = cipher.iv
        require(iv != null && iv.size == GCM_IV_LENGTH_BYTES) { "Invalid GCM IV length" }
        val ciphertext = cipher.doFinal(plainBytes)

        val out = ByteArray(1 + iv.size + ciphertext.size)
        out[0] = FORMAT_VERSION
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(ciphertext, 0, out, 1 + iv.size, ciphertext.size)
        return out
    }

    fun decrypt(envelope: ByteArray): ByteArray {
        require(envelope.size > 1 + GCM_IV_LENGTH_BYTES + GCM_TAG_MIN_BYTES) {
            "Encrypted envelope is truncated or invalid"
        }
        require(envelope[0] == FORMAT_VERSION) { "Unsupported vault envelope version" }

        val iv = envelope.copyOfRange(1, 1 + GCM_IV_LENGTH_BYTES)
        val ciphertext = envelope.copyOfRange(1 + GCM_IV_LENGTH_BYTES, envelope.size)
        val key = keyProvider.getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION: Byte = 1
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val GCM_TAG_MIN_BYTES = 16
    }
}
