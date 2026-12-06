# ADR-001: YARA-X Android Kotlin/JNI Integration Contract

- **Status:** ACCEPTED FOR P1 IMPLEMENTATION
- **Date:** 2026-12-06
- **Repository:** `akefadaka-git/aegis_one`
- **Branch:** `docs/a1-baseline-a2-reconciliation`
- **Decision scope:** P1.A only; implementation follows this frozen boundary
- **Supersedes:** none
- **Related evidence:** P0 source SHA `1004dd3c503ecc4270bbc5336e2a565ae00d164e`, POC run `47659944790`, artifact `15992831952`

## 1. Context

P0 proves the isolated YARA-X 1.25.0 Rust `cdylib` can be built for Android `arm64-v8a`, loaded in an Android API 35 ARM64 guest, and pass seven native scanner acceptance checks. The crate is intentionally outside the app Gradle graph. It exports a C ABI that uses opaque raw pointers and caller-owned byte buffers. It is not a JNI library and is not packaged in the APK.

The app's existing user-selected file-inspection path is bounded to 25 MiB. Android SAF provides stream access; the native scan entry point accepts a contiguous byte slice. The current app source inspected for this ADR contains a bounded local signature scanner, but no signed malware-pack verifier or verified-pack admission API was found. The P1 adapter therefore defines a verifier-issued rule-set type but must remain unavailable to production callers until a real verifier/activation implementation exists. The existing local signature scanner is not a substitute for signed-pack verification.

## 2. Decision

Adopt a narrow, app-owned Kotlin contract, one Android adapter, and a JNI shim. Keep Rust as the scanning engine. Use the existing POC crate as the native engine implementation; do not introduce a second engine or expose its C ABI outside the JNI shim.

### 2.1 Build and module placement

- Keep the Rust crate under `tools/yara-x-android-poc` during P1; rename only if a concrete Gradle integration requirement makes it necessary.
- Build it reproducibly for Android `arm64-v8a` with the pinned Rust, NDK and Cargo dependency versions already proven by P0.
- Add a small Android JNI shim compiled by the Android NDK/Clang through the app's supported native build integration (CMake is the selected integration mechanism).
- Package the JNI shared library and YARA-X shared library only for `arm64-v8a` in P1. Do not claim other ABI support.
- Gradle owns the app build graph and invokes the locked native build. CI must fail if the required native library is absent, has an unexpected ABI, or is not packaged into the APK.
- Do not check generated native binaries into source control.

### 2.2 Kotlin domain contract

The domain-facing interface is intentionally small:

```kotlin
interface MalwareEngine : AutoCloseable {
    fun scan(
        input: InputStream,
        declaredSize: Long?,
        rules: VerifiedRuleSet,
        timeoutMillis: Long
    ): ScanResult
}
```

The final package names may follow the repository's established source layout, but the semantics below are frozen.

- `VerifiedRuleSet` is an immutable value intended to be created only by a future signed-pack verification/activation component. It carries rule bytes plus pack ID, version, content digest, engine compatibility, expiry/revocation status and verification provenance. Its constructor/factory must not be public to arbitrary UI or network callers.
- **Current-state restriction:** no signed-pack verifier was found in the inspected app source. P1 implementation may add the typed boundary and test-only fixtures, but must not add a production factory that accepts arbitrary rule bytes or claims cryptographic verification. Production native-rule activation remains disabled until a separately reviewed verifier establishes signature, schema, compatibility, expiry, revocation and monotonic-version guarantees.
- The adapter rejects missing, expired, revoked, incompatible or otherwise unverified rules before native compilation.
- The adapter reads the user-authorized stream into a bounded buffer; maximum input is **25 MiB**. If declared size exceeds the limit, reject before allocation. If the stream crosses the limit, stop and return `INPUT_TOO_LARGE`; never truncate or scan a prefix as if complete.
- A known declared size is advisory only; actual bytes read are authoritative. Empty input is valid only if existing product policy explicitly permits it; otherwise return `INVALID_INPUT`.
- Timeout is bounded to **1–30,000 ms**; invalid values are rejected. The adapter checks the elapsed deadline between stream reads and passes the bounded scan timeout to the engine. A blocking SAF stream read cannot be forcibly interrupted by the current synchronous API; do not claim a hard end-to-end deadline or cancellation until a separately tested cancellable I/O design exists.
- No raw pointer, native address, or native handle is exposed to UI/domain callers.

### 2.3 Typed result contract

The public result is a sealed/closed typed model, not an integer or Boolean:

- `MATCH`: at least one rule matched; include matched rule identifiers/names only if the engine API can provide them safely, plus file SHA-256, active pack ID/version/digest, engine version and scan timestamp.
- `NO_MATCH_IN_ACTIVE_RULESET`: scan completed without a match. This means only that no rule in the identified active ruleset matched the fully scanned input. It must never be rendered as “clean”, “safe”, or “virus-free”.
- `TIMEOUT`: engine deadline expired.
- `INPUT_TOO_LARGE`: actual or declared input exceeds 25 MiB.
- `RULESET_UNAVAILABLE`: no verified compatible active pack is available.
- `UNSUPPORTED_ABI`: device ABI is not supported by this build.
- `ENGINE_UNAVAILABLE`: JNI or engine library could not be loaded.
- `INVALID_INPUT`: invalid size, empty/invalid input, malformed adapter request or invalid UTF-8 rule payload.
- `RULESET_REJECTED`: signature, schema, compatibility, expiry, revocation or monotonic-version admission failed.
- `ENGINE_ERROR`: native compilation/scanning failed for a reason not classified above.
- `CANCELLED` is reserved and must not be emitted until native cancellation is genuinely implemented and tested. Kotlin thread interruption alone is not proof of native cancellation.

