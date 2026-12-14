package org.example.mobile.core.domain.posture

import org.junit.Assert.assertEquals
import org.junit.Test

class OtpPrivacyRulesTest {
    @Test
    fun lockScreenContentMapsPlatformValues() {
        assertEquals(LockScreenContent.HIDDEN, OtpPrivacyRules.lockScreenContent(1, 0))
        assertEquals(LockScreenContent.SHOWN, OtpPrivacyRules.lockScreenContent(1, 1))
        assertEquals(LockScreenContent.NOTIFICATIONS_OFF, OtpPrivacyRules.lockScreenContent(0, 1))
        assertEquals(LockScreenContent.NOTIFICATIONS_OFF, OtpPrivacyRules.lockScreenContent(0, null))
    }

    @Test
    fun missingSettingsAreUnknownNotAssumed() {
        assertEquals(LockScreenContent.UNKNOWN, OtpPrivacyRules.lockScreenContent(null, 0))
        assertEquals(LockScreenContent.UNKNOWN, OtpPrivacyRules.lockScreenContent(1, null))
    }

    @Test
    fun protectedOnlyWithScreenLockAndHiddenContent() {
        assertEquals(OtpPrivacyLevel.PROTECTED, level(true, LockScreenContent.HIDDEN))
        assertEquals(OtpPrivacyLevel.PROTECTED, level(true, LockScreenContent.NOTIFICATIONS_OFF))
    }

    @Test
    fun visibleCodesOrNoScreenLockNeedAttention() {
        assertEquals(OtpPrivacyLevel.NEEDS_ATTENTION, level(true, LockScreenContent.SHOWN))
        assertEquals(OtpPrivacyLevel.NEEDS_ATTENTION, level(false, LockScreenContent.HIDDEN))
        assertEquals(OtpPrivacyLevel.NEEDS_ATTENTION, level(null, LockScreenContent.SHOWN))
    }

    @Test
    fun incompleteEvidenceIsUnknown() {
        assertEquals(OtpPrivacyLevel.UNKNOWN, level(true, LockScreenContent.UNKNOWN))
        assertEquals(OtpPrivacyLevel.UNKNOWN, level(null, LockScreenContent.HIDDEN))
    }

    private fun level(lock: Boolean?, content: LockScreenContent) =
        OtpPrivacyRules.level(OtpPrivacyFacts(lock, content))
}
