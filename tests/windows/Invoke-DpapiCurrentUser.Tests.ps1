[CmdletBinding()]
param(
    [ValidateSet("Self", "PrepareCrossUser", "ProbeCrossUser", "CleanupCrossUser")]
    [string] $Mode = "Self",

    [string] $PayloadPath
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if ($env:OS -ne "Windows_NT") {
    throw "This test harness is Windows-only."
}

if ($PSVersionTable.PSVersion.Major -ne 5) {
    throw "Run with Windows PowerShell 5.1. This harness is intentionally pinned to the user's verified shell family."
}

Add-Type -AssemblyName System.Security

$script:Scope = [System.Security.Cryptography.DataProtectionScope]::CurrentUser
# Public, fixed test-domain entropy. It is not a key or a credential.
$script:Entropy = [System.Text.Encoding]::UTF8.GetBytes("AEGIS-ONE-DPAPI-CUSTODY-TEST-v1")

function Write-TestResult {
    param(
        [Parameter(Mandatory = $true)][string] $Name,
        [Parameter(Mandatory = $true)][bool] $Passed
    )

    if ($Passed) {
        Write-Output ("PASS: " + $Name)
    }
    else {
        Write-Output ("FAIL: " + $Name)
        throw ("Test failed: " + $Name)
    }
}

function Test-ByteArraysEqual {
    param(
        [byte[]] $Left,
        [byte[]] $Right
    )

    if ($null -eq $Left -or $null -eq $Right -or $Left.Length -ne $Right.Length) {
        return $false
    }

    $difference = 0
    for ($index = 0; $index -lt $Left.Length; $index++) {
        $difference = $difference -bor ($Left[$index] -bxor $Right[$index])
    }

    return ($difference -eq 0)
}

function Assert-DpapiRejects {
    param(
        [Parameter(Mandatory = $true)][string] $Name,
        [Parameter(Mandatory = $true)][scriptblock] $Operation
    )

    $rejected = $false
    try {
        $unexpectedPlaintext = & $Operation
        if ($unexpectedPlaintext -is [byte[]]) {
            [Array]::Clear($unexpectedPlaintext, 0, $unexpectedPlaintext.Length)
        }
    }
    catch [System.Security.Cryptography.CryptographicException] {
        $rejected = $true
    }

    Write-TestResult -Name $Name -Passed $rejected
}

function New-SyntheticFixture {
    $bytes = New-Object byte[] 64
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $generator.GetBytes($bytes)
    }
    finally {
        $generator.Dispose()
    }
    return ,$bytes
}

function Assert-PayloadPath {
    if ([string]::IsNullOrWhiteSpace($PayloadPath)) {
        throw "PayloadPath is required for this mode."
    }

    $fullPath = [System.IO.Path]::GetFullPath($PayloadPath)
    if ($fullPath.Length -gt 240) {
        throw "PayloadPath is too long for this test harness."
    }
    return $fullPath
}

