# AEGIS ONE — A2 Consolidated Cross-Platform and VPN Reconciliation

**Record ID:** AEGIS-A2-CONSOLIDATED-001  
**Version:** 1.0  
**Date:** 2026-12-03  
**Status:** CONSOLIDATED DESIGN BASELINE — OWNER DISPOSITION REQUIRED; A2 REVISION NOT YET CLOSED  
**Repository:** `akefadaka-git/aegis_one`  
**Planning branch:** `docs/a2-cross-platform-product-revision`  
**Baseline commit:** `04b7e73edaa222bb4030e3a11bc4e867eaf832c7`  
**Main baseline:** `570b6fe5abfcf0d7b369af63e211ab937bfe4024`  
**Android implementation branch observed:** `docs/a1-baseline-a2-reconciliation` at `66ee38075c15b1015fa2530901f6d914501e7873`

## 1. Purpose and precedence

This record consolidates the cross-platform product amendment (AEGIS-A1-AMD-001 / AEGIS-A2-AMD-002), the VPN requirements amendment (AEGIS-A2-AMD-003), the VPN engineering contracts (AEGIS-A2-VPN-ENG-001), the risk-based assurance amendment (AEGIS-A2-ADD-001), the current repository tree, and the existing A3 roadmap.

It does not rewrite the historical A1/A2 approvals. The 2026-11-25 A2 closure remains valid for its original documentation scope. The later cross-platform and VPN amendments expanded the governed scope and reopened A2 for that revision. This record is the consolidated design baseline for that expanded scope.

**Precedence:** A1 frozen baseline and approved Owner decisions OD-01–OD-06 remain binding. A1-AMD-001, A2-AMD-002 and A2-AMD-003 supplement that baseline. A2-ADD-001 controls assurance-stage timing where older documents conflict. This record reconciles the current scope; it does not silently approve unresolved Owner decisions.

## 2. Exact repository baseline and source reconciliation

The planning branch ref was read from GitHub at the start of this reconciliation and resolved to:

- Planning branch HEAD: `04b7e73edaa222bb4030e3a11bc4e867eaf832c7`
- Commit date/message: 2026-11-29, `docs(security): freeze IROKA integrated security architecture`
- Parent: `f8756f921ec253b0f2fc18a34aed33ba3e2aeac8`
- Main HEAD: `570b6fe5abfcf0d7b369af63e211ab937bfe4024`
- Android implementation/test branch HEAD observed: `66ee38075c15b1015fa2530901f6d914501e7873`

The planning branch tree at the baseline SHA contains the Android application shell, Kotlin Gradle build, Android CI workflow, four existing core modules (audit, offline-policy, policy and security-state), and an Android capability adapter. It contains unit-test sources for the current core modules. It does **not** contain native iOS/iPadOS, Windows, macOS or Linux application clients or their platform adapters. It does not contain a VPN tunnel implementation, WireGuard engine, gateway, live control-plane integration, production signing service or production keys.

The current repository is therefore an Android foundation plus cross-platform architecture and VPN specifications. It must not be represented as a finished five-platform product. The A3.0/A3.00 read-only inventory remains the required implementation-branch reconciliation before source work.

No source code, build file, dependency, workflow, device, production service, main-branch ref or deployment target was changed by this A2 reconciliation.

## 3. Frozen product and authority baseline

AEGIS ONE is one product with two top-level modes:
- **Personal:** primary mode, controlled by the individual device owner.
- **Enterprise:** secondary mode, enabled only through explicit platform-valid organizational enrollment or authorization.

Family is a transparent, age-appropriate, least-privilege policy relationship inside Personal, not a third top-level product mode and never an Enterprise administrator role.

The initial platform scope is Android, iOS/iPadOS, Windows, macOS and Linux. Cross-platform scope does not imply equal features or authority on every OS. Every capability must expose platform, OS/API version, prerequisite permissions/entitlements/enrollment, evidence source, freshness and one of the approved capability states: VERIFIED, OWNER_REPORTED, UNKNOWN, UNSUPPORTED, DEGRADED, REQUIRES_PERMISSION or REQUIRES_ENROLLMENT.

