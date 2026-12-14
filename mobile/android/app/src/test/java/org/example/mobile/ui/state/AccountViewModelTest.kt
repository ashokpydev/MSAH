package org.example.mobile.ui.state

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.account.AccountIdentifier
import org.example.mobile.core.domain.account.AccountProfile
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.account.VerificationChallenge
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun invalidInputIsRejectedWithoutCallingTheServer() {
        val gateway = FakeGateway()
        val viewModel = AccountViewModel(gateway, dispatcher)

        viewModel.submitCredentials("not an email", PASSWORD, "en-IN")
        assertEquals(AccountFailure.INVALID_IDENTIFIER, viewModel.state.value.failure)

        viewModel.setMode(AccountMode.CREATE)
        viewModel.submitCredentials("tester@example.invalid", "short", "en-IN")
        assertEquals(AccountFailure.WEAK_PASSWORD, viewModel.state.value.failure)
        assertEquals(0, gateway.requests)
    }

    @Test
    fun createAccountVerifiesAndSignsIn() {
        val gateway = FakeGateway()
        val viewModel = AccountViewModel(gateway, dispatcher)
        viewModel.setMode(AccountMode.CREATE)

        viewModel.submitCredentials("Tester@Example.invalid", PASSWORD, "te-IN")
        var state = viewModel.state.value
        assertEquals(AccountStage.VERIFY, state.stage)
        assertEquals("te••••@example.invalid", state.pendingIdentifier)
        assertEquals(AccountIdentifier.Email("tester@example.invalid"), gateway.registered)
        assertEquals("te-IN", gateway.locale)

        viewModel.submitCode("12")
        assertEquals(AccountFailure.INVALID_CODE, viewModel.state.value.failure)

        viewModel.submitCode("1234")
        state = viewModel.state.value
        assertEquals(AccountStage.SIGNED_IN, state.stage)
        assertEquals(AccountNotice.CREATED, state.notice)
        assertEquals("tester@example.invalid", state.profile?.email)
        assertFalse(state.toString().contains(PASSWORD))
    }

    @Test
    fun expiredCodeReturnsToTheForm() {
        val gateway = FakeGateway(verifyResult = AccountResult.Failure(AccountFailure.CODE_EXPIRED))
        val viewModel = AccountViewModel(gateway, dispatcher)
        viewModel.setMode(AccountMode.CREATE)
        viewModel.submitCredentials("tester@example.invalid", PASSWORD, "en-IN")

        viewModel.submitCode("1234")

        assertEquals(AccountStage.SIGNED_OUT, viewModel.state.value.stage)
        assertEquals(AccountMode.SIGN_IN, viewModel.state.value.mode)
        assertEquals(AccountFailure.CODE_EXPIRED, viewModel.state.value.failure)
    }

    @Test
    fun storedSessionLoadsProfileAtStart() {
        val viewModel = AccountViewModel(FakeGateway(session = true), dispatcher)
        assertEquals(AccountStage.SIGNED_IN, viewModel.state.value.stage)
        assertNull(viewModel.state.value.notice)
    }

    @Test
    fun expiredStoredSessionSignsOut() {
        val gateway = FakeGateway(session = true, profileResult = AccountResult.Failure(AccountFailure.SESSION_EXPIRED))
        val viewModel = AccountViewModel(gateway, dispatcher)
        assertEquals(AccountStage.SIGNED_OUT, viewModel.state.value.stage)
        assertEquals(AccountFailure.SESSION_EXPIRED, viewModel.state.value.failure)
    }

    @Test
    fun offlineProfileKeepsTheSessionAndOffersRetry() {
        val gateway = FakeGateway(session = true, profileResult = AccountResult.Failure(AccountFailure.OFFLINE))
        val viewModel = AccountViewModel(gateway, dispatcher)
        assertEquals(AccountStage.SIGNED_IN, viewModel.state.value.stage)
        assertNull(viewModel.state.value.profile)

        gateway.profileResult = AccountResult.Success(PROFILE)
        viewModel.refreshProfile()
        assertEquals(PROFILE, viewModel.state.value.profile)
        assertNull(viewModel.state.value.failure)
    }

    @Test
    fun signOutAndDeletionReturnToSignIn() {
        val gateway = FakeGateway(session = true)
        val viewModel = AccountViewModel(gateway, dispatcher)

        gateway.deleteResult = AccountResult.Failure(AccountFailure.SERVER)
        viewModel.deleteAccount()
        assertEquals(AccountStage.SIGNED_IN, viewModel.state.value.stage)
        assertEquals(AccountFailure.SERVER, viewModel.state.value.failure)

        gateway.deleteResult = AccountResult.Success(Unit)
        viewModel.deleteAccount()
        assertEquals(AccountStage.SIGNED_OUT, viewModel.state.value.stage)
        assertEquals(AccountNotice.DELETED, viewModel.state.value.notice)
        assertNull(viewModel.state.value.profile)

        val other = AccountViewModel(FakeGateway(session = true), dispatcher)
        other.signOut()
        assertEquals(AccountNotice.SIGNED_OUT, other.state.value.notice)
        assertEquals(AccountStage.SIGNED_OUT, other.state.value.stage)
    }

    @Test
    fun unconfiguredBuildShowsUnavailable() {
        val viewModel = AccountViewModel(FakeGateway(configured = false), dispatcher)
        assertFalse(viewModel.state.value.configured)
        assertTrue(viewModel.state.value.stage == AccountStage.SIGNED_OUT)
    }

    @Test
    fun offlineModePausesTheAccountAndResumesTheSavedSession() {
        val gateway = FakeGateway(session = true)
        val offline = MutableStateFlow(true)
        val viewModel = AccountViewModel(gateway, dispatcher, offline)

        var state = viewModel.state.value
        assertTrue(state.offlineMode)
        assertEquals(AccountStage.SIGNED_OUT, state.stage)
        assertNull(state.profile)
        assertEquals(0, gateway.profileCalls)

        offline.value = false
        state = viewModel.state.value
        assertFalse(state.offlineMode)
        assertEquals(AccountStage.SIGNED_IN, state.stage)
        assertEquals(PROFILE, state.profile)
        assertEquals(1, gateway.profileCalls)
    }

    @Test
    fun turningOnOfflineModeDropsAPendingVerification() {
        val gateway = FakeGateway()
        val offline = MutableStateFlow(false)
        val viewModel = AccountViewModel(gateway, dispatcher, offline)
        viewModel.submitCredentials("tester@example.invalid", PASSWORD, "en-IN")
        assertEquals(AccountStage.VERIFY, viewModel.state.value.stage)

        offline.value = true
        val state = viewModel.state.value
        assertEquals(AccountStage.SIGNED_OUT, state.stage)
        assertNull(state.pendingIdentifier)
        // The dropped challenge cannot be submitted any more.
        viewModel.submitCode("1234")
        assertNull(viewModel.state.value.profile)
    }

    private class FakeGateway(
        override val isConfigured: Boolean = true,
        private val session: Boolean = false,
        var profileResult: AccountResult<AccountProfile> = AccountResult.Success(PROFILE),
        private val verifyResult: AccountResult<Unit> = AccountResult.Success(Unit),
        var deleteResult: AccountResult<Unit> = AccountResult.Success(Unit),
    ) : AccountGateway {
        constructor(configured: Boolean) : this(isConfigured = configured)

        var requests = 0
        var registered: AccountIdentifier? = null
        var locale: String? = null

        override fun hasSession() = session

        override suspend fun register(identifier: AccountIdentifier, password: String, locale: String):
            AccountResult<VerificationChallenge> {
            requests += 1
            registered = identifier
            this.locale = locale
            return AccountResult.Success(VerificationChallenge("c1"))
        }

        override suspend fun signIn(identifier: AccountIdentifier, password: String):
            AccountResult<VerificationChallenge> {
            requests += 1
            return AccountResult.Success(VerificationChallenge("c1"))
        }

        override suspend fun verify(challenge: VerificationChallenge, code: String) = verifyResult
        var profileCalls = 0

        override suspend fun profile(): AccountResult<AccountProfile> {
            profileCalls += 1
            return profileResult
        }
        override suspend fun signOut() = Unit
        override suspend fun deleteAccount() = deleteResult
    }

    private companion object {
        const val PASSWORD = "long-safe-password"
        val PROFILE = AccountProfile("tester@example.invalid", null, "en-IN")
    }
}
