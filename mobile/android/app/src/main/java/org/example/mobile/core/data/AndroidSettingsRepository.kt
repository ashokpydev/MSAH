package org.example.mobile.core.data

import android.content.Context
import androidx.core.content.edit
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.SettingsRepository
import org.example.mobile.core.domain.ThemePreference

class AndroidSettingsRepository(context: Context) : SettingsRepository {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    override fun loadThemePreference(): ThemePreference =
        preferences.getString(KEY_THEME, null)
            ?.let { stored -> ThemePreference.entries.firstOrNull { it.name == stored } }
            ?: ThemePreference.SYSTEM

    override fun loadLanguagePreference(): LanguagePreference =
        preferences.getString(KEY_LANGUAGE, null)
            ?.let { stored -> LanguagePreference.entries.firstOrNull { it.name == stored } }
            ?: LanguagePreference.SYSTEM

    override fun isOnboardingComplete(): Boolean =
        preferences.getBoolean(KEY_ONBOARDING_COMPLETE, false)

    override fun saveThemePreference(value: ThemePreference) {
        preferences.edit().putString(KEY_THEME, value.name).apply()
    }

    override fun saveLanguagePreference(value: LanguagePreference) {
        preferences.edit().putString(KEY_LANGUAGE, value.name).apply()
    }

    override fun markOnboardingComplete() {
        preferences.edit().putBoolean(KEY_ONBOARDING_COMPLETE, true).apply()
    }

    override fun isOfflineMode(): Boolean =
        preferences.getBoolean(KEY_OFFLINE_MODE, false)

    override fun saveOfflineMode(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_OFFLINE_MODE, enabled) }
    }

    companion object {
        const val PREFERENCES_NAME = "mobile_ui_preferences"
        const val KEY_THEME = "theme"
        const val KEY_LANGUAGE = "language"
        const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        const val KEY_OFFLINE_MODE = "offline_mode"
    }
}
