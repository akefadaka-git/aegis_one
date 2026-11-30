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
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android-only cryptographic core. It stores only a non-exportable wrapping key
 * in Android Keystore; DEKs and recovery-derived keys exist only transiently.
 * Callers must persist the returned authenticated envelope and ciphertext.
 */
class AndroidKeystoreVault {
    data class Created(val envelope: ByteArray, val recoveryCode: String, val vaultId: String)

    fun create(): Created {
        val id = randomBytes(32).toHex()
        val recoveryBytes = randomBytes(32)
        val recoveryCode = android.util.Base64.encodeToString(
            recoveryBytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )
        val salt = randomBytes(16)
        val dekBytes = randomBytes(32)
        try {
            val localKey = getOrCreateDeviceKey(id)
            val deviceWrap = encrypt(localKey, dekBytes, aad(id, "device-wrap"))
            val recoveryKeyBytes = hkdfSha256(recoveryBytes, salt, "AEGIS-PERSONAL-VAULT-RECOVERY-v1".toByteArray())
            try {
                val recoveryKey = SecretKeySpec(recoveryKeyBytes, "AES")
                val recoveryWrap = encrypt(recoveryKey, dekBytes, aad(id, "recovery-wrap"))
                return Created(Envelope(id, salt, deviceWrap.first, deviceWrap.second,
                    recoveryWrap.first, recoveryWrap.second).encode(), recoveryCode, id)
            } finally {
                recoveryKeyBytes.fill(0)
            }
        } finally {
            recoveryBytes.fill(0)
            dekBytes.fill(0)
        }
    }

    fun encryptPayload(envelopeBytes: ByteArray, plaintext: ByteArray): ByteArray {
        val envelope = Envelope.decode(envelopeBytes)
        val dek = unwrapDeviceDek(envelope)
        return try {
            val encrypted = encrypt(SecretKeySpec(dek, "AES"), plaintext, aad(envelope.id, "payload"))
            encrypted.first + encrypted.second
        } finally { dek.fill(0) }
    }

    fun decryptPayload(envelopeBytes: ByteArray, ciphertext: ByteArray): ByteArray {
        require(ciphertext.size >= NONCE_BYTES + TAG_BYTES) { "Ciphertext is truncated" }
        val envelope = Envelope.decode(envelopeBytes)
        val dek = unwrapDeviceDek(envelope)
        return try {
            decrypt(SecretKeySpec(dek, "AES"), ciphertext.copyOfRange(0, NONCE_BYTES),
                ciphertext.copyOfRange(NONCE_BYTES, ciphertext.size), aad(envelope.id, "payload"))
        } finally { dek.fill(0) }
    }

