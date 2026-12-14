package org.example.mobile.push

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.push.PushRegistrar
import org.example.mobile.core.domain.push.PushStatus
import org.unifiedpush.android.connector.UnifiedPush

object PushModule {
    fun create(context: Context, account: AccountGateway, offlineMode: StateFlow<Boolean>): PushRegistrar =
        UnifiedPushRegistrar(context.applicationContext, account, offlineMode)
}

/**
 * Registers with the user's UnifiedPush distributor and tells the backend the endpoint.
 * Only the endpoint URL and the on/off choice are stored, in app-private preferences.
 */
class UnifiedPushRegistrar(
    private val context: Context,
    private val account: AccountGateway,
    private val offlineMode: StateFlow<Boolean>,
) : PushRegistrar {
    private val prefs = context.getSharedPreferences("push_alerts", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(
        if (wanted && prefs.getString(KEY_ENDPOINT, null) != null) PushStatus.ON else PushStatus.OFF,
    )

    override val available = true
    override val status: StateFlow<PushStatus> = _status.asStateFlow()

    /** True while the user has alerts switched on and is signed in. */
    val wanted: Boolean get() = prefs.getBoolean(KEY_ENABLED, false)

    override fun readyToEnable(): Boolean {
        val blocked = when {
            offlineMode.value -> PushStatus.PAUSED_OFFLINE
            !account.hasSession() -> PushStatus.SIGN_IN_REQUIRED
            else -> null
        }
        if (blocked != null) _status.value = blocked
        return blocked == null
    }

    override fun enable(activity: Activity) {
        if (!readyToEnable()) return
        _status.value = PushStatus.CONNECTING
        UnifiedPush.tryUseCurrentOrDefaultDistributor(activity) { found ->
            if (found) {
                prefs.edit { putBoolean(KEY_ENABLED, true) }
                UnifiedPush.register(context)
            } else {
                _status.value = PushStatus.NO_DISTRIBUTOR
            }
        }
    }

    override fun disable() {
        val endpoint = prefs.getString(KEY_ENDPOINT, null)
        prefs.edit { clear() }
        _status.value = PushStatus.OFF
        UnifiedPush.unregister(context)
        if (endpoint != null && !offlineMode.value) {
            scope.launch { account.unregisterPushEndpoint(endpoint) }
        }
    }

    internal fun onNewEndpoint(url: String) {
        if (!wanted) return
        scope.launch {
            when (account.registerPushEndpoint(url)) {
                is AccountResult.Success -> {
                    prefs.edit { putString(KEY_ENDPOINT, url) }
                    _status.value = PushStatus.ON
                }
                is AccountResult.Failure -> _status.value = PushStatus.FAILED
            }
        }
    }

    internal fun onRegistrationFailed() {
        _status.value = PushStatus.FAILED
    }

    internal fun onUnregistered() {
        prefs.edit { clear() }
        _status.value = PushStatus.OFF
    }

    /** Pings only count while alerts are on and the account is still signed in. */
    internal fun shouldNotify(): Boolean = wanted && account.hasSession() && !offlineMode.value

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_ENDPOINT = "endpoint"
    }
}
