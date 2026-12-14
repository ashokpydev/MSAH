package org.example.mobile.core.domain.assistant

import org.example.mobile.core.domain.risk.Assessment
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.core.domain.risk.ThreatRules
import java.util.Locale

/**
 * Deterministic, on-device assistant. It never generates free text: replies are
 * reviewed topics plus the rule-based assessment of anything the user pastes. A
 * language model can replace the topic answers later, but never the assessment.
 */
enum class AssistantTopic {
    ASSESSMENT,
    UPI_SAFETY,
    OTP_SAFETY,
    MONEY_LOST,
    KYC_SCAM,
    QR_SAFETY,
    DIGITAL_ARREST,
    REMOTE_ACCESS,
    JOB_SCAM,
    REPORTING,
    CLARIFY,
}

data class AssistantReply(
    val topic: AssistantTopic,
    val assessment: Assessment? = null,
)

data class ChatTurn(val fromUser: Boolean, val text: String, val reply: AssistantReply? = null)

object LocalAssistant {
    private const val SHORT_TEXT = 80

    private val topics = listOf(
        AssistantTopic.MONEY_LOST to listOf(
            "lost money", "money lost", "sent money", "scammed", "fraud happened", "deducted",
            "డబ్బు పోయింది", "మోసపోయాను",
        ),
        AssistantTopic.REPORTING to listOf("report", "complaint", "1930", "cybercrime", "ఫిర్యాదు"),
        AssistantTopic.DIGITAL_ARREST to listOf("digital arrest", "cbi", "police call", "అరెస్ట్"),
        AssistantTopic.REMOTE_ACCESS to listOf("anydesk", "teamviewer", "screen share", "remote"),
        AssistantTopic.QR_SAFETY to listOf("qr", "scan code", "క్యూఆర్"),
        AssistantTopic.UPI_SAFETY to listOf("upi", "gpay", "phonepe", "paytm", "collect request"),
        AssistantTopic.OTP_SAFETY to listOf("otp", "pin", "cvv", "password", "ఓటీపీ"),
        AssistantTopic.KYC_SCAM to listOf("kyc", "account blocked", "pan update", "కేవైసీ"),
        AssistantTopic.JOB_SCAM to listOf("job", "task", "work from home", "lottery", "ఉద్యోగం"),
    )

    /** A pasted message, link or payment ID is assessed; a question gets a topic answer. */
    fun reply(input: String): AssistantReply {
        val text = input.trim().take(ThreatRules.MAX_MESSAGE_LENGTH)
        if (text.isEmpty()) return AssistantReply(AssistantTopic.CLARIFY)
        val lowered = text.lowercase(Locale.ROOT)

        if (lowered.startsWith("upi://") || Regex("""^[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}$""").matches(text)) {
            return AssistantReply(AssistantTopic.ASSESSMENT, ThreatRules.assessUpiInput(text))
        }
        if (ThreatRules.looksLikeUrl(text) && !text.contains(' ')) {
            return AssistantReply(AssistantTopic.ASSESSMENT, ThreatRules.assessUrl(text))
        }
        val assessment = ThreatRules.assessMessage(text)
        val topic = topics.firstOrNull { (_, terms) -> terms.any { lowered.contains(it) } }?.first
        val evidence = assessment.takeIf { it.level != RiskLevel.UNKNOWN }
        // Short text about a known topic gets reviewed guidance, plus any rule findings.
        if (topic != null && text.length <= SHORT_TEXT && ThreatRules.extractUrls(text).isEmpty()) {
            return AssistantReply(topic, evidence)
        }
        // Longer or pasted content is scored by the same rules as the scanner.
        if (evidence != null || text.length > SHORT_TEXT) {
            return AssistantReply(AssistantTopic.ASSESSMENT, assessment)
        }
        // AI-007: ask for specifics instead of guessing when nothing matches.
        return AssistantReply(topic ?: AssistantTopic.CLARIFY)
    }
}
