#!/usr/bin/env bash
# Wait for Android framework services after sys.boot_completed. On slow ARM64
# TCG guests, require a stable system_server and service set before installing APKs.
# TCG guests, init may report boot complete before PackageManager is usable.
# Every binder/PackageManager probe is bounded so a hung framework call cannot
# stall diagnostics until the hosted runner is shut down.
set -euo pipefail

serial="${1:?usage: android-guest-readiness.sh SERIAL APP_APK TEST_APK EVIDENCE_DIR}"
app_apk="${2:?missing app APK}"
test_apk="${3:?missing instrumentation APK}"
evidence_dir="${4:?missing evidence directory}"
adb_bin="${ADB_BIN:-adb}"

mkdir -p "$evidence_dir"
adb() { "$adb_bin" -s "$serial" "$@"; }
bounded_adb() {
  local seconds="$1"
  shift
  timeout "${seconds}s" "$adb_bin" -s "$serial" "$@"
}

capture_diagnostics() {
  local suffix="${1:-failure}"
  bounded_adb 8 get-state > "$evidence_dir/adb-state-$suffix.txt" 2>&1 || true
  bounded_adb 8 shell getprop > "$evidence_dir/device-getprop-$suffix.txt" 2>&1 || true
  bounded_adb 8 shell service list > "$evidence_dir/service-list-$suffix.txt" 2>&1 || true
  bounded_adb 8 shell ps -A > "$evidence_dir/process-list-$suffix.txt" 2>&1 || true
  bounded_adb 8 shell df -h > "$evidence_dir/device-disk-$suffix.txt" 2>&1 || true
  bounded_adb 12 logcat -b all -d -v threadtime > "$evidence_dir/logcat-$suffix.txt" 2>&1 || true
}

probe_framework() {
  local label="$1" name output
  local probe_file="$evidence_dir/framework-probe-$label.txt"
  {
    echo "probe=$label"
    echo "host_time_utc=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    for property in sys.boot_completed init.svc.zygote init.svc.system_server; do
      output="$(bounded_adb 6 shell getprop "$property" 2>&1 | tr -d '\r' || true)"
      printf 'property[%s]=%s\n' "$property" "${output:-<no response>}"
    done
    for name in package activity settings window; do
      output="$(bounded_adb 6 shell service check "$name" 2>&1 | tr -d '\r' || true)"
      printf 'service[%s]=%s\n' "$name" "${output:-<no response>}"
    done
    output="$(bounded_adb 10 shell pm path android 2>&1 | tr -d '\r' || true)"
    printf 'package_manager_pm_path=%s\n' "${output:-<no response>}"
    output="$(bounded_adb 10 shell settings get global airplane_mode_on 2>&1 | tr -d '\r' || true)"
    printf 'settings_provider_airplane_mode=%s\n' "${output:-<no response>}"
    output="$(bounded_adb 8 shell cat /proc/uptime 2>&1 | tr -d '\r' || true)"
    printf 'guest_uptime=%s\n' "${output:-<no response>}"
  } | tee "$probe_file"
}

