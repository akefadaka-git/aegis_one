# AEGIS ONE — Cryptographic Provenance and Platform-Custody Evidence Closure
**Record ID:** AEGIS-VAULT-CRYPTO-EVIDENCE-001  
**Version:** 1.0  
**Date:** 2026-11-29  
**Related ADR:** AEGIS-VAULT-CRYPTO-ADR-001 v1.1  
**Repository:** `akefadaka-git/aegis_one`  
**Branch:** `docs/a1-baseline-a2-reconciliation`  
**Purpose:** Close the evidence review of the ADR's dependency-provenance and platform-custody gates without treating missing evidence as a pass.

## 1. Executive disposition

**Overall result: NOT CLOSED AS VERIFIED. EVIDENCE GAPS ARE EXPLICITLY DISPOSITIONED; DESIGN MAY BE SUBMITTED FOR OWNER ACCEPTANCE ONLY AS A PROPOSED DESIGN, NOT AS AN IMPLEMENTATION-READY OR PLATFORM-VERIFIED DESIGN.**

This record closes the *assessment and disposition* of the two gates. It does not claim that the dependency or any device adapter has passed verification.

| Gate | Assessment disposition | Verified status | Consequence |
|---|---|---|---|
| Dependency identity and upstream source | Candidate and official distribution source identified | PARTIAL | Continue only with exact artifact verification |
| Archive signature | Official Minisign key and verification procedure identified | NOT EXECUTED | No signature-pass claim |
| Exact archive digest | Exact 1.0.22-stable digest not captured | NOT VERIFIED | Do not pin or consume the artifact |
| Per-target binary provenance | No AEGIS target binaries or reproducible build records | NOT VERIFIED | No binary may be integrated |
| SBOM, license packaging, vulnerability review | Not generated/reviewed for an AEGIS build | NOT VERIFIED | Dependency adoption blocked |
| Android custody | API design documented; no AEGIS physical-device evidence | NOT VERIFIED |
| iOS/iPadOS custody | API design documented; no AEGIS physical-device evidence | NOT VERIFIED |
| Windows custody | API design documented; no AEGIS machine evidence | NOT VERIFIED |
| macOS custody | API design documented; no AEGIS Mac evidence | NOT VERIFIED |
| Linux custody | API design documented; no AEGIS distribution/session evidence | NOT VERIFIED |

No code, dependency, binary, key, device enrollment, real vault operation, merge, or deployment is authorized by this record.

## 2. Dependency-provenance evidence ledger

### 2.1 Source identity and release semantics

The selected candidate remains libsodium **1.0.22-stable**, upstream `jedisct1/libsodium`, ISC license. The official release index lists the stable source archive as `libsodium-1.0.22-stable.tar.gz`, size 2,108,972 bytes, dated 2026-11-26 21:41 UTC, with a matching `.minisig` file (318 bytes). The same index lists stable Windows MinGW and MSVC archives and their signatures.

The official distribution README explains that `x.y.z-stable` archives are automated copies of the moving stable branch and can be updated with compatible fixes; they are not immutable point-release artifacts. The official documentation publishes the Minisign public key and the verification command form:

```sh
minisign -P RWQf6LRCGA9i53mlYecO4IzT51TGPpvWucNSCh1CBM0QTaLn73Y7GFO3 \
  -Vm libsodium-1.0.22-stable.tar.gz
```

**Important:** availability of the archive and signature, and knowledge of the official verification key, do not prove that the signature was successfully checked in this project. The stable archive is not interchangeable with the immutable point-release archive.

### 2.2 Artifact-level ledger

