package org.akefadaka.aegis

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Parses the separately framed, non-executable rule-body container.
 *
 * Wire format (big-endian): ASCII magic + uint32 record count, then for each
 * catalog-ordered record: uint16 rule-id byte length, ASCII rule-id bytes,
 * uint32 body length, and opaque body bytes. This binds bodies to catalog
 * digests without parsing, compiling, or executing rule source.
 */
object SignedRuleBodyContainerParser {
    private val MAGIC = "AEGIS-BODIES/1\n".toByteArray(Charsets.US_ASCII)
    const val MAX_CONTAINER_BYTES = 64 * 1024 * 1024
    const val MAX_BODY_BYTES = 1024 * 1024

    data class VerifiedBody(val ruleId: String, val bytes: ByteArray)

    sealed interface Result {
        data class Valid(val bodies: List<VerifiedBody>) : Result
        data class Invalid(val reason: String) : Result
    }

    fun parse(bytes: ByteArray, catalog: List<SignedRuleCatalogParser.RuleProvenance>): Result {
        if (bytes.isEmpty() || bytes.size > MAX_CONTAINER_BYTES) {
            return Result.Invalid("rule-body-container-size-invalid")
        }
        if (catalog.isEmpty() || catalog.size > SignedRuleCatalogParser.MAX_RULES) {
            return Result.Invalid("rule-body-catalog-invalid")
        }
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        if (input.remaining() < MAGIC.size + 4) return Result.Invalid("rule-body-container-truncated")
        for (expected in MAGIC) {
            if (input.get() != expected) return Result.Invalid("rule-body-container-header-invalid")
        }
        val count = input.int
        if (count != catalog.size) return Result.Invalid("rule-body-count-mismatch")

        val bodies = ArrayList<VerifiedBody>(count)
        for (index in 0 until count) {
            if (input.remaining() < 2) return Result.Invalid("rule-body-container-truncated")
            val idLength = input.short.toInt() and 0xffff
            if (idLength !in 1..128 || input.remaining() < idLength + 4) {
                return Result.Invalid("rule-body-record-invalid")
            }
            val idBytes = ByteArray(idLength)
            input.get(idBytes)
            if (idBytes.any { (it.toInt() and 0xff) > 0x7f }) {
                return Result.Invalid("rule-body-id-invalid")
            }
            val id = idBytes.toString(Charsets.US_ASCII)
            val expected = catalog[index]
            if (id != expected.ruleId) return Result.Invalid("rule-body-order-or-id-mismatch")

            val bodyLength = input.int
            if (bodyLength !in 1..MAX_BODY_BYTES || input.remaining() < bodyLength) {
                return Result.Invalid("rule-body-length-invalid")
            }
            val body = ByteArray(bodyLength)
            input.get(body)
            val digest = MessageDigest.getInstance("SHA-256").digest(body)
                .joinToString("") { "%02x".format(it) }
            if (!MessageDigest.isEqual(
                    digest.toByteArray(Charsets.US_ASCII),
                    expected.sha256.toByteArray(Charsets.US_ASCII),
                )
            ) {
                return Result.Invalid("rule-body-digest-mismatch")
            }
            bodies += VerifiedBody(id, body)
        }
        if (input.hasRemaining()) return Result.Invalid("rule-body-container-trailing-data")
        return Result.Valid(bodies)
    }
}
