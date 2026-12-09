#!/usr/bin/env bash
set -euo pipefail

log_dir="${GRADLE_CI_LOG_DIR:-${RUNNER_TEMP:-/tmp}/gradle-ci-retry}"
mkdir -p "$log_dir"

for attempt in 1 2 3 4 5; do
  log_file="$log_dir/gradle-attempt-$attempt.log"
  echo "Gradle attempt $attempt/5; log: $log_file"
  set +e
  ./gradlew --no-daemon --max-workers=2 --stacktrace "$@" 2>&1 | tee "$log_file"
  status=${PIPESTATUS[0]}
  set -e

  if [ "$status" -eq 0 ]; then
    echo "Gradle completed successfully on attempt $attempt."
    exit 0
  fi

  if [ "$attempt" -lt 5 ] && grep -Eqi 'HTTP[[:space:]]*429|status code 429|Too Many Requests' "$log_file"; then
    delay=$((attempt * 30))
    echo "Maven repository throttled this attempt (HTTP 429); retrying with bounded backoff after ${delay}s."
    sleep "$delay"
    continue
  fi

  echo "Gradle failed with exit code $status; failure is not a retryable Maven HTTP 429 or five-attempt retry budget is exhausted." >&2
  exit "$status"
done
exit 1