| Evidence ID | Required evidence | Observed result | Disposition |
|---|---|---|---|
| DP-01 | Upstream project identity | `jedisct1/libsodium` identified in ADR and official docs | IDENTIFIED |
| DP-02 | Exact source artifact | Official index lists `libsodium-1.0.22-stable.tar.gz`, 2,108,972 bytes, 2026-11-26 21:41 UTC | IDENTIFIED; bytes not acquired locally |
| DP-03 | Matching signature artifact | Official index lists matching `.minisig`, 318 bytes | IDENTIFIED; bytes not acquired locally |
| DP-04 | Trusted verification key | Official docs publish the key reproduced above | IDENTIFIED |
| DP-05 | Successful Minisign verification | No local verifier execution or successful output exists | NOT VERIFIED |
| DP-06 | Exact source archive SHA-256 | No digest of the exact stable archive was computed in this work | NOT VERIFIED |
| DP-07 | Source/build revision pin | Stable archive is a moving stable snapshot; no immutable source commit/archive digest pin established | NOT VERIFIED |
| DP-08 | Android ABI binaries | No AEGIS-built or adopted binaries, hashes, toolchain records, or test results | NOT VERIFIED |
| DP-09 | Apple device/simulator artifacts | No AEGIS-built XCFramework/device/simulator artifact hashes or provenance | NOT VERIFIED |
| DP-10 | Windows artifacts | Official stable MinGW/MSVC assets are listed; no AEGIS adoption, verification, or integration evidence | NOT VERIFIED |
| DP-11 | macOS/Linux artifacts | No AEGIS-built target artifacts or provenance records | NOT VERIFIED |
| DP-12 | SBOM and license notices | No AEGIS SBOM; no packaged notice verification | NOT VERIFIED |
| DP-13 | Vulnerability/advisory review | No dated AEGIS dependency review record | NOT VERIFIED |
| DP-14 | Reproducible builds and tests | No pinned compiler/toolchain recipes or reproducible-build results | NOT VERIFIED |

The GitHub release page exposes a SHA-256 for the *immutable* point-release archive `libsodium-1.0.22.tar.gz` (`adbdd8f16149e81ac6078a03aca6fc03b592b89ef7b5ed83841c086191be3349`). This is recorded only as a comparison/reference value. **It is not the digest of `libsodium-1.0.22-stable.tar.gz` and must not be copied into the stable-artifact pin.**

### 2.3 Execution limitation and exact closure criteria

The build/container execution environment used for this review had no outbound DNS/network access, and `minisign` was not installed. Consequently, the archive and signature could not be downloaded and verified here. No claim is made that the command was run or passed.

Dependency provenance becomes VERIFIED only after a controlled, recorded execution produces all of the following:

1. Exact archive and matching signature downloaded from the official distribution origin.
2. Successful Minisign verification using the published key; preserve the verifier version, full command, exit code, and unedited output.
3. SHA-256 computed locally over the exact verified archive bytes; record byte length, origin URL, retrieval timestamp, and digest together.
4. Immutable artifact pin in the dependency lock/evidence ledger. If the stable artifact changes, repeat verification and review; do not rely on the moving URL.
5. Pinned source/build commit, compiler/linker versions, SDK/NDK/Xcode/Visual Studio versions, flags, build scripts, target triples, and reproducibility comparison.
6. Per-target binary SHA-256 and symbol/header provenance for every shipped ABI/architecture.
7. SPDX or CycloneDX SBOM, ISC license notice verification, transitive dependency inventory, and dated advisory review.
8. Upstream test suite plus AEGIS KAT, malformed-input, negative, fuzz, cross-target equivalence and memory-safety results, all tied to exact source and artifact hashes.

**Dependency decision:** libsodium remains a design candidate only. Do not add a package, vendor source, download binaries into the repository, or ship a cryptographic artifact until DP-01 through DP-14 are closed with inspectable evidence and the owner accepts the dependency.

## 3. Platform-custody evidence ledger

All platform rows in ADR Section 8 are architectural choices only. The following evidence is required to change a platform from NOT VERIFIED to VERIFIED. API availability or vendor documentation alone cannot satisfy these requirements.

