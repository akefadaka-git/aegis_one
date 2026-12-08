package org.akefadaka.aegis.policy

/**
 * Deterministic local security-analysis bots.
 *
 * Bots emit typed findings only. They do not authenticate principals, grant
 * capabilities, approve actions, mutate policy, or perform protected effects.
 * Their output is advisory input to PolicyEvaluator and the IROKA governance boundary.
 */
enum class SecurityBotSeverity { INFO, LOW, MEDIUM, HIGH, CRITICAL }
enum class SecurityBotRecommendation { ALLOW, DENY, REQUIRE_APPROVAL, ESCALATE }
enum class AuditIntegrityState { INTACT, TAMPERED, UNAVAILABLE }

enum class SecurityFindingCode {
    AUDIT_CHAIN_TAMPERED, AUDIT_STORAGE_UNAVAILABLE, SIGNED_ARTIFACT_INVALID,
    MALWARE_SIGNATURE_MATCH, PHISHING_INDICATOR, PERMISSION_DRIFT, POLICY_STALE,
    CAPABILITY_EVIDENCE_STALE, CONSENT_MISSING, AUTH_FAILURE_BURST,
    UNEXPECTED_NETWORK_EGRESS, RESOURCE_EXHAUSTION, BOT_EXECUTION_FAILED
}

data class SecurityTelemetrySnapshot(
    val auditIntegrity: AuditIntegrityState = AuditIntegrityState.INTACT,
    val signedArtifactValid: Boolean = true,
    val malwareDetected: Boolean = false,
    val phishingDetected: Boolean = false,
    val permissionDrift: Boolean = false,
    val policyFresh: Boolean = true,
    val capabilityEvidenceFresh: Boolean = true,
    val consentValid: Boolean = true,
    val failedAuthenticationAttempts: Int = 0,
    val unexpectedNetworkEgress: Boolean = false,
    val resourceExhaustion: Boolean = false
) {
    init { require(failedAuthenticationAttempts >= 0) }
}

data class SecurityBotFinding(
    val botId: String,
    val code: SecurityFindingCode,
    val severity: SecurityBotSeverity,
    val recommendation: SecurityBotRecommendation
) {
    init { require(botId.matches(Regex("[a-z][a-z0-9-]{1,63}"))) }
}

data class SecurityBotAssessment(
    val findings: List<SecurityBotFinding>,
    val recommendation: SecurityBotRecommendation
) {
    val isClean: Boolean get() = findings.isEmpty()
}

interface DeterministicSecurityBot {
    val id: String
    fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding>
}

private class IntegritySecurityBot : DeterministicSecurityBot {
    override val id = "integrity"
    override fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding> = buildList {
        when (snapshot.auditIntegrity) {
            AuditIntegrityState.INTACT -> Unit
            AuditIntegrityState.TAMPERED -> add(SecurityBotFinding(id, SecurityFindingCode.AUDIT_CHAIN_TAMPERED,
                SecurityBotSeverity.CRITICAL, SecurityBotRecommendation.ESCALATE))
            AuditIntegrityState.UNAVAILABLE -> add(SecurityBotFinding(id, SecurityFindingCode.AUDIT_STORAGE_UNAVAILABLE,
                SecurityBotSeverity.HIGH, SecurityBotRecommendation.ESCALATE))
        }
        if (!snapshot.signedArtifactValid) add(SecurityBotFinding(id, SecurityFindingCode.SIGNED_ARTIFACT_INVALID,
            SecurityBotSeverity.CRITICAL, SecurityBotRecommendation.DENY))
    }
}

private class ThreatIntelligenceBot : DeterministicSecurityBot {
    override val id = "threat-intelligence"
    override fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding> = buildList {
        if (snapshot.malwareDetected) add(SecurityBotFinding(id, SecurityFindingCode.MALWARE_SIGNATURE_MATCH,
            SecurityBotSeverity.CRITICAL, SecurityBotRecommendation.DENY))
        if (snapshot.phishingDetected) add(SecurityBotFinding(id, SecurityFindingCode.PHISHING_INDICATOR,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.REQUIRE_APPROVAL))
    }
}

