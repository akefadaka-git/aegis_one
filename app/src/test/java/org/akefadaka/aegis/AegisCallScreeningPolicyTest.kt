package org.akefadaka.aegis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AegisCallScreeningPolicyTest {
    @Test
    fun blocksOnlyExactNormalizedUserManagedNumbers() {
        val blocked = setOf("+15551234567", "251911223344")
        assertTrue(AegisCallScreeningService.shouldBlockNumber("+1 (555) 123-4567", blocked))
        assertTrue(AegisCallScreeningService.shouldBlockNumber("251 911 223 344", blocked))
        assertFalse(AegisCallScreeningService.shouldBlockNumber("+15551234568", blocked))
        assertFalse(AegisCallScreeningService.shouldBlockNumber("unknown caller", blocked))
    }

    @Test
    fun emptyBlockListAllowsEveryIncomingNumber() {
        assertFalse(AegisCallScreeningService.shouldBlockNumber("+15551234567", emptySet()))
    }
}
