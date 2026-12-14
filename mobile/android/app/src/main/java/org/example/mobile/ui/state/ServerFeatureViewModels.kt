package org.example.mobile.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.alerts.AccountAlert
import org.example.mobile.core.domain.filescan.FileScanReport
import org.example.mobile.core.domain.filescan.FileScanRules
import org.example.mobile.di.AppContainer

/** Why a server feature cannot be used right now; null when it can. */
enum class ServerAccess { UNAVAILABLE_IN_BUILD, OFFLINE_MODE, SIGN_IN_REQUIRED }

private fun access(gateway: AccountGateway, offline: Boolean, locked: Boolean): ServerAccess? = when {
    locked || !gateway.isConfigured -> ServerAccess.UNAVAILABLE_IN_BUILD
    offline -> ServerAccess.OFFLINE_MODE
    !gateway.hasSession() -> ServerAccess.SIGN_IN_REQUIRED
    else -> null
}

/** A file the user picked. The name is shown on screen only and is never sent. */
data class PickedFile(val displayName: String, val sizeBytes: Long?)

/** Neither file contents nor names beyond the on-screen label are kept in state. */
data class FileScanUiState(
    val blocked: ServerAccess? = null,
    val consent: Boolean = false,
    val picked: PickedFile? = null,
    val busy: Boolean = false,
    val report: FileScanReport? = null,
    val failure: AccountFailure? = null,
)

class FileScanViewModel(
    private val gateway: AccountGateway,
    private val offlineMode: StateFlow<Boolean>,
    private val offlineLocked: Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(FileScanUiState(blocked = access(gateway, offlineMode.value, offlineLocked)))
    val state: StateFlow<FileScanUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { offlineMode.collect { refreshAccess() } }
    }

    /** Sign-in can change on another screen, so this runs whenever the screen is shown. */
    fun refreshAccess() {
        _state.update { it.copy(blocked = access(gateway, offlineMode.value, offlineLocked)) }
    }

    fun setConsent(consent: Boolean) {
        _state.update { it.copy(consent = consent, failure = null) }
    }

    fun clear() {
        _state.update { it.copy(picked = null, report = null, failure = null) }
    }

    /**
     * Scans a picked file. [read] returns at most [FileScanRules.MAX_BYTES] + 1 bytes, or
     * null when the file cannot be opened. Nothing is sent without consent.
     */
    fun scan(file: PickedFile, read: () -> ByteArray?) {
        val current = _state.value
        if (!current.consent || current.busy) return
        refreshAccess()
        if (_state.value.blocked != null) return
        if (file.sizeBytes != null && file.sizeBytes > FileScanRules.MAX_BYTES) {
            _state.update { it.copy(picked = file, report = null, failure = AccountFailure.FILE_TOO_LARGE) }
            return
        }
        _state.update { it.copy(picked = file, busy = true, report = null, failure = null) }
        viewModelScope.launch {
            val result = withContext(io) {
                val bytes = runCatching(read).getOrNull()
                when {
                    bytes == null -> AccountResult.Failure(AccountFailure.FILE_EMPTY)
                    else -> gateway.scanFile(bytes)
                }
            }
            _state.update {
                when (result) {
                    is AccountResult.Success -> it.copy(busy = false, report = result.value)
                    is AccountResult.Failure -> it.copy(busy = false, failure = result.reason)
                }
            }
            refreshAccess()
        }
    }
}

data class AlertsUiState(
    val blocked: ServerAccess? = null,
    val loading: Boolean = false,
    val alerts: List<AccountAlert> = emptyList(),
    /** False until the first successful load, so "no alerts" is never shown before it. */
    val loaded: Boolean = false,
    val failure: AccountFailure? = null,
)

class AlertsViewModel(
    private val gateway: AccountGateway,
    private val offlineMode: StateFlow<Boolean>,
    private val offlineLocked: Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(AlertsUiState(blocked = access(gateway, offlineMode.value, offlineLocked)))
    val state: StateFlow<AlertsUiState> = _state.asStateFlow()

    fun refresh() {
        val blocked = access(gateway, offlineMode.value, offlineLocked)
        if (blocked != null) {
            // Never keep another session's alerts on screen after sign-out.
            _state.value = AlertsUiState(blocked = blocked)
            return
        }
        if (_state.value.loading) return
        _state.update { it.copy(blocked = null, loading = true, failure = null) }
        viewModelScope.launch {
            val result = withContext(io) { gateway.alerts() }
            _state.update {
                when (result) {
                    is AccountResult.Success -> it.copy(loading = false, loaded = true, alerts = result.value)
                    is AccountResult.Failure -> it.copy(
                        loading = false,
                        failure = result.reason,
                        blocked = access(gateway, offlineMode.value, offlineLocked),
                    )
                }
            }
        }
    }
}

class ServerFeatureViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val offline = container.offlineMode.enabled
        val locked = container.offlineMode.locked
        val model: ViewModel = when {
            modelClass.isAssignableFrom(FileScanViewModel::class.java) ->
                FileScanViewModel(container.account, offline, locked)
            modelClass.isAssignableFrom(AlertsViewModel::class.java) ->
                AlertsViewModel(container.account, offline, locked)
            else -> throw IllegalArgumentException("Unsupported ViewModel type: ${modelClass.name}")
        }
        return modelClass.cast(model)
    }
}
