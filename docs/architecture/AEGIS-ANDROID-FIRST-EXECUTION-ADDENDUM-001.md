# AEGIS ONE — Android-Only Product Delivery Addendum

**Document ID:** AEGIS-ANDROID-FIRST-001  
**Version:** 1.0  
**Status:** OWNER-DIRECTED DELIVERY SCOPE — ANDROID FIRST  
**Applies to:** AEGIS ONE product planning, implementation, verification, and release sequencing  
**Controlling baseline:** AEGIS-A1-BASE-001 v1.0 and AEGIS-STD-001 v1.0.0

## 1. Decision and scope

The first complete AEGIS ONE product edition is **Android only**. Android is the sole end-user platform in the first product delivery and release cycle. No Windows, macOS, Linux, iOS, browser, or other end-user edition is part of the Android release scope.

This addendum refines delivery sequencing. It does not replace the frozen A1 product identity, Android platform boundary, security standard, or historical A2 records. The Android application remains a native Kotlin application using documented Android SDK and supported Android Enterprise APIs only where separately authorized.

Other platforms may be assessed and developed only after the Android edition has passed its A4 security/release assurance gates and the Owner separately authorizes the next platform workstream. Android A5 release authorization remains separate.

## 2. Android product objective

Deliver a premium, local-first Android security platform that combines device posture, malware/file inspection, application-risk review, protected personal data, privacy controls, incident evidence, and explainable risk decisions in one coherent application.

The product must be advanced through engineering depth, trustworthy enforcement, clear evidence, usable incident response, and privacy—not through unsupported claims of universal protection. No claim may state that AEGIS defeats every attack, detects all malware, makes a compromised operating system safe, or exceeds every existing security product.

## 3. Product modes and platform truth

### 3.1 Consumer mode — first release

The default edition operates as an ordinary Android application. It may use public Android APIs, app-private storage, user-selected file access, runtime permissions only when required, Android Keystore, BiometricPrompt, PackageManager-visible application metadata, and user-mediated system settings/roles.

Consumer mode MUST NOT imply Device Owner, Profile Owner, OEM/Knox, root, bootloader, accessibility, unrestricted package visibility, system-wide firewall, anti-uninstall, remote wipe, or arbitrary third-party app-lock powers.

### 3.2 Managed Android mode — later, separately gated

Device Owner / fully managed capabilities are a distinct optional enterprise workstream. They require eligible provisioning, a separate threat and authority model, user/administrator notices, tenant isolation, legal/privacy review, and dedicated acceptance tests. They are not part of the consumer release unless separately approved.

### 3.3 IROKA boundary

IROKA may provide authenticated threat intelligence, policy analysis, and signed command proposals under a separately approved contract. Local deterministic authorization remains the enforcement boundary. AI output, model confidence, or a remote message is never authorization by itself. Core consumer protections must continue when IROKA is unavailable.

## 4. Android feature portfolio and acceptance boundaries

| Domain | Android delivery objective | Required acceptance / limitation |
|---|---|---|
| Security command center | Clear posture, findings, protection state, recent incidents, and next actions | Every signal has source, timestamp/freshness, confidence, and VERIFIED / OWNER-REPORTED / UNKNOWN / UNSUPPORTED semantics |
| Device integrity | Observe secure-lock, encryption, patch, debugging/developer settings, verified-boot and attestation signals where actually available | Never infer boot integrity, root, hardware backing, StrongBox, Knox, or attestation validity from device model or an unavailable API |
| Threat inspection | Bounded local file scanning, SHA-256, APK metadata inspection, YARA-X ARM64 engine, and signed rule-pack admission/update pipeline | Safe resource limits, parser fuzzing, EICAR plus benign/malicious test corpus, signed trust-root lifecycle, expiry/revocation/rollback tests; no “virus-free” claim from no match |
| App-risk intelligence | Review app metadata and permissions exposed by Android; identify risky combinations and user-review actions | Respect package-visibility restrictions; no claim to inspect every installed app or observe arbitrary app runtime behavior without a valid platform role |
| Personal vault | Persistent encrypted vault, biometric/device-credential step-up, protected key lifecycle, export/import and user-controlled recovery | Android Keystore hardware security level detected, not assumed; authenticated encryption; atomic storage; rollback/tamper and clean second-device recovery tests |
| Privacy protection | Permission explanations, sensitive-data exposure checks, safe notification/clipboard/task-preview handling within app scope | No hidden collection; no broad permissions without approved rationale and explicit user consent |
| Network protection | Phishing/domain risk checks and optional user-authorized VPN-based protection when separately designed | No system-wide network interception claim in consumer mode without Android VPN consent and a verified implementation; fail-safe and privacy review required |
| Communication safety | Optional Android call-screening role and local spam controls | User selects role; only documented CallScreeningService scope; false-positive/negative corpus and abuse tests |
| Incident response | Explain finding, preserve minimized evidence, guide remediation, and record tamper-evident local events | Durable protected audit storage, no secrets/plaintext in logs, explicit user confirmation for consequential actions |
| Anti-theft and recovery | User-visible recovery guidance and managed-mode options where permitted | No consumer anti-uninstall, silent location tracking, remote lock, or remote wipe claim without separately approved platform authority |
| Intelligence | Local deterministic rules first; optional on-device model for prioritization/explanation; optional IROKA enrichment | Model output is advisory, bounded, explainable, privacy-preserving, and cannot execute protected actions |

