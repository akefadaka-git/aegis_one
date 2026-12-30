#!/usr/bin/env python3
"""Validate complete project-level and aggregate CycloneDX dependency evidence."""
import json
import csv
import hashlib
import re
import tomllib
import sys
from collections import deque
from pathlib import Path

DIRECT_BOMS = {
    "app": Path("app/build/reports/cyclonedx-direct/bom.json"),
    "security-state": Path("core/security-state/build/reports/cyclonedx-direct/bom.json"),
    "policy": Path("core/policy/build/reports/cyclonedx-direct/bom.json"),
    "offline-policy": Path("core/offline-policy/build/reports/cyclonedx-direct/bom.json"),
    "audit": Path("core/audit/build/reports/cyclonedx-direct/bom.json"),
    "vault": Path("core/vault/build/reports/cyclonedx-direct/bom.json"),
    "android-capabilities": Path("platform/android-capabilities/build/reports/cyclonedx-direct/bom.json"),
}
AGGREGATE = Path("build/reports/cyclonedx/bom.json")
GROUP = "org.akefadaka.aegis"
PROJECT_REFS = {
    name: f"pkg:maven/{GROUP}/{name}@0.1.0?project_path=%3A{path}"
    for name, path in {
        "app": "app",
        "security-state": "core%3Asecurity-state",
        "policy": "core%3Apolicy",
        "offline-policy": "core%3Aoffline-policy",
        "audit": "core%3Aaudit",
        "vault": "core%3Avault",
        "android-capabilities": "platform%3Aandroid-capabilities",
    }.items()
}
EXPECTED_EDGES = {
    "app": {"security-state", "policy", "offline-policy", "audit", "android-capabilities"},
    "policy": {"security-state"},
    "offline-policy": {"security-state"},
    "android-capabilities": {"security-state"},
}


def load_bom(path: Path) -> dict:
    if not path.is_file():
        raise ValueError(f"missing SBOM: {path}")
    try:
        bom = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"unreadable SBOM {path}: {exc}") from exc
    if bom.get("bomFormat") != "CycloneDX" or not bom.get("specVersion") or not bom.get("serialNumber"):
        raise ValueError(f"{path}: invalid CycloneDX document metadata")
    return bom


def graph_for(path: Path, bom: dict):
    root_ref = ((bom.get("metadata") or {}).get("component") or {}).get("bom-ref")
    if not root_ref:
        raise ValueError(f"{path}: metadata.component.bom-ref is missing")
    components = bom.get("components") or []
    component_refs = {item.get("bom-ref") for item in components if item.get("bom-ref")}
    known_refs = component_refs | {root_ref}
    graph = {}
    for node in bom.get("dependencies") or []:
        ref = node.get("ref")
        if not ref:
            raise ValueError(f"{path}: dependency node has no ref")
        if ref not in known_refs:
            raise ValueError(f"{path}: dependency node ref is absent from metadata/components: {ref}")
        children = set(node.get("dependsOn") or [])
        unknown = children - known_refs
        if unknown:
            raise ValueError(f"{path}: unresolved dependency targets from {ref}: {sorted(unknown)}")
        graph[ref] = children
    return root_ref, component_refs, graph


def reachable_from(root_ref, graph):
    seen, queue = set(), deque([root_ref])
    while queue:
        ref = queue.popleft()
        if ref in seen:
            continue
        seen.add(ref)
        queue.extend(graph.get(ref, set()) - seen)
    return seen


def validate_direct(name: str, path: Path, bom: dict):
    root_ref, component_refs, graph = graph_for(path, bom)
    if root_ref not in graph:
        if name == "vault" and not component_refs and not graph:
            return root_ref, component_refs, graph
        raise ValueError(f"{path}: project metadata root is absent from dependency graph")
    if not graph[root_ref]:
        raise ValueError(f"{path}: project root has no dependency edges")
    seen = reachable_from(root_ref, graph)
    unreachable = component_refs - seen
    if unreachable:
        raise ValueError(f"{path}: disconnected components: {sorted(unreachable)}")

    for dep_name in EXPECTED_EDGES.get(name, set()):
        expected = PROJECT_REFS[dep_name]
        if expected not in graph[root_ref]:
            raise ValueError(f"{path}: expected direct project dependency {dep_name} is absent from root edges")
    return root_ref, component_refs, graph


RUST_SBOM = Path("artifacts/rust-sbom/bom.spdx.json")
RUST_METADATA = Path("artifacts/rust-sbom/cargo-metadata.json")
RUST_LOCK = Path("artifacts/rust-sbom/Cargo.lock")
RUST_NOTICES = Path("artifacts/rust-sbom/THIRD_PARTY_NOTICES.md")
RUST_LICENSES = Path("artifacts/rust-sbom/licenses.csv")
RUST_GAPS = Path("artifacts/rust-sbom/LICENSE_EVIDENCE_GAPS.md")
RUST_PROVENANCE_GAPS = Path("artifacts/rust-sbom/PROVENANCE_GAPS.md")
RUST_NOTICE_DIR = Path("artifacts/rust-sbom/third-party-notices")


