package org.example.mobile.core.domain.push

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Security alerts pushed through a self-hosted UnifiedPush distributor (for example the
 * ntfy app) instead of Firebase Cloud Messaging.
 *
 * A push never carries alert content: it is a wake-up ping naming only the alert type.
 * The phone shows a generic notification and the details stay behind sign-in.
 */
enum class PushStatus {
    OFF,
    CONNECTING,
    ON,
    /** No UnifiedPush distributor app (such as ntfy) is installed. */
    NO_DISTRIBUTOR,
    SIGN_IN_REQUIRED,
    PAUSED_OFFLINE,
    FAILED,
}

interface PushRegistrar {
    /** False in builds without push support (the offline-only version). */
    val available: Boolean
    val status: StateFlow<PushStatus>

    /**
     * Checks what does not need the notification permission (offline mode, sign-in).
     * Returns false and updates [status] when alerts cannot be turned on yet, so the
     * caller does not ask for a permission the user cannot use.
     */
    fun readyToEnable(): Boolean
    fun enable(activity: Activity)
    fun disable()
}

class DisabledPushRegistrar : PushRegistrar {
    override val available = false
    private val _status = MutableStateFlow(PushStatus.OFF)
    override val status: StateFlow<PushStatus> = _status.asStateFlow()
    override fun readyToEnable() = false
    override fun enable(activity: Activity) = Unit
    override fun disable() = Unit
}

/** Intent extra set on the alert notification so the app opens the alerts inbox. */
object PushIntents {
    const val EXTRA_OPEN_ALERTS = "org.example.mobile.extra.OPEN_ALERTS"
}

/** Alert types a wake-up ping can name. Anything else is treated as a generic alert. */
enum class PushAlertType { INCIDENT, INVESTIGATION, SECURITY_ALERT, ACCOUNT }

object PushPayload {
    const val MAX_BYTES = 256
    private val TYPE = Regex("\"type\"\\s*:\\s*\"([a-z_]{1,32})\"")

    /** Reads only the type from `{"v":1,"type":"incident"}`; never trusts other fields. */
    fun alertType(content: ByteArray): PushAlertType {
        if (content.isEmpty() || content.size > MAX_BYTES) return PushAlertType.SECURITY_ALERT
        val text = content.toString(Charsets.UTF_8)
        return when (TYPE.find(text)?.groupValues?.get(1)) {
            "incident" -> PushAlertType.INCIDENT
            "investigation" -> PushAlertType.INVESTIGATION
            "account" -> PushAlertType.ACCOUNT
            else -> PushAlertType.SECURITY_ALERT
        }
    }
}
