package org.example.mobile.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.example.mobile.core.domain.DeviceSecuritySnapshot
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.ManualPreview
import org.example.mobile.core.domain.ManualPreviewStatus
import org.example.mobile.core.domain.NetworkSecuritySnapshot
import org.example.mobile.core.domain.SecurityRepository
import org.example.mobile.core.domain.SettingsRepository
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.di.AppContainer
import org.example.mobile.core.domain.LocalPreviewAnalyzer

enum class ManualCheckMode {
    MESSAGE,
    URL,
}

data class ManualCheckUiState(
    val mode: ManualCheckMode = ManualCheckMode.MESSAGE,
    val message: String = "",
    val url: String = "",
    val result: ManualPreview? = null,
    val inputWasTrimmed: Boolean = false,
) {
    val currentInput: String
        get() = if (mode == ManualCheckMode.MESSAGE) message else url

    val canAnalyze: Boolean
        get() = currentInput.isNotBlank()

    val resultIsUnknown: Boolean
        get() = result?.status == ManualPreviewStatus.REPUTATION_UNKNOWN
}

data class SecurityAppUiState(
    val themePreference: ThemePreference,
    val languagePreference: LanguagePreference,
    val onboardingComplete: Boolean,
    val manualCheck: ManualCheckUiState = ManualCheckUiState(),
    val deviceStatus: DeviceSecuritySnapshot? = null,
    val networkStatus: NetworkSecuritySnapshot? = null,
)

class SecurityAppViewModel(
    private val securityRepository: SecurityRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SecurityAppUiState(
            themePreference = settingsRepository.loadThemePreference(),
            languagePreference = settingsRepository.loadLanguagePreference(),
            onboardingComplete = settingsRepository.isOnboardingComplete(),
        ),
    )
    val uiState: StateFlow<SecurityAppUiState> = _uiState.asStateFlow()

    fun setThemePreference(value: ThemePreference) {
        settingsRepository.saveThemePreference(value)
        _uiState.value = _uiState.value.copy(themePreference = value)
    }

    fun setLanguagePreference(value: LanguagePreference) {
        settingsRepository.saveLanguagePreference(value)
        _uiState.value = _uiState.value.copy(languagePreference = value)
    }

    fun completeOnboarding() {
        settingsRepository.markOnboardingComplete()
        _uiState.value = _uiState.value.copy(onboardingComplete = true)
    }

    fun setManualCheckMode(value: ManualCheckMode) {
        _uiState.value = _uiState.value.copy(
            manualCheck = _uiState.value.manualCheck.copy(
                mode = value,
                result = null,
                inputWasTrimmed = false,
            ),
        )
    }

    fun updateMessage(value: String) {
        val trimmed = value.length > LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH
        _uiState.value = _uiState.value.copy(
            manualCheck = _uiState.value.manualCheck.copy(
                message = value.take(LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH),
                result = null,
                inputWasTrimmed = trimmed,
            ),
        )
    }

    fun updateUrl(value: String) {
        val trimmed = value.length > LocalPreviewAnalyzer.MAX_URL_LENGTH
        _uiState.value = _uiState.value.copy(
            manualCheck = _uiState.value.manualCheck.copy(
                url = value.take(LocalPreviewAnalyzer.MAX_URL_LENGTH),
                result = null,
                inputWasTrimmed = trimmed,
            ),
        )
    }

    fun clearManualInput() {
        val state = _uiState.value.manualCheck
        _uiState.value = _uiState.value.copy(
            manualCheck = if (state.mode == ManualCheckMode.MESSAGE) {
                state.copy(message = "", result = null, inputWasTrimmed = false)
            } else {
                state.copy(url = "", result = null, inputWasTrimmed = false)
            },
        )
    }

    fun analyzeManualInput() {
        val state = _uiState.value.manualCheck
        val result = when (state.mode) {
            ManualCheckMode.MESSAGE -> securityRepository.analyzeMessage(state.message)
            ManualCheckMode.URL -> securityRepository.analyzeUrl(state.url)
        }
        _uiState.value = _uiState.value.copy(manualCheck = state.copy(result = result))
    }

    fun acceptSharedText(value: String) {
        val mode = if (LocalPreviewAnalyzer.looksLikeUrl(value)) {
            ManualCheckMode.URL
        } else {
            ManualCheckMode.MESSAGE
        }
        val limit = if (mode == ManualCheckMode.URL) {
            LocalPreviewAnalyzer.MAX_URL_LENGTH
        } else {
            LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH
        }
        val trimmed = value.length > limit
        val current = _uiState.value.manualCheck
        _uiState.value = _uiState.value.copy(
            manualCheck = when (mode) {
                ManualCheckMode.MESSAGE -> current.copy(
                    mode = mode,
                    message = value.take(limit),
                    result = null,
                    inputWasTrimmed = trimmed,
                )

                ManualCheckMode.URL -> current.copy(
                    mode = mode,
                    url = value.take(limit),
                    result = null,
                    inputWasTrimmed = trimmed,
                )
            },
        )
    }

    fun runAvailableDeviceCheck() {
        _uiState.value = _uiState.value.copy(
            deviceStatus = securityRepository.readDeviceStatus(),
            networkStatus = securityRepository.readNetworkStatus(),
        )
    }

    fun refreshNetworkStatus() {
        _uiState.value = _uiState.value.copy(
            networkStatus = securityRepository.readNetworkStatus(),
        )
    }
}

class SecurityAppViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(SecurityAppViewModel::class.java)) {
            throw IllegalArgumentException("Unsupported ViewModel type: ${modelClass.name}")
        }
        return modelClass.cast(
            SecurityAppViewModel(
                securityRepository = container.securityRepository,
                settingsRepository = container.settingsRepository,
            ),
        )
    }
}
