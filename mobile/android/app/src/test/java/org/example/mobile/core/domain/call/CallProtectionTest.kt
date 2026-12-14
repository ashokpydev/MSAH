package org.example.mobile.core.domain.call

import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.ScreeningReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallProtectionTest {
    @Test
    fun indianNumbersNormaliseToTenDigits() {
        assertEquals("9876543210", PhoneNumbers.normalize("+91 98765 43210"))
        assertEquals("9876543210", PhoneNumbers.normalize("098765-43210"))
        assertEquals("9876543210", PhoneNumbers.normalize("9876543210"))
        assertNull(PhoneNumbers.normalize("12"))
        assertNull(PhoneNumbers.normalize(null))
    }

    @Test
    fun maskHidesMiddleDigits() {
        assertEquals("98•••••210", PhoneNumbers.mask("9876543210"))
    }

    @Test
    fun unknownNumberIsNeverBlockedForLackOfEvidence() {
        val rules = CallRules(CallSettings(screeningEnabled = true, autoBlockEnabled = true), emptySet(), emptySet())
        val (_, decision) = CallScreener.decide("+91 90000 00000", rules)
        assertEquals(ScreeningOutcome.ALLOW, decision.outcome)
        assertEquals(ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE, decision.reason)
    }

    @Test
    fun userBlockedNumberIsRejectedWithReason() {
        val rules = CallRules(CallSettings(), blocked = setOf("9876543210"), allowed = emptySet())
        val (key, decision) = CallScreener.decide("+919876543210", rules)
        assertEquals("9876543210", key)
        assertEquals(ScreeningOutcome.BLOCK, decision.outcome)
        assertEquals(ScreeningReason.EXPLICIT_BLOCKLIST, decision.reason)
    }

    @Test
    fun trustedNumberWinsOverBlockList() {
        val rules = CallRules(CallSettings(), blocked = setOf("9876543210"), allowed = setOf("9876543210"))
        assertEquals(ScreeningOutcome.ALLOW, CallScreener.decide("9876543210", rules).second.outcome)
    }

    @Test
    fun verifiedSpamOnlyWarnsUntilUserOptsIn() {
        val spam = setOf("9123456789")
        val warn = CallScreener.decide("9123456789", CallRules(CallSettings(), emptySet(), emptySet(), spam))
        assertEquals(ScreeningOutcome.WARN, warn.second.outcome)
        val block = CallScreener.decide(
            "9123456789",
            CallRules(CallSettings(autoBlockEnabled = true), emptySet(), emptySet(), spam),
        )
        assertEquals(ScreeningOutcome.BLOCK, block.second.outcome)
    }

    @Test
    fun disabledScreeningAllowsEverything() {
        val rules = CallRules(CallSettings(screeningEnabled = false), blocked = setOf("9876543210"), allowed = emptySet())
        assertEquals(ScreeningReason.SCREENING_DISABLED, CallScreener.decide("9876543210", rules).second.reason)
    }
}
