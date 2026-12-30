# AEGIS ONE — On-device Malware Engine Design Gate

**Workstream:** A3.26.1 — Maintained malware signatures and authenticated updates  
**Status:** APPROVED FOR A3 ENGINE EVALUATION AND BOUNDED IMPLEMENTATION — 2026-11-30  
**Scope:** Android consumer-mode; user-selected files and APKs only.

## 1. Current capability boundary

The approved A3.26 MVP provides bounded user-selected file inspection, SHA-256, EICAR harmless test-marker recognition, basic file-signature checks and APK metadata inspection. It is not a complete antivirus engine. No-match means only that the current limited checks did not match; it never means virus-free or clean.

The in-app signature matcher is a bounded extension point. Its built-in catalog contains only the harmless EICAR test marker. It does not ship a maintained malware signature corpus or authenticated updater.

## 2. Proposed engine direction

Evaluate a BSD-3-Clause YARA-compatible engine for on-device scanning. The engine choice is conditional on:
- Android NDK/ABI build feasibility for the supported Android API and CPU architectures.
- Memory, CPU, battery and scan-time measurements on the reference Samsung device.
- Native memory-safety and fuzzing results.
- SBOM, dependency provenance, update cadence and security advisories.
- A documented JNI boundary that accepts a bounded file descriptor/stream and returns typed matches only.
- No execution of scanned content and no dynamic loading of rule-supplied code.

YARA's upstream project is BSD-3-Clause licensed. YARA-X is a Rust rewrite and also requires an Android/NDK feasibility proof before selection. Do not assume desktop support proves Android compatibility.

## 3. License and rule provenance

Do not integrate a scanner or signature source until its license and redistribution obligations are recorded.

- ClamAV/libclamav is GPL-2.0; linking it may impose copyleft obligations on the distributed application. Do not integrate without an explicit product-license decision.
- Hypatia is AGPL-3.0-or-later and uses broad permissions for its full-device/realtime design. Do not copy its implementation or permissions into the AEGIS consumer MVP without explicit license and permission review.
- YARA engine license does not automatically license third-party YARA rules. Every rule source must have explicit, recorded terms, attribution and redistribution permission. Exclude no-license/all-rights-reserved rules.
- Prefer original AEGIS-authored rules and rule sources with explicit permissive terms. Preserve per-rule author, source, license, rule ID, version and hash metadata.

## 4. Signature-pack format and trust

Proposed signed pack envelope:
- Schema version and engine compatibility range.
- Monotonic database version and release timestamp.
- Rule count, per-source attribution/license manifest and SHA-256 digest.
- Pack expiry/maximum-staleness policy.
- Detached digital signature over canonical manifest and pack digest.
- Pinned public verification key(s), key IDs, rotation overlap and emergency revocation procedure.
- No unsigned fallback and no downgrade to an older accepted database.
- Import/update must verify signature, digest, schema, limits, provenance and engine compatibility before atomic activation.
- Corrupt, expired, unknown-key, rollback or incompatible packs remain inactive; the prior valid pack is retained.

The signing private key must remain outside the Android app and repository. Public-key rotation is a separately reviewed trust-root change.

## 5. Scanning boundary and result model

- Scan only files the user selects through Android Storage Access Framework or app-owned files.
- Do not request MANAGE_EXTERNAL_STORAGE, QUERY_ALL_PACKAGES, Accessibility, SMS, contacts, camera, microphone, VPN or Device Admin for this workstream.
- No silent background filesystem traversal, real-time FileObserver, root access or system-partition scan in consumer mode.
- Bound file size, archive depth, decompression ratio, recursion, CPU time and memory.
- Treat encrypted archives, unsupported formats, scan-limit exhaustion and missing definitions as UNKNOWN / NOT SCANNED, never CLEAN.
- Return typed results: MATCH, NO_MATCH_IN_CURRENT_DATABASE, DATABASE_MISSING, DATABASE_STALE, UNSUPPORTED_FORMAT, SCAN_LIMIT_REACHED, CORRUPT_INPUT, ENGINE_ERROR.
- Show engine version, database version/time, file SHA-256, matched rule IDs and source attribution.
- A match is an indicator requiring user review; do not automatically delete, quarantine or uninstall in this tranche.

## 6. Required verification

- Official EICAR harmless test file; never use live malware samples in routine CI.
- Synthetic test fixtures for each rule and negative/near-match fixtures.
- Fuzz file parsers, archive handling, malformed rules and signature-pack parser.
- Verify signed-pack valid/invalid signatures, wrong key, key rotation, rollback, expiry, truncation, duplicate IDs and oversized inputs.
- Confirm no file contents or hashes are uploaded; only the signed database pack may be downloaded.
- Verify scans do not modify the selected source file.
- Test all supported ABIs, API levels and the Samsung reference device.
- Measure CPU, RAM, battery and scan time on realistic bounded files.
- Verify attribution and license manifest in SBOM/release notices.
- Independently review native/JNI memory safety and trust-root/update design.

## 7. Approval record and remaining trust decisions

The user approved the YARA-compatible engine evaluation direction, signed-pack architecture and bounded SAF-selected-file scanning scope on 2026-11-30. This authorizes A3 feasibility evaluation and implementation of the scanner boundary, typed result model, pack parser and verification tests. It does not authorize embedding an unreviewed signing key, distributing third-party rules without explicit licenses, or activating a production update channel. Exact rule sources, redistribution notices, signing-key custody/rotation/revocation and final resource limits must be recorded before a production signature pack is trusted.

