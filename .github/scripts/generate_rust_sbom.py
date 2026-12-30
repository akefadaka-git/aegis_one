#!/usr/bin/env python3
"""Generate SPDX 2.3 SBOM and a fail-closed Cargo license/notice inventory."""
import argparse
import csv
import hashlib
import json
import re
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
    checksums = {
        (p["name"], p["version"], p.get("source") or ""): p.get("checksum")
        for p in lock.get("package", [])
    }
    resolve = metadata.get("resolve") or {}
    root_id = resolve.get("root")
    all_packages = metadata.get("packages", [])
    root_package = next((p for p in all_packages if p.get("id") == root_id), None)
    if not root_package:
        raise SystemExit("Cargo metadata has no resolved workspace root; refusing an incomplete SBOM.")
    packages = [p for p in all_packages if p.get("id") != root_id]
    packages.sort(key=lambda p: (p["name"].lower(), p["version"], p.get("source") or ""))
    external_packages = [p for p in packages if (p.get("source") or "").startswith(("registry+", "git+"))]
    if not external_packages:
        raise SystemExit("No external Cargo packages found; refusing to emit an empty SBOM.")
    args.output_dir.mkdir(parents=True, exist_ok=True)
    notice_dir = args.output_dir / "third-party-notices"
    notice_dir.mkdir(exist_ok=True)
    spdx_packages, relationships, rows, notices, gaps, notice_gaps, ids = [], [], [], [], [], [], {}

    root_spdx_id = spdx_id(root_package["id"])
    ids[root_package["id"]] = root_spdx_id
    root_purl = "pkg:cargo/" + root_package["name"] + "@" + root_package["version"]
    spdx_packages.append({
        "name": root_package["name"], "SPDXID": root_spdx_id,
        "versionInfo": root_package["version"], "downloadLocation": "NOASSERTION",
        "filesAnalyzed": False, "licenseConcluded": "NOASSERTION",
        "licenseDeclared": root_package.get("license") or "NOASSERTION",
        "copyrightText": "NOASSERTION",
        "sourceInfo": "Workspace root package; manifest: tools/yara-x-android-poc/Cargo.toml",
        "externalRefs": [{
            "referenceCategory": "PACKAGE-MANAGER", "referenceType": "purl",
            "referenceLocator": root_purl
        }]
    })

    for package in packages:
        key = (package["name"], package["version"], package.get("source") or "")
        source = package.get("source") or ""
        external = source.startswith(("registry+", "git+"))
        declared = package.get("license")
        license_file = package.get("license_file")
        if external and not declared and not license_file:
            gaps.append(package["name"] + " " + package["version"] + ": no license expression or license_file")
            declared = "NOASSERTION"
        if source.startswith("registry+") and not checksums.get(key):
            gaps.append(package["name"] + " " + package["version"] + ": missing Cargo.lock SHA-256 checksum")
        if source.startswith("git+") and not re.search(r"#[0-9a-f]{40}$", source):
            gaps.append(package["name"] + " " + package["version"] + ": git source is not pinned to a 40-character commit")
        if not external:
            declared = declared or "NOASSERTION"

        package_id = spdx_id(package["id"])
        ids[package["id"]] = package_id
        copied = []
        if external:
            for source_file in license_files(Path(package["manifest_path"]).parent, license_file):
                try:
                    body = source_file.read_text(encoding="utf-8")
                except (OSError, UnicodeDecodeError):
                    continue
                if not body.strip():
                    continue
                filename = package["name"] + "-" + package["version"] + "-" + source_file.name
                shutil.copyfile(source_file, notice_dir / filename)
                copied.append((filename, body))
            if not copied:
                notice_gaps.append(package["name"] + " " + package["version"] + ": no readable license/notice text")

        checksum = checksums.get(key)
        component = {
            "name": package["name"], "SPDXID": package_id,
            "versionInfo": package["version"],
            "downloadLocation": package.get("repository") or "NOASSERTION",
            "filesAnalyzed": False, "licenseConcluded": "NOASSERTION",
            "licenseDeclared": declared or "NOASSERTION",
            "copyrightText": "NOASSERTION",
            "sourceInfo": "Cargo source: " + (source or "local path dependency")
                + (("; license_file=" + license_file) if license_file else ""),
            "externalRefs": [{
                "referenceCategory": "PACKAGE-MANAGER",
                "referenceType": "purl",
                "referenceLocator": "pkg:cargo/" + package["name"] + "@" + package["version"]
            }]
        }
        if checksum:
            component["checksums"] = [{"algorithm": "SHA256", "checksumValue": checksum}]
        spdx_packages.append(component)
        if external:
            rows.append((package["name"], package["version"], declared or "NOASSERTION",
                         source, checksum or "", ";".join(name for name, _ in copied)))
            notices.append((package["name"], package["version"], declared or "NOASSERTION", copied))
    if gaps:
        (args.output_dir / "PROVENANCE_GAPS.md").write_text(
            "# Cargo provenance blockers\\n\\n" + "\\n".join("- " + item for item in sorted(set(gaps))) + "\\n",
            encoding="utf-8",
        )
        shutil.copyfile(args.lockfile, args.output_dir / "Cargo.lock")
        shutil.copyfile(args.metadata, args.output_dir / "cargo-metadata.json")
        raise SystemExit("Cargo provenance/license evidence gaps; refusing completeness claim:\\n" + "\\n".join(sorted(set(gaps))))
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
    (args.output_dir / "PROVENANCE_GAPS.md").write_text("# Cargo provenance blockers\\n\\nNone.\\n", encoding="utf-8")
    namespace = "https://aegis-one.invalid/spdx/yara-x-cargo/" + hashlib.sha256(args.metadata.read_bytes()).hexdigest()
    document = {
        "spdxVersion": "SPDX-2.3", "dataLicense": "CC0-1.0",
        "SPDXID": "SPDXRef-DOCUMENT",
        "name": "AEGIS ONE isolated YARA-X Android ARM64 Cargo dependencies",
        "documentNamespace": namespace,
        "creationInfo": {
            "creators": ["Tool: aegis-rust-sbom-generator-1.1"],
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
    shutil.copyfile(args.lockfile, args.output_dir / "Cargo.lock")
    shutil.copyfile(args.metadata, args.output_dir / "cargo-metadata.json")
    print("PASS: SPDX 2.3 SBOM: " + str(len(spdx_packages)) + " packages, " + str(len(relationships)) + " dependency edges")
    print("PASS: license inventory: " + str(len(rows)) + " packages, " + str(sum(len(item[3]) for item in notices)) + " copied license/notice texts")
    if notice_gaps:
        print("WARNING: " + str(len(notice_gaps)) + " packages lack readable notice text; see LICENSE_EVIDENCE_GAPS.md")

if __name__ == "__main__":
    main()
