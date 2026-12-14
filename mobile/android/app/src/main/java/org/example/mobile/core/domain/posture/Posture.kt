package org.example.mobile.core.domain.posture

import org.example.mobile.core.domain.risk.RiskEngine
import org.example.mobile.core.domain.risk.RiskFactors
import org.example.mobile.core.domain.risk.RiskLevel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Result of one check. UNKNOWN means the check could not be performed. */
enum class CheckState { PASS, ATTENTION, UNKNOWN }

enum class DeviceCheck(val points: Int) {
    OS_VERSION(30),
    PATCH_LEVEL(25),
    PATCH_VERY_OLD(40),
    SCREEN_LOCK(35),
    ROOT_INDICATORS(40),
    EMULATOR_INDICATORS(10),
    DEVELOPER_OPTIONS(10),
    USB_DEBUGGING(20),
}

data class DeviceFacts(
    val androidRelease: String,
    val apiLevel: Int,
    val securityPatch: String?,
    val screenLockEnabled: Boolean?,
    /** Indicators are not proof of compromise (SRS 5.8). Null = not checked. */
    val rootIndicators: Boolean?,
    val emulatorIndicators: Boolean?,
    val developerOptionsEnabled: Boolean?,
    val usbDebuggingEnabled: Boolean?,
)

data class CheckResult(val check: DeviceCheck, val state: CheckState)

data class PostureAssessment(
    val level: RiskLevel,
    val riskScore: Int?,
    /** DEV-009: 100 minus risk score; null when there is not enough evidence. */
    val securityScore: Int?,
    val checks: List<CheckResult>,
)

object DevicePosture {
    const val MIN_SUPPORTED_SDK = 29

    fun assess(facts: DeviceFacts, today: LocalDate = LocalDate.now()): PostureAssessment {
        val checks = mutableListOf<CheckResult>()
        val points = mutableListOf<Int>()

        fun record(check: DeviceCheck, failing: Boolean?) {
            val state = when (failing) {
                null -> CheckState.UNKNOWN
                true -> CheckState.ATTENTION
                false -> CheckState.PASS
            }
            checks += CheckResult(check, state)
            if (failing == true) points += check.points
        }

        record(DeviceCheck.OS_VERSION, facts.apiLevel < MIN_SUPPORTED_SDK)

        val patch = parsePatch(facts.securityPatch)
        if (patch == null) {
            record(DeviceCheck.PATCH_LEVEL, null)
        } else {
            val age = ChronoUnit.DAYS.between(patch, today)
            when {
                age > 365 -> record(DeviceCheck.PATCH_VERY_OLD, true)
                else -> record(DeviceCheck.PATCH_LEVEL, age > 180)
            }
        }
        record(DeviceCheck.SCREEN_LOCK, facts.screenLockEnabled?.not())
        record(DeviceCheck.ROOT_INDICATORS, facts.rootIndicators)
        record(DeviceCheck.EMULATOR_INDICATORS, facts.emulatorIndicators)
        record(DeviceCheck.DEVELOPER_OPTIONS, facts.developerOptionsEnabled)
        record(DeviceCheck.USB_DEBUGGING, facts.usbDebuggingEnabled)

        val pattern = RiskEngine.patternScore(points)
        // "Low" only when every check positively passed; any unknown keeps it unknown.
        val allPassed = checks.all { it.state == CheckState.PASS }
        val context = pattern ?: if (allPassed) 0 else null
        val risk = RiskEngine.score(RiskFactors(context = context))
        return PostureAssessment(
            level = risk.level,
            riskScore = risk.score,
            securityScore = risk.score?.let { 100 - it },
            checks = checks,
        )
    }

    fun parsePatch(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        val match = Regex("""(\d{4})-(\d{2})(?:-(\d{2}))?""").matchEntire(value.trim()) ?: return null
        return try {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].ifEmpty { "1" }.toInt(),
            )
        } catch (_: Exception) {
            null
        }
    }
}

// --- Applications (SRS 5.7) ----------------------------------------------------------------