## 5. Architecture rules

1. The Android app shell and Android platform adapters are the only product runtime targets in this delivery.
2. Kotlin remains the application implementation language. JNI/native code is restricted to reviewed, bounded components such as the YARA-X engine.
3. Shared Kotlin modules may remain only where they directly support Android security/domain logic or are needed to preserve portable core contracts. Their existence does not constitute another platform product commitment.
4. No non-Android application shell, platform-specific release pipeline, store listing, or distribution artifact is in scope before Android A5.
5. The Android app must use least privilege, deny-by-default authorization, explicit user consent, scoped capabilities, safe failure, and documented recovery.
6. Security-critical decisions must be deterministic and testable. AI may assist analysis but cannot grant trust, permission, key access, or authority.
7. All security claims must be traceable to implementation, exact-SHA tests, device evidence, and known limitations.

## 6. Delivery sequence

### A1 — Product and architecture freeze
The existing frozen A1 baseline remains controlling. This addendum records the Android-only delivery order and Android release boundary.

### A2 — Read-only reconciliation
Keep requirement-to-code-to-test traceability current. Reconcile every capability against Android APIs, permission needs, app visibility restrictions, hardware support, consumer/managed modes, and physical-device evidence. Do not create new platform products during A2.

### A3 — Android implementation, priority order

- **P0: Android build and trust foundation.** Reproducible Android build; manifest/exported-component review; dependency/SBOM and provenance; secure configuration; runtime capability manifest; robust test execution on supported Android runtime.
- **P0: Local protection core.** Device posture with honest UNKNOWN states; bounded file/APK inspection; YARA-X engine lifecycle; signed rule-pack trust, expiry, revocation and anti-rollback; negative and adversarial tests.
- **P0: Vault completion.** Persistent encrypted storage, atomic writes, key separation, biometric-bound operations where supported, recovery, import/export, rollback protection and clean-install/device-transfer tests.
- **P1: App and privacy protection.** Package visibility design, permission-risk review, phishing/domain checks, user-authorized call screening, notification/task-preview protections, and privacy/data-retention review.
- **P1: Incident and audit assurance.** Durable tamper-evident audit records, evidence minimization, user-facing remediation, resilience to reboot/process death/storage exhaustion, and offline behavior.
- **P1: Intelligent risk layer.** Explainable scoring and correlation over verified local signals; optional on-device inference only after model provenance, resource use, privacy and adversarial evaluation are approved.
- **P2: Managed Android capabilities.** Device Owner, work profile, enterprise policy, and remote management only after their own design and authorization gates.

Each feature remains independently gated by its threat model, data/permission inventory, design, positive and negative tests, and explicit scope approval where required.

### A4 — Android acceptance and security assurance
Run all applicable tests on one exact candidate SHA. Required evidence includes JVM/unit tests, Android instrumentation, native ABI tests, YARA-X corpus and fuzz tests, vault crypto and persistence tests, privacy/permission checks, dependency/license/vulnerability review, SBOM and provenance, supported Android emulator matrix, and physical-device verification. Independent qualified security review is required before A5.

An emulator infrastructure failure is not an application pass or failure; it is a blocked verification result until the environment is repaired. A build-only pass cannot close runtime acceptance.

### A5 — Android release decision
Produce a release candidate only after all in-scope acceptance criteria pass, Critical findings are resolved, High findings are resolved or explicitly accepted with compensating controls, signing provenance is verified, user-facing claims are accurate, and the Owner separately authorizes release. No merge, store publication, handset installation, enrollment, or deployment is granted by this addendum.

### After Android A5
Only after Android release assurance and a separate Owner decision may the project assess the next platform. Each platform requires its own architecture, threat model, native security adapters, permissions/consent model, compatibility matrix, test evidence, and release gate. Android controls must never be assumed to transfer unchanged.

## 7. Current known implementation gaps

At the point this addendum is introduced, repository evidence indicates that the Android product is a substantial prototype/foundation, not a completed security product. Known incomplete areas include persistent vault storage and verified independent-device transfer, biometric-bound key use, durable rollback protection, production malware publisher trust and signed update lifecycle, maintained malware definitions and adversarial corpus, durable protected audit persistence, complete privacy/data-flow assurance, physical-device security evidence, and reliable Android instrumentation execution.

The current Android emulator CI failure is a verification blocker. It must be resolved without removing the ARM64 runtime test or weakening acceptance.

## 8. Release gate

**Android product release readiness: NOT READY until A4 is complete.** This document is a delivery-scope and sequencing directive, not a security certification, feature implementation report, release approval, or claim that the listed capabilities already exist.
