package org.example.mobile.core.domain

import org.example.mobile.core.domain.assistant.AssistantTopic
import org.example.mobile.core.domain.assistant.LocalAssistant
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentGuidance
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.example.mobile.core.domain.risk.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IncidentAndAssistantTest {
    @Test
    fun moneyLossStartsWithHelpline() {
        assertEquals(RecoveryStep.CALL_1930, IncidentGuidance.stepsFor(IncidentType.MONEY_LOST).first())
        assertEquals("1930", IncidentGuidance.HELPLINE)
    }

    @Test
    fun statusFollowsChecklistProgress() {
        val base = Incident("1", IncidentType.SCAM_CONTACT, "", 0L, IncidentStatus.OPEN, emptySet())
        assertEquals(IncidentStatus.OPEN, IncidentGuidance.statusFor(base))
        val partial = base.copy(completedSteps = setOf(RecoveryStep.STOP_CONTACT))
        assertEquals(IncidentStatus.IN_PROGRESS, IncidentGuidance.statusFor(partial))
        val done = base.copy(completedSteps = IncidentGuidance.stepsFor(IncidentType.SCAM_CONTACT).toSet())
        assertEquals(IncidentStatus.RESOLVED, IncidentGuidance.statusFor(done))
    }

    @Test
    fun assistantAnswersQuestionsWithReviewedTopics() {
        assertEquals(AssistantTopic.OTP_SAFETY, LocalAssistant.reply("Should I share my OTP?").topic)
        assertEquals(AssistantTopic.MONEY_LOST, LocalAssistant.reply("I lost money what now?").topic)
    }

    @Test
    fun shortTopicStatementGetsGuidanceWithRuleEvidence() {
        val reply = LocalAssistant.reply("Someone is asking for my OTP")
        assertEquals(AssistantTopic.OTP_SAFETY, reply.topic)
        assertEquals(RiskLevel.MODERATE, reply.assessment?.level)
    }

    @Test
    fun longPastedScamIsScoredNotAnsweredByTopic() {
        val sms = "Dear customer your KYC is expired. Update immediately at the link or your account " +
            "will be blocked today. Share OTP to complete."
        val reply = LocalAssistant.reply(sms)
        assertEquals(AssistantTopic.ASSESSMENT, reply.topic)
        assertEquals(RiskLevel.CRITICAL, reply.assessment?.level)
    }

    @Test
    fun assistantAssessesPastedContentWithRules() {
        val reply = LocalAssistant.reply("https://sbi-kyc-update.xyz/login")
        assertEquals(AssistantTopic.ASSESSMENT, reply.topic)
        assertEquals(RiskLevel.CRITICAL, reply.assessment?.level)
        val upi = LocalAssistant.reply("someone@ybl")
        assertNotNull(upi.assessment)
    }

    @Test
    fun assistantAsksForDetailsInsteadOfGuessing() {
        val reply = LocalAssistant.reply("hello")
        assertEquals(AssistantTopic.CLARIFY, reply.topic)
        assertNull(reply.assessment)
    }
}
