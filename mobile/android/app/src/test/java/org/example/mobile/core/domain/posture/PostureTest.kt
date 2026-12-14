package org.example.mobile.core.domain.posture

import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.risk.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PostureTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val healthy = DeviceFacts(
        androidRelease = "16",
        apiLevel = 36,
        securityPatch = "2026-11-01",
        screenLockEnabled = true,
        rootIndicators = false,
        emulatorIndicators = false,
        developerOptionsEnabled = false,
        usbDebuggingEnabled = false,
    )

    @Test
    fun allChecksPassingIsLowWithFullScore() {
        val result = DevicePosture.assess(healthy, today)
        assertEquals(RiskLevel.LOW, result.level)
        assertEquals(100, result.securityScore)
        assertTrue(result.checks.all { it.state == CheckState.PASS })
    }

    @Test
    fun anyUnknownCheckKeepsDeviceUnknown() {
        val result = DevicePosture.assess(healthy.copy(screenLockEnabled = null), today)
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertNull(result.securityScore)
    }

    @Test
    fun missingScreenLockLowersScore() {
        val result = DevicePosture.assess(healthy.copy(screenLockEnabled = false), today)
        assertEquals(RiskLevel.MODERATE, result.level)
        assertEquals(65, result.securityScore)
    }

    @Test
    fun patchOlderThanAYearIsVeryOld() {
        val result = DevicePosture.assess(healthy.copy(securityPatch = "2025-01-01"), today)
        assertTrue(result.checks.any { it.check == DeviceCheck.PATCH_VERY_OLD && it.state == CheckState.ATTENTION })
    }

    @Test
    fun unparseablePatchIsUnknown() {
        assertNull(DevicePosture.parsePatch("garbage"))
        assertEquals(LocalDate.of(2026, 5, 1), DevicePosture.parsePatch("2026-05"))
    }

    @Test
    fun accessibilityOverlayFromUnknownSourceIsHighButCapped() {
        val app = AppFacts(
            packageName = "com.example.x",
            label = "X",
            installSource = InstallSource.SIDELOADED,
            permissions = setOf(SensitivePermission.ACCESSIBILITY, SensitivePermission.OVERLAY),
            isSystem = false,
        )
        val result = AppPrivacy.assess(app)
        assertEquals(RiskLevel.HIGH, result.level)
        assertEquals(70, result.score)
        assertTrue(result.accessibilityWithOverlay)
    }

    @Test
    fun permissionsAloneNeverReachCritical() {
        val app = AppFacts(
            "com.example.y",
            "Y",
            InstallSource.SIDELOADED,
            SensitivePermission.entries.toSet(),
            isSystem = false,
        )
        assertTrue(AppPrivacy.assess(app).score!! < 75)
    }

    @Test
    fun appWithoutSensitivePermissionsIsUnknown() {
        val app = AppFacts("com.example.z", "Z", InstallSource.PLAY_STORE, emptySet(), isSystem = false)
        val result = AppPrivacy.assess(app)
        assertEquals(RiskLevel.UNKNOWN, result.level)
        assertFalse(result.accessibilityWithOverlay)
    }

    @Test
    fun openWifiIsModerate() {
        val result = NetworkPosture.assess(NetworkFacts(NetworkType.WIFI, WifiSecurity.OPEN, false, true))
        assertEquals(RiskLevel.MODERATE, result.level)
        assertEquals(listOf(NetworkFinding.OPEN_WIFI), result.findings)
    }

    @Test
    fun verifiedWpa2WifiIsLow() {
        val result = NetworkPosture.assess(NetworkFacts(NetworkType.WIFI, WifiSecurity.WPA2_OR_BETTER, false, true))
        assertEquals(RiskLevel.LOW, result.level)
    }

    @Test
    fun mobileDataWithoutEvidenceIsUnknown() {
        val result = NetworkPosture.assess(NetworkFacts(NetworkType.MOBILE, null, null, null))
        assertEquals(RiskLevel.UNKNOWN, result.level)
    }
}
