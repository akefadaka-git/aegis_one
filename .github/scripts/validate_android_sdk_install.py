#!/usr/bin/env python3
"""Verify exact stable Android SDK package revisions installed by install-android-sdk.sh."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

EXPECTED = {
    "platform-tools": "37.0.3",
    "platforms;android-35": "2",
    "platforms;android-36": "2",
    "build-tools;36.0.0": "36.0.0",
    "ndk;27.2.12479018": "27.2.12479018",
    "cmake;3.22.1": "3.22.1",
    "system-images;android-35;default;arm64-v8a": "2",
}


def fail(message: str) -> None:
    raise SystemExit("Android SDK package validation failed: " + message)


def main() -> None:
    if len(sys.argv) < 3:
        fail("usage: validate_android_sdk_install.py SDKMANAGER_LIST REQUESTED_PACKAGE...")
    report = Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace")
    match = re.search(
        r"Installed packages:\s*(.*?)(?:Available Packages:|$)",
        report,
        flags=re.IGNORECASE | re.DOTALL,
    )
    if not match:
        fail("sdkmanager output has no Installed packages section")

    installed: dict[str, str] = {}
    for line in match.group(1).splitlines():
        if "|" not in line:
            continue
        fields = [field.strip() for field in line.split("|")]
        if len(fields) < 2 or fields[0].lower() in {"path", "-------"}:
            continue
        installed[fields[0]] = fields[1]

    requested = sys.argv[2:]
    verified = {}
    for package in requested:
        expected = EXPECTED.get(package)
        if expected is None:
            fail(f"requested package has no reviewed exact revision: {package}")
        actual = installed.get(package)
        if actual != expected:
            fail(f"{package} revision mismatch: expected {expected!r}, found {actual!r}")
        verified[package] = actual
        print(f"PASS {package}={actual}")

    output = Path("artifacts/android-sdk/installed-package-versions.json")
    output.write_text(json.dumps({
        "sdkmanager_channel": 0,
        "verified_packages": verified,
        "all_installed_packages": installed,
    }, indent=2, sort_keys=True) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
