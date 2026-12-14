package org.example.mobile.ui.screens

import androidx.annotation.StringRes
import org.example.mobile.R
import org.example.mobile.core.domain.ManualPreviewCopy
import org.example.mobile.core.domain.ManualPreviewStatus

@StringRes
fun ManualPreviewCopy.stringResourceId(): Int = when (this) {
    ManualPreviewCopy.BACKEND_UNKNOWN_TITLE -> R.string.backend_unknown_title
    ManualPreviewCopy.BACKEND_UNKNOWN_SUMMARY -> R.string.backend_unknown_summary
    ManualPreviewCopy.EMPTY_MESSAGE -> R.string.preview_empty_message
    ManualPreviewCopy.MESSAGE_TOO_LONG -> R.string.preview_message_too_long
    ManualPreviewCopy.EMPTY_URL -> R.string.preview_empty_url
    ManualPreviewCopy.URL_TOO_LONG -> R.string.preview_url_too_long
    ManualPreviewCopy.INVALID_URL -> R.string.preview_invalid_url
    ManualPreviewCopy.NEEDS_REVIEW_TITLE -> R.string.preview_needs_review_title
    ManualPreviewCopy.LOCAL_KEYWORD_SUMMARY -> R.string.preview_local_keyword_summary
    ManualPreviewCopy.CREDENTIAL_WORDING -> R.string.preview_credential_wording
    ManualPreviewCopy.URGENCY_WORDING -> R.string.preview_urgency_wording
    ManualPreviewCopy.NEVER_SHARE_CREDENTIALS -> R.string.preview_never_share_credentials
    ManualPreviewCopy.VERIFY_INDEPENDENT_CHANNEL -> R.string.preview_verify_independent_channel
    ManualPreviewCopy.NO_INDICATORS_TITLE -> R.string.preview_no_indicators_title
    ManualPreviewCopy.NO_MATCH_IS_NOT_SAFE -> R.string.preview_no_match_is_not_safe
    ManualPreviewCopy.VALID_URL_FORMAT -> R.string.preview_valid_url_format
    ManualPreviewCopy.URL_REPUTATION_UNKNOWN -> R.string.preview_url_reputation_unknown
    ManualPreviewCopy.URL_STRUCTURE_ONLY -> R.string.preview_url_structure_only
    ManualPreviewCopy.DONT_OPEN_UNEXPECTED_LINK -> R.string.preview_dont_open_unexpected_link
    ManualPreviewCopy.INVALID_INPUT_TITLE -> R.string.preview_invalid_input_title
}

@StringRes
fun ManualPreviewStatus.labelResourceId(): Int = when (this) {
    ManualPreviewStatus.NEEDS_REVIEW -> R.string.status_needs_review
    ManualPreviewStatus.NO_OBVIOUS_INDICATORS -> R.string.status_no_obvious_indicators
    ManualPreviewStatus.REPUTATION_UNKNOWN -> R.string.status_reputation_unknown
    ManualPreviewStatus.INVALID_INPUT -> R.string.status_invalid_input
}
