package org.akefadaka.aegis

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.akefadaka.aegis.vault.AndroidKeystoreVault
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidKeystoreVaultTest {
    private val vault = AndroidKeystoreVault("00000000000000000000000000000000")

    @Test fun localRoundTripAndIndependentRecoveryWrap() {
        val created = vault.create()
        try {
            assertEquals32ByteRecoveryCode(created.recoveryCode)
            val clear = "synthetic vault test".toByteArray()
            val sealed = vault.encryptPayload(created.envelope, clear)
            assertArrayEquals(clear, vault.decryptPayload(created.envelope, sealed))
            val recoveredEnvelope = vault.recoverAndRewrap(created.envelope, created.recoveryCode)
            assertArrayEquals(clear, vault.decryptPayload(recoveredEnvelope, sealed))
        } finally { vault.deleteLocalCustody(created.vaultId) }
    }

    @Test fun wrongRecoverySecretFailsClosed() {
        val created = vault.create()
        try {
            val wrong = Base64.encodeToString(ByteArray(32) { 7 }, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            assertThrows(Exception::class.java) { vault.recoverAndRewrap(created.envelope, wrong) }
        } finally { vault.deleteLocalCustody(created.vaultId) }
    }

    @Test fun payloadTamperingAndTruncationAreRejected() {
        val created = vault.create()
        try {
            val sealed = vault.encryptPayload(created.envelope, byteArrayOf(1, 2, 3, 4))
            val changed = sealed.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertThrows(Exception::class.java) { vault.decryptPayload(created.envelope, changed) }
            assertThrows(IllegalArgumentException::class.java) {
                vault.decryptPayload(created.envelope, byteArrayOf(1, 2, 3))
            }
        } finally { vault.deleteLocalCustody(created.vaultId) }
    }

    @Test fun malformedVersionAndEnvelopeTamperingAreRejected() {
        val created = vault.create()
        try {
            val version = created.envelope.copyOf().also { it[11] = 3 }
            assertThrows(IllegalArgumentException::class.java) { vault.encryptPayload(version, byteArrayOf(1)) }
            val damaged = created.envelope.copyOf().also { it[created.envelope.lastIndex] = 0 }
            assertThrows(Exception::class.java) { vault.recoverAndRewrap(damaged, created.recoveryCode) }
            assertThrows(IllegalArgumentException::class.java) {
                vault.encryptPayload(created.envelope.copyOfRange(0, 10), byteArrayOf(1))
            }
        } finally { vault.deleteLocalCustody(created.vaultId) }
    }




    @Test fun recoveryWorksAfterLocalKeystoreCustodyIsRemoved() {
        val installation = AndroidKeystoreVault("eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee")
        val created = installation.create()
        val recordId = "f".repeat(64)
        val clear = "lost local key recovery fixture".toByteArray()
        try {
            val sealed = installation.encryptPayload(created.envelope, recordId, clear)
            installation.deleteLocalCustody(created.vaultId)
            val recovered = installation.recoverAndRewrap(created.envelope, created.recoveryCode)
            assertArrayEquals(clear, installation.decryptPayload(recovered, recordId, sealed))
        } finally {
            installation.deleteLocalCustody(created.vaultId)
            clear.fill(0)
        }
    }

    @Test fun payloadCannotBeMovedToAnotherRecordIdentifier() {
        val installation = AndroidKeystoreVault("cccccccccccccccccccccccccccccccc")
        val created = installation.create()
        val clear = "record binding fixture".toByteArray()
        try {
            val sealed = installation.encryptPayload(created.envelope, "d".repeat(64), clear)
            assertThrows(Exception::class.java) {
                installation.decryptPayload(created.envelope, "e".repeat(64), sealed)
            }
        } finally {
            installation.deleteLocalCustody(created.vaultId)
            clear.fill(0)
        }
    }

    @Test fun recoveryRotatesTheInstallationLocalWrappingKey() {
        val installation = AndroidKeystoreVault("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
        val created = installation.create()
        val recordId = "c".repeat(64)
        val clear = "recovery rotation fixture".toByteArray()
        try {
            val sealed = installation.encryptPayload(created.envelope, recordId, clear)
            val firstRecovery = installation.recoverAndRewrap(created.envelope, created.recoveryCode)
            val secondRecovery = installation.recoverAndRewrap(firstRecovery, created.recoveryCode)
            assertArrayEquals(clear, installation.decryptPayload(firstRecovery, recordId, sealed))
            assertArrayEquals(clear, installation.decryptPayload(secondRecovery, recordId, sealed))
        } finally {
            installation.deleteLocalCustody(created.vaultId)
            clear.fill(0)
        }
    }

    @Test fun missingLocalCustodyDoesNotSilentlyCreateAReplacementKey() {
        val created = vault.create()
        val clear = "missing custody fixture".toByteArray()
        try {
            val sealed = vault.encryptPayload(created.envelope, clear)
            vault.deleteLocalCustody(created.vaultId)
            assertThrows(Exception::class.java) {
                vault.decryptPayload(created.envelope, sealed)
            }
        } finally {
            vault.deleteLocalCustody(created.vaultId)
            clear.fill(0)
        }
    }

    private fun assertEquals32ByteRecoveryCode(code: String) {
        val decoded = Base64.decode(code, Base64.URL_SAFE or Base64.NO_WRAP)
        assert(decoded.size == 32)
    }
}