| Platform | Selected custody design in ADR | Required actual evidence | Current result |
|---|---|---|---|
| Android | Keystore AES-256-GCM; StrongBox only when runtime capability proves it | Physical device model/build/patch; key characteristics and security level; attestation chain validation where available; export-attempt failure; user-auth binding; reboot/lock/biometric-change/invalidation tests; exact APK/AAB and test artifact hashes | NOT VERIFIED — no AEGIS run/device artifact |
| iOS/iPadOS | Keychain + Secure Enclave P-256 ECDH where supported; HKDF-SHA-256 then AEAD | Physical device and OS build; Secure Enclave key attributes and access-control result; Keychain accessibility; export-attempt failure; app signing/team/entitlements; auth/lock/reboot/restore/invalidation tests; signed build and test hashes | NOT VERIFIED — no AEGIS run/device artifact |
| Windows | DPAPI CurrentUser; no LocalMachine | Windows edition/build; current-user scope proof; same-user/same-machine success; other-user/other-machine failure; profile reset/migration behavior; protected-data handling and binary/test hashes | NOT VERIFIED — no AEGIS machine artifact |
| macOS | Keychain; Secure Enclave P-256 ECDH only where supported | Mac model/SoC and OS build; key attributes and Secure Enclave capability; access groups, signing identity and entitlements; export/auth/reboot/migration tests; signed binary/test hashes | NOT VERIFIED — no AEGIS Mac artifact |
| Linux | Secret Service user-session collection; no hardware claim | Distribution/version, desktop/session and Secret Service provider/version; locked/unavailable behavior; same-user session boundaries; secret access/permission behavior; no plaintext-file fallback; binary/test hashes | NOT VERIFIED — no AEGIS distro artifact |

### 3.1 Required evidence package per platform

Each platform package must be committed under a platform-specific evidence directory and contain:

- `environment.json`: hardware model, OS version/build, security patch, architecture, provider implementation/version, test date, and capability results (no secrets).
- `key-properties.json`: sanitized key algorithm/size/purpose, origin, exportability, authentication policy, security level, provider, and attestation-validation outcome. Never include private key bytes or recovery material.
- `test-results.json`: test ID, expected/actual result, pass/fail, environment ID, exact source SHA, build SHA, workflow run ID, and artifact SHA-256.
- `logs/`: redacted OS/provider diagnostics proving the test; exclude key material, recovery code, plaintext DEK and vault contents.
- `attestation/`: certificate chain and verifier output where the platform offers attestation; validate the chain and security claims, not merely the presence of an attestation blob.
- `negative-tests.md`: unavailable hardware/provider, unsupported OS, locked key store, auth failure, biometric changes, permission revocation, corrupted wrapper, key invalidation and migration failures.
- `backup-restore.md`: two-physical-device restore using only encrypted backup plus user-entered recovery code; demonstrate that no server-side decryption path exists.
- `manifest.sha256`: hashes of every evidence artifact.

A test that runs only in an emulator, simulator, CI runner, or mocked provider may validate adapter logic but cannot establish hardware-backed custody. Mark it accordingly.

### 3.2 Mandatory cross-platform custody assertions

1. Device wrapping key is generated inside the selected provider and is not exported as raw key bytes where non-exportability is claimed.
2. DEK wrapping and unwrapping succeeds only through the intended OS API and authentication policy.
3. Authentication cancellation, locked provider, missing hardware and unsupported APIs fail closed.
4. No fallback stores plaintext DEKs, recovery codes or vault content in files, preferences, logs, clipboard, telemetry or server payloads.
5. Device wrapper cannot be restored to another device; the recovery wrapper can restore on a second supported device.
6. OS upgrade, reboot, credential reset, biometric enrollment change and key invalidation behavior match the platform-specific failure semantics.
7. All outputs are tied to exact AEGIS source/build SHAs and preserved CI/device run identifiers.

## 4. Acceptance boundary and gate disposition

This evidence review establishes what is and is not known. It does **not** establish that the dependency or any platform adapter is production-ready.

The owner may accept or reject the ADR's *proposed architecture* with explicit acknowledgement that dependency provenance and platform custody remain implementation-entry blockers. Such acceptance must not be interpreted as permission to implement real vault operations.