    /** Re-wraps the same DEK for this installation; recovery remains user-controlled. */
    fun recoverAndRewrap(envelopeBytes: ByteArray, recoveryCode: String): ByteArray {
        val envelope = Envelope.decode(envelopeBytes)
        val recoveryBytes = try {
            android.util.Base64.decode(recoveryCode, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) { throw SecurityException("Invalid recovery code") }
        require(recoveryBytes.size == 32) { "Invalid recovery code length" }
        val recoveryKeyBytes = hkdfSha256(recoveryBytes, envelope.salt,
            "AEGIS-PERSONAL-VAULT-RECOVERY-v1".toByteArray())
        recoveryBytes.fill(0)
        try {
            val dek = decrypt(SecretKeySpec(recoveryKeyBytes, "AES"), envelope.recoveryNonce,
                envelope.recoveryWrappedDek, aad(envelope.id, "recovery-wrap"))
            try {
                val local = getOrCreateDeviceKey(envelope.id)
                val wrapped = encrypt(local, dek, aad(envelope.id, "device-wrap"))
                return Envelope(envelope.id, envelope.salt, wrapped.first, wrapped.second,
                    envelope.recoveryNonce, envelope.recoveryWrappedDek).encode()
            } finally { dek.fill(0) }
        } finally { recoveryKeyBytes.fill(0) }
    }

    fun deleteLocalCustody(vaultId: String) {
        require(vaultId.matches(Regex("[a-f0-9]{64}")))
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.deleteEntry(alias(vaultId))
    }

    private fun unwrapDeviceDek(e: Envelope): ByteArray =
        decrypt(getOrCreateDeviceKey(e.id), e.deviceNonce, e.deviceWrappedDek, aad(e.id, "device-wrap"))

    private fun getOrCreateDeviceKey(id: String): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias(id), null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias(id),
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private data class Envelope(
        val id: String, val salt: ByteArray, val deviceNonce: ByteArray,
        val deviceWrappedDek: ByteArray, val recoveryNonce: ByteArray, val recoveryWrappedDek: ByteArray
    ) {
        fun encode(): ByteArray = ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use { out ->
                out.write(MAGIC); out.writeInt(VERSION); out.write(id.toByteArray(Charsets.US_ASCII))
                out.write(salt); out.write(deviceNonce); out.writeInt(deviceWrappedDek.size); out.write(deviceWrappedDek)
                out.write(recoveryNonce); out.writeInt(recoveryWrappedDek.size); out.write(recoveryWrappedDek)
            }
        }.toByteArray()

        companion object {
            fun decode(bytes: ByteArray): Envelope {
                require(bytes.size in MIN_ENVELOPE_BYTES..MAX_ENVELOPE_BYTES) { "Invalid envelope size" }
                val input = DataInputStream(ByteArrayInputStream(bytes))
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                require(magic.contentEquals(MAGIC)) { "Invalid envelope magic" }
                require(input.readInt() == VERSION) { "Unsupported or rolled-back envelope version" }
                val id = ByteArray(64).also(input::readFully).toString(Charsets.US_ASCII)
                require(id.matches(Regex("[a-f0-9]{64}"))) { "Invalid vault identifier" }
                val salt = ByteArray(16).also(input::readFully)
                val deviceNonce = ByteArray(NONCE_BYTES).also(input::readFully)
                val deviceSize = input.readInt()
                require(deviceSize == WRAPPED_DEK_BYTES) { "Invalid device wrap length" }
                val deviceWrap = ByteArray(deviceSize).also(input::readFully)
                val recoveryNonce = ByteArray(NONCE_BYTES).also(input::readFully)
                val recoverySize = input.readInt()
                require(recoverySize == WRAPPED_DEK_BYTES) { "Invalid recovery wrap length" }
                val recoveryWrap = ByteArray(recoverySize).also(input::readFully)
                require(input.available() == 0) { "Trailing envelope data" }
                return Envelope(id, salt, deviceNonce, deviceWrap, recoveryNonce, recoveryWrap)
            }
        }
    }

    private fun encrypt(key: SecretKey, plain: ByteArray, aad: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad)
        return cipher.iv to cipher.doFinal(plain)
    }

    private fun decrypt(key: SecretKey, nonce: ByteArray, cipherText: ByteArray, aad: ByteArray): ByteArray {
        require(nonce.size == NONCE_BYTES && cipherText.size >= TAG_BYTES) { "Invalid GCM input" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(aad)
        return cipher.doFinal(cipherText)
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        try {
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(info)
            mac.update(1.toByte())
            return mac.doFinal()
        } finally { prk.fill(0) }
    }

    private fun aad(id: String, purpose: String) =
        "AEGIS-PERSONAL-VAULT|v1|$id|$purpose".toByteArray(Charsets.UTF_8)
    private fun alias(id: String) = "aegis.personal.vault.$id"
    private fun randomBytes(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    companion object {
        private val MAGIC = "AGVLT001".toByteArray(Charsets.US_ASCII)
        private const val VERSION = 1
        private const val NONCE_BYTES = 12
        private const val TAG_BYTES = 16
        private const val WRAPPED_DEK_BYTES = 48
        private const val MIN_ENVELOPE_BYTES = 8 + 4 + 64 + 16 + 12 + 4 + 48 + 12 + 4 + 48
        private const val MAX_ENVELOPE_BYTES = MIN_ENVELOPE_BYTES
    }
}
