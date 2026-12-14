package org.example.mobile.core.domain.account

import org.example.mobile.core.domain.alerts.AccountAlert
import org.example.mobile.core.domain.call.PhoneNumbers
import org.example.mobile.core.domain.filescan.FileScanReport

/** A sign-in identifier in the canonical form the backend stores. */
sealed interface AccountIdentifier {
    val value: String

    data class Email(override val value: String) : AccountIdentifier
    data class Phone(override val value: String) : AccountIdentifier
}

enum class AccountFailure {
    NOT_CONFIGURED,
    OFFLINE,
    /** The user turned on Offline mode, so no server request was attempted. */
    OFFLINE_MODE,
    INVALID_IDENTIFIER,
    WEAK_PASSWORD,
    INVALID_CREDENTIALS,
    ALREADY_EXISTS,
    INVALID_CODE,
    CODE_EXPIRED,
    SESSION_EXPIRED,
    /** The server could not send a verification code (for example, no email address). */
    CODE_NOT_DELIVERED,
    /** The server has this feature switched off. */
    UNAVAILABLE,
    FILE_TOO_LARGE,
    FILE_EMPTY,
    RATE_LIMITED,
    SERVER,
}

sealed interface AccountResult<out T> {
    data class Success<T>(val value: T) : AccountResult<T>
    data class Failure(val reason: AccountFailure) : AccountResult<Nothing>
}

data class AccountProfile(
    val email: String?,
    val phone: String?,
    val locale: String,
)

/** How the server delivered the verification code. */
enum class CodeDelivery {
    /** Development server with the fixed code; nothing is sent. */
    DEVELOPMENT_CODE,
    EMAIL,
    UNKNOWN,
    ;

    companion object {
        fun fromWire(value: String?): CodeDelivery = when (value) {
            "fixed_development_code" -> DEVELOPMENT_CODE
            "email" -> EMAIL
            else -> UNKNOWN
        }
    }
}

/** Pending verification step after a register or sign-in request. */
data class VerificationChallenge(val id: String, val delivery: CodeDelivery = CodeDelivery.UNKNOWN)

interface AccountGateway {
    val isConfigured: Boolean
    fun hasSession(): Boolean
    suspend fun register(identifier: AccountIdentifier, password: String, locale: String): AccountResult<VerificationChallenge>
    suspend fun signIn(identifier: AccountIdentifier, password: String): AccountResult<VerificationChallenge>
    suspend fun verify(challenge: VerificationChallenge, code: String): AccountResult<Unit>
    suspend fun profile(): AccountResult<AccountProfile>
    /** Always ends the local session, even when the server cannot be reached. */
    suspend fun signOut()
    suspend fun deleteAccount(): AccountResult<Unit>

    /** Registers this phone's UnifiedPush endpoint for alert pings. */
    suspend fun registerPushEndpoint(endpoint: String): AccountResult<Unit> =
        AccountResult.Failure(AccountFailure.NOT_CONFIGURED)

    /** Removes [endpoint], or every endpoint of the account when it is null. */
    suspend fun unregisterPushEndpoint(endpoint: String?): AccountResult<Unit> =
        AccountResult.Failure(AccountFailure.NOT_CONFIGURED)

    /** Alerts the server recorded for this account, newest first. */
    suspend fun alerts(): AccountResult<List<AccountAlert>> =
        AccountResult.Failure(AccountFailure.NOT_CONFIGURED)

    /**
     * Sends [content] for scanning after the user consented. The file name is never sent;
     * the server neither stores nor returns the file.
     */
    suspend fun scanFile(content: ByteArray): AccountResult<FileScanReport> =
        AccountResult.Failure(AccountFailure.NOT_CONFIGURED)
}

object AccountRules {
    const val MIN_PASSWORD = 12
    const val MAX_PASSWORD = 128
    const val MAX_CODE = 8
    private val EMAIL = Regex("^[^@\\s]{1,64}@[^@\\s]{1,189}\\.[^@\\s.]{2,}$")

    fun parseIdentifier(input: String): AccountIdentifier? {
        val trimmed = input.trim()
        if (trimmed.contains('@')) {
            val email = trimmed.lowercase()
            return if (email.length <= 254 && EMAIL.matches(email)) AccountIdentifier.Email(email) else null
        }
        if (trimmed.any { it.isLetter() }) return null
        val key = PhoneNumbers.normalize(trimmed) ?: return null
        val e164 = when {
            key.length == 10 && key.first() in '6'..'9' -> "+91$key"
            key.length in 11..15 && trimmed.startsWith("+") -> "+$key"
            else -> return null
        }
        return AccountIdentifier.Phone(e164)
    }

    fun passwordProblem(password: String): AccountFailure? =
        if (password.length !in MIN_PASSWORD..MAX_PASSWORD) AccountFailure.WEAK_PASSWORD else null

    fun cleanCode(input: String): String = input.filter { it.isDigit() }.take(MAX_CODE)

    /** Shows enough of an identifier to recognise it without exposing it in full. */
    fun mask(identifier: String): String {
        val at = identifier.indexOf('@')
        if (at > 0) {
            val name = identifier.substring(0, at)
            val visible = name.take(if (name.length > 3) 2 else 1)
            return visible + "•".repeat((name.length - visible.length).coerceAtLeast(1)) + identifier.substring(at)
        }
        return if (identifier.length <= 5) identifier
        else identifier.take(3) + "•".repeat(identifier.length - 6) + identifier.takeLast(3)
    }
}
