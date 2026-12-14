package org.example.mobile.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionTallyTest {
    @Test
    fun onlySuccessCountsAsGood() {
        val tally = ProtectionTally.of(
            listOf(StatusTone.SUCCESS, StatusTone.NEUTRAL, StatusTone.UNKNOWN, StatusTone.UNKNOWN),
        )
        assertEquals(ProtectionTally(attention = 0, good = 1, other = 3), tally)
    }

    @Test
    fun warningHighAndCriticalNeedAttention() {
        val tally = ProtectionTally.of(listOf(StatusTone.WARNING, StatusTone.HIGH, StatusTone.CRITICAL, StatusTone.SUCCESS))
        assertEquals(3, tally.attention)
        assertEquals(4, tally.total)
    }

    @Test
    fun emptyListIsAllZero() {
        assertEquals(ProtectionTally(0, 0, 0), ProtectionTally.of(emptyList()))
    }
}
