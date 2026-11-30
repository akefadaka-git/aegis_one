package org.akefadaka.aegis

import android.telecom.Call
import android.telecom.CallScreeningService
import android.os.Build

/**
 * Optional user-authorized call screening. It only rejects numbers the user
 * explicitly added to the local block list; it does not upload call metadata.
 */
class AegisCallScreeningService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        val incoming = details.handle?.schemeSpecificPart
        val blocked = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(BLOCKED_NUMBERS, emptySet()).orEmpty()
        val shouldBlock = incoming != null && shouldBlockNumber(incoming, blocked)
        val response = CallResponse.Builder()
            .setDisallowCall(shouldBlock)
            .setRejectCall(shouldBlock)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(details, response)
    }

    companion object {
        const val PREFERENCES = "aegis_call_screening"
        const val BLOCKED_NUMBERS = "blocked_numbers"

        internal fun normalizeNumber(value: String): String =
            value.trim().replace(Regex("[^0-9+]"), "")

        internal fun shouldBlockNumber(incoming: String, blockedNumbers: Set<String>): Boolean {
            val normalized = normalizeNumber(incoming)
            return normalized.isNotEmpty() && normalized in blockedNumbers
        }
    }
}
