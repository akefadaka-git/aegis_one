#!/usr/bin/env python3
"""Generate SPDX 2.3 SBOM and a fail-closed Cargo license/notice inventory."""
import argparse
import csv
import hashlib
import json
import shutil
import tomllib
from datetime import datetime, timezone
from pathlib import Path

def spdx_id(value):
    return "SPDXRef-Package-" + hashlib.sha256(value.encode()).hexdigest()[:20]

def license_files(directory, declared_file):
    candidates = [directory / declared_file] if declared_file else []
    for pattern in ("LICENSE", "LICENSE-*", "LICENSE.*", "LICENCE", "LICENCE-*", "LICENCE.*", "COPYING", "COPYING-*", "COPYING.*", "NOTICE", "NOTICE-*", "NOTICE.*", "COPYRIGHT", "COPYRIGHT.*"):
        candidates.extend(sorted(directory.glob(pattern)))
    found, seen = [], set()
    for path in candidates:
        if path.is_file() and path.resolve() not in seen:
            seen.add(path.resolve())
            found.append(path)
    return found

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--metadata", required=True, type=Path)
    parser.add_argument("--lockfile", required=True, type=Path)
    parser.add_argument("--output-dir", required=True, type=Path)
    args = parser.parse_args()
    metadata = json.loads(args.metadata.read_text(encoding="utf-8"))
    lock = tomllib.loads(args.lockfile.read_text(encoding="utf-8"))
    checksums = {(p["name"], p["version"]): p.get("checksum") for p in lock.get("package", [])}
    packages = [p for p in metadata.get("packages", []) if (p.get("source") or "").startswith(("registry+", "git+"))]
    packages.sort(key=lambda p: (p["name"].lower(), p["version"], p.get("source") or ""))
    if not packages:
        raise SystemExit("No external Cargo packages found; refusing to emit an empty SBOM.")
    args.output_dir.mkdir(parents=True, exist_ok=True)
    notice_dir = args.output_dir / "third-party-notices"
    notice_dir.mkdir(exist_ok=True)
    spdx_packages, relationships, rows, notices, gaps, notice_gaps, ids = [], [], [], [], [], [], {}
    for package in packages:
        key = (package["name"], package["version"])
        package_id = spdx_id(package["id"])
        ids[package["id"]] = package_id
        declared = package.get("license")
        license_file = package.get("license_file")
        if not declared and not license_file:
            gaps.append(package["name"] + " " + package["version"] + ": no license expression or license_file")
            declared = "NOASSERTION"
        copied = []
        for source in license_files(Path(package["manifest_path"]).parent, license_file):
            try:
                body = source.read_text(encoding="utf-8")
            except (OSError, UnicodeDecodeError):
                continue
            if not body.strip():
                continue
            filename = package["name"] + "-" + package["version"] + "-" + source.name
            shutil.copyfile(source, notice_dir / filename)
            copied.append((filename, body))
        if not copied:
            # Keep missing notice text visible without suppressing the SPDX SBOM
            # or preventing the independent Android runtime acceptance checks.
            notice_gaps.append(package["name"] + " " + package["version"] + ": no readable license/notice text")
        checksum = checksums.get(key)
        component = {
            "name": package["name"], "SPDXID": package_id,
            "versionInfo": package["version"],
            "downloadLocation": package.get("repository") or "NOASSERTION",
            "filesAnalyzed": False, "licenseConcluded": "NOASSERTION",
            "licenseDeclared": declared or "NOASSERTION",
            "copyrightText": "NOASSERTION",
            "externalRefs": [{
                "referenceCategory": "PACKAGE-MANAGER",
                "referenceType": "purl",
                "referenceLocator": "pkg:cargo/" + package["name"] + "@" + package["version"]
            }]
        }
        if checksum:
            component["checksums"] = [{"algorithm": "SHA256", "checksumValue": checksum}]
        spdx_packages.append(component)
        rows.append((package["name"], package["version"], declared or "NOASSERTION",
                     (package.get("source") or ""), checksum or "", ";".join(name for name, _ in copied)))
        notices.append((package["name"], package["version"], declared or "NOASSERTION", copied))
    if gaps:
        raise SystemExit("License evidence gaps; refusing completeness claim:\n" + "\n".join(sorted(set(gaps))))
    for node in (metadata.get("resolve") or {}).get("nodes", []):
        source_id = ids.get(node["id"])
        if not source_id:
            continue
        for dependency in node.get("deps", []):
            target_id = ids.get(dependency.get("pkg"))
            if target_id:
                relationships.append({"spdxElementId": source_id, "relationshipType": "DEPENDS_ON",
                                      "relatedSpdxElement": target_id})
    for package_id in ids.values():
        relationships.append({"spdxElementId": "SPDXRef-DOCUMENT", "relationshipType": "DESCRIBES",
                              "relatedSpdxElement": package_id})
    namespace = "https://aegis-one.invalid/spdx/yara-x-cargo/" + hashlib.sha256(args.metadata.read_bytes()).hexdigest()
    document = {
        "spdxVersion": "SPDX-2.3", "dataLicense": "CC0-1.0",
        "SPDXID": "SPDXRef-DOCUMENT",
        "name": "AEGIS ONE isolated YARA-X Android ARM64 Cargo dependencies",
        "documentNamespace": namespace,
        "creationInfo": {
            "creators": ["Tool: aegis-rust-sbom-generator-1.0"],
            "created": datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")
        },
        "packages": spdx_packages, "relationships": relationships
    }
    (args.output_dir / "bom.spdx.json").write_text(json.dumps(document, indent=2) + "\n", encoding="utf-8")
    with (args.output_dir / "licenses.csv").open("w", newline="", encoding="utf-8") as output:
        writer = csv.writer(output)
        writer.writerow(["name", "version", "declared_license", "source", "cargo_lock_sha256", "notice_files"])
        writer.writerows(rows)
    lines = ["# Third-party license and notice inventory", "",
             "Generated from resolved Cargo metadata and Cargo.lock. License texts are copied from each resolved package source.", ""]
    for name, version, expression, texts in notices:
        lines.extend(["## " + name + " " + version, "", "Declared license: " + expression, ""])
        for filename, body in texts:
            lines.extend(["### " + filename, "", "LICENSE TEXT BEGIN", body.rstrip(), "LICENSE TEXT END", ""])
    (args.output_dir / "THIRD_PARTY_NOTICES.md").write_text("\n".join(lines), encoding="utf-8")
    gap_report = ["# License text evidence gaps", "",
                  "Cargo license metadata is recorded in the SPDX SBOM, but no readable license/notice file was available for these resolved packages. This is an explicit exception list, not a claim that notice-text collection is complete.", ""]
    gap_report.extend("- " + item for item in sorted(set(notice_gaps)))
    (args.output_dir / "LICENSE_EVIDENCE_GAPS.md").write_text("\n".join(gap_report) + "\n", encoding="utf-8")
    print("PASS: SPDX 2.3 SBOM: " + str(len(spdx_packages)) + " packages, " + str(len(relationships)) + " dependency edges")
    print("PASS: license inventory: " + str(len(rows)) + " packages, " + str(sum(len(item[3]) for item in notices)) + " copied license/notice texts")
    if notice_gaps:
        print("WARNING: " + str(len(notice_gaps)) + " packages lack readable notice text; see LICENSE_EVIDENCE_GAPS.md")

if __name__ == "__main__":
    main()
