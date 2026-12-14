package org.example.mobile.core.domain.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RiskEngineTest {
    @Test
    fun srsWorkedExampleRoundsHalfUpTo66() {
        val result = RiskEngine.score(RiskFactors(reputation = 80, fraudPattern = 65, behaviour = 50, context = 40))
        assertEquals(66, result.score)
        assertEquals(RiskLevel.HIGH, result.level)
        assertEquals(1.0f, result.coverage!!, 0.001f)
    }

    @Test
    fun noEvidenceIsUnknownNotLow() {
        val result = RiskEngine.score(RiskFactors())
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertNull(result.score)
        assertNull(result.coverage)
    }

    @Test
    fun missingReputationRenormalisesInsteadOfDiluting() {
        val result = RiskEngine.score(RiskFactors(fraudPattern = 60))
        assertEquals(60, result.score)
        assertEquals(RiskLevel.HIGH, result.level)
        assertEquals(0.3f, result.coverage!!, 0.001f)
    }

    @Test
    fun thresholdBoundaries() {
        assertEquals(RiskLevel.LOW, RiskEngine.classify(24))
        assertEquals(RiskLevel.MODERATE, RiskEngine.classify(25))
        assertEquals(RiskLevel.MODERATE, RiskEngine.classify(49))
        assertEquals(RiskLevel.HIGH, RiskEngine.classify(50))
        assertEquals(RiskLevel.HIGH, RiskEngine.classify(74))
        assertEquals(RiskLevel.CRITICAL, RiskEngine.classify(75))
    }

    @Test
    fun patternScoreIsNullWithoutFindingsAndCapped() {
        assertNull(RiskEngine.patternScore(emptyList()))
        assertEquals(100, RiskEngine.patternScore(listOf(60, 60)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun classifyRejectsOutOfRange() {
        RiskEngine.classify(101)
    }
}
