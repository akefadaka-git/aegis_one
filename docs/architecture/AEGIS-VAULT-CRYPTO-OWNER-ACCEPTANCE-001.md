# AEGIS-VAULT-CRYPTO-OWNER-ACCEPTANCE-001

- Decision ID: AEGIS-VAULT-CRYPTO-OWNER-ACCEPTANCE-001
- Decision date: 2026-11-29
- Decision authority: Project owner
- Decision status: ACCEPTED AS PROPOSED DESIGN BASELINE; EVIDENCE-CONDITIONAL
- Repository: ake fadaka-git/aegis_one
- Branch: docs/a1-baseline-a2-reconciliation

## Decision

The project owner explicitly accepted AEGIS-VAULT-CRYPTO-ADR-001 v1.1 as the proposed design baseline in the ChatGPT project conversation, in response to the question asking whether the ADR was accepted with dependency provenance and platform custody remaining mandatory pre-implementation gates.

Accepted ADR:
- Path: docs/architecture/AEGIS-VAULT-CRYPTO-ADR-001.md
- Version: 1.1
- Accepted blob SHA: d1ee5dc11ebddb543a168abe3e5f6f3f22451b7c

Associated evidence disposition:
- Path: docs/architecture/AEGIS-VAULT-CRYPTO-EVIDENCE-001.md
- Blob SHA: a8021bc036f539a7ae4a849a9eeed64859803dc7

## Scope of acceptance

This decision accepts the ADR v1.1 design baseline, including its recovery-code format and entropy model, recovery-key derivation, DEK and wrapping-key hierarchy, XChaCha20-Poly1305-IETF record encryption, encrypted backup and restore semantics, and proposed platform-custody architecture.

Acceptance is architectural only. It does not assert that the design has been implemented, that dependencies have been verified, that any platform custody mechanism has passed physical-device testing, or that the system is certified or production-ready.

## Mandatory evidence conditions

The following gates remain open and mandatory before implementation of real vault operations:

1. Dependency provenance: acquire the exact official libsodium stable source artifact and signature; verify the signature against the pinned upstream Minisign key; record the exact archive SHA-256; pin source/build revisions, toolchains and target configurations; verify per-platform binaries; produce an SBOM and license inventory; perform a dated vulnerability/advisory review; and preserve reproducible build, known-answer, negative, fuzz and cross-platform test evidence tied to exact hashes.
2. Platform custody: provide sanitized, exact-environment evidence for every platform retained in the v1 support matrix. Evidence must include actual device/runtime key properties, provider and security-level facts, relevant attestation validation where available, positive and negative custody tests, invalidation/authentication behavior, and encrypted-backup restore on two physical devices using only the encrypted backup and user-entered recovery code. Emulator, simulator, and mock results do not establish hardware-backed custody. A platform without sufficient evidence must be explicitly removed from v1 scope rather than presumed supported.
3. Freeze cross-platform known-answer test vectors and recovery-format test vectors before implementation begins.

The evidence requirements and detailed disposition criteria in AEGIS-VAULT-CRYPTO-EVIDENCE-001 remain controlling. This owner decision does not waive or downgrade any evidence requirement.

## Explicit authorization boundary

This acceptance does NOT authorize:
- implementation of real vault operations or key-management flows;
- generation, import, export, or use of real vault keys or recovery codes;
- adding or integrating cryptographic dependencies;
- changes to production data or production configuration;
- merge to main, release, deployment, or production rollout.

Any bounded implementation requires a separate explicit owner authorization after the mandatory evidence gates are closed. Merge and deployment require their own separate authorization.

## Record integrity and attribution

This record transcribes the owner's affirmative acceptance in the project conversation on 2026-11-29. It is an auditable project decision record, not a cryptographic digital signature or a claim of independently authenticated identity.

## Immediate next action

Continue dependency-provenance verification and platform-custody evidence collection independently. Preserve exact artifact hashes, environment identifiers, test outputs, and unresolved limitations. Do not begin vault-operation implementation while either mandatory gate remains open.
