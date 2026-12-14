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
import org.example.mobile.core.domain.account.AccountIdentifier
import org.example.mobile.core.domain.account.AccountProfile
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.account.AccountRules
import org.example.mobile.core.domain.account.CodeDelivery
import org.example.mobile.core.domain.account.VerificationChallenge
import org.example.mobile.di.AppContainer

enum class AccountStage { LOADING, SIGNED_OUT, VERIFY, SIGNED_IN }

enum class AccountMode { SIGN_IN, CREATE }

enum class AccountNotice { SIGNED_OUT, DELETED, CREATED }

/** Passwords and verification codes are never part of UI state. */
data class AccountUiState(
    val configured: Boolean,
    val stage: AccountStage = AccountStage.SIGNED_OUT,
    val mode: AccountMode = AccountMode.SIGN_IN,
    val busy: Boolean = false,
    val profile: AccountProfile? = null,
    val failure: AccountFailure? = null,
    val notice: AccountNotice? = null,
    /** Masked identifier the verification code was requested for. */
    val pendingIdentifier: String? = null,
    /** How the pending code was delivered, so the screen can say where to find it. */
    val codeDelivery: CodeDelivery? = null,
    /** Offline mode pauses every account request; nothing is sent to the server. */
    val offlineMode: Boolean = false,
    /** Offline-only build: accounts are not part of this version at all. */
    val offlineLocked: Boolean = false,
)

