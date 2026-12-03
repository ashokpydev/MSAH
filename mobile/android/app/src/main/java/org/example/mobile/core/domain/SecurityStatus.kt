package org.example.mobile.core.domain

data class DeviceSecuritySnapshot(
    val androidRelease: String,
    val apiLevel: Int,
    val securityPatch: String?,
    val screenLockEnabled: Boolean?,
)

enum class NetworkType {
    WIFI,
    MOBILE,
    ETHERNET,
    VPN,
    OTHER,
    OFFLINE,
    UNKNOWN,
}

data class NetworkSecuritySnapshot(
    val networkType: NetworkType,
    val vpnActive: Boolean?,
)