Every result includes enough provenance to distinguish the file, ruleset, engine and time. Failures and unknown states are non-PASS; no automatic remedial action is permitted.

### 2.4 JNI boundary and ownership

JNI exports only these logical operations:

1. `nativeCreateRules(ruleBytes: ByteArray): Long`
2. `nativeScan(handle: Long, input: ByteArray, timeoutMillis: Long): Int`
3. `nativeDestroyRules(handle: Long)`

The numeric handle is opaque and remains private to the Android adapter. JNI converts Kotlin byte arrays to JNI-owned byte access, passes those bytes to the Rust C ABI, and releases the JNI array access on every exit path. No JNI pointer is retained by Rust after the call returns.

The JNI shim validates null/length/timeout values and translates native status codes. The Rust C ABI's raw pointer API remains an internal FFI contract and must not be callable by app/domain code.

The Kotlin adapter serializes create/scan/destroy operations for each handle with one private lock. `close()` is idempotent, waits for any in-flight scan to leave the critical section, destroys the handle exactly once, and makes subsequent scans return a typed closed/engine-unavailable result. Separate engine instances may scan concurrently. Do not race destroy against scan. Do not rely on a finalizer for cleanup.

Native mapping for the current POC:
- `0` -> scan completed; Boolean match maps to MATCH or NO_MATCH_IN_ACTIVE_RULESET.
- `-1` -> INVALID_INPUT for validated argument failures; otherwise ENGINE_ERROR.
- `-2` -> TIMEOUT.
- `-3` -> ENGINE_ERROR.
- null rules handle -> RULESET_REJECTED or ENGINE_ERROR, depending on whether verification or compilation failed; preserve diagnostic category without leaking rule source.

The current C ABI has no native cancellation primitive. P1 must not claim cancellation support.

### 2.5 Data flow and trust boundary

1. User selects a file through the existing SAF flow.
2. **Future production prerequisite:** a signed-pack verifier must validate signature, schema, engine compatibility, expiry, revocation and monotonic version. This component is absent from the current inspected app source.
3. Only a resulting verifier-issued `VerifiedRuleSet` may be passed to the production adapter. P1 instrumentation may use test-only rule fixtures; those fixtures must not be available to production UI or runtime flows.
4. Adapter enforces the 25 MiB bound, reads the complete selected file and computes SHA-256.
5. JNI marshals bytes and calls the Rust engine.
6. Adapter maps the native result to the typed Kotlin result with file/ruleset/engine provenance.
7. UI presents a read-only detection result and explicit limitations.

No rules are downloaded, activated, updated or authorized by the scanner. No arbitrary rule source from UI, file content, IROKA, network responses or model output may be compiled.

## 3. Security and failure behavior

- Fail closed for unsupported ABI, missing libraries, invalid pack provenance, expiry/revocation, incompatible engine version, malformed rules, oversize files, timeout and native errors.
- Never treat a failed or partial scan as a no-match.
- No automatic delete, quarantine, upload, remote reputation lookup or background/full-device scanning.
- Do not log file contents, raw rule source, secrets, or arbitrary native pointers.
- Keep native handles private; no handle persistence across process death.
- JNI and Rust code must validate all lengths and status transitions. Pointer validity is guaranteed by ownership construction, not by a null check alone.
- Resource release is deterministic on success, error and exception paths.

## 4. Rejected alternatives

- **Direct Kotlin-to-C ABI calls:** rejected because Kotlin cannot safely own or validate arbitrary native pointers and the C ABI is not a JVM interface.
- **Expose native handles to UI/domain code:** rejected because it expands the unsafe lifetime and race surface.
- **Pass unbounded SAF streams or silently truncate:** rejected because the Rust engine requires contiguous input and a partial scan cannot support a meaningful no-match result.
- **Accept raw rule source from the UI/network:** rejected because it bypasses signed-pack provenance and activation policy.
- **Claim multi-ABI or physical-device support from P0:** rejected because only ARM64 emulator execution is proven.
- **Introduce a separate engine or runtime service:** rejected as unnecessary scope and supply-chain expansion.

## 5. P1 implementation acceptance

P1.B–F may proceed against this ADR, with production rule activation explicitly blocked pending a signed-pack verifier. They must prove, on one exact source SHA:

1. Locked Rust/NDK/CMake build produces JNI and YARA-X libraries for `arm64-v8a`.
2. APK contains both required native libraries under `lib/arm64-v8a/`; APK inspection records hashes and ABI.
3. App process loads JNI and invokes the packaged Rust engine through Kotlin, not through the POC's standalone C test.
4. Kotlin adapter enforces 25 MiB, complete-read semantics, deadline bounds and idempotent close.
5. Production rule activation remains disabled until a reviewed signed-pack verifier exists; test-only fixtures are isolated to instrumentation and only those test fixtures reach native compilation in CI.
6. Instrumented app tests cover EICAR match, benign no-match, malformed/invalid rule pack, oversized stream, timeout, missing native library/unsupported ABI where testable, repeated create/scan/close and concurrent independent handles.
7. APK build, unit/instrumentation tests, native tests, dependency/SBOM/license checks and secret scanning pass.
8. CI publishes the APK and machine-readable manifest tied to the exact commit SHA and artifact hashes.

A green standalone P0 test is not an app integration test. A debug APK integration result is not release signing, physical-device support, merge approval or deployment authorization.

## 6. Change control

This ADR freezes the P1.A contract. Any change to the 25 MiB limit, ABI set, rule-pack trust boundary, JNI ownership model, typed result semantics, native cancellation claim, or product actions requires an amended ADR and corresponding tests before implementation. Preserve the existing branch and keep `main` unchanged.
