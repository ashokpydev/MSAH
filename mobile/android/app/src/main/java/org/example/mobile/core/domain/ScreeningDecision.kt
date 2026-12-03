package org.example.mobile.core.domain

enum class ScreeningOutcome {
    ALLOW,
    WARN,
    BLOCK,
}

enum class ScreeningReason {
    TRUSTED_ALLOWLIST,
    EXPLICIT_BLOCKLIST,
    VERIFIED_HIGH_CONFIDENCE,
    UNKNOWN_OR_STALE_EVIDENCE,
    SCREENING_DISABLED,
    BLOCKING_NOT_OPTED_IN,
}

data class ScreeningDecision(
    val outcome: ScreeningOutcome,
    val reason: ScreeningReason,
)
