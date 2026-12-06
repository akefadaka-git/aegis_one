package org.akefadaka.aegis

import org.akefadaka.aegis.policy.IrokaGovernanceReceipt
import org.akefadaka.aegis.policy.IrokaReceiptVerifier
import org.akefadaka.aegis.policy.IrokaSecurityAssessmentRequest
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/** Supplies only explicitly pinned IROKA Ed25519 public keys; never private keys. */
fun interface IrokaTrustedKeyProvider {
    fun encodedPublicKey(keyId: String): ByteArray?
}

/**
 * Verifies the IROKA kernel's RFC 8785/JCS Ed25519 receipt signature.
 * The key provider must be backed by an independently provisioned, revocable
 * trust configuration. Missing keys and all crypto/parser errors fail closed.
 */
class IrokaEd25519ReceiptVerifier(
    private val trustedKeys: IrokaTrustedKeyProvider
) : IrokaReceiptVerifier {
    override fun verify(
        request: IrokaSecurityAssessmentRequest,
        receipt: IrokaGovernanceReceipt,
        nowEpochSeconds: Long
    ): Boolean {
        if (nowEpochSeconds < 0 || receipt.signature.size != ED25519_SIGNATURE_BYTES) return false
        val encodedKey = trustedKeys.encodedPublicKey(receipt.keyId) ?: return false
        return try {
            val publicKey = KeyFactory.getInstance("Ed25519")
                .generatePublic(X509EncodedKeySpec(encodedKey))
            val verifier = Signature.getInstance("Ed25519")
            verifier.initVerify(publicKey)
            verifier.update(canonicalPayload(request, receipt).toByteArray(StandardCharsets.UTF_8))
            verifier.verify(receipt.signature)
        } catch (_: Exception) {
            false
        }
    }

    internal fun canonicalPayload(
        request: IrokaSecurityAssessmentRequest,
        receipt: IrokaGovernanceReceipt
    ): String {
        // Property order is RFC 8785/JCS lexicographic order for these ASCII keys.
        return buildString {
            append("{")
            append("\"decision\":").append(jsonString(receipt.decision.name)).append(",")
            append("\"device_ref\":").append(jsonString(request.deviceRef)).append(",")
            append("\"expires_at_epoch_seconds\":").append(receipt.expiresAtEpochSeconds).append(",")
            append("\"issued_at_epoch_seconds\":").append(receipt.issuedAtEpochSeconds).append(",")
            append("\"key_id\":").append(jsonString(receipt.keyId)).append(",")
            append("\"nonce\":").append(jsonString(receipt.nonce)).append(",")
            append("\"policy_version\":").append(jsonString(receipt.policyVersion)).append(",")
            append("\"request_id\":").append(jsonString(receipt.requestId)).append(",")
            append("\"schema_version\":").append(receipt.schemaVersion)
            append("}")
        }
    }

    private fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { character ->
            when (character) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (character.code < 0x20) {
                    append("\\u")
                    append(character.code.toString(16).padStart(4, '0'))
                } else append(character)
            }
        }
        append('"')
    }

    private companion object {
        const val ED25519_SIGNATURE_BYTES = 64
    }
}
