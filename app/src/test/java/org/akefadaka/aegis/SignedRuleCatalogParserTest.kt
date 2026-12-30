package org.akefadaka.aegis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignedRuleCatalogParserTest {
    // Fixtures intentionally use canonical LF endings and lexicographic rule-ID order.
    private fun record(
        id: String = "rule.alpha",
        author: String = "Example Author",
        source: String = "https://example.org/rules/alpha",
        license: String = "MIT",
        version: String = "1.0.0",
    ) = "$id\t$author\t$source\t$license\t$version\t${"a".repeat(64)}"

    private fun catalog(vararg records: String) =
        (listOf(SignedRuleCatalogParser.HEADER) + records).joinToString("\n", postfix = "\n")
            .toByteArray(Charsets.UTF_8)

    @Test fun parsesCanonicalProvenanceCatalog() {
        val result = SignedRuleCatalogParser.parse(catalog(record("rule.alpha"), record("rule.beta")))
        assertTrue(result is SignedRuleCatalogParser.Result.Valid)
        assertEquals(2, (result as SignedRuleCatalogParser.Result.Valid).rules.size)
    }

    @Test fun rejectsDuplicateOrUnsortedRuleIds() {
        assertEquals("catalog-empty", (SignedRuleCatalogParser.parse(ByteArray(0)) as SignedRuleCatalogParser.Result.Invalid).reason)
        val result = SignedRuleCatalogParser.parse(catalog(record("rule.beta"), record("rule.alpha")))
        assertEquals("provenance-order-or-duplicate", (result as SignedRuleCatalogParser.Result.Invalid).reason)
    }

    @Test fun rejectsUnlicensedRules() {
        val result = SignedRuleCatalogParser.parse(catalog(record(license = "NOASSERTION")))
        assertEquals("provenance-license-invalid", (result as SignedRuleCatalogParser.Result.Invalid).reason)
    }

    @Test fun rejectsNonHttpsSourceAndMalformedDigest() {
        val badSource = record().replace("https://example.org/rules/alpha", "http://example.org/rules/alpha")
        assertEquals("provenance-source-invalid", (SignedRuleCatalogParser.parse(catalog(badSource)) as SignedRuleCatalogParser.Result.Invalid).reason)
        val badDigest = record().dropLast(1) + "z"
        assertEquals("provenance-digest-invalid", (SignedRuleCatalogParser.parse(catalog(badDigest.toString())) as SignedRuleCatalogParser.Result.Invalid).reason)
    }

    @Test fun rejectsOutOfRangeHttpsPorts() {
        val badPort = record(source = "https://example.org:65536/rules/alpha")
        assertEquals(
            "provenance-source-invalid",
            (SignedRuleCatalogParser.parse(catalog(badPort)) as SignedRuleCatalogParser.Result.Invalid).reason
        )
    }

    @Test fun rejectsUnicodeControlCharactersInAuthor() {
        val badAuthor = record(author = "Example\u007fAuthor")
        assertEquals(
            "provenance-author-invalid",
            (SignedRuleCatalogParser.parse(catalog(badAuthor)) as SignedRuleCatalogParser.Result.Invalid).reason
        )
    }

    @Test fun rejectsNonCanonicalLineEndingsAndInvalidUtf8() {
        val crlf = catalog(record()).toString(Charsets.UTF_8).replace("\n", "\r\n").toByteArray()
        assertEquals("catalog-not-canonical", (SignedRuleCatalogParser.parse(crlf) as SignedRuleCatalogParser.Result.Invalid).reason)
        assertEquals("catalog-invalid-utf8", (SignedRuleCatalogParser.parse(byteArrayOf(0xc3.toByte(), 0x28)) as SignedRuleCatalogParser.Result.Invalid).reason)
    }

    @Test fun rejectsMissingFinalNewlineAndExtraFields() {
        val missingNewline = (SignedRuleCatalogParser.HEADER + "\n" + record()).toByteArray()
        assertEquals("catalog-not-canonical", (SignedRuleCatalogParser.parse(missingNewline) as SignedRuleCatalogParser.Result.Invalid).reason)
        val extra = SignedRuleCatalogParser.HEADER + "\n" + record() + "\textra\n"
        assertEquals("provenance-fields-invalid", (SignedRuleCatalogParser.parse(extra.toByteArray()) as SignedRuleCatalogParser.Result.Invalid).reason)
    }
    @Test fun rejectsUnknownAndDeprecatedSpdxLicenseIds() {
        listOf("NotARealLicense-1.0", "GPL-2.0+", "LicenseRef-Local", "NONE").forEach { license ->
            val result = SignedRuleCatalogParser.parse(catalog(record(license = license)))
            assertEquals("provenance-license-invalid", (result as SignedRuleCatalogParser.Result.Invalid).reason)
        }
    }

    @Test fun acceptsActiveSpdxLicenseIdsFromPinnedList() {
        assertEquals(708, SpdxLicenseIds.activeIds.size)
        listOf("MIT", "Apache-2.0", "BSD-3-Clause").forEach { license ->
            val result = SignedRuleCatalogParser.parse(catalog(record(license = license)))
            assertTrue(result is SignedRuleCatalogParser.Result.Valid)
        }
    }

    @Test fun rejectsNonCanonicalRuleVersions() {
        listOf("01.0.0", "1.00.0", "1.0.00", "1.0", "1.0.0.0").forEach { version ->
            val result = SignedRuleCatalogParser.parse(catalog(record(version = version)))
            assertEquals("provenance-version-invalid", (result as SignedRuleCatalogParser.Result.Invalid).reason)
        }
    }

    @Test fun accepts128ByteRuleIdAndRejects129ByteRuleId() {
        val validId = "r" + "a".repeat(127)
        assertTrue(SignedRuleCatalogParser.parse(catalog(record(id = validId))) is SignedRuleCatalogParser.Result.Valid)
        val invalidId = "r" + "a".repeat(128)
        val result = SignedRuleCatalogParser.parse(catalog(record(id = invalidId)))
        assertEquals("provenance-rule-id-invalid", (result as SignedRuleCatalogParser.Result.Invalid).reason)
    }

    @Test fun rejectsCatalogLineLongerThan2048Bytes() {
        val oversizedSource = "https://example.org/" + "a".repeat(2100)
        val result = SignedRuleCatalogParser.parse(catalog(record(source = oversizedSource)))
        assertEquals("catalog-line-too-long", (result as SignedRuleCatalogParser.Result.Invalid).reason)
    }

}
