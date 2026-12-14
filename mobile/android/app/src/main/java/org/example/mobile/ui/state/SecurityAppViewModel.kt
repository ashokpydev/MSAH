package org.example.mobile.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.mobile.core.domain.CallProtectionStore
import org.example.mobile.core.domain.IncidentStore
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.OfflineModeSetting
import org.example.mobile.core.domain.SecurityRepository
import org.example.mobile.core.domain.SettingsRepository
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.core.domain.assistant.ChatTurn
import org.example.mobile.core.domain.assistant.LocalAssistant
import org.example.mobile.core.domain.call.CallSettings
import org.example.mobile.core.domain.call.NumberEntry
import org.example.mobile.core.domain.call.PhoneNumbers
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.core.domain.call.ScreeningEvent
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentGuidance
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.example.mobile.core.domain.posture.AppAssessment
import org.example.mobile.core.domain.posture.AppPrivacy
import org.example.mobile.core.domain.posture.DeviceFacts
import org.example.mobile.core.domain.posture.DevicePosture
import org.example.mobile.core.domain.posture.NetworkAssessment
import org.example.mobile.core.domain.posture.NetworkFacts
import org.example.mobile.core.domain.posture.NetworkPosture
import org.example.mobile.core.domain.posture.PostureAssessment
import org.example.mobile.core.domain.risk.Assessment
import org.example.mobile.core.domain.risk.ContentKind
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.core.domain.risk.ThreatRules
import org.example.mobile.di.AppContainer

enum class ManualCheckMode { MESSAGE, URL, UPI }

data class ManualCheckUiState(
    val mode: ManualCheckMode = ManualCheckMode.MESSAGE,
    val message: String = "",
    val url: String = "",
    val upi: String = "",
    val inputWasTrimmed: Boolean = false,
) {
    val currentInput: String
        get() = when (mode) {
            ManualCheckMode.MESSAGE -> message
            ManualCheckMode.URL -> url
            ManualCheckMode.UPI -> upi
        }

    val canAnalyze: Boolean get() = currentInput.isNotBlank()
}

/** Content-free record of a recent check: kind and outcome only, kept in memory. */
data class RecentCheck(val kind: ContentKind, val level: RiskLevel, val at: Long)

data class CallUiState(
    val settings: CallSettings = CallSettings(),
    val blocked: List<NumberEntry> = emptyList(),
    val allowed: List<NumberEntry> = emptyList(),
    val history: List<ScreeningEvent> = emptyList(),
    val reportCount: Int = 0,
    val roleHeld: Boolean = false,
    val inputError: Boolean = false,
)

data class SecurityAppUiState(
    val themePreference: ThemePreference,
    val languagePreference: LanguagePreference,
    val onboardingComplete: Boolean,
    val offlineMode: Boolean = false,
    /** Offline-only build: the switch is shown on and cannot be changed. */
    val offlineLocked: Boolean = false,
    val manualCheck: ManualCheckUiState = ManualCheckUiState(),
    /** The assessment shown on the threat-details screen, from any source. */
    val result: Assessment? = null,
    val recent: List<RecentCheck> = emptyList(),
    val device: DeviceFacts? = null,
    val devicePosture: PostureAssessment? = null,
    val network: NetworkFacts? = null,
    val networkPosture: NetworkAssessment? = null,
    val apps: List<AppAssessment>? = null,
    val appsLoading: Boolean = false,
    val call: CallUiState = CallUiState(),
    val incidents: List<Incident> = emptyList(),
    val chat: List<ChatTurn> = emptyList(),
) {
    val manualResultIsUnknown: Boolean get() = result?.level == RiskLevel.UNKNOWN
}

