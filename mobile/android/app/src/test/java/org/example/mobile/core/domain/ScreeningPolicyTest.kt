package org.example.mobile.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreeningPolicyTest {
    @Test
    fun allowlistWinsWhenItConflictsWithBlocklist() {
        val decision = ScreeningPolicy.decide(
            screeningEnabled = true,
            automaticBlockingEnabled = true,
            explicitlyAllowed = true,
            explicitlyBlocked = true,
            validNumber = true,
            verifiedHighConfidenceEvidence = true,
        )

        assertEquals(ScreeningOutcome.ALLOW, decision.outcome)
        assertEquals(ScreeningReason.TRUSTED_ALLOWLIST, decision.reason)
    }

    @Test
    fun unknownEvidenceDoesNotBlock() {
        val decision = ScreeningPolicy.decide(
            screeningEnabled = true,
            automaticBlockingEnabled = true,
            explicitlyAllowed = false,
            explicitlyBlocked = false,
            validNumber = true,
            verifiedHighConfidenceEvidence = false,
        )

        assertEquals(ScreeningOutcome.ALLOW, decision.outcome)
        assertEquals(ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE, decision.reason)
    }

    @Test
    fun reputationOnlyBlocksWhenUserEnabledAutomaticBlocking() {
        val decision = ScreeningPolicy.decide(
            screeningEnabled = true,
            automaticBlockingEnabled = false,
            explicitlyAllowed = false,
            explicitlyBlocked = false,
            validNumber = true,
            verifiedHighConfidenceEvidence = true,
        )

        assertEquals(ScreeningOutcome.WARN, decision.outcome)
        assertEquals(ScreeningReason.BLOCKING_NOT_OPTED_IN, decision.reason)
    }

    @Test
    fun disabledScreeningAlwaysAllows() {
        val decision = ScreeningPolicy.decide(
            screeningEnabled = false,
            automaticBlockingEnabled = true,
            explicitlyAllowed = false,
            explicitlyBlocked = true,
            validNumber = true,
            verifiedHighConfidenceEvidence = true,
        )

        assertEquals(ScreeningOutcome.ALLOW, decision.outcome)
        assertEquals(ScreeningReason.SCREENING_DISABLED, decision.reason)
    }

    @Test
    fun invalidNumberDoesNotTriggerExplicitBlock() {
        val decision = ScreeningPolicy.decide(
            screeningEnabled = true,
            automaticBlockingEnabled = true,
            explicitlyAllowed = false,
            explicitlyBlocked = true,
            validNumber = false,
            verifiedHighConfidenceEvidence = false,
        )

        assertEquals(ScreeningOutcome.ALLOW, decision.outcome)
        assertEquals(ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE, decision.reason)
    }
}
