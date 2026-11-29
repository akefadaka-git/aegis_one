package org.akefadaka.aegis

import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

data class LocalFileScanResult(
    val fileName: String,
    val bytesScanned: Long,
    val sha256: String,
    val findings: List<String>,
    val eicarTestMarkerFound: Boolean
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
    private val eicarMarker: ByteArray = (
        "X5O!P%@AP[4\\PZX54(P^)7CC)7}" + 36.toChar() +
            "EICAR-STANDARD-ANTIVIRUS-TEST-FILE!" + 36.toChar() + "H+H*"
        ).toByteArray(Charsets.US_ASCII)

    fun scan(fileName: String, input: InputStream): LocalFileScanResult {
        val digest = MessageDigest.getInstance("SHA-256")
        val prefix = ArrayList<Byte>(16)
        var tail = ByteArray(0)
        var markerFound = false
        var total = 0L
        val buffer = ByteArray(8192)

        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count.toLong()
            if (total > MAX_SCAN_BYTES) {
                throw ScanLimitExceededException("File exceeds the 25 MiB local inspection limit.")
            }
            digest.update(buffer, 0, count)
            for (i in 0 until count) {
                if (prefix.size < 16) prefix.add(buffer[i])
            }
            if (!markerFound) {
                val combined = ByteArray(tail.size + count)
                System.arraycopy(tail, 0, combined, 0, tail.size)
                System.arraycopy(buffer, 0, combined, tail.size, count)
                markerFound = contains(combined, eicarMarker)
                val keep = (eicarMarker.size - 1).coerceAtMost(combined.size)
                tail = combined.copyOfRange(combined.size - keep, combined.size)
            }
        }

        val firstBytes = prefix.toByteArray()
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val findings = mutableListOf<String>()

        if (markerFound) {
            findings += "EICAR antivirus test marker detected. This is a harmless test pattern, not a live-virus diagnosis."
        }

        val expected = expectedMagic(extension)
        if (expected != null && !startsWith(firstBytes, expected.bytes)) {
            findings += "File extension does not match the expected " + expected.label + " file signature."
        }

        if (extension in executableExtensions) {
            findings += "Executable or script file type. Review its source and whether you expected this file."
        }

        return LocalFileScanResult(
            fileName = fileName,
            bytesScanned = total,
            sha256 = digest.digest().joinToString("") { "%02x".format(it) },
            findings = findings.distinct(),
            eicarTestMarkerFound = markerFound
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

    private fun contains(value: ByteArray, pattern: ByteArray): Boolean {
        if (pattern.isEmpty() || value.size < pattern.size) return false
        for (start in 0..(value.size - pattern.size)) {
            var matched = true
            for (offset in pattern.indices) {
                if (value[start + offset] != pattern[offset]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }
}
