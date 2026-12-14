package org.example.mobile.core.domain.incident

/** SRS 5.12 incident response. Guidance is static and reviewed; nothing is sent anywhere. */
enum class IncidentType { MONEY_LOST, ACCOUNT_COMPROMISED, SUSPICIOUS_APP, SCAM_CONTACT, OTHER }

enum class IncidentStatus { OPEN, IN_PROGRESS, RESOLVED }

enum class RecoveryStep {
    CALL_1930,
    CONTACT_BANK,
    FILE_PORTAL_COMPLAINT,
    CHANGE_PASSWORDS,
    ENABLE_SCREEN_LOCK,
    REVIEW_TRANSACTIONS,
    KEEP_EVIDENCE,
    REMOVE_APPS,
    STOP_CONTACT,
}

data class Incident(
    val id: String,
    val type: IncidentType,
    val note: String,
    val createdAt: Long,
    val status: IncidentStatus,
    val completedSteps: Set<RecoveryStep>,
)

object IncidentGuidance {
    const val HELPLINE = "1930"
    const val PORTAL = "https://cybercrime.gov.in"

    /** Ordered so the most time-critical action comes first. */
    fun stepsFor(type: IncidentType): List<RecoveryStep> = when (type) {
        IncidentType.MONEY_LOST -> listOf(
            RecoveryStep.CALL_1930,
            RecoveryStep.CONTACT_BANK,
            RecoveryStep.FILE_PORTAL_COMPLAINT,
            RecoveryStep.KEEP_EVIDENCE,
            RecoveryStep.REVIEW_TRANSACTIONS,
            RecoveryStep.CHANGE_PASSWORDS,
        )
        IncidentType.ACCOUNT_COMPROMISED -> listOf(
            RecoveryStep.CHANGE_PASSWORDS,
            RecoveryStep.CONTACT_BANK,
            RecoveryStep.REVIEW_TRANSACTIONS,
            RecoveryStep.ENABLE_SCREEN_LOCK,
            RecoveryStep.FILE_PORTAL_COMPLAINT,
        )
        IncidentType.SUSPICIOUS_APP -> listOf(
            RecoveryStep.REMOVE_APPS,
            RecoveryStep.CHANGE_PASSWORDS,
            RecoveryStep.REVIEW_TRANSACTIONS,
            RecoveryStep.ENABLE_SCREEN_LOCK,
        )
        IncidentType.SCAM_CONTACT -> listOf(
            RecoveryStep.STOP_CONTACT,
            RecoveryStep.KEEP_EVIDENCE,
            RecoveryStep.FILE_PORTAL_COMPLAINT,
        )
        IncidentType.OTHER -> listOf(
            RecoveryStep.KEEP_EVIDENCE,
            RecoveryStep.CHANGE_PASSWORDS,
            RecoveryStep.FILE_PORTAL_COMPLAINT,
        )
    }

    fun statusFor(incident: Incident): IncidentStatus {
        val steps = stepsFor(incident.type)
        return when {
            incident.status == IncidentStatus.RESOLVED -> IncidentStatus.RESOLVED
            incident.completedSteps.isEmpty() -> IncidentStatus.OPEN
            else -> IncidentStatus.IN_PROGRESS
        }.let { if (steps.all { it in incident.completedSteps }) IncidentStatus.RESOLVED else it }
    }
}
