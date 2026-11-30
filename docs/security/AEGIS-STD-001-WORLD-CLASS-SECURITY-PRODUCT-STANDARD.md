# AEGIS ONE — World-Class Security Product Standard

**Document ID:** AEGIS-STD-001  
**Version:** 1.0.0  
**Status:** GOVERNING PRODUCT SECURITY AND ENGINEERING STANDARD  
**Effective:** 2026-12-01  
**Repository:** `akefadaka-git/aegis_one`  
**Applies to:** All AEGIS ONE product, platform, security, privacy, test, release, and operational work

## 1. Authority, precedence, and applicability

This document is the repository's governing product-security and engineering standard. It controls security architecture, implementation quality, threat modeling, privacy, verification, progress measurement, and release evidence.

Precedence:
1. Explicit Owner decisions and separately recorded authorizations.
2. AEGIS-STD-001 for product security and engineering requirements.
3. The frozen A1 product/architecture baseline, except where a later explicit Owner decision or this standard narrows or clarifies a security boundary.
4. Approved architecture decisions, feature design gates, contracts, implementation plans, and subordinate records.
5. Historical reports and superseded drafts.

This standard does not itself authorize new product scope, production keys, device enrollment, merge, release, or deployment. A feature-specific approval and the applicable stage authorization remain necessary. Existing A1/A2 closure records remain historical records; this standard introduces a supplemental conformance baseline and does not silently rewrite their history.

Where older documents describe VPN, Device Owner, remote management, family, or enterprise functions, those capabilities remain conditional/future work and MUST NOT be activated in the consumer MVP without separate scope, platform, privacy, legal, and security approval. The approved v1 personal-vault rules remain binding: user-controlled high-entropy recovery, no operator recovery, and no enterprise escrow of personal vault keys.

Normative terms: **MUST/MUST NOT** are mandatory; **SHOULD/SHOULD NOT** are strong recommendations requiring documented rationale when not followed; **MAY** is optional.

## 2. Product mission and non-negotiable principles

AEGIS ONE is a privacy-first, evidence-based device-security product. Its purpose is to help users understand device security, inspect user-selected content within explicit limits, protect personal data, and make safer decisions.

The product MUST:
- be secure and private by default;
- use least privilege and explicit user consent;
- prefer local processing where feasible;
- enforce authorization in security services, not only in UI controls;
- isolate security domains and minimize shared authority;
- fail safely and explain unavailable, stale, unsupported, and uninspected states;
- preserve user control of personal data and recovery;
- make every material security claim traceable to evidence;
- disclose platform and product limitations.

AEGIS ONE MUST NOT claim universal malware detection, guaranteed immunity, or complete protection against a compromised operating system. A model, agent, recommendation, retrieved document, or remote message MUST NOT self-authorize a protected action.

## 3. Scope and capability boundaries

### 3.1 Approved consumer-first capability scope
- local, user-selected file and app-owned-file inspection;
- device security posture and supported Android security signals;
- launcher-visible application inventory and privacy/access review;
- user-triggered foreground alerts;
- explainable phishing and suspicious-content indicators;
- optional, user-authorized call screening within supported Android APIs;
- read-only network posture;
- local personal encrypted vault;
- security findings and evidence history.

### 3.2 Exclusions and conditional capabilities
Unless separately assessed and authorized, the consumer MVP MUST NOT require root, broad storage access, Device Administrator/Device Owner, VPN, hidden monitoring, remote tracking/wipe, automatic file deletion/quarantine, silent collection, or operator/enterprise access to personal vault keys.

Android management, VPN, family, enterprise, remote-command, and cross-platform capabilities are conditional workstreams. They require their own scope, threat model, consent/authority model, legal/privacy assessment where applicable, platform feasibility proof, and acceptance tests. Ordinary app privileges MUST NOT be represented as OS-level enforcement.

## 4. Architecture requirements

AEGIS ONE MUST maintain independently testable security domains:
1. user experience and security dashboard;
2. device posture;
3. threat inspection;
4. personal vault;
5. privacy and access review;
6. communication safety;
7. evidence and audit;
8. local policy/security core;
9. platform adapters.

