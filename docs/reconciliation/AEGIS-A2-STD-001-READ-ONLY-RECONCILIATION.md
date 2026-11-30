# AEGIS ONE — AEGIS-STD-001 A2 Read-Only Reconciliation

**Document ID:** AEGIS-A2-STD-REC-001  
**Version:** 1.0.0  
**Assessment date:** 2026-12-01 (Africa/Addis_Ababa, UTC+03:00)  
**Governing standard:** [AEGIS-STD-001](../security/AEGIS-STD-001-WORLD-CLASS-SECURITY-PRODUCT-STANDARD.md)  
**Repository:** `akefadaka-git/aegis_one`  
**Assessment branch:** `docs/a1-baseline-a2-reconciliation`  
**Implementation baseline SHA:** `73985b9eca99700c30b82efae245f8d331809f35`  
**Main SHA observed:** `570b6fe5abfcf0d7b369af63e211ab937bfe4024`  
**Disposition:** READ-ONLY RECONCILIATION COMPLETE — PARTIAL CONFORMANCE; FINDINGS CARRIED FORWARD

## 1. Purpose and assessment boundary

This assessment compares the repository implementation and available evidence at the exact implementation baseline SHA above against AEGIS-STD-001 v1.0.0.

The assessment is read-only with respect to application implementation. No application source, tests, build configuration, permissions, or CI workflows were changed as part of the reconciliation. The only repository additions for this task are this standard and this assessment record, plus a README governance pointer.

This is a supplemental conformance assessment against the newly established standard. It does not rewrite or retroactively invalidate the historical A1 freeze/A2 closure record dated 2026-11-25. That historical record states that A2 was closed under the then-current A2 exit criteria. This report records the additional requirements and gaps identified under AEGIS-STD-001.

No A3 implementation authorization, merge, release, signing, deployment, production mutation, handset installation, or enrollment is granted by this assessment.

## 2. Executive result

**Overall disposition: PARTIAL CONFORMANCE — NOT RELEASE READY.**

The repository contains meaningful security foundations: a native Android application, modular shared policy/security/audit code, bounded local file inspection, an Android Keystore vault primitive, explicit consumer/family/enterprise identity contracts, a deny-by-default policy evaluator, offline policy validation interfaces, and hash-chained audit structures.

The implementation is not yet a complete security product. The largest gaps are persistent vault storage and real second-device transfer, persistent anti-rollback, biometric-bound key use, production policy/signature/trust-root adapters, durable protected audit storage, maintained malware definitions and signed update packs, physical-device verification, and complete security/privacy assurance.

A current exact-SHA Android foundation workflow passed. The Keystore instrumentation attempt 2 failed before tests because the emulator did not boot; no attempt-2 XML or artifact was produced. The prior attempt's XML reported 15/17 passing, with two MainActivity launch timeouts. Those are separate evidence records and MUST NOT be conflated.

## 3. Repository integrity and inspected baseline

| Item | Observed value |
|---|---|
| Repository default branch | `main` |
| `main` SHA | `570b6fe5abfcf0d7b369af63e211ab937bfe4024` |
| Existing assessment branch | `docs/a1-baseline-a2-reconciliation` |
| Assessment implementation SHA | `73985b9eca99700c30b82efae245f8d331809f35` |
| New branch created | No |
| `main` modified | No |
| Application source modified by A2 | No |
| Tests weakened | No |
| Merge/deployment/production mutation | No |

The repository already contains A1, A2, A3, security design, contract, test, and workflow records. The README still describes A3 authorization as limited to A3.0–A3.5, while later repository records include A3.06/A3.07 portability work and separately approved A3.08 vault and A3.26 malware-engine design work. Treat the README's A3 scope summary as stale until it is reconciled with the later Owner decisions and implementation log.

The A1 baseline describes broader future VPN, family, enterprise, Device Owner, and remote-management capabilities. AEGIS-STD-001 makes the consumer-first boundary explicit and requires separate approval and acceptance for those conditional capabilities. No such deferred capability is considered enabled by this report.

