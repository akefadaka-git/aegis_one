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
    fun detectsHarmlessEicarTestMarker() {
        val marker = (
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}" + 36.toChar() +
                "EICAR-STANDARD-ANTIVIRUS-TEST-FILE!" + 36.toChar() + "H+H*"
            ).toByteArray(Charsets.US_ASCII)
        val result = LocalFileScanEngine.scan("test.txt", ByteArrayInputStream(marker))
        assertTrue(result.eicarTestMarkerFound)
        assertTrue(result.findings.any { it.contains("EICAR") })
    }

    @Test
    fun detectsExtensionAndSignatureMismatch() {
        val result = LocalFileScanEngine.scan("invoice.pdf", ByteArrayInputStream("not a PDF".toByteArray()))
        assertTrue(result.findings.any { it.contains("does not match") })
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
