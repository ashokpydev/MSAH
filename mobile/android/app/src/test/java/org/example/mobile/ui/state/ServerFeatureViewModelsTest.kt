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
import org.example.mobile.core.domain.alerts.AccountAlert
import org.example.mobile.core.domain.filescan.FileKind
import org.example.mobile.core.domain.filescan.FileScanReport
import org.example.mobile.core.domain.filescan.FileScanRules
import org.example.mobile.core.domain.filescan.FileScanVerdict
import org.example.mobile.core.domain.push.PushAlertType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServerFeatureViewModelsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val offline = MutableStateFlow(false)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun files(gateway: FakeGateway, locked: Boolean = false) =
        FileScanViewModel(gateway, offline, locked, dispatcher)

    private val picked = PickedFile("sample.apk", 3)

    @Test
    fun nothingIsReadOrSentWithoutConsent() {
        val gateway = FakeGateway()
        val viewModel = files(gateway)
        var reads = 0
        viewModel.scan(picked) { reads += 1; byteArrayOf(1, 2, 3) }
        assertEquals(0, reads)
        assertEquals(0, gateway.scans)
        assertNull(viewModel.state.value.report)
    }

    @Test
    fun consentedScanShowsTheReport() {
        val gateway = FakeGateway()
        val viewModel = files(gateway)
        viewModel.setConsent(true)
        viewModel.scan(picked) { byteArrayOf(1, 2, 3) }
        val state = viewModel.state.value
        assertEquals(1, gateway.scans)
        assertEquals(FileScanVerdict.UNKNOWN, state.report?.verdict)
        assertEquals(picked, state.picked)
        assertFalse(state.busy)
    }

    @Test
    fun oversizedFileIsRefusedBeforeReading() {
        val gateway = FakeGateway()
        val viewModel = files(gateway)
        viewModel.setConsent(true)
        var reads = 0
        viewModel.scan(PickedFile("big.apk", FileScanRules.MAX_BYTES + 1)) { reads += 1; ByteArray(1) }
        assertEquals(0, reads)
        assertEquals(AccountFailure.FILE_TOO_LARGE, viewModel.state.value.failure)
    }

    @Test
    fun unreadableFileIsReportedWithoutUploading() {
        val gateway = FakeGateway()
        val viewModel = files(gateway)
        viewModel.setConsent(true)
        viewModel.scan(picked) { null }
        assertEquals(AccountFailure.FILE_EMPTY, viewModel.state.value.failure)
        assertEquals(0, gateway.scans)
    }

    @Test
    fun accessReflectsBuildOfflineModeAndSignIn() {
        assertEquals(ServerAccess.UNAVAILABLE_IN_BUILD, files(FakeGateway(), locked = true).state.value.blocked)
        assertEquals(ServerAccess.UNAVAILABLE_IN_BUILD, files(FakeGateway(configured = false)).state.value.blocked)

        val gateway = FakeGateway(session = false)
        val viewModel = files(gateway)
        assertEquals(ServerAccess.SIGN_IN_REQUIRED, viewModel.state.value.blocked)
        gateway.session = true
        viewModel.refreshAccess()
        assertNull(viewModel.state.value.blocked)
        offline.value = true
        assertEquals(ServerAccess.OFFLINE_MODE, viewModel.state.value.blocked)

        viewModel.setConsent(true)
        viewModel.scan(picked) { byteArrayOf(1) }
        assertEquals(0, gateway.scans)
    }

    @Test
    fun alertsLoadWhenSignedIn() {
        val gateway = FakeGateway()
        val viewModel = AlertsViewModel(gateway, offline, false, dispatcher)
        viewModel.refresh()
        val state = viewModel.state.value
        assertTrue(state.loaded)
        assertEquals(listOf("a1"), state.alerts.map { it.id })
    }

    @Test
    fun alertsAreClearedAfterSignOut() {
        val gateway = FakeGateway()
        val viewModel = AlertsViewModel(gateway, offline, false, dispatcher)
        viewModel.refresh()
        gateway.session = false
        viewModel.refresh()
        val state = viewModel.state.value
        assertEquals(ServerAccess.SIGN_IN_REQUIRED, state.blocked)
        assertTrue(state.alerts.isEmpty())
        assertEquals(1, gateway.alertCalls)
    }

    @Test
    fun alertLoadFailureIsShownWithoutClaimingThereAreNone() {
        val gateway = FakeGateway()
        gateway.alertResult = AccountResult.Failure(AccountFailure.OFFLINE)
        val viewModel = AlertsViewModel(gateway, offline, false, dispatcher)
        viewModel.refresh()
        val state = viewModel.state.value
        assertEquals(AccountFailure.OFFLINE, state.failure)
        assertFalse(state.loaded)
    }

    private class FakeGateway(
        private val configured: Boolean = true,
        var session: Boolean = true,
    ) : AccountGateway {
        var scans = 0
        var alertCalls = 0
        var alertResult: AccountResult<List<AccountAlert>> =
            AccountResult.Success(listOf(AccountAlert("a1", PushAlertType.INCIDENT, null, read = false)))

        override val isConfigured: Boolean get() = configured
        override fun hasSession() = session
        override suspend fun register(identifier: AccountIdentifier, password: String, locale: String) =
            AccountResult.Success(VerificationChallenge("c"))
        override suspend fun signIn(identifier: AccountIdentifier, password: String) =
            AccountResult.Success(VerificationChallenge("c"))
        override suspend fun verify(challenge: VerificationChallenge, code: String) = AccountResult.Success(Unit)
        override suspend fun profile(): AccountResult<AccountProfile> =
            AccountResult.Success(AccountProfile(null, null, "en-IN"))
        override suspend fun signOut() = Unit
        override suspend fun deleteAccount() = AccountResult.Success(Unit)

        override suspend fun alerts(): AccountResult<List<AccountAlert>> {
            alertCalls += 1
            return alertResult
        }

        override suspend fun scanFile(content: ByteArray): AccountResult<FileScanReport> {
            scans += 1
            return AccountResult.Success(
                FileScanReport(
                    verdict = FileScanVerdict.UNKNOWN,
                    complete = true,
                    kind = FileKind.OTHER,
                    sizeBytes = content.size.toLong(),
                    sha256 = "",
                    findings = emptyList(),
                    packageName = null,
                    sensitivePermissions = emptyList(),
                ),
            )
        }
    }
}