## 4. Requirement-to-repository reconciliation

Statuses: **PARTIAL** means some required design or implementation exists but one or more mandatory acceptance criteria remain unmet; **IMPLEMENTED — UNVERIFIED** means code exists without sufficient passing evidence; **MISSING** means no production implementation/evidence was found; **VERIFIED** is limited to the exact tested behavior and SHA.

| Standard area | Repository evidence at baseline | Status | Principal gap / acceptance still required |
|---|---|---|---|
| Architecture and threat model | A1 architecture baseline; A1 threat model; A2 contracts and traceability; KMP architecture ADR; new AEGIS-STD-001 | PARTIAL | Reconcile older broad scope and current consumer-first scope; complete requirement-level traceability and data-flow/permission inventory |
| Identity/authentication/authorization | Shared identity contracts, capability provenance, deterministic policy evaluator, consent and mode types | PARTIAL | No production identity provider, user authentication lifecycle, production signature verifier/trust roots, or biometric authorization |
| Personal vault | Approved A3.08 crypto design; Android Keystore AES-GCM implementation; envelope and recovery wrapping; four vault instrumentation tests plus three custody tests in prior successful test execution | PARTIAL | No persistent vault store, proven clean-device cross-device export/import workflow, durable rollback counter, biometric key authorization, full interrupted-write/backup/device-replacement matrix, or physical-device KeyStore assurance |
| Threat inspection | 25 MiB bounded local stream scan, SHA-256, EICAR test marker, basic magic/extension checks; APK metadata inspection capped at 100 MiB | PARTIAL | Built-in signature catalog contains only harmless EICAR marker; no maintained malware corpus, production YARA/YARA-X engine, signed rule-pack updater, full parser fuzzing, or resource/performance matrix |
| Device posture | Android system signal UI and launcher-visible app inventory; platform capability/provenance model | PARTIAL | Physical-device facts and hardware/boot signals not verified; no comprehensive supported-device matrix |
| Privacy and communication safety | Manifest currently requests ACCESS_NETWORK_STATE; app backup disabled; user-bound call-screening service checks a local block list; local phishing/spam heuristics | PARTIAL | Complete data-flow/retention review, role selection behavior, abuse tests, false-positive/false-negative corpus, and cross-version call-screening validation remain |
| Evidence and audit | Typed minimized audit event schema, hash-linked sequence model, protected-storage interface, audit tests | PARTIAL | No production durable protected storage adapter, atomic transactional persistence, authenticated receipts, or device-backed audit key lifecycle |
| Supply chain | Pinned Gradle wrapper/JDK workflow, Gitleaks full-history scan, CycloneDX SBOM generation/validation, CI artifact preservation | PARTIAL | Add/verify dependency vulnerability and license review, complete SBOM coverage for every release artifact, signing provenance, and update-integrity tests |
| Verification and release assurance | Foundation CI; JVM/shared-core workflows; Android instrumentation workflow; synthetic crypto and UI tests | PARTIAL | Latest instrumentation attempt 2 is infrastructure-blocked; earlier attempt had two launch timeouts; no complete physical-device matrix or pre-deployment independent assessment |

### 4.1 Architecture and threat model

**Evidence:** `docs/architecture/A1-PRODUCT-AND-ARCHITECTURE-BASELINE.md`, `docs/security/THREAT-MODEL-A1.md`, `docs/reconciliation/A2-TRACEABILITY-AND-EXIT-REGISTER.md`, `docs/security/AEGIS-SECURITY-ENHANCEMENT-REGISTER-A2.md`, and `docs/architecture/AEGIS-A3-ADR-006-CROSS-PLATFORM-TECHNOLOGY.md`.

The architecture correctly distinguishes local enforcement from IROKA intelligence and records Android management limitations. Shared modules make platform capability evidence explicit. The current gap is not absence of architecture documentation; it is inconsistent status/scope across historical records and incomplete traceability from every new standard requirement to a concrete implementation/test.

### 4.2 Vault