AEGIS local deterministic policy and the operating system remain the enforcement boundary. IROKA and AI may analyze and recommend; they cannot grant themselves authority, approve protected actions, bypass local DENY, or override OS controls. Personal, Family and Enterprise identities, data, keys, policies, routes and audit visibility remain separated.

## 4. Cross-platform architecture decision record

### A2-ADR-CP-001 — Contract-first architecture with native enforcement adapters

**Decision:** Adopt common versioned domain/security contracts and conformance vectors, with native platform clients/adapters responsible for OS-specific capabilities and enforcement. Retain the existing native Kotlin Android path. Do not require one shared runtime, UI toolkit, language or codebase across all platforms.

**Rationale:**
1. The platforms expose materially different security, networking, management and enrollment authorities.
2. Native adapters are required for OS-specific VPN, firewall, key storage, management, notification and lifecycle APIs.
3. The current repository already contains an Android Kotlin foundation; replacing it before comparative evidence would create unnecessary migration risk.
4. Shared semantics and deterministic conformance vectors can provide consistent security decisions without forcing privileged OS operations through a portable abstraction.
5. No non-Android client or cross-platform build evidence exists in the current repository baseline.

**Technology disposition:** Kotlin Multiplatform, Rust and platform-native implementations remain candidates for narrowly scoped shared domain logic. No language/runtime selection is made by this A2 architecture decision. The comparative prototype and final technology ADR are an A3.06 gate, not permission to rewrite the Android client. A prototype must compare security reviewability, FFI/API boundaries, native integration, testability, supported toolchains, reproducibility, dependency/SBOM burden, maintainability and no-cost CI feasibility.

**Consequences:** Common contracts, schema versions, error semantics and test vectors are mandatory. Privileged platform operations remain native. A platform adapter may report a capability as unsupported without breaking the common contract. Feature parity is not a release criterion where the OS does not expose equivalent authority.

## 5. Platform capability and authority matrix

| Platform | Personal-mode boundary | Enterprise-mode boundary | Security/network integration | A2 disposition |
|---|---|---|---|---|
| Android | Native Kotlin application; app sandbox; Android Keystore; user-consented VPN and supported public APIs | Android Enterprise work profile or fully managed provisioning; Device Owner only after valid provisioning | VpnService; DevicePolicyManager; KeyMint/StrongBox/attestation only when runtime evidence proves support | Existing Android foundation; actual handset/hardware state remains UNKNOWN |
| iOS/iPadOS | Native Apple client; app sandbox and Keychain; supported Network Extension features | Apple MDM and managed/supervised capabilities where the exact feature permits | NetworkExtension; VPN and content/DNS capabilities are entitlement- and OS-dependent | Native client and entitlement feasibility remain to be established |
| Windows | Native user-mode client and supported Windows security interfaces | Windows MDM enrollment and supported Configuration Service Providers; authorized service boundary | Windows Filtering Platform for network filtering; kernel callout drivers are a separate high-privilege engineering gate | Native client/service and privilege model remain to be established |
| macOS | Native client; Keychain and documented system APIs | Apple MDM and approved management configuration | NetworkExtension and Endpoint Security only with the required entitlements/system-extension approvals | Must not assume iOS/macOS feature equivalence; validate separately |
| Linux | Distribution-supported client/agent; app-scoped functions and explicit local privilege | Explicitly installed and authorized management agent; distribution-specific policy and lifecycle | Kernel/userspace networking, WireGuard and firewall interfaces such as nftables where supported | No universal cross-distribution MDM contract; supported distributions must be named before feature acceptance |

**Non-negotiable:** An ordinary app installation is not device-owner, supervised, MDM-managed, root or kernel authority. Work profile is not equivalent to fully managed Device Owner. Windows WFP callout drivers and macOS system extensions are not assumed or enabled merely because the OS exposes an API. Linux root access is not assumed. Unsupported, unavailable or unverified controls must fail closed and remain visibly unsupported.

