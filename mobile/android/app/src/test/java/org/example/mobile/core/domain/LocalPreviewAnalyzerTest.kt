package org.example.mobile.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPreviewAnalyzerTest {
    @Test
    fun credentialAndUrgencyTermsAskUserToReviewWithoutClaimingVerification() {
        val result = LocalPreviewAnalyzer.analyzeMessage(
            "URGENT: your account will be blocked; verify your OTP",
        )

        assertEquals(ManualPreviewStatus.NEEDS_REVIEW, result.status)
        assertEquals(2, result.indicators.size)
        assertEquals(ManualPreviewCopy.LOCAL_KEYWORD_SUMMARY, result.summary)
        assertTrue(result.indicators.contains(ManualPreviewCopy.CREDENTIAL_WORDING))
    }

    @Test
    fun noKeywordMatchDoesNotClaimThatMessageIsSafe() {
        val result = LocalPreviewAnalyzer.analyzeMessage("A plain delivery update")

        assertEquals(ManualPreviewStatus.NO_OBVIOUS_INDICATORS, result.status)
        assertEquals(ManualPreviewCopy.NO_MATCH_IS_NOT_SAFE, result.summary)
    }

    @Test
    fun validUrlFormatLeavesReputationUnknownAndDoesNotFetchIt() {
        val result = LocalPreviewAnalyzer.analyzeUrl("https://example.com/path")

        assertEquals(ManualPreviewStatus.REPUTATION_UNKNOWN, result.status)
        assertEquals(ManualPreviewCopy.URL_REPUTATION_UNKNOWN, result.summary)
    }

    @Test
    fun rejectsNonHttpAndCredentialedUrls() {
        assertEquals(
            ManualPreviewStatus.INVALID_INPUT,
            LocalPreviewAnalyzer.analyzeUrl("javascript:alert(1)").status,
        )
        assertEquals(
            ManualPreviewStatus.INVALID_INPUT,
            LocalPreviewAnalyzer.analyzeUrl("https://user:pass@example.com").status,
        )
    }

    @Test
    fun enforcesSupportedInputLengths() {
        assertEquals(
            ManualPreviewStatus.INVALID_INPUT,
            LocalPreviewAnalyzer.analyzeMessage("x".repeat(LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH + 1)).status,
        )
        assertEquals(
            ManualPreviewStatus.INVALID_INPUT,
            LocalPreviewAnalyzer.analyzeUrl("https://example.com/" + "x".repeat(LocalPreviewAnalyzer.MAX_URL_LENGTH)).status,
        )
    }
}
