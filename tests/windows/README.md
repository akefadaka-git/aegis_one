# Windows DPAPI CurrentUser custody test harness

## Purpose and boundary

This is a Windows-only, test-only adapter for the Windows DPAPI custody primitive. It is kept outside the production Kotlin modules because the existing \`core/vault\` scaffold deliberately exposes capability interfaces only and has no key-generation, unwrap, export, or cryptographic API.

The harness uses \`System.Security.Cryptography.ProtectedData\` with \`DataProtectionScope.CurrentUser\` only. It does not call \`LocalMachine\`, implement vault operations, create or import keys, generate a recovery code, or connect to production services.

Run it with Windows PowerShell 5.1. It uses only the .NET Framework assemblies already present on supported Windows installations; it does not install packages or tools.

## Data handling

- The self-test creates a 64-byte random synthetic fixture in process memory.
- The self-test uses fixed, public test-domain additional entropy. It is not a key or credential.
- Plaintext fixture, entropy, and DPAPI ciphertext are cleared from managed byte arrays in \`finally\` blocks on a best-effort basis.
- The self-test writes no fixture, plaintext, entropy, or ciphertext to disk.
- The cross-user probe necessarily transfers a DPAPI ciphertext blob between two logon sessions. The \`PrepareCrossUser\` mode writes only that synthetic ciphertext to the caller-selected temporary path. It never writes the plaintext fixture or a key. Delete the ciphertext file immediately after the probe using \`CleanupCrossUser\`.
- No user account is created, modified, or deleted. Do not use an administrator account as the second identity; use a separate existing standard local test account if available.
- The harness never prints fixture bytes, ciphertext, user names, SIDs, credentials, or exception details.

## Automated same-user tests

From the repository root, open Windows PowerShell 5.1 and run:

    powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tests\windows\Invoke-DpapiCurrentUser.Tests.ps1 -Mode Self

Expected checks:

1. Scope is \`CurrentUser\`.
2. Protected blob differs from the synthetic fixture.
3. Same-user unprotect reproduces the fixture exactly.
4. A modified protected blob is rejected.
5. Incorrect additional entropy is rejected.
6. Malformed ciphertext is rejected.

Any unexpected successful unprotect or unexpected exception fails the run. There is no plaintext fallback.

## Separate-user isolation test

This test is deliberately separate from the self-test. It requires a second, existing standard local Windows account and a ciphertext file readable by both accounts. Do not create a new account or change account policy solely for this test.

1. From the first account, choose a temporary path under the shared Public Documents folder and prepare a ciphertext-only probe file:

       $probe = Join-Path $env:PUBLIC 'Documents\AegisOne-Dpapi-CrossUser-Probe.bin'
       powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tests\windows\Invoke-DpapiCurrentUser.Tests.ps1 -Mode PrepareCrossUser -PayloadPath $probe

   The script refuses to overwrite an existing file. If that exact file already exists, stop and choose a different filename.

2. Sign in to the separate standard local test account. Run the same script from a checked-out copy of this exact commit:

       powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tests\windows\Invoke-DpapiCurrentUser.Tests.ps1 -Mode ProbeCrossUser -PayloadPath 'C:\Users\Public\Documents\AegisOne-Dpapi-CrossUser-Probe.bin'

   Expected result: \`PASS: Different Windows user cannot unprotect CurrentUser ciphertext\`.

3. Return to the first account and delete the temporary ciphertext file:

       powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tests\windows\Invoke-DpapiCurrentUser.Tests.ps1 -Mode CleanupCrossUser -PayloadPath $probe

If the second account cannot read the file, the test is **not run**; do not change permissions or weaken account security to force it. Record it as blocked, not passed. If the second account can unprotect the blob, record a failure and stop.

## What this proves—and does not prove

A successful self-test establishes that the Windows DPAPI API works for synthetic data in the current logon context. The separate-user test checks user isolation on that same machine.

Neither test proves:
- AEGIS vault integration or actual key custody.
- Hardware-backed storage, TPM binding, Secure Enclave, or Android Keystore behavior.
- Cross-machine recovery, roaming-profile behavior, backup/restore, or account-recovery behavior.
- Security after profile deletion, password reset, OS compromise, or administrator compromise.
- Production readiness.

The harness is a substrate test only. It does not change the AEGIS vault scaffold or authorize vault operations.

## CI

\`.github/workflows/windows-dpapi-custody.yml\` runs the self-test on a GitHub-hosted Windows runner for pushes and pull requests targeting the existing AEGIS work branch. It checks out the triggering commit, verifies \`HEAD == GITHUB_SHA\`, runs a static scope guard, and executes the in-memory self-test. CI does not run the separate-user test.

The workflow installs no dependencies and uploads no fixture or ciphertext. The workflow run SHA is the source/build identity for this script-based harness; the run log and job summary are the test evidence.
