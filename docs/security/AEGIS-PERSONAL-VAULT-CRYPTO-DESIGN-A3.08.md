# AEGIS ONE — Personal Vault Cryptographic Design Gate

**Workstream:** A3.08 — Personal vault  
**Status:** APPROVED FOR A3 IMPLEMENTATION — 2026-11-30  
**Scope:** Android consumer-mode Personal vault only  
**Security invariants:** user-controlled recovery; no operator recovery; no enterprise escrow; no cross-mode key sharing.

## 1. Authorization boundary

The controlling A3 roadmap keeps production vault cryptography behind a feature-specific design gate. The user approved this design on 2026-11-30. A3 implementation and automated verification are authorized. Production activation remains disabled until implementation and verification pass; merge, release signing and deployment remain separately gated.

The earlier UI scaffold remains explicitly inactive. The implementation must not report the vault as available until this design is approved, implemented, independently reviewed and tested.

## 2. Security goals and exclusions

Goals:
- Confidentiality and integrity of user-selected Personal vault data at rest.
- Recovery after loss or invalidation of the local Android Keystore wrapping key, using only the user's recovery secret.
- Encrypted export/import without exposing plaintext or raw key material.
- Fail-closed behavior on wrong recovery secret, corrupted metadata, tampering, unsupported crypto, or invalid envelope version.

Excluded from v1:
- Operator or support-agent recovery.
- Enterprise escrow, guardian recovery, shared family keys, or administrator access.
- Cloud sync, remote key custody, remote unlock, or remote wipe.
- Claims of protection against a compromised Android kernel, rooted device, memory inspection, or malicious accessibility/overlay tooling.
- Biometric gating until a separate Android authentication and key-invalidation decision is approved.

## 3. Proposed cryptographic construction

| Purpose | Proposed primitive | Parameters |
|---|---|---|
| Data-encryption key (DEK) | CSPRNG | 32 random bytes per vault |
| Payload encryption | AES-256-GCM | 12-byte unique nonce; 128-bit authentication tag |
| Device wrapping key | Android Keystore AES key | AES-256-GCM; non-exportable; generated per vault alias |
| Recovery secret | CSPRNG | 32 random bytes (256-bit entropy), displayed once |
| Recovery-key derivation | HKDF-SHA-256 | 16-byte random salt; fixed domain-separated info string and version |
| Recovery DEK wrapping | AES-256-GCM | 12-byte unique nonce; 128-bit authentication tag |
| Envelope integrity | AEAD authentication | AAD binds vault ID, format version, record ID, key purpose and algorithm identifiers |

Use only platform/JCA primitives and a reviewed HKDF implementation or a vetted, permissively licensed library. Do not implement AES, GCM, SHA-256 or HMAC primitives manually.

A high-entropy random recovery code does not require a password-strength KDF. HKDF is proposed to derive a purpose-specific recovery wrapping key from the random secret and envelope salt. A password or user-chosen PIN must never be substituted for the recovery code.

## 4. Key hierarchy

1. Generate a random 256-bit DEK for the vault.
2. Encrypt each payload using the DEK and AES-256-GCM.
3. Wrap the DEK with a per-vault Android Keystore AES key.
4. Independently derive a recovery wrapping key from the user's random 256-bit recovery secret using HKDF-SHA-256.
5. Wrap the same DEK with the recovery wrapping key.
6. Persist only encrypted payloads, nonces, salts, wrapped DEK envelopes, format/version metadata and non-sensitive identifiers.
7. Never persist the recovery secret, derived recovery key or plaintext DEK.

The Android Keystore key must be non-exportable. Record and display its observed security level where the API supports it. Do not infer StrongBox or hardware backing from successful key generation.

## 5. Recovery and transfer

