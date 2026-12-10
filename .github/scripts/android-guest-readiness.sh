#!/usr/bin/env bash
# Wait for Android framework services after sys.boot_completed. On slow ARM64
# TCG guests, init may report boot complete before PackageManager is usable.
set -euo pipefail

serial="${1:?usage: android-guest-readiness.sh SERIAL APP_APK TEST_APK EVIDENCE_DIR}"
app_apk="${2:?missing app APK}"
test_apk="${3:?missing instrumentation APK}"
evidence_dir="${4:?missing evidence directory}"
adb_bin="${ADB_BIN:-adb}"

mkdir -p "$evidence_dir"
adb() { "$adb_bin" -s "$serial" "$@"; }

capture_diagnostics() {
  local suffix="${1:-failure}"
  adb get-state > "$evidence_dir/adb-state-$suffix.txt" 2>&1 || true
  adb shell getprop > "$evidence_dir/device-getprop-$suffix.txt" 2>&1 || true
  adb shell service list > "$evidence_dir/service-list-$suffix.txt" 2>&1 || true
  adb shell ps -A > "$evidence_dir/process-list-$suffix.txt" 2>&1 || true
  adb shell df -h > "$evidence_dir/device-disk-$suffix.txt" 2>&1 || true
  adb logcat -b all -d -v threadtime > "$evidence_dir/logcat-$suffix.txt" 2>&1 || true
}

service_found() {
  local name="$1"
  adb shell service check "$name" 2>/dev/null | tr -d '\r' | grep -Fq "Service $name: found"
}

framework_ready() {
  local boot package_path settings_value
  boot="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  [ "$boot" = "1" ] || return 1
  service_found package || return 1
  service_found activity || return 1
  service_found settings || return 1
  package_path="$(adb shell pm path android 2>/dev/null | tr -d '\r' || true)"
  printf '%s\n' "$package_path" | grep -q '^package:' || return 1
  settings_value="$(adb shell settings get global airplane_mode_on 2>/dev/null | tr -d '\r' || true)"
  [ -n "$settings_value" ] && [ "$settings_value" != "null" ] || return 1
}

echo "Waiting for Android framework readiness: boot_completed + package/activity/settings services + PackageManager + Settings provider."
ready=false
for attempt in $(seq 1 180); do
  if framework_ready; then
    ready=true
    echo "android_framework_ready=true" | tee "$evidence_dir/framework-readiness.txt"
    echo "framework_ready_after_seconds=$((attempt * 5))" | tee -a "$evidence_dir/framework-readiness.txt"
    break
  fi
  if (( attempt % 12 == 0 )); then
    echo "Framework services not ready after $((attempt * 5)) seconds; collecting progress."
    adb shell 'getprop sys.boot_completed; service check package; service check activity; service check settings; cat /proc/uptime' 2>&1 || true
  fi
  sleep 5
done

if [ "$ready" != true ]; then
  echo "Android reported boot completion but required framework services did not become ready." >&2
  capture_diagnostics "readiness-timeout"
  exit 1
fi

install_with_retry() {
  local apk="$1" label="$2" installed=false
  for attempt in 1 2 3; do
    if ! framework_ready; then
      echo "Framework became unavailable before $label install; waiting for recovery (attempt $attempt)." >&2
      for recovery in $(seq 1 36); do
        if framework_ready; then break; fi
        sleep 5
      done
    fi
    if framework_ready && adb install -r "$apk" 2>&1 | tee "$evidence_dir/$label-install-attempt-$attempt.txt"; then
      installed=true
      break
    fi
    echo "$label install attempt $attempt failed; collecting transient-failure diagnostics." >&2
    capture_diagnostics "$label-install-attempt-$attempt"
    sleep 10
  done
  if [ "$installed" != true ]; then
    echo "Could not install $label APK after three attempts." >&2
    capture_diagnostics "$label-install-final"
    return 1
  fi
}

test -s "$app_apk"
test -s "$test_apk"
install_with_retry "$app_apk" "app"
install_with_retry "$test_apk" "instrumentation"

adb shell pm path org.akefadaka.aegis | tee "$evidence_dir/app-install-path.txt"
grep -q '^package:' "$evidence_dir/app-install-path.txt"
adb shell cmd package list packages > "$evidence_dir/installed-packages.txt"
echo "apk_installation_verified=true" | tee "$evidence_dir/apk-installation.txt"
