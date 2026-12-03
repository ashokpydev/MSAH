package org.example.mobile.core.data

import android.app.KeyguardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.example.mobile.core.domain.DeviceSecuritySnapshot
import org.example.mobile.core.domain.LocalPreviewAnalyzer
import org.example.mobile.core.domain.ManualPreview
import org.example.mobile.core.domain.NetworkSecuritySnapshot
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.SecurityRepository

class AndroidSecurityRepository(context: Context) : SecurityRepository {
    private val appContext = context.applicationContext

    override fun analyzeMessage(text: String): ManualPreview =
        LocalPreviewAnalyzer.analyzeMessage(text)

    override fun analyzeUrl(url: String): ManualPreview =
        LocalPreviewAnalyzer.analyzeUrl(url)

    override fun readDeviceStatus(): DeviceSecuritySnapshot {
        val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val patchLevel = Build.VERSION.SECURITY_PATCH

        return DeviceSecuritySnapshot(
            androidRelease = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = patchLevel.takeIf(String::isNotBlank),
            screenLockEnabled = keyguard?.isDeviceSecure,
        )
    }

    override fun readNetworkStatus(): NetworkSecuritySnapshot {
        val connectivity =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkSecuritySnapshot(NetworkType.UNKNOWN, null)
        val activeNetwork = connectivity.activeNetwork
        val capabilities = activeNetwork?.let(connectivity::getNetworkCapabilities)
        val vpnActive = connectivity.allNetworks.any { network ->
            connectivity.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }

        val type = when {
            activeNetwork == null || capabilities == null -> NetworkType.OFFLINE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkType.VPN
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.MOBILE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            else -> NetworkType.OTHER
        }

        return NetworkSecuritySnapshot(type, vpnActive)
    }
}