class AccountViewModel(
    private val gateway: AccountGateway,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val offlineMode: StateFlow<Boolean> = MutableStateFlow(false),
    offlineLocked: Boolean = false,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AccountUiState(
            offlineLocked = offlineLocked,
            configured = gateway.isConfigured,
            stage = if (gateway.isConfigured) AccountStage.LOADING else AccountStage.SIGNED_OUT,
        ),
    )
    val state: StateFlow<AccountUiState> = _state.asStateFlow()

    private var challenge: VerificationChallenge? = null
    private var challengeMode = AccountMode.SIGN_IN

    init {
        viewModelScope.launch {
            offlineMode.collect { offline ->
                if (offline) {
                    // A pending code cannot be verified without the server; start over later.
                    challenge = null
                    _state.update {
                        it.copy(
                            offlineMode = true,
                            busy = false,
                            failure = null,
                            notice = null,
                            stage = AccountStage.SIGNED_OUT,
                            profile = null,
                            pendingIdentifier = null, codeDelivery = null,
                        )
                    }
                } else {
                    _state.update { it.copy(offlineMode = false) }
                    if (gateway.isConfigured) restoreSession()
                }
            }
        }
    }

    /** A saved sign-in stays on the phone while offline and resumes here. */
    private suspend fun restoreSession() {
        _state.update { it.copy(stage = AccountStage.LOADING) }
        if (withContext(io) { gateway.hasSession() }) {
            loadProfile()
        } else {
            _state.update { it.copy(stage = AccountStage.SIGNED_OUT) }
        }
    }

    fun setMode(mode: AccountMode) {
        _state.update { it.copy(mode = mode, failure = null, notice = null) }
    }

    fun dismissMessage() {
        _state.update { it.copy(failure = null, notice = null) }
    }

    fun submitCredentials(identifierInput: String, password: String, locale: String) {
        val current = _state.value
        if (current.busy || current.stage != AccountStage.SIGNED_OUT) return
        val identifier = AccountRules.parseIdentifier(identifierInput)
            ?: return fail(AccountFailure.INVALID_IDENTIFIER)
        val problem = when {
            current.mode == AccountMode.CREATE -> AccountRules.passwordProblem(password)
            password.isBlank() -> AccountFailure.INVALID_CREDENTIALS
            else -> null
        }
        if (problem != null) return fail(problem)

        val mode = current.mode
        startWork()
        viewModelScope.launch {
            val result = withContext(io) { request(mode, identifier, password, locale) }
            when (result) {
                is AccountResult.Success -> {
                    challenge = result.value
                    challengeMode = mode
                    _state.update {
                        it.copy(
                            busy = false,
                            stage = AccountStage.VERIFY,
                            pendingIdentifier = AccountRules.mask(identifier.value),
                            codeDelivery = result.value.delivery,
                        )
                    }
                }
                is AccountResult.Failure -> fail(result.reason)
            }
        }
    }

    fun submitCode(input: String) {
        val pending = challenge ?: return
        if (_state.value.busy) return
        val code = AccountRules.cleanCode(input)
        if (code.length < 4) return fail(AccountFailure.INVALID_CODE)
        startWork()
        viewModelScope.launch {
            when (val result = withContext(io) { gateway.verify(pending, code) }) {
                is AccountResult.Success -> {
                    challenge = null
                    loadProfile(notice = if (challengeMode == AccountMode.CREATE) AccountNotice.CREATED else null)
                }
                is AccountResult.Failure -> {
                    if (result.reason == AccountFailure.CODE_EXPIRED) {
                        // Expired or out of attempts. A new account already exists by now,
                        // so a fresh code always comes from signing in.
                        challenge = null
                        _state.update {
                            it.copy(
                                busy = false,
                                stage = AccountStage.SIGNED_OUT,
                                mode = AccountMode.SIGN_IN,
                                failure = result.reason,
                            )
                        }
                    } else {
                        fail(result.reason)
                    }
                }
            }
        }
    }

    fun cancelVerification() {
        challenge = null
        _state.update {
            it.copy(stage = AccountStage.SIGNED_OUT, pendingIdentifier = null, codeDelivery = null, failure = null, busy = false)
        }
    }

    fun refreshProfile() {
        if (_state.value.busy || _state.value.stage != AccountStage.SIGNED_IN) return
        startWork()
        viewModelScope.launch { loadProfile() }
    }

    fun signOut() {
        if (_state.value.busy) return
        startWork()
        viewModelScope.launch {
            withContext(io) { gateway.signOut() }
            _state.update { signedOut(it, AccountNotice.SIGNED_OUT) }
        }
    }

    fun deleteAccount() {
        if (_state.value.busy || _state.value.stage != AccountStage.SIGNED_IN) return
        startWork()
        viewModelScope.launch {
            when (val result = withContext(io) { gateway.deleteAccount() }) {
                is AccountResult.Success -> _state.update { signedOut(it, AccountNotice.DELETED) }
                is AccountResult.Failure -> handleSessionFailure(result.reason)
            }
        }
    }

    private suspend fun request(
        mode: AccountMode,
        identifier: AccountIdentifier,
        password: String,
        locale: String,
    ): AccountResult<VerificationChallenge> = when (mode) {
        AccountMode.CREATE -> gateway.register(identifier, password, locale)
        AccountMode.SIGN_IN -> gateway.signIn(identifier, password)
    }

    private suspend fun loadProfile(notice: AccountNotice? = null) {
        when (val result = withContext(io) { gateway.profile() }) {
            is AccountResult.Success -> _state.update {
                it.copy(
                    busy = false,
                    stage = AccountStage.SIGNED_IN,
                    profile = result.value,
                    failure = null,
                    notice = notice,
                    pendingIdentifier = null, codeDelivery = null,
                )
            }
            is AccountResult.Failure -> handleSessionFailure(result.reason)
        }
    }

    /** An expired session signs out; other failures keep the session and show the reason. */
    private fun handleSessionFailure(reason: AccountFailure) {
        if (reason == AccountFailure.SESSION_EXPIRED) {
            _state.update { signedOut(it, null).copy(failure = reason) }
        } else {
            _state.update {
                it.copy(busy = false, stage = AccountStage.SIGNED_IN, failure = reason)
            }
        }
    }

    private fun signedOut(state: AccountUiState, notice: AccountNotice?) = state.copy(
        busy = false,
        stage = AccountStage.SIGNED_OUT,
        mode = AccountMode.SIGN_IN,
        profile = null,
        failure = null,
        notice = notice,
        pendingIdentifier = null, codeDelivery = null,
    )

    private fun startWork() {
        _state.update { it.copy(busy = true, failure = null, notice = null) }
    }

    private fun fail(reason: AccountFailure) {
        _state.update { it.copy(busy = false, failure = reason) }
    }
}

class AccountViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AccountViewModel::class.java)) {
            "Unsupported ViewModel type: ${modelClass.name}"
        }
        return modelClass.cast(
            AccountViewModel(
                container.account,
                offlineMode = container.offlineMode.enabled,
                offlineLocked = container.offlineMode.locked,
            ),
        )
    }
}
