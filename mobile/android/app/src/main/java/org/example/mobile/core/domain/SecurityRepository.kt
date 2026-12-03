package org.example.mobile.core.domain

interface SecurityRepository {
    fun analyzeMessage(text: String): ManualPreview

    fun analyzeUrl(url: String): ManualPreview

    fun readDeviceStatus(): DeviceSecuritySnapshot

    fun readNetworkStatus(): NetworkSecuritySnapshot
}