switch ($Mode) {
    "Self" {
        $fixture = $null
        $protected = $null
        $roundTrip = $null
        $tampered = $null
        $wrongEntropy = $null
        $malformed = [byte[]](1, 2, 3, 4)

        try {
            $fixture = New-SyntheticFixture
            $protected = [System.Security.Cryptography.ProtectedData]::Protect(
                $fixture,
                $script:Entropy,
                $script:Scope
            )

            Write-TestResult -Name "DPAPI CurrentUser scope selected" -Passed ($script:Scope -eq [System.Security.Cryptography.DataProtectionScope]::CurrentUser)
            Write-TestResult -Name "Protected blob differs from synthetic fixture" -Passed (-not (Test-ByteArraysEqual -Left $fixture -Right $protected))

            $roundTrip = [System.Security.Cryptography.ProtectedData]::Unprotect(
                $protected,
                $script:Entropy,
                $script:Scope
            )
            Write-TestResult -Name "Same-user protect/unprotect round trip" -Passed (Test-ByteArraysEqual -Left $fixture -Right $roundTrip)

            $tampered = [byte[]]$protected.Clone()
            $tampered[$tampered.Length - 1] = $tampered[$tampered.Length - 1] -bxor 1
            Assert-DpapiRejects -Name "Modified ciphertext is rejected" -Operation {
                [System.Security.Cryptography.ProtectedData]::Unprotect(
                    $tampered,
                    $script:Entropy,
                    $script:Scope
                )
            }

            $wrongEntropy = [System.Text.Encoding]::UTF8.GetBytes("AEGIS-ONE-DPAPI-WRONG-TEST-v1")
            Assert-DpapiRejects -Name "Incorrect additional entropy is rejected" -Operation {
                [System.Security.Cryptography.ProtectedData]::Unprotect(
                    $protected,
                    $wrongEntropy,
                    $script:Scope
                )
            }

            Assert-DpapiRejects -Name "Malformed ciphertext is rejected" -Operation {
                [System.Security.Cryptography.ProtectedData]::Unprotect(
                    $malformed,
                    $script:Entropy,
                    $script:Scope
                )
            }

            Write-Output "INFO: No fixture, plaintext, entropy, or protected blob was written to disk."
        }
        finally {
            foreach ($buffer in @($fixture, $protected, $roundTrip, $tampered, $wrongEntropy, $malformed)) {
                if ($buffer -is [byte[]]) {
                    [Array]::Clear($buffer, 0, $buffer.Length)
                }
            }
        }
    }

    "PrepareCrossUser" {
        $path = Assert-PayloadPath
        $fixture = $null
        $protected = $null
        $stream = $null

        try {
            if (Test-Path -LiteralPath $path) {
                throw "Refusing to overwrite an existing file."
            }

            $fixture = New-SyntheticFixture
            $protected = [System.Security.Cryptography.ProtectedData]::Protect(
                $fixture,
                $script:Entropy,
                $script:Scope
            )

            # This temporary file contains only a DPAPI ciphertext blob, never plaintext or a key.
            $stream = New-Object System.IO.FileStream(
                $path,
                [System.IO.FileMode]::CreateNew,
                [System.IO.FileAccess]::Write,
                [System.IO.FileShare]::Read
            )
            $stream.Write($protected, 0, $protected.Length)
            $stream.Flush()
            $stream.Dispose()
            $stream = $null

            Write-Output "PREPARED: ciphertext-only cross-user probe file created."
            Write-Output ("PATH: " + $path)
            Write-Output ("BYTES: " + $protected.Length)
            Write-Output "NEXT: Sign in to a separate existing standard local Windows account and run ProbeCrossUser against this path."
        }
        finally {
            if ($null -ne $stream) { $stream.Dispose() }
            foreach ($buffer in @($fixture, $protected)) {
                if ($buffer -is [byte[]]) {
                    [Array]::Clear($buffer, 0, $buffer.Length)
                }
            }
        }
    }

    "ProbeCrossUser" {
        $path = Assert-PayloadPath
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
            throw "Ciphertext probe file was not found."
        }

        $protected = [System.IO.File]::ReadAllBytes($path)
        try {
            if ($protected.Length -lt 1 -or $protected.Length -gt 1048576) {
                throw "Ciphertext probe file has an invalid size."
            }

            Assert-DpapiRejects -Name "Different Windows user cannot unprotect CurrentUser ciphertext" -Operation {
                [System.Security.Cryptography.ProtectedData]::Unprotect(
                    $protected,
                    $script:Entropy,
                    $script:Scope
                )
            }
        }
        finally {
            [Array]::Clear($protected, 0, $protected.Length)
        }
    }

    "CleanupCrossUser" {
        $path = Assert-PayloadPath
        if (Test-Path -LiteralPath $path -PathType Leaf) {
            Remove-Item -LiteralPath $path -Force
            Write-Output "CLEANED: ciphertext-only temporary probe file deleted."
        }
        else {
            Write-Output "CLEAN: no probe file exists."
        }
    }
}
