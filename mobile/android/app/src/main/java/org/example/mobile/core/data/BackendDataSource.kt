package org.example.mobile.core.data

import org.example.mobile.core.domain.ManualPreview
import org.example.mobile.core.domain.ManualPreviewCopy
import org.example.mobile.core.domain.ManualPreviewStatus
import retrofit2.HttpException
import java.io.IOException

sealed interface BackendOutcome<out T> {
    data class Success<T>(val value: T) : BackendOutcome<T>
    data class Offline(val message: String) : BackendOutcome<Nothing>
    data class Rejected(val message: String) : BackendOutcome<Nothing>
}

class BackendDataSource(private val api: BackendApi) {
    suspend fun analyzeMessage(text: String, locale: String): BackendOutcome<AssessmentResponse> =
        execute { api.analyzeMessage(locale, MessageAnalysisRequest(text, locale)) }

    suspend fun analyzeUrl(url: String, locale: String): BackendOutcome<AssessmentResponse> =
        execute { api.analyzeUrl(locale, UrlAnalysisRequest(url, locale)) }

    suspend fun login(identifier: String, password: String): BackendOutcome<LoginChallengeResponse> =
        execute { api.login(LoginRequest(identifier, password)) }

    suspend fun verify(challengeId: String, otp: String): BackendOutcome<TokenResponse> =
        execute { api.verify(VerifyRequest(challengeId, otp)) }

    fun mapAssessment(response: AssessmentResponse): ManualPreview =
        response.toManualPreview()

    private fun AssessmentResponse.toManualPreview(): ManualPreview {
        val status = if (this.status != "completed") {
            ManualPreviewStatus.REPUTATION_UNKNOWN
        } else when (riskLevel.lowercase()) {
            "high", "critical" -> ManualPreviewStatus.NEEDS_REVIEW
            "moderate" -> ManualPreviewStatus.NEEDS_REVIEW
            "unknown" -> ManualPreviewStatus.REPUTATION_UNKNOWN
            "low" -> ManualPreviewStatus.NO_OBVIOUS_INDICATORS
            else -> ManualPreviewStatus.REPUTATION_UNKNOWN
        }
        return ManualPreview(
            status = status,
            title = when (status) {
                ManualPreviewStatus.NEEDS_REVIEW -> ManualPreviewCopy.NEEDS_REVIEW_TITLE
                ManualPreviewStatus.REPUTATION_UNKNOWN -> ManualPreviewCopy.BACKEND_UNKNOWN_TITLE
                else -> ManualPreviewCopy.NO_INDICATORS_TITLE
            },
            summary = if (status == ManualPreviewStatus.REPUTATION_UNKNOWN) {
                ManualPreviewCopy.BACKEND_UNKNOWN_SUMMARY
            } else ManualPreviewCopy.NO_MATCH_IS_NOT_SAFE,
            actions = actions.mapNotNull(::actionCopy),
        )
    }

    private fun actionCopy(value: String): ManualPreviewCopy? = when {
        value.contains("otp", ignoreCase = true) ||
            value.contains("pin", ignoreCase = true) ||
            value.contains("password", ignoreCase = true) -> ManualPreviewCopy.NEVER_SHARE_CREDENTIALS
        value.contains("verify", ignoreCase = true) ||
            value.contains("confirm", ignoreCase = true) -> ManualPreviewCopy.VERIFY_INDEPENDENT_CHANNEL
        else -> null
    }

    private suspend fun <T> execute(block: suspend () -> T): BackendOutcome<T> =
        try {
            BackendOutcome.Success(block())
        } catch (exception: HttpException) {
            BackendOutcome.Rejected(
                if (exception.code() in 400..499) {
                    "The request was rejected. Check the input and try again."
                } else {
                    "The backend service returned an unavailable response."
                },
            )
        } catch (_: IOException) {
            BackendOutcome.Offline(
                "Backend unavailable. Use the local preview or try again later.",
            )
        }
}