Each domain MUST document its responsibility, assets, data flows, trust boundaries, permissions, authorization rules, failure behavior, dependencies, and acceptance evidence.

Mandatory isolation:
- vault keys and plaintext MUST remain outside scanner and AI authority;
- the scanner MUST NOT modify or delete inspected user files;
- evidence services MUST NOT expose vault plaintext or recovery secrets;
- network services MUST NOT be a dependency for local-only protections;
- AI can explain and recommend but MUST NOT grant permissions, change keys, delete files, or execute protected actions;
- each security service MUST validate input and authorization at its own boundary;
- failure in one domain SHOULD NOT compromise unrelated domains.

Android adapters MUST use documented platform APIs. Hardware-backed Keystore, StrongBox, biometric, attestation, and managed-device capabilities MUST be detected and verified; they MUST NOT be inferred from model name or successful API calls.

## 5. Security and privacy control requirements

### 5.1 Identity, authentication, and authorization
Sensitive operations MUST require appropriate authentication, scoped authorization, and explicit user consent where applicable. Protected operations MUST fail closed on missing, invalid, expired, revoked, replayed, or indeterminate authority. Authentication attempts and recovery operations MUST have appropriate abuse controls. Hiding a button is not authorization.

### 5.2 Personal vault cryptography
The approved v1 construction is:
- 256-bit random DEK per vault;
- AES-256-GCM with 12-byte nonce and 128-bit tag;
- non-exportable Android Keystore AES wrapping key;
- 256-bit CSPRNG-generated user recovery secret;
- HKDF-SHA-256 with 16-byte random salt and purpose-separated info;
- independent local-device and recovery wraps of the DEK;
- authenticated, versioned metadata/AAD;
- ciphertext-only export/import and re-wrapping under a receiving device's new local key.

Requirements:
- never reuse a GCM nonce with the same key;
- never log or persist the recovery secret, derived recovery key, or plaintext DEK;
- reject invalid tags, malformed/truncated/oversized envelopes, unknown versions, and trailing data;
- preserve existing valid vault state until replacement data is fully authenticated and atomically committed;
- implement persistent anti-rollback state and document its limits under a compromised OS;
- implement biometric authorization through appropriate Keystore key-use authorization, not merely a UI gate;
- do not silently downgrade to plaintext or weaker key custody;
- disclose that losing both recovery material and usable encrypted data makes recovery impossible.

### 5.3 Threat inspection
Inspection MUST be bounded by file size, memory, CPU/time, archive depth, and parser limits. Untrusted content MUST never be executed. The initial scope is user-selected files and app-owned files. Findings MUST distinguish a confirmed signature match, suspicious indicator, no match in the current database, unsupported format, stale/missing rules, scan limit, corrupt input, and engine error.

Signed rule packs MUST validate canonical manifest, signature, digest, schema, engine compatibility, provenance/license, expiry, revocation, and monotonic version before atomic activation. Engine licensing does not grant rights to third-party rules. No automatic deletion or quarantine is allowed.

### 5.4 Privacy, storage, and communications
Collect only information needed for a documented function. No sensitive file, message, call, contact, vault, or device data may be transmitted without a defined, authorized purpose. Secrets and sensitive plaintext MUST NOT appear in logs, crash reports, notifications, analytics, clipboard, or recent-app previews. Data retention, deletion, export, and backup behavior MUST be documented. Call screening MUST remain user-authorized and transparent.

### 5.5 Supply chain and updates
Dependencies MUST be inventoried, version-controlled, license-reviewed, and checked for known vulnerabilities. Release artifacts MUST be traceable to exact source commits and verified signing provenance. Secret scanning and an SBOM MUST run in the release pipeline. SBOM validation MUST establish dependency coverage, not merely JSON/XML validity. Update signatures, rollback behavior, and recovery from interrupted updates MUST be tested before production use.

## 6. Threat model requirements

Maintain a living threat model containing assets, adversaries, entry points, trust boundaries, attack paths, mitigations, residual risks, and verification cases.

Minimum protected assets: vault plaintext and keys; recovery material; selected files; authentication/authorization state; local policies; signing trust anchors and rule packs; security evidence; update integrity; privacy-sensitive device metadata.

