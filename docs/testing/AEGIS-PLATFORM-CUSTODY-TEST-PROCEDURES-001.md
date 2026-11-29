# AEGIS ONE — Isolated Android and Windows Custody Test Procedures
**Record ID:** AEGIS-PLATFORM-CUSTODY-TEST-PROCEDURES-001  
**Version:** 1.0  
**Date:** 2026-11-29  
**Repository:** `akefadaka-git/aegis_one`  
**Branch:** `docs/a1-baseline-a2-reconciliation`  
**Purpose:** Prepare safe, test-only physical-device procedures. This document does not implement vault operations or assert a test pass.

## 1. Safety and authorization boundary

- Tests use synthetic test fixtures only. Never use a real vault, real user content, production account, production key, or recovery code.
- Do not install an AEGIS build until its exact source SHA, build SHA, artifact SHA-256, test-only behavior, and data-handling boundary have been inspected.
- Do not enable Android USB debugging or install APKs until the test harness and its provenance have been reviewed.
- Never export, print, log, copy, screenshot, or upload private keys, DEKs, recovery codes, plaintext wrappers, or test plaintext.
- A test result is valid only when tied to exact source/build/artifact hashes and a dated physical-device environment record.
- Emulator, simulator, mocked provider, and CI results are adapter tests only; they are not physical hardware custody evidence.
- No dependency adoption, real vault operation, merge, release, or deployment is authorized by this procedure.

## 2. Known test targets and evidence status

| Target | Owner-reported environment | Evidence status |
|---|---|---|
| Windows | Windows 11, Version 24H2, OS Build 26100.4349 | OWNER-REPORTED; not yet independently captured |
| Android | Samsung SM-A165F/DS; previously reported Android 17 / One UI 9.0 | OWNER-REPORTED; exact current build and security patch not yet captured |

No physical-device custody test has been run. Windows DPAPI and Android Keystore remain NOT VERIFIED.

## 3. Windows environment establishment

### 3.1 Safe inventory capture

Run the following in a normal, non-administrator PowerShell window. It only reads OS/device metadata and prints sanitized output. It does not create keys, change settings, install software, or access user files.

```powershell
$os = Get-CimInstance Win32_OperatingSystem
$cs = Get-CimInstance Win32_ComputerSystem
$cv = Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion'
[pscustomobject]@{
  ProductName = $cv.ProductName
  DisplayVersion = $cv.DisplayVersion
  CurrentBuild = $cv.CurrentBuild
  UBR = $cv.UBR
  OSVersion = $os.Version
  OSArchitecture = $os.OSArchitecture
  SystemType = $cs.SystemType
  Manufacturer = $cs.Manufacturer
  Model = $cs.Model
  PowerShellVersion = $PSVersionTable.PSVersion.ToString()
  .NETVersion = [System.Environment]::Version.ToString()
} | Format-List
```

Expected owner-reported baseline: Windows 11 24H2, build 26100, UBR 4349. The command output, not the owner-reported value, becomes the captured environment evidence. Before sharing output, review it for organization-specific or personally identifying fields; Manufacturer/Model may be omitted if undesired.

### 3.2 Toolchain policy

- Do not install a compiler, SDK, package manager, driver, or third-party cryptographic tool for this phase.
- Do not install libsodium or any AEGIS binary.
- First record whether PowerShell and the built-in .NET cryptography APIs are available.
- Any future test harness must be reviewed and pinned before execution; use only its documented, test-only DPAPI CurrentUser path.
- Do not use DPAPI LocalMachine. Do not use a plaintext-file fallback.

### 3.3 Windows DPAPI test sequence — pending reviewed harness

The future isolated harness must use synthetic random bytes generated in memory and DPAPI `CurrentUser` scope only. It must test:

