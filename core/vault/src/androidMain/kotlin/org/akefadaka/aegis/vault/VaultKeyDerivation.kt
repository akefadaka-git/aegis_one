package org.akefadaka.aegis.vault

import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.params.HKDFParameters

/**
 * RFC 5869 HKDF-SHA-256 backed by Bouncy Castle's maintained lightweight API.
 * The caller owns and must clear the returned key material after use.
 */
internal object VaultKeyDerivation {
    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, outputBytes: Int): ByteArray {
        require(ikm.isNotEmpty()) { "HKDF input key material must not be empty" }
        require(salt.isNotEmpty()) { "HKDF salt must not be empty" }
        require(outputBytes in 1..(255 * 32)) { "HKDF output length is outside RFC 5869 limits" }
        return ByteArray(outputBytes).also { output ->
            val generator = HKDFBytesGenerator(SHA256Digest())
            generator.init(HKDFParameters(ikm, salt, info))
            generator.generateBytes(output, 0, output.size)
        }
    }
}