**Source evidence:** `core/vault/src/androidMain/kotlin/org/akefadaka/aegis/vault/AndroidKeystoreVault.kt` (blob `683941becdf8ed595db062019ea08f867a28fa44`); `app/src/androidTest/java/org/akefadaka/aegis/AndroidKeystoreVaultTest.kt` (blob `9a02b60a925167b848d85ca57221525dd66d19c3`).

The inspected implementation creates a random 256-bit DEK and 256-bit recovery secret, uses Android Keystore AES-GCM wrapping, HKDF-SHA-256 recovery wrapping, and authenticated purpose-specific AAD. It returns an encoded envelope and recovery code to its caller. It does not itself implement a persistent vault object store or a complete import/export orchestration layer.

The recovery re-wrap function can create a local wrapping alias when invoked on an installation without that alias, but the repository evidence inspected here does not establish a complete two-independent-device transfer test. Same-installation tests are not proof of cross-device acceptance.

The code does not implement a persistent monotonic vault generation counter or biometric-bound key authorization. Its envelope format-version check rejects unsupported versions; that alone is not persistent anti-rollback protection.

### 4.3 Threat inspection

**Source evidence:** `app/src/main/java/org/akefadaka/aegis/LocalFileScanEngine.kt` (blob `8f4b5b6c3610d374d304966fc3f3b88949eb9aed`) and `MalwareSignatureEngine.kt` (blob `d83252bb3952d4bd2eb276f15dc9218112913a47`).

The current scanner is bounded to 25 MiB and computes SHA-256. Its built-in catalog contains only the harmless EICAR test marker. It is deliberately not a full antivirus engine. This is consistent with honest result semantics but does not satisfy the standard's future maintained signed-rule-pack acceptance criteria.

### 4.4 Privacy and platform boundary

**Source evidence:** `app/src/main/AndroidManifest.xml` (blob `a1fb9ec848b8327890ee3a3ad4927510524bd8f1`), `AegisCallScreeningService.kt` (blob `ab6fc3b7db6b30a4790c58a1023f35faa6599c2f`), and `SpamProtectionEngine.kt` (blob `9d3d0a953ed0bb182c02406d541279133055ef30`).

The manifest's declared app permission is currently limited to ACCESS_NETWORK_STATE; the call-screening service is protected by BIND_SCREENING_SERVICE and its implementation uses a local block list. This is a positive least-privilege starting point, not a completed privacy audit or proof that every runtime behavior is privacy-safe.

## 5. CI and instrumentation evidence

### 5.1 Android foundation CI

