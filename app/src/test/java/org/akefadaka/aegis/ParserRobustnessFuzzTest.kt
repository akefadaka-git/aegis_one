package org.akefadaka.aegis

import java.security.MessageDigest
import java.util.Random
import org.junit.Test

/**
 * Bounded deterministic parser fuzz smoke tests. These exercise malformed byte
 * inputs only; they do not execute rule bodies, activate an engine, or use vault keys.
 */
class ParserRobustnessFuzzTest {
    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun deterministicRandomBytesDoNotCrashCatalogParser() {
        val random = Random(0xAE615L)
        repeat(1_000) {
            val bytes = ByteArray(random.nextInt(4_097))
            random.nextBytes(bytes)
            SignedRuleCatalogParser.parse(bytes)
        }
    }

    @Test fun deterministicRandomBytesDoNotCrashBodyContainerParser() {
        val body = "synthetic rule body".toByteArray(Charsets.UTF_8)
        val catalog = listOf(
            SignedRuleCatalogParser.RuleProvenance(
                ruleId = "rule.alpha",
                author = "Fuzz Fixture",
                source = "https://example.org/rule.alpha",
                license = "MIT",
                version = "1.0.0",
                sha256 = sha256(body),
            )
        )
        val random = Random(0xAE616L)
        repeat(1_000) {
            val bytes = ByteArray(random.nextInt(4_097))
            random.nextBytes(bytes)
            SignedRuleBodyContainerParser.parse(bytes, catalog)
        }
    }

    @Test fun deterministicRandomBytesDoNotCrashSignedPackParser() {
        val random = Random(0xAE617L)
        repeat(1_000) {
            val bytes = ByteArray(random.nextInt(4_097))
            random.nextBytes(bytes)
            SignedMalwarePackParser.parse(bytes)
        }
    }
}
