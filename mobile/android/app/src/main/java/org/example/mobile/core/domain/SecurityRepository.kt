package org.example.mobile.core.domain

import org.example.mobile.core.domain.posture.AppFacts
import org.example.mobile.core.domain.posture.DeviceFacts
import org.example.mobile.core.domain.posture.NetworkFacts

/** Read-only device facts. Content analysis lives in the pure-Kotlin ThreatRules. */
interface SecurityRepository {
    fun readDeviceFacts(): DeviceFacts

    fun readNetworkFacts(): NetworkFacts

    fun listApps(): List<AppFacts>
}
