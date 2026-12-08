package org.akefadaka.aegis.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android-only cryptographic core. The installation namespace isolates local
 * Keystore aliases between installations; it is an opaque, non-secret ID.
 */
class AndroidKeystoreVault(
    private val installationNamespace: String
) {
    init {
        require(installationNamespace.matches(Regex("[a-f0-9]{32}"))) {
            "Installation namespace must be a 128-bit lowercase hex identifier"
        }
    }

    data class Created(val envelope: ByteArray, val recoveryCode: String, val vaultId: String)

    fun create(): Created {
        val id = randomBytes(32).toHex()
        val recoveryBytes = randomBytes(32)
        val recoveryCode = android.util.Base64.encodeToString(
            recoveryBytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )
        val salt = randomBytes(16)
        val deviceKeyId = randomBytes(12)
        val dekBytes = randomBytes(32)
        try {
            val localKey = getOrCreateDeviceKey(id, deviceKeyId)
            val deviceWrap = encrypt(localKey, dekBytes, aad(id, "device-wrap", deviceKeyId.toHex()))
            val recoveryKeyBytes = VaultKeyDerivation.hkdfSha256(recoveryBytes, salt, RECOVERY_INFO, 32)
            try {
                val recoveryKey = SecretKeySpec(recoveryKeyBytes, "AES")
                val recoveryWrap = encrypt(recoveryKey, dekBytes, aad(id, "recovery-wrap"))
                return Created(Envelope(id, salt, deviceKeyId, deviceWrap.first, deviceWrap.second,
                    recoveryWrap.first, recoveryWrap.second).encode(), recoveryCode, id)
            } finally {
                recoveryKeyBytes.fill(0)
            }
        } finally {
            recoveryBytes.fill(0)
            dekBytes.fill(0)
        }
    }

    /** Encrypts one record. Record IDs are opaque 256-bit lowercase hex values. */
    fun encryptPayload(envelopeBytes: ByteArray, recordId: String, plaintext: ByteArray): ByteArray {
        requireRecordId(recordId)
        require(plaintext.size <= MAX_PAYLOAD_BYTES) { "Vault payload exceeds the 16 MiB limit" }
        val envelope = Envelope.decode(envelopeBytes)
        val dek = unwrapDeviceDek(envelope)
        return try {
            val encrypted = encrypt(SecretKeySpec(dek, "AES"), plaintext, aad(envelope.id, "payload", recordId))
            encrypted.first + encrypted.second
        } finally { dek.fill(0) }
    }

    fun decryptPayload(envelopeBytes: ByteArray, recordId: String, ciphertext: ByteArray): ByteArray {
        requireRecordId(recordId)
        require(ciphertext.size in (NONCE_BYTES + TAG_BYTES)..(MAX_PAYLOAD_BYTES + NONCE_BYTES + TAG_BYTES)) {
            "Ciphertext size is outside the supported payload bounds"
        }
        val envelope = Envelope.decode(envelopeBytes)
        val dek = unwrapDeviceDek(envelope)
        return try {
            decrypt(SecretKeySpec(dek, "AES"), ciphertext.copyOfRange(0, NONCE_BYTES),
                ciphertext.copyOfRange(NONCE_BYTES, ciphertext.size), aad(envelope.id, "payload", recordId))
        } finally { dek.fill(0) }
    }

    /** Compatibility helpers for the original single-record synthetic test contract. */
    fun encryptPayload(envelopeBytes: ByteArray, plaintext: ByteArray): ByteArray =
        encryptPayload(envelopeBytes, DEFAULT_RECORD_ID, plaintext)

    fun decryptPayload(envelopeBytes: ByteArray, ciphertext: ByteArray): ByteArray =
        decryptPayload(envelopeBytes, DEFAULT_RECORD_ID, ciphertext)

    /**
     * Authenticates the user recovery wrap and creates a fresh installation-local
     * Keystore wrap. The source recovery wrap remains unchanged in the envelope.
     */
    fun recoverAndRewrap(
        envelopeBytes: ByteArray,
        recoveryCode: String,
        encryptedRecords: Map<String, ByteArray> = emptyMap()
    ): ByteArray {
        require(encryptedRecords.size <= MAX_RECORDS) { "Too many encrypted records" }
        var totalRecordBytes = 0L
        encryptedRecords.values.forEach { record ->
            require(record.size in (NONCE_BYTES + TAG_BYTES)..(MAX_PAYLOAD_BYTES + NONCE_BYTES + TAG_BYTES)) {
                "Encrypted record size is outside the supported bounds"
            }
            totalRecordBytes += record.size.toLong()
            require(totalRecordBytes <= MAX_IMPORT_RECORD_BYTES) { "Encrypted record set exceeds the import limit" }
        }
        val envelope = Envelope.decode(envelopeBytes)
        val recoveryBytes = try {
            android.util.Base64.decode(recoveryCode, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) { throw SecurityException("Invalid recovery code") }
        try {
            require(recoveryBytes.size == 32) { "Invalid recovery code length" }
            val recoveryKeyBytes = VaultKeyDerivation.hkdfSha256(recoveryBytes, envelope.salt, RECOVERY_INFO, 32)
            try {
                val dek = decrypt(SecretKeySpec(recoveryKeyBytes, "AES"), envelope.recoveryNonce,
                    envelope.recoveryWrappedDek, aad(envelope.id, "recovery-wrap"))
                try {
                    // Authenticate every imported record with the recovery-unwrapped DEK
                    // before creating any new Keystore alias on the receiving installation.
                    encryptedRecords.forEach { (recordId, ciphertext) ->
                        requireRecordId(recordId)
                        require(ciphertext.size >= NONCE_BYTES + TAG_BYTES) { "Ciphertext is truncated" }
                        val plaintext = decrypt(SecretKeySpec(dek, "AES"),
                            ciphertext.copyOfRange(0, NONCE_BYTES),
                            ciphertext.copyOfRange(NONCE_BYTES, ciphertext.size),
                            aad(envelope.id, "payload", recordId))
                        plaintext.fill(0)
                    }
                    val freshDeviceKeyId = randomBytes(12)
                    val local = getOrCreateDeviceKey(envelope.id, freshDeviceKeyId)
                    val wrapped = encrypt(local, dek, aad(envelope.id, "device-wrap", freshDeviceKeyId.toHex()))
                    return Envelope(envelope.id, envelope.salt, freshDeviceKeyId, wrapped.first, wrapped.second,
                        envelope.recoveryNonce, envelope.recoveryWrappedDek).encode()
                } finally { dek.fill(0) }
            } finally { recoveryKeyBytes.fill(0) }
        } finally { recoveryBytes.fill(0) }
    }

    fun deleteLocalCustody(vaultId: String) {
        require(vaultId.matches(Regex("[a-f0-9]{64}")))
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val prefix = aliasPrefix(vaultId)
        store.aliases().asSequence().filter { it.startsWith(prefix) }.forEach(store::deleteEntry)
    }

    /** Deletes only the newly-created receiving-device key after a failed import write. */
    fun deleteLocalCustodyForEnvelope(envelopeBytes: ByteArray) {
        val envelope = Envelope.decode(envelopeBytes)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.deleteEntry(alias(envelope.id, envelope.deviceKeyId))
    }

    /** Removes superseded local aliases only after the replacement container is durable. */
    fun deleteObsoleteLocalCustody(vaultId: String, currentEnvelopeBytes: ByteArray) {
        val current = Envelope.decode(currentEnvelopeBytes)
        require(current.id == vaultId) { "Vault identifier mismatch" }
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val keep = alias(current.id, current.deviceKeyId)
        val prefix = aliasPrefix(vaultId)
        store.aliases().asSequence().filter { it.startsWith(prefix) && it != keep }
            .forEach(store::deleteEntry)
    }

    private fun unwrapDeviceDek(e: Envelope): ByteArray =
        decrypt(loadExistingDeviceKey(e.id, e.deviceKeyId), e.deviceNonce, e.deviceWrappedDek,
            aad(e.id, "device-wrap", e.deviceKeyId.toHex()))

    /**
     * Decryption must never recreate a missing alias: a newly generated key cannot
     * unwrap the old DEK and would conceal the real custody-loss condition.
     */
    private fun loadExistingDeviceKey(id: String, deviceKeyId: ByteArray): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val keyAlias = alias(id, deviceKeyId)
        return (store.getKey(keyAlias, null) as? SecretKey)
            ?: throw java.security.KeyStoreException("Local vault custody key is missing; recovery is required")
    }

    private fun getOrCreateDeviceKey(id: String, deviceKeyId: ByteArray): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val keyAlias = alias(id, deviceKeyId)
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private data class Envelope(
        val id: String, val salt: ByteArray, val deviceKeyId: ByteArray, val deviceNonce: ByteArray,
        val deviceWrappedDek: ByteArray, val recoveryNonce: ByteArray, val recoveryWrappedDek: ByteArray
    ) {
        fun encode(): ByteArray = ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use { out ->
                out.write(MAGIC); out.writeInt(VERSION); out.write(id.toByteArray(Charsets.US_ASCII))
                out.write(salt); out.write(deviceKeyId); out.write(deviceNonce); out.writeInt(deviceWrappedDek.size); out.write(deviceWrappedDek)
                out.write(recoveryNonce); out.writeInt(recoveryWrappedDek.size); out.write(recoveryWrappedDek)
            }
        }.toByteArray()

        companion object {
            fun decode(bytes: ByteArray): Envelope {
                require(bytes.size in MIN_ENVELOPE_BYTES..MAX_ENVELOPE_BYTES) { "Invalid envelope size" }
                val input = DataInputStream(ByteArrayInputStream(bytes))
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                require(magic.contentEquals(MAGIC)) { "Invalid envelope magic" }
                require(input.readInt() == VERSION) { "Unsupported envelope version" }
                val id = ByteArray(64).also(input::readFully).toString(Charsets.US_ASCII)
                require(id.matches(Regex("[a-f0-9]{64}"))) { "Invalid vault identifier" }
                val salt = ByteArray(16).also(input::readFully)
                val deviceKeyId = ByteArray(12).also(input::readFully)
                val deviceNonce = ByteArray(NONCE_BYTES).also(input::readFully)
                val deviceSize = input.readInt()
                require(deviceSize == WRAPPED_DEK_BYTES) { "Invalid device wrap length" }
                val deviceWrap = ByteArray(deviceSize).also(input::readFully)
                val recoveryNonce = ByteArray(NONCE_BYTES).also(input::readFully)
                val recoverySize = input.readInt()
                require(recoverySize == WRAPPED_DEK_BYTES) { "Invalid recovery wrap length" }
                val recoveryWrap = ByteArray(recoverySize).also(input::readFully)
                require(input.available() == 0) { "Trailing envelope data" }
                return Envelope(id, salt, deviceKeyId, deviceNonce, deviceWrap, recoveryNonce, recoveryWrap)
            }
        }
    }

    private fun encrypt(key: SecretKey, plain: ByteArray, aad: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad)
        return cipher.iv.copyOf() to cipher.doFinal(plain)
    }

    private fun decrypt(key: SecretKey, nonce: ByteArray, cipherText: ByteArray, aad: ByteArray): ByteArray {
        require(nonce.size == NONCE_BYTES && cipherText.size >= TAG_BYTES) { "Invalid GCM input" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(cipherText)
    }

    private fun aad(id: String, purpose: String, binding: String = "-") =
        "AEGIS-PERSONAL-VAULT|v2|AES-256-GCM|$id|$purpose|$binding".toByteArray(Charsets.UTF_8)

    private fun aliasPrefix(id: String) = "v.$installationNamespace.$id."
    private fun alias(id: String, deviceKeyId: ByteArray) = aliasPrefix(id) + deviceKeyId.toHex()
    private fun requireRecordId(value: String) {
        require(value.matches(Regex("[a-f0-9]{64}"))) { "Record ID must be an opaque 256-bit lowercase hex identifier" }
    }
    private fun randomBytes(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    companion object {
        private val MAGIC = "AGVLT002".toByteArray(Charsets.US_ASCII)
        private val RECOVERY_INFO = "AEGIS-PERSONAL-VAULT-RECOVERY-v1".toByteArray()
        private const val VERSION = 2
        private const val NONCE_BYTES = 12
        private const val TAG_BYTES = 16
        private const val WRAPPED_DEK_BYTES = 48
        private const val MIN_ENVELOPE_BYTES = 8 + 4 + 64 + 16 + 12 + 12 + 4 + 48 + 12 + 4 + 48
        private const val MAX_ENVELOPE_BYTES = MIN_ENVELOPE_BYTES
        private const val MAX_PAYLOAD_BYTES = 16 * 1024 * 1024
        private const val MAX_RECORDS = 4096
        private const val MAX_IMPORT_RECORD_BYTES = 64L * 1024L * 1024L
        private const val DEFAULT_RECORD_ID = "0000000000000000000000000000000000000000000000000000000000000000"
    }
}
