package org.akefadaka.aegis

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

/**
 * Test-only Android Keystore substrate checks.
 *
 * Uses one ephemeral AES key per test, synthetic in-memory bytes only, and
 * deletes the alias in finally. This does not exercise or modify core/vault.
 * CI executes this suite on a native Linux ARM64 API 35 guest using the checksum-pinned TCG emulator.
 * CI also verifies the exact-SHA APK pair before installation and preserves the test report.
 */
@RunWith(AndroidJUnit4::class)
class AndroidKeystoreCustodyTest {
    @Test
    fun generatedKeyIsNonExportableAndSupportsSyntheticRoundTrip() {
        withEphemeralKey { key ->
            assertNull("Android Keystore AES key must not be exportable", key.encoded)
            val plaintext = syntheticFixture()
            var encrypted: EncryptedPayload? = null
            var recovered: ByteArray? = null
            try {
                encrypted = encrypt(key, plaintext)
                recovered = decrypt(key, encrypted)
                assertArrayEquals(plaintext, recovered)
                assertNotNull("GCM nonce must be present", encrypted.iv)
                assertEquals("Unexpected GCM nonce length", GCM_NONCE_BYTES, encrypted.iv.size)
                Log.i(TAG, "PASS: non-exportable Keystore AES key; synthetic AES-GCM round trip")
                Log.i(TAG, "Key security level: ${securityLevel(key)}")
            } finally {
                plaintext.fill(0)
                recovered?.fill(0)
                encrypted?.ciphertext?.fill(0)
            }
        }
    }

    @Test
    fun modifiedCiphertextIsRejected() {
        withEphemeralKey { key ->
            val plaintext = syntheticFixture()
            val encrypted = encrypt(key, plaintext)
            val modified = encrypted.ciphertext.copyOf()
            modified[modified.lastIndex] = (modified.last().toInt() xor 0x01).toByte()
            try {
                try {
                    decrypt(key, EncryptedPayload(encrypted.iv, modified))
                    fail("Modified AES-GCM ciphertext was accepted")
                } catch (_: AEADBadTagException) {
                    Log.i(TAG, "PASS: modified ciphertext rejected by authentication tag")
                }
            } finally {
                plaintext.fill(0)
                encrypted.ciphertext.fill(0)
                modified.fill(0)
            }
        }
    }

    @Test
    fun keyAliasIsRemovedAfterEachTest() {
        val alias = newAlias()
        try {
            createKey(alias)
            val store = keyStore()
            assertNotNull(store.getKey(alias, null))
        } finally {
            keyStore().deleteEntry(alias)
        }
        assertNull("Ephemeral test alias must be deleted", keyStore().getKey(alias, null))
        Log.i(TAG, "PASS: ephemeral Keystore alias removed")
    }

    private inline fun withEphemeralKey(block: (SecretKey) -> Unit) {
        val alias = newAlias()
        try {
            block(createKey(alias))
        } finally {
            keyStore().deleteEntry(alias)
        }
    }

    private fun createKey(alias: String): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(key: SecretKey, plaintext: ByteArray): EncryptedPayload {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return EncryptedPayload(cipher.iv.copyOf(), cipher.doFinal(plaintext))
    }

    private fun decrypt(key: SecretKey, payload: EncryptedPayload): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(GCM_TAG_BITS, payload.iv)
        )
        return cipher.doFinal(payload.ciphertext)
    }

    private fun securityLevel(key: SecretKey): String {
        val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
        val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (info.securityLevel) {
                KeyProperties.SECURITY_LEVEL_STRONGBOX -> "STRONGBOX"
                KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TRUSTED_ENVIRONMENT"
                KeyProperties.SECURITY_LEVEL_SOFTWARE -> "SOFTWARE"
                else -> "UNKNOWN"
            }
        } else {
            if (info.isInsideSecureHardware) "HARDWARE_BACKED_UNSPECIFIED" else "SOFTWARE"
        }
    }

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun newAlias(): String = "aegis-custody-test-${UUID.randomUUID()}"

    private fun syntheticFixture(): ByteArray =
        ByteArray(64) { index -> ((index * 37 + 11) and 0xff).toByte() }

    private data class EncryptedPayload(val iv: ByteArray, val ciphertext: ByteArray)

    private companion object {
        const val TAG = "AegisKeystoreTest"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_NONCE_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
