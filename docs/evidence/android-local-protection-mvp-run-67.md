# AEGIS ONE — Local Protection MVP CI and APK Evidence

**Evidence record:** AEGIS-A3-26-EVID-001  
**Status:** CI PASS; physical-device validation NOT RUN  
**Source branch:** `docs/a1-baseline-a2-reconciliation`  
**Source SHA used to build APK:** `e5da50a7a3fdba49617ad135bd7404830c91d9d1`  
**Evidence recorded:** 2026-11-29

## 1. Automated verification

- Workflow: Android foundation CI
- Run: [#67](https://github.com/akefadaka-git/aegis_one/actions/runs/46244784533)
- Run ID: `46244784533`
- Exact source SHA: `e5da50a7a3fdba49617ad135bd7404830c91d9d1`
- Conclusion: **SUCCESS**
- Gitleaks full-history scan: PASS; 168 commits scanned; no leaks found.
- Gradle: `BUILD SUCCESSFUL in 2m 40s`
- Build command included `test`, `lint`, `assembleDebug`, CycloneDX SBOM generation and the existing vault compile/unit-test tasks.
- App unit-test tasks `:app:testDebugUnitTest`, `:app:testReleaseUnitTest`, and `:app:test` completed in the successful Gradle invocation.
- Five new local file-inspection unit tests are present in `LocalFileScanEngineTest.kt`: known SHA-256, EICAR test-marker recognition, extension/signature mismatch, ordinary text non-match, and oversized-input rejection.
- SBOM validation: PASS. Aggregate BOM: 9 components / 23 dependency edges. All 6 project Direct SBOMs validated.

## 2. APK artifact

- Artifact ID: `15303038350`
- Artifact name: `aegis-one-ci-evidence-e5da50a7a3fdba49617ad135bd7404830c91d9d1`
- Artifact ZIP SHA-256: `3565e5a15665f11f5c5687196763e11dda21bd261a84e1d96db27ef79e105602`
- APK path in artifact: `app/build/outputs/apk/debug/app-debug.apk`
- APK size: 934,190 bytes
- APK SHA-256: `d60a8a956375eee036a5a74fe154a99d9a668865bc02a67657c2019f2744a2af`
- Application ID: `org.akefadaka.aegis`
- Variant: `debug`
- Version: `0.1.0` (version code 1)

## 3. APK signature verification

The extracted APK passed ZIP CRC validation, APK Signature Scheme v2 RSA/SHA-256 signature verification, and v2 signed-content digest verification.

- Signature algorithm ID: `0x0103` (RSA PKCS#1 v1.5 with SHA-256)
- Certificate subject/issuer: `CN=Android Debug, O=Android, C=US`
- Certificate serial: `01`
- Certificate SHA-256 fingerprint: `95:23:C1:1C:29:35:27:D8:DA:BF:F7:53:43:7D:CA:6C:46:6A:4E:94:B7:8E:05:60:11:B2:99:50:28:E7:4F:8A`
- Signer type: ephemeral CI-generated Android Debug certificate; **not** a stable owner-controlled release signer.

## 4. Feature boundary verified by source

The built APK contains the new dashboard and bounded local-only functions:
- Android system security signals (screen lock, ADB, developer options, patch string, encryption status where exposed).
- User-selected file inspection with a 25 MiB bound, SHA-256, EICAR test-marker detection, and basic file-signature checks.
- Launcher-visible app metadata review for sensitive permission and special service declarations.
- User-triggered foreground audible alarm and Android security-settings handoff.

This is **not a complete antivirus engine**. No malware signature database, sandbox, cloud reputation, full-device private-data scan, background behavioral monitor, VPN inspection, remote locate/lock/wipe, or device-owner enforcement is implemented. A missing local indicator is not proof of safety.

## 5. Device and release status

- Physical Samsung SM-A165F/DS testing: **NOT RUN**.
- No device settings were changed and no new APK was installed.
- The prior installation authorization referred to the earlier Run #8 APK pair. This new APK has a different hash and signing certificate; it requires its own explicit installation approval.
- No merge, release, production deployment, enrollment, or A5 operation is authorized.

**Conclusion:** A3.26 source and CI build are verified on the exact source SHA above. Physical-device compatibility and behavior remain open.
