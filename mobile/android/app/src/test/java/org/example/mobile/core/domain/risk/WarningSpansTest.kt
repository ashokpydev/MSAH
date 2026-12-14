package org.example.mobile.core.domain.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarningSpansTest {
    private fun phrases(text: String) = ThreatRules.warningSpans(text).map { text.substring(it) }

    @Test
    fun findsTheSameTermsTheRulesUse() {
        val text = "URGENT: your bank account blocked, share OTP immediately"
        assertEquals(listOf("URGENT", "bank", "account blocked", "OTP", "immediately"), phrases(text))
    }

    @Test
    fun respectsWordBoundariesAndMergesOverlaps() {
        // "pin" inside "spinning" is not a match; "account blocked" overlaps "blocked" terms.
        assertTrue(phrases("The spinning wheel stopped").isEmpty())
        assertEquals(listOf("lottery"), phrases("You won the lottery!"))
    }

    @Test
    fun findsTeluguTermsAndHandlesEmptyText() {
        assertEquals(listOf("వెంటనే"), phrases("వెంటనే చెప్పండి"))
        assertTrue(ThreatRules.warningSpans("").isEmpty())
    }
}
