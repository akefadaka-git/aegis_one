# AEGIS ONE — IROKA Integrated Security Architecture and Implementation Ledger

**Architecture ID:** AEGIS-IROKA-SEC-001  
**Version:** 1.0.0  
**Status:** ARCHITECTURE FROZEN — IMPLEMENTATION LEDGER FROZEN — A3 SOURCE WORK NOT AUTHORIZED BY THIS DOCUMENT  
**Date:** 2026-11-29  
**Repository:** `akefadaka-git/aegis_one`  
**Planning branch:** `docs/a2-cross-platform-product-revision`  
**Android implementation/test branch:** `docs/a1-baseline-a2-reconciliation`  
**Companion IROKA contract:** `akefadaka-git/iroka/docs/mobile/IROKA-AEGIS-SECURITY-INTEGRATION-CONTRACT-001.md`

## 1. Product decision

AEGIS ONE remains one cross-platform device-security product. VPN, firewall and network protection are integrated AEGIS subsystems; no separate VPN project or repository is required.

IROKA is the shared, governed security-intelligence and authorization backbone. IROKA is not the end-user product, is not installed as a privileged device firewall, and is not the local enforcement authority. AEGIS is responsible for local decisions and platform-native execution on each supported endpoint.

Initial endpoint priority:
1. Android phone — existing native Kotlin application and current reference-device validation.
2. Windows PC — native Windows firewall/network adapter and service boundary.
3. iOS/iPadOS, macOS and Linux — later platform-specific workstreams; no parity is assumed.

## 2. Frozen architecture and trust boundaries

### 2.1 Responsibilities

**IROKA service plane**
- G01 verified identity; G02 governed authority and tenant membership; G09 server-side capability policy; G11 durable audit.
- Security-event correlation, threat analysis, risk recommendations and, after a separately verified issuer/key/transport design, signed scoped artifacts.
- Own service-side hardening: ingress authentication, TLS/proxy trust, host firewall, network segmentation, egress controls, secret custody, patching, monitoring, backup/restore and audit.
- No direct OS firewall control, packet interception or arbitrary command execution on user devices.

**AEGIS endpoint plane**
- Local deterministic policy engine, capability evidence, user consent, device binding, replay protection and local audit.
- Android and Windows native adapters for supported security controls.
- Local execution only after all local and remote evidence gates pass.
- Device private keys, VPN private keys, vault keys and recovery secrets remain endpoint-side.

**Final decision authority**
The operating system/hardware boundary, AEGIS local hard policy, current capability evidence and user consent remain authoritative. IROKA recommendations or signatures cannot override a local denial. Model output, push notifications and transport authentication are never execution credentials.

### 2.2 Integrated topology

```text
                    IROKA BACKBONE
         G01 identity | G02 authority | G09 policy
          G11 audit | threat analysis | signed feed
                          |
           authenticated versioned artifacts only
                          |
            +-------------+-------------+
            |                           |
       AEGIS Android                AEGIS Windows
       local policy                 local policy
       local audit                  local audit
       capability evidence          capability evidence
            |                           |
    Android VpnService          Windows Firewall / WFP
    local-VPN firewall           native firewall adapter
    maintained WireGuard         maintained WireGuard
```

## 3. Firewall, VPN and endpoint security design

### 3.1 Android phone

- Use Android public APIs and the native Kotlin application.
- A normal Android application cannot install a privileged kernel firewall or inspect all other apps' private data.
- A local firewall can be implemented as a user-consented `VpnService` TUN-based packet filter. It is a local-VPN-based firewall, not a kernel firewall. It may conflict with another active VPN and must clearly disclose the active VPN and routing behavior.
- WireGuard uses a maintained implementation integrated through the supported Android VPN lifecycle. Do not write custom cryptography.
- Show explicit permission, active state, routes, DNS behavior, IPv4/IPv6 handling, last health evidence and recovery state.
- Always-on/lockdown is only claimed where supported by the OS and explicitly enabled by the user.
- No universal antivirus, unrestricted process monitor, private app-data scanner or covert surveillance claim.

### 3.2 Windows PC

- Use supported Windows Defender Firewall and/or Windows Filtering Platform interfaces for local policy enforcement.
- Any privileged service must be minimal, least-privilege, authenticated over local IPC, signed, auditable and safely installable/updatable/uninstallable.
- WFP callout/driver use is not assumed. If a feature requires a driver, establish feasibility, signing, distribution, update and rollback before implementation.
- Firewall rules must be attributable to AEGIS, scoped, reversible and resistant to unauthorized policy changes.
- WireGuard uses a maintained supported Windows integration; endpoint private keys remain local.
- No unsupported claim of kernel antivirus, unrestricted process inspection or stealth monitoring.

### 3.3 Shared VPN subsystem

