package org.example.mobile.core.domain

enum class ManualPreviewStatus {
    NEEDS_REVIEW,
    NO_OBVIOUS_INDICATORS,
    REPUTATION_UNKNOWN,
    INVALID_INPUT,
}

enum class ManualPreviewCopy {
    BACKEND_UNKNOWN_TITLE,
    BACKEND_UNKNOWN_SUMMARY,
    EMPTY_MESSAGE,
    MESSAGE_TOO_LONG,
    EMPTY_URL,
    URL_TOO_LONG,
    INVALID_URL,
    NEEDS_REVIEW_TITLE,
    LOCAL_KEYWORD_SUMMARY,
    CREDENTIAL_WORDING,
    URGENCY_WORDING,
    NEVER_SHARE_CREDENTIALS,
    VERIFY_INDEPENDENT_CHANNEL,
    NO_INDICATORS_TITLE,
    NO_MATCH_IS_NOT_SAFE,
    VALID_URL_FORMAT,
    URL_REPUTATION_UNKNOWN,
    URL_STRUCTURE_ONLY,
    DONT_OPEN_UNEXPECTED_LINK,
    INVALID_INPUT_TITLE,
}

data class ManualPreview(
    val status: ManualPreviewStatus,
    val title: ManualPreviewCopy,
    val summary: ManualPreviewCopy,
    val indicators: List<ManualPreviewCopy> = emptyList(),
    val actions: List<ManualPreviewCopy> = emptyList(),
)
