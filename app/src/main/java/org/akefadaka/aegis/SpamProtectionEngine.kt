package org.akefadaka.aegis

import java.net.IDN
import java.net.URI
import java.util.Locale

enum class MessageRisk { LOW, REVIEW, HIGH }

data class SpamAnalysis(
    val risk: MessageRisk,
    val score: Int,
    val reasons: List<String>,
    val urls: List<String>
)

object SpamProtectionEngine {
    private val urlRegex = Regex("(?i)\\b(?:https?://|www\\.)[^\\s<>\\\"]+")
    private val urgentPhrases = listOf(
        "act now", "urgent", "immediately", "within 24 hours", "account suspended",
        "account will be closed", "verify now", "limited time", "final warning",
        "ወዲያውኑ", "አሁን ያረጋግጡ"
    )
    private val credentialPhrases = listOf(
        "password", "one-time password", "otp", "verification code", "pin code",
        "login details", "security code", "የይለፍ ቃል", "ሚስጥራዊ ቁጥር"
    )
    private val paymentPhrases = listOf(
        "send money", "pay a fee", "claim your prize", "you have won", "gift card",
        "bank transfer", "mobile money", "ይላኩ", "ገንዘብ"
    )
    private val impersonationPhrases = listOf(
        "customer support", "bank security", "tax authority", "police department",
        "delivery failed", "your bank", "government grant"
    )
    private val knownBrandDomains = mapOf(
        "paypal" to "paypal.com", "google" to "google.com", "microsoft" to "microsoft.com",
        "apple" to "apple.com", "amazon" to "amazon.com", "facebook" to "facebook.com",
        "instagram" to "instagram.com", "netflix" to "netflix.com"
    )
    private val linkShorteners = setOf("bit.ly", "tinyurl.com", "t.co", "is.gd", "cutt.ly", "rb.gy")

    fun analyze(message: String): SpamAnalysis {
        val normalized = message.lowercase(Locale.ROOT)
        val reasons = linkedSetOf<String>()
        var score = 0

        val urls = urlRegex.findAll(message).map { it.value.trimEnd('.', ',', ';', ')', ']', '!') }
            .distinct().take(20).toList()
        if (urls.isNotEmpty()) {
            score += 12
            reasons += "Contains a link. Do not open it unless you independently trust the destination."
        }
        urls.forEach { raw ->
            val host = extractHost(raw)
            if (host == null) {
                score += 20
                reasons += "A link destination could not be safely interpreted."
            } else {
                if (host.startsWith("xn--") || host.split('.').any { it.startsWith("xn--") }) {
                    score += 25
                    reasons += "Link uses an internationalized/punycode domain that can disguise look-alike names."
                }
                if (host.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}$"))) {
                    score += 25
                    reasons += "Link points directly to an IP address rather than a recognizable domain."
                }
                if (raw.startsWith("http://", true)) {
                    score += 12
                    reasons += "Link uses unencrypted HTTP."
                }
                if (host.count { it == '-' } >= 3 || host.length > 45) {
                    score += 8
                    reasons += "Link domain has an unusual structure; verify it independently."
                }
                if (host in linkShorteners) {
                    score += 18
                    reasons += "Link uses a URL-shortening service that hides the final destination."
                }
                val misleadingBrand = knownBrandDomains.entries.firstOrNull { (brand, official) ->
                    host.contains(brand) && host != official && !host.endsWith(".$official")
                }
                if (misleadingBrand != null) {
                    score += 25
                    reasons += "Link domain contains the name of " + misleadingBrand.key +
                        " but is not its recognized official domain."
                }
            }
        }
        if (urgentPhrases.any { normalized.contains(it) }) {
            score += 18
            reasons += "Uses urgency or threat language to pressure a quick response."
        }
        if (credentialPhrases.any { normalized.contains(it) }) {
            score += 35
            reasons += "Requests or mentions credentials, PINs, OTPs, or verification codes. Never share these."
        }
        if (paymentPhrases.any { normalized.contains(it) }) {
            score += 25
            reasons += "Contains payment, money-transfer, or prize-claim language."
        }
        if (impersonationPhrases.any { normalized.contains(it) }) {
            score += 15
            reasons += "May be impersonating an institution or support organization."
        }
        if (Regex("(?i)\\b(?:password|otp|pin|verification code)\\b.{0,35}\\b(?:send|reply|share|provide)\\b").containsMatchIn(message) ||
            Regex("(?i)\\b(?:send|reply|share|provide)\\b.{0,35}\\b(?:password|otp|pin|verification code)\\b").containsMatchIn(message)) {
            score += 20
            reasons += "Explicitly asks you to send a secret or authentication code."
        }

        val bounded = score.coerceAtMost(100)
        val risk = when {
            bounded >= 55 -> MessageRisk.HIGH
            bounded >= 25 -> MessageRisk.REVIEW
            else -> MessageRisk.LOW
        }
        if (reasons.isEmpty()) reasons += "No configured phishing or spam indicators matched. This does not prove the message is legitimate."
        return SpamAnalysis(risk, bounded, reasons.toList(), urls)
    }

    private fun extractHost(raw: String): String? = runCatching {
        val normalized = if (raw.startsWith("www.", true)) "https://$raw" else raw
        val host = URI(normalized).host ?: return null
        IDN.toASCII(host).lowercase(Locale.ROOT)
    }.getOrNull()
}
