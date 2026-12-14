package org.example.mobile.core.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.account.AccountGateway
import org.example.mobile.core.domain.account.AccountIdentifier
import org.example.mobile.core.domain.account.AccountProfile
import org.example.mobile.core.domain.account.AccountResult
import org.example.mobile.core.domain.account.CodeDelivery
import org.example.mobile.core.domain.account.VerificationChallenge
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Where the long-lived refresh token is kept. The short-lived access token stays in memory. */
interface SessionTokenStore {
    fun refreshToken(): String?
    fun saveRefreshToken(token: String)
    fun clear()
}

class SecureSessionTokenStore(context: Context) : SessionTokenStore {
    private val store = SecureStore(context, "account_session")

    override fun refreshToken(): String? = store.getString(KEY)

    override fun saveRefreshToken(token: String) = store.putString(KEY, token)

    override fun clear() = store.clear()

    private companion object {
        const val KEY = "refresh_token"
    }
}

/**
 * Account access through the backend gateway. [api] is null in builds that have no
 * backend configured; every call then reports [AccountFailure.NOT_CONFIGURED].
 * While [offlineMode] returns true every call fails with [AccountFailure.OFFLINE_MODE]
 * before any network request; sign-out then only ends the session on this phone.
 * Passwords and tokens are never logged or kept beyond this class.
 */
