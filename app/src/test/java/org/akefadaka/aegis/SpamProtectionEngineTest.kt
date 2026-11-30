package org.akefadaka.aegis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamProtectionEngineTest {
    @Test fun flagsCredentialHarvestingAndUrgencyAsHighRisk() {
        val result = SpamProtectionEngine.analyze(
            "URGENT: your bank account will be suspended. Reply with your OTP and password immediately."
        )
        assertEquals(MessageRisk.HIGH, result.risk)
        assertTrue(result.reasons.any { it.contains("credentials") || it.contains("secret") })
    }

    @Test fun identifiesSuspiciousIpAndHttpLink() {
        val result = SpamProtectionEngine.analyze("Verify now at http://192.0.2.10/login")
        assertTrue(result.urls.isNotEmpty())
        assertTrue(result.reasons.any { it.contains("IP address") })
        assertTrue(result.reasons.any { it.contains("HTTP") })
    }

    @Test fun flagsBrandLookalikeAndShortenedLinks() {
        val result = SpamProtectionEngine.analyze("Review this: https://paypal-security-check.example/login and https://bit.ly/a1")
        assertTrue(result.risk != MessageRisk.LOW)
        assertTrue(result.reasons.any { it.contains("official domain") })
        assertTrue(result.reasons.any { it.contains("shortening") })
    }

    @Test fun benignTextDoesNotInventThreats() {
        val result = SpamProtectionEngine.analyze("The meeting starts at 10:00. Please bring the report.")
        assertEquals(MessageRisk.LOW, result.risk)
        assertTrue(result.reasons.single().contains("No configured"))
    }

    @Test fun flagsPrizeAndPaymentPressure() {
        val result = SpamProtectionEngine.analyze("You have won a prize. Send money to claim your gift card.")
        assertTrue(result.risk != MessageRisk.LOW)
    }
}