framework_ready() {
  local stamp boot system_server_state package_service activity_service settings_service package_path settings_value
  stamp="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  boot="$(bounded_adb 6 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  system_server_state="$(bounded_adb 6 shell getprop init.svc.system_server 2>/dev/null | tr -d '\r' || true)"
  package_service="$(bounded_adb 6 shell service check package 2>&1 | tr -d '\r' || true)"
  activity_service="$(bounded_adb 6 shell service check activity 2>&1 | tr -d '\r' || true)"
  settings_service="$(bounded_adb 6 shell service check settings 2>&1 | tr -d '\r' || true)"
  package_path="$(bounded_adb 10 shell pm path android 2>&1 | tr -d '\r' || true)"
  settings_value="$(bounded_adb 10 shell settings get global airplane_mode_on 2>&1 | tr -d '\r' || true)"
  {
    printf 'time=%s boot_completed=%s system_server=%s\n' "$stamp" "${boot:-<no response>}" "${system_server_state:-<no response>}"
    printf 'service_package=%s\n' "${package_service:-<no response>}"
    printf 'service_activity=%s\n' "${activity_service:-<no response>}"
    printf 'service_settings=%s\n' "${settings_service:-<no response>}"
    printf 'package_manager_pm_path=%s\n' "${package_path:-<no response>}"
    printf 'settings_provider_airplane_mode=%s\n' "${settings_value:-<no response>}"
  } >> "$evidence_dir/framework-readiness-checks.txt"

  [ "$boot" = "1" ] || return 1
  [ "$system_server_state" = "running" ] || return 1
  printf '%s\n' "$package_service" | grep -Fq "Service package: found" || return 1
  printf '%s\n' "$activity_service" | grep -Fq "Service activity: found" || return 1
  printf '%s\n' "$settings_service" | grep -Fq "Service settings: found" || return 1
  printf '%s\n' "$package_path" | grep -q '^package:' || return 1
  [ -n "$settings_value" ] && [ "$settings_value" != "null" ]
}

trap 'capture_diagnostics runner-signal; exit 143' TERM INT

echo "Waiting for Android framework readiness: boot_completed + package/activity/settings services + responsive PackageManager + Settings provider."
ready=false
probe_framework "initial"
for attempt in $(seq 1 180); do
  if framework_ready; then
    ready=true
    echo "android_framework_ready=true" | tee "$evidence_dir/framework-readiness.txt"
    echo "framework_ready_after_seconds=$((attempt * 5))" | tee -a "$evidence_dir/framework-readiness.txt"
    break
  fi
  if (( attempt % 2 == 0 )); then
    echo "Framework readiness probe after $((attempt * 5)) seconds:"
    probe_framework "attempt-$attempt"
  fi
  sleep 5
done

if [ "$ready" != true ]; then
  echo "Android framework services did not become fully responsive before timeout." >&2
  capture_diagnostics "readiness-timeout"
  exit 1
fi

echo "Requiring six consecutive healthy framework probes before APK installation."
stable_passes=0
for attempt in $(seq 1 18); do
  if framework_ready; then
    stable_passes=$((stable_passes + 1))
    echo "framework_stability_probe=$attempt consecutive_passes=$stable_passes/6" | tee -a "$evidence_dir/framework-readiness-checks.txt"
    if [ "$stable_passes" -ge 6 ]; then
      echo "android_framework_stable=true" | tee -a "$evidence_dir/framework-readiness.txt"
      break
    fi
  else
    stable_passes=0
    echo "Framework stability probe failed at attempt $attempt; resetting the stability window." >&2
    if (( attempt % 3 == 0 )); then
      probe_framework "stability-$attempt"
      capture_diagnostics "stability-$attempt"
    fi
  fi
  sleep 10
done
if [ "$stable_passes" -lt 6 ]; then
  echo "Android framework did not remain stable for six consecutive probes." >&2
  capture_diagnostics "stability-timeout"
  exit 1
fi

install_with_retry() {
  local apk="$1" label="$2" installed=false
  for attempt in 1 2 3; do
    if ! framework_ready; then
      echo "Framework became unavailable before $label install; waiting for recovery (attempt $attempt)." >&2
      probe_framework "$label-install-recovery-$attempt"
      for recovery in $(seq 1 36); do
        if framework_ready; then break; fi
        sleep 5
      done
    fi
    if framework_ready && bounded_adb 90 install -r "$apk" 2>&1 | tee "$evidence_dir/$label-install-attempt-$attempt.txt"; then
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

bounded_adb 15 shell pm path org.akefadaka.aegis | tee "$evidence_dir/app-install-path.txt"
grep -q '^package:' "$evidence_dir/app-install-path.txt"
bounded_adb 15 shell cmd package list packages > "$evidence_dir/installed-packages.txt"
echo "apk_installation_verified=true" | tee "$evidence_dir/apk-installation.txt"
