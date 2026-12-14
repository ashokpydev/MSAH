package org.example.mobile.core.domain.risk

/**
 * On-device implementation of the illustrative SRS section 9 risk model. It mirrors
 * backend/src/shared/risk.py so local and server results agree. Weights and thresholds
 * are draft values that still require calibration on labelled data.
 *
 * Absence of evidence is always UNKNOWN, never LOW.
 */
enum class RiskLevel { UNKNOWN, LOW, MODERATE, HIGH, CRITICAL }

/** Reviewed, versioned indicators. Each maps to a localized explanation. */
enum class Finding(val points: Int, val financial: Boolean = false) {
    URGENCY(25),
    CREDENTIAL_REQUEST(35),
    FINANCIAL_LANGUAGE(15, financial = true),
    JOB_OR_LOTTERY(30),
    DIGITAL_ARREST(40, financial = true),
    INVESTMENT_SCAM(30, financial = true),
    FAKE_CUSTOMER_CARE(25, financial = true),
    REMOTE_ACCESS(35, financial = true),
    UNTRUSTED_INSTRUCTION(10),
    SECRET_VALUE(30),
    LINK_PRESENT(0),
    URL_PRIVATE_DESTINATION(90),
    URL_INVALID(90),
    URL_BRAND_IMPERSONATION(45),
    URL_PUNYCODE(30),
    URL_COMPLEX_HOST(20),
    URL_SUSPICIOUS_TLD(15),
    URL_SHORTENER(20),
    URL_ACTION_WORD(15),
    URL_NOT_ENCRYPTED(10),
    URL_AT_OBFUSCATION(30),
    UPI_INVALID_ID(35, financial = true),
    UPI_CREDENTIAL_WORDS(40, financial = true),
    UPI_REFUND_TRAP(40, financial = true),
    UPI_COLLECT_REQUEST(25, financial = true),
    UPI_LARGE_AMOUNT(15, financial = true),
    UPI_BAD_AMOUNT(20, financial = true),
    WIFI_OPEN(45),
    WIFI_WEP(40),
    QR_OPENS_OTHER_APP(40),
}

/** Localized recommended actions. */
enum class Advice {
    NOT_ENOUGH_EVIDENCE,
    VERIFY_OFFICIAL,
    STAY_CAUTIOUS,
    NEVER_SHARE_SECRETS,
    DO_NOT_OPEN_OR_PAY,
    STOP_NOW,
    REPORT_1930,
    UNKNOWN_REPUTATION_NOT_SAFE,
    CHECK_FULL_ADDRESS,
    CONFIRM_PAYEE,
    SCANNING_SENDS_MONEY,
    AVOID_PAYMENTS_ON_NETWORK,
    JOIN_KNOWN_NETWORKS,
}

enum class ContentKind { MESSAGE, URL, QR_URL, QR_UPI, QR_WIFI, QR_TEXT, QR_OTHER, UPI }

data class Assessment(
    val kind: ContentKind,
    val level: RiskLevel,
    val score: Int?,
    /** Share of model weight backed by evidence; not a calibrated probability. */
    val evidenceCoverage: Float?,
    val findings: List<Finding>,
    val advice: List<Advice>,
    val decoded: Map<String, String> = emptyMap(),
    /** QR-005/QR-007: decoded content must be confirmed before anything is opened. */
    val requiresConfirmation: Boolean = false,
    /** A link or payment URI the user may choose to open after confirming. */
    val openTarget: String? = null,
    /** Text shown back to the user with credentials masked. */
    val redactedInput: String = "",
) {
    val isFinancial: Boolean
        get() = findings.any { it.financial } || kind == ContentKind.QR_UPI ||
            kind == ContentKind.UPI
}

data class RiskFactors(
    val reputation: Int? = null,
    val fraudPattern: Int? = null,
    val behaviour: Int? = null,
    val context: Int? = null,
)

data class RiskScore(val level: RiskLevel, val score: Int?, val coverage: Float?)

object RiskEngine {
    const val MODEL_VERSION = "srs-s9-weighted-v1-uncalibrated"

    private const val W_REPUTATION = 0.40
    private const val W_PATTERN = 0.30
    private const val W_BEHAVIOUR = 0.20
    private const val W_CONTEXT = 0.10

    fun classify(score: Int): RiskLevel {
        require(score in 0..100) { "score must be 0..100" }
        return when {
            score < 25 -> RiskLevel.LOW
            score < 50 -> RiskLevel.MODERATE
            score < 75 -> RiskLevel.HIGH
            else -> RiskLevel.CRITICAL
        }
    }

    /**
     * Weights are renormalised over the factors that have evidence so a missing
     * reputation lookup never drags a score towards "low".
     */
    fun score(factors: RiskFactors): RiskScore {
        val available = listOfNotNull(
            factors.reputation?.let { W_REPUTATION to it.coerceIn(0, 100) },
            factors.fraudPattern?.let { W_PATTERN to it.coerceIn(0, 100) },
            factors.behaviour?.let { W_BEHAVIOUR to it.coerceIn(0, 100) },
            factors.context?.let { W_CONTEXT to it.coerceIn(0, 100) },
        )
        if (available.isEmpty()) return RiskScore(RiskLevel.UNKNOWN, null, null)
        val weightTotal = available.sumOf { it.first }
        val weighted = available.sumOf { it.first * it.second }
        // Half-up rounding so the SRS worked example (65.5) gives 66.
        val value = (weighted / weightTotal + 0.5).toInt()
        val coverage = (Math.round(weightTotal * 100) / 100.0).toFloat()
        return RiskScore(classify(value), value, coverage)
    }

    fun patternScore(points: List<Int>): Int? =
        if (points.isEmpty()) null else points.sum().coerceIn(0, 100)
}
