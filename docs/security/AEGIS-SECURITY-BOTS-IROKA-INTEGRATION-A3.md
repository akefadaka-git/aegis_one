# AEGIS ONE Security Bots and IROKA Integration Contract

**ID:** AEGIS-SEC-BOTS-IROKA-001  
**Version:** 1.0  
**Status:** A3 implementation baseline; live IROKA transport and authority activation remain gated  
**Repository branch:** `docs/a1-baseline-a2-reconciliation`

## 1. Objectives

Provide efficient deterministic local security-analysis bots for Android and shared AEGIS core, with a typed integration boundary to IROKA. Bots analyze evidence and produce reproducible findings. They do not replace AEGIS PolicyEvaluator, IROKA G02 governance, G01 identity, G09 execution, or G11 assurance.

## 2. Deterministic bot roster

| Bot | Inputs | Detection |
|---|---|---|
| Integrity | Audit chain state, signed artifact verification | Tamper, unavailable audit, invalid signed artifacts |
| Threat intelligence | YARA/signature and phishing verdicts | Known malware and phishing indicators |
| Policy drift | Permission delta, policy freshness, capability evidence, consent | Stale policy, permission drift, missing consent |
| Runtime anomaly | Authentication failures, egress deviation, resource exhaustion | Burst failures, unexpected egress, resource exhaustion |

All inputs are typed and bounded. The initial engine is fixed-roster, local, model-independent and deterministic. Findings are sorted by severity, bot ID and finding code. Equal snapshots produce equal ordered assessments. No untrusted model output is included in the decision path.

## 3. Authority and action boundaries

- Bot findings are evidence, not authority.
- The existing AEGIS PolicyEvaluator remains the local enforcement point.
- IROKA owns governance decisions through G02 and authenticated identity through G01.
- G07 applies only when a workload is a governed agent; a bot/cell identifier is not identity.
- G08 owns durable workflow state; AEGIS does not create a second scheduler.
- G09 alone authorizes protected side effects using its separately verified, short-lived execution grant.
- G10 may evaluate adaptation proposals. Strategy selection is limited to pre-approved options.
- G11 owns audit integrity and independent assurance. Bots cannot certify themselves.
- G12 owns version promotion and controlled evolution. Bots cannot self-register, self-upgrade, mutate policy, replace artifacts, or change trust roots.

## 4. IROKA message protocol

AEGIS submits a versioned `IrokaSecurityAssessmentRequest` containing request ID, single-use nonce, 64-character lowercase-hex pseudonymous device reference, policy version and at most 256 bounded typed findings. IROKA validates the same schema in its governed Rust kernel, consumes request ID and nonce in its durable SQLite replay ledger, and returns a short-lived Ed25519-signed receipt. The receipt binds schema version, request ID, nonce, device reference, policy version, decision, issued/expiry epoch seconds and key ID.

The AEGIS bridge:
1. Rejects invalid local time.
2. Requests an assessment through an injected authenticated transport.
3. Checks request, nonce and policy binding.
4. Checks validity interval.
5. Verifies the receipt's RFC 8785/JCS canonical payload using the Android Ed25519 verifier and separately provisioned pinned-key provider.
6. Returns ESCALATE on unavailable transport, mismatched receipt, expired receipt or failed signature verification.

A valid IROKA receipt is a governance result, not an execution grant. AEGIS must still apply local policy, platform permission, consent and G09 controls. No arbitrary shell, reflection, dynamic code loading, unrestricted Intent or file path can be represented by this contract.

## 5. Trust and privacy

- Device references are pseudonymous; no credentials, vault plaintext, private keys or raw personal content are sent in assessment requests.
- Transport must use authenticated TLS with endpoint identity validation and bounded request/response sizes.
- Receipt signatures must be verified against pinned, revocable IROKA issuer keys. The transport itself is not the verifier.
- Nonces and request IDs require a durable replay ledger before live command use.
- Policy/key revocation freshness and secure time are mandatory for protected operations.
- Network loss, unknown policy, audit failure and uncertain outcomes fail closed to ESCALATE.
- Local bot analysis remains available offline; no offline IROKA ALLOW is inferred.

## 6. IROKA authority mapping

| IROKA authority | Integration responsibility |
|---|---|
| G01 | Authenticate IROKA service/workload and bind issuer identity |
| G02 | Governance, policy, risk and approval decision |
| G07 | Agent identity/delegation only when applicable |
| G08 | Correlation and durable orchestration; no duplicate scheduler |
| G09 | Protected execution grant and side effects |
| G10 | Evaluate learning/adaptation proposals |
| G11 | Durable audit, independent assurance and evidence |
| G12 | Manifest admission, compatibility, promotion and revocation |

The active cell registry remains a derived operational index, never an authority source. RuntimeCell and INGA ComputationalCell remain distinct.

## 7. Blockers before live activation

1. IROKA currently has a Rust governed-kernel library and architecture contracts, not a verified deployed mobile-facing assessment endpoint.
2. A production IROKA HTTPS endpoint, service identity, TLS/mTLS configuration, authenticated transport adapter and provisioned/revocable signing-key distribution are not present in repository evidence.
3. The IROKA kernel now has a durable single-use request-ID/nonce ledger; a production multi-node transactional adapter, policy/key revocation freshness and trusted-time integration remain required.
4. G09 command grant integration and end-to-end AEGIS/IROKA contract tests remain required.
5. IROKA cellular RuntimeCell registry authority remains an open IROKA A2 decision; AEGIS bots must not assume or create that registry.

Until these are closed, the AEGIS bridge, Ed25519 receipt verifier and IROKA kernel ingress are implemented, but no deployed HTTPS transport is proven; this is not yet a live connected service. Do not enable protected remote actions.

## 8. Acceptance

- Deterministic output and ordering for identical inputs.
- Integrity tamper and invalid signed artifact cause escalation/denial.
- Malware and phishing indicators are classified deterministically.
- Policy drift, stale evidence, missing consent and runtime anomalies are detected.
- IROKA receipt request/nonce/policy binding, expiry and signature verification are enforced.
- Unavailable transport and invalid receipts fail closed.
- No bot or IROKA assessment directly executes an operation.
- Android ARM64 YARA-X suite passes on an emulator, including load, rule compile, EICAR detection, benign negative, concurrent scans, timeout and cleanup.
