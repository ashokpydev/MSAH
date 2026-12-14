package org.example.mobile.core.data

import kotlinx.coroutines.runBlocking
import org.example.mobile.core.domain.ManualPreviewStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

class BackendDataSourceTest {
    @Test
    fun unknownAndIncompleteAssessmentsNeverBecomeLowRisk() {
        val source = BackendDataSource(OfflineApi)
        for ((status, risk) in listOf(
            "completed" to "unknown", "completed" to "unexpected",
            "queued" to "low", "unavailable" to "low", "" to "",
        )) {
            val result = source.mapAssessment(AssessmentResponse(
                requestId = "synthetic", status = status, riskLevel = risk,
                riskScore = null, confidence = null, evidence = emptyList(), actions = emptyList(),
            ))
            assertEquals(ManualPreviewStatus.REPUTATION_UNKNOWN, result.status)
            assertEquals(org.example.mobile.core.domain.ManualPreviewCopy.BACKEND_UNKNOWN_TITLE, result.title)
            assertEquals(org.example.mobile.core.domain.ManualPreviewCopy.BACKEND_UNKNOWN_SUMMARY, result.summary)
        }
    }

    @Test
    fun offlineBackendReturnsAUsableFallbackOutcome() = runBlocking {
        val dataSource = BackendDataSource(OfflineApi)

        val outcome = dataSource.analyzeUrl("https://example.com", "en-IN")

        assertTrue(outcome is BackendOutcome.Offline)
        assertTrue((outcome as BackendOutcome.Offline).message.contains("Use the local preview"))
    }

    @Test
    fun rejectedBackendResponseIsMappedWithoutRawContent() = runBlocking {
        val dataSource = BackendDataSource(RejectedApi)

        val outcome = dataSource.analyzeMessage("test", "en-IN")

        assertTrue(outcome is BackendOutcome.Rejected)
        assertTrue((outcome as BackendOutcome.Rejected).message.contains("rejected"))
    }

    @Test
    fun assessmentResponseMapsUnknownAndHighRiskStatuses() {
        val unknown = AssessmentResponse(
            requestId = "request-1",
            status = "completed",
            riskLevel = "unknown",
            riskScore = null,
            confidence = null,
            evidence = emptyList(),
            actions = emptyList(),
        )
        val high = unknown.copy(riskLevel = "high", actions = listOf("Never share your OTP"))

        val dataSource = BackendDataSource(OfflineApi)
        assertEquals(
            ManualPreviewStatus.REPUTATION_UNKNOWN,
            unknown.toBackendManualPreview(dataSource).status,
        )
        assertEquals(
            ManualPreviewStatus.NEEDS_REVIEW,
            high.toBackendManualPreview(dataSource).status,
        )
    }

    private fun AssessmentResponse.toBackendManualPreview(dataSource: BackendDataSource) =
        dataSource.mapAssessment(this)

    private object OfflineApi : BackendApi {
        override suspend fun analyzeMessage(locale: String, request: MessageAnalysisRequest) =
            throw IOException("offline")

        override suspend fun analyzeUrl(locale: String, request: UrlAnalysisRequest) =
            throw IOException("offline")

        override suspend fun login(request: LoginRequest): LoginChallengeResponse =
            throw IOException("offline")

        override suspend fun verify(request: VerifyRequest): TokenResponse =
            throw IOException("offline")
        override suspend fun register(request: RegisterRequest): LoginChallengeResponse =
            throw IOException("offline")

        override suspend fun refresh(request: RefreshRequest): TokenResponse =
            throw IOException("offline")

        override suspend fun logout(request: RefreshRequest): Response<Unit> =
            throw IOException("offline")

        override suspend fun profile(authorization: String): ProfileResponse =
            throw IOException("offline")

        override suspend fun deleteAccount(authorization: String): Response<Unit> =
            throw IOException("offline")

        override suspend fun registerPush(authorization: String, request: PushEndpointRequest): Response<Unit> =
            throw IOException("offline")

        override suspend fun unregisterPush(authorization: String, endpoint: String?): Response<Unit> =
            throw IOException("offline")

        override suspend fun notifications(authorization: String): NotificationListResponse =
            throw IOException("offline")
    }

    private object RejectedApi : BackendApi {
        override suspend fun analyzeMessage(locale: String, request: MessageAnalysisRequest): AssessmentResponse =
            throw HttpException(
                Response.error<AssessmentResponse>(
                    400,
                    "raw-sensitive-response".toResponseBody("text/plain".toMediaType()),
                ),
            )

        override suspend fun analyzeUrl(locale: String, request: UrlAnalysisRequest): AssessmentResponse =
            throw IOException("offline")

        override suspend fun login(request: LoginRequest): LoginChallengeResponse =
            throw IOException("offline")

        override suspend fun verify(request: VerifyRequest): TokenResponse =
            throw IOException("offline")
        override suspend fun register(request: RegisterRequest): LoginChallengeResponse =
            throw IOException("offline")

        override suspend fun refresh(request: RefreshRequest): TokenResponse =
            throw IOException("offline")

        override suspend fun logout(request: RefreshRequest): Response<Unit> =
            throw IOException("offline")

        override suspend fun profile(authorization: String): ProfileResponse =
            throw IOException("offline")

        override suspend fun deleteAccount(authorization: String): Response<Unit> =
            throw IOException("offline")

        override suspend fun registerPush(authorization: String, request: PushEndpointRequest): Response<Unit> =
            throw IOException("offline")

        override suspend fun unregisterPush(authorization: String, endpoint: String?): Response<Unit> =
            throw IOException("offline")

        override suspend fun notifications(authorization: String): NotificationListResponse =
            throw IOException("offline")
    }
}
