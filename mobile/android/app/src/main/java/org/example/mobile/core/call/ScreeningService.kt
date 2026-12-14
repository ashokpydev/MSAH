package org.example.mobile.core.call

import android.telecom.Call
import android.telecom.CallScreeningService
import org.example.mobile.SecurityApplication
import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.ScreeningReason
import org.example.mobile.core.domain.call.CallScreener
import org.example.mobile.core.domain.call.PhoneNumbers
import org.example.mobile.core.domain.call.ScreeningEvent
import java.util.concurrent.Executors

/**
 * CALL-001/004/005/006/008: screens incoming calls with local rules only.
 *
 * Android gives a call-screening app about five seconds to respond. The decision is
 * deterministic and local (encrypted block/allow lists); no network request, cloud
 * reputation or language model is on this path. Any failure allows the call.
 */
class ScreeningService : CallScreeningService() {
    private val executor = Executors.newSingleThreadExecutor()

    override fun onScreenCall(callDetails: Call.Details) {
        val incoming = callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        if (!incoming) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }
        executor.execute {
            val response = try {
                screen(callDetails)
            } catch (_: Exception) {
                CallResponse.Builder().build() // Fail open: never block on an internal error.
            }
            respondToCall(callDetails, response)
        }
    }

    private fun screen(callDetails: Call.Details): CallResponse {
        val repository = (application as SecurityApplication).container.callProtection
        val number = callDetails.handle?.schemeSpecificPart
        val (key, decision) = CallScreener.decide(number, repository.rules())
        val shouldRecord = decision.reason != ScreeningReason.SCREENING_DISABLED &&
            decision.reason != ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE
        if (shouldRecord) {
            repository.recordScreening(
                ScreeningEvent(
                    maskedNumber = key?.let(PhoneNumbers::mask) ?: "—",
                    outcome = decision.outcome,
                    reason = decision.reason,
                    at = System.currentTimeMillis(),
                ),
            )
        }
        val builder = CallResponse.Builder()
        if (decision.outcome == ScreeningOutcome.BLOCK) {
            builder.setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .setSkipCallLog(false) // Keep it visible in the call log for review (CALL-012).
        }
        return builder.build()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
