package org.example.mobile.core.domain

interface SettingsRepository {
    fun loadThemePreference(): ThemePreference

    fun loadLanguagePreference(): LanguagePreference

    fun isOnboardingComplete(): Boolean

    fun saveThemePreference(value: ThemePreference)

    fun saveLanguagePreference(value: LanguagePreference)

    fun markOnboardingComplete()
}
