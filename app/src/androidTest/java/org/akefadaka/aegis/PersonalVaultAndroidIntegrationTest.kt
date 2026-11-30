package org.akefadaka.aegis

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.AEADBadTagException

/**
 * Exercises the actual vault crypto core with Android Keystore on an API 35 emulator.
 * Synthetic plaintext only; each generated Keystore alias is removed in finally.
 */
@RunWith(AndroidJUnit4::class)
class PersonalVaultAndroidIntegrationTest {
    @Test
    fun realKeystoreKeyIsNonExportableAndVaultRoundTrips() {
        val protector = AndroidKeystoreVaultProtector()
        val created = VaultCryptoEngine.create("synthetic personal vault fixture".toByteArray(), protector)
        val alias = "aegis-personal-vault-${created.envelope.id}"
        try {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val key = store.getKey(alias, null)
            assertNotNull("Vault wrapping key was not created in Android Keystore", key)
            assertNull("Vault wrapping key must be non-exportable", (key as javax.crypto.SecretKey).encoded)

            val opened = VaultCryptoEngine.openWithDevice(created.envelope, protector)
            assertArrayEquals("synthetic personal vault fixture".toByteArray(), opened)
            opened.fill(0)

            val tampered = created.envelope.copy(
                payloadCiphertext = created.envelope.payloadCiphertext.copyOf().also {
                    it[it.lastIndex] = (it.last().toInt() xor 1).toByte()
                }
            )
            try {
                VaultCryptoEngine.openWithDevice(tampered, protector)
                throw AssertionError("Tampered vault ciphertext was accepted")
            } catch (_: AEADBadTagException) {
                // Expected: AES-GCM authentication rejects modification.
            }
        } finally {
            protector.delete(created.envelope.id)
        }
    }

    @Test
    fun recoveryCodeRebuildsDeviceWrapAfterLocalKeystoreKeyLoss() {
        val originalProtector = AndroidKeystoreVaultProtector()
        val created = VaultCryptoEngine.create("recovery after key loss".toByteArray(), originalProtector)
        originalProtector.delete(created.envelope.id)

        val replacementProtector = AndroidKeystoreVaultProtector()
        try {
            val (recoveredEnvelope, plaintext) = VaultCryptoEngine.recover(
                created.envelope, created.recoveryCode, replacementProtector
            )
            assertArrayEquals("recovery after key loss".toByteArray(), plaintext)
            val reopened = VaultCryptoEngine.openWithDevice(recoveredEnvelope, replacementProtector)
            assertArrayEquals("recovery after key loss".toByteArray(), reopened)
            plaintext.fill(0)
            reopened.fill(0)
        } finally {
            replacementProtector.delete(created.envelope.id)
        }
    }
}
