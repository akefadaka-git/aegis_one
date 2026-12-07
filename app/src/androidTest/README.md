# Android instrumentation runner

The API 35 guest tests execute on GitHub's `macos-15` Apple Silicon runner.

Google's Android SDK repository publishes the official ARM64 emulator package for macOS Apple Silicon, but not for Linux ARM64. The Linux ARM64 runner therefore cannot provision the emulator through `sdkmanager`. Keep the guest and its `arm64-v8a` system image on the native Apple Silicon host; do not substitute an unofficial emulator binary.

The x86_64 Linux build job produces the app and instrumentation APKs. The ARM64 guest job verifies their source-SHA manifest and SHA-256 digests before installing and executing the instrumentation suite.

The CI gate requires an explicit successful instrumentation summary and preserves emulator logs, APK checksums, and exact source-SHA metadata as workflow artifacts.
