package org.example.mobile.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The user's Offline mode choice. While it is on, the app uses only features that run on
 * this phone: it sends nothing to a server and stores nothing online. Features that need a
 * server (accounts) are paused, not emulated.
 */
class OfflineModeSetting(
    private val repository: SettingsRepository,
    /** True in the offline-only build: Offline mode is always on and cannot be turned off. */
    val locked: Boolean = false,
) {
    private val _enabled = MutableStateFlow(locked || repository.isOfflineMode())
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun set(enabled: Boolean) {
        if (locked) return
        repository.saveOfflineMode(enabled)
        _enabled.value = enabled
    }
}
