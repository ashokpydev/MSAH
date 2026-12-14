package org.example.mobile.core.domain.call

import org.example.mobile.core.domain.ScreeningDecision
import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.ScreeningPolicy
import org.example.mobile.core.domain.ScreeningReason

object PhoneNumbers {
    /**
     * Canonical key: the last 10 digits for Indian numbers (drops +91 / 0 prefixes),
     * otherwise all digits. Returns null for inputs that cannot be a phone number.
     */
    fun normalize(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val digits = input.filter { it.isDigit() }
        if (digits.length < 7 || digits.length > 15) return null
        return when {
            digits.length == 12 && digits.startsWith("91") -> digits.takeLast(10)
            digits.length == 11 && digits.startsWith("0") -> digits.takeLast(10)
            else -> digits
        }
    }

    /** Masked form for display in lists and logs: 98•••••210. */
    fun mask(key: String): String =
        if (key.length <= 5) key else key.take(2) + "•".repeat(key.length - 5) + key.takeLast(3)
}

enum class ReportCategory { SPAM, FRAUD, IMPERSONATION, TELEMARKETING, OTHER }

data class NumberEntry(val key: String, val label: String = "", val addedAt: Long)

data class ScreeningEvent(
    val maskedNumber: String,
    val outcome: ScreeningOutcome,
    val reason: ScreeningReason,
    val at: Long,
)

data class CallSettings(
    val screeningEnabled: Boolean = true,
    /** CALL-004: automatic blocking is opt-in. */
    val autoBlockEnabled: Boolean = false,
)

data class CallRules(
    val settings: CallSettings,
    val blocked: Set<String>,
    val allowed: Set<String>,
    /** Verified, unexpired high-confidence spam keys from a synced snapshot. */
    val verifiedSpam: Set<String> = emptySet(),
)

object CallScreener {
    /**
     * Deterministic, local, bounded decision for the 5-second CallScreeningService
     * deadline. No network or LLM is on this path. Unknown numbers are never blocked
     * for lack of reputation (SRS acceptance: unknown call offline).
     */
    fun decide(rawNumber: String?, rules: CallRules): Pair<String?, ScreeningDecision> {
        val key = PhoneNumbers.normalize(rawNumber)
        val decision = ScreeningPolicy.decide(
            screeningEnabled = rules.settings.screeningEnabled,
            automaticBlockingEnabled = rules.settings.autoBlockEnabled,
            explicitlyAllowed = key != null && key in rules.allowed,
            explicitlyBlocked = key != null && key in rules.blocked,
            validNumber = key != null,
            verifiedHighConfidenceEvidence = key != null && key in rules.verifiedSpam,
        )
        return key to decision
    }
}
