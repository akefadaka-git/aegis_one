package org.akefadaka.aegis

import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Strict parser for the signed-pack provenance catalog (AEGIS-RULES/1).
 * This is metadata only: it does not parse or execute YARA rule source.
 */
object SignedRuleCatalogParser {
    const val HEADER = "AEGIS-RULES/1"
    const val MAX_RULES = 100_000
    const val MAX_LINE_BYTES = 2_048
    const val MAX_CATALOG_BYTES = 16 * 1024 * 1024
    private val idPattern = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    private val versionPattern = Regex("^(0|[1-9][0-9]{0,18})\\.(0|[1-9][0-9]{0,18})\\.(0|[1-9][0-9]{0,18})$")
    private val digestPattern = Regex("^[a-f0-9]{64}$")
    private val spdxPattern = Regex("^[A-Za-z0-9][A-Za-z0-9.+-]{0,63}$")

    data class RuleProvenance(
        val ruleId: String,
        val author: String,
        val source: String,
        val license: String,
        val version: String,
        val sha256: String,
    )

    sealed interface Result {
        data class Valid(val rules: List<RuleProvenance>) : Result
        data class Invalid(val reason: String) : Result
    }

    fun parse(bytes: ByteArray): Result {
        if (bytes.isEmpty()) return Result.Invalid("catalog-empty")
        if (bytes.size > MAX_CATALOG_BYTES) return Result.Invalid("catalog-size-invalid")
        val text = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            return Result.Invalid("catalog-invalid-utf8")
        }
        if (!text.endsWith("\n") || text.contains('\r') || text.contains('\u0000')) {
            return Result.Invalid("catalog-not-canonical")
        }
        val lines = text.dropLast(1).split('\n')
        if (lines.size < 2 || lines[0] != HEADER) return Result.Invalid("catalog-header-invalid")
        if (lines.size - 1 > MAX_RULES) return Result.Invalid("catalog-rule-limit")
        val rules = ArrayList<RuleProvenance>(lines.size - 1)
        var previousId: String? = null
        for (line in lines.drop(1)) {
            if (line.toByteArray(Charsets.UTF_8).size > MAX_LINE_BYTES) return Result.Invalid("catalog-line-too-long")
            val fields = line.split('\t')
            if (fields.size != 6 || fields.any { it.isEmpty() || it != it.trim() }) {
                return Result.Invalid("provenance-fields-invalid")
            }
            val id = fields[0]
            val author = fields[1]
            val source = fields[2]
            val license = fields[3]
            val version = fields[4]
            val digest = fields[5]
            if (!id.matches(idPattern)) return Result.Invalid("provenance-rule-id-invalid")
            if (previousId != null && previousId >= id) return Result.Invalid("provenance-order-or-duplicate")
            if (author.length > 160 || author.any { Character.isISOControl(it) }) {
                return Result.Invalid("provenance-author-invalid")
            }
            val uri = try { URI(source) } catch (_: Exception) { null }
            if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank() ||
                uri.userInfo != null || uri.fragment != null ||
                (uri.port != -1 && uri.port !in 1..65_535) || source.length > 512) {
                return Result.Invalid("provenance-source-invalid")
            }
            if (!license.matches(spdxPattern) || license.equals("NOASSERTION", true) ||
                license.equals("NONE", true) || license.startsWith("LicenseRef-", true)) {
                return Result.Invalid("provenance-license-invalid")
            }
            if (!version.matches(versionPattern)) return Result.Invalid("provenance-version-invalid")
            if (!digest.matches(digestPattern)) return Result.Invalid("provenance-digest-invalid")
            rules += RuleProvenance(id, author, source, license, version, digest)
            previousId = id
        }
        return Result.Valid(rules)
    }
}
