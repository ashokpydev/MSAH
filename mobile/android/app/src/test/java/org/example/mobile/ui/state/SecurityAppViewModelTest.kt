package org.example.mobile.ui.state

import org.example.mobile.core.domain.DeviceSecuritySnapshot
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.LocalPreviewAnalyzer
import org.example.mobile.core.domain.ManualPreview
import org.example.mobile.core.domain.NetworkSecuritySnapshot
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.SecurityRepository
import org.example.mobile.core.domain.SettingsRepository
import org.example.mobile.core.domain.ThemePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAppViewModelTest {
    @Test
    fun sharedUrlIsBoundedAndRoutesToUnknownReputationPreview() {
        val viewModel = createViewModel()

        viewModel.acceptSharedText("https://example.com")
        val beforeAnalysis = viewModel.uiState.value.manualCheck
        assertEquals(ManualCheckMode.URL, beforeAnalysis.mode)
        assertEquals("https://example.com", beforeAnalysis.currentInput)

        viewModel.analyzeManualInput()

        assertTrue(viewModel.uiState.value.manualCheck.resultIsUnknown)
    }

    @Test
    fun longSharedMessageIsTrimmedAndExplicitlyMarked() {
        val viewModel = createViewModel()
        val text = "x".repeat(LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH + 10)

        viewModel.acceptSharedText(text)

        val state = viewModel.uiState.value.manualCheck
        assertEquals(LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH, state.message.length)
        assertTrue(state.inputWasTrimmed)
    }

    @Test
    fun analysisOnlyRunsWhenInputExistsAndClearRemovesResult() {
        val viewModel = createViewModel()

        viewModel.analyzeManualInput()
        assertFalse(viewModel.uiState.value.manualCheck.canAnalyze)

        viewModel.updateMessage("urgent verify your OTP")
        viewModel.analyzeManualInput()
        assertTrue(viewModel.uiState.value.manualCheck.result != null)

        viewModel.clearManualInput()
        assertEquals("", viewModel.uiState.value.manualCheck.currentInput)
        assertEquals(null, viewModel.uiState.value.manualCheck.result)
    }

    @Test
    fun preferencesAndDeviceCheckUseInjectedRepositories() {
        val settings = FakeSettingsRepository()
        val viewModel = SecurityAppViewModel(FakeSecurityRepository(), settings)

        viewModel.setThemePreference(ThemePreference.DARK)
        viewModel.setLanguagePreference(LanguagePreference.TELUGU)
        viewModel.completeOnboarding()
        viewModel.runAvailableDeviceCheck()

        val state = viewModel.uiState.value
        assertEquals(ThemePreference.DARK, state.themePreference)
        assertEquals(LanguagePreference.TELUGU, state.languagePreference)
        assertTrue(state.onboardingComplete)
        assertEquals("Android test", state.deviceStatus?.androidRelease)
        assertEquals(NetworkType.WIFI, state.networkStatus?.networkType)
    }

    private fun createViewModel(): SecurityAppViewModel =
        SecurityAppViewModel(FakeSecurityRepository(), FakeSettingsRepository())

    private class FakeSecurityRepository : SecurityRepository {
        override fun analyzeMessage(text: String): ManualPreview =
            LocalPreviewAnalyzer.analyzeMessage(text)

        override fun analyzeUrl(url: String): ManualPreview =
            LocalPreviewAnalyzer.analyzeUrl(url)

        override fun readDeviceStatus() = DeviceSecuritySnapshot(
            androidRelease = "Android test",
            apiLevel = 37,
            securityPatch = "2026-12-01",
            screenLockEnabled = true,
        )

        override fun readNetworkStatus() =
            NetworkSecuritySnapshot(NetworkType.WIFI, vpnActive = false)
    }

    private class FakeSettingsRepository : SettingsRepository {
        private var theme = ThemePreference.SYSTEM
        private var language = LanguagePreference.SYSTEM
        private var onboardingComplete = false

        override fun loadThemePreference(): ThemePreference = theme

        override fun loadLanguagePreference(): LanguagePreference = language

        override fun isOnboardingComplete(): Boolean = onboardingComplete

        override fun saveThemePreference(value: ThemePreference) {
            theme = value
        }

        override fun saveLanguagePreference(value: LanguagePreference) {
            language = value
        }

        override fun markOnboardingComplete() {
            onboardingComplete = true
        }
    }
}