class BackendAccountRepository(
    private val api: BackendApi?,
    private val tokens: SessionTokenStore,
    private val offlineMode: () -> Boolean = { false },
) : AccountGateway {
    @Volatile
    private var accessToken: String? = null
    private val refreshLock = Mutex()

    override val isConfigured: Boolean get() = api != null

    override fun hasSession(): Boolean = api != null && tokens.refreshToken() != null

    override suspend fun register(
        identifier: AccountIdentifier,
        password: String,
        locale: String,
    ): AccountResult<VerificationChallenge> = call(::registerFailure) {
        val request = RegisterRequest(
            email = (identifier as? AccountIdentifier.Email)?.value,
            phone = (identifier as? AccountIdentifier.Phone)?.value,
            password = password,
            locale = locale,
        )
        it.register(request).toChallenge()
    }

    override suspend fun signIn(
        identifier: AccountIdentifier,
        password: String,
    ): AccountResult<VerificationChallenge> = call(::signInFailure) {
        it.login(LoginRequest(identifier.value, password)).toChallenge()
    }

    override suspend fun verify(challenge: VerificationChallenge, code: String): AccountResult<Unit> =
        call(::verifyFailure) { saveSession(it.verify(VerifyRequest(challenge.id, code))) }

    override suspend fun profile(): AccountResult<AccountProfile> = authorized { api, bearer ->
        val response = api.profile(bearer)
        AccountProfile(email = response.email, phone = response.phone, locale = response.locale)
    }

    override suspend fun signOut() {
        val refresh = tokens.refreshToken()
        if (api != null && refresh != null) {
            // Best effort: the local session ends even if the server cannot be reached.
            call({ AccountFailure.SERVER }) { it.logout(RefreshRequest(refresh)).requireSuccess() }
        }
        clearSession()
    }

    override suspend fun deleteAccount(): AccountResult<Unit> {
        val result = authorized { api, bearer -> api.deleteAccount(bearer).requireSuccess() }
        if (result is AccountResult.Success) clearSession()
        return result
    }

    override suspend fun registerPushEndpoint(endpoint: String): AccountResult<Unit> =
        authorized { api, bearer -> api.registerPush(bearer, PushEndpointRequest(endpoint)).requireSuccess() }

    override suspend fun unregisterPushEndpoint(endpoint: String?): AccountResult<Unit> =
        authorized { api, bearer -> api.unregisterPush(bearer, endpoint).requireSuccess() }

    private fun saveSession(response: TokenResponse) {
        tokens.saveRefreshToken(response.refreshToken)
        accessToken = response.accessToken
    }

    private fun clearSession() {
        accessToken = null
        tokens.clear()
    }

    /** Runs [block] with a bearer token, refreshing it once if the server rejects it. */
    private suspend fun <T> authorized(block: suspend (BackendApi, String) -> T): AccountResult<T> {
        if (api == null) return AccountResult.Failure(AccountFailure.NOT_CONFIGURED)
        val current = accessToken
        if (current != null) {
            val first = call(::authorizedFailure) { block(it, bearer(current)) }
            if (!(first is AccountResult.Failure && first.reason == AccountFailure.SESSION_EXPIRED)) {
                return first
            }
        }
        val fresh = when (val refreshed = refreshAccess(stale = current)) {
            is AccountResult.Failure -> return refreshed
            is AccountResult.Success -> refreshed.value
        }
        val second = call(::authorizedFailure) { block(it, bearer(fresh)) }
        if (second is AccountResult.Failure && second.reason == AccountFailure.SESSION_EXPIRED) {
            clearSession()
        }
        return second
    }

    private suspend fun refreshAccess(stale: String?): AccountResult<String> = refreshLock.withLock {
        // Another caller may have refreshed while this one waited; reuse its token rather
        // than presenting the already-rotated refresh token (which the server treats as reuse).
        accessToken?.takeIf { it != stale }?.let { return@withLock AccountResult.Success(it) }
        val refresh = tokens.refreshToken()
            ?: return@withLock AccountResult.Failure(AccountFailure.SESSION_EXPIRED)
        when (val result = call(::refreshFailure) { it.refresh(RefreshRequest(refresh)) }) {
            is AccountResult.Success -> {
                saveSession(result.value)
                AccountResult.Success(result.value.accessToken)
            }
            is AccountResult.Failure -> {
                if (result.reason == AccountFailure.SESSION_EXPIRED) clearSession()
                result
            }
        }
    }

    private suspend fun <T> call(
        onHttpError: (Int) -> AccountFailure,
        block: suspend (BackendApi) -> T,
    ): AccountResult<T> {
        val backend = api ?: return AccountResult.Failure(AccountFailure.NOT_CONFIGURED)
        if (offlineMode()) return AccountResult.Failure(AccountFailure.OFFLINE_MODE)
        return try {
            AccountResult.Success(block(backend))
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: HttpException) {
            if (exception.apiErrorCode() == CODE_DELIVERY_UNAVAILABLE) {
                AccountResult.Failure(AccountFailure.CODE_NOT_DELIVERED)
            } else {
                AccountResult.Failure(onHttpError(exception.code()))
            }
        } catch (_: IOException) {
            AccountResult.Failure(AccountFailure.OFFLINE)
        } catch (_: RuntimeException) {
            // Malformed responses (for example unexpected JSON) are a server problem.
            AccountResult.Failure(AccountFailure.SERVER)
        }
    }

    private companion object {
        fun bearer(token: String) = "Bearer $token"

        fun Response<Unit>.requireSuccess() {
            if (!isSuccessful) throw HttpException(this)
        }

        const val CODE_DELIVERY_UNAVAILABLE = "CODE_DELIVERY_UNAVAILABLE"
        private val API_ERROR_CODE = Regex("\"code\"\\s*:\\s*\"([A-Z_]{1,64})\"")

        /** The `error.code` of a JSON error body, read from at most 4 KB. */
        fun HttpException.apiErrorCode(): String? = try {
            response()?.errorBody()?.source()?.let { source ->
                source.request(4096)
                API_ERROR_CODE.find(source.buffer.clone().readUtf8())?.groupValues?.get(1)
            }
        } catch (_: java.io.IOException) {
            null
        }

        fun LoginChallengeResponse.toChallenge() =
            VerificationChallenge(challengeId, CodeDelivery.fromWire(delivery))

        fun registerFailure(code: Int) = when (code) {
            409 -> AccountFailure.ALREADY_EXISTS
            422 -> AccountFailure.INVALID_IDENTIFIER
            else -> AccountFailure.SERVER
        }

        fun signInFailure(code: Int) = when (code) {
            401, 422 -> AccountFailure.INVALID_CREDENTIALS
            else -> AccountFailure.SERVER
        }

        fun verifyFailure(code: Int) = when (code) {
            422 -> AccountFailure.INVALID_CODE
            404 -> AccountFailure.CODE_EXPIRED
            401 -> AccountFailure.INVALID_CREDENTIALS
            else -> AccountFailure.SERVER
        }

        fun authorizedFailure(code: Int) =
            if (code == 401) AccountFailure.SESSION_EXPIRED else AccountFailure.SERVER

        fun refreshFailure(code: Int) =
            if (code in 500..599) AccountFailure.SERVER else AccountFailure.SESSION_EXPIRED
    }
}
