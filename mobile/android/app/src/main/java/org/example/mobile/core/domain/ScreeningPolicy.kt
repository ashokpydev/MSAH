package org.example.mobile.core.domain

object ScreeningPolicy {
    fun decide(
        screeningEnabled: Boolean,
        automaticBlockingEnabled: Boolean,
        explicitlyAllowed: Boolean,
        explicitlyBlocked: Boolean,
        validNumber: Boolean,
        verifiedHighConfidenceEvidence: Boolean,
    ): ScreeningDecision {
        if (explicitlyAllowed) {
            return ScreeningDecision(ScreeningOutcome.ALLOW, ScreeningReason.TRUSTED_ALLOWLIST)
        }

        if (!screeningEnabled) {
            return ScreeningDecision(ScreeningOutcome.ALLOW, ScreeningReason.SCREENING_DISABLED)
        }

        if (explicitlyBlocked && validNumber) {
            return ScreeningDecision(ScreeningOutcome.BLOCK, ScreeningReason.EXPLICIT_BLOCKLIST)
        }

        if (!verifiedHighConfidenceEvidence) {
            return ScreeningDecision(
                ScreeningOutcome.ALLOW,
                ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE,
            )
        }

        if (!automaticBlockingEnabled) {
            return ScreeningDecision(ScreeningOutcome.WARN, ScreeningReason.BLOCKING_NOT_OPTED_IN)
        }

        return ScreeningDecision(
            ScreeningOutcome.BLOCK,
            ScreeningReason.VERIFIED_HIGH_CONFIDENCE,
        )
    }
}
