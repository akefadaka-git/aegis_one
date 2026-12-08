package org.akefadaka.aegis.vault

import kotlin.test.Test
import kotlin.test.assertEquals

class VaultKeyDerivationTest {
    @Test
    fun hkdfSha256MatchesRfc5869TestCaseOne() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val info = hex("f0f1f2f3f4f5f6f7f8f9")
        val expected = "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865"

        val actual = VaultKeyDerivation.hkdfSha256(ikm, salt, info, 42)

        assertEquals(expected, actual.toHex())
        actual.fill(0)
        ikm.fill(0)
    }

    private fun hex(value: String): ByteArray =
        value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
