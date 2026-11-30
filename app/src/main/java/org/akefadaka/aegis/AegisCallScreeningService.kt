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
        val incoming = details.handle?.schemeSpecificPart?.let(::normalizeNumber)
        val blocked = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(BLOCKED_NUMBERS, emptySet()).orEmpty()
        val shouldBlock = incoming != null && incoming in blocked
        val response = CallResponse.Builder()
            .setDisallowCall(shouldBlock)
            .setRejectCall(shouldBlock)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(details, response)
    }

    private fun normalizeNumber(value: String): String =
        value.trim().replace(Regex("[^0-9+]"), "")

    companion object {
        const val PREFERENCES = "aegis_call_screening"
        const val BLOCKED_NUMBERS = "blocked_numbers"
    }
}