def rust_spdx_id(package_id: str) -> str:
    return "SPDXRef-Package-" + hashlib.sha256(package_id.encode()).hexdigest()[:20]


def validate_rust_sbom() -> None:
    for path in (RUST_SBOM, RUST_METADATA, RUST_LOCK, RUST_NOTICES, RUST_LICENSES, RUST_GAPS, RUST_PROVENANCE_GAPS):
        if not path.is_file():
            raise ValueError(f"missing Rust/Cargo SBOM evidence: {path}")
    try:
        bom = json.loads(RUST_SBOM.read_text(encoding="utf-8"))
        metadata = json.loads(RUST_METADATA.read_text(encoding="utf-8"))
        lock = tomllib.loads(RUST_LOCK.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError, tomllib.TOMLDecodeError) as exc:
        raise ValueError(f"unreadable Rust/Cargo SBOM evidence: {exc}") from exc

    if bom.get("spdxVersion") != "SPDX-2.3" or bom.get("dataLicense") != "CC0-1.0":
        raise ValueError("Rust SBOM must be SPDX 2.3 with CC0-1.0 document data license")
    resolve = metadata.get("resolve") or {}
    root_id = resolve.get("root")
    package_metadata = metadata.get("packages") or []
    if not root_id or not any(p.get("id") == root_id for p in package_metadata):
        raise ValueError("Cargo metadata has no workspace root package")

    components = bom.get("packages") or []
    by_spdx_id = {p.get("SPDXID"): p for p in components if p.get("SPDXID")}
    expected_ids = {p["id"]: rust_spdx_id(p["id"]) for p in package_metadata}
    if len(by_spdx_id) != len(components) or set(by_spdx_id) != set(expected_ids.values()):
        raise ValueError("Rust SBOM package set does not exactly cover resolved Cargo metadata")

    for package in package_metadata:
        component = by_spdx_id[expected_ids[package["id"]]]
        source = package.get("source") or ""
        expected_source = "Cargo source: " + (source or "local path dependency")
        if not component.get("sourceInfo", "").startswith(expected_source):
            raise ValueError(f"Rust SBOM source provenance mismatch: {package['name']} {package['version']}")
        expected_purl = "pkg:cargo/" + package["name"] + "@" + package["version"]
        if not any(ref.get("referenceType") == "purl" and ref.get("referenceLocator") == expected_purl
                   for ref in component.get("externalRefs", [])):
            raise ValueError(f"Rust SBOM purl missing: {package['name']} {package['version']}")
        if component.get("name") != package.get("name") or component.get("versionInfo") != package.get("version"):
            raise ValueError(f"Rust SBOM identity mismatch for {package.get('name')} {package.get('version')}")
        source = package.get("source") or ""
        if source.startswith(("registry+", "git+")) and component.get("licenseDeclared") == "NOASSERTION" and not package.get("license_file"):
            raise ValueError(f"external Cargo package lacks declared license evidence: {package['name']} {package['version']}")
        if source.startswith("git+") and not re.search(r"#[0-9a-f]{40}$", source):
            raise ValueError(f"Cargo git dependency is not commit-pinned: {package['name']} {package['version']}")

    lock_packages = lock.get("package", [])
    lock_by_key = {(p["name"], p["version"], p.get("source") or ""): p for p in lock_packages}
    for package in package_metadata:
        source = package.get("source") or ""
        if not source.startswith("registry+"):
            continue
        locked = lock_by_key.get((package["name"], package["version"], source))
        if not locked or not locked.get("checksum"):
            raise ValueError(f"registry package missing Cargo.lock checksum: {package['name']} {package['version']}")
        component = by_spdx_id[expected_ids[package["id"]]]
        expected_checksum = locked["checksum"]
        actual_checksums = {
            item.get("checksumValue") for item in component.get("checksums", [])
            if item.get("algorithm") == "SHA256"
        }
        if expected_checksum not in actual_checksums:
            raise ValueError(f"Rust SBOM checksum mismatch: {package['name']} {package['version']}")

    external_keys = {
        (p["name"], p["version"], p.get("source") or "") for p in package_metadata
        if (p.get("source") or "").startswith(("registry+", "git+"))
    }
    with RUST_LICENSES.open(newline="", encoding="utf-8") as stream:
        inventory_rows = list(csv.DictReader(stream))
    inventory_keys = {(row["name"], row["version"], row["source"]) for row in inventory_rows}
    if inventory_keys != external_keys:
        raise ValueError("Rust license inventory does not cover every external Cargo package")
    inventory_by_key = {(row["name"], row["version"], row["source"]): row for row in inventory_rows}
    notices_text = RUST_NOTICES.read_text(encoding="utf-8")
    gaps_text = RUST_GAPS.read_text(encoding="utf-8")
    provenance_gaps = [
        line for line in RUST_PROVENANCE_GAPS.read_text(encoding="utf-8").splitlines()
        if line.startswith("- ")
    ]
    if provenance_gaps:
        raise ValueError("Rust SBOM has unresolved Cargo provenance blockers")
    for package in package_metadata:
        source = package.get("source") or ""
        if not source.startswith(("registry+", "git+")):
            continue
        row = inventory_by_key[(package["name"], package["version"], source)]
        if row.get("source") != source:
            raise ValueError(f"Rust license inventory source mismatch: {package['name']} {package['version']}")
        notice_files = [name for name in row.get("notice_files", "").split(";") if name]
        if notice_files:
            for name in notice_files:
                if not (RUST_NOTICE_DIR / name).is_file() or name not in notices_text:
                    raise ValueError(f"Rust third-party notice file missing from evidence: {name}")
        elif f"- {row['name']} {row['version']}:" not in gaps_text:
            raise ValueError(f"Rust package without notice text is absent from gap report: {row['name']} {row['version']}")

    relationships = bom.get("relationships") or []
    relation_set = {
        (item.get("spdxElementId"), item.get("relationshipType"), item.get("relatedSpdxElement"))
        for item in relationships
    }
    known_ids = set(by_spdx_id) | {"SPDXRef-DOCUMENT"}
    for item in relationships:
        if item.get("spdxElementId") not in known_ids or item.get("relatedSpdxElement") not in known_ids:
            raise ValueError("Rust SBOM contains an unresolved SPDX relationship")
    for component_id in by_spdx_id:
        if ("SPDXRef-DOCUMENT", "DESCRIBES", component_id) not in relation_set:
            raise ValueError(f"Rust SBOM document does not describe {component_id}")
    for node in resolve.get("nodes", []):
        source_id = expected_ids.get(node.get("id"))
        if not source_id:
            raise ValueError("Cargo resolve graph references an unknown source package")
        for dependency in node.get("deps", []):
            target_id = expected_ids.get(dependency.get("pkg"))
            if not target_id or (source_id, "DEPENDS_ON", target_id) not in relation_set:
                raise ValueError("Rust SBOM is missing a Cargo dependency edge")

    lock_copy = RUST_LOCK.read_bytes()
    original_lock = Path("tools/yara-x-android-poc/Cargo.lock").read_bytes()
    if hashlib.sha256(lock_copy).digest() != hashlib.sha256(original_lock).digest():
        raise ValueError("preserved Cargo.lock differs from the source lockfile")
    notice_gap_count = sum(1 for line in gaps_text.splitlines() if line.startswith("- "))
    print(
        f"PASS {RUST_SBOM}: {len(components)} packages; "
        f"{sum(1 for r in relationships if r.get('relationshipType') == 'DEPENDS_ON')} dependency edges; "
        f"registry checksums matched; {notice_gap_count} notice-text gaps recorded"
    )
    if notice_gap_count:
        print("WARNING: third-party notice-text gaps remain open; inspect LICENSE_EVIDENCE_GAPS.md")


