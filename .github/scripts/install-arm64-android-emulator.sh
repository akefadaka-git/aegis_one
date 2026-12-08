#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_HOME:?Android SDK must be installed before emulator setup}"
: "${GITHUB_PATH:?GitHub Actions path file is unavailable}"
: "${GITHUB_ENV:?GitHub Actions environment file is unavailable}"

test "$(uname -m)" = "aarch64"
sudo apt-get update
sudo apt-get install -y adb libpcre2-16-0 file binutils unzip
test "$(dpkg --print-architecture)" = "arm64"
ldconfig -p | grep -F 'libpcre2-16.so.0' >/dev/null
file /usr/bin/adb
/usr/bin/adb version

archive="$RUNNER_TEMP/android-emulator-arm64.zip"
url="https://github.com/Changqing-JING/android-emulator-aarch64-linux/releases/download/v2.12.0-19097-g85fa07f04ef/sdk-repo-linux_aarch64-emulator-standalone-0.zip"
expected_sha256="67ce4f576687b067d9b36668405b86b9749745d67d31037616aac12c49c63a65"

curl --fail --location --retry 4 --retry-all-errors --retry-delay 2 "$url" --output "$archive"
echo "$expected_sha256  $archive" | sha256sum --check -
unzip -q "$archive" -d "$ANDROID_HOME"

emulator_bin="$ANDROID_HOME/emulator/emulator"
test -x "$emulator_bin"
file "$emulator_bin"
readelf -h "$emulator_bin" | grep -E 'Class:.*ELF64|Machine:.*AArch64'
"$emulator_bin" -version

# Register the standalone ARM64 package with sdkmanager; the official Linux
# ARM64 emulator package is not published in Google's SDK repository.
test -s "$ANDROID_HOME/platform-tools/package.xml"
cp "$ANDROID_HOME/platform-tools/package.xml" "$ANDROID_HOME/emulator/package.xml"
sed -i -e 's|path="[^"]*"|path="emulator"|' \
       -e 's|<display-name>[^<]*</display-name>|<display-name>Android Emulator (ARM64 pinned)</display-name>|' \
       "$ANDROID_HOME/emulator/package.xml"
grep -q 'path="emulator"' "$ANDROID_HOME/emulator/package.xml"

lib_path="$(find "$ANDROID_HOME/emulator" -type f \\( -name '*.so' -o -name '*.so.*' \\) -printf '%h\\n' | sort -u | paste -sd: -)"
test -n "$lib_path"
echo "$ANDROID_HOME/emulator" >> "$GITHUB_PATH"
echo "/usr/bin" >> "$GITHUB_PATH"
echo "ANDROID_EMULATOR_LIB_PATH=$lib_path" >> "$GITHUB_ENV"
echo "LD_LIBRARY_PATH=$lib_path:${LD_LIBRARY_PATH:-}" >> "$GITHUB_ENV"
