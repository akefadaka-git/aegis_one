# AEGIS ONE — Android Native YARA Feasibility Report 001

**Date:** 2026-12-02  
**Branch:** `docs/a1-baseline-a2-reconciliation`  
**Baseline:** `d2ae4431689a7b79b7fb2e28f5f8c54103c6bfce`  
**Scope:** Read-only technical feasibility assessment; no NDK dependency or native binary added.

## Executive decision

**Legacy libyara: do not integrate directly.** Upstream explicitly states Android support is out of scope for the legacy YARA project and marks its Android-support issue `wontfix`. The reported failure mode is not merely an ABI naming issue: ordinary Linux AArch64 cross-compilation produces dependencies and dynamic-loader assumptions incompatible with Android's Bionic runtime. Patching ELF dependency names is not an acceptable solution.

**YARA-X: preferred candidate for a bounded Android NDK proof-of-concept, but NOT YET VERIFIED on Android.** YARA-X is the upstream successor identified by the legacy maintainer. It offers a C API and Rust build path, but the official installation/C API instructions document desktop build workflows, not a supported Android build recipe. A public Android C-API issue remains open and reports an unresolved WASM linker symbol in a Cargo-NDK Android shared library. Therefore no claim of Android compatibility is justified yet.

**Current implementation remains unchanged:** the Kotlin local scanner and APK metadata inspector remain the only active scanning path. No native engine is loaded, and no YARA match/no-match verdict is emitted.

## Repository facts

- Android application: minSdk 26, targetSdk 35, compileSdk 36.
- Android Gradle Plugin 8.13.2; Kotlin 2.2.20; Gradle 8.13.
- The inspected app and library Gradle configurations contain no `externalNativeBuild`, CMake project, NDK version pin, Rust toolchain, or ABI filter.
- Existing `LocalFileScanEngine` is a bounded 25 MiB streaming scanner using SHA-256, EICAR test-marker recognition, selected magic-byte checks, and limited executable-extension indicators.
- Existing `AndroidApkInspector` copies a user-selected APK to an app-cache temporary file (100 MiB cap), reads package/signing metadata, and deletes the temporary file in `finally`.
- The current scanner is explicitly not a full antivirus engine. No maintained malware rule database is enabled.

## Upstream evidence

1. VirusTotal/YARA issue #1856, opened 2023-01-04 and closed 2025-02-25 with `wontfix`: the maintainer states Android support is outside the legacy YARA project's scope and directs development effort to YARA-X. The issue documents Android/Bionic versus Linux AArch64 libc/dynamic-loader incompatibilities.  
   https://github.com/VirusTotal/yara/issues/1856
2. YARA-X C API documentation describes a Rust/Cargo-based C API build and incremental scanner API, but the documented build instructions are Linux/macOS/Windows-oriented; they do not establish Android support.  
   https://virustotal.github.io/yara-x/docs/api/c/
3. YARA-X Android C API issue #344 (opened 2025-04-10) reports an Android shared-library load failure involving unresolved symbol `__start_linkm2_WASM_EXPORTS` after a Cargo-NDK build. The issue is evidence of a concrete integration problem, not proof that no solution exists.  
   https://github.com/VirusTotal/yara-x/issues/344
4. Android's official NDK documentation confirms that C/C++ libraries can be built for Android with the NDK CMake toolchain and per-ABI targets. This proves the platform build mechanism exists; it does not prove YARA-X itself builds or runs correctly through it.  
   https://developer.android.com/ndk/guides/cmake
5. YARA-X v1.25.0 is the latest release surfaced in the 2026-12-02 assessment; pin a verified release/commit before any build experiment.  
   https://github.com/VirusTotal/yara-x/releases

## Technical assessment

| Candidate | Assessment | Decision |
|---|---|---|
| Legacy YARA/libyara via ordinary Linux AArch64 build | Bionic/ELF dependency mismatch; upstream Android support explicitly out of scope | Reject this integration path |
| Legacy YARA rebuilt using Android NDK/Clang | In principle a native C port is possible, but upstream does not support it; autotools/platform assumptions and dependency selection need extensive patching | Do not spend implementation effort absent a reproducible NDK proof |
| YARA-X Rust/C API with Android Rust target + NDK linker | More promising successor architecture; C API exists, but Android C-API issue documents unresolved linker behavior | Preferred candidate; proof required |
| Pure Kotlin scanner | Already builds and is bounded, but lacks maintained broad malware signatures and YARA rule compatibility | Retain as limited fallback, never label as full AV |

## Required proof before selecting YARA-X

1. Pin a specific YARA-X release and commit; record source archive hash and license notices.
2. Build the C API for `arm64-v8a` using a pinned Android NDK and Rust target `aarch64-linux-android`; add other ABIs only after arm64 proof.
3. Resolve or explicitly disable unsupported WASM/linker sections through documented upstream-supported build features; do not patch ELF symbols or bundle host libc.
4. Load the resulting library on Android API 26+ and call version/init, compile a harmless synthetic rule, scan a synthetic EICAR test fixture, and destroy all native objects.
5. Verify repeated scans, concurrent scanner isolation, malformed rule handling, timeout behavior, native memory cleanup, ABI packaging, APK size, SBOM and license notices.
6. Run on a physical Samsung SM-A165F/DS device before declaring device feasibility. CI cross-compilation alone is not device-runtime evidence.
7. Fuzz the JNI/native boundary and verify no scanned bytes leave the device.

## Integration contract once the proof passes

- JNI accepts only an app-owned temporary file descriptor/path created from an explicit SAF selection; it never accepts arbitrary process IDs or directory traversal requests.
- Native scanner has explicit file-size, rule-count, memory, match-count and wall-clock limits.
- Rule compilation occurs only from authenticated, already-verified rule packs. Rule files cannot load external includes, modules or executable code.
- Return typed outcomes: `MATCH`, `NO_MATCH_IN_CURRENT_DATABASE`, `ENGINE_UNAVAILABLE`, `DATABASE_MISSING`, `DATABASE_STALE`, `UNSUPPORTED_FORMAT`, `SCAN_LIMIT_REACHED`, `CORRUPT_INPUT`, `ENGINE_ERROR`.
- Engine unavailable, stale definitions, unsupported files and timeouts are never reported as clean.
- No automatic deletion, quarantine, uninstall, background filesystem traversal, or upload of file contents/hashes.
- Keep existing Kotlin checks as explicitly limited supplementary indicators, not as a fallback that masks native-engine failure.

## Result and next step

**Feasibility status: CONDITIONAL / NOT PROVEN.** Legacy YARA is rejected as a direct Android dependency. YARA-X is the preferred candidate, but its Android C API build/load issue must be reproduced and resolved before adding native code to the app.

**Immediate next engineering task:** create an isolated, pinned YARA-X Android NDK proof-of-concept for `arm64-v8a` in CI (without changing app runtime dependencies). Only after that exact-SHA build and Android runtime smoke test pass should the JNI adapter be integrated into the selected-file scanner.

**Safety:** no production scanner capability is claimed by this report. No signing key, rule pack, production update endpoint, handset setting, `main`, merge, release or deployment was changed.