- Personal VPN and Enterprise VPN exist inside AEGIS ONE.
- Family is a governed Personal sub-context, never an Enterprise tenant.
- Initial protocol: WireGuard. Infrastructure direction: hybrid (AEGIS-operated, approved partner-operated and customer-operated), but only local/test gateways are in scope until separate production approval.
- Keep Personal/Family/Enterprise identities, keys, gateway eligibility, routes, DNS, consent, audit visibility and retention separate.
- AEGIS local policy is the sole AEGIS decision point. IROKA cannot start/stop a tunnel, change routes/DNS, select a provider or enable lockdown.
- No private WireGuard key, preshared key or recovery secret may leave the endpoint.
- No browsing history, destination history, DNS query history or packet payload is collected by default.
- Kill switch, lockdown, split tunneling and always-on are platform-specific, consented capabilities—not universal promises.

### 3.4 Threat intelligence and malware protection

IROKA may analyze and distribute signed threat indicators after a trusted feed contract is implemented. AEGIS performs local matching and enforcement. A feed is not trusted until its signature, provenance, expiry, rollback resistance and freshness are verified.

The current AEGIS Android scanner remains bounded by Android permissions and its documented local file/app metadata scope. New threat-feed, app reputation, malicious-domain, behavior-monitoring and continuous protection features are future work. No claim of complete malware detection or full device scanning is authorized.

## 4. IROKA-to-AEGIS interface

The existing AEGIS mobile command contract remains the starting point, with the IROKA companion contract defining its cross-repository boundary.

A future signed artifact must bind:
- schema version, artifact/command ID, nonce and idempotency key;
- issuer/key ID, exact audience, account, tenant and device-installation identity;
- subject, allowlisted action, strict typed parameters and resource scope;
- capability ID/version, policy version, risk class and approval reference;
- issued-at, not-before and expiry;
- signature over canonical bytes.

AEGIS must validate schema/size, signature, issuer/key validity and revocation, audience/device/tenant, time, replay/idempotency, local capability, current policy, approval, user consent and OS permission. Only then may a typed native adapter be invoked. Every failure or indeterminate state denies execution.

Open decisions remain open: signature algorithm, canonical encoding, issuer hierarchy/root ceremony, key rotation/revocation transport, secure-time strategy, offline allowlist/TTL, trusted API transport and receipt endpoint. No production trust root or live endpoint is created by this freeze.

The current IROKA task lifecycle is metadata-only and has no live HTTP route, authenticated worker host, model invocation or protected-effect dispatcher. A task record, worker lease, G11 permit or model result is not a device command or execution grant. The AEGIS integration must not assume that IROKA is currently a live device command service.

## 5. Privacy and safety invariants

1. Deny by default; unknown, stale, revoked, unsupported or unverified capabilities are never shown as enforced.
2. No remote action may bypass local policy, OS permission, user consent or required human approval.
3. No arbitrary shell, JavaScript, reflection, dynamic code, unrestricted Intent, arbitrary path or remote code loading.
4. P3 actions require explicit, scoped human approval and local revalidation.
5. P4 actions (wipe, key destruction, disabling recovery and other irreversible actions) remain disabled by default and need separate design/authorization/rollback gates.
6. No personal vault access for Enterprise administrators; preserve existing OD-01 through OD-06.
7. Minimize security telemetry; exclude secrets, private content, packet payload and browsing/DNS history by default.
8. Capability status must disclose platform/API version, permission/entitlement/enrollment, evidence source and freshness.
9. A missing audit receipt or audit persistence failure blocks protected execution.
10. A valid IROKA artifact never turns a local AEGIS DENY into ALLOW.

## 6. Implementation ledger

The ledger is dependency ordered. Each workstream requires exact base/head SHA, changed paths, test results, dependency/SBOM status, security findings and explicit NOT RUN records. No merge/deployment is included.

| ID | Repo | Workstream | Exit criteria |
|---|---|---|---|
| AEGIS-00 | Both | Read-only repository/build/dependency baseline | exact branch tips, module inventory, open diffs, CI and test baseline, SBOM/dependency status |
| AEGIS-01 | Both | Cross-repo contract conformance | versioned schema, canonical test vectors, error mapping, compatibility and malformed-input rejection |
| IROKA-02 | IROKA | Signing/key lifecycle design | algorithm and encoding ADR, issuer/root ceremony, rotation/revocation and compromise response |
| IROKA-03 | IROKA | Authenticated service/API adapter | G01-derived principal, G02/G09 checks, HTTPS/TLS boundary, rate limits, idempotency and no caller-authored authority |
| IROKA-04 | IROKA | Runtime/service security | host firewall, ingress/egress, network segmentation, secret custody, patching, monitoring, backup/restore and G11 evidence |
| AEGIS-02 | AEGIS | Local policy/capability/audit integration | UNKNOWN/STALE/UNSUPPORTED fail closed; IROKA cannot override local policy; no-side-effect denial tests |
| AEGIS-03 | AEGIS | Artifact parser/verifier/replay ledger | test-key vectors, wrong signer/device/tenant, expiry, replay, clock rollback, receipt and process-death tests |
| AEGIS-04 | Android | Local firewall using VpnService | consent, TUN lifecycle, allow/deny rules, DNS, IPv4/IPv6, leak, reconnect, battery and OEM tests |
| AEGIS-05 | Android | WireGuard VPN adapter | maintained engine selection, key custody, lifecycle, routing, tunnel drop/recovery and capability evidence |
| AEGIS-06 | Windows | Native firewall/WFP adapter | API/driver feasibility, least privilege, local IPC, rule lifecycle, tamper, recovery, signing and uninstall tests |
| AEGIS-07 | Windows | WireGuard VPN adapter | maintained engine, local key custody, service lifecycle, route/DNS/leak and recovery tests |
| AEGIS-08 | Both | Signed threat-intelligence/update pipeline | feed provenance/signature, freshness/expiry, rollback, offline behavior, false-positive and update tests |
| AEGIS-09 | Both | End-to-end security integration | forged/stale/replayed artifact denial, tenant/mode isolation, audit receipt reconciliation, local policy supremacy |
| AEGIS-10 | Both | A4 exact-SHA hardening and release evidence | full regression, SBOM/license/vulnerability review, privacy/threat model, device and PC evidence, no unresolved critical/high findings |