### Platform source references

These are primary platform references for the architecture boundary, not evidence that AEGIS has obtained entitlements, enrollment or implementation:
- Android Management API provisioning: https://developers.google.com/android/management/provision-device
- Apple Network Extension framework: https://developer.apple.com/documentation/networkextension
- Apple Network Extension entitlement: https://developer.apple.com/documentation/bundleresources/entitlements/com.apple.developer.networking.networkextension
- Microsoft Windows Filtering Platform: https://learn.microsoft.com/en-us/windows/win32/fwp/windows-filtering-platform-architecture-overview
- Microsoft Windows MDM overview: https://learn.microsoft.com/en-us/windows/client-management/mdm-overview
- WireGuard platform installation/support references: https://www.wireguard.com/install/
- Kotlin Multiplatform platform overview and stability: https://kotlinlang.org/docs/multiplatform/supported-platforms.html

## 6. Identity, enrollment and authority contract

The cross-platform identity model retains:
- authenticated account principal;
- random installation-scoped identity (not IMEI, serial, MAC or advertising ID);
- device record scoped to account/tenant and installation;
- locally generated asymmetric device key, non-exportable where supported;
- optional attestation evidence validated by a trusted backend verifier;
- separate platform management-enrollment state.

Registration uses a fresh server challenge, nonce, key binding, optional platform attestation, server-side validation and a restricted pending-verification state until required checks pass. Revocation is monotonic. Reinstallation creates a new installation identity and key; it does not resurrect revoked grants. A hardware identifier is not a user identity.

Enterprise management requires a platform-valid enrollment/authorization path. The capability manifest must distinguish corporate-owned fully managed, work-profile/container and BYOD states. Enterprise administrators are tenant-scoped and cannot gain personal vault access. Family guardians do not gain enterprise authority or private-content access.

**Open service ownership:** identity provider, backend operator, attestation verifier, trust-root custodian and revocation source have not been established by repository evidence. No live integration or production trust root is authorized.

## 7. Cryptographic and vault boundary

OD-01 remains binding: a user-controlled high-entropy recovery secret, no provider/operator recovery, and clear disclosure of permanent-loss risk. OD-02 remains binding: enterprise vault escrow disabled in v1; Personal vault and Enterprise data/key domains remain separate.

The logical design uses platform-protected wrapping keys where supported, separate vault/data keys, authenticated encryption, authenticated context, versioned ciphertext, explicit backup/restore and revocation. Exact algorithm, KDF, parameters, nonce strategy, mnemonic standard/library, backup semantics and platform-specific key-portability behavior are **not selected** by this record. No custom cryptography is permitted.

Cross-platform portability must not export or clone a non-exportable hardware-bound private key. Recovery is a separately authorized key-wrapping path under OD-01, not a transfer of the old device key. Enterprise enrollment cannot silently rewrap, escrow or decrypt a Personal vault. The cryptographic engine remains a feature-specific A3 design gate followed by A4 independent assessment.

## 8. Offline policy, audit and IROKA boundary

OD-05 remains binding:
- P0/P1 local protections: signed, scoped policy, maximum seven days offline.
- P2: maximum 24 hours offline.
- P3 remote actions: denied offline unless a separately approved offline protocol explicitly permits them.
- P4: disabled by default.

Offline snapshots require issuer/key identity, scope, policy version, issue/expiry, risk limits and signature. Rollback, uncertain time, expired policy, stale revocation or unverifiable signature must not extend authority. Audit events are minimized, sequenced and tamper-evident within documented limits; local hash chaining is not described as absolute immutability against a fully compromised OS.

IROKA artifacts must be canonical, versioned, signed, audience/device/tenant-bound, scoped, time-limited, replay-protected and tied to an approval reference. AEGIS validates issuer/key status, signature, audience, scope, expiry, replay, capability, policy, consent and OS permission locally before invoking a typed native adapter. No arbitrary shell, code loading, unrestricted Intent or arbitrary path is accepted. P3 requires human authorization and local revalidation; P4 remains disabled by default.

