package org.akefadaka.aegis

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Private app-storage repository for one Personal vault note.
 * Only authenticated ciphertext and wrapped data keys are persisted.
 */
class AndroidPersonalVaultStore(context: Context, directory: File = context.filesDir) {
    private val file = File(directory, "aegis-personal-vault-v1.bin")
    private val protector = AndroidKeystoreVaultProtector()

    @Synchronized
    fun exists(): Boolean = file.isFile && file.length() in 1..MAX_ENVELOPE_BYTES

    @Synchronized
    fun create(note: String): String {
        require(!file.exists()) { "A Personal vault already exists on this device." }
        val bytes = note.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty()) { "Enter a note before creating the vault." }
        val created = try {
            VaultCryptoEngine.create(bytes, protector)
        } finally {
            bytes.fill(0)
        }
        try {
            save(created.envelope)
            return created.recoveryCode
        } catch (error: Throwable) {
            protector.delete(created.envelope.id)
            throw error
        }
    }

    @Synchronized
    fun unlock(): String {
        val envelope = load()
        val plaintext = VaultCryptoEngine.openWithDevice(envelope, protector)
        return try { plaintext.toString(Charsets.UTF_8) } finally { plaintext.fill(0) }
    }

    @Synchronized
    fun recover(recoveryCode: String): String {
        val envelope = load()
        val (updated, plaintext) = VaultCryptoEngine.recover(envelope, recoveryCode, protector)
        return try {
            save(updated)
            plaintext.toString(Charsets.UTF_8)
        } finally {
            plaintext.fill(0)
        }
    }

    @Synchronized
    fun delete() {
        if (!file.exists()) return
        val envelope = load()
        require(file.delete()) { "Could not delete the encrypted vault file." }
        protector.delete(envelope.id)
    }

    @Synchronized
    fun exportEncrypted(): ByteArray {
        require(exists()) { "No encrypted Personal vault is available to export." }
        return file.readBytes().also {
            require(it.size <= MAX_ENVELOPE_BYTES) { "Encrypted vault exceeds its export limit." }
        }
    }

    @Synchronized
    fun importEncrypted(encryptedFile: ByteArray, recoveryCode: String) {
        require(encryptedFile.size in 1..MAX_ENVELOPE_BYTES) { "Invalid encrypted vault export size." }
        val previousId = if (file.isFile) runCatching { load().id }.getOrNull() else null
        val imported = VaultEnvelopeCodec.decode(encryptedFile)
        val (updated, plaintext) = VaultCryptoEngine.recover(imported, recoveryCode, protector)
        try {
            save(updated)
            if (previousId != null && previousId != imported.id) protector.delete(previousId)
        } catch (error: Throwable) {
            if (previousId != imported.id) protector.delete(imported.id)
            throw error
        } finally {
            plaintext.fill(0)
        }
    }

    @Synchronized
    fun replace(note: String) {
        require(note.isNotEmpty()) { "Enter a note before saving." }
        val envelope = load()
        val bytes = note.toByteArray(Charsets.UTF_8)
        try {
            save(VaultCryptoEngine.replacePayload(envelope, bytes, protector))
        } finally {
            bytes.fill(0)
        }
    }

    private fun save(envelope: VaultCryptoEngine.Envelope) {
        val bytes = VaultEnvelopeCodec.encode(envelope)
        require(bytes.size <= MAX_ENVELOPE_BYTES) { "Encrypted vault exceeds its storage limit." }
        val temporary = File(file.parentFile, file.name + ".tmp")
        try {
            temporary.outputStream().use { it.write(bytes); it.fd.sync() }
            try {
                java.nio.file.Files.move(
                    temporary.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(
                    temporary.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                )
            }
        } finally {
            bytes.fill(0)
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun load(): VaultCryptoEngine.Envelope {
        require(exists()) { "No valid Personal vault is stored on this device." }
        val bytes = file.readBytes()
        return try { VaultEnvelopeCodec.decode(bytes) } finally { bytes.fill(0) }
    }

    private object VaultEnvelopeCodec {
        private const val MAGIC = 0x41475631 // AGV1

        fun encode(value: VaultCryptoEngine.Envelope): ByteArray {
            val output = ByteArrayOutputStream()
            DataOutputStream(output).use { data ->
                data.writeInt(MAGIC)
                data.writeInt(VaultCryptoEngine.VERSION)
                data.writeUTF(value.id)
                writeBytes(data, value.salt)
                writeBytes(data, value.recoveryWrappedKey.nonce)
                writeBytes(data, value.recoveryWrappedKey.ciphertext)
                writeBytes(data, value.deviceWrappedKey.nonce)
                writeBytes(data, value.deviceWrappedKey.ciphertext)
                writeBytes(data, value.payloadNonce)
                writeBytes(data, value.payloadCiphertext)
            }
            return output.toByteArray()
        }

        fun decode(bytes: ByteArray): VaultCryptoEngine.Envelope {
            require(bytes.size in 1..MAX_ENVELOPE_BYTES) { "Invalid encrypted vault file size." }
            DataInputStream(ByteArrayInputStream(bytes)).use { data ->
                require(data.readInt() == MAGIC) { "Unrecognized vault file format." }
                require(data.readInt() == VaultCryptoEngine.VERSION) { "Unsupported vault format version." }
                val id = data.readUTF()
                require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid vault identifier." }
                val salt = readBytes(data, 16)
                val recoveryNonce = readBytes(data, 12)
                val recoveryCiphertext = readBytes(data, 4096)
                val deviceNonce = readBytes(data, 12)
                val deviceCiphertext = readBytes(data, 4096)
                val payloadNonce = readBytes(data, 12)
                val payloadCiphertext = readBytes(data, 10 * 1024 * 1024 + 16)
                require(data.available() == 0) { "Unexpected data after encrypted vault record." }
                require(salt.size == 16 && recoveryNonce.size == 12 &&
                    deviceNonce.size == 12 && payloadNonce.size == 12) { "Invalid vault cryptographic parameters." }
                require(recoveryCiphertext.size == 48 && deviceCiphertext.size == 48) {
                    "Invalid wrapped vault key length."
                }
                return VaultCryptoEngine.Envelope(
                    id, salt,
                    VaultCryptoEngine.WrappedKey(recoveryNonce, recoveryCiphertext),
                    VaultCryptoEngine.WrappedKey(deviceNonce, deviceCiphertext),
                    payloadNonce, payloadCiphertext
                )
            }
        }

        private fun writeBytes(output: DataOutputStream, bytes: ByteArray) {
            output.writeInt(bytes.size)
            output.write(bytes)
        }

        private fun readBytes(input: DataInputStream, maximum: Int): ByteArray {
            val length = input.readInt()
            require(length in 1..maximum) { "Invalid vault field length." }
            return ByteArray(length).also(input::readFully)
        }
    }

    private companion object {
        const val MAX_ENVELOPE_BYTES = 10 * 1024 * 1024 + 64 * 1024
    }
}

internal class AndroidKeystoreVaultProtector : VaultCryptoEngine.DeviceKeyProtector {
    override fun wrap(vaultId: String, dataKey: ByteArray): VaultCryptoEngine.WrappedKey {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(alias(vaultId)))
        return VaultCryptoEngine.WrappedKey(cipher.iv.copyOf(), cipher.doFinal(dataKey))
    }

    override fun unwrap(vaultId: String, wrapped: VaultCryptoEngine.WrappedKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getExistingKey(alias(vaultId)),
            GCMParameterSpec(TAG_BITS, wrapped.nonce)
        )
        return cipher.doFinal(wrapped.ciphertext)
    }

    override fun delete(vaultId: String) {
        val store = keyStore()
        store.deleteEntry(alias(vaultId))
    }

    private fun getOrCreateKey(alias: String): SecretKey =
        getExistingKeyOrNull(alias) ?: run {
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
            generator.generateKey()
        }

    private fun getExistingKey(alias: String): SecretKey =
        getExistingKeyOrNull(alias) ?: error("This device's vault key is unavailable. Use your recovery code.")

    private fun getExistingKeyOrNull(alias: String): SecretKey? =
        keyStore().getKey(alias, null) as? SecretKey

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun alias(vaultId: String) = "aegis-personal-vault-$vaultId"

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
