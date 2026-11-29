# Android Keystore custody instrumentation harness

## Boundary

This is a test-only Android instrumentation harness in `app/src/androidTest`. It does not add a production Activity, service, API, vault operation, recovery-code operation, or integration with `core/vault`.

Each test generates an ephemeral AES-256 key directly in the Android Keystore under a unique test alias. The test never calls `getEncoded()` expecting key bytes; it asserts that the returned encoding is null. Synthetic 64-byte fixture data is created in process memory. AES-GCM uses a 96-bit provider-generated nonce and a 128-bit authentication tag.

The alias is deleted in a `finally` block. The tests do not write plaintext, key material, nonce, or ciphertext to shared/external storage and do not upload test payloads as CI artifacts. Test logs contain only pass/fail labels and the Keystore security-level classification.

## Automated checks

Run from the repository root with an attached, authorized Android test device or emulator:

    ./gradlew --no-daemon connectedDebugAndroidTest

The instrumentation suite verifies:

1. AES key generation in the Android Keystore.
2. The key is non-exportable through the JCA key encoding interface.
3. Synthetic AES-GCM encrypt/decrypt round trip.
4. Modified ciphertext is rejected by authenticated decryption.
5. A test-only alias can be removed from the Keystore.

The CI workflow runs these tests on a disposable API 35 Google APIs emulator and checks out the exact triggering Git SHA.

## Security-level reporting

On API 31 and later, the test reports the Android Keystore `KeyInfo.securityLevel` as SOFTWARE, TRUSTED_ENVIRONMENT, STRONGBOX, or UNKNOWN. On API 26–30 it reports only whether the legacy API identifies the key as hardware-backed; that legacy signal cannot distinguish TEE from StrongBox.

A hosted emulator result is not evidence of hardware backing on the user's Samsung phone. Physical-device evidence must be collected separately, and StrongBox must never be claimed unless the device's own runtime result reports STRONGBOX.

## Explicitly out of scope

This harness does not test biometric/device-credential authentication prompts, cancellation, lock-state transitions, reboot persistence, invalidation after credential changes, StrongBox availability under explicit StrongBox-only generation, Android backup/restore, cross-device restore, rooted/compromised devices, or application-level vault integration.

No USB debugging, developer options, root, bootloader changes, device enrollment, factory reset, or production key operations are required by the harness. Physical-device testing should only begin after the exact source SHA, APK SHA-256, signing-certificate fingerprint, and successful CI report have been reviewed.

## Interpretation

Passing emulator instrumentation demonstrates only that the Android Keystore API and AES-GCM provider behaved as asserted in that emulator environment. It does not establish the security level of a physical device, production key custody, or deployment readiness.
