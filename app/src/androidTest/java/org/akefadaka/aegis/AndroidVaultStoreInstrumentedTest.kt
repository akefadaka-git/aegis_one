package org.akefadaka.aegis

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.akefadaka.aegis.vault.AndroidVaultStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidVaultStoreInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun ciphertextExportImportsOnAnotherInstallationWithoutPlaintextOrRecoverySecret() {
        val sourceDir = testDirectory()
        val destinationDir = testDirectory()
        val source = AndroidVaultStore(context, "11111111111111111111111111111111", sourceDir)
        val destination = AndroidVaultStore(context, "22222222222222222222222222222222", destinationDir)
        val recordId = "a".repeat(64)
        val plaintext = "synthetic personal vault record".toByteArray()
        var sourceId: String? = null
        try {
            val created = source.createVault()
            sourceId = created.vaultId
            source.putRecord(created.vaultId, recordId, plaintext)
            val exported = source.exportCiphertextOnly(created.vaultId)

            assertFalse(exported.containsBytes(plaintext))
            assertFalse(exported.containsBytes(created.recoveryCode.toByteArray()))

            val importedId = destination.importCiphertextOnly(exported, created.recoveryCode)
            assertEquals(created.vaultId, importedId)
            assertArrayEquals(plaintext, destination.getRecord(importedId, recordId))
            assertEquals(listOf(created.vaultId), destination.listVaultIds())
            exported.fill(0)
        } finally {
            sourceId?.let { source.deleteVault(it) }
            destination.listVaultIds().forEach(destination::deleteVault)
            sourceDir.deleteRecursively()
            destinationDir.deleteRecursively()
            plaintext.fill(0)
        }
    }

    @Test
    fun wrongRecoverySecretAndTamperedRecordDoNotCreateDestinationVault() {
        val sourceDir = testDirectory()
        val destinationDir = testDirectory()
        val source = AndroidVaultStore(context, "33333333333333333333333333333333", sourceDir)
        val destination = AndroidVaultStore(context, "44444444444444444444444444444444", destinationDir)
        try {
            val created = source.createVault()
            source.putRecord(created.vaultId, "b".repeat(64), "tamper fixture".toByteArray())
            val exported = source.exportCiphertextOnly(created.vaultId)
            assertThrows(Exception::class.java) {
                destination.importCiphertextOnly(exported, "invalid-recovery-secret")
            }
            assertTrue(destination.listVaultIds().isEmpty())

            val tampered = exported.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertThrows(Exception::class.java) {
                destination.importCiphertextOnly(tampered, created.recoveryCode)
            }
            assertTrue(destination.listVaultIds().isEmpty())
            source.deleteVault(created.vaultId)
            exported.fill(0)
            tampered.fill(0)
        } finally {
            source.listVaultIds().forEach(source::deleteVault)
            destination.listVaultIds().forEach(destination::deleteVault)
            sourceDir.deleteRecursively()
            destinationDir.deleteRecursively()
        }
    }

    @Test
    fun replacementRequiresExplicitConfirmationAndPreservesReadableRecords() {
        val sourceDir = testDirectory()
        val destinationDir = testDirectory()
        val source = AndroidVaultStore(context, "55555555555555555555555555555555", sourceDir)
        val destination = AndroidVaultStore(context, "66666666666666666666666666666666", destinationDir)
        val recordId = "c".repeat(64)
        val plaintext = "replace fixture".toByteArray()
        try {
            val created = source.createVault()
            source.putRecord(created.vaultId, recordId, plaintext)
            val exported = source.exportCiphertextOnly(created.vaultId)
            destination.importCiphertextOnly(exported, created.recoveryCode)
            assertThrows(IllegalArgumentException::class.java) {
                destination.importCiphertextOnly(exported, created.recoveryCode)
            }
            destination.importCiphertextOnly(exported, created.recoveryCode, replaceExisting = true)
            assertArrayEquals(plaintext, destination.getRecord(created.vaultId, recordId))
            source.deleteVault(created.vaultId)
            exported.fill(0)
        } finally {
            source.listVaultIds().forEach(source::deleteVault)
            destination.listVaultIds().forEach(destination::deleteVault)
            sourceDir.deleteRecursively()
            destinationDir.deleteRecursively()
            plaintext.fill(0)
        }
    }

    private fun testDirectory(): File =
        File(context.cacheDir, "aegis-vault-test-${UUID.randomUUID()}").apply {
            check(mkdirs())
        }

    private fun ByteArray.containsBytes(needle: ByteArray): Boolean {
        if (needle.isEmpty() || needle.size > size) return false
        return indices.any { start ->
            start + needle.size <= size &&
                needle.indices.all { offset -> this[start + offset] == needle[offset] }
        }
    }
}
