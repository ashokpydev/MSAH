package org.example.mobile.push

import org.example.mobile.SecurityApplication
import org.example.mobile.core.domain.push.PushPayload
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/**
 * Receives UnifiedPush events from the distributor app. Messages are content-free pings;
 * only the alert type is read, and a generic notification is shown.
 */
class AppPushService : PushService() {
    private val registrar: UnifiedPushRegistrar?
        get() = (application as? SecurityApplication)?.container?.push as? UnifiedPushRegistrar

    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        registrar?.onNewEndpoint(endpoint.url)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        val current = registrar ?: return
        if (!current.shouldNotify()) return
        PushNotifier.show(this, PushPayload.alertType(message.content))
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        registrar?.onRegistrationFailed()
    }

    override fun onUnregistered(instance: String) {
        registrar?.onUnregistered()
    }
}
