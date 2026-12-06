package org.akefadaka.aegis

import org.akefadaka.aegis.policy.IrokaGovernanceDecision
import org.akefadaka.aegis.policy.IrokaGovernanceReceipt
import org.akefadaka.aegis.policy.IrokaSecurityAssessmentRequest
import java.security.KeyPairGenerator
import java.security.Signature
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IrokaEd25519ReceiptVerifierTest {
    @Test
    fun verifiesJcsBoundEd25519ReceiptAndRejectsTampering() {
        val request = IrokaSecurityAssessmentRequest(
            requestId = "assessment-001",
            nonce = "0123456789abcdef0123456789abcdef",
            deviceRef = "a".repeat(64),
            policyVersion = "policy-v1",
            findings = emptyList()
        )
        val keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val unsigned = IrokaGovernanceReceipt(
            schemaVersion = 1,
            requestId = request.requestId,
            nonce = request.nonce,
            deviceRef = request.deviceRef,
            policyVersion = request.policyVersion,
            decision = IrokaGovernanceDecision.REQUIRE_APPROVAL,
            issuedAtEpochSeconds = 90,
            expiresAtEpochSeconds = 120,
            keyId = "iroka-key-01",
            signature = ByteArray(64)
        )
        val verifier = IrokaEd25519ReceiptVerifier(
            IrokaTrustedKeyProvider { keyId ->
                if (keyId == "iroka-key-01") keyPair.public.encoded else null
            }
        )
        val signer = Signature.getInstance("Ed25519")
        signer.initSign(keyPair.private)
        signer.update(verifier.canonicalPayload(request, unsigned).toByteArray(Charsets.UTF_8))
        val signed = unsigned.copy(signature = signer.sign())

        assertTrue(verifier.verify(request, signed, 100))
        assertFalse(verifier.verify(request, signed.copy(nonce = "fedcba9876543210fedcba9876543210"), 100))
        assertFalse(verifier.verify(request, signed.copy(decision = IrokaGovernanceDecision.ALLOW), 100))
        assertFalse(verifier.verify(request, signed.copy(signature = ByteArray(64)), 100))
    }

    @Test
    fun unknownKeyAndMalformedSignatureFailClosed() {
        val request = IrokaSecurityAssessmentRequest(
            requestId = "assessment-002",
            nonce = "0123456789abcdef0123456789abcdef",
            deviceRef = "b".repeat(64),
            policyVersion = "policy-v1",
            findings = emptyList()
        )
        val receipt = IrokaGovernanceReceipt(
            1, request.requestId, request.nonce, request.deviceRef, request.policyVersion,
            IrokaGovernanceDecision.DENY, 90, 120, "missing-key", ByteArray(64)
        )
        val verifier = IrokaEd25519ReceiptVerifier(IrokaTrustedKeyProvider { null })
        assertFalse(verifier.verify(request, receipt, 100))
        assertThrows(IllegalArgumentException::class.java) {
            receipt.copy(signature = byteArrayOf(1))
        }
    }
}
