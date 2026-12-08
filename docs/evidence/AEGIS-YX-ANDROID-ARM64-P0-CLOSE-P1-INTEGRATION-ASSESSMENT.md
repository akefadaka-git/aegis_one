# AEGIS ONE — YARA-X Android ARM64 P0 Closure and P1 Integration Assessment

**Record:** AEGIS-YX-ANDROID-001  
**Recorded:** 2026-12-06  
**Repository:** `akefadaka-git/aegis_one`  
**Branch:** `docs/a1-baseline-a2-reconciliation`  
**P0 tested source SHA:** `1004dd3c503ecc4270bbc5336e2a565ae00d164e`  
**P0 workflow:** [#47659944790](https://github.com/akefadaka-git/aegis_one/actions/runs/47659944790)  
**P0 job:** `146114942115`  
**Foundation CI:** [#47659944789](https://github.com/akefadaka-git/aegis_one/actions/runs/47659944789), job `146114941899`  
**Status:** P0 VERIFIED-CLOSED — isolated Android ARM64 runtime proof only. P1 integration NOT STARTED.

## 1. Decision and scope

P0 is accepted as a bounded proof that the pinned YARA-X 1.25.0 native library can be cross-compiled for Android ARM64, loaded and exercised on an Android 35 ARM64 guest running under QEMU TCG on the hosted ARM64 runner.

This acceptance does **not** approve or establish:
- integration into the AEGIS ONE Android application or Gradle dependency graph;
- JNI, Kotlin, or application-facing API compatibility;
- a production malware engine, maintained malware rule corpus, signed rule distribution, or update service;
- support for ABIs other than `arm64-v8a`;
- physical-device compatibility or performance;
- release signing, APK distribution, merge, release, deployment, or production readiness.

The POC remains isolated under `tools/yara-x-android-poc`. Its C ABI is explicitly a proof-of-concept boundary, not a production interface.

## 2. P0 exact-SHA evidence and closure

### 2.1 Source and workflow identity

| Field | Verified value |
|---|---|
| Repository | `akefadaka-git/aegis_one` |
| Branch | `docs/a1-baseline-a2-reconciliation` |
| Source SHA | `1004dd3c503ecc4270bbc5336e2a565ae00d164e` |
| Commit | `fix(a3.30): select TCG-compatible ARM GICv3 for emulator` |
| POC run / job | `47659944790` / `146114942115` |
| POC result | SUCCESS |
| Foundation run / job | `47659944789` / `146114941899` |
| Foundation result | SUCCESS |
| NDK | `27.2.12479018` |
| Emulator | `35.6.3.0` |
| Android guest | API 35, `arm64-v8a` |

### 2.2 Emulator startup finding

The downloaded emulator log was inspected. The final QEMU options contain both the Android default machine declaration (`-machine type=virt`) and the appended `-machine gic-version=3` property. The log records:
- `argv[103] = gic-version=3`;
- the concatenated QEMU command includes `-machine gic-version=3`;
- `Starting QEMU main loop`;
- `Boot completed in 718499 ms`.

The prior failure condition, `gic-version=host requires KVM`, is absent. The host still reports KVM unavailable, as expected; TCG execution succeeds. Nonfatal host warnings include ignored `libStubXlib.so` preload and unavailable `libX11.so`; neither prevented guest boot or test execution. No speculative emulator changes were made after this successful run.

### 2.3 Guest and scanner acceptance

The exact-SHA manifest records:
- `source_sha`: `1004dd3c503ecc4270bbc5336e2a565ae00d164e`;
- `workflow_run_id`: `47659944790`;
- `guest_abi`: `arm64-v8a`;
- `guest_booted`: `true`;
- `scanner_suite`: `passed`.

The preserved native acceptance log contains all required distinct markers:

1. `PASS:1 shared library loaded and version verified`
2. `PASS:2 YARA rule compilation and handle accounting`
3. `PASS:3 EICAR fixture detected`
4. `PASS:4 benign fixture remains unmatched`
5. `PASS:5 four concurrent scans complete without cross-contamination`
6. `PASS:6 bounded scan timeout surfaced correctly`
7. `PASS:7 scanner and rule resources fully cleaned up`
8. `PASS: all 7 Android ARM64 scanner acceptance checks`

The EICAR data is the harmless standard test fixture. The result does not represent testing with live malware.

### 2.4 Preserved artifact

- Artifact ID: `15992831952`
- Name: `aegis-yara-x-android-arm64-poc-1004dd3c503ecc4270bbc5336e2a565ae00d164e`
- Size: 4,311,535 bytes
- Downloaded archive SHA-256: `dcffe2177cf101b6c745d9414cd0c0369ca3fe4ec3ae9c1f4fbb3e6f3719117a`
- ARM64 shared library SHA-256: `dc4c45bcbedf5846394507d057b0f0d77d895f5c02947ad77158fd948ad81a3e`
- Native acceptance executable SHA-256: `9904323aa751f7c1e77a228bc98fe5d0de4e02277bcb6b52a70ea4032ca9c0c8`

The ZIP was downloaded and extracted for inspection. Its contents include the exact-SHA manifest, emulator startup log, native acceptance log, `Cargo.lock`, ARM64 shared library, and native acceptance executable. The shared object was independently identified as ELF64 AArch64 for Android 26, built with NDK r27c.

### 2.5 P0 closure statement

**P0: VERIFIED-CLOSED.** All P0 acceptance criteria passed on one exact source SHA and terminal workflow run, with matching manifest and preserved artifacts. No P0 code changes are pending.

This closure applies only to the isolated native ARM64 runtime proof. It does not close the overall A3 malware-engine workstream, A4 product release assurance, or A5 deployment gate.

## 3. P1 integration assessment

### 3.1 Current repository integration state

The repository inspection establishes the following baseline:

- `tools/yara-x-android-poc/Cargo.toml` pins `yara-x = 1.25.0` and builds a Rust `cdylib`.
- The POC exports a C ABI for version lookup, rule compilation, scanning, handle destruction, and live-resource counters.
- The C acceptance program links directly to that ABI and tests it on the Android guest.
- The POC README explicitly states that the crate is outside the Android Gradle graph, is not packaged into the APK, and is not JNI.
- `app/build.gradle.kts` currently declares the existing Kotlin/Android and project-module dependencies; it has no Rust native build or JNI packaging configuration.
- The current app's local file-inspection MVP is separately bounded to a 25 MiB user-selected file flow. The native POC accepts a contiguous buffer up to 32 MiB; those limits are not yet reconciled in an application adapter.
- The app has a signed malware-pack verifier boundary, but P0 does not connect verified rule-pack provenance to the native engine.

Therefore the P0 shared object cannot be considered app-integrated or production-callable.

### 3.2 Material integration risks and required controls

| ID | Risk / gap | Required P1 control and exit evidence |
|---|---|---|
| P1-01 | No Kotlin/JNI bridge or Gradle packaging | Define a narrow Kotlin engine interface and a JNI adapter; package only the approved `arm64-v8a` library initially. Prove the library is present in the exact APK and loadable through the app process. |
| P1-02 | Raw C ABI uses opaque pointers and caller-owned memory | Hide raw pointers behind an adapter-owned handle. Define lifetime, single-destroy, concurrency, input/output ownership and error contracts. No raw native pointer may be exposed to UI or domain callers. |
| P1-03 | FFI pointer validity cannot be established by null/length checks alone | Keep all pointer creation and ownership inside the adapter; use safe Kotlin/JNI marshalling and Rust-side checked wrappers. Never accept arbitrary addresses from application data. Add boundary and lifecycle tests. |
| P1-04 | Rule compilation currently accepts arbitrary UTF-8 rule source | Do not accept rules from UI, IROKA, network responses, or untrusted content. Only compile rule content obtained from an authenticated, schema-validated, version-compatible, non-revoked signed pack after the existing verifier contract has accepted it. |
| P1-05 | App SAF inspection is stream-based; native scan currently receives one contiguous byte slice | Design a bounded adapter with explicit maximum bytes, memory budget and deadline. Preserve the existing 25 MiB app boundary unless a separately reviewed change justifies another limit. Reject oversized input before allocation; do not silently truncate. |
| P1-06 | Native result codes are primitive integers and a Boolean match flag | Map results into typed states: MATCH, NO_MATCH_IN_ACTIVE_RULESET, TIMEOUT, UNSUPPORTED, INVALID_INPUT, ENGINE_ERROR, RULESET_UNAVAILABLE and CANCELLED where cancellation is actually supported. A no-match must never mean “clean” or “virus-free.” |
| P1-07 | Engine and Cargo dependency supply chain not yet accepted for app release | Produce and validate a Rust/Cargo SBOM, review direct/transitive licenses and notices, check vulnerabilities, preserve lockfile reproducibility, and reconcile native components into the app's aggregate release SBOM. |
| P1-08 | P0 proves emulator ARM64 only | Verify supported ABI selection and fail closed on unsupported ABIs. Run Android instrumentation on the packaged app and physical-device compatibility/performance tests on separately authorized devices. |
| P1-09 | Native concurrency test covers four simultaneous scans but not handle-destruction races or sustained load | Add stress, cancellation/deadline, repeated create/scan/destroy, concurrent independent handles, memory-pressure and lifecycle tests. Prove no use-after-free, leaks, deadlocks or cross-scan state leakage. |
| P1-10 | POC does not define product policy for findings | Keep inspection read-only. No automatic delete, quarantine, upload, or remote action. Show rule-pack identity/version, scan timestamp, file hash, engine status and limitations; preserve UNKNOWN when evidence is missing or stale. |

### 3.3 Proposed integration boundary

The preferred application boundary is:

1. **Kotlin domain contract:** a platform-neutral request/result model that accepts a user-authorized file descriptor/stream, immutable active ruleset identity, size ceiling and deadline. It returns typed, provenance-bearing results.
2. **Android adapter:** owns SAF access, bounded reads, cancellation/deadline handling, ABI availability checks and native handle lifecycle. The UI never calls native functions directly.
3. **JNI/native shim:** the only layer allowed to translate Kotlin-owned buffers and lifecycle calls into the POC's C ABI. It prevents arbitrary pointers and raw native handles escaping to application code.
4. **Rust engine:** remains responsible for rule compilation and scanning. Rule bytes are admitted only after the trusted pack-validation boundary; the engine does not download, activate, update or authorize its own rules.
5. **Policy and evidence:** a match is a detection signal tied to a specific signed ruleset. No match is limited to the active ruleset and supported input. Engine failure, missing/stale rules, unsupported file, timeout or unavailable ABI remain non-PASS states.

The JNI implementation mechanism, native build integration (Cargo/NDK plus CMake or an equivalent reproducible build), and module placement must be selected in a short implementation ADR before source changes. Do not add a second build system or broad native dependency surface without demonstrating the need.

### 3.4 P1 work sequence and acceptance gates

| Order | Increment | Required completion evidence |
|---|---|---|
| P1.A | Freeze integration contract and ADR | Kotlin API, JNI boundary, pointer/lifecycle model, error mapping, size/time limits, ABI policy, rule-pack trust boundary, data-flow and threat model approved |
| P1.B | Build reproducible Android native packaging | Pinned Rust/NDK/CMake toolchain; locked build; ARM64 library packaged in debug APK; native artifact hash and APK contents verified |
| P1.C | Implement JNI and Kotlin adapter | No raw pointers at domain/UI boundary; typed outcomes; bounded buffer handling; deterministic close semantics; engine-unavailable states |
| P1.D | Connect verified rule-pack input | Only validated signed pack bytes reach the compiler; engine/version compatibility, signature, expiry, revocation and monotonic version rules enforced before activation |
| P1.E | App-level functional and negative tests | SAF positive/negative fixtures, EICAR test marker, benign non-match, malformed rules, invalid UTF-8, size rejection, timeout, missing library, unsupported ABI, stale/invalid pack, concurrency and resource cleanup |
| P1.F | Exact-SHA A4-style integration verification | Android build, unit tests, instrumentation, packaged APK inspection, Rust and Android SBOM/license/vulnerability checks, Gitleaks, exact-SHA artifact and manifest all pass |
| P1.G | Device compatibility gate | Separately authorized physical-device tests for ABI/load behavior, scan latency, memory, battery and UI responsiveness; no settings mutation |

P1 is not complete until P1.A–P1.F pass on one exact source SHA. P1.G is mandatory before claiming the feature is supported on a physical device or ready for a production release.

### 3.5 Explicit non-goals for P1

P1 must not silently expand into:
- full-device or background scanning;
- automatic deletion or quarantine;
- cloud upload or reputation lookup;
- rule downloads, publisher onboarding, or production key provisioning;
- VPN, kernel, Device Owner or privileged enforcement;
- AI-authorized rule compilation or protected actions;
- release signing, merge, publication, or deployment.

Those capabilities require their own scope, threat model, consent and authority decisions, and acceptance evidence.

## 4. Status, readiness and immediate next step

| Area | Status |
|---|---|
| P0 isolated YARA-X Android ARM64 runtime | VERIFIED-CLOSED |
| P0 exact-SHA evidence and artifact | VERIFIED-CLOSED |
| P1 integration assessment | PREPARED |
| P1.A contract and ADR | FROZEN — commit `6668fa9` |
| P1.B–C native packaging and Kotlin/JNI adapter | IMPLEMENTED IN SOURCE; exact-SHA verification pending |
| P1.D production signed-pack admission | BLOCKED — verifier absent |
| P1.E–F app tests and exact-SHA APK verification | IN PROGRESS — CI run pending |
| P1 app instrumentation and packaging | NOT RUN |
| Physical-device validation | NOT RUN |
| A4 product release assurance | NOT CLOSED |
| A5 deployment | NOT AUTHORIZED |

**P0 completion:** 100% of the defined P0 acceptance scope.  
**P1 completion:** implementation and verification are in progress; P1.A is frozen, P1.B–C source is committed, and P1.D remains blocked by the absent verifier.  
**Deployment readiness:** **NO-GO**. This is a development proof and integration assessment, not a releasable product.

**Immediate next step:** complete the exact-SHA Android build, APK native-library inspection and app-process instrumentation tests; then repair the separate APK-delivery workflow and keep production rule activation disabled until the signed-pack verifier is implemented.

## 5. Repository and authorization controls

- Existing branch only: `docs/a1-baseline-a2-reconciliation`.
- Do not create a branch.
- Keep `main` unchanged.
- No merge, release, deployment, APK installation, device enrollment, production key generation, production service activation, or production mutation is authorized by this record.
- Subsequent documentation commits do not change the identity or result of the P0 tested source SHA. The P0 result must always be cited with source SHA `1004dd3c503ecc4270bbc5336e2a565ae00d164e`, run `47659944790`, and artifact `15992831952`.


## 8. Addendum — signed-pack parser/verifier source implementation (2026-12-08)

The previous statement that the signed-pack verifier was absent is superseded at the source-code level. The existing branch now contains:

- A canonical, length-framed `AEGIS-PACK/1` parser with strict ASCII metadata, payload/signature/body-container limits, truncation and trailing-data rejection, and canonical re-encoding checks.
- `SignedMalwarePackVerifier.verifyEncoded`, which parses the envelope and then applies the existing digest, ECDSA signature, validity-window, monotonic database-version, engine-version, catalog and rule-body checks.
- Unit coverage for round-trip verification, malformed magic, truncation, trailing bytes, non-ASCII metadata and configured payload limits.
- JNI status-code and pointer-width compile-time assertions, typed Kotlin status mapping, bounded scan-buffer wiping, and the previously corrected Rust/C++ ABI declarations.

This closes the *missing parser/verifier source* item only. It does **not** close production P1.D: there is no approved production publisher trust root, key provisioning/rotation/revocation service, rule-corpus license approval, adapter from verified body bytes into a production `VerifiedRuleSet`, or activation policy. Rule execution remains inactive.

The exact-SHA verification run for the preceding source revision `f0a570936c35944377e334c5cdcabbd23b8618f5` passed its x86 build and APK-delivery jobs, but both ARM64 guest jobs failed before AVD creation because the SDK package list omitted `emulator`. The ARM64 guest workflows now install platform-tools first, register the checksum-pinned ARM64 emulator package locally, and only then ask sdkmanager to install the API 35 system image. This avoids requesting Google's unavailable Linux ARM64 emulator package. Verification of that ordering is pending; no guest boot, instrumentation pass, production activation, merge, release or deployment is claimed.