def main() -> int:
    try:
        direct_results = {}
        for name, path in DIRECT_BOMS.items():
            bom = load_bom(path)
            result = validate_direct(name, path, bom)
            direct_results[name] = result
            _, components, graph = result
            print(f"PASS {path}: {len(components)} components; {sum(map(len, graph.values()))} edges")

        aggregate = load_bom(AGGREGATE)
        root_ref, component_refs, graph = graph_for(AGGREGATE, aggregate)
        if not graph:
            raise ValueError(f"{AGGREGATE}: dependency graph is empty")
        # The aggregate metadata root represents the Gradle build root, which has no
        # source dependencies of its own. CycloneDX may therefore omit that root from
        # the dependency graph. Every actual project/library component must still be
        # represented as a graph node or edge.
        represented = set(graph)
        for children in graph.values():
            represented.update(children)
        missing = component_refs - represented
        if missing:
            raise ValueError(f"{AGGREGATE}: components missing from dependency graph: {sorted(missing)}")

        for name, expected_ref in PROJECT_REFS.items():
            if expected_ref not in component_refs:
                raise ValueError(f"{AGGREGATE}: missing expected project component {name}")
            if expected_ref not in graph:
                raise ValueError(f"{AGGREGATE}: project dependency node missing for {name}")

        total_edges = sum(map(len, graph.values()))
        print(
            f"PASS {AGGREGATE}: {len(component_refs)} components; {total_edges} edges; "
            f"{len(direct_results)}/{len(DIRECT_BOMS)} project Direct SBOMs validated"
        )
        validate_rust_sbom()
        return 0
    except ValueError as exc:
        print(f"SBOM VALIDATION FAILED: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
