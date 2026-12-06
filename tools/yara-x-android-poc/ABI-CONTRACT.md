# YARA-X Android PoC C ABI contract

Normative contract for \`include/aegis_yara_poc.h\`.

## Ownership and lifetime
- Successful compilation returns one opaque registry token. The caller owns it and must destroy it exactly once.
- The token is not a memory address: never dereference, inspect, serialize, or manufacture it.
- Destroy unregisters the token. A second destroy or use after destruction returns \`-4\`.
- Tokens are monotonically allocated and are not reused during the process lifetime.

## Thread safety
- Registry access is protected by a mutex.
- A scan clones a shared reference to immutable compiled rules before releasing the lock; every scan owns a separate Scanner.
- Concurrent scans may share one live handle.
- Destroy racing an admitted scan removes the token for future lookups; the in-flight scan retains its reference and completes safely.

## Pointer validity
All non-null pointers supplied by the caller must refer to correctly aligned readable/writable memory of the specified length and remain valid for the call duration. Nullness and configured lengths are checked; arbitrary memory validity and dangling pointers cannot be detected. Input buffers are borrowed and never retained. Null scan data is valid only for a zero-length scan.

## Limits and status
Rules: 1 byte–1 MiB. Scan data: 0–32 MiB. Timeout: 1–30,000 ms.
- \`0\`: success.
- \`-1\`: invalid argument, null pointer, empty rules, or configured bound violation.
- \`-2\`: timeout.
- \`-3\`: YARA-X compiler/scanner failure.
- \`-4\`: unknown, stale, or destroyed handle.
- \`-5\`: internal registry failure.

A non-null match output is set false before scan processing. Live-rules reports registered handles (not references retained by in-flight scans); live-scanners reports active scan calls.

## FFI failure boundary
Release uses \`panic = "abort"\`; Rust panics do not unwind across C. Allocation failure or unexpected abort remains process-fatal and is not translated to a status code.