1. Same-user, same-machine protect/unprotect round-trip succeeds.
2. Protected blob is not equal to the synthetic plaintext fixture.
3. A different Windows user cannot unprotect the blob (requires a separate, authorized local test account; do not share passwords).
4. Copying the protected blob to a second Windows machine does not establish portability; record the observed result separately and do not treat failure as a substitute for recovery testing.
5. Locked session, profile unavailable, access denied, malformed blob, and authentication/provider errors fail closed.
6. No test fixture, plaintext, or protected test blob is retained after the run unless the harness explicitly documents a sanitized evidence artifact.
7. No user profile reset, password reset, credential deletion, or destructive migration test is performed on the owner's normal account.

The harness must report test IDs, expected/actual outcome, source/build SHA, binary SHA-256, environment ID, timestamps, and sanitized logs. It must not print or persist test plaintext or key bytes.

## 4. Android physical-device preparation

Do not change phone settings yet. Once a reviewed test-only APK is ready:

1. Capture exact device model, Android release, build fingerprint (redact serial/IMEI), security patch level, ABI, and available Keystore security-level capabilities.
2. Verify APK package identity, signing certificate fingerprint, source SHA, build SHA, and artifact SHA-256 before installation.
3. Install only the isolated test APK. Do not sign into production services or enter real credentials.
4. Generate a synthetic wrapping-key fixture inside Android Keystore through the test harness. Never import or export private key material.
5. Query and record the actual key security level; label StrongBox only if runtime evidence explicitly reports StrongBox.
6. Test authenticated use, user cancellation, locked device, reboot, unsupported provider, key invalidation, and export-attempt rejection.
7. Verify the harness fails closed and does not write plaintext fixture material, keys, or logs to shared storage.
8. Uninstall the test APK after evidence review if the harness has no further approved test purpose; preserve only sanitized evidence and hashes.

USB debugging, developer options, bootloader changes, rooting, OEM unlock, and factory reset are out of scope.

## 5. Cross-device and negative tests

A two-physical-device restore test is deferred until a second supported physical device and a separately reviewed test-only encrypted fixture are available. It must use only synthetic data and must never create a real recovery code or vault. A Windows PC plus Android phone does not by itself satisfy a same-platform Windows-to-Windows DPAPI migration test.

Mandatory negative cases include unavailable provider, unsupported hardware, locked keystore, user-auth cancellation, invalidated key, corrupted test wrapper, malformed metadata, access denied, and interrupted test execution. All failures must leave the test fixture unavailable; no plaintext fallback is permitted.

## 6. Evidence package

Create evidence only after a reviewed harness run. Each platform package must include:

- `environment.json` — sanitized device/OS/provider details and test date.
- `key-properties.json` — sanitized algorithm, size, purpose, origin, exportability, auth policy and security level; no key bytes.
- `test-results.json` — test IDs, expected/actual result, pass/fail, environment ID, exact source/build SHA, workflow run ID where applicable, and artifact SHA-256.
- `logs/` — redacted diagnostics only.
- `negative-tests.md` — negative-case outcomes and limitations.
- `manifest.sha256` — hashes for every evidence artifact.

Never include private keys, DEKs, recovery codes, plaintext vault content, passwords, Windows account credentials, device serials, IMEI, or unredacted personal identifiers.

## 7. Current disposition and next action

| Work item | Status |
|---|---|
| Windows OS target supplied | COMPLETE — owner-reported |
| Windows environment inventory | PENDING — requires local PowerShell output |
| Reviewed Windows DPAPI harness | NOT AVAILABLE |
| Android exact environment capture | PENDING |
| Reviewed Android test APK | NOT AVAILABLE |
| Physical Windows custody tests | NOT RUN |
| Physical Android custody tests | NOT RUN |
| Dependency provenance gate | OPEN — separate artifact acquisition/signature-verification blocker |

**Next action:** capture the sanitized Windows inventory from Section 3.1. The output will establish the actual local environment. After that, inspect/prepare the test-only harness before asking the owner to install or run anything. Do not interpret environment identification as a DPAPI custody pass.
