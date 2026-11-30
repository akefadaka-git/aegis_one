package org.akefadaka.aegis

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultCryptoEngineTest {
    private class TestProtector : VaultCryptoEngine.DeviceKeyProtector {
        private val keys = mutableMapOf<String, ByteArray>()
        private val random = SecureRandom()

        override fun wrap(vaultId: String, dataKey: ByteArray): VaultCryptoEngine.WrappedKey {
            val key = keys.getOrPut(vaultId) { ByteArray(32).also(random::nextBytes) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
            return VaultCryptoEngine.WrappedKey(cipher.iv, cipher.doFinal(dataKey))
        }

        override fun unwrap(vaultId: String, wrapped: VaultCryptoEngine.WrappedKey): ByteArray {
            val key = keys[vaultId] ?: error("test device key unavailable")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, wrapped.nonce))
            return cipher.doFinal(wrapped.ciphertext)
        }

        override fun delete(vaultId: String) {
            keys.remove(vaultId)?.fill(0)
        }
    }

    @Test
    fun createsRandomRecoveryCodeAndDeviceUnlocksPayload() {
        val protector = TestProtector()
        val first = VaultCryptoEngine.create("private note".toByteArray(), protector)
        val second = VaultCryptoEngine.create("another note".toByteArray(), protector)

        assertEquals(64, first.recoveryCode.length)
        assertNotEquals(first.recoveryCode, second.recoveryCode)
        assertArrayEquals("private note".toByteArray(),
            VaultCryptoEngine.openWithDevice(first.envelope, protector))
    }

    @Test
    fun recoveryCodeRestoresDataAndRotatesDeviceKeyWrap() {
        val oldProtector = TestProtector()
        val created = VaultCryptoEngine.create("recovery fixture".toByteArray(), oldProtector)
        oldProtector.delete(created.envelope.id)

        val newProtector = TestProtector()
        val (recoveredEnvelope, plaintext) =
            VaultCryptoEngine.recover(created.envelope, created.recoveryCode, newProtector)

        assertArrayEquals("recovery fixture".toByteArray(), plaintext)
        assertArrayEquals("recovery fixture".toByteArray(),
            VaultCryptoEngine.openWithDevice(recoveredEnvelope, newProtector))
        plaintext.fill(0)
    }

    @Test
    fun wrongRecoveryCodeAndTamperedCiphertextAreRejected() {
        val protector = TestProtector()
        val created = VaultCryptoEngine.create("authenticated data".toByteArray(), protector)
        assertThrows(Exception::class.java) {
            VaultCryptoEngine.recover(created.envelope, "0".repeat(64), TestProtector())
        }

        val modified = created.envelope.payloadCiphertext.copyOf()
        modified[modified.lastIndex] = (modified.last().toInt() xor 1).toByte()
        val tampered = created.envelope.copy(payloadCiphertext = modified)
        assertThrows(Exception::class.java) {
            VaultCryptoEngine.openWithDevice(tampered, protector)
        }
    }

    @Test
    fun rejectsMalformedRecoveryCodesAndOversizedPayloads() {
        assertThrows(IllegalArgumentException::class.java) {
            VaultCryptoEngine.recover(
                VaultCryptoEngine.create(byteArrayOf(1), TestProtector()).envelope,
                "not-a-recovery-code",
                TestProtector()
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            VaultCryptoEngine.create(ByteArray(10 * 1024 * 1024 + 1), TestProtector())
        }
    }

    @Test
    fun payloadReplacementUsesFreshAuthenticatedEncryption() {
        val protector = TestProtector()
        val created = VaultCryptoEngine.create("before".toByteArray(), protector)
        val replaced = VaultCryptoEngine.replacePayload(created.envelope, "after".toByteArray(), protector)

        assertArrayEquals("after".toByteArray(), VaultCryptoEngine.openWithDevice(replaced, protector))
        assertNotEquals(created.envelope.payloadNonce.toList(), replaced.payloadNonce.toList())
    }
}
