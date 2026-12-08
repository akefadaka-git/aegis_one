package org.akefadaka.aegis

import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import org.akefadaka.aegis.policy.SecurityBotAssessment
import org.akefadaka.aegis.policy.SecurityBotEngine
import org.akefadaka.aegis.policy.SecurityTelemetrySnapshot

data class LocalFileScanResult(
    val fileName: String,
    val bytesScanned: Long,
    val sha256: String,
    val findings: List<String>,
    val eicarTestMarkerFound: Boolean,
    val signatureMatches: List<MalwareSignatureMatch>,
    val securityBotAssessment: SecurityBotAssessment = SecurityBotEngine().assess(
        SecurityTelemetrySnapshot(
            malwareDetected = signatureMatches.any {
                !it.testOnly && it.severity == MalwareSignatureSeverity.MALICIOUS
            }
        )
    )
) {
    val hasIndicators: Boolean get() = findings.isNotEmpty()
}

class ScanLimitExceededException(message: String) : Exception(message)

/**
 * Bounded, offline file inspection. This is deliberately not described as a
 * full antivirus engine: there is no malware signature corpus or sandbox.
 */
object LocalFileScanEngine {
    const val MAX_SCAN_BYTES: Long = 25L * 1024L * 1024L
    fun scan(
        fileName: String,
        input: InputStream,
        signatureRules: List<MalwareSignatureRule> = MalwareSignatureEngine.builtInRules
    ): LocalFileScanResult {
        val digest = MessageDigest.getInstance("SHA-256")
        val prefix = ArrayList<Byte>(16)
        val signatureScanner = MalwareSignatureEngine.scanner(signatureRules)
        var total = 0L
        val buffer = ByteArray(8192)
        val singleByte = ByteArray(1)

        try {
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                val single = input.read()
                if (single < 0) break
                singleByte[0] = single.toByte()
                total += 1L
                if (total > MAX_SCAN_BYTES) {
                    throw ScanLimitExceededException("File exceeds the 25 MiB local inspection limit.")
                }
                digest.update(singleByte)
                if (prefix.size < 16) prefix.add(singleByte[0])
                signatureScanner.update(singleByte, 1)
                continue
            }
            total += count.toLong()
            if (total > MAX_SCAN_BYTES) {
                throw ScanLimitExceededException("File exceeds the 25 MiB local inspection limit.")
            }
            digest.update(buffer, 0, count)
            for (i in 0 until count) {
                if (prefix.size < 16) prefix.add(buffer[i])
            }
            signatureScanner.update(buffer, count)
        }
        } finally {
            buffer.fill(0)
            singleByte.fill(0)
        }

        val firstBytes = prefix.toByteArray()
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val findings = mutableListOf<String>()

        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        val signatureMatches = (
            signatureScanner.matches() + MalwareSignatureEngine.matchDigest(sha256, signatureRules)
        ).distinctBy { it.ruleId }
        val markerFound = signatureMatches.any { it.ruleId == "EICAR_TEST" }
        signatureMatches.forEach { match ->
            findings += if (match.testOnly) {
                match.label + " detected. This is a harmless test pattern, not a live-malware diagnosis."
            } else {
                match.severity.name + " signature match: " + match.label + " (" + match.ruleId + ")."
            }
        }

        val expected = expectedMagic(extension)
        val magicMismatch = try {
            expected != null && !startsWith(firstBytes, expected.bytes)
        } finally {
            firstBytes.fill(0)
            prefix.indices.forEach { prefix[it] = 0 }
        }
        if (magicMismatch && expected != null) {
            findings += "File extension does not match the expected " + expected.label + " file signature."
        }

        if (extension in executableExtensions) {
            findings += "Executable or script file type. Review its source and whether you expected this file."
        }

        return LocalFileScanResult(
            fileName = fileName,
            bytesScanned = total,
            sha256 = sha256,
            findings = findings.distinct(),
            eicarTestMarkerFound = markerFound,
            signatureMatches = signatureMatches
        )
    }

    private data class Magic(val bytes: ByteArray, val label: String)

    private fun expectedMagic(extension: String): Magic? = when (extension) {
        "apk", "zip", "jar", "docx", "xlsx", "pptx" ->
            Magic(byteArrayOf(0x50, 0x4b, 0x03, 0x04), "ZIP container")
        "pdf" -> Magic("%PDF-".toByteArray(Charsets.US_ASCII), "PDF")
        "png" -> Magic(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a), "PNG")
        "jpg", "jpeg" -> Magic(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()), "JPEG")
        "gif" -> Magic("GIF8".toByteArray(Charsets.US_ASCII), "GIF")
        "so" -> Magic(byteArrayOf(0x7f, 0x45, 0x4c, 0x46), "ELF shared object")
        "dex" -> Magic("dex\n".toByteArray(Charsets.US_ASCII), "DEX")
        "exe", "dll" -> Magic("MZ".toByteArray(Charsets.US_ASCII), "Windows PE")
        else -> null
    }

    private val executableExtensions = setOf(
        "apk", "jar", "dex", "so", "exe", "dll", "sh", "bash", "ps1", "bat", "cmd"
    )

    private fun startsWith(value: ByteArray, expected: ByteArray): Boolean {
        if (value.size < expected.size) return false
        return expected.indices.all { value[it] == expected[it] }
    }


}
