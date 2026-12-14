package org.example.mobile.ui.state

import org.example.mobile.core.domain.CallProtectionStore
import org.example.mobile.core.domain.IncidentStore
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.SecurityRepository
import org.example.mobile.core.domain.SettingsRepository
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.core.domain.call.CallSettings
import org.example.mobile.core.domain.call.NumberEntry
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.core.domain.call.ScreeningEvent
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.example.mobile.core.domain.posture.AppFacts
import org.example.mobile.core.domain.posture.DeviceFacts
import org.example.mobile.core.domain.posture.NetworkFacts
import org.example.mobile.core.domain.posture.WifiSecurity
import org.example.mobile.core.domain.risk.ContentKind
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.core.domain.risk.ThreatRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAppViewModelTest {
    @Test
    fun sharedUrlRoutesToUrlModeAndUnknownResult() {
        val viewModel = createViewModel()
        viewModel.acceptSharedText("https://example.com")
        assertEquals(ManualCheckMode.URL, viewModel.uiState.value.manualCheck.mode)

        assertTrue(viewModel.analyzeManualInput())

        val state = viewModel.uiState.value
        assertEquals(RiskLevel.UNKNOWN, state.result?.level)
        assertTrue(state.manualResultIsUnknown)
        assertEquals(ContentKind.URL, state.recent.first().kind)
    }

    @Test
    fun sharedUpiLinkRoutesToUpiMode() {
        val viewModel = createViewModel()
        viewModel.acceptSharedText("upi://pay?pa=shop@okaxis")
        assertEquals(ManualCheckMode.UPI, viewModel.uiState.value.manualCheck.mode)
    }

    @Test
    fun longSharedMessageIsTrimmedAndMarked() {
        val viewModel = createViewModel()
        viewModel.acceptSharedText("x ".repeat(ThreatRules.MAX_MESSAGE_LENGTH))
        val state = viewModel.uiState.value.manualCheck
        assertEquals(ThreatRules.MAX_MESSAGE_LENGTH, state.message.length)
        assertTrue(state.inputWasTrimmed)
    }

    @Test
    fun analysisNeedsInputAndRecentChecksAreBounded() {
        val viewModel = createViewModel()
        assertFalse(viewModel.analyzeManualInput())
        repeat(7) {
            viewModel.updateInput("urgent verify your OTP $it")
            viewModel.analyzeManualInput()
        }
        assertEquals(5, viewModel.uiState.value.recent.size)
        viewModel.clearManualInput()
        assertEquals("", viewModel.uiState.value.manualCheck.currentInput)
    }

    @Test
    fun qrPayloadProducesConfirmableResult() {
        val viewModel = createViewModel()
        viewModel.analyzeQr("upi://pay?pa=shop@okaxis&am=10")
        val result = viewModel.uiState.value.result
        assertEquals(ContentKind.QR_UPI, result?.kind)
        assertTrue(result!!.requiresConfirmation)
    }

    @Test
    fun postureIsReadFromInjectedRepositoryOnStart() {
        val viewModel = createViewModel()
        val state = viewModel.uiState.value
        assertEquals(RiskLevel.LOW, state.devicePosture?.level)
        assertEquals(NetworkType.WIFI, state.network?.type)
        assertEquals(RiskLevel.LOW, state.networkPosture?.level)
    }

    @Test
    fun preferencesUseInjectedRepository() {
        val settings = FakeSettingsRepository()
        val viewModel = createViewModel(settings = settings)
        viewModel.setThemePreference(ThemePreference.DARK)
        viewModel.setLanguagePreference(LanguagePreference.TELUGU)
        viewModel.completeOnboarding()
        val state = viewModel.uiState.value
        assertEquals(ThemePreference.DARK, state.themePreference)
        assertEquals(LanguagePreference.TELUGU, state.languagePreference)
        assertTrue(state.onboardingComplete)
        assertEquals(ThemePreference.DARK, settings.loadThemePreference())
    }

    @Test
    fun offlineModeIsSavedAndRestored() {
        val settings = FakeSettingsRepository()
        val viewModel = createViewModel(settings = settings)
        assertFalse(viewModel.uiState.value.offlineMode)
        viewModel.setOfflineMode(true)
        assertTrue(viewModel.uiState.value.offlineMode)
        assertTrue(settings.isOfflineMode())
        assertTrue(createViewModel(settings = settings).uiState.value.offlineMode)
    }

    @Test
    fun invalidNumberIsRejectedAndValidOneNormalised() {
        val store = FakeCallStore()
        val viewModel = createViewModel(callStore = store)
        assertFalse(viewModel.blockNumber("12"))
        assertTrue(viewModel.uiState.value.call.inputError)
        assertTrue(viewModel.blockNumber("+91 98765 43210"))
        assertEquals(listOf("9876543210"), viewModel.uiState.value.call.blocked.map { it.key })
        assertFalse(viewModel.uiState.value.call.inputError)
        assertTrue(viewModel.reportNumber("9876543210", ReportCategory.FRAUD))
        assertEquals(1, viewModel.uiState.value.call.reportCount)
    }

    @Test
    fun recoveryChecklistMovesIncidentThroughStatuses() {
        val viewModel = createViewModel()
        val incident = viewModel.createIncident(IncidentType.SCAM_CONTACT, "")
        assertEquals(IncidentStatus.OPEN, viewModel.uiState.value.incidents.single().status)
        viewModel.toggleRecoveryStep(incident.id, RecoveryStep.STOP_CONTACT)
        assertEquals(IncidentStatus.IN_PROGRESS, viewModel.uiState.value.incidents.single().status)
        viewModel.setIncidentResolved(incident.id, true)
        assertEquals(IncidentStatus.RESOLVED, viewModel.uiState.value.incidents.single().status)
        viewModel.deleteIncident(incident.id)
        assertTrue(viewModel.uiState.value.incidents.isEmpty())
    }

    @Test
    fun chatKeepsOnlyRedactedUserText() {
        val viewModel = createViewModel()
        viewModel.sendChat("My OTP: 482913 was asked by bank customer care")
        val chat = viewModel.uiState.value.chat
        assertEquals(2, chat.size)
        assertFalse(chat.first().text.contains("482913"))
        assertNotNull(chat.last().reply)
    }

    @Test
    fun deleteLocalDataClearsStoresAndSessionState() {
        val callStore = FakeCallStore()
        val viewModel = createViewModel(callStore = callStore)
        viewModel.blockNumber("9876543210")
        viewModel.createIncident(IncidentType.OTHER, "")
        viewModel.sendChat("hello")
        viewModel.analyzeQr("hello")

        viewModel.deleteLocalData()

        val state = viewModel.uiState.value
        assertTrue(state.call.blocked.isEmpty())
        assertTrue(state.incidents.isEmpty())
        assertTrue(state.chat.isEmpty())
        assertTrue(state.recent.isEmpty())
        assertEquals(null, state.result)
    }

    private fun createViewModel(
        settings: SettingsRepository = FakeSettingsRepository(),
        callStore: CallProtectionStore = FakeCallStore(),
        incidentStore: IncidentStore = FakeIncidentStore(),
    ) = SecurityAppViewModel(FakeSecurityRepository(), settings, callStore, incidentStore)

    private class FakeSecurityRepository : SecurityRepository {
        override fun readDeviceFacts() = DeviceFacts(
            androidRelease = "Android test",
            apiLevel = 36,
            securityPatch = java.time.LocalDate.now().minusDays(20).toString(),
            screenLockEnabled = true,
            rootIndicators = false,
            emulatorIndicators = false,
            developerOptionsEnabled = false,
            usbDebuggingEnabled = false,
        )

        override fun readNetworkFacts() =
            NetworkFacts(NetworkType.WIFI, WifiSecurity.WPA2_OR_BETTER, vpnActive = false, validated = true)

        override fun listApps(): List<AppFacts> = emptyList()
    }

    private class FakeSettingsRepository : SettingsRepository {
        private var theme = ThemePreference.SYSTEM
        private var language = LanguagePreference.SYSTEM
        private var onboardingComplete = false

        override fun loadThemePreference(): ThemePreference = theme
        override fun loadLanguagePreference(): LanguagePreference = language
        override fun isOnboardingComplete(): Boolean = onboardingComplete
        override fun saveThemePreference(value: ThemePreference) { theme = value }
        override fun saveLanguagePreference(value: LanguagePreference) { language = value }
        override fun markOnboardingComplete() { onboardingComplete = true }
        var offline = false
        override fun isOfflineMode(): Boolean = offline
        override fun saveOfflineMode(enabled: Boolean) { offline = enabled }
    }

    private class FakeCallStore : CallProtectionStore {
        private var settings = CallSettings()
        private val blocked = linkedMapOf<String, NumberEntry>()
        private val allowed = linkedMapOf<String, NumberEntry>()
        private val history = mutableListOf<ScreeningEvent>()
        private var reports = 0

        override fun settings() = settings
        override fun saveSettings(value: CallSettings) { settings = value }
        override fun blocked() = blocked.values.toList()
        override fun allowed() = allowed.values.toList()
        override fun block(key: String, label: String) {
            allowed.remove(key)
            blocked[key] = NumberEntry(key, label, 0L)
        }
        override fun allow(key: String, label: String) {
            blocked.remove(key)
            allowed[key] = NumberEntry(key, label, 0L)
        }
        override fun remove(key: String) {
            blocked.remove(key)
            allowed.remove(key)
        }
        override fun history() = history.toList()
        override fun clearHistory() = history.clear()
        override fun report(key: String, category: ReportCategory) { reports += 1 }
        override fun reportCount() = reports
        override fun clearAll() {
            blocked.clear(); allowed.clear(); history.clear(); reports = 0; settings = CallSettings()
        }
    }

    private class FakeIncidentStore : IncidentStore {
        private val items = linkedMapOf<String, Incident>()
        private var next = 0

        override fun list() = items.values.toList()
        override fun create(type: IncidentType, note: String): Incident {
            val incident = Incident((next++).toString(), type, note, 0L, IncidentStatus.OPEN, emptySet())
            items[incident.id] = incident
            return incident
        }
        override fun update(incident: Incident) { items[incident.id] = incident }
        override fun delete(id: String) { items.remove(id) }
        override fun clearAll() = items.clear()
    }
}
