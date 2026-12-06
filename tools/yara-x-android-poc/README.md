# Isolated YARA-X Android arm64 proof of concept

This crate is outside the Android application Gradle graph and is not packaged into the AEGIS ONE APK. It pins YARA-X to exactly \`1.25.0\` and builds a standalone Android \`arm64-v8a\` shared library.

The native test executable runs on an Android arm64 guest under a Linux ARM64 GitHub-hosted runner. The runner does not expose KVM; the workflow uses QEMU TCG software emulation with a GICv3 machine configuration. This CI feasibility fallback is substantially slower than hardware acceleration; it is not a macOS/Hypervisor.Framework runner.

## C ABI contract

The declarations are in \`include/aegis_yara_poc.h\`; the normative contract is in \`ABI-CONTRACT.md\`.

- Handles are opaque registry tokens. Never dereference, serialize, inspect, or manufacture one.
- The caller owns one handle after successful compilation and must destroy it exactly once. Repeated destruction and stale/unknown handles return \`-4\`.
- Registry access is synchronized. Concurrent scans share immutable compiled rules but each creates an independent scanner.
- A scan clones the rule reference before releasing the registry lock. Destroy unregisters the token and prevents new scans; scans already admitted retain their reference and finish safely.
- Caller-provided pointers must reference valid, correctly aligned memory for the specified length for the full call. Nullness and size are checked, but arbitrary memory validity cannot be verified. Inputs are borrowed and never retained.
- Rules are limited to 1 byte–1 MiB; scans to 0–32 MiB; timeout to 1–30,000 ms. Null scan data is valid only for zero length.
- Status: \`0\` success; \`-1\` invalid argument/bounds; \`-2\` timeout; \`-3\` engine/compiler failure; \`-4\` invalid/stale handle; \`-5\` registry failure. A valid match-output pointer is reset to false before scanning.
- Release builds use \`panic = "abort"\`; no Rust panic unwinds across C.

This remains an isolated proof-of-concept ABI, not JNI, not connected to the app, and not approved for production integration.

Requirements: Rust 1.95.0, Android NDK 27.2.12479018, cargo-ndk 4.1.2. Build:

\`\`\`sh
cargo ndk -t arm64-v8a -p 26 -o target/android-libs build --release --locked
\`\`\`

CI validates Cargo.lock with \`--locked\`, generates an SPDX 2.3 SBOM and a package/license/notice inventory from resolved Cargo metadata, and attaches these reports to the run artifact. It does not write to the repository.

No AEGIS app dependency, runtime library, JNI adapter, signing key, malware rule pack, or update channel is changed.
