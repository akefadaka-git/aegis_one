# AEGIS ONE — Powered by IROKA

**Intelligent Android Security. Powered by IROKA.**

AEGIS ONE is a dedicated Android security and protection platform. IROKA provides governed intelligence and security orchestration; AEGIS ONE remains the Android product and local enforcement boundary.

## Governing security and engineering standard

[**AEGIS-STD-001 — World-Class Security Product Standard v1.0.0**](docs/security/AEGIS-STD-001-WORLD-CLASS-SECURITY-PRODUCT-STANDARD.md) is the repository's governing standard for security architecture, privacy, threat modeling, implementation, acceptance evidence, daily progress reporting, and release gates.

The [A2 read-only reconciliation against AEGIS-STD-001](docs/reconciliation/AEGIS-A2-STD-001-READ-ONLY-RECONCILIATION.md) records the inspected baseline SHA, requirement-level findings, CI evidence, residual risks, and provisional weighted completion. The supplemental assessment is **PARTIAL CONFORMANCE — NOT RELEASE READY**.

The first complete product delivery is **Android only**. The [Android-Only Product Delivery Addendum](docs/architecture/AEGIS-ANDROID-FIRST-EXECUTION-ADDENDUM-001.md) governs feature sequencing and defers all other end-user platforms until Android A4 assurance and A5 release authorization.

## Project status

- **A1:** Product and architecture baseline **VERIFIED-CLOSED / FROZEN** in [A1 Product and Architecture Baseline](docs/architecture/A1-PRODUCT-AND-ARCHITECTURE-BASELINE.md).
- **A2 historical closure:** **VERIFIED-CLOSED** under [A2 Owner Closure Record](docs/reconciliation/AEGIS-A2-CLOSE-001-OWNER-CLOSURE-RECORD.md). The additional AEGIS-STD-001 conformance reconciliation is complete with findings; it does not rewrite the historical closure.
- **A3:** Bounded implementation and later feature workstreams are governed by their specific Owner approvals and design gates. See [A3 Implementation Log](docs/implementation/AEGIS-A3-IMPLEMENTATION-LOG.md), the approved vault design, and the malware-engine design. Approval of one workstream does not authorize unrelated scope.
- **A4:** Product release assurance is **NOT CLOSED**. Exact-SHA CI evidence exists, but required instrumentation, physical-device, security, privacy, and feature acceptance evidence remains incomplete.
- **Pre-A5 independent assessment:** Reserved for a frozen candidate immediately before the deployment decision; it is not a routine A2/A3/A4 activity.
- **A5:** Not authorized; merge, release, and deployment remain separate Owner approval gates.

## Architecture and scope

- Native Android application, Kotlin, with shared Kotlin Multiplatform security/domain modules.
- PMSS Architecture v1.2 remains the historical A1 architecture baseline, refined by AEGIS-STD-001.
- Initial reference device: Samsung Galaxy A16 SM-A165F; device-specific hardware and firmware claims require actual evidence.
- Consumer-first, local-first protection with explicit boundaries for any future family or enterprise mode.
- Local protection must remain useful when IROKA is unavailable.
- IROKA models and agents may analyze and propose; they cannot self-authorize or override Android controls.
- VPN, Device Owner, remote management, family/enterprise activation, OEM integration, custom OS, rooting, and bootloader modification remain conditional, deferred, or excluded unless separately assessed and approved.

## Current constraints

No device enrollment, application installation on the reference handset, production key generation, merge, release, or deployment is authorized by the current project state. Device Owner capabilities are conditional on valid Android Enterprise provisioning and are not assumed in ordinary consumer mode.

## Repository governance

This repository is public. No open-source license has been selected; public visibility does not itself grant permission to reuse or redistribute project materials. Do not commit credentials, signing keys, private user data, or production secrets.

Use the existing branch `docs/a1-baseline-a2-reconciliation` for the current authorized work. Keep `main` unchanged unless separately authorized. Do not create a branch, merge, release, or deploy without explicit approval. A5 is a separate Owner authorization gate.
