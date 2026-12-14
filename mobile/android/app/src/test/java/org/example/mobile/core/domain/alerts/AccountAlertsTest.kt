package org.example.mobile.core.domain.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class AccountAlertsTest {
    @Test
    fun serverTimestampsWithOffsetsAreParsed() {
        val expected = Instant.parse("2026-12-14T15:46:00.123456Z")
        assertEquals(expected, AccountAlerts.parseTime("2026-12-14T15:46:00.123456+00:00"))
        assertEquals(expected, AccountAlerts.parseTime("2026-12-14T21:16:00.123456+05:30"))
        assertEquals(expected, AccountAlerts.parseTime("2026-12-14T15:46:00.123456Z"))
    }

    @Test
    fun missingOrMalformedTimesAreUnknown() {
        assertNull(AccountAlerts.parseTime(null))
        assertNull(AccountAlerts.parseTime("yesterday"))
    }
}