The current IROKA integration architecture is a design boundary only. A task record, model output, workflow event or transport-authenticated message is not an execution grant. Signing algorithm, canonical encoding, issuer hierarchy, root ceremony, transport authentication, secure time, rotation/revocation and receipt endpoints remain implementation gates. No live IROKA device-command service or production signing keys are claimed.

## 9. VPN architecture and controls

Owner decisions already recorded:
- one integrated AEGIS ONE product with Personal VPN and Enterprise VPN;
- hybrid gateway classes: AEGIS-operated, approved partner-operated and customer-operated;
- WireGuard first, using maintained upstream/platform implementations;
- separate Personal, Family and Enterprise credentials, policies, routes, audit visibility and gateway eligibility;
- endpoint-generated unique private keys; private keys never sent to the control plane;
- no paid gateway/provider/server/subscription/top-up or production capacity commitment without separate approval.

The existing AEGIS-A2-VPN-ENG-001 contract defines authority context, VPN profile, gateway descriptor, tunnel state, typed errors, control-plane logical operations, peer/key lifecycle, gateway registry, route/DNS/failure semantics, privacy boundaries and native adapter responsibilities.

The following remain explicit gates before the affected implementation or live operation:
1. exact maintained WireGuard engine/library per OS, including license, provenance, vulnerability history and reproducible build review;
2. authenticated gateway registry, operator/region/jurisdiction trust evidence, provider onboarding and revocation;
3. API authentication, registration, peer provisioning, expiry, rotation, revocation, cleanup and idempotency;
4. per-platform key storage, tunnel lifecycle and entitlement/permission/enrollment validation;
5. Personal full/split tunnel versus Enterprise private routes and BYOD/corporate-owned policy;
6. DNS, IPv4/IPv6, MTU, captive portal, roaming, sleep/resume and tunnel-failure semantics;
7. user-consented kill switch/always-on support and tested recovery; unsupported behavior must not be advertised;
8. gateway operational security, abuse handling, incident response, privacy disclosure, retention and cost model;
9. VPN-TH-01 through VPN-TH-12 negative-test and conformance evidence;
10. separately approved cost and production gateway capacity.

No tunnel, packet/leak test, gateway, provider assessment, production peer, key or live service is claimed.

## 10. Threat and acceptance traceability

The existing FT-01 through FT-12 matrix remains valid for the original first A3 tranche at design level only. The cross-platform threat set in A2-AMD-002 and VPN-TH-01 through VPN-TH-12 are additional feature/platform-specific design obligations. Their tests remain NOT RUN until the relevant A3 implementation exists.

Every security-sensitive test must assert both the expected denial and the absence of side effects. Required test families include:
- false VERIFIED/enforced status for UNKNOWN/UNSUPPORTED capability;
- Personal/Family/Enterprise and cross-tenant isolation;
- invalid identity, stale membership, revoked device and attestation failure;
- malformed, wrong-scope, wrong-audience, replayed, expired and wrongly signed IROKA artifacts;
- policy expiry, clock rollback, offline stale revocation and audit persistence failure;
- vault ciphertext tamper, nonce uniqueness, key invalidation, recovery abuse and backup/restore;
- platform enrollment confusion and unsupported privileged action;
- VPN peer substitution, key leakage, route crossover, DNS/IPv4/IPv6 leakage, tunnel failure, revocation and safe recovery.

Status labels are evidence-based: PASS, VERIFIED-CLOSED, PARTIAL, MISSING, UNRESOLVED, UNKNOWN and NOT RUN. Planned tests are not reported as executed.

## 11. Reconciled A3 roadmap

The existing consolidated A3 plan already includes cross-platform and VPN workstreams A3.00–A3.24. This A2 record confirms the dependency order; it does not authorize implementation.

