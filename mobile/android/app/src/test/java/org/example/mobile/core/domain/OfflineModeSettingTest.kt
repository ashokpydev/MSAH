package org.example.mobile.core.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineModeSettingTest {
    @Test
    fun choiceIsSavedAndRestored() {
        val repository = MemorySettings()
        OfflineModeSetting(repository).set(true)
        assertTrue(repository.offline)
        assertTrue(OfflineModeSetting(repository).enabled.value)
    }

    @Test
    fun offlineOnlyBuildIsAlwaysOfflineAndCannotBeTurnedOff() {
        val repository = MemorySettings()
        val setting = OfflineModeSetting(repository, locked = true)
        assertTrue(setting.enabled.value)
        setting.set(false)
        assertTrue(setting.enabled.value)
        assertFalse(repository.offline)
    }

    private class MemorySettings : SettingsRepository {
        var offline = false
        override fun loadThemePreference() = ThemePreference.SYSTEM
        override fun loadLanguagePreference() = LanguagePreference.SYSTEM
        override fun isOnboardingComplete() = true
        override fun saveThemePreference(value: ThemePreference) = Unit
        override fun saveLanguagePreference(value: LanguagePreference) = Unit
        override fun markOnboardingComplete() = Unit
        override fun isOfflineMode() = offline
        override fun saveOfflineMode(enabled: Boolean) { offline = enabled }
    }
}
