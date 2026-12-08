# AEGIS ONE — A3.26 Local Android Protection MVP

**Status:** Owner-requested feature scope; implementation on existing branch only  
**Date:** 2026-11-29  
**Baseline:** A1 v1.0, A2 closure, accepted A3.00–A3.07 foundations  
**Branch:** `docs/a1-baseline-a2-reconciliation`

## 1. Owner request and bounded objective

The Owner requested that AEGIS ONE become a practical Android security suite combining virus/file inspection, system security checks, malicious-activity indicators, anti-theft assistance, alarm and privacy/security review. This workstream defines and implements a first local-only Android experience without changing A1, modifying `main`, enrolling or mutating a device, adding paid services, or claiming privileges unavailable to an ordinary Android application.

## 2. MVP deliverables

1. **Security dashboard:** actual check results, clear unknown/unsupported states, timestamps, and no fabricated safety score.
2. **System security check:** device-lock status, Android API level, reported security-patch string, ADB state, developer-options state, and storage-encryption status where the public API reports it. A reported state is not proof of device integrity.
3. **Selected-file inspection:** Android Storage Access Framework picker; bounded streaming read (25 MiB maximum); SHA-256; EICAR test-marker recognition; basic file-signature/extension consistency checks; explicit limitation text. No file upload, cloud lookup, or persistent copy.
4. **Installed-app exposure review:** launcher-visible apps only; inspect declared sensitive permissions and accessibility/device-admin service declarations. These are review indicators, not malware verdicts or proof that a permission is granted.
5. **Local alarm:** user-triggered audible alert while AEGIS ONE is in the foreground; explicit stop control. No background tracking or hidden audio.
6. **Anti-theft assistance:** open Android's native security settings and provide clear next-step guidance. Remote locate, remote lock/wipe, uninstall resistance, SIM-change monitoring, and background siren are not part of this MVP.

## 3. Detection claims and limitations

- The MVP is a **local inspection foundation**, not a complete antivirus engine. It has no maintained malware signature corpus, cloud reputation service, behavioral sandbox, or kernel-level visibility.
- “No local rule matched” means only that the limited checks did not match; it never means “clean” or “virus-free.”
- File heuristics may produce false positives. A suspicious extension or sensitive permission is an investigation lead, not a malicious verdict.
- App visibility is limited by Android package-visibility rules and the launcher query declared in the manifest.
- Ordinary consumer apps cannot inspect another app's private sandbox or observe all system-wide process/network behavior.
- A canonical signed-pack transport parser and signature/schema verifier now exist in source. They do not establish a production publisher trust root, key provisioning/rotation/revocation, an approved malware-rule corpus, licensing approval, updater, or activation path.
- Full antivirus coverage still requires a separately approved signature-update, provenance, rollback, false-positive, resource-bound and test-data pipeline.
- Stronger malicious-network detection requires a separately approved VPN workstream and its dependency/license/security gates.
- Remote anti-theft requires separately specified user consent, identity, command authorization, device ownership, backend, recovery and legal controls. Device Owner powers are not assumed.

## 4. Permissions and privacy

The initial MVP adds no runtime permissions. File inspection is user-selected through the system document picker. App inspection is limited to launcher-visible package metadata. Alarm audio starts only after a direct user tap and stops on request or Activity destruction. No location, contacts, SMS, microphone recording, camera, accessibility, VPN, device-admin, or all-packages permission is requested. No file content or app inventory is sent to a server.

## 5. Acceptance evidence

- Build, lint, unit tests, Android debug assembly and SBOM checks pass on the exact commit.
- Unit tests cover SHA-256 determinism, EICAR test marker detection, file-signature mismatch, and scan-size rejection.
- UI actions invoke actual Android APIs; no simulated scan progress or fabricated threat result.
- Physical-device behavior remains unverified until a separate explicitly authorized device test.
- Debug APK signing is not release signing. No merge, release, production deployment, device enrollment, or security-setting mutation is authorized by this workstream.

## 6. Deferred work

A later separately gated design must specify: full malware signatures and update trust; broader package inventory subject to Play policy; background monitoring and battery/privacy impact; VPN/network protection; robust anti-theft recovery and remote command trust; emergency contacts; and managed-device/enterprise controls.

**Status labels:** This MVP may report only what its checks directly observe. Unsupported or inaccessible signals remain UNKNOWN/UNAVAILABLE, never PASS.