Minimum adversaries: opportunistic thief; malicious application; phishing/social-engineering operator; attacker with temporary physical access; malicious or compromised update source; malicious rule-pack publisher; backup/export manipulator; vulnerable dependency/supply-chain attacker; malicious administrator where a separately approved management mode exists; compromised OS/kernel.

Minimum threat coverage:
- lost/stolen device and unauthorized vault access;
- recovery-secret theft, guessing, and misuse;
- ciphertext, metadata, nonce, and tag manipulation;
- rollback, interrupted write, and device replacement;
- malicious/malformed/oversized files and archives;
- forged, expired, revoked, replayed, or downgraded rule packs;
- phishing and misleading URLs;
- permission misuse and exported-component abuse;
- log/backup/crash-data leakage;
- dependency and build-artifact compromise;
- unauthorized cross-user, cross-mode, or cross-tenant access if those modes are later enabled;
- AI prompt/content manipulation and attempted self-authorization;
- operating-system compromise and residual-risk disclosure.

Risk levels:
- **Critical:** credible compromise of vault keys/plaintext, application trust, or multiple users' protected data.
- **High:** unauthorized access, security bypass, or material integrity failure.
- **Medium:** meaningful but constrained security weakness.
- **Low:** limited impact weakness.
- **Informational:** hardening or observability improvement.

Critical findings block release. High findings block release unless the Owner explicitly accepts a documented residual risk with rationale and compensating controls. No schedule pressure justifies silently waiving a critical finding.

## 7. Measurable acceptance criteria

| Domain | Minimum acceptance evidence |
|---|---|
| Architecture | Every in-scope domain has documented assets, trust boundaries, data flows, permission rationale, failure behavior, and threat-to-test mapping |
| Authentication/authorization | Positive and negative tests; unauthorized, expired, revoked, replayed, and malformed requests denied at service boundary |
| Vault | Persistent storage; authenticated encryption; nonce uniqueness; wrong-secret/tamper rejection; two-device ciphertext-only export/import; receiving-device re-wrap; persistent rollback tests; interruption/atomicity tests; biometric/key-invalidation tests on supported physical devices |
| Threat inspection | Bounded resource tests; harmless positive fixtures; negative/near-match fixtures; malformed/oversized input; source-file unchanged; typed UNKNOWN/error states; no execution or automatic deletion |
| Signed rule packs | Invalid signature/key, expiry, revocation, downgrade, duplicate IDs, malformed/oversized pack, and interrupted activation all rejected safely |
| Device posture | Every reported signal has provenance, freshness, and platform limitation; unknown is not promoted to verified |
| Privacy | Permission inventory and data-flow/retention review; no confirmed secret/plaintext leakage in logs or diagnostics |
| Audit/evidence | Authenticated, durable storage adapter; atomic sequence append; tamper/gap detection; no sensitive payloads |
| Supply chain | Complete validated SBOM; dependency/license/vulnerability review; secret scan; exact source-to-artifact provenance |
| Compatibility | Emulator and physical-device matrix for each declared supported configuration; platform-specific behavior tested |
| Release assurance | Required tests pass on one exact candidate SHA; no unresolved Critical/High findings except documented Owner-accepted High risk |

A test result proves only the tested behavior and environment. A passing build is not a penetration test, and an emulator is not a substitute for physical-device evidence.

## 8. Evidence and verification discipline

Every requirement MUST have a unique ID, implementation reference, acceptance method, exact full source SHA, terminal test/run/job identifiers, artifact/report reference, result, limitation, and status.

Permitted statuses:
- **NOT STARTED**
- **DESIGNED**
- **IMPLEMENTED — UNVERIFIED**
- **VERIFIED** (all applicable acceptance criteria pass)
- **PARTIAL**
- **BLOCKED**
- **NOT APPLICABLE** (with rationale)

Do not infer success from an in-progress job. Do not attribute one attempt's artifacts to another attempt. Do not call an infrastructure failure an application failure. Do not call an application assertion failure an infrastructure failure without evidence. Do not weaken tests to obtain a pass. After a repair, rerun the affected checks against the resulting exact SHA; rerun broader checks where the change affects shared components or release integrity.