class SecurityAppViewModel(
    private val securityRepository: SecurityRepository,
    private val settingsRepository: SettingsRepository,
    private val callStore: CallProtectionStore,
    private val incidentStore: IncidentStore,
    private val offlineModeSetting: OfflineModeSetting = OfflineModeSetting(settingsRepository),
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SecurityAppUiState(
            themePreference = settingsRepository.loadThemePreference(),
            languagePreference = settingsRepository.loadLanguagePreference(),
            onboardingComplete = settingsRepository.isOnboardingComplete(),
            offlineMode = offlineModeSetting.enabled.value,
            offlineLocked = offlineModeSetting.locked,
        ),
    )
    val uiState: StateFlow<SecurityAppUiState> = _uiState.asStateFlow()

    init {
        // Reading local device facts is harmless and keeps the dashboard current.
        refreshPosture()
        refreshCallProtection()
        refreshIncidents()
    }

    // --- Preferences ----------------------------------------------------------------------

    fun setThemePreference(value: ThemePreference) {
        settingsRepository.saveThemePreference(value)
        _uiState.update { it.copy(themePreference = value) }
    }

    fun setLanguagePreference(value: LanguagePreference) {
        settingsRepository.saveLanguagePreference(value)
        _uiState.update { it.copy(languagePreference = value) }
    }

    /** Every on-phone feature keeps working; only server features (accounts) pause. */
    fun setOfflineMode(enabled: Boolean) {
        offlineModeSetting.set(enabled)
        _uiState.update { it.copy(offlineMode = offlineModeSetting.enabled.value) }
    }

    fun completeOnboarding() {
        settingsRepository.markOnboardingComplete()
        _uiState.update { it.copy(onboardingComplete = true) }
    }

    // --- Manual checks --------------------------------------------------------------------

    fun setManualCheckMode(value: ManualCheckMode) {
        _uiState.update { it.copy(manualCheck = it.manualCheck.copy(mode = value, inputWasTrimmed = false)) }
    }

    fun updateInput(value: String) {
        val limit = limitFor(_uiState.value.manualCheck.mode)
        val trimmed = value.length > limit
        val bounded = value.take(limit)
        _uiState.update { state ->
            val check = state.manualCheck
            state.copy(
                manualCheck = when (check.mode) {
                    ManualCheckMode.MESSAGE -> check.copy(message = bounded, inputWasTrimmed = trimmed)
                    ManualCheckMode.URL -> check.copy(url = bounded, inputWasTrimmed = trimmed)
                    ManualCheckMode.UPI -> check.copy(upi = bounded, inputWasTrimmed = trimmed)
                },
            )
        }
    }

    fun clearManualInput() {
        _uiState.update { state ->
            val check = state.manualCheck
            state.copy(
                manualCheck = when (check.mode) {
                    ManualCheckMode.MESSAGE -> check.copy(message = "", inputWasTrimmed = false)
                    ManualCheckMode.URL -> check.copy(url = "", inputWasTrimmed = false)
                    ManualCheckMode.UPI -> check.copy(upi = "", inputWasTrimmed = false)
                },
            )
        }
    }

    /** Returns true when a result was produced and the caller should show it. */
    fun analyzeManualInput(): Boolean {
        val check = _uiState.value.manualCheck
        if (!check.canAnalyze) return false
        val assessment = when (check.mode) {
            ManualCheckMode.MESSAGE -> ThreatRules.assessMessage(check.message)
            ManualCheckMode.URL -> ThreatRules.assessUrl(check.url)
            ManualCheckMode.UPI -> ThreatRules.assessUpiInput(check.upi)
        }
        showResult(assessment)
        return true
    }

    fun analyzeQr(payload: String) {
        showResult(ThreatRules.assessQr(payload.take(4096)))
    }

    fun showResult(assessment: Assessment) {
        _uiState.update { state ->
            state.copy(
                result = assessment,
                recent = (listOf(RecentCheck(assessment.kind, assessment.level, System.currentTimeMillis())) +
                    state.recent).take(5),
            )
        }
    }

    fun acceptSharedText(value: String) {
        val trimmedValue = value.trim()
        val mode = when {
            trimmedValue.startsWith("upi://", ignoreCase = true) -> ManualCheckMode.UPI
            ThreatRules.looksLikeUrl(trimmedValue) && !trimmedValue.contains(' ') -> ManualCheckMode.URL
            else -> ManualCheckMode.MESSAGE
        }
        setManualCheckMode(mode)
        updateInput(trimmedValue)
    }

    private fun limitFor(mode: ManualCheckMode): Int = when (mode) {
        ManualCheckMode.MESSAGE -> ThreatRules.MAX_MESSAGE_LENGTH
        ManualCheckMode.URL, ManualCheckMode.UPI -> ThreatRules.MAX_URL_LENGTH
    }

    // --- Device, network and apps ---------------------------------------------------------

    fun refreshPosture() {
        val device = securityRepository.readDeviceFacts()
        val network = securityRepository.readNetworkFacts()
        _uiState.update {
            it.copy(
                device = device,
                devicePosture = DevicePosture.assess(device),
                network = network,
                networkPosture = NetworkPosture.assess(network),
            )
        }
    }

    fun loadApps() {
        if (_uiState.value.appsLoading) return
        _uiState.update { it.copy(appsLoading = true) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.Default) {
                securityRepository.listApps()
                    .map(AppPrivacy::assess)
                    .sortedWith(compareByDescending<AppAssessment> { it.score ?: -1 }.thenBy { it.app.label })
            }
            _uiState.update { it.copy(apps = apps, appsLoading = false) }
        }
    }

    // --- Call protection ------------------------------------------------------------------

    fun refreshCallProtection(roleHeld: Boolean = _uiState.value.call.roleHeld) {
        _uiState.update {
            it.copy(
                call = it.call.copy(
                    settings = callStore.settings(),
                    blocked = callStore.blocked(),
                    allowed = callStore.allowed(),
                    history = callStore.history(),
                    reportCount = callStore.reportCount(),
                    roleHeld = roleHeld,
                ),
            )
        }
    }

    fun setScreeningEnabled(enabled: Boolean) {
        callStore.saveSettings(callStore.settings().copy(screeningEnabled = enabled))
        refreshCallProtection()
    }

    fun setAutoBlock(enabled: Boolean) {
        callStore.saveSettings(callStore.settings().copy(autoBlockEnabled = enabled))
        refreshCallProtection()
    }

    /** Returns false (and flags the input) when the text is not a phone number. */
    fun blockNumber(raw: String, label: String = ""): Boolean = editList(raw) { callStore.block(it, label) }

    fun allowNumber(raw: String, label: String = ""): Boolean = editList(raw) { callStore.allow(it, label) }

    fun removeNumber(key: String) {
        callStore.remove(key)
        refreshCallProtection()
    }

    fun reportNumber(raw: String, category: ReportCategory): Boolean =
        editList(raw) { callStore.report(it, category) }

    fun clearScreeningHistory() {
        callStore.clearHistory()
        refreshCallProtection()
    }

    private fun editList(raw: String, action: (String) -> Unit): Boolean {
        val key = PhoneNumbers.normalize(raw)
        if (key == null) {
            _uiState.update { it.copy(call = it.call.copy(inputError = true)) }
            return false
        }
        action(key)
        _uiState.update { it.copy(call = it.call.copy(inputError = false)) }
        refreshCallProtection()
        return true
    }

    // --- Incidents ------------------------------------------------------------------------

    fun refreshIncidents() {
        _uiState.update { it.copy(incidents = incidentStore.list()) }
    }

    fun createIncident(type: IncidentType, note: String): Incident {
        val incident = incidentStore.create(type, note)
        refreshIncidents()
        return incident
    }

    fun toggleRecoveryStep(incidentId: String, step: RecoveryStep) {
        val incident = incidentStore.list().firstOrNull { it.id == incidentId } ?: return
        val steps = if (step in incident.completedSteps) {
            incident.completedSteps - step
        } else {
            incident.completedSteps + step
        }
        val updated = incident.copy(completedSteps = steps, status = IncidentStatus.OPEN)
        incidentStore.update(updated.copy(status = IncidentGuidance.statusFor(updated)))
        refreshIncidents()
    }

    fun setIncidentResolved(incidentId: String, resolved: Boolean) {
        val incident = incidentStore.list().firstOrNull { it.id == incidentId } ?: return
        val status = when {
            resolved -> IncidentStatus.RESOLVED
            incident.completedSteps.isEmpty() -> IncidentStatus.OPEN
            else -> IncidentStatus.IN_PROGRESS
        }
        incidentStore.update(incident.copy(status = status))
        refreshIncidents()
    }

    fun deleteIncident(incidentId: String) {
        incidentStore.delete(incidentId)
        refreshIncidents()
    }

    // --- Assistant ------------------------------------------------------------------------

    fun sendChat(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val reply = LocalAssistant.reply(trimmed)
        _uiState.update {
            // Only the redacted form of the user's text is kept, and only in memory.
            val shown = reply.assessment?.redactedInput?.takeIf(String::isNotBlank) ?: ThreatRules.redact(trimmed)
            it.copy(chat = (it.chat + ChatTurn(true, shown) + ChatTurn(false, "", reply)).takeLast(40))
        }
    }

    fun clearChat() {
        _uiState.update { it.copy(chat = emptyList()) }
    }

    // --- Privacy --------------------------------------------------------------------------

    /** AUTH-008 / SEC-019 (local scope): removes everything this app stored on the device. */
    fun deleteLocalData() {
        callStore.clearAll()
        incidentStore.clearAll()
        _uiState.update {
            it.copy(result = null, recent = emptyList(), chat = emptyList(), manualCheck = ManualCheckUiState())
        }
        refreshCallProtection()
        refreshIncidents()
    }
}

class SecurityAppViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(SecurityAppViewModel::class.java)) {
            "Unsupported ViewModel type: ${modelClass.name}"
        }
        return modelClass.cast(
            SecurityAppViewModel(
                securityRepository = container.securityRepository,
                settingsRepository = container.settingsRepository,
                callStore = container.callProtection,
                incidentStore = container.incidents,
                offlineModeSetting = container.offlineMode,
            ),
        )
    }
}