- Generate the recovery code with SecureRandom; show it once at vault creation.
- The user must store the code separately from the encrypted vault export.
- Export contains ciphertext and wrapped keys only.
- Import requires the encrypted export plus the user's recovery code.
- Recovery authenticates and unwraps the DEK, then creates a fresh device-local wrapping key and re-wraps the DEK.
- Wrong code or failed authentication must not replace an existing vault.
- Import must validate the entire envelope and decrypt/authenticate all required records before atomically replacing existing state.
- No network service or operator receives the recovery code.
- Loss of both the encrypted export and the user's recovery code is unrecoverable by design.

## 6. Nonce, AAD and format rules

- Generate a fresh 96-bit nonce with a cryptographically secure random generator for every AES-GCM operation under a given key.
- Never reuse a nonce with the same key.
- Include format version, vault identifier, record identifier, purpose and algorithm identifiers in canonical AAD.
- Reject unknown versions, duplicate/ambiguous fields, truncated records, oversized lengths and trailing data.
- Use bounded streaming reads and writes; cap each user-selected object and total vault size.
- Use atomic replacement; preserve the prior valid envelope until the replacement is fully written and authenticated.
- Detect rollback using a monotonic authenticated generation counter where supported; document the limits of app-private local storage against a compromised OS.

## 7. Android Keystore and device invalidation

- Use Android Keystore AES keys with randomized encryption required.
- Do not require StrongBox; detect it and report availability separately.
- Detect key invalidation/unavailability. Never silently downgrade to a plaintext or software-stored key.
- Recovery using the user-held secret is the only v1 recovery path.
- Re-wrap under a newly generated device key after recovery.
- Device lock, biometric authentication, user-authentication-bound keys and Direct Boot are separate design gates.

## 8. Data handling and privacy

- No plaintext vault payload in logs, analytics, notifications, clipboard, recent-app preview, cache or crash metadata.
- Clear mutable plaintext/key buffers on a best-effort basis after use; acknowledge that managed-runtime strings and OS memory cannot be reliably zeroized.
- Avoid retaining decrypted content in long-lived Activity/View state.
- Require explicit confirmation for export, import replacement and deletion.
- Deletion must distinguish encrypted file removal, local Keystore alias deletion and exported backup copies.
- Never log recovery code, wrapped key bytes or payload ciphertext.

## 9. Required independent verification

Before implementation acceptance:
- Independent cryptographic design review of algorithms, parameters, key hierarchy, HKDF domain separation, nonce lifecycle and recovery.
- Known-answer tests for HKDF-SHA-256 and AES-256-GCM.
- Wrong-code, wrong-device-key, invalidated-key, tampered nonce/tag/AAD, truncated file, malformed envelope and unknown-version tests.
- Export/import on a second clean Android installation with only the user-held recovery code.
- Atomic replacement and crash-interruption tests.
- Nonce uniqueness/property tests across a large synthetic sample.
- No plaintext/key/recovery secret in persisted files, logs or crash metadata.
- Hardware-backed vs software-backed Keystore reporting on the reference Samsung device.
- Memory, lifecycle, screen-capture, clipboard and recent-app-preview tests.
- Cross-mode/enterprise/guardian negative tests.

## 10. Approval record

The user approved the proposed cryptographic construction, key hierarchy, user-controlled recovery model, ciphertext-only export/import and explicit exclusions on 2026-11-30. The recovery secret remains user-controlled; operator recovery and enterprise escrow are prohibited. No biometric gate is included in this implementation tranche.

## 11. Implementation acceptance

Approve or amend:
1. AES-256-GCM for payload and key wrapping.
2. HKDF-SHA-256 with a 256-bit random recovery code and 128-bit salt.
3. Per-vault non-exportable Android Keystore wrapping key.
4. Dual independent DEK wrapping (device key and user recovery secret).
5. Ciphertext-only export/import with re-wrap on the receiving device.
6. No biometric gate in the initial cryptographic core; separate gate before adding it.

**Current status:** design only. No production vault crypto or production key generation is authorized by this document.