## 9. Stage gates and authorization

- **A1 — Assessment/specification/freeze:** scope, architecture, threat model, security requirements, platform constraints, and acceptance criteria approved.
- **A2 — Read-only reconciliation:** compare repository and evidence against approved requirements; classify verified, implemented-unverified, partial, missing, conflicting, and blocked items. No application implementation changes.
- **A3 — Implementation:** implement only authorized scope; preserve boundaries; add positive and negative tests; maintain traceability.
- **A4 — Exact-SHA verification:** run required build, unit, integration, instrumentation, compatibility, security, privacy, and supply-chain checks against the final candidate SHA; resolve failures with evidence.
- **Pre-A5 independent assessment:** independent security assessment/penetration testing is performed only against a frozen candidate immediately before the deployment decision. It is not a routine A2, A3, or A4 activity.
- **A5 — Deployment:** requires A4 evidence, pre-deployment independent assessment disposition, explicit Owner approval for the exact SHA, a rollback plan, and separate authorization for production mutations.

Passing one gate does not authorize the next. Merge, signing, release, installation, enrollment, and deployment are separately controlled actions.

## 10. Completion measurement

Overall product completion is the weighted sum of domain scores:

| Domain | Weight |
|---|---:|
| Architecture and threat model | 10% |
| Authentication and access control | 10% |
| Personal vault | 20% |
| Threat inspection | 15% |
| Device posture | 10% |
| Privacy and communication safety | 10% |
| Evidence and audit | 10% |
| Supply-chain security | 5% |
| Verification and release assurance | 10% |
| **Total** | **100%** |

For each domain, assign credit only against requirements with recorded evidence. As a starting rubric: not started 0%; approved design 20%; implemented 50%; automated tests pass 70%; applicable negative/platform tests pass 90%; all domain acceptance criteria and evidence complete 100%. Partial credit must be supported by a requirement-level register. A failed or unrun mandatory acceptance test prevents the affected requirement from being marked verified.

## 11. Mandatory daily reporting format

Every daily report MUST show, in this order:
1. reporting date and timezone;
2. overall completion percentage and method;
3. yesterday's baseline, today's score, and percentage-point change;
4. domain-level percentages and evidence;
5. completed work and exact source SHA;
6. CI/workflow run IDs, attempts, job IDs, terminal results, and artifact/report references;
7. deployment readiness: **NOT READY**, **CONDITIONAL**, or **READY**;
8. blockers with severity, reproduction evidence, exit criteria, and owner/workstream;
9. immediate next step, singular and prioritized;
10. main branch SHA and whether it changed; merge/deployment/production mutation status.

Comparison rules:
- Use the same weights and scoring rubric for yesterday and today.
- If yesterday's score was not calculated using the current method, mark it **NOT COMPARABLE** and establish a corrected baseline; never fabricate a daily delta.
- Documentation-only work does not increase implementation completion unless it closes a documented design requirement.
- Report both product completion and current-stage completion; never conflate a verification tranche with total product completion.
- Distinguish measured progress from estimates and label estimates explicitly.

## 12. Required repository records

Maintain:
- product requirements and traceability register;
- architecture decisions;
- threat model and risk register;
- permission and data inventory;
- cryptographic design and test record;
- dependency/license/SBOM register;
- test and exact-SHA evidence register;
- vulnerability and remediation register;
- daily progress reports;
- release gate and deployment/rollback records.

## 13. Definition of a release-ready product

A release candidate is eligible for release consideration only when all in-scope acceptance criteria pass on the same exact SHA; critical findings are resolved; high findings are resolved or explicitly accepted by the Owner; vault recovery/transfer and rollback behavior are verified; threat inspection has validated bounded behavior and signed-rule trust; privacy and permission boundaries are assessed; supported physical devices are tested; the SBOM and release provenance are complete; and user-facing security claims accurately describe coverage and limitations.

"World-class" is a product objective, not a certification. Independent assessment, vulnerability response, and continuous security maintenance remain necessary.

---
**End of AEGIS-STD-001 v1.0.0**