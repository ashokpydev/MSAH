package org.example.mobile.core.domain.alerts

import org.example.mobile.core.domain.push.PushAlertType
import java.time.Instant
import java.time.OffsetDateTime

/**
 * An alert the server recorded for the signed-in account. Only the type and time are
 * shown; alert payloads are minimal identifiers and are not displayed.
 */
data class AccountAlert(
    val id: String,
    val type: PushAlertType,
    val createdAt: Instant?,
    val read: Boolean,
)

object AccountAlerts {
    fun typeFromWire(value: String?): PushAlertType = when (value) {
        "incident" -> PushAlertType.INCIDENT
        "investigation" -> PushAlertType.INVESTIGATION
        "account" -> PushAlertType.ACCOUNT
        else -> PushAlertType.SECURITY_ALERT
    }

    /** Accepts `...Z` and `...+00:00` (the server's form); anything else is unknown. */
    fun parseTime(value: String?): Instant? = value?.let {
        runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
    }

    /** Newest first; unknown times last. */
    fun sorted(alerts: List<AccountAlert>): List<AccountAlert> =
        alerts.sortedWith(compareByDescending<AccountAlert> { it.createdAt != null }.thenByDescending { it.createdAt })
}
