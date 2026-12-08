package org.akefadaka.aegis.policy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
        val request = IrokaSecurityAssessmentRequest("req-1", "0123456789abcdef0123456789abcdef", "a".repeat(64), "policy-v1", emptyList())
        val unavailable = IrokaSecurityBridge(
            IrokaSecurityTransport { null },
            IrokaReceiptVerifier { _, _, _ -> true }
        )
        assertEquals(IrokaGovernanceDecision.ESCALATE, unavailable.requestAssessment(request, 100).decision)

        val receipt = IrokaGovernanceReceipt(1, "wrong-request", "0123456789abcdef0123456789abcdef", "a".repeat(64), "policy-v1",
            IrokaGovernanceDecision.ALLOW, 90, 120, "key-1", ByteArray(64))
        val bridge = IrokaSecurityBridge(
            IrokaSecurityTransport { receipt },
            IrokaReceiptVerifier { _, _, _ -> true }
        )
        val result = bridge.requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.ESCALATE, result.decision)
        assertEquals("IROKA_RECEIPT_INVALID", result.reasonCode)
    }

    @Test fun irokaBridgeRequiresSignatureVerifierAndCurrentBoundReceipt() {
        val request = IrokaSecurityAssessmentRequest("req-2", "0123456789abcdef0123456789abcdef", "b".repeat(64), "policy-v2", emptyList())
        val receipt = IrokaGovernanceReceipt(1, "req-2", "0123456789abcdef0123456789abcdef", "b".repeat(64), "policy-v2",
            IrokaGovernanceDecision.REQUIRE_APPROVAL, 90, 120, "key-2", ByteArray(64))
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

    @Test fun emptyBotRosterCannotProduceAnAllowAssessment() {
        assertFailsWith<IllegalArgumentException> {
            SecurityBotEngine(emptyList())
        }
    }

    @Test fun botExceptionsAndSpoofedFindingIdentitiesEscalate() {
        val throwing = object : DeterministicSecurityBot {
            override val id = "broken-bot"
            override fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding> {
                throw Exception("bot unavailable")
            }
        }
        val spoofing = object : DeterministicSecurityBot {
            override val id = "trusted-bot"
            override fun inspect(snapshot: SecurityTelemetrySnapshot) = listOf(
                SecurityBotFinding("other-bot", SecurityFindingCode.POLICY_STALE,
                    SecurityBotSeverity.LOW, SecurityBotRecommendation.ALLOW)
            )
        }
        val failed = SecurityBotEngine(listOf(throwing)).assess(SecurityTelemetrySnapshot())
        val spoofed = SecurityBotEngine(listOf(spoofing)).assess(SecurityTelemetrySnapshot())
        assertEquals(SecurityBotRecommendation.ESCALATE, failed.recommendation)
        assertEquals(SecurityFindingCode.BOT_EXECUTION_FAILED, failed.findings.single().code)
        assertEquals(SecurityBotRecommendation.ESCALATE, spoofed.recommendation)
        assertEquals(SecurityFindingCode.BOT_EXECUTION_FAILED, spoofed.findings.single().code)
    }

    @Test fun checkedIrokaTransportAndVerifierExceptionsFailClosed() {
        val request = IrokaSecurityAssessmentRequest("req-checked", "0123456789abcdef0123456789abcdef",
            "c".repeat(64), "policy-v3", emptyList())
        val transportFailure = IrokaSecurityBridge(
            IrokaSecurityTransport { throw Exception("network unavailable") },
            IrokaReceiptVerifier { _, _, _ -> true }
        ).requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.ESCALATE, transportFailure.decision)
        assertEquals("IROKA_UNAVAILABLE", transportFailure.reasonCode)

        val receipt = IrokaGovernanceReceipt(1, "req-checked", request.nonce, request.deviceRef,
            request.policyVersion, IrokaGovernanceDecision.ALLOW, 90, 120, "key-3", ByteArray(64))
        val verifierFailure = IrokaSecurityBridge(
            IrokaSecurityTransport { receipt },
            IrokaReceiptVerifier { _, _, _ -> throw Exception("crypto provider unavailable") }
        ).requestAssessment(request, 100)
        assertEquals(IrokaGovernanceDecision.ESCALATE, verifierFailure.decision)
        assertEquals("IROKA_RECEIPT_INVALID", verifierFailure.reasonCode)
    }

    @Test fun eachSecuritySignalHasStableFindingAndAuthenticationBurstThreshold() {
        val engine = SecurityBotEngine()
        assertEquals(
            listOf(SecurityFindingCode.MALWARE_SIGNATURE_MATCH),
            engine.assess(SecurityTelemetrySnapshot(malwareDetected = true)).findings.map { it.code }
        )
        assertEquals(
            listOf(SecurityFindingCode.PHISHING_INDICATOR),
            engine.assess(SecurityTelemetrySnapshot(phishingDetected = true)).findings.map { it.code }
        )
        assertEquals(
            listOf(SecurityFindingCode.AUDIT_STORAGE_UNAVAILABLE),
            engine.assess(SecurityTelemetrySnapshot(auditIntegrity = AuditIntegrityState.UNAVAILABLE)).findings.map { it.code }
        )
        assertEquals(
            emptyList(),
            engine.assess(SecurityTelemetrySnapshot(failedAuthenticationAttempts = 4)).findings.map { it.code }
        )
        assertEquals(
            listOf(SecurityFindingCode.AUTH_FAILURE_BURST),
            engine.assess(SecurityTelemetrySnapshot(failedAuthenticationAttempts = 5)).findings.map { it.code }
        )
        assertEquals(
            SecurityBotRecommendation.ESCALATE,
            engine.assess(SecurityTelemetrySnapshot(unexpectedNetworkEgress = true)).recommendation
        )
    }
}
