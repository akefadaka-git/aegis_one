# AEGIS ONE — Vault Cryptographic Design and Platform-Custody Decision Record

**ID:** AEGIS-VAULT-CRYPTO-ADR-001  
**Version:** 1.1  
**Date:** 2026-11-29  
**Status:** PROPOSED FOR OWNER ACCEPTANCE; DEPENDENCY PROVENANCE AND PLATFORM CUSTODY EVIDENCE-CONDITIONAL; IMPLEMENTATION NOT AUTHORIZED  
**Repository:** `akefadaka-git/aegis_one`  
**Branch:** `docs/a1-baseline-a2-reconciliation`  
**Scope:** Personal vault cryptographic architecture, recovery, encrypted backup, and platform key custody  
**Supersedes:** Informal A3.08 follow-up design notes only; does not alter the accepted A3.08 scaffold. Evidence disposition: [AEGIS-VAULT-CRYPTO-EVIDENCE-001](AEGIS-VAULT-CRYPTO-EVIDENCE-001.md).

## 1. Decision summary

This record establishes the proposed cryptographic baseline for a future Personal vault implementation. It is a design artifact, not authorization to add a cryptographic dependency, generate keys, implement vault operations, enroll a device, or process real user data.

The design is based on these decisions:

1. Generate a random 256-bit vault data-encryption key (DEK) locally using the operating system cryptographically secure random-number generator (CSPRNG), reached through the vetted cryptographic library.
2. Encrypt vault records using libsodium XChaCha20-Poly1305-IETF AEAD. Use a fresh 192-bit nonce for each encryption under a given key and authenticate the vault/record/version metadata as associated data.
3. Create two independent DEK wrappers: a device-local wrapper protected by that platform's native custody facility, and a recovery wrapper protected by a key derived from the user's recovery code.
4. Generate the recovery code as 32 uniformly random bytes (256 bits). It is user-owned and is never selected by the user, transmitted to the service, or stored in plaintext.
5. Because this recovery code is uniformly random and has 256 bits of entropy, **do not use Argon2id, PBKDF2, scrypt, or another password-stretching KDF on it**. Derive the recovery wrapping key with keyed BLAKE2b through libsodium's `crypto_generichash`, with explicit domain separation and a per-vault random salt. Password KDFs are for low-entropy human-chosen secrets; adding their latency here does not improve the entropy of this random code.
6. The selected cryptographic implementation candidate is **libsodium 1.0.22-stable**, upstream `jedisct1/libsodium`, ISC-licensed. The exact signed source archive and platform binaries must be pinned by SHA-256 and verified before dependency adoption. No library has been added by this record.
7. Native key custody is platform-specific and capability-gated. No platform is assumed to provide equivalent hardware protection. A missing, locked, unsupported, or unverified custody provider disables device-local unlock; it does not trigger a plaintext or weaker silent fallback.
8. No operator recovery, support override, enterprise escrow, server-side key reconstruction, or Enterprise access to Personal vault keys exists.

The design intentionally separates **cryptographic algorithms selected for the design** from **platform claims that still require real-device/runtime evidence**.

## 2. Binding ownership and security invariants

- The recovery secret is generated randomly, has 256 bits of entropy, and is controlled exclusively by the user.
- The user must be shown the recovery code once during setup, must confirm successful capture, and must be told that loss of the code plus loss of all authorized devices means permanent data loss.
- No operator, support employee, administrator, family guardian, Enterprise tenant, IROKA agent, or service process may recover, reset, substitute, reconstruct, escrow, or override the recovery code or Personal vault DEK.
- Enterprise management cannot read, export, escrow, wrap, or decrypt Personal vault keys or payloads.
- The service may store ciphertext and non-secret versioned cryptographic metadata only. It never receives plaintext recovery codes, unwrapped DEKs, or plaintext vault content.
- Shared Kotlin domain/UI code must not expose raw keys to UI state, logs, crash reports, IPC diagnostics, analytics, IROKA, or general application services. Cryptographic operations and key use are confined to a narrow native cryptographic boundary.
- No custom cryptographic primitive, random generator, cipher mode, KDF, or signature scheme is permitted.
- Unknown or unverified capabilities fail closed. No claim of StrongBox, Secure Enclave, TPM, verified boot, hardware attestation, or tamper resistance may be inferred from a model name or OS version.
- VPN keys, account credentials, audit keys, identity keys, policy-signing keys, and Personal vault keys are separate key domains.

