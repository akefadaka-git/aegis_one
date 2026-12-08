# Android instrumentation runner

The API 35 ARM64 guest tests execute on GitHub's native `ubuntu-24.04-arm` runner.

Google's Android SDK repository does not publish a Linux ARM64 emulator package. CI therefore installs a checksum-pinned ARM64 Linux emulator distribution, verifies its archive digest and ELF architecture, and launches the `arm64-v8a` API 35 guest with QEMU TCG (`-accel off`). This avoids the unavailable nested Apple HVF path and avoids attempting to run an ARM64 guest under an x86_64 emulator host.

The x86_64 Linux build job produces the app and instrumentation APKs. The ARM64 guest job verifies their source-SHA manifest and SHA-256 digests before installing and executing the instrumentation suite.

The CI gate requires `sys.boot_completed=1`, successful APK installation, a successful instrumentation summary, and retained emulator logs, AVD configuration, APK checksums, device properties, and exact source-SHA metadata. The pinned emulator distribution is test infrastructure only; it is not part of the shipped application.
