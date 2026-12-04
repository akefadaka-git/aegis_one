package org.akefadaka.aegis

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignedRuleBodyContainerParserTest {
    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun provenance(id: String, body: ByteArray) =
        SignedRuleCatalogParser.RuleProvenance(
            ruleId = id,
            author = "Test Author",
            source = "https://example.org/$id",
            license = "MIT",
            version = "1.0.0",
            sha256 = sha256(body),
        )

    private fun container(vararg records: Pair<String, ByteArray>): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.write("AEGIS-BODIES/1\n".toByteArray(Charsets.US_ASCII))
            out.writeInt(records.size)
            records.forEach { (id, body) ->
                val idBytes = id.toByteArray(Charsets.US_ASCII)
                out.writeShort(idBytes.size)
                out.write(idBytes)
                out.writeInt(body.size)
                out.write(body)
            }
        }
        return buffer.toByteArray()
    }

    @Test fun acceptsBodiesOnlyWhenIdsAndDigestsMatchCatalog() {
        val alpha = "rule alpha body".toByteArray()
        val beta = "rule beta body".toByteArray()
        val catalog = listOf(provenance("rule.alpha", alpha), provenance("rule.beta", beta))
        val parsed = SignedRuleBodyContainerParser.parse(
            container("rule.alpha" to alpha, "rule.beta" to beta), catalog
        )
        assertTrue(parsed is SignedRuleBodyContainerParser.Result.Valid)
        assertEquals(2, (parsed as SignedRuleBodyContainerParser.Result.Valid).bodies.size)
    }

    @Test fun rejectsBodyDigestMismatch() {
        val catalog = listOf(provenance("rule.alpha", "expected".toByteArray()))
        val parsed = SignedRuleBodyContainerParser.parse(
            container("rule.alpha" to "different".toByteArray()), catalog
        )
        assertEquals("rule-body-digest-mismatch", (parsed as SignedRuleBodyContainerParser.Result.Invalid).reason)
    }

    @Test fun rejectsRecordOrderAndCountMismatch() {
        val alpha = "a".toByteArray()
        val beta = "b".toByteArray()
        val catalog = listOf(provenance("rule.alpha", alpha), provenance("rule.beta", beta))
        val wrongOrder = SignedRuleBodyContainerParser.parse(
            container("rule.beta" to beta, "rule.alpha" to alpha), catalog
        )
        assertEquals("rule-body-order-or-id-mismatch", (wrongOrder as SignedRuleBodyContainerParser.Result.Invalid).reason)
        val wrongCount = SignedRuleBodyContainerParser.parse(container("rule.alpha" to alpha), catalog)
        assertEquals("rule-body-count-mismatch", (wrongCount as SignedRuleBodyContainerParser.Result.Invalid).reason)
    }

    @Test fun rejectsTruncationAndTrailingBytes() {
        val body = "body".toByteArray()
        val catalog = listOf(provenance("rule.alpha", body))
        val valid = container("rule.alpha" to body)
        val truncated = SignedRuleBodyContainerParser.parse(valid.copyOf(valid.size - 1), catalog)
        assertTrue(truncated is SignedRuleBodyContainerParser.Result.Invalid)
        val trailing = SignedRuleBodyContainerParser.parse(valid + byteArrayOf(0), catalog)
        assertEquals("rule-body-container-trailing-data", (trailing as SignedRuleBodyContainerParser.Result.Invalid).reason)
    }

    @Test fun rejectsInvalidHeaderAndEmptyCatalog() {
        val body = "body".toByteArray()
        val catalog = listOf(provenance("rule.alpha", body))
        val invalidHeader = container("rule.alpha" to body).also { it[0] = 'X'.code.toByte() }
        assertEquals(
            "rule-body-container-header-invalid",
            (SignedRuleBodyContainerParser.parse(invalidHeader, catalog) as SignedRuleBodyContainerParser.Result.Invalid).reason
        )
        assertEquals(
            "rule-body-catalog-invalid",
            (SignedRuleBodyContainerParser.parse(container("rule.alpha" to body), emptyList()) as SignedRuleBodyContainerParser.Result.Invalid).reason
        )
    }
}
