package org.akefadaka.aegis.policy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SecurityBotEngineTest {
    @Test fun identicalTelemetryProducesIdenticalOrderedAssessment() {
        val snapshot = SecurityTelemetrySnapshot(
            malwareDetected = true, phishingDetected = true,
            failedAuthenticationAttempts = 7, unexpectedNetworkEgress = true
        )
        val engine = SecurityBotEngine()
        assertEquals(engine.assess(snapshot), engine.assess(snapshot))
        assertEquals(SecurityBotRecommendation.ESCALATE, engine.assess(snapshot).recommendation)
        assertEquals(
            engine.assess(snapshot).findings.sortedWith(
                compareByDescending<SecurityBotFinding> { it.severity.ordinal }
                    .thenBy { it.botId }.thenBy { it.code.name }
            ),
            engine.assess(snapshot).findings
        )
    }

    @Test fun tamperedAuditAndInvalidArtifactCannotBeAllowed() {
        val assessment = SecurityBotEngine().assess(SecurityTelemetrySnapshot(
            auditIntegrity = AuditIntegrityState.TAMPERED, signedArtifactValid = false
        ))
        assertEquals(SecurityBotRecommendation.ESCALATE, assessment.recommendation)
        assertEquals(2, assessment.findings.size)
    }

    @Test fun emptySnapshotIsCleanAndAllowsOnlyAnAssessment() {
        val assessment = SecurityBotEngine().assess(SecurityTelemetrySnapshot())
        assertEquals(true, assessment.isClean)
        assertEquals(SecurityBotRecommendation.ALLOW, assessment.recommendation)
    }

    @Test fun irokaBridgeRejectsUnavailableOrUnboundReceipts() {
        val request = IrokaSecurityAssessmentRequest("req-1", "nonce-1", "device-ref", "policy-v1", emptyList())
        val unavailable = IrokaSecurityBridge(
            IrokaSecurityTransport { null },
            IrokaReceiptVerifier { _, _, _ -> true }
        )
        assertEquals(IrokaGovernanceDecision.ESCALATE, unavailable.requestAssessment(request, 100).decision)

        val receipt = IrokaGovernanceReceipt("wrong-request", "nonce-1", "policy-v1",
            IrokaGovernanceDecision.ALLOW, 90, 200, "key-1", byteArrayOf(1))
        val bridge = IrokaSecurityBridge(
            IrokaSecurityTransport { receipt },
            IrokaReceiptVerifier { _, _, _ -> true }
        )
        val result = bridge.requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.ESCALATE, result.decision)
        assertEquals("IROKA_RECEIPT_INVALID", result.reasonCode)
    }

    @Test fun irokaBridgeRequiresSignatureVerifierAndCurrentBoundReceipt() {
        val request = IrokaSecurityAssessmentRequest("req-2", "nonce-2", "device-ref", "policy-v2", emptyList())
        val receipt = IrokaGovernanceReceipt("req-2", "nonce-2", "policy-v2",
            IrokaGovernanceDecision.REQUIRE_APPROVAL, 90, 200, "key-2", byteArrayOf(1))
        val accepted = IrokaSecurityBridge(
            IrokaSecurityTransport { receipt },
            IrokaReceiptVerifier { _, _, _ -> true }
        ).requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.REQUIRE_APPROVAL, accepted.decision)
        assertNotNull(accepted.receipt)

        val invalidSignature = IrokaSecurityBridge(
            IrokaSecurityTransport { receipt },
            IrokaReceiptVerifier { _, _, _ -> false }
        ).requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.ESCALATE, invalidSignature.decision)
        assertNull(invalidSignature.receipt)
    }
}
