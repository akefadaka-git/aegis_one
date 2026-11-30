package org.akefadaka.aegis

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.akefadaka.aegis.vault.AndroidVaultStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class AndroidVaultStoreTest {
    @Test
    fun persistentCiphertextOnlyExportImportsAndRecoversOnIndependentInstallation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "vault-store-test-${UUID.randomUUID()}")
        val sourceDirectory = File(root, "source")
        val targetDirectory = File(root, "target")
        val source = AndroidVaultStore(context, "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", sourceDirectory)
        val target = AndroidVaultStore(context, "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", targetDirectory)
        val recordId = "c".repeat(64)
        val plaintext = "synthetic independent-device vault fixture".toByteArray()
        var sourceVaultId: String? = null
        var targetVaultId: String? = null
        try {
            val created = source.createVault()
            sourceVaultId = created.vaultId
            source.putRecord(created.vaultId, recordId, plaintext)
            val reopenedSource = AndroidVaultStore(context, "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", sourceDirectory)
            assertArrayEquals("Encrypted records must survive reopening the persistent store",
                plaintext, reopenedSource.getRecord(created.vaultId, recordId))

            val exported = source.exportCiphertextOnly(created.vaultId)
            val exportText = exported.toString(Charsets.ISO_8859_1)
            assertFalse("Plaintext must not occur in the export", exportText.contains(String(plaintext)))
            assertFalse("Recovery secret must not occur in the export", exportText.contains(created.recoveryCode))

            // Remove the source installation's local custody before recovery: the receiving
            // installation must succeed using only the ciphertext package and user-held code.
            source.deleteVault(created.vaultId)
            sourceVaultId = null
            assertThrows(Exception::class.java) { source.getRecord(created.vaultId, recordId) }

            targetVaultId = target.importCiphertextOnly(exported, created.recoveryCode)
            assertArrayEquals(plaintext, target.getRecord(created.vaultId, recordId))
            assertEquals(1, localAliasCount(created.vaultId, "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"))

            val replacement = "target-device-local update".toByteArray()
            target.putRecord(created.vaultId, recordId, replacement)
            assertThrows(Exception::class.java) {
                target.importCiphertextOnly(exported, created.recoveryCode)
            }
            assertArrayEquals("An unconfirmed replacement must preserve destination data",
                replacement, target.getRecord(created.vaultId, recordId))
            assertThrows(Exception::class.java) {
                target.importCiphertextOnly(exported, "not-a-valid-recovery-code", replaceExisting = true)
            }
            assertEquals("Failed recovery must not leak a new Keystore alias", 1,
                localAliasCount(created.vaultId, "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"))
            assertArrayEquals("Failed recovery must preserve existing destination data",
                replacement, target.getRecord(created.vaultId, recordId))

            val tampered = exported.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
            assertThrows(Exception::class.java) {
                target.importCiphertextOnly(tampered, created.recoveryCode, replaceExisting = true)
            }
            assertEquals("Tampered import must not leak a new Keystore alias", 1,
                localAliasCount(created.vaultId, "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"))
            assertArrayEquals("Tampered import must preserve existing destination data",
                replacement, target.getRecord(created.vaultId, recordId))
        } finally {
            sourceVaultId?.let { source.deleteVault(it) }
            targetVaultId?.let { target.deleteVault(it) }
            root.deleteRecursively()
            plaintext.fill(0)
        }
    }


    private fun localAliasCount(vaultId: String, installationNamespace: String): Int {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val prefix = "v.$installationNamespace.$vaultId."
        return store.aliases().asSequence().count { it.startsWith(prefix) }
    }

    @Test
    fun interruptedAtomicWriteRestoresLastValidEncryptedContainer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "vault-atomic-recovery-${UUID.randomUUID()}")
        val store = AndroidVaultStore(context, "99999999999999999999999999999999", root)
        val recordId = "8".repeat(64)
        val plaintext = "atomic recovery fixture".toByteArray()
        var vaultId: String? = null
        try {
            val created = store.createVault()
            vaultId = created.vaultId
            store.putRecord(created.vaultId, recordId, plaintext)
            val base = File(root, "${created.vaultId}.vault")
            val backup = File(root, "${created.vaultId}.vault.bak")
            base.copyTo(backup)
            base.writeBytes(byteArrayOf(0, 1, 2, 3))
            assertArrayEquals(plaintext, store.getRecord(created.vaultId, recordId))
            assertFalse("AtomicFile backup should be consumed after recovery", backup.exists())
        } finally {
            vaultId?.let { store.deleteVault(it) }
            root.deleteRecursively()
            plaintext.fill(0)
        }
    }

    @Test
    fun recordIdentityIsAuthenticatedAndCannotBeSubstituted() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "vault-record-aad-${UUID.randomUUID()}")
        val store = AndroidVaultStore(context, "dddddddddddddddddddddddddddddddd", root)
        val recordId = "e".repeat(64)
        var vaultId: String? = null
        try {
            val created = store.createVault()
            vaultId = created.vaultId
            store.putRecord(created.vaultId, recordId, byteArrayOf(1, 2, 3, 4))
            assertThrows(Exception::class.java) {
                store.getRecord(created.vaultId, "f".repeat(64))
            }
            assertArrayEquals(byteArrayOf(1, 2, 3, 4), store.getRecord(created.vaultId, recordId))
        } finally {
            vaultId?.let { store.deleteVault(it) }
            root.deleteRecursively()
        }
    }
}
