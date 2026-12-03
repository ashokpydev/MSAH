package org.example.mobile.core.domain

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

object LocalPreviewAnalyzer {
    const val MAX_MESSAGE_LENGTH = 8192
    const val MAX_URL_LENGTH = 2048

    private val credentialPattern = Regex(
        """\b(?:otp|one[ -]?time password|password|pin|cvv|security code)\b""",
    )
    private val urgencyPattern = Regex(
        """\b(?:urgent|immediately|act now|account (?:will be )?(?:blocked|suspended|closed)|limited time)\b""",
    )

    fun looksLikeUrl(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun analyzeMessage(input: String): ManualPreview {
        if (input.isBlank()) {
            return invalidInput(ManualPreviewCopy.EMPTY_MESSAGE)
        }
        if (input.length > MAX_MESSAGE_LENGTH) {
            return invalidInput(ManualPreviewCopy.MESSAGE_TOO_LONG)
        }

        val normalized = input.lowercase(Locale.ROOT)
        val indicators = buildList {
            if (credentialPattern.containsMatchIn(normalized)) {
                add(ManualPreviewCopy.CREDENTIAL_WORDING)
            }
            if (urgencyPattern.containsMatchIn(normalized)) {
                add(ManualPreviewCopy.URGENCY_WORDING)
            }
        }

        return if (indicators.isEmpty()) {
            ManualPreview(
                status = ManualPreviewStatus.NO_OBVIOUS_INDICATORS,
                title = ManualPreviewCopy.NO_INDICATORS_TITLE,
                summary = ManualPreviewCopy.NO_MATCH_IS_NOT_SAFE,
                actions = listOf(ManualPreviewCopy.VERIFY_INDEPENDENT_CHANNEL),
            )
        } else {
            ManualPreview(
                status = ManualPreviewStatus.NEEDS_REVIEW,
                title = ManualPreviewCopy.NEEDS_REVIEW_TITLE,
                summary = ManualPreviewCopy.LOCAL_KEYWORD_SUMMARY,
                indicators = indicators,
                actions = listOf(
                    ManualPreviewCopy.NEVER_SHARE_CREDENTIALS,
                    ManualPreviewCopy.VERIFY_INDEPENDENT_CHANNEL,
                ),
            )
        }
    }

    fun analyzeUrl(input: String): ManualPreview {
        if (input.isBlank()) {
            return invalidInput(ManualPreviewCopy.EMPTY_URL)
        }
        if (input.length > MAX_URL_LENGTH) {
            return invalidInput(ManualPreviewCopy.URL_TOO_LONG)
        }

        val uri = try {
            URI(input.trim())
        } catch (_: URISyntaxException) {
            return invalidUrl()
        } catch (_: IllegalArgumentException) {
            return invalidUrl()
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.userInfo != null) {
            return invalidUrl()
        }

        return ManualPreview(
            status = ManualPreviewStatus.REPUTATION_UNKNOWN,
            title = ManualPreviewCopy.VALID_URL_FORMAT,
            summary = ManualPreviewCopy.URL_REPUTATION_UNKNOWN,
            indicators = listOf(ManualPreviewCopy.URL_STRUCTURE_ONLY),
            actions = listOf(ManualPreviewCopy.DONT_OPEN_UNEXPECTED_LINK),
        )
    }

    private fun invalidUrl(): ManualPreview = invalidInput(ManualPreviewCopy.INVALID_URL)

    private fun invalidInput(message: ManualPreviewCopy): ManualPreview =
        ManualPreview(
            status = ManualPreviewStatus.INVALID_INPUT,
            title = ManualPreviewCopy.INVALID_INPUT_TITLE,
            summary = message,
        )
}