Before any real vault implementation begins, require:
- DP-01 through DP-14 verified;
- platform evidence for each platform in the declared v1 support matrix, or an explicit scope decision excluding platforms without evidence;
- cross-platform KAT and recovery-format test vectors frozen;
- independent cryptographic design review at the release boundary, not during routine A2/A3/A4 work;
- separate owner authorization for the bounded implementation step.

**Current decision:** design may be presented for owner acceptance as PROPOSED / EVIDENCE-CONDITIONAL. Implementation readiness remains BLOCKED. Real vault operations remain NOT AUTHORIZED.

## 5. Source references

- Official libsodium release index: https://download.libsodium.org/libsodium/releases/
- Official distribution README (artifact semantics and signature command): https://download.libsodium.org/libsodium/releases/README.html
- Official libsodium installation/integrity documentation: https://doc.libsodium.org/installation
- Upstream GitHub releases and immutable point-release asset checksums: https://github.com/jedisct1/libsodium/releases
- Android Keystore: https://developer.android.com/privacy-and-security/keystore
- Android key attestation: https://source.android.com/docs/security/features/keystore/attestation
- Apple Secure Enclave: https://developer.apple.com/documentation/security/protecting-keys-with-the-secure-enclave
- Windows DPAPI: https://learn.microsoft.com/en-us/windows/win32/api/dpapi/nf-dpapi-cryptprotectdata
- Windows CNG Key Storage Providers: https://learn.microsoft.com/en-us/windows/win32/seccertenroll/cng-key-storage-providers
- freedesktop Secret Service: https://specifications.freedesktop.org/secret-service/latest/

**No implementation, dependency addition, key generation, device enrollment, production mutation, merge, release or deployment is authorized by this record.**


## 6. Follow-up verification attempt — 2026-11-29

This section records a fresh evidence-gate attempt after owner acceptance of ADR v1.1. It supplements, and does not silently upgrade, the dispositions above.

### 6.1 Updated upstream confirmation

A live read of the official release index on 2026-11-29 reconfirmed these entries:

| Artifact | Official index entry | Listed size | Listed timestamp |
|---|---|---:|---|
| Stable source archive | `libsodium-1.0.22-stable.tar.gz` | 2,108,972 bytes | 2026-11-26 21:41 |
| Stable source signature | `libsodium-1.0.22-stable.tar.gz.minisig` | 318 bytes | 2026-11-26 21:41 |
| Stable MinGW archive | `libsodium-1.0.22-stable-mingw.tar.gz` | 1,346,720 bytes | 2026-11-26 21:54 |
| Stable MSVC archive | `libsodium-1.0.22-stable-msvc.zip` | 42,832,155 bytes | 2026-11-26 21:54 |

The official documentation confirms that 1.0.22-stable is the current stable release and publishes the same Minisign public key already recorded in this ledger. This is upstream metadata confirmation only; it is not local artifact verification.

### 6.2 Actual acquisition attempt and result

The execution environment was checked again:
- `minisign` executable: NOT INSTALLED.
- DNS resolution for `download.libsodium.org`: FAILED.
- HTTPS retrieval of both the archive and matching signature using `curl`: FAILED with `curl: (6) Could not resolve host: download.libsodium.org`.
- Local artifact files: neither archive nor signature was acquired; no byte length or local SHA-256 exists.
- Minisign verification: NOT RUN; no signature-pass claim.
- No dependency was added, built, vendored, or integrated.

The web-visible official release index and documentation were used only to confirm published metadata and key identity. They do not substitute for obtaining the exact bytes and running cryptographic verification.

### 6.3 Updated DP disposition

DP-01 through DP-04 remain IDENTIFIED from upstream metadata. DP-05 through DP-14 remain NOT VERIFIED. In particular, DP-02/DP-03 identify the official filenames and listed sizes but the exact bytes remain unacquired. DP-06 remains NOT VERIFIED; no stable archive digest is asserted.

**Gate result: OPEN — BLOCKED BY ARTIFACT ACQUISITION AND VERIFICATION.** The next dependency action requires an execution environment with working outbound DNS/HTTPS to the official distribution origin and a trusted Minisign verifier. No paid service or top-up is required or authorized.

