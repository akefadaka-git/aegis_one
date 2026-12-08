package org.akefadaka.aegis.vault

import android.content.Context
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.RandomAccessFile
import java.security.SecureRandom

/**
 * App-private, no-auto-backup persistence for one Personal vault per file.
 * The on-disk container contains only the authenticated envelope and
 * AES-GCM ciphertext records. Record identifiers are opaque random references.
 */
class AndroidVaultStore(
    context: Context,
    /** Test-only overrides; production callers must use the persisted installation namespace and app-private directory. */
    installationNamespaceOverride: String? = null,
    storageDirectoryOverride: File? = null
) {
    data class Created(val vaultId: String, val recoveryCode: String)

    private val appContext = context.applicationContext
    private val root = storageDirectoryOverride ?: File(appContext.noBackupFilesDir, "aegis-personal-vaults")
    private val engine = AndroidKeystoreVault(installationNamespaceOverride ?: installationNamespace(appContext))

    init {
        check(root.exists() || root.mkdirs()) { "Unable to initialize private vault storage" }
        check(root.isDirectory) { "Private vault storage path is not a directory" }
    }

    /** Creates a locked-down encrypted vault and durably stores its empty envelope. */
    @Synchronized
    fun createVault(): Created {
        val created = engine.create()
        try {
            val file = vaultFile(created.vaultId)
            check(!vaultExists(file)) { "Vault already exists" }
            writeAtomic(file, encode(State(created.envelope, linkedMapOf())))
            return Created(created.vaultId, created.recoveryCode)
        } catch (failure: Throwable) {
            engine.deleteLocalCustody(created.vaultId)
            throw failure
        }
    }

    /** Encrypts before persistence; AtomicFile prevents a partial record-container write. */
    @Synchronized
    fun putRecord(vaultId: String, recordId: String, plaintext: ByteArray) {
        requireOpaqueId(vaultId, "vault")
        requireOpaqueId(recordId, "record")
        require(plaintext.size <= MAX_RECORD_BYTES - MIN_CIPHERTEXT_BYTES) { "Vault record exceeds size limit" }
        val state = readState(vaultId)
        val ciphertext = engine.encryptPayload(state.envelope, recordId, plaintext)
        val records = LinkedHashMap(state.records)
        records[recordId] = ciphertext
        writeAtomic(vaultFile(vaultId), encode(State(state.envelope, records)))
    }

    /** Returns plaintext only to the caller; no plaintext is written to disk or logged. */
    @Synchronized
    fun getRecord(vaultId: String, recordId: String): ByteArray {
        requireOpaqueId(vaultId, "vault")
        requireOpaqueId(recordId, "record")
        val state = readState(vaultId)
        val ciphertext = state.records[recordId] ?: throw FileNotFoundException("Vault record not found")
        return engine.decryptPayload(state.envelope, recordId, ciphertext)
    }

    /**
     * The export is the encrypted container itself: envelope, wrapped keys,
     * opaque record IDs, and ciphertext only. No recovery code is included.
     */
    @Synchronized
    fun exportCiphertextOnly(vaultId: String): ByteArray {
        requireOpaqueId(vaultId, "vault")
        return encode(readState(vaultId))
    }

    /**
     * Authenticates the recovery wrap and every record before atomically replacing
     * the destination container. A wrong code or tampered record leaves old state intact.
     */
    @Synchronized
    fun importCiphertextOnly(
        packageBytes: ByteArray,
        recoveryCode: String,
        replaceExisting: Boolean = false
    ): String {
        require(packageBytes.size in HEADER_BYTES..MAX_CONTAINER_BYTES) { "Invalid vault export size" }
        val imported = decode(packageBytes)
        val vaultId = envelopeVaultId(imported.envelope)
        val destination = vaultFile(vaultId)
        require(!vaultExists(destination) || replaceExisting) {
            "Replacing an existing vault requires explicit confirmation"
        }
        // Recovery authenticates all ciphertext before creating a receiving-device key.
        val localEnvelope = engine.recoverAndRewrap(imported.envelope, recoveryCode, imported.records)
        val localState = State(localEnvelope, imported.records)
        try {
            writeAtomic(destination, encode(localState))
        } catch (failure: Throwable) {
            // A failed durable write must not leave an orphaned newly-created key.
            runCatching { engine.deleteLocalCustodyForEnvelope(localEnvelope) }
            throw failure
        }
        // The new container is durable; only now remove any superseded aliases.
        runCatching { engine.deleteObsoleteLocalCustody(vaultId, localEnvelope) }
        return vaultId
    }

    @Synchronized
    fun deleteVault(vaultId: String) {
        requireOpaqueId(vaultId, "vault")
        vaultFile(vaultId).delete()
        engine.deleteLocalCustody(vaultId)
    }

    @Synchronized
    fun listVaultIds(): List<String> =
        root.listFiles()
            ?.filter { it.isFile && it.name.matches(Regex("[a-f0-9]{64}\\.vault")) }
            ?.map { it.name.removeSuffix(".vault") }
            ?.sorted()
            ?: emptyList()

    private data class State(val envelope: ByteArray, val records: LinkedHashMap<String, ByteArray>)

    private fun readState(vaultId: String): State {
        // AtomicFile.openRead() first restores a valid backup after an interrupted write.
        val input = vaultFile(vaultId).openRead()
        return input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_CONTAINER_BYTES) { "Vault container exceeds size limit" }
                output.write(buffer, 0, count)
            }
            decode(output.toByteArray())
                .also { require(envelopeVaultId(it.envelope) == vaultId) { "Vault identifier mismatch" } }
        }
    }

    private fun encode(state: State): ByteArray {
        require(state.records.size <= MAX_RECORDS) { "Too many vault records" }
        envelopeVaultId(state.envelope)
        val estimatedSize = HEADER_BYTES.toLong() +
            state.records.entries.sumOf { ID_BYTES.toLong() + 4L + it.value.size.toLong() }
        require(estimatedSize <= MAX_CONTAINER_BYTES.toLong()) { "Vault container exceeds size limit" }
        val output = ByteArrayOutputStream(estimatedSize.toInt())
        DataOutputStream(output).use { out ->
            out.write(MAGIC)
            out.writeInt(VERSION)
            out.writeInt(state.envelope.size)
            out.write(state.envelope)
            out.writeInt(state.records.size)
            state.records.toSortedMap().forEach { (recordId, ciphertext) ->
                requireOpaqueId(recordId, "record")
                require(ciphertext.size in MIN_CIPHERTEXT_BYTES..MAX_RECORD_BYTES) { "Invalid encrypted record size" }
                out.write(recordId.toByteArray(Charsets.US_ASCII))
                out.writeInt(ciphertext.size)
                out.write(ciphertext)
            }
        }
        return output.toByteArray().also {
            require(it.size <= MAX_CONTAINER_BYTES) { "Vault container exceeds size limit" }
        }
    }

    private fun decode(bytes: ByteArray): State {
        require(bytes.size in HEADER_BYTES..MAX_CONTAINER_BYTES) { "Invalid vault container size" }
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val magic = ByteArray(MAGIC.size).also(input::readFully)
        require(magic.contentEquals(MAGIC)) { "Invalid vault container magic" }
        require(input.readInt() == VERSION) { "Unsupported vault container version" }
        val envelopeSize = input.readInt()
        require(envelopeSize == ENVELOPE_BYTES) { "Invalid vault envelope length" }
        val envelope = ByteArray(envelopeSize).also(input::readFully)
        envelopeVaultId(envelope)
        val count = input.readInt()
        require(count in 0..MAX_RECORDS) { "Invalid vault record count" }
        val records = linkedMapOf<String, ByteArray>()
        repeat(count) {
            val recordId = ByteArray(ID_BYTES).also(input::readFully).toString(Charsets.US_ASCII)
            requireOpaqueId(recordId, "record")
            val size = input.readInt()
            require(size in MIN_CIPHERTEXT_BYTES..MAX_RECORD_BYTES) { "Invalid encrypted record length" }
            require(!records.containsKey(recordId)) { "Duplicate vault record identifier" }
            records[recordId] = ByteArray(size).also(input::readFully)
        }
        require(input.available() == 0) { "Trailing vault container data" }
        return State(envelope, records)
    }

    private fun envelopeVaultId(envelope: ByteArray): String {
        require(envelope.size == ENVELOPE_BYTES) { "Invalid vault envelope" }
        require(envelope.copyOfRange(0, 8).contentEquals(ENVELOPE_MAGIC)) { "Invalid vault envelope magic" }
        require(envelope.copyOfRange(8, 12).contentEquals(byteArrayOf(0, 0, 0, 2))) {
            "Unsupported vault envelope version"
        }
        return envelope.copyOfRange(12, 76).toString(Charsets.US_ASCII).also {
            requireOpaqueId(it, "vault")
        }
    }

    private fun writeAtomic(file: AtomicFile, bytes: ByteArray) {
        val output = file.startWrite()
        try {
            output.write(bytes)
            output.fd.sync()
            file.finishWrite(output)
        } catch (failure: Throwable) {
            file.failWrite(output)
            throw failure
        }
    }

    private fun vaultFile(vaultId: String) = AtomicFile(File(root, "$vaultId.vault"))

    /**
     * AtomicFile may have a recoverable backup after an interrupted write.
     * openRead() restores it before the existence decision, avoiding accidental
     * replacement of a vault whose base file is temporarily absent.
     */
    private fun vaultExists(file: AtomicFile): Boolean = try {
        file.openRead().use { true }
    } catch (_: FileNotFoundException) {
        false
    }

    private fun requireOpaqueId(value: String, kind: String) {
        require(value.matches(Regex("[a-f0-9]{64}"))) { "Invalid opaque $kind identifier" }
    }

    private fun installationNamespace(context: Context): String =
        synchronized(INSTALLATION_NAMESPACE_LOCK) {
            val lockFile = File(context.noBackupFilesDir, "aegis-vault-installation.lock")
            RandomAccessFile(lockFile, "rw").use { lock ->
                lock.channel.lock().use lockGuard@{
                    val file = AtomicFile(File(context.noBackupFilesDir, "aegis-vault-installation.id"))
                val existing = try {
                    file.openRead().bufferedReader(Charsets.US_ASCII).use { it.readText() }
                } catch (_: FileNotFoundException) {
                    null
                }
                if (existing != null) {
                    require(existing.matches(Regex("[a-f0-9]{32}"))) { "Invalid installation custody identifier" }
                    return@lockGuard existing
                }
                val bytes = ByteArray(16).also(SecureRandom()::nextBytes)
                val generated = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
                bytes.fill(0)
                val output = file.startWrite()
                try {
                    output.write(generated.toByteArray(Charsets.US_ASCII))
                    output.fd.sync()
                    file.finishWrite(output)
                } catch (failure: Throwable) {
                    file.failWrite(output)
                    throw failure
                }
                    generated
                }
            }
        }

    private companion object {
        private val INSTALLATION_NAMESPACE_LOCK = Any()
        val MAGIC = "AGSTORE1".toByteArray(Charsets.US_ASCII)
        val ENVELOPE_MAGIC = "AGVLT002".toByteArray(Charsets.US_ASCII)
        const val VERSION = 1
        const val ID_BYTES = 64
        const val ENVELOPE_BYTES = 232
        const val HEADER_BYTES = 8 + 4 + 4 + ENVELOPE_BYTES + 4
        const val MIN_CIPHERTEXT_BYTES = 12 + 16
        const val MAX_RECORD_BYTES = 16 * 1024 * 1024
        const val MAX_RECORDS = 4096
        const val MAX_CONTAINER_BYTES = 64 * 1024 * 1024
    }
}
