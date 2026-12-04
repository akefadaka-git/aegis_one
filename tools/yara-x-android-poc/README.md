# Isolated YARA-X Android arm64 proof of concept

This crate is outside the Android application Gradle graph and is not packaged into the AEGIS ONE APK. It pins YARA-X to exactly `1.25.0` and builds a standalone Android `arm64-v8a` shared library.

The native test executable runs on an Android arm64 emulator. It verifies dynamic loading/version lookup, harmless rule compilation, EICAR test-string matching, a bounded 32 MiB scan with a 1 ms timeout, negative matching, and RAII resource counters returning to zero after success, no-match, and timeout paths.

The EICAR string is a harmless test fixture, not live malware. The timeout fixture is bounded. The C ABI is a proof-of-concept boundary only; it is not JNI, is not connected to the app, and is not suitable for production integration.

Requirements: Rust 1.95.0, Android NDK 27.2.12479018, cargo-ndk 4.1.2. Build command:

```sh
cargo ndk -t arm64-v8a -p 26 -o target/android-libs build --release
```

No AEGIS app dependency, runtime library, JNI adapter, signing key, malware rule pack, or update channel is changed.

CI note: the hosted macOS arm64 PoC runner sets `ANDROID_I_WANT_MY_TCG=yes` to permit QEMU TCG software CPU emulation when Hypervisor.Framework acceleration is unavailable. This fallback is for CI feasibility testing and may be substantially slower than hardware acceleration.
