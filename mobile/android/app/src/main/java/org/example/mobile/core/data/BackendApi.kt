package org.example.mobile.core.data

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

data class MessageAnalysisRequest(
    val text: String,
    val locale: String = "en-IN",
)

data class UrlAnalysisRequest(
    val url: String,
    val locale: String = "en-IN",
)

data class AssessmentEvidence(
    val id: String,
    val kind: String,
    val finding: String,
    val sourceId: String,
)

data class AssessmentResponse(
    val requestId: String,
    val status: String,
    val riskLevel: String,
    val riskScore: Int?,
    val confidence: Float?,
    val evidence: List<AssessmentEvidence>,
    val actions: List<String>,
)

data class LoginRequest(
    val identifier: String,
    val password: String,
)

data class LoginChallengeResponse(
    val challengeId: String,
    val status: String,
    /** "email" or "fixed_development_code"; absent on older servers. */
    val delivery: String? = null,
)

data class VerifyRequest(
    val challengeId: String,
    val otp: String,
)

data class RegisterRequest(
    val email: String?,
    val phone: String?,
    val password: String,
    val locale: String,
)

data class RefreshRequest(val refreshToken: String)

data class PushEndpointRequest(val endpoint: String)

data class NotificationItem(
    val id: String,
    val type: String?,
    val readAt: String?,
    val createdAt: String?,
)

data class NotificationListResponse(val items: List<NotificationItem>)

data class FileScanFindingResponse(
    val source: String?,
    val finding: String?,
)

data class FileScanResponse(
    val verdict: String?,
    val status: String?,
    val sha256: String?,
    val size: Long?,
    val fileType: String?,
    val findings: List<FileScanFindingResponse>?,
    val packageName: String?,
    val sensitivePermissions: List<String>?,
)

data class ProfileResponse(
    val id: String,
    val email: String?,
    val phone: String?,
    val locale: String,
    val status: String,
)

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
)

interface BackendApi {
    @POST("/api/v1/messages/analyse")
    suspend fun analyzeMessage(
        @Header("Accept-Language") locale: String,
        @Body request: MessageAnalysisRequest,
    ): AssessmentResponse

    @POST("/api/v1/urls/analyse")
    suspend fun analyzeUrl(
        @Header("Accept-Language") locale: String,
        @Body request: UrlAnalysisRequest,
    ): AssessmentResponse

    @POST("/api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): LoginChallengeResponse

    @POST("/api/v1/auth/verify")
    suspend fun verify(@Body request: VerifyRequest): TokenResponse

    @POST("/api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): LoginChallengeResponse

    @POST("/api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): TokenResponse

    @POST("/api/v1/auth/logout")
    suspend fun logout(@Body request: RefreshRequest): Response<Unit>

    @GET("/api/v1/users/me")
    suspend fun profile(@Header("Authorization") authorization: String): ProfileResponse

    @DELETE("/api/v1/users/me")
    suspend fun deleteAccount(@Header("Authorization") authorization: String): Response<Unit>

    @POST("/api/v1/push/endpoints")
    suspend fun registerPush(
        @Header("Authorization") authorization: String,
        @Body request: PushEndpointRequest,
    ): Response<Unit>

    @DELETE("/api/v1/push/endpoints")
    suspend fun unregisterPush(
        @Header("Authorization") authorization: String,
        @Query("endpoint") endpoint: String?,
    ): Response<Unit>

    @GET("/api/v1/notifications")
    suspend fun notifications(@Header("Authorization") authorization: String): NotificationListResponse
}

/** Uploads use their own client with longer timeouts than ordinary requests. */
interface UploadApi {
    @Multipart
    @POST("/api/v1/files/scan")
    suspend fun scanFile(
        @Header("Authorization") authorization: String,
        @Part file: MultipartBody.Part,
        @Part("consent") consent: RequestBody,
    ): FileScanResponse
}
