package org.example.mobile.push

import android.content.Context
import kotlinx.coroutines.flow.StateFlow
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.push.DisabledPushRegistrar
import org.example.mobile.core.domain.push.PushRegistrar

/** The offline-only version has no network access, so it has no push support at all. */
object PushModule {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context, account: AccountGateway, offlineMode: StateFlow<Boolean>): PushRegistrar =
        DisabledPushRegistrar()
}
