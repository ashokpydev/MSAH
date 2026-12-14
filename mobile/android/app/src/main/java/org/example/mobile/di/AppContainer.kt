package org.example.mobile.di

import android.content.Context
import org.example.mobile.BuildConfig
import org.example.mobile.core.data.AndroidSecurityRepository
import org.example.mobile.core.data.AndroidSettingsRepository
import org.example.mobile.core.data.BackendAccountRepository
import org.example.mobile.core.data.BackendClient
import org.example.mobile.core.data.CallProtectionRepository
import org.example.mobile.core.data.IncidentRepository
import org.example.mobile.core.data.SecureSessionTokenStore
import org.example.mobile.core.domain.OfflineModeSetting
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.push.PushRegistrar
import org.example.mobile.push.PushModule

class AppContainer(context: Context) {
    val securityRepository = AndroidSecurityRepository(context)
    val settingsRepository = AndroidSettingsRepository(context)
    val callProtection = CallProtectionRepository(context)
    val incidents = IncidentRepository(context)

    /** Shared so Settings, Home and the account screen react to the same switch. */
    val offlineMode = OfflineModeSetting(settingsRepository, locked = BuildConfig.OFFLINE_ONLY)

    /** Accounts need a backend; builds without BACKEND_BASE_URL show sign-in as unavailable. */
    val account: AccountGateway = BackendAccountRepository(
        // The offline-only build never creates a network client.
        api = BuildConfig.BACKEND_BASE_URL
            .takeIf { it.isNotBlank() && !BuildConfig.OFFLINE_ONLY }
            ?.let(BackendClient::create),
        tokens = SecureSessionTokenStore(context),
        offlineMode = { offlineMode.enabled.value },
    )

    /** Self-hosted push alerts (UnifiedPush); a no-op in the offline-only version. */
    val push: PushRegistrar = PushModule.create(context, account, offlineMode.enabled)
}
