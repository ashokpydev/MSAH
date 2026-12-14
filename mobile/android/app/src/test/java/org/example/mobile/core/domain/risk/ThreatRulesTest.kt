package org.example.mobile.core.domain.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreatRulesTest {
    @Test
    fun ordinaryMessageWithoutIndicatorsIsUnknown() {
        val result = ThreatRules.assessMessage("See you at dinner tonight")
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertNull(result.score)
        assertTrue(Advice.NOT_ENOUGH_EVIDENCE in result.advice)
    }

    @Test
    fun termsMatchWholeWordsOnly() {
        assertFalse(ThreatRules.containsTerm("happy shopping this weekend", "pin"))
        assertTrue(ThreatRules.containsTerm("enter your pin now", "pin"))
        assertTrue(ThreatRules.containsTerm("share your passwords", "password"))
        assertEquals(RiskLevel.UNKNOWN, ThreatRules.assessMessage("Happy shopping this weekend").level)
    }

    @Test
    fun teluguTermsStillMatchInsideWords() {
        assertTrue(ThreatRules.containsTerm("మీ బ్యాంక్‌ఖాతా", "బ్యాంక్"))
    }

    @Test
    fun urgentCredentialBankMessageIsCriticalAndFinancial() {
        val result = ThreatRules.assessMessage("URGENT: your bank account blocked, share OTP immediately")
        assertEquals(RiskLevel.CRITICAL, result.level)
        assertTrue(Finding.URGENCY in result.findings)
        assertTrue(Finding.CREDENTIAL_REQUEST in result.findings)
        assertTrue(result.isFinancial)
        assertTrue(Advice.REPORT_1930 in result.advice)
    }

    @Test
    fun secretsAreRedactedFromDisplayedText() {
        val result = ThreatRules.assessMessage("Your OTP: 482913 do not share")
        assertFalse(result.redactedInput.contains("482913"))
        assertTrue(Finding.SECRET_VALUE in result.findings)
    }

    @Test
    fun brandImpersonationUrlIsCriticalAndNeedsConfirmation() {
        val result = ThreatRules.assessUrl("https://sbi-kyc-update.xyz/login")
        assertEquals(RiskLevel.CRITICAL, result.level)
        assertTrue(Finding.URL_BRAND_IMPERSONATION in result.findings)
        assertTrue(Finding.URL_SUSPICIOUS_TLD in result.findings)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun officialBrandHostIsNotFlaggedAsImpersonation() {
        val result = ThreatRules.assessUrl("https://www.onlinesbi.sbi/")
        assertFalse(Finding.URL_BRAND_IMPERSONATION in result.findings)
    }

    @Test
    fun privateDestinationIsRejected() {
        val result = ThreatRules.assessUrl("http://192.168.1.1/admin")
        assertEquals(listOf(Finding.URL_PRIVATE_DESTINATION), result.findings)
        assertEquals(RiskLevel.CRITICAL, result.level)
        assertNull(result.openTarget)
    }

    @Test
    fun cleanUrlStaysUnknownWithoutReputation() {
        val result = ThreatRules.assessUrl("https://example.com")
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertTrue(Advice.UNKNOWN_REPUTATION_NOT_SAFE in result.advice)
        assertEquals("https://example.com", result.openTarget)
    }

    @Test
    fun upiQrIsDecodedAndNeverOpenedWithoutConfirmation() {
        val result = ThreatRules.assessQr("upi://pay?pa=merchant@okaxis&pn=Shop&am=100")
        assertEquals(ContentKind.QR_UPI, result.kind)
        assertEquals("merchant@okaxis", result.decoded["upi_id"])
        assertEquals("100", result.decoded["amount"])
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertTrue(result.requiresConfirmation)
        assertNotNull(result.openTarget)
        assertTrue(Advice.SCANNING_SENDS_MONEY in result.advice)
    }

    @Test
    fun refundCollectRequestIsCritical() {
        val result = ThreatRules.assessQr("upi://collect?pa=x@ybl&tn=refund%20otp")
        assertEquals(RiskLevel.CRITICAL, result.level)
        assertTrue(Finding.UPI_COLLECT_REQUEST in result.findings)
        assertTrue(Finding.UPI_REFUND_TRAP in result.findings)
    }

    @Test
    fun wifiQrNeverExposesPassword() {
        val result = ThreatRules.assessQr("WIFI:T:WPA;S:Cafe;P:hunter22;;")
        assertEquals("true", result.decoded["password_present"])
        assertFalse(result.decoded.values.any { it.contains("hunter22") })
        val open = ThreatRules.assessQr("WIFI:T:nopass;S:Cafe;;")
        assertTrue(Finding.WIFI_OPEN in open.findings)
        assertEquals(RiskLevel.MODERATE, open.level)
    }

    @Test
    fun otherSchemeQrIsFlagged() {
        val result = ThreatRules.assessQr("intent:#Intent;package=x;end")
        assertEquals(ContentKind.QR_OTHER, result.kind)
        assertTrue(Finding.QR_OPENS_OTHER_APP in result.findings)
    }

    @Test
    fun invalidUpiIdIsFlagged() {
        val result = ThreatRules.assessUpiInput("not a upi id")
        assertTrue(Finding.UPI_INVALID_ID in result.findings)
        assertEquals(RiskLevel.MODERATE, result.level)
    }
}
