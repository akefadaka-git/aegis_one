#!/usr/bin/env python3
"""Fail-closed validation for Gradle wrapper, dependency locks and verification metadata."""
from __future__ import annotations

from datetime import datetime, timezone
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

WRAPPER_DISTRIBUTION_SHA256 = "20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78"
WRAPPER_JAR_SHA256 = "81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f"
XML_NS = "{https://schema.gradle.org/dependency-verification}"


def fail(message: str) -> None:
    raise SystemExit("Gradle provenance validation failed: " + message)


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def validate(require_strict: bool = False) -> dict:
    wrapper_props = Path("gradle/wrapper/gradle-wrapper.properties")
    wrapper_jar = Path("gradle/wrapper/gradle-wrapper.jar")
    build_script = Path("build.gradle.kts")
    gradle_props = Path("gradle.properties")
    settings = Path("settings.gradle.kts")
    verification = Path("gradle/verification-metadata.xml")

    for path in (wrapper_props, wrapper_jar, build_script, gradle_props, settings, verification):
        if not path.is_file():
            fail(f"required file missing: {path}")

    wrapper_values = {}
    for line in wrapper_props.read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            wrapper_values[key.strip()] = value.strip()
    expected_url = r"https\://services.gradle.org/distributions/gradle-8.13-bin.zip"
    if wrapper_values.get("distributionUrl") != expected_url:
        fail("Gradle wrapper distribution URL is not the approved pinned Gradle 8.13 binary distribution")
    if wrapper_values.get("distributionSha256Sum") != WRAPPER_DISTRIBUTION_SHA256:
        fail("Gradle wrapper distributionSha256Sum does not match the official Gradle 8.13 checksum")
    wrapper_jar_sha = sha256(wrapper_jar)
    if wrapper_jar_sha != WRAPPER_JAR_SHA256:
        fail("Gradle wrapper JAR SHA-256 does not match the official Gradle 8.13 wrapper JAR")

    build_text = build_script.read_text(encoding="utf-8")
    if "dependencyLocking" not in build_text or "lockAllConfigurations()" not in build_text:
        fail("all-project dependency locking is not enabled")
    gradle_properties = gradle_props.read_text(encoding="utf-8").splitlines()
    if require_strict and "org.gradle.dependency.verification=strict" not in gradle_properties:
        fail("Gradle dependency verification is not explicitly set to strict")

    settings_text = settings.read_text(encoding="utf-8")
    project_ids = sorted(set(re.findall(r'"(:[^"]+)"', settings_text)))
    if not project_ids:
        fail("no included Gradle subprojects were found in settings.gradle.kts")
    lockfiles = []
    lock_entries = []
    for project_id in project_ids:
        project_dir = Path(project_id.lstrip(":").replace(":", "/"))
        lockfile = project_dir / "gradle.lockfile"
        if not lockfile.is_file():
            fail(f"dependency lockfile missing for included project {project_id}: {lockfile}")
        lockfiles.append(lockfile.as_posix())
        for raw in lockfile.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or line == "empty=":
                continue
            if "=" not in line:
                fail(f"malformed Gradle lock entry in {lockfile}: {line}")
            coordinate = line.split("=", 1)[0]
            version = coordinate.rsplit(":", 1)[-1]
            if not version or "+" in version or "SNAPSHOT" in version.upper() or version.lower().startswith("latest"):
                fail(f"dynamic or changing dependency version in {lockfile}: {coordinate}")
            lock_entries.append(coordinate)
    if not lock_entries:
        fail("Gradle lockfiles contain no locked dependency coordinates")

    try:
        root = ET.parse(verification).getroot()
    except ET.ParseError as exc:
        fail(f"verification-metadata.xml is not valid XML: {exc}")
    if root.tag != XML_NS + "verification-metadata":
        fail("verification-metadata.xml has an unexpected namespace/root element")
    configuration = root.find(XML_NS + "configuration")
    if configuration is None:
        fail("verification-metadata.xml has no configuration section")
    verify_metadata = configuration.find(XML_NS + "verify-metadata")
    if verify_metadata is None or (verify_metadata.text or "").strip().lower() != "true":
        fail("Gradle metadata verification must be enabled")
    verify_signatures = configuration.find(XML_NS + "verify-signatures")
    if verify_signatures is not None and (verify_signatures.text or "").strip().lower() != "false":
        fail("unexpected signature verification mode; review and pin required signing keys first")
    if root.find(".//" + XML_NS + "trusted-artifacts") is not None:
        fail("trusted-artifacts bypasses checksum verification and is not permitted")
    if root.find(".//" + XML_NS + "trust") is not None:
        fail("unreviewed trust rule bypasses dependency verification")

    components = root.findall(".//" + XML_NS + "component")
    if not components:
        fail("verification metadata contains no components")
    artifact_count = 0
    checksum_count = 0
    coordinates = []
    for component in components:
        group = component.get("group", "")
        name = component.get("name", "")
        version = component.get("version", "")
        if not group or not name or not version:
            fail("verification metadata contains a component with incomplete coordinates")
        if "+" in version or "SNAPSHOT" in version.upper() or version.lower().startswith("latest"):
            fail(f"dynamic or changing dependency in verification metadata: {group}:{name}:{version}")
        coordinates.append(f"{group}:{name}:{version}")
        artifacts = component.findall(XML_NS + "artifact")
        if not artifacts:
            fail(f"component has no artifact checksum records: {group}:{name}:{version}")
        for artifact in artifacts:
            artifact_count += 1
            hashes = artifact.findall(XML_NS + "sha256")
            if not hashes:
                fail(f"artifact has no SHA-256 verification entry: {artifact.get('name', '<unnamed>')}")
            for digest in hashes:
                value = (digest.get("value") or "").lower()
                if not re.fullmatch(r"[0-9a-f]{64}", value):
                    fail(f"invalid SHA-256 checksum in verification metadata: {artifact.get('name', '<unnamed>')}")
                checksum_count += 1
    if not artifact_count or not checksum_count:
        fail("verification metadata contains no artifact SHA-256 checksums")

    lock_digest = hashlib.sha256()
    for name in sorted(lockfiles):
        path = Path(name)
        lock_digest.update(name.encode("utf-8") + b"\0")
        lock_digest.update(path.read_bytes())
    verification_sha = sha256(verification)
    summary = {
        "source_sha": os.environ.get("GITHUB_SHA", "unknown"),
        "gradle_version": "8.13",
        "wrapper_distribution_sha256": WRAPPER_DISTRIBUTION_SHA256,
        "wrapper_jar_sha256": wrapper_jar_sha,
        "verification_metadata_sha256": verification_sha,
        "lockfiles": lockfiles,
        "lockfiles_sha256": lock_digest.hexdigest(),
        "lockfile_count": len(lockfiles),
        "lock_entry_count": len(lock_entries),
        "verification_component_count": len(components),
        "verification_artifact_count": artifact_count,
        "verification_sha256_count": checksum_count,
        "trusted_artifact_bypass_count": 0,
        "dependency_coordinates": sorted(set(coordinates)),
        "generated_at_utc": datetime.now(timezone.utc).isoformat(),
        "bootstrap_note": "Checksums were generated from the configured repositories on an isolated GitHub-hosted runner; dependency coordinates and repository provenance require review before acceptance."
    }
    output = Path("artifacts/gradle-provenance/summary.json")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(summary, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print(
        "PASS Gradle provenance: "
        f"{len(lockfiles)} project lockfiles, {len(lock_entries)} locked coordinates, "
        f"{len(components)} verified components, {artifact_count} artifacts, "
        f"{checksum_count} SHA-256 entries; wrapper distribution and JAR hashes match."
    )
    return summary


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--require-strict", action="store_true")
    arguments = parser.parse_args()
    validate(require_strict=arguments.require_strict)
