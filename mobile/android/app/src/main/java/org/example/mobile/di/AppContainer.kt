package org.example.mobile.di

import android.content.Context
import org.example.mobile.core.data.AndroidSecurityRepository
import org.example.mobile.core.data.AndroidSettingsRepository

class AppContainer(context: Context) {
    val securityRepository = AndroidSecurityRepository(context)
    val settingsRepository = AndroidSettingsRepository(context)
}
