package org.example.mobile.core.data

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.os.Build
import android.provider.Settings
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.SecurityRepository
import org.example.mobile.core.domain.posture.AppFacts
import org.example.mobile.core.domain.posture.DeviceFacts
import org.example.mobile.core.domain.posture.InstallSource
import org.example.mobile.core.domain.posture.NetworkFacts
import org.example.mobile.core.domain.posture.SensitivePermission
import org.example.mobile.core.domain.posture.WifiSecurity
import java.io.File

/**
 * Reads only what Android exposes to an ordinary app. No root, no private APIs, no
 * broad package visibility: the app list is limited to launcher-visible apps declared
 * through a <queries> intent filter (SRS 5.7: broad package visibility is restricted).
 */
class AndroidSecurityRepository(context: Context) : SecurityRepository {
    private val appContext = context.applicationContext

    override fun readDeviceFacts(): DeviceFacts {
        val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return DeviceFacts(
            androidRelease = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH.takeIf(String::isNotBlank),
            screenLockEnabled = keyguard?.isDeviceSecure,
            rootIndicators = rootIndicators(),
            emulatorIndicators = emulatorIndicators(),
            developerOptionsEnabled = globalFlag(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            usbDebuggingEnabled = globalFlag(Settings.Global.ADB_ENABLED),
        )
    }

    override fun readNetworkFacts(): NetworkFacts {
        val connectivity =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkFacts(NetworkType.UNKNOWN, null, null, null)
        val active = connectivity.activeNetwork
        val capabilities = active?.let(connectivity::getNetworkCapabilities)
        @Suppress("DEPRECATION")
        val vpnActive = connectivity.allNetworks.any { network ->
            connectivity.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
        val type = when {
            active == null || capabilities == null -> NetworkType.OFFLINE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkType.VPN
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.MOBILE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            else -> NetworkType.OTHER
        }
        return NetworkFacts(
            type = type,
            wifiSecurity = if (type == NetworkType.WIFI) wifiSecurity(capabilities) else null,
            vpnActive = vpnActive,
            validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    override fun listApps(): List<AppFacts> {
        val pm = appContext.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val packages = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName }
            .filter { it != appContext.packageName }
            .distinct()
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS
        return packages.mapNotNull { name ->
            val info = try {
                pm.getPackageInfo(name, flags)
            } catch (_: Exception) {
                return@mapNotNull null
            }
            val application = info.applicationInfo ?: return@mapNotNull null
            val system = application.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                application.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0
            AppFacts(
                packageName = name,
                label = application.loadLabel(pm).toString().take(60),
                installSource = installSource(pm, name, system),
                permissions = sensitivePermissions(info),
                isSystem = system,
            )
        }.sortedBy { it.label.lowercase() }
    }

    private fun sensitivePermissions(info: PackageInfo): Set<SensitivePermission> {
        val result = mutableSetOf<SensitivePermission>()
        val requested = info.requestedPermissions.orEmpty()
        val requestedFlags = info.requestedPermissionsFlags
        requested.forEachIndexed { index, permission ->
            val sensitive = SensitivePermission.from(permission) ?: return@forEachIndexed
            val granted = requestedFlags?.getOrNull(index)
                ?.let { it and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 } ?: false
            // Special-access permissions are granted outside the runtime flag, so a
            // request is reported; runtime permissions are reported only when granted.
            val special = sensitive in setOf(
                SensitivePermission.OVERLAY,
                SensitivePermission.INSTALL_PACKAGES,
                SensitivePermission.ALL_FILES,
            )
            if (granted || special) result += sensitive
        }
        if (info.services.orEmpty().any { it.permission == SensitivePermission.ACCESSIBILITY.permission }) {
            result += SensitivePermission.ACCESSIBILITY
        }
        if (info.receivers.orEmpty().any { it.permission == SensitivePermission.DEVICE_ADMIN.permission }) {
            result += SensitivePermission.DEVICE_ADMIN
        }
        return result
    }

    private fun installSource(pm: PackageManager, name: String, system: Boolean): InstallSource {
        val installer = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(name).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(name)
            }
        } catch (_: Exception) {
            return InstallSource.UNKNOWN
        }
        return when {
            installer == "com.android.vending" -> InstallSource.PLAY_STORE
            installer == null && system -> InstallSource.PREINSTALLED
            installer == null -> InstallSource.UNKNOWN
            installer.contains("packageinstaller") -> InstallSource.SIDELOADED
            else -> InstallSource.OTHER_STORE
        }
    }

    private fun wifiSecurity(capabilities: NetworkCapabilities?): WifiSecurity {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return WifiSecurity.UNKNOWN
        val info = capabilities?.transportInfo as? WifiInfo ?: return WifiSecurity.UNKNOWN
        return when (info.currentSecurityType) {
            WifiInfo.SECURITY_TYPE_OPEN -> WifiSecurity.OPEN
            WifiInfo.SECURITY_TYPE_WEP -> WifiSecurity.WEP
            WifiInfo.SECURITY_TYPE_UNKNOWN -> WifiSecurity.UNKNOWN
            // PSK, SAE, EAP, OWE (encrypted "enhanced open") and newer types.
            else -> WifiSecurity.WPA2_OR_BETTER
        }
    }

    private fun globalFlag(name: String): Boolean? = try {
        Settings.Global.getInt(appContext.contentResolver, name, 0) == 1
    } catch (_: Exception) {
        null
    }

    /** Indicators only (SRS 5.8): not proof of compromise and never a reason to block. */
    private fun rootIndicators(): Boolean {
        val testKeys = Build.TAGS?.contains("test-keys") == true
        val suPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sd/xbin/su",
            "/data/local/xbin/su", "/data/local/bin/su", "/su/bin/su",
        )
        val suPresent = suPaths.any { path ->
            try {
                File(path).exists()
            } catch (_: SecurityException) {
                false
            }
        }
        return testKeys || suPresent
    }

    private fun emulatorIndicators(): Boolean =
        Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.contains("emulator") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu") ||
            Build.PRODUCT.contains("sdk") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for")
}