private class PolicyDriftBot : DeterministicSecurityBot {
    override val id = "policy-drift"
    override fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding> = buildList {
        if (snapshot.permissionDrift) add(SecurityBotFinding(id, SecurityFindingCode.PERMISSION_DRIFT,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.ESCALATE))
        if (!snapshot.policyFresh) add(SecurityBotFinding(id, SecurityFindingCode.POLICY_STALE,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.ESCALATE))
        if (!snapshot.capabilityEvidenceFresh) add(SecurityBotFinding(id, SecurityFindingCode.CAPABILITY_EVIDENCE_STALE,
            SecurityBotSeverity.MEDIUM, SecurityBotRecommendation.DENY))
        if (!snapshot.consentValid) add(SecurityBotFinding(id, SecurityFindingCode.CONSENT_MISSING,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.DENY))
    }
}

private class RuntimeAnomalyBot : DeterministicSecurityBot {
    override val id = "runtime-anomaly"
    override fun inspect(snapshot: SecurityTelemetrySnapshot): List<SecurityBotFinding> = buildList {
        if (snapshot.failedAuthenticationAttempts >= 5) add(SecurityBotFinding(id, SecurityFindingCode.AUTH_FAILURE_BURST,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.ESCALATE))
        if (snapshot.unexpectedNetworkEgress) add(SecurityBotFinding(id, SecurityFindingCode.UNEXPECTED_NETWORK_EGRESS,
            SecurityBotSeverity.HIGH, SecurityBotRecommendation.ESCALATE))
        if (snapshot.resourceExhaustion) add(SecurityBotFinding(id, SecurityFindingCode.RESOURCE_EXHAUSTION,
            SecurityBotSeverity.MEDIUM, SecurityBotRecommendation.REQUIRE_APPROVAL))
    }
}

/** Fixed roster and stable ordering make identical snapshots produce identical assessment. */
class SecurityBotEngine(
    bots: List<DeterministicSecurityBot> = listOf(
        IntegritySecurityBot(), ThreatIntelligenceBot(), PolicyDriftBot(), RuntimeAnomalyBot()
    )
) {
    private data class RegisteredBot(val id: String, val bot: DeterministicSecurityBot)
    private val roster = bots.map { RegisteredBot(it.id, it) }

    init {
        require(roster.isNotEmpty()) { "At least one security bot must be configured." }
        require(roster.map { it.id }.distinct().size == roster.size)
        require(roster.all { it.id.matches(Regex("[a-z][a-z0-9-]{1,63}")) })
    }

    fun assess(snapshot: SecurityTelemetrySnapshot): SecurityBotAssessment {
        val findings = roster.flatMap { registered ->
            try {
                registered.bot.inspect(snapshot).also { output ->
                    require(output.all { it.botId == registered.id }) {
                        "Security bot emitted a finding under another bot identity."
                    }
                }
            } catch (_: Exception) {
                listOf(SecurityBotFinding(
                    registered.id,
                    SecurityFindingCode.BOT_EXECUTION_FAILED,
                    SecurityBotSeverity.CRITICAL,
                    SecurityBotRecommendation.ESCALATE
                ))
            }
        }.sortedWith(
            compareByDescending<SecurityBotFinding> { it.severity.ordinal }
                .thenBy { it.botId }
                .thenBy { it.code.name }
        )
        val recommendation = when {
            findings.any { it.recommendation == SecurityBotRecommendation.ESCALATE } ->
                SecurityBotRecommendation.ESCALATE
            findings.any { it.recommendation == SecurityBotRecommendation.DENY } ->
                SecurityBotRecommendation.DENY
            findings.any { it.recommendation == SecurityBotRecommendation.REQUIRE_APPROVAL } ->
                SecurityBotRecommendation.REQUIRE_APPROVAL
            else -> SecurityBotRecommendation.ALLOW
        }
        return SecurityBotAssessment(findings, recommendation)
    }
}

/** An IROKA governance result is never an execution grant. */
enum class IrokaGovernanceDecision { ALLOW, DENY, REQUIRE_APPROVAL, ESCALATE }