| Tranche | Workstreams | Entry/exit boundary |
|---|---|---|
| A3.00 baseline | Read-only current implementation-branch inventory, exact SHA, module/build/CI/dependency/test baseline | Must reconcile and preserve existing Android work before source edits |
| A3.01–A3.05 foundation | Common contracts, mode/identity, deterministic local policy, offline policy, audit | Synthetic data; deny-by-default and no-side-effect tests |
| A3.06 technology ADR | KMP/Rust/native comparison and small non-production prototypes | No rewrite; record supported toolchains, security boundaries, licenses and build reproducibility |
| A3.07–A3.10 conditional scaffolding | Vault interfaces, Android Direct Boot boundary, family/enterprise models, command parser | No real secrets, crypto engine, live dispatch, destructive actions or real-user data |
| A3.11–A3.16 VPN foundation | VPN contracts, per-OS engine ADR, Android adapter, synthetic control plane/local gateway, network safety | No paid/production gateway; packet/leak evidence required before protection claims |
| A3.17–A3.22 product/platform rollout | Personal/Enterprise VPN workflows; Apple, Windows, macOS and Linux adapters; hybrid gateway operations | Each OS has separate entitlement, privilege, lifecycle, routing and recovery acceptance |
| A3.23–A3.24 integration/hardening | IROKA advisory integration, cross-domain regression, release-candidate evidence | Frozen exact SHA and A4 handoff; no A4 review folded into A3 |

The A3 plan must remain subordinate to A1/OD-01–OD-06 and this consolidated A2 baseline. The implementation branch remains the existing branch designated by the Owner; no new branch is created. A3.00 read-only reconciliation is the first activity after separate A3 transition authorization.

## 12. Remaining gates and correct stage ownership

| Item | Current disposition | Required stage |
|---|---|---|
| Cross-platform product/mode/authority architecture | Documented and reconciled | A2 Owner disposition |
| Contract-first/native-adapter architecture | Recommended A2 architecture decision recorded here; implementation language remains open | A2 Owner disposition; A3.06 prototype |
| Exact API/entitlement/enrollment matrix by supported OS version | High-level platform boundaries documented; exact versions and feature-by-feature validation not complete | A3 platform workstreams before each capability is claimed |
| Android reference-device Knox/StrongBox/KeyMint/Verified Boot/management state | UNKNOWN unless read-only handset evidence or trusted attestation is supplied | Before affected Android-specific acceptance; not a blocker for platform-neutral design |
| IROKA/backend owner, issuer key custody, trust-root ceremony and verifier | OPEN; no operational owner or production trust service evidenced | Before live integration |
| VPN engine/library per OS | OPEN; no library selected or added | A3.06/A3.12 before adapter integration |
| VPN gateway provider, region, operations, retention, incident and cost model | OPEN; no production capacity authorized | Before live gateway operations |
| Family/Enterprise legal and privacy review | OPEN; jurisdiction and real-user activation not approved | Before real-user/tenant activation |
| Cryptographic algorithm/library and full vault protocol | OPEN; OD-01/OD-02 authority rules remain binding | Feature-specific design before crypto implementation; A4 assessment before release |
| Implementation tests, packet captures, platform conformance and SBOM | NOT RUN / not applicable to current documentation-only stage | A3 and A4 at their defined gates |
| Independent implementation security assessment | NOT PERFORMED; correctly placed at A4/pre-release | A4 against frozen exact-SHA candidate |
| Merge, release, deployment, production keys/services, handset enrollment | NOT AUTHORIZED | Separate Owner approvals; A5 only after gates |

The A2 scope is not held open by requiring A4 independent implementation review, production endpoints, production keys, a paid gateway, or full handset attestation before platform-neutral foundations. Those are later feature, live-service or release gates. Conversely, the existence of documentation does not satisfy those later gates.

## 13. Stage status and authorization