enum class SensitivePermission(val permission: String, val high: Boolean) {
    ACCESSIBILITY("android.permission.BIND_ACCESSIBILITY_SERVICE", true),
    DEVICE_ADMIN("android.permission.BIND_DEVICE_ADMIN", true),
    OVERLAY("android.permission.SYSTEM_ALERT_WINDOW", true),
    READ_SMS("android.permission.READ_SMS", true),
    RECEIVE_SMS("android.permission.RECEIVE_SMS", true),
    CALL_LOG("android.permission.READ_CALL_LOG", true),
    INSTALL_PACKAGES("android.permission.REQUEST_INSTALL_PACKAGES", true),
    CONTACTS("android.permission.READ_CONTACTS", false),
    LOCATION("android.permission.ACCESS_FINE_LOCATION", false),
    MICROPHONE("android.permission.RECORD_AUDIO", false),
    CAMERA("android.permission.CAMERA", false),
    ALL_FILES("android.permission.MANAGE_EXTERNAL_STORAGE", false),
    ;

    companion object {
        fun from(permission: String): SensitivePermission? = entries.firstOrNull { it.permission == permission }
    }
}

enum class InstallSource { PLAY_STORE, PREINSTALLED, OTHER_STORE, SIDELOADED, UNKNOWN }

data class AppFacts(
    val packageName: String,
    val label: String,
    val installSource: InstallSource,
    /** Granted or requested sensitive permissions only. */
    val permissions: Set<SensitivePermission>,
    val isSystem: Boolean,
)

data class AppAssessment(
    val app: AppFacts,
    val level: RiskLevel,
    val score: Int?,
    val accessibilityWithOverlay: Boolean,
)

object AppPrivacy {
    private val trustedSources = setOf(InstallSource.PLAY_STORE, InstallSource.PREINSTALLED)

    fun assess(app: AppFacts): AppAssessment {
        val high = app.permissions.count { it.high }
        val sensitive = app.permissions.size - high
        var permissionPoints = 20 * high + 8 * sensitive
        val combo = SensitivePermission.ACCESSIBILITY in app.permissions &&
            SensitivePermission.OVERLAY in app.permissions
        if (combo) permissionPoints += 20
        val points = mutableListOf<Int>()
        // Permissions alone never establish maliciousness (SRS 5.7), so they are capped.
        if (permissionPoints > 0) points += minOf(permissionPoints, 45)
        if (app.installSource !in trustedSources) points += 25
        val pattern = RiskEngine.patternScore(points)?.let { minOf(it, 74) }
        val risk = RiskEngine.score(RiskFactors(context = pattern))
        return AppAssessment(app, risk.level, risk.score, combo)
    }
}

// --- Network (SRS 5.9) --------------------------------------------------------------------

enum class WifiSecurity { OPEN, WEP, WPA, WPA2_OR_BETTER, UNKNOWN }

data class NetworkFacts(
    val type: org.example.mobile.core.domain.NetworkType,
    val wifiSecurity: WifiSecurity?,
    val vpnActive: Boolean?,
    val validated: Boolean?,
)

enum class NetworkFinding(val points: Int) { OPEN_WIFI(45), WEP_WIFI(40), OLD_WPA(20), NOT_VALIDATED(15) }

data class NetworkAssessment(val level: RiskLevel, val score: Int?, val findings: List<NetworkFinding>)

object NetworkPosture {
    fun assess(facts: NetworkFacts): NetworkAssessment {
        val findings = mutableListOf<NetworkFinding>()
        if (facts.type == org.example.mobile.core.domain.NetworkType.WIFI) {
            when (facts.wifiSecurity) {
                WifiSecurity.OPEN -> findings += NetworkFinding.OPEN_WIFI
                WifiSecurity.WEP -> findings += NetworkFinding.WEP_WIFI
                WifiSecurity.WPA -> findings += NetworkFinding.OLD_WPA
                else -> Unit
            }
        }
        if (facts.validated == false) findings += NetworkFinding.NOT_VALIDATED
        val secureWifi = facts.type == org.example.mobile.core.domain.NetworkType.WIFI &&
            facts.wifiSecurity == WifiSecurity.WPA2_OR_BETTER && facts.validated == true
        val pattern = RiskEngine.patternScore(findings.map { it.points }) ?: if (secureWifi) 0 else null
        val risk = RiskEngine.score(RiskFactors(context = pattern))
        return NetworkAssessment(risk.level, risk.score, findings)
    }
}