### 6.4 Platform-custody follow-up

No physical Android, iOS/iPadOS, Windows, macOS, or Linux device test session or signed AEGIS platform artifact was available in this execution context. No device/provider operation was attempted. Therefore all five platform custody rows remain NOT VERIFIED. Emulator or CI adapter results, if later obtained, must remain explicitly classified as non-hardware evidence.

**Gate result: OPEN — BLOCKED BY MISSING PHYSICAL-DEVICE / PLATFORM EVIDENCE.** To close it, collect the per-platform evidence package defined in Section 3 from actual supported environments, or explicitly remove an unevidenced platform from v1 scope. No vault key, recovery code, or real vault operation is to be created as part of evidence collection.

### 6.5 Current gate summary

| Gate | Current status | Verified closure |
|---|---|---|
| Dependency provenance | OPEN — artifact bytes unavailable; signature and digest not verified | NO |
| Platform custody | OPEN — no physical-device/platform evidence | NO |

Owner acceptance of ADR v1.1 does not waive either gate. Implementation remains blocked and real vault operations remain unauthorized.


## 7. Continuation attempt — 2026-11-29

### 7.1 Network acquisition retry

A further direct HTTPS download was attempted from the official distribution origin for:

`https://download.libsodium.org/libsodium/releases/libsodium-1.0.22-stable.tar.gz`

The available execution environment's file-download operation returned `download failed`. No archive file was produced. The matching signature was not acquired, and no Minisign verification or SHA-256 calculation could be performed. This confirms that the currently available execution environment is still not a working network-capable verification host; it must not be described as one.

The live official release index and installation documentation remain useful for confirming the advertised artifact name, listed size, signature naming, and verification key, but are not cryptographic evidence for the artifact bytes. The official distribution README states that stable tarballs are regularly updated copies and recommends signature verification; for a durable pin, it recommends pinning the relevant stable-branch revision. These release semantics reinforce the requirement to preserve exact bytes and an immutable source revision together.

No GitHub Actions workflow was dispatched or created as a workaround. No paid runner, paid browser automation, proxy, top-up, or other metered service was used. No dependency was added or integrated.

**Dependency gate remains OPEN.** The next acceptable execution must occur on a genuinely network-capable, no-cost environment that can retrieve both official files and run a trusted Minisign verifier. Preserve raw command output, tool version, exit code, archive byte length, SHA-256, and source retrieval time. If no such environment is available, report the blocker rather than downgrade verification.

### 7.2 Physical-device custody collection attempt

No physical device was connected to this session, and no AEGIS device-test build or platform custody harness was made available. Therefore no Android Keystore, Apple Keychain/Secure Enclave, Windows DPAPI, macOS Keychain, or Linux Secret Service operation could be exercised or observed. No hardware attestation, key properties, device logs, or two-device encrypted-backup restore evidence was generated.

This is an access/evidence limitation, not a test pass or platform failure. No real vault key, recovery code, or vault operation was created or exercised.

**Platform-custody gate remains OPEN.** Collection requires access to actual physical devices for every platform retained in the v1 support matrix, plus a test-only AEGIS build that exercises the platform custody adapter without creating or operating a real vault. Each test run must identify the exact source/build SHA and test artifact hash. The required per-platform evidence schema and negative-test list in Section 3 remain mandatory. A test-only harness must not persist or expose key material and must not be treated as authorization for real vault operations.

### 7.3 Updated status

| Gate | Latest action | Result |
|---|---|---|
| Dependency provenance | Direct HTTPS archive download retried | FAILED — no bytes acquired; signature and digest not verified |
| Physical-device custody | Checked available execution/device access | BLOCKED — no physical device or test build attached |
| Vault-operation implementation | Not started | NOT AUTHORIZED |
| Merge/deployment | Not performed | NOT AUTHORIZED |

The two evidence gates remain unresolved. Owner acceptance of ADR v1.1 remains valid as an architectural decision only and does not waive these blockers.
