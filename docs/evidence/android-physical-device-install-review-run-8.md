# AEGIS ONE — Android physical-device APK installation review

**Review status: HOLD — do not install until the owner approves the reviewed identities.**

## Exact source and CI provenance

- Repository: `akefadaka-git/aegis_one`
- Branch: `docs/a1-baseline-a2-reconciliation`
- Source SHA built by both workflows: `6f5617465d7e4e114e0d48d484cc820e4b9d0554`
- Android Keystore instrumentation run #8: https://github.com/akefadaka-git/aegis_one/actions/runs/46241006179 — completed successfully.
- Android foundation run #60: https://github.com/akefadaka-git/aegis_one/actions/runs/46241006181 — completed successfully.
- Keystore artifact ID: `15302761938`
- Keystore artifact name: `android-keystore-custody-6f5617465d7e4e114e0d48d484cc820e4b9d0554`
- Keystore artifact ZIP SHA-256: `52ca998bfef57c0b9cdc8c39e3be9a3ce9e9cf4c85ac9e2071a47026c45235be`
- Artifact ZIP CRC validation: PASS.
- Both APKs were retrieved from this exact run's artifact; no locally rebuilt APK was substituted.

## APK identities

| Property | App APK | Instrumentation APK |
|---|---|---|
| Artifact path | `outputs/apk/debug/app-debug.apk` | `outputs/apk/androidTest/debug/app-debug-androidTest.apk` |
| Local file | `aegis-one-run8-physical-app.apk` | `aegis-one-run8-instrumentation-test.apk` |
| Size | 911,778 bytes | 916,685 bytes |
| SHA-256 | `4904e7a564fd7245a37ffa8708e28d362beaad82ca0a0f01859a20ae970488a8` | `053f45636b2e62a397587709fdf2ff69ff22a71f34159373437e616387848b0c` |
| Application ID | `org.akefadaka.aegis` | `org.akefadaka.aegis.test` |
| Variant | `debug` | `debugAndroidTest` |
| Version | `0.1.0` (code 1) | instrumentation (code 0) |

### Signing certificate (both APKs)

- APK Signature Scheme v2: VALID for each APK.
- APK v2 signed content digest: VALID for each APK.
- Signer public key matches the certificate public key: YES for each APK.
- Signature algorithm: RSA PKCS#1 v1.5 with SHA-256 (`0x0103`).
- Subject and issuer: `CN=Android Debug, O=Android, C=US`.
- Serial: `01`.
- Certificate SHA-256 fingerprint: `69:EE:91:B4:68:80:4B:2E:50:C1:4D:96:FA:01:2E:6F:E1:50:94:F9:EB:28:06:C7:FC:74:6D:43:73:80:7A:18`.
- Certificate validity: 2026-11-29 08:24:28 UTC through 2056-11-21 08:24:28 UTC.
- Signing identity type: ephemeral CI-generated Android Debug certificate, not a stable owner-controlled release certificate.

## Instrumentation results

Run #8 executed on an API 35 Google APIs x86_64 emulator. Gradle instrumentation result XML reports 3 tests, 0 failures, 0 errors, 0 skipped.

1. `generatedKeyIsNonExportableAndSupportsSyntheticRoundTrip` — PASS; key was non-exportable and synthetic AES-GCM round trip succeeded.
2. `modifiedCiphertextIsRejected` — PASS; modified ciphertext rejected by the authentication tag.
3. `keyAliasIsRemovedAfterEachTest` — PASS; ephemeral alias removed.

The emulator reported Keystore security level `SOFTWARE`. This does not establish TEE or StrongBox protection. Tests used only synthetic in-memory data and temporary aliases; they do not exercise `core/vault` or production vault keys.

## Physical installation review

- Main manifest declares one launcher activity and no Android permissions. `android:allowBackup="false"` is set.
- Main activity is a minimal shell stating that no device controls are active.
- The instrumentation APK is the test companion, not a standalone user app. It must be installed with its matching app APK to run AndroidJUnit instrumentation.
- Both APKs have the same verified CI debug signer, but the signer is ephemeral. Do not treat this pair as a release or production distribution.
- The physical Samsung SM-A165F/DS has not been connected or tested in this run. Emulator success is not physical-device evidence.
- No installation, USB debugging change, developer-options change, bootloader change, root operation, or device security-setting change was performed.

## Decision

**HOLD installation pending explicit owner approval after reviewing both SHA-256 values and the certificate fingerprint above.** If approved, use only these two exact APK files as a matched pair. Before proceeding, verify the same SHA-256 values on the receiving computer. Do not install either file independently as a production app. Physical-device test results must be recorded separately; the emulator's SOFTWARE security-level result must not be upgraded to a hardware-backed claim.