private fun isIrokaAsciiToken(value: String, maxLength: Int): Boolean =
    value.isNotEmpty() && value.length <= maxLength && value.all {
        it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' ||
            it == '-' || it == '_' || it == '.' || it == ':'
    }

data class IrokaSecurityAssessmentRequest(
    val requestId: String,
    val nonce: String,
    val deviceRef: String,
    val policyVersion: String,
    val findings: List<SecurityBotFinding>,
    val schemaVersion: Int = 1
) {
    init {
        require(isIrokaAsciiToken(requestId, 128))
        require(nonce.length in 16..256 && isIrokaAsciiToken(nonce, 256))
        require(deviceRef.matches(Regex("[a-f0-9]{64}")))
        require(isIrokaAsciiToken(policyVersion, 128) && schemaVersion == 1)
        require(findings.size <= 256)
    }
}

data class IrokaGovernanceReceipt(
    val schemaVersion: Int,
    val requestId: String,
    val nonce: String,
    val deviceRef: String,
    val policyVersion: String,
    val decision: IrokaGovernanceDecision,
    val issuedAtEpochSeconds: Long,
    val expiresAtEpochSeconds: Long,
    val keyId: String,
    val signature: ByteArray
) {
    init {
        require(schemaVersion == 1)
        require(isIrokaAsciiToken(requestId, 128) && nonce.length in 16..256)
        require(isIrokaAsciiToken(policyVersion, 128))
        require(issuedAtEpochSeconds >= 0 && expiresAtEpochSeconds > issuedAtEpochSeconds)
        require(expiresAtEpochSeconds - issuedAtEpochSeconds <= 60)
        require(isIrokaAsciiToken(keyId, 128) && signature.size == 64)
    }
}

fun interface IrokaSecurityTransport {
    fun requestGovernanceAssessment(request: IrokaSecurityAssessmentRequest): IrokaGovernanceReceipt?
}

fun interface IrokaReceiptVerifier {
    fun verify(request: IrokaSecurityAssessmentRequest, receipt: IrokaGovernanceReceipt, nowEpochSeconds: Long): Boolean
}

data class IrokaBridgeResult(
    val decision: IrokaGovernanceDecision,
    val receipt: IrokaGovernanceReceipt? = null,
    val reasonCode: String? = null
)

/**
 * Direct IROKA bridge boundary. Missing transport, invalid signatures, mismatched
 * request/nonce/policy, expiry and transport failure all fail closed to ESCALATE.
 * Local PolicyEvaluator and G09 remain mandatory after this response.
 */
class IrokaSecurityBridge(
    private val transport: IrokaSecurityTransport,
    private val verifier: IrokaReceiptVerifier
) {
    fun requestAssessment(request: IrokaSecurityAssessmentRequest, nowEpochSeconds: Long): IrokaBridgeResult {
        if (nowEpochSeconds < 0) return IrokaBridgeResult(IrokaGovernanceDecision.ESCALATE, reasonCode = "INVALID_CLOCK")
        val receipt = try {
            transport.requestGovernanceAssessment(request)
        } catch (_: Exception) {
            null
        } ?: return IrokaBridgeResult(IrokaGovernanceDecision.ESCALATE, reasonCode = "IROKA_UNAVAILABLE")
        val bindingAndTimeValid = receipt.schemaVersion == request.schemaVersion &&
            receipt.requestId == request.requestId &&
            receipt.nonce == request.nonce &&
            receipt.deviceRef == request.deviceRef &&
            receipt.policyVersion == request.policyVersion &&
            nowEpochSeconds >= receipt.issuedAtEpochSeconds &&
            nowEpochSeconds < receipt.expiresAtEpochSeconds
        val signatureValid = if (bindingAndTimeValid) {
            try { verifier.verify(request, receipt, nowEpochSeconds) }
            catch (_: Exception) { false }
        } else false
        if (!signatureValid) {
            return IrokaBridgeResult(IrokaGovernanceDecision.ESCALATE, reasonCode = "IROKA_RECEIPT_INVALID")
        }
        return IrokaBridgeResult(receipt.decision, receipt)
    }
}