### 6.1 Required test families

- IROKA authority: unauthenticated principal, subject mismatch, wrong tenant, revoked membership, stale policy, missing/expired approval, G11 sink failure.
- Artifact security: malformed/oversized/unknown fields, wrong signer/key, revoked issuer, wrong device/audience/tenant, expired/not-before, nonce replay, idempotency conflict, clock rollback and key-rotation race.
- Local policy: IROKA ALLOW plus local DENY; unsupported capability; missing consent; unavailable policy; revoked identity; audit failure; assert no side effect.
- Android: VPN permission denial, existing VPN conflict, process death, reboot, sleep/resume, DNS and IPv4/IPv6 leak, route changes, tunnel drop/reconnect, battery/OEM variation.
- Windows: non-admin boundary, service compromise/stop, invalid IPC, firewall-rule tampering, upgrade/rollback/uninstall, network-profile changes and recovery.
- Privacy: prove no private keys/secrets in API, telemetry, logs or audit; no packet payload/DNS/browsing history by default.
- Threat feed: bad signature, stale/expired feed, rollback, malformed entry, false positive and offline cache.

## 7. Branch and repository controls

- AEGIS planning/documentation branch: `docs/a2-cross-platform-product-revision`.
- AEGIS current Android implementation/test branch: `docs/a1-baseline-a2-reconciliation`.
- IROKA integration branch: `feat/a3-android-integration-unification`.
- Preserve AEGIS main baseline; do not merge planning documents into main as part of this freeze.
- Do not create new branches, change application source, add dependencies, alter CI, connect live services, provision gateways, generate production keys, enroll devices, install APKs, merge or deploy without the corresponding separate authorization.
- This document and its IROKA companion are documentation-only changes.

## 8. Baseline evidence and known blocker

Repository branch tips verified during this freeze:
- AEGIS main: `570b6fe5abfcf0d7b369af63e211ab937bfe4024`.
- AEGIS planning branch: `f8756f921ec253b0f2fc18a34aed33ba3e2aeac8`.
- AEGIS Android implementation/test branch: `dadbb8fda18a3bca7fbc686a1b5771e450d84512`.
- IROKA main: `911e4e0dd75d0f51d5f4200666064217c54f1793`.
- IROKA integration branch: `87fc703bebf7062bac8d340e2ac3cb060033dc1b`.

AEGIS run 46260841098 targeted SHA `dadbb8fda18a3bca7fbc686a1b5771e450d84512`. The API 35 emulator took approximately 592 seconds to boot; ADB then reported broken-pipe failures during emulator service operations and exited with code 224. No instrumentation report artifact was uploaded. This run did not provide a test pass or a demonstrated product-code defect. It remains a CI/emulator reliability blocker; no source correction is justified by this log alone.

## 9. Frozen status

- Product and trust-boundary architecture: FROZEN.
- Integrated firewall/VPN subsystem placement inside AEGIS ONE: FROZEN.
- IROKA advisory/governed backbone role and AEGIS local enforcement role: FROZEN.
- Implementation ledger and workstream ordering: FROZEN.
- Low-level signature/transport/key lifecycle and per-platform engine ADRs: OPEN, gated.
- A3 source implementation: NOT AUTHORIZED by this document.
- Live IROKA endpoint or command dispatch: NOT CONNECTED / NOT ENABLED.
- Android/Windows firewall and VPN enforcement: NOT IMPLEMENTED by this integration.
- Production readiness: NOT ESTABLISHED.
- A4/A5: NOT STARTED / NOT AUTHORIZED.

**Next step:** perform AEGIS-00 and IROKA-00 read-only baseline inventory on the existing implementation branches. Only after that evidence is reported should a separate A3 source-work transition be considered.