## 8. Verification

Before engine integration:
1. Approve evaluation of YARA/YARA-X BSD-3-Clause engine candidates.
2. Confirm AEGIS distribution license compatibility and required notices.
3. Approve the exact rule sources and each rule-set license.
4. Approve signature-pack signing-key custody, rotation, revocation and expiry policy.
5. Approve scan-size/archive/time limits and result semantics.
6. Approve whether only SAF-selected files remain in scope for v1 (recommended).

**Current status:** design proposal only. No maintained malware database, native engine or authenticated update mechanism is enabled.

## 9. A3.26.1 canonical provenance catalog (parser-only)

The first bounded parser implementation defines the signed payload as a UTF-8, LF-only catalog. Its exact grammar is:

```text
AEGIS-RULES/1\n
<rule-id>\t<author>\t<https-source-uri>\t<SPDX-license-id>\t<version>\t<sha256-lowercase>\n
...
```

Records must be sorted by strictly increasing rule ID; duplicate IDs, CRLF, missing final LF, malformed UTF-8, extra/missing fields, oversized lines, non-HTTPS sources, absent/unknown-style license declarations, noncanonical versions and malformed digests are rejected. The parser imposes a 100,000-record ceiling and a 2,048-byte line ceiling. The signed envelope's rule count must equal the parsed record count. The exact payload bytes are SHA-256-bound and authenticated by the existing detached-signature verifier before parsing.

**Important boundary:** this catalog is provenance metadata, not executable rule content and not a YARA parser. A rule's SHA-256 is recorded and checked against the bounded, opaque rule-body container. The parser validates exact rule IDs and digests but does not interpret or execute rule content. An SPDX identifier is a declared license identifier, not proof of redistribution rights; per-source legal review and approval remain mandatory.
The `license` field is checked against the active, non-deprecated SPDX License List **3.29.0** (released 2026-09-16), pinned to upstream commit `31ba1a50e5397e00a304dbadc76531740e89ee48` and generated from `json/licenses.json`. This is identifier-membership validation only; it does not establish redistribution permission, which remains a separate per-rule legal review. The upstream Git commit is unsigned, so the source commit SHA is recorded explicitly.

Rule versions use canonical numeric `MAJOR.MINOR.PATCH` form: each component is zero or a decimal integer without leading zeroes. Prerelease/build suffixes are outside this schema. Parser tests reject unknown/deprecated SPDX IDs, noncanonical versions, overlong identifiers, and lines exceeding 2,048 bytes. No publisher, updater, trust root, key rotation, download, activation or scanner engine is introduced by this parser.


## 10. A3.26.1 separately framed rule-body container

The opaque rule bodies are carried separately from the UTF-8 provenance catalog in an `AEGIS-BODIES/1` binary container. All integers are unsigned-width fields encoded big-endian, except that implementations reject values outside their positive supported bounds.

- Magic: the 15 ASCII bytes `AEGIS-BODIES/1\n`.
- Record count: uint32; must equal the catalog rule count.
- Each record, in the exact catalog order: uint16 rule-ID byte length (1–128), ASCII rule-ID bytes, uint32 body byte length (1–1,048,576), then exactly that many opaque body bytes.
- Container size is limited to 64 MiB. Duplicate, missing, reordered or unexpected IDs; truncated records; unsupported ID bytes; invalid lengths; and trailing bytes are rejected.
- Each body's SHA-256 is computed over its exact bytes and compared with the lowercase digest in the corresponding catalog record. The parser returns opaque bytes only; it does not interpret or execute rule syntax.

The detached signature now binds both the canonical catalog digest and the SHA-256 digest of the complete body-container bytes, in addition to the existing envelope fields. Verification authenticates the signature before parsing the catalog/container and only accepts after every body digest matches. Thus changing a body or its framing invalidates the signature; a signed but internally mismatched catalog/body pair is also rejected.

This is a format/parser contract only. It does not define a publisher, transport, update channel, signing-key custodian, trust-root rotation, scanner engine, or activation process. No rule body is compiled or executed.


## 11.1 A3.26.1 canonical signed-pack transport envelope

The outer transport framing is `AEGIS-PACK/1\n`, followed by fixed-order, big-endian fields:

1. `schemaVersion` int32; `databaseVersion`, `issuedAtEpochSeconds`, and `expiresAtEpochSeconds` int64.
2. `minimumEngineVersion`, `keyId`, and lowercase `payloadSha256`, each encoded as uint16 byte length followed by printable ASCII bytes.
3. `ruleCount` int32.
4. Payload uint32/int32 positive length followed by exact catalog bytes; signature positive length followed by detached ECDSA signature bytes; rule-body-container positive length followed by exact `AEGIS-BODIES/1` bytes.
5. End-of-input immediately after the final body-container byte. Trailing data, truncated fields, non-ASCII manifest strings, invalid lengths and non-canonical re-encoding are rejected.

The parser bounds the catalog to the configured verifier payload limit (default 16 MiB, hard maximum 64 MiB), signature to 16 KiB, rule bodies to the existing 64 MiB container limit, and rule count to 100,000. The envelope framing itself is not a trust decision. The verifier checks the payload digest, pinned-key signature over the canonical manifest fields and body-container digest, validity window, monotonic database version, engine compatibility, catalog provenance and every body digest. Parsing and verification do not download, activate, compile or execute rules and do not establish a production trust root.
