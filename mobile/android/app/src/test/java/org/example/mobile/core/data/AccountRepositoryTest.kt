package org.example.mobile.core.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.account.AccountIdentifier
import org.example.mobile.core.domain.account.AccountProfile
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.account.CodeDelivery
import org.example.mobile.core.domain.account.VerificationChallenge
import org.example.mobile.core.domain.filescan.FileKind
import org.example.mobile.core.domain.filescan.FileScanFinding
import org.example.mobile.core.domain.filescan.FileScanRules
import org.example.mobile.core.domain.filescan.FileScanVerdict
import org.example.mobile.core.domain.push.PushAlertType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class AccountRepositoryTest {
    private val email = AccountIdentifier.Email("tester@example.invalid")

    @Test
    fun registerVerifyStoresRefreshTokenAndUsesAccessToken() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = BackendAccountRepository(api, tokens)

        val challenge = repository.register(email, PASSWORD, "te-IN")
        assertEquals(AccountResult.Success(VerificationChallenge("c1")), challenge)
        assertEquals("tester@example.invalid", api.lastRegister?.email)
        assertNull(api.lastRegister?.phone)
        assertEquals("te-IN", api.lastRegister?.locale)

        assertEquals(AccountResult.Success(Unit), repository.verify(VerificationChallenge("c1"), "1234"))
        assertEquals("R1", tokens.token)
        assertTrue(repository.hasSession())

        val profile = repository.profile()
        assertEquals(AccountResult.Success(AccountProfile("tester@example.invalid", null, "en-IN")), profile)
        assertEquals(listOf("Bearer A1"), api.profileHeaders)
    }

    @Test
    fun phoneIdentifiersAreSentAsPhone() = runTest {
        val api = FakeApi()
        BackendAccountRepository(api, MemoryTokens())
            .register(AccountIdentifier.Phone("+919876543210"), PASSWORD, "en-IN")
        assertNull(api.lastRegister?.email)
        assertEquals("+919876543210", api.lastRegister?.phone)
    }

    @Test
    fun serverErrorsMapToSpecificFailures() = runTest {
        val api = FakeApi()
        val repository = BackendAccountRepository(api, MemoryTokens())

        api.registerError = httpError(409)
        assertEquals(failure(AccountFailure.ALREADY_EXISTS), repository.register(email, PASSWORD, "en-IN"))
        api.loginError = httpError(401)
        assertEquals(failure(AccountFailure.INVALID_CREDENTIALS), repository.signIn(email, PASSWORD))
        api.verifyError = httpError(422)
        assertEquals(failure(AccountFailure.INVALID_CODE), repository.verify(VerificationChallenge("c"), "0000"))
        api.verifyError = httpError(404)
        assertEquals(failure(AccountFailure.CODE_EXPIRED), repository.verify(VerificationChallenge("c"), "1234"))
        api.loginError = IOException("offline")
        assertEquals(failure(AccountFailure.OFFLINE), repository.signIn(email, PASSWORD))
        api.loginError = httpError(503)
        assertEquals(failure(AccountFailure.SERVER), repository.signIn(email, PASSWORD))
    }

    @Test
    fun expiredAccessTokenIsRefreshedOnceAndRetried() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = signedIn(api, tokens)
        api.rejectAccess += "A1"

        val profile = repository.profile()

        assertTrue(profile is AccountResult.Success)
        assertEquals(listOf("Bearer A1", "Bearer A2"), api.profileHeaders)
        assertEquals(listOf("R1"), api.refreshCalls)
        assertEquals("R2", tokens.token)
    }

    @Test
    fun rejectedRefreshEndsTheSession() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = signedIn(api, tokens)
        api.rejectAccess += "A1"
        api.refreshError = httpError(401)

        assertEquals(failure(AccountFailure.SESSION_EXPIRED), repository.profile())
        assertNull(tokens.token)
        assertFalse(repository.hasSession())
    }

    @Test
    fun offlineRefreshKeepsTheSession() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = signedIn(api, tokens)
        api.rejectAccess += "A1"
        api.refreshError = IOException("offline")

        assertEquals(failure(AccountFailure.OFFLINE), repository.profile())
        assertEquals("R1", tokens.token)
    }

    @Test
    fun storedSessionRefreshesAfterAppRestart() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens().apply { token = "R1" }
        val repository = BackendAccountRepository(api, tokens)

        assertTrue(repository.profile() is AccountResult.Success)
        assertEquals(listOf("R1"), api.refreshCalls)
        assertEquals(listOf("Bearer A2"), api.profileHeaders)
    }

    @Test
    fun concurrentCallsShareOneRefresh() = runTest {
        val api = FakeApi(refreshDelayMs = 50)
        val tokens = MemoryTokens().apply { token = "R1" }
        val repository = BackendAccountRepository(api, tokens)

        val results = List(3) { async { repository.profile() } }.awaitAll()

        assertTrue(results.all { it is AccountResult.Success })
        assertEquals(listOf("R1"), api.refreshCalls)
    }

    @Test
    fun signOutClearsLocallyEvenWhenServerIsUnreachable() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = signedIn(api, tokens)
        api.logoutError = IOException("offline")

        repository.signOut()

        assertEquals(listOf("R1"), api.logoutCalls)
        assertNull(tokens.token)
        assertFalse(repository.hasSession())
    }

    @Test
    fun deletionClearsSessionOnlyWhenTheServerConfirms() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        val repository = signedIn(api, tokens)

        api.deleteCode = 503
        assertEquals(failure(AccountFailure.SERVER), repository.deleteAccount())
        assertEquals("R1", tokens.token)

        api.deleteCode = 202
        assertEquals(AccountResult.Success(Unit), repository.deleteAccount())
        assertNull(tokens.token)
    }

    @Test
    fun withoutBackendEverythingReportsNotConfigured() = runTest {
        val tokens = MemoryTokens().apply { token = "stale" }
        val repository = BackendAccountRepository(null, tokens)

        assertFalse(repository.isConfigured)
        assertFalse(repository.hasSession())
        assertEquals(failure(AccountFailure.NOT_CONFIGURED), repository.signIn(email, PASSWORD))
        assertEquals(failure(AccountFailure.NOT_CONFIGURED), repository.profile())
    }

    @Test
    fun offlineModeSendsNothingAndSignOutStaysOnThePhone() = runTest {
        val api = FakeApi()
        val tokens = MemoryTokens()
        var offline = false
        val repository = BackendAccountRepository(api, tokens) { offline }
        repository.signIn(email, PASSWORD)
        repository.verify(VerificationChallenge("c1"), "1234")
        assertEquals("R1", tokens.token)

        offline = true
        val paused = failure(AccountFailure.OFFLINE_MODE)
        assertEquals(paused, repository.register(email, PASSWORD, "en-IN"))
        assertEquals(paused, repository.signIn(email, PASSWORD))
        assertEquals(paused, repository.profile())
        assertEquals(paused, repository.deleteAccount())
        assertNull(api.lastRegister)
        assertTrue(api.profileHeaders.isEmpty())
        assertTrue(api.refreshCalls.isEmpty())
        // The saved sign-in survives offline use and is still there to resume later.
        assertTrue(repository.hasSession())

        repository.signOut()
        assertTrue(api.logoutCalls.isEmpty())
        assertNull(tokens.token)
    }

    private suspend fun signedIn(
        api: FakeApi,
        tokens: MemoryTokens,
        uploads: UploadApi? = null,
    ): BackendAccountRepository {
        val repository = BackendAccountRepository(api, tokens, uploads = uploads)
        repository.signIn(email, PASSWORD)
        repository.verify(VerificationChallenge("c1"), "1234")
        return repository
    }

    private fun failure(reason: AccountFailure) = AccountResult.Failure(reason)

    private class MemoryTokens : SessionTokenStore {
        var token: String? = null
        override fun refreshToken() = token
        override fun saveRefreshToken(token: String) {
            this.token = token
        }
        override fun clear() {
            token = null
        }
    }

    private class FakeApi(private val refreshDelayMs: Long = 0) : BackendApi {
        var registerError: Exception? = null
        var loginError: Exception? = null
        var verifyError: Exception? = null
        var refreshError: Exception? = null
        var logoutError: Exception? = null
        var deleteCode = 202
        var delivery: String? = null
        val pushCalls = mutableListOf<String>()
        var lastRegister: RegisterRequest? = null
        val rejectAccess = mutableSetOf<String>()
        val profileHeaders = mutableListOf<String>()
        val refreshCalls = mutableListOf<String>()
        val logoutCalls = mutableListOf<String>()
        private var generation = 1

        override suspend fun analyzeMessage(locale: String, request: MessageAnalysisRequest) = error("unused")
        override suspend fun analyzeUrl(locale: String, request: UrlAnalysisRequest) = error("unused")

        override suspend fun register(request: RegisterRequest): LoginChallengeResponse {
            registerError?.let { throw it }
            lastRegister = request
            return LoginChallengeResponse("c1", "verification_required", delivery)
        }

        override suspend fun login(request: LoginRequest): LoginChallengeResponse {
            loginError?.let { throw it }
            return LoginChallengeResponse("c1", "verification_required")
        }

        override suspend fun verify(request: VerifyRequest): TokenResponse {
            verifyError?.let { throw it }
            return TokenResponse("A$generation", "R$generation", "bearer")
        }

        override suspend fun refresh(request: RefreshRequest): TokenResponse {
            if (refreshDelayMs > 0) delay(refreshDelayMs)
            refreshError?.let { throw it }
            refreshCalls += request.refreshToken
            generation += 1
            return TokenResponse("A$generation", "R$generation", "bearer")
        }

        override suspend fun logout(request: RefreshRequest): Response<Unit> {
            logoutCalls += request.refreshToken
            logoutError?.let { throw it }
            return Response.success(204, Unit)
        }

        override suspend fun profile(authorization: String): ProfileResponse {
            profileHeaders += authorization
            if (authorization.removePrefix("Bearer ") in rejectAccess) throw httpError(401)
            return ProfileResponse("id", "tester@example.invalid", null, "en-IN", "active")
        }

        override suspend fun deleteAccount(authorization: String): Response<Unit> =
            if (deleteCode in 200..299) Response.success(deleteCode, Unit)
            else Response.error(deleteCode, "".toResponseBody(null))

        override suspend fun registerPush(authorization: String, request: PushEndpointRequest): Response<Unit> {
            pushCalls += "register $authorization ${request.endpoint}"
            return Response.success(201, Unit)
        }

        override suspend fun unregisterPush(authorization: String, endpoint: String?): Response<Unit> {
            pushCalls += "unregister $authorization $endpoint"
            return Response.success(204, Unit)
        }

        var notificationItems = listOf<NotificationItem>()

        override suspend fun notifications(authorization: String): NotificationListResponse {
            if (authorization.removePrefix("Bearer ") in rejectAccess) throw httpError(401)
            return NotificationListResponse(notificationItems)
        }
    }

    private class FakeUploads : UploadApi {
        var error: Throwable? = null
        var calls = 0
        var lastConsent: String? = null
        var lastFileName: String? = null
        var lastBytes = 0L
        var response = FileScanResponse(
            verdict = "suspicious",
            status = "completed",
            sha256 = "ab".repeat(32),
            size = 3,
            fileType = "apk",
            findings = listOf(
                FileScanFindingResponse("apk_manifest", "sms_read_and_send"),
                FileScanFindingResponse("yara", null),
            ),
            packageName = "org.example.sample",
            sensitivePermissions = listOf("android.permission.READ_SMS"),
        )

        override suspend fun scanFile(
            authorization: String,
            file: okhttp3.MultipartBody.Part,
            consent: okhttp3.RequestBody,
        ): FileScanResponse {
            calls += 1
            error?.let { throw it }
            val buffer = okio.Buffer()
            consent.writeTo(buffer)
            lastConsent = buffer.readUtf8()
            lastFileName = file.headers?.get("Content-Disposition")
            lastBytes = file.body.contentLength()
            return response
        }
    }

    @Test
    fun alertsAreMappedAndSortedNewestFirst() = runTest {
        val api = FakeApi()
        val repository = signedIn(api, MemoryTokens())
        api.notificationItems = listOf(
            NotificationItem("1", "incident", null, "2026-01-01T10:00:00Z"),
            NotificationItem("2", "investigation", "2026-01-02T00:00:00Z", "2026-01-02T10:00:00Z"),
            NotificationItem("3", "something_new", null, "not a time"),
        )
        val alerts = (repository.alerts() as AccountResult.Success).value
        assertEquals(listOf("2", "1", "3"), alerts.map { it.id })
        assertEquals(PushAlertType.INVESTIGATION, alerts[0].type)
        assertTrue(alerts[0].read)
        assertFalse(alerts[1].read)
        assertEquals(PushAlertType.SECURITY_ALERT, alerts[2].type)
        assertNull(alerts[2].createdAt)
    }

    @Test
    fun fileScanSendsConsentAndNoFileName() = runTest {
        val uploads = FakeUploads()
        val repository = signedIn(FakeApi(), MemoryTokens(), uploads)
        val report = (repository.scanFile(byteArrayOf(1, 2, 3)) as AccountResult.Success).value
        assertEquals("true", uploads.lastConsent)
        assertEquals(3L, uploads.lastBytes)
        assertEquals("form-data; name=\"file\"; filename=\"upload.bin\"", uploads.lastFileName)
        assertEquals(FileScanVerdict.SUSPICIOUS, report.verdict)
        assertTrue(report.complete)
        assertEquals(FileKind.APK, report.kind)
        // Findings without a name are dropped rather than shown blank.
        assertEquals(listOf(FileScanFinding("apk_manifest", "sms_read_and_send")), report.findings)
    }

    @Test
    fun fileScanRejectsEmptyAndOversizedFilesWithoutUploading() = runTest {
        val uploads = FakeUploads()
        val repository = signedIn(FakeApi(), MemoryTokens(), uploads)
        assertEquals(failure(AccountFailure.FILE_EMPTY), repository.scanFile(ByteArray(0)))
        assertEquals(
            failure(AccountFailure.FILE_TOO_LARGE),
            repository.scanFile(ByteArray(FileScanRules.MAX_BYTES.toInt() + 1)),
        )
        assertEquals(0, uploads.calls)
    }

    @Test
    fun fileScanErrorsMapToSpecificFailures() = runTest {
        val uploads = FakeUploads()
        val repository = signedIn(FakeApi(), MemoryTokens(), uploads)
        val cases = mapOf(
            413 to AccountFailure.FILE_TOO_LARGE,
            422 to AccountFailure.FILE_EMPTY,
            429 to AccountFailure.RATE_LIMITED,
            503 to AccountFailure.UNAVAILABLE,
            500 to AccountFailure.SERVER,
        )
        cases.forEach { (code, expected) ->
            uploads.error = httpError(code)
            assertEquals("HTTP $code", failure(expected), repository.scanFile(byteArrayOf(1)))
        }
        uploads.error = IOException("offline")
        assertEquals(failure(AccountFailure.OFFLINE), repository.scanFile(byteArrayOf(1)))
    }

    @Test
    fun fileScanWithoutUploadClientIsNotConfigured() = runTest {
        val repository = signedIn(FakeApi(), MemoryTokens())
        assertEquals(failure(AccountFailure.NOT_CONFIGURED), repository.scanFile(byteArrayOf(1)))
    }

    @Test
    fun unknownVerdictAndIncompleteStatusAreNeverReportedAsSafe() = runTest {
        val uploads = FakeUploads()
        uploads.response = uploads.response.copy(verdict = "clean", status = "incomplete", findings = null)
        val repository = signedIn(FakeApi(), MemoryTokens(), uploads)
        val report = (repository.scanFile(byteArrayOf(1)) as AccountResult.Success).value
        assertEquals(FileScanVerdict.UNKNOWN, report.verdict)
        assertFalse(report.complete)
    }

    @Test
    fun codeDeliveryIsReadFromTheChallenge() = runTest {
        val api = FakeApi()
        val repository = BackendAccountRepository(api, MemoryTokens())
        api.delivery = "email"
        assertEquals(
            AccountResult.Success(VerificationChallenge("c1", CodeDelivery.EMAIL)),
            repository.register(email, PASSWORD, "en-IN"),
        )
        api.delivery = "fixed_development_code"
        assertEquals(
            CodeDelivery.DEVELOPMENT_CODE,
            (repository.register(email, PASSWORD, "en-IN") as AccountResult.Success).value.delivery,
        )
        api.delivery = "carrier_pigeon"
        assertEquals(
            CodeDelivery.UNKNOWN,
            (repository.register(email, PASSWORD, "en-IN") as AccountResult.Success).value.delivery,
        )
    }

    @Test
    fun undeliverableCodeIsDistinguishedFromOtherServerErrors() = runTest {
        val api = FakeApi()
        val repository = BackendAccountRepository(api, MemoryTokens())
        api.registerError = HttpException(
            Response.error<Any>(
                503,
                """{"error":{"code":"CODE_DELIVERY_UNAVAILABLE","message":"x","request_id":"r"}}"""
                    .toResponseBody(null),
            ),
        )
        assertEquals(failure(AccountFailure.CODE_NOT_DELIVERED), repository.register(email, PASSWORD, "en-IN"))
        api.loginError = HttpException(
            Response.error<Any>(
                503,
                """{"error":{"code":"STORAGE_UNAVAILABLE","message":"x","request_id":"r"}}"""
                    .toResponseBody(null),
            ),
        )
        assertEquals(failure(AccountFailure.SERVER), repository.signIn(email, PASSWORD))
    }

    @Test
    fun pushEndpointCallsUseTheSignedInSession() = runTest {
        val api = FakeApi()
        val repository = signedIn(api, MemoryTokens())
        assertEquals(AccountResult.Success(Unit), repository.registerPushEndpoint("http://push.example/up1"))
        assertEquals(AccountResult.Success(Unit), repository.unregisterPushEndpoint(null))
        assertEquals(
            listOf("register Bearer A1 http://push.example/up1", "unregister Bearer A1 null"),
            api.pushCalls,
        )
    }

    @Test
    fun pushEndpointNeedsASession() = runTest {
        val repository = BackendAccountRepository(FakeApi(), MemoryTokens())
        assertEquals(
            failure(AccountFailure.SESSION_EXPIRED),
            repository.registerPushEndpoint("http://push.example/up1"),
        )
    }

    private companion object {
        const val PASSWORD = "long-safe-password"

        fun httpError(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody(null)))
    }
}
