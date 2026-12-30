#!/usr/bin/env bash
set -euo pipefail

: "${GITHUB_ENV:?GITHUB_ENV is required}"
: "${GITHUB_PATH:?GITHUB_PATH is required}"

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
TOOLS_VERSION="15859902"
TOOLS_SHA256="4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583"
RUNNER_TEMP="${RUNNER_TEMP:-/tmp}"
ARCHIVE="$RUNNER_TEMP/commandlinetools-linux-${TOOLS_VERSION}_latest.zip"
EXTRACT_DIR="$RUNNER_TEMP/aegis-android-cmdline-tools-${TOOLS_VERSION}"

mkdir -p "$SDK_ROOT/cmdline-tools" "$RUNNER_TEMP"
curl -fsSL --retry 3 --retry-all-errors \
  "https://dl.google.com/android/repository/commandlinetools-linux-${TOOLS_VERSION}_latest.zip" \
  -o "$ARCHIVE"
printf '%s  %s\n' "$TOOLS_SHA256" "$ARCHIVE" | sha256sum --check -

rm -rf "$EXTRACT_DIR"
mkdir -p "$EXTRACT_DIR"
trap 'rm -rf "$EXTRACT_DIR"' EXIT
unzip -q "$ARCHIVE" -d "$EXTRACT_DIR"
test -x "$EXTRACT_DIR/cmdline-tools/bin/sdkmanager"
rm -rf "$SDK_ROOT/cmdline-tools/latest"
mv "$EXTRACT_DIR/cmdline-tools" "$SDK_ROOT/cmdline-tools/latest"

export ANDROID_HOME="$SDK_ROOT"
export ANDROID_SDK_ROOT="$SDK_ROOT"
export PATH="$SDK_ROOT/cmdline-tools/latest/bin:$SDK_ROOT/platform-tools:$SDK_ROOT/emulator:$PATH"

# sdkmanager returns its own status; 'yes' may receive SIGPIPE after all licenses are accepted.
set +o pipefail
yes | sdkmanager --sdk_root="$SDK_ROOT" --licenses >/dev/null
set -o pipefail
normal_packages=()
special_packages=()
for package in "$@"; do
  case "$package" in
    ndk\;*|cmake\;*) special_packages+=("$package") ;;
    *) normal_packages+=("$package") ;;
  esac
done
if (( ${#normal_packages[@]} > 0 )); then
  sdkmanager --sdk_root="$SDK_ROOT" --channel=0 "${normal_packages[@]}"
fi
if (( ${#special_packages[@]} > 0 )); then
  sdkmanager --sdk_root="$SDK_ROOT" --channel=0 --install "${special_packages[@]}"
fi
sdkmanager --sdk_root="$SDK_ROOT" --channel=0 --list > "$RUNNER_TEMP/aegis-android-sdk-package-list.txt"

mkdir -p artifacts/android-sdk
{
  printf 'commandline_tools_version=%s\n' "$TOOLS_VERSION"
  printf 'commandline_tools_sha256=%s\n' "$TOOLS_SHA256"
  printf 'sdkmanager_version=%s\n' "$(sdkmanager --version | tr -d '\r')"
  printf 'sdk_root=%s\n' "$SDK_ROOT"
  printf 'requested_packages=%s\n' "$*"
  printf 'sdkmanager_package_list_sha256=%s\n' "$(sha256sum "$RUNNER_TEMP/aegis-android-sdk-package-list.txt" | cut -d' ' -f1)"
} > artifacts/android-sdk/manifest.txt
cp "$RUNNER_TEMP/aegis-android-sdk-package-list.txt" artifacts/android-sdk/sdkmanager-package-list.txt
python3 .github/scripts/validate_android_sdk_install.py "$RUNNER_TEMP/aegis-android-sdk-package-list.txt" "$@"

printf 'ANDROID_HOME=%s\n' "$SDK_ROOT" >> "$GITHUB_ENV"
printf 'ANDROID_SDK_ROOT=%s\n' "$SDK_ROOT" >> "$GITHUB_ENV"
if [[ -d "$SDK_ROOT/ndk/27.2.12479018" ]]; then
  printf 'ANDROID_NDK_HOME=%s/ndk/27.2.12479018\n' "$SDK_ROOT" >> "$GITHUB_ENV"
fi
printf '%s\n' "$SDK_ROOT/cmdline-tools/latest/bin" "$SDK_ROOT/platform-tools" "$SDK_ROOT/emulator" >> "$GITHUB_PATH"