- A1 v1.0 / PMSS v1.2: VERIFIED-CLOSED / FROZEN.
- A1-AMD-001: Owner cross-platform product direction recorded.
- Original A2 closure (2026-11-25): preserved as historical closure for its original scope.
- Expanded cross-platform/VPN A2 revision: consolidated design baseline prepared; Owner disposition still required.
- A3 plan: consolidated in repository; not implementation authorization.
- A3 implementation: NOT AUTHORIZED / NOT STARTED by this record.
- A4: NOT STARTED.
- A5: NOT AUTHORIZED.
- Production readiness: NOT ESTABLISHED.

**A2 closure recommendation:** Accept this consolidated architecture baseline and its explicit stage deferrals as the controlling A2 revision. Close only the design/reconciliation scope represented here. Keep platform/library feasibility, live service ownership, jurisdictional review, physical-device evidence and feature-specific cryptographic decisions as the explicit downstream gates in Section 12. This recommendation is not itself Owner approval.

**Immediate next gate:** Owner disposition of AEGIS-A2-CONSOLIDATED-001. After that, a separate A3 transition is required before A3.00 read-only reconciliation and any source implementation.

---

**End of consolidated A2 cross-platform and VPN reconciliation.**


## 14. Controlled implementation-branch reconciliation — 2026-12-03

This addendum corrects and supersedes any implication in Sections 2, 4, 11 or 12 that the Android implementation branch contains only the earlier four-module foundation, or that the shared-core technology decision remains wholly open. The planning branch and implementation branch are separate repository refs and must not be conflated.

### 14.1 Exact implementation baseline

The existing implementation branch `docs/a1-baseline-a2-reconciliation` was resolved directly from the Git ref and its tree fetched at:

- Implementation branch HEAD: `66ee38075c15b1015fa2530901f6d914501e7873`
- Main HEAD independently rechecked: `570b6fe5abfcf0d7b369af63e211ab937bfe4024`
- Planning/reconciliation branch before this addendum: `dd24353fa82980ea2a459d6e0a946070f0412f89`

The implementation branch tree includes the Android application and platform adapter, Kotlin Multiplatform shared-core modules, common tests, Android instrumentation tests, a Windows DPAPI CurrentUser test harness, cross-platform CI workflows, SBOM validation tooling, A3 implementation/verification records, and the local Android protection MVP source and tests. The tree includes KMP target configuration and CI coverage for Android, iOS, Windows JVM, macOS JVM and Ubuntu JVM. This is materially beyond the earlier planning-branch-only inventory.

It still does **not** establish five complete native product clients or equivalent OS enforcement. KMP compilation/test targets are not native iOS/iPadOS, Windows, macOS and Linux product shells. The Windows DPAPI harness is a test-only adapter outside the production Kotlin vault module. The Android local-protection MVP is not a full antivirus, Device Owner agent, VPN, remote anti-theft service or enterprise-management product.

### 14.2 Corrected technology decision and exact evidence

The implementation log records that A3.06 selected **Kotlin Multiplatform incrementally for shared pure domain logic**, while platform-native security adapters remain authoritative for capability discovery, key custody, local authentication, trusted time, protected storage, VPN and OS enforcement. The recorded client direction is Android Kotlin/Jetpack Compose, iOS/iPadOS Swift/SwiftUI, and Windows/macOS/Linux Kotlin/JVM with Compose Multiplatform Desktop, with native helpers only where required.

This supersedes the earlier statement in Section 4 that the implementation language decision remains entirely open. The A3.06 decision is accepted; it does not imply completed clients or platform adapters.

The A3.07 bounded portability proof is recorded at exact implementation SHA `b6346906ea453ef1d75410e40893845d5c9d9913`, with shared-core portability run `46152135064` reported SUCCESS across Android, iOS, Windows JVM, macOS JVM and Ubuntu JVM, and Android foundation run `46152134992` reported SUCCESS. The common proof covers selected policy, identity/scope, offline and audit semantics only. It is not physical-device custody or full native-app evidence.