## 3. Cryptographic suite and library provenance

### 3.1 Selected algorithms

| Purpose | Selection | Parameters |
|---|---|---|
| Random generation | libsodium `randombytes_buf`, backed by platform entropy sources | 32-byte DEK; 32-byte recovery code; 32-byte salts; 24-byte AEAD nonces |
| Vault record encryption | XChaCha20-Poly1305-IETF AEAD | 256-bit key; 192-bit nonce; 128-bit authentication tag |
| Recovery wrapping-key derivation | Keyed BLAKE2b via `crypto_generichash` | 32-byte recovery-code key; 32-byte output; 32-byte random salt; fixed domain-separated input |
| Device wrapper | Native platform primitive, followed by authenticated wrapping | Platform-specific; see Section 8 |
| Hash/integrity of non-secret metadata | BLAKE2b or SHA-256 only where required by an external protocol | Not a substitute for AEAD authentication |

Use XChaCha20-Poly1305 for independently encrypted records and wrapped DEKs. Its 192-bit nonce makes random nonce generation practical and is explicitly supported by libsodium. Do not mix algorithm identifiers or silently substitute a different suite when a platform lacks support. [libsodium XChaCha20-Poly1305 documentation](https://doc.libsodium.org/secret-key_cryptography/aead/chacha20-poly1305)

For streaming objects, a future implementation may use libsodium `crypto_secretstream_xchacha20poly1305`, which supplies authenticated message framing and rekey tags. That is a separate format decision; it must not be mixed with the record AEAD format without a distinct suite identifier. [libsodium secretstream documentation](https://doc.libsodium.org/secret-key_cryptography/secretstream)

### 3.2 Recovery KDF — exact parameters

The recovery code is already uniformly random at 256 bits. A password-hardening KDF is therefore not selected. In particular, the earlier informal Argon2id suggestion is withdrawn for this recovery-code design.

Derive the recovery wrapping key as follows:

- Primitive: keyed BLAKE2b using libsodium `crypto_generichash`.
- Key: the exact 32 raw bytes decoded from the recovery code.
- Output: exactly 32 bytes.
- Salt: a new 32-byte CSPRNG-generated salt for each recovery wrapper.
- Input, in exact byte order:
  1. ASCII domain label `AEGIS-VAULT-RECOVERY-KEK-v1\0`
  2. 16-byte vault identifier
  3. 32-byte recovery salt
  4. 32-bit unsigned big-endian recovery-key epoch.
- No Unicode normalization, locale conversion, trimming, or NUL termination of the recovery-code bytes is performed.
- The salt, vault identifier, epoch, and algorithm identifier are stored in the public recovery-wrapper header.
- The output is used only as the recovery wrapping key and is zeroized as soon as the wrapping/unwrapping operation completes, to the extent supported by the native implementation/runtime.

This is a keyed PRF-style derivation for domain-separated key derivation from a high-entropy random secret; it is not a password KDF. It must be covered by fixed cross-platform test vectors and independent cryptographic review before implementation acceptance.

### 3.3 Library and source provenance

**Selected candidate:** libsodium **1.0.22-stable**.

- Upstream project: [jedisct1/libsodium](https://github.com/jedisct1/libsodium)
- Official distribution: [libsodium release directory](https://download.libsodium.org/libsodium/releases/)
- Official stable source archive name: `libsodium-1.0.22-stable.tar.gz`
- Stable archive listing date observed for this record: 2026-11-26.
- License: ISC; the exact shipped license text must be retained in the application notices and SBOM.
- Upstream integrity mechanism: Minisign signatures. The official installation documentation publishes the verification key:
  `RWQf6LRCGA9i53mlYecO4IzT51TGPpvWucNSCh1CBM0QTaLn73Y7GFO3`
- Official installation guidance distinguishes immutable point releases from stable archives. Stable archives include compatible bug/security fixes and are updated; therefore the exact archive bytes must be frozen by SHA-256 in the dependency evidence ledger at adoption time. Never depend on a moving `LATEST` URL in a reproducible build.

**Provenance status:** upstream identity, candidate version, license, distribution source and signature-verification mechanism are identified. The official release index lists the 1.0.22-stable source archive and matching Minisign file, but the exact archive SHA-256 and successful local signature-verification output have **not** been captured. Compiler/build recipes, per-target binary hashes, SBOM and vulnerability review are also outstanding. See [AEGIS-VAULT-CRYPTO-EVIDENCE-001](AEGIS-VAULT-CRYPTO-EVIDENCE-001.md) for the artifact-by-artifact ledger and exact closure criteria. The library is a candidate only; do not report it as integrated or verified.

**Integration boundary:** use the upstream C API through minimal, reviewed platform FFI shims. Do not introduce an unverified third-party Kotlin wrapper as a cryptographic authority. Build or obtain separately verifiable native artifacts for Android ABIs, iOS device/simulator architectures, Windows, macOS and supported Linux architectures. Each binary must be traceable to the pinned signed source archive and build toolchain. No custom crypto implementation is permitted in the shim.

### 3.4 Dependency acceptance checks

Before implementation can consume libsodium:

1. Download the exact official `1.0.22-stable` archive and its `.minisig` file from the official release directory.
2. Verify the signature using the published Minisign public key; retain the command, tool version and successful output.
3. Record the archive SHA-256 and immutable archive name in the repository dependency ledger.
4. Build each supported target from the pinned source and pinned compiler/toolchain, or use an upstream-supplied artifact only when its signature and provenance are independently verified.
5. Record each binary hash, architecture, compiler flags, build recipe, license and SBOM component.
6. Run upstream test vectors plus AEGIS known-answer, negative, malformed-input, nonce, cross-platform and fuzz tests.
7. Review current advisories and license obligations at the time of adoption.
8. Fail CI if a binary cannot be tied to the pinned source/build evidence.

## 4. Recovery-code encoding and ceremony

### 4.1 Encoding

- Generate exactly 32 random bytes (256 bits).
- Encode the bytes using RFC 4648 Base32 alphabet `ABCDEFGHIJKLMNOPQRSTUVWXYZ234567`, without padding.
- The encoded payload is exactly 52 Base32 characters. The unused low-order padding bits in the final symbol must be zero; reject non-canonical encodings.
- Compute CRC-10/ATM over the 32 raw bytes (width 10, polynomial `0x233`, init `0x000`, refin=false, refout=false, xorout `0x000`). Encode the 10-bit checksum as two Base32 characters.
- Display 54 characters in six groups of nine, separated by hyphens. The hyphens are presentation-only and are removed before decoding.
- Accept upper- or lower-case input; reject whitespace inside a group, characters outside the Base32 alphabet, incorrect length, non-zero padding bits, or checksum mismatch.
- The checksum detects transcription errors only. It is not authentication, does not add entropy, and must never be described as a security control.
- Never log, copy to clipboard automatically, include in telemetry, place in crash reports, or transmit the code to a server.

### 4.2 Setup and replacement ceremony

1. Generate the code on the user's device from the CSPRNG.
2. Display it only in a dedicated protected setup screen; obscure it when the app is backgrounded and exclude it from screenshots where the OS supports that control.
3. Explain that the code is the only recovery path if every authorized device is lost.
4. Require the user to re-enter selected groups or the entire code to verify that the user captured it correctly.
5. Do not mark recovery as configured until the recovery-wrapped DEK has been created, authenticated-decryption has been tested locally, and the confirmation ceremony succeeds.
6. Erase transient code buffers after setup, subject to documented runtime limitations. Do not claim guaranteed zeroization from a managed runtime.
7. Provide a user-initiated replacement ceremony requiring either an already authorized unlocked device or the current recovery code. Generate a new random code; never derive a replacement from the old code or account credentials.

## 5. Key hierarchy and wrapping model

### 5.1 Key inventory

| Key | Generation / ownership | Purpose | Export/storage rule |
|---|---|---|---|
| Vault DEK | 32 random bytes generated locally | Encrypts Personal vault records | Never uploaded or stored plaintext; only wrapped forms persist |
| Recovery code | 32 random bytes; user exclusively controls it | Root secret for recovery wrapper | Shown once; never stored or transmitted in plaintext |
| Recovery KEK | Derived from recovery code using Section 3.2 | Wraps the DEK for portable recovery | Transient only; never persisted |
| Device wrapping key | Generated by the platform-native custody provider | Wraps the DEK for device-local unlock | Non-exportable where the OS supports it; platform evidence required |
| Per-record nonce | 24 random bytes per encryption operation | XChaCha20-Poly1305 nonce | Stored with ciphertext; never reused under the same DEK |
| Recovery salt | 32 random bytes per recovery wrapper | Domain-separated recovery derivation | Public metadata; stored with wrapper |
| Vault identifier | 16 random bytes | Stable opaque vault identity and AAD binding | Non-secret; not an account identifier |

### 5.2 Hierarchy

```text
User-generated 256-bit recovery code
              |
              | keyed BLAKE2b, Section 3.2
              v
      Recovery wrapping key (KEK)
              |
              | XChaCha20-Poly1305-IETF
              v
       Wrapped vault DEK  <--------------------------+
              ^                                       |
              | XChaCha20-Poly1305-IETF               |
      Device wrapping key                             |
              ^                                       |
              |                                       |
    OS-native secure custody                          |
                                                      |
      Random 256-bit vault DEK -----------------------+
              |
              | XChaCha20-Poly1305-IETF
              v
       Encrypted vault records
```

The diagram represents two independent wrappers of the same DEK. The recovery wrapper is portable and may be included in an encrypted backup. The device wrapper is device-specific and is not a substitute for the recovery wrapper. A server receives only ciphertext, wrapper records and public metadata.

### 5.3 Authenticated metadata

Every encrypted record must authenticate, as AEAD associated data, at least: format version, suite identifier, vault identifier, opaque record identifier, record type, key epoch and any schema version that changes interpretation. The recovery wrapper must authenticate its own format version, suite identifier, vault identifier, recovery salt, recovery-key epoch and wrapper purpose.

Reject unknown versions, duplicate fields, truncated data, oversized lengths, invalid identifiers, unsupported suites and inconsistent epochs before decryption. Never attempt a weaker suite as fallback.

### 5.4 Nonce and key lifecycle

- Use libsodium's CSPRNG for all DEKs, recovery codes, salts and nonces.
- Generate a fresh 24-byte nonce for each XChaCha20-Poly1305 encryption under a DEK. Store the nonce with its ciphertext.
- Never reset or clone a nonce generator state across restored devices. Random nonce generation is selected because XChaCha20-Poly1305 has a 192-bit nonce and libsodium documents random nonces as safe for this construction.
- Maintain a per-key encryption counter and rotate the DEK before any implementation-defined conservative usage ceiling; the exact ceiling must be set by the implementation security review and documented with the format.
- On DEK rotation, re-encrypt all live records and create new device and recovery wrappers. Keep old backups/ciphertext behavior explicit; rotation cannot revoke copies already exfiltrated by an attacker.
- Do not reuse a DEK across vaults, users, Personal/Family/Enterprise domains, environments, or test fixtures.

## 6. Backup, synchronization and device migration

- Backups contain encrypted records, the recovery-wrapped DEK, salts, nonces, authenticated headers, format/suite identifiers and non-secret manifests only.
- Backups must never contain a device-local wrapper, plaintext DEK, plaintext recovery code, platform private key, or platform credential.
- The service stores and synchronizes opaque ciphertext only. It cannot decrypt, rewrap, validate the recovery code, or reset the vault.
- Restore on a new device requires the user to enter the recovery code locally. The new device derives the recovery KEK, authenticates and unwraps the DEK, then creates a new device-local wrapper using its own native custody provider.
- Restore must verify every authenticated record before making the vault available. A partial restore remains quarantined and unavailable; do not expose partially authenticated content as valid.
- A device without a verified local custody mechanism may use an explicitly approved, user-mediated session only if a future platform-specific design proves an acceptable alternative. No plaintext key-file fallback is allowed.
- Cloud backup is not enabled by this record. Any future provider, retention, synchronization or cross-border data-processing decision requires separate approval and privacy/legal assessment.

## 7. Recovery and failure semantics

| Condition | Required behavior |
|---|---|
| Correct recovery code and intact authenticated wrapper | Derive KEK, authenticate and unwrap DEK; create new device wrapper; verify records before unlock |
| Wrong recovery code | Generic recovery failure; no indication of which metadata or cryptographic check failed; no partial plaintext release |
| Checksum/encoding error | Reject before KDF/unwrap; ask user to re-enter; do not persist the input |
| Missing recovery code and no authorized device | Permanently unrecoverable; no operator, support, Enterprise or server override |
| Recovery wrapper missing/corrupt | Recovery unavailable; restore from another intact backup if available; do not reconstruct keys |
| AEAD authentication failure | Treat record/wrapper as corrupt or tampered; quarantine; never return unauthenticated plaintext |
| Unsupported/unknown suite or format | Fail closed; require a separately reviewed migration tool; no downgrade |
| Platform key locked or user authentication unavailable | Keep vault locked; request the OS-supported authentication flow; do not bypass it |
| Platform key deleted, invalidated or hardware unavailable | Device wrapper unusable; recovery code is required to restore on a supported device |
| Device lost or stolen | Revoke its account/session authorization where possible; do not claim remote cryptographic erasure; rotate DEK after recovery if compromise is plausible |
| Recovery code replacement | Require old code or an already authorized unlocked device; generate new code and wrapper; verify new wrapper before atomic commit |
| Recovery code suspected exposed | Treat the old code as compromised; with an authorized device, rotate DEK, re-encrypt records and issue a new recovery code; old copies/backups remain exposed if attacker retained them |
| Interrupted rotation/recovery | Use transactional staging and atomic commit; retain old valid state until new wrappers and records are fully verified; never leave a half-committed vault marked usable |
| Storage full, permission denied, OS service unavailable | Abort without plaintext fallback; preserve last valid ciphertext and wrapper |
| Memory pressure/process termination | Leave vault locked; recover only from a complete authenticated state; do not persist transient plaintext keys |
| User loses recovery code but retains an authorized device | Permit user-initiated replacement after local reauthentication; generate a new random code; optionally rotate DEK to invalidate old recovery material |
| All devices and recovery code lost | Permanent data loss is the intended security consequence; no hidden recovery path |

Do not use irreversible account lockout as a substitute for cryptographic strength. A 256-bit uniformly random recovery code is not realistically brute-forceable; local rate limiting may reduce abuse but must not create a remote denial-of-service mechanism. Recovery attempts must not be sent to a server with the code or a derived key.

## 8. Platform custody decision and evidence

The selected native mechanism protects only the device-local DEK wrapper. It does not change the recovery wrapper or user ownership. All platform rows below are **API-level design selections**, not verified device capability claims.

| Platform | Proposed device-local custody | Evidence and limits | Current status |
|---|---|---|---|
| Android | Android Keystore AES-256-GCM wrapping key; request StrongBox only when supported and verified | Android Keystore can keep key material non-exportable; attestation exposes security level (Software, TEE, StrongBox). Actual key security level, boot state, auth binding and device support must be checked at runtime. | API documented; no AEGIS device/runtime evidence |
| iOS/iPadOS | Keychain-protected item and, where supported, Secure Enclave P-256 ECDH private key; derive a wrapping key and perform AEAD outside the enclave | Secure Enclave supports P-256 signing/ECDH, not arbitrary imported symmetric DEKs. It cannot encode pre-existing keys. Keychain accessibility and user-presence policy must be chosen for recovery/lifecycle requirements. | API documented; no AEGIS device/runtime evidence |
| Windows | DPAPI CurrentUser protection for the device-local DEK wrapper; optional CNG/TPM provider only after provider properties are verified | DPAPI normally binds protected data to the same user and computer. Administrator password reset and profile migration can affect recoverability. Do not use LocalMachine scope for Personal vault. | API documented; no AEGIS machine evidence |
| macOS | Keychain-protected wrapper; optional Secure Enclave P-256 ECDH key where supported | Secure Enclave hardware support varies; only supported P-256 operations are available. Keychain access control, app signing and entitlements must be validated. | API documented; no AEGIS Mac evidence |
| Linux | Secret Service API user-session collection for a random device-local wrapping secret; no claim of hardware backing | Secret Service is a desktop-session service and may be locked/unavailable; service metadata may be visible. Do not use the draft transfer algorithm as a vault cipher. If service unavailable, device-local unlock is unavailable. | API documented as draft; no distro/runtime evidence |

### 8.1 Android

Use Android Keystore-generated AES-256-GCM key material to wrap the DEK. Set user-authentication requirements according to an explicit usability/security decision; do not assume biometric enrollment or device credential availability. Query actual key properties and security level. StrongBox is optional; a TEE-backed key is not StrongBox. Do not infer Knox, StrongBox, verified boot or attestation from handset model or Android version. The user's previously reported handset information is not runtime verification and must not be used as such.

### 8.2 iOS and iPadOS

Use a Keychain-protected per-installation P-256 ECDH private key. Where Secure Enclave is supported and the required access-control semantics are met, generate the private key in Secure Enclave. Use ECDH plus HKDF-SHA-256 (RFC 5869) with a domain-separated context to derive a transient wrapping key, then use the selected AEAD to wrap the DEK. The Secure Enclave private key never leaves the enclave; do not claim that it stores or directly encrypts arbitrary pre-existing symmetric DEKs. On unsupported devices, mark hardware custody unavailable rather than silently upgrading a software key to hardware-backed status.

### 8.3 Windows

Use DPAPI with current-user scope for the device-local wrapper. Do not use machine scope. DPAPI's documented same-user/same-computer behavior means device migration is handled by the independent recovery wrapper, not by assuming DPAPI portability. A future CNG/TPM path must identify the actual Key Storage Provider and verify whether keys are hardware-backed; CNG availability alone is not TPM evidence.

### 8.4 macOS

Use Keychain for protected metadata and a per-installation P-256 ECDH key, using Secure Enclave only when the machine supports the required operation. Apply least-privilege access groups and app signing/entitlement controls. No claim of Secure Enclave support is made for all Macs. A missing Secure Enclave does not authorize a plaintext key file.

### 8.5 Linux

Use the Secret Service API only when an unlocked user-session service is available and its behavior has been tested on the supported distribution. Store a device-local wrapping secret as a Secret Service item; do not store the DEK in a normal config file. Secret Service is not equivalent to a hardware security module, and some session transfer modes may expose plaintext to the client process. If the service is absent or locked, local auto-unlock is unavailable. A future TPM2 path requires its own TPM provisioning, PCR policy, recovery and cross-distribution assessment.

### 8.6 Platform verification evidence still required

Before any platform can be labelled VERIFIED, collect on supported physical devices/OS versions:

- exact OS build, hardware model and security patch;
- API/provider selected and actual security level;
- key generation and use results, non-exportability evidence and attestation chain where available;
- user-authentication binding, lock/unlock, reboot, OS upgrade and biometric-change behavior;
- backup/restore, device migration, key invalidation and secure deletion behavior;
- negative tests for unavailable provider, unsupported hardware, locked service, revoked permission and corrupted metadata;
- recovery on a second physical device without exposing keys to a server;
- exact test source SHA, toolchain, run IDs, logs and artifact hashes.

No such AEGIS platform-custody evidence is included in this ADR.

## 9. Threat model and explicit limitations

The design aims to protect encrypted vault data at rest, backups and server-held ciphertext against a service operator, Enterprise administrator, stolen backup, and offline attacker who does not possess the recovery code or an authorized unlocked device.

It does not guarantee confidentiality after compromise of an unlocked endpoint, malicious OS/kernel, keylogger, screen capture, memory disclosure while the vault is open, coercion, or compromise of a user's recovery code. A device-native wrapper cannot protect data from an attacker controlling the authorized OS while the vault is unlocked.

Revoking an account/device session does not erase a DEK or plaintext already copied by an offline/lost device. Rotating the DEK protects future data only after all live data has been re-encrypted; previously exfiltrated ciphertext remains decryptable if the attacker retained its old DEK or recovery material.

The recovery code is a bearer secret. Anyone who obtains it and a valid recovery wrapper/backup can recover the vault. User education, secure display, no telemetry, and clear permanent-loss warnings are mandatory.

## 10. Required conformance tests before implementation acceptance

1. CSPRNG generation yields exactly 32 bytes for DEK, recovery code and salt; deterministic fixtures are test-only.
2. Recovery-code encoding/decoding round-trips all 256 bits; invalid alphabet, length, padding and checksum are rejected.
3. Cross-platform keyed-BLAKE2b derivation matches frozen known-answer vectors for every supported target.
4. Recovery KEK changes when any of vault ID, salt, key epoch, recovery code or domain label changes.
5. A wrong recovery code never unwraps a DEK; no partial plaintext is released.
6. XChaCha20-Poly1305 round-trips and rejects modified ciphertext, nonce, tag and AAD.
7. Nonce generation is CSPRNG-backed and no nonce is reused under the same DEK in stress tests; no production deterministic nonce fixture.
8. Each platform adapter proves that a device wrapper cannot be exported as raw key material where the API claims non-exportability.
9. No platform fallback writes plaintext DEKs, recovery codes or vault content to disk, logs, clipboard, analytics or service payloads.
10. Backup restore works on a second device using only the recovery code and encrypted backup; server has no decryption capability.
11. Device loss, code loss, invalidated key, locked keychain, unsupported OS, corrupt wrapper, partial backup and interrupted rotation all fail closed as specified.
12. DEK rotation, recovery-code replacement and atomic rollback preserve either the old fully valid state or the new fully valid state; never mark a partial state usable.
13. Fuzz parsers for all envelope/header fields, size bounds, duplicate fields, integer overflow and version downgrade.
14. Run official libsodium tests, AEGIS cross-platform known-answer vectors, memory-safety/static-analysis checks and independent cryptographic review before any release gate.

## 11. Open gates and approval boundary

| Gate | Status |
|---|---|
| User-generated 256-bit recovery code; no operator recovery; no Enterprise escrow | BINDING |
| XChaCha20-Poly1305-IETF and keyed-BLAKE2b design | PROPOSED DESIGN SELECTION |
| libsodium 1.0.22-stable candidate and ISC license | PROVENANCE IDENTIFIED; exact archive/binary hashes and signature verification outstanding |
| Recovery encoding and checksum | SPECIFIED; needs test vectors and usability review |
| DEK hierarchy and wrapper model | SPECIFIED; needs independent cryptographic review |
| Android/iOS/Windows/macOS/Linux custody adapters | API-level selections only; runtime evidence outstanding |
| Backup/synchronization provider and legal/privacy model | NOT SELECTED |
| Format migration and key rotation implementation | NOT IMPLEMENTED |
| A3.09 Direct Boot | CONDITIONAL; not authorized by this ADR |
| A3.10 Family/Enterprise | CONDITIONAL; not authorized by this ADR |
| Real vault operations | NOT AUTHORIZED |
| Production keys, real user data, deployment | NOT AUTHORIZED |

**Next gate:** present this proposed architecture to the owner for acceptance with explicit acknowledgement that dependency provenance and platform custody remain evidence blockers. The companion evidence record closes the assessment/disposition, not the underlying verification. Before any real vault implementation, verify the exact signed source artifact and all target builds, and collect platform-specific physical-device/runtime custody evidence (or explicitly remove unsupported platforms from v1 scope). Any implementation requires separate authorization and a bounded A3 workstream; do not modify the A3.08 scaffold opportunistically.

**No implementation, dependency addition, key generation, device enrollment, production mutation, merge, release or deployment is authorized by this document.**


## 12. Normative and platform references

The following upstream specifications and platform documents inform the design. Availability of an API is not evidence that a particular device or build supports it.

1. [RFC 4648 — Base-N Encodings](https://www.rfc-editor.org/rfc/rfc4648.html): Base32 alphabet and canonical padding rules.
2. [RFC 7693 — The BLAKE2 Cryptographic Hash and MAC](https://www.rfc-editor.org/rfc/rfc7693.html): BLAKE2b construction.
3. [RFC 9106 — Argon2](https://www.rfc-editor.org/rfc/rfc9106.html): password-KDF parameter guidance; cited to explain why Argon2id is not selected for a uniformly random 256-bit recovery code.
4. [libsodium installation and integrity checking](https://doc.libsodium.org/installation): release provenance, stable-release model, Minisign verification key and archive verification procedure.
5. [libsodium generic hashing](https://doc.libsodium.org/hashing/generic_hashing): keyed BLAKE2b API and PRF behavior.
6. [libsodium key derivation](https://doc.libsodium.org/key_derivation): BLAKE2b-based domain-separated subkey derivation API.
7. [libsodium XChaCha20-Poly1305](https://doc.libsodium.org/secret-key_cryptography/aead/chacha20-poly1305): AEAD API and 192-bit nonce construction.
8. [libsodium secretstream](https://doc.libsodium.org/secret-key_cryptography/secretstream): authenticated streaming and rekey support.
9. [Android Keystore system](https://developer.android.com/privacy-and-security/keystore): Android key storage and non-exportability model.
10. [Android key and ID attestation](https://source.android.com/docs/security/features/keystore/attestation): attested security levels and hardware-enforced properties.
11. [Apple — Protecting keys with the Secure Enclave](https://developer.apple.com/documentation/security/protecting-keys-with-the-secure-enclave): supported P-256 operations, hardware limits and inability to import arbitrary pre-existing keys.
12. [Microsoft — CryptProtectData](https://learn.microsoft.com/en-us/windows/win32/api/dpapi/nf-dpapi-cryptprotectdata): DPAPI user/machine binding and behavior.
13. [Microsoft — CNG Key Storage Providers](https://learn.microsoft.com/en-us/windows/win32/seccertenroll/cng-key-storage-providers): Windows key storage provider model.
14. [freedesktop.org — Secret Service API](https://specifications.freedesktop.org/secret-service/latest/): Linux desktop-session secret storage API; draft status and service-dependent behavior.
15. [RFC 5869 — HMAC-based Extract-and-Expand Key Derivation Function (HKDF)](https://www.rfc-editor.org/rfc/rfc5869.html): referenced only for the optional native ECDH-derived wrapping-key step on Apple platforms.

