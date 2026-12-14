package org.example.mobile.core.domain

interface SettingsRepository {
    fun loadThemePreference(): ThemePreference

    fun loadLanguagePreference(): LanguagePreference

    fun isOnboardingComplete(): Boolean

    fun saveThemePreference(value: ThemePreference)

    fun saveLanguagePreference(value: LanguagePreference)

    fun markOnboardingComplete()

    /** True when the user chose to keep the app off the network (no server, no online storage). */
    fun isOfflineMode(): Boolean

    fun saveOfflineMode(enabled: Boolean)
}