The A3.08 vault scaffold is recorded at exact SHA `2f5da6691a5a798168774e37eb1906f858c5b6b6`. Shared-core portability run `46168750737` and Android foundation run `46168750745` are recorded SUCCESS. The scaffold is explicitly capability-only: no cryptographic operations, production key custody, vault persistence, backup/recovery flow or real user vault is implemented. The Android evidence artifact recorded for run `46168750745` is artifact `15273151015`, SHA-256 `4e4ee081dba95e0d298b4bd0f63e70b32782d60aa28cfc16523117275da95f2d`.

These run outcomes are source-recorded historical evidence. This addendum did not rerun those workflows or independently redownload their artifacts.

### 14.3 Additional platform and feature evidence

The implementation tree contains:
- Android Keystore instrumentation tests using ephemeral test aliases and synthetic in-memory data; CI emulator evidence must not be represented as the Owner's physical Galaxy A16 hardware assurance.
- Windows DPAPI CurrentUser self-test and a separate-user isolation procedure; the latter requires a second existing local test account and is not run by the hosted CI self-test.
- A platform-custody procedure that explicitly records Android physical-device and Windows environment evidence as pending, and iOS/macOS/Linux physical platform evidence as not verified.
- A3.26 local Android protection MVP scope and source for local dashboard checks, selected-file inspection, launcher-visible app exposure review, foreground user-triggered alarm and anti-theft guidance. Its stated limits prohibit claims of complete antivirus, hidden monitoring, VPN enforcement, remote locate/lock/wipe or Device Owner powers.

### 14.4 Updated A2/A3 boundary

The original A2 closure record on the implementation branch remains valid for its original A1/first-tranche documentation and governance scope. The cross-platform and VPN amendments remain a separately expanded design scope. This consolidated record does not retroactively change the original closure or convert downstream implementation evidence into A2 design approval.

A3.06–A3.08 work is already present on the existing implementation branch under prior workstream-specific authorizations. This addendum records and reconciles that fact; it does not authorize additional A3 work. A3.00–A3.08 acceptance remains bounded to the exact workstreams and hashes recorded in the implementation log. The broader A3.09 onward, platform-specific product shells, live IROKA, production vault operations, VPN, Device Owner and production operations remain subject to their own design, evidence and Owner gates.

### 14.5 Corrected residual evidence gates

1. **Physical custody:** Android reference-device Keystore/StrongBox/KeyMint/attestation/Verified Boot evidence remains UNKNOWN; no physical Android custody test is established by emulator CI. Windows DPAPI physical-environment and separate-user isolation evidence remain incomplete. iOS, macOS and Linux custody remain NOT VERIFIED.
2. **Cryptographic dependency provenance:** libsodium 1.0.22-stable remains a design candidate only. The exact stable archive and matching signature were not acquired; Minisign verification and exact archive digest were not produced. No crypto dependency adoption or real vault operation is authorized.
3. **Native product coverage:** native iOS/iPadOS, Windows, macOS and Linux product clients and their platform-specific privileged adapters are not established by KMP target builds alone.
4. **VPN:** no production WireGuard integration, tunnel enforcement, gateway, peer provisioning, packet/leak test or paid service is established by the implementation tree evidence reviewed here.
5. **Identity/IROKA operations:** backend operator, identity/attestation verifier, issuer trust-root custodian, key rotation/revocation operations and live service ownership remain unresolved.
6. **Legal/privacy:** jurisdiction-specific family and enterprise legal/privacy review remains outstanding before real-user or tenant activation.
7. **A4/A5:** independent implementation security assessment belongs at A4 against a frozen release candidate; merge, release and deployment remain separate Owner gates.

**Corrected disposition:** A2 expanded cross-platform/VPN design reconciliation is documented but still awaits Owner disposition. A3 implementation is not zero: bounded A3.06–A3.08 work and A3.26 Android MVP work exist under their separate recorded authorizations. Overall A3 must be reported workstream-by-workstream, not as a single zero or as complete. Production readiness remains NOT ESTABLISHED.
