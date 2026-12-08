package org.akefadaka.aegis

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFileScanEngineTest {
    @Test
    fun computesKnownSha256ForSmallFile() {
        val result = LocalFileScanEngine.scan("note.txt", ByteArrayInputStream("abc".toByteArray()))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
        assertEquals(3L, result.bytesScanned)
    }

    @Test
    fun zeroLengthBulkReadFallsBackToSingleByteReadWithoutDroppingInput() {
        val input = object : InputStream() {
            private var first = true
            private var valueRead = false

            override fun read(): Int {
                if (valueRead) return -1
                valueRead = true
                return 'A'.code
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (first) {
                    first = false
                    return 0
                }
                return super.read(buffer, offset, length)
            }
        }

        val result = LocalFileScanEngine.scan("fixture.txt", input)

        assertEquals(1L, result.bytesScanned)
        assertEquals(
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(byteArrayOf('A'.code.toByte()))
                .joinToString("") { "%02x".format(it) },
            result.sha256
        )
    }

    @Test
    fun detectsHarmlessEicarTestMarker() {
        val marker = (
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}" + 36.toChar() +
                "EICAR-STANDARD-ANTIVIRUS-TEST-FILE!" + 36.toChar() + "H+H*"
            ).toByteArray(Charsets.US_ASCII)
        val result = LocalFileScanEngine.scan("test.txt", ByteArrayInputStream(marker))
        assertTrue(result.eicarTestMarkerFound)
        assertTrue(result.findings.any { it.contains("EICAR") })
        assertEquals(org.akefadaka.aegis.policy.SecurityBotRecommendation.ALLOW, result.securityBotAssessment.recommendation)
    }

    @Test
    fun detectsExtensionAndSignatureMismatch() {
        val result = LocalFileScanEngine.scan("invoice.pdf", ByteArrayInputStream("not a PDF".toByteArray()))
        assertTrue(result.findings.any { it.contains("does not match") })
    }

    @Test
    fun matchesInjectedByteSignatureAcrossInputChunkBoundaries() {
        val pattern = "SYNTHETIC-MALWARE-MARKER".toByteArray()
        val rule = MalwareSignatureRule(
            id = "SYNTHETIC_TEST",
            label = "Synthetic test signature",
            severity = MalwareSignatureSeverity.MALICIOUS,
            bytePattern = pattern
        )
        val source = "prefix-".toByteArray() + pattern + "-suffix".toByteArray()
        val chunked = object : InputStream() {
            private var offset = 0
            override fun read(): Int = if (offset >= source.size) -1 else source[offset++].toInt() and 0xff
            override fun read(buffer: ByteArray, start: Int, length: Int): Int {
                if (offset >= source.size) return -1
                val count = minOf(3, length, source.size - offset)
                System.arraycopy(source, offset, buffer, start, count)
                offset += count
                return count
            }
        }
        val result = LocalFileScanEngine.scan("sample.bin", chunked, listOf(rule))
        assertTrue(result.signatureMatches.any { it.ruleId == "SYNTHETIC_TEST" })
        assertEquals(org.akefadaka.aegis.policy.SecurityBotRecommendation.DENY, result.securityBotAssessment.recommendation)
    }

    @Test
    fun matchesExactSha256SignatureRules() {
        val bytes = "abc".toByteArray()
        val rule = MalwareSignatureRule(
            id = "KNOWN_HASH_TEST",
            label = "Synthetic known hash",
            severity = MalwareSignatureSeverity.SUSPICIOUS,
            sha256 = MalwareSignatureEngine.sha256(bytes)
        )
        val result = LocalFileScanEngine.scan("sample.txt", ByteArrayInputStream(bytes), listOf(rule))
        assertTrue(result.signatureMatches.any { it.ruleId == "KNOWN_HASH_TEST" })
    }

    @Test
    fun doesNotCallUnmatchedPlainTextMalware() {
        val result = LocalFileScanEngine.scan("notes.txt", ByteArrayInputStream("ordinary text".toByteArray()))
        assertFalse(result.hasIndicators)
    }

    @Test(expected = ScanLimitExceededException::class)
    fun rejectsFilesLargerThanConfiguredLimit() {
        val oversized = object : InputStream() {
            private var remaining = LocalFileScanEngine.MAX_SCAN_BYTES + 1
            override fun read(): Int {
                if (remaining <= 0) return -1
                remaining--
                return 0
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (remaining <= 0) return -1
                val count = minOf(length.toLong(), remaining).toInt()
                java.util.Arrays.fill(buffer, offset, offset + count, 0.toByte())
                remaining -= count
                return count
            }
        }
        LocalFileScanEngine.scan("large.bin", oversized)
    }
}