- Workflow run: [46456871619](https://github.com/akefadaka-git/aegis_one/actions/runs/46456871619)
- Result: **SUCCESS**
- Source SHA: `73985b9eca99700c30b82efae245f8d331809f35`
- Verified steps: checkout, exact-SHA workflow, Java setup, pinned Gitleaks full-history scan, Gradle clean/test/lint/debug APK assembly and SBOM tasks, SBOM validation, evidence preservation.
- This proves the workflow's checks passed on that source SHA. It does not prove physical-device security or completion of every standard requirement.

### 5.2 Keystore instrumentation — attempt 2

- Workflow run: [46456871606](https://github.com/akefadaka-git/aegis_one/actions/runs/46456871606)
- Attempt: 2
- Job: `142038822334`
- Result: **FAILURE BEFORE TEST EXECUTION**
- Source SHA: `73985b9eca99700c30b82efae245f8d331809f35`
- Checkout, exact-SHA verification, and Java setup passed.
- API 35 emulator did not complete boot within the configured timeout. Logs repeatedly polled `sys.boot_completed`, showed SwiftShader ColorBuffer/texture errors, and ended with `Timeout waiting for emulator to boot`.
- The report-preservation step completed but found no test report, APK output, or log artifact to upload.
- The run's artifact listing contains only artifact ID `15400331277` from the earlier attempt. It is not an attempt-2 artifact.
- **Conclusion:** attempt 2 provides no application test result. Classify it as an emulator/CI infrastructure failure, not an application assertion failure.

### 5.3 Prior instrumentation attempt — attempt 1 artifact

- Artifact ID: `15400331277`
- Artifact SHA-256: `56b0c2ea19f3d9ec15b61242fef0a1c25f5cc92b0b97ee45b7377fc679f481e0`
- XML: `TEST-emulator-5554-_app-.xml`
- Result: **17 tests, 15 passed, 2 failed, 0 errors, 0 skipped**.
- All three `AndroidKeystoreCustodyTest` tests and all four `AndroidKeystoreVaultTest` tests passed in this attempt.
- Two `AegisNavigationAndSecurityTest` cases failed while launching `MainActivity` within 45 seconds: `dashboardNavigatesToIndependentSecurityScreensAndBack` and `installedAppReviewCompletesAndLabelsItsEvidenceCorrectly`.
- Both failures occurred in `MonitoringInstrumentation.startActivitySync` from the test helper's `launch()`. This is evidence of a launch/idle timeout in that emulator run; it does not by itself prove a deterministic application defect.
- The attempt-1 XML MUST NOT be attributed to attempt 2.

### 5.4 Instrumentation workflow coverage gap

The current `.github/workflows/android-keystore-custody.yml` push/pull-request path filters include app instrumentation and app source paths but do not include `core/vault/**`. A change to the Android Keystore vault implementation could therefore fail to trigger its dedicated instrumentation workflow automatically. The foundation workflow does include `core/**`, but that does not replace Android Keystore instrumentation. Record this as a workflow coverage defect for a separately authorized A3 correction; no workflow change was made during A2.

## 6. Prioritized gap and risk register

| ID | Priority | Finding | Evidence / impact | Required closure evidence |
|---|---|---|---|---|
| A2S-01 | P0 | Vault persistence and complete cross-device transfer are not implemented/verified | Crypto primitive exists; no persistent store or independent-device acceptance test | Durable encrypted store, atomic import/export, clean second-device test, recovery/re-wrap evidence |
| A2S-02 | P0 | Persistent anti-rollback and biometric-bound key authorization are missing | Current format-version validation is not a monotonic state mechanism; biometric gate is not implemented | Persistent rollback tests and KeyGenParameterSpec authentication-bound physical-device tests |
| A2S-03 | P0 | Production policy signature verifier and trust-root lifecycle are absent | Interfaces and fail-closed policy logic exist; no production verifier/roots | Signed known-answer vectors, key rotation/revocation, replay/expiry/downgrade tests |
| A2S-04 | P1 | Durable protected audit storage is absent | Hash-chain and storage interface exist, but no production atomic protected adapter | Transactional persistence, crash/concurrency/tamper/gap tests |
| A2S-05 | P1 | Maintained malware engine and signed rule-pack updater are absent | Built-in EICAR-only catalog | Approved engine/license, signed-pack verification, provenance, expiry/revocation/rollback and fuzz evidence |
| A2S-06 | P1 | Dedicated Keystore workflow does not trigger on `core/vault/**` changes | Workflow path filter inspection | Workflow trigger test or exact configuration review after authorized correction |
| A2S-07 | P1 | Android instrumentation is not reliably verified | Attempt 1: 15/17 with two launch timeouts; attempt 2: emulator boot timeout, no tests | Successful repeat on exact SHA with XML and emulator logs; classify any reproduced app failures separately |
| A2S-08 | P1 | Physical-device Keystore and platform evidence incomplete | No verified hardware-backed/StrongBox/biometric/boot-integrity evidence | Test matrix on declared physical devices; report actual security levels and unsupported states |
| A2S-09 | P1 | Dependency license/vulnerability assurance incomplete | SBOM and secret scanning exist; comprehensive license/vulnerability disposition not established by inspected workflow | Complete validated SBOM, license and vulnerability reports, remediation record |
| A2S-10 | P2 | Product scope/status records have drifted | README says A3.0–A3.5 only; later A3.06/A3.07/A3.08/A3.26 records exist; A1 contains conditional broader modes | Reconciled status index and traceability to explicit Owner authorizations |
| A2S-11 | P2 | Privacy and communication feature assurance is incomplete | Low permission footprint and local call list exist; no complete data-flow or representative false-positive corpus | Permission/data inventory, retention review, adversarial and usability tests |
| A2S-12 | P2 | Cross-platform product shells and native security adapters are not complete | Shared KMP modules and portability workflow exist; Android is the current product shell | Platform-specific architecture, security adapter and acceptance matrices before declaring platform support |

P0 means the affected security feature cannot be accepted as production-ready until closed. P1 is required for the v1 security/release baseline. P2 is a staged enhancement or governance consistency item.

## 7. Domain completion estimate under AEGIS-STD-001

These are provisional evidence-based planning estimates, not release certification. They reflect partial implementation and remaining acceptance criteria.

| Domain | Weight | Current estimate | Weighted contribution |
|---|---:|---:|---:|
| Architecture and threat model | 10% | 70% | 7.00 |
| Authentication and access control | 10% | 35% | 3.50 |
| Personal vault | 20% | 45% | 9.00 |
| Threat inspection | 15% | 35% | 5.25 |
| Device posture | 10% | 40% | 4.00 |
| Privacy and communication safety | 10% | 40% | 4.00 |
| Evidence and audit | 10% | 40% | 4.00 |
| Supply-chain security | 5% | 60% | 3.00 |
| Verification and release assurance | 10% | 40% | 4.00 |
| **Overall** | **100%** |  | **43.75%** |

Calculation: sum of (domain weight × domain completion). These estimates must be replaced by requirement-level scoring as the traceability register is populated. A domain cannot be marked verified while a mandatory acceptance criterion remains untested or failed.

### Yesterday versus today

The 2026-11-30 report's headline 35% was a provisional, unweighted overall estimate and is **not directly comparable** to the new weighted standard. Its domain estimates, when recalculated using the new weights, produce a corrected 2026-11-30 baseline of **42.50%**. The 2026-12-01 evidence reconciliation produces **43.75%**.

The apparent +1.25 percentage-point change is primarily a more evidence-informed assessment of existing code and documents, not 1.25% of new application implementation. No application source was changed during this assessment.

| Measure | 30 Nov corrected baseline | 1 Dec assessment | Change |
|---|---:|---:|---:|
| Overall weighted estimate | 42.50% | 43.75% | +1.25 pp (assessment refinement) |
| Foundation CI on candidate SHA | Passed | Passed | No change |
| Keystore instrumentation attempt 2 | Not yet terminal | Failed before tests: emulator boot timeout | New terminal evidence |
| App implementation changes in this task | — | 0 | Read-only |
| Main branch | `570b6fe5...` | `570b6fe5...` | Unchanged |

## 8. A2 disposition and implementation boundaries

The supplemental A2 read-only reconciliation is complete for the inspected baseline SHA. Its result is **PARTIAL CONFORMANCE**, with P0/P1/P2 findings above.

The historical 2026-11-25 A2 closure remains intact under its original scope. This supplemental review does not grant or revoke A3 authorization. Existing approved A3 workstreams remain governed by their specific Owner approvals. No new implementation scope is authorized by this report.

A2 made no application source, test, build, permission, or workflow modifications. The standard and this reconciliation are governance documentation only.

## 9. Immediate next actions

1. Make AEGIS-STD-001 and this A2 assessment the discoverable governing records in the repository README.
2. Maintain a requirement-level traceability register with stable requirement IDs and exact evidence.
3. Resolve the dedicated Keystore workflow path-filter gap under the appropriate authorized implementation workstream.
4. Rerun Keystore instrumentation in a reliable emulator environment; attempt 2 is not an application test result.
5. Prioritize vault persistence, cross-device transfer, rollback, and biometric key authorization before claiming the vault is complete.
6. Keep production, merge, release, and deployment gates separate.

**A2 assessment conclusion:** read-only review complete; partial conformance; implementation and release readiness not established.

---
**End of AEGIS-A2-STD-REC-001 v1.0.0**
