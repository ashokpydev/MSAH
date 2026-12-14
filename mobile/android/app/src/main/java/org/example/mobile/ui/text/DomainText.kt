package org.example.mobile.ui.text

import androidx.annotation.StringRes
import org.example.mobile.R
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.ScreeningReason
import org.example.mobile.core.domain.assistant.AssistantTopic
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.example.mobile.core.domain.posture.CheckState
import org.example.mobile.core.domain.posture.DeviceCheck
import org.example.mobile.core.domain.posture.InstallSource
import org.example.mobile.core.domain.posture.NetworkFinding
import org.example.mobile.core.domain.posture.SensitivePermission
import org.example.mobile.core.domain.posture.WifiSecurity
import org.example.mobile.core.domain.risk.Advice
import org.example.mobile.core.domain.risk.ContentKind
import org.example.mobile.core.domain.risk.Finding
import org.example.mobile.core.domain.risk.RiskLevel

/** Every user-facing domain value maps to a translated resource (English and Telugu). */

@StringRes
fun RiskLevel.label(): Int = when (this) {
    RiskLevel.UNKNOWN -> R.string.risk_unknown
    RiskLevel.LOW -> R.string.risk_low
    RiskLevel.MODERATE -> R.string.risk_moderate
    RiskLevel.HIGH -> R.string.risk_high
    RiskLevel.CRITICAL -> R.string.risk_critical
}

@StringRes
fun RiskLevel.description(): Int = when (this) {
    RiskLevel.UNKNOWN -> R.string.risk_desc_unknown
    RiskLevel.LOW -> R.string.risk_desc_low
    RiskLevel.MODERATE -> R.string.risk_desc_moderate
    RiskLevel.HIGH -> R.string.risk_desc_high
    RiskLevel.CRITICAL -> R.string.risk_desc_critical
}

@StringRes
fun Finding.label(): Int = when (this) {
    Finding.URGENCY -> R.string.finding_urgency
    Finding.CREDENTIAL_REQUEST -> R.string.finding_credential_request
    Finding.FINANCIAL_LANGUAGE -> R.string.finding_financial_language
    Finding.JOB_OR_LOTTERY -> R.string.finding_job_lottery
    Finding.DIGITAL_ARREST -> R.string.finding_digital_arrest
    Finding.INVESTMENT_SCAM -> R.string.finding_investment
    Finding.FAKE_CUSTOMER_CARE -> R.string.finding_customer_care
    Finding.REMOTE_ACCESS -> R.string.finding_remote_access
    Finding.UNTRUSTED_INSTRUCTION -> R.string.finding_untrusted_instruction
    Finding.SECRET_VALUE -> R.string.finding_secret_value
    Finding.LINK_PRESENT -> R.string.finding_link_present
    Finding.URL_PRIVATE_DESTINATION -> R.string.finding_url_private
    Finding.URL_INVALID -> R.string.finding_url_invalid
    Finding.URL_BRAND_IMPERSONATION -> R.string.finding_url_brand
    Finding.URL_PUNYCODE -> R.string.finding_url_punycode
    Finding.URL_COMPLEX_HOST -> R.string.finding_url_complex
    Finding.URL_SUSPICIOUS_TLD -> R.string.finding_url_tld
    Finding.URL_SHORTENER -> R.string.finding_url_shortener
    Finding.URL_ACTION_WORD -> R.string.finding_url_action
    Finding.URL_NOT_ENCRYPTED -> R.string.finding_url_http
    Finding.URL_AT_OBFUSCATION -> R.string.finding_url_at
    Finding.UPI_INVALID_ID -> R.string.finding_upi_invalid
    Finding.UPI_CREDENTIAL_WORDS -> R.string.finding_upi_credentials
    Finding.UPI_REFUND_TRAP -> R.string.finding_upi_refund
    Finding.UPI_COLLECT_REQUEST -> R.string.finding_upi_collect
    Finding.UPI_LARGE_AMOUNT -> R.string.finding_upi_large
    Finding.UPI_BAD_AMOUNT -> R.string.finding_upi_bad_amount
    Finding.WIFI_OPEN -> R.string.finding_wifi_open
    Finding.WIFI_WEP -> R.string.finding_wifi_wep
    Finding.QR_OPENS_OTHER_APP -> R.string.finding_qr_other_app
}

@StringRes
fun Advice.label(): Int = when (this) {
    Advice.NOT_ENOUGH_EVIDENCE -> R.string.advice_not_enough_evidence
    Advice.VERIFY_OFFICIAL -> R.string.advice_verify_official
    Advice.STAY_CAUTIOUS -> R.string.advice_stay_cautious
    Advice.NEVER_SHARE_SECRETS -> R.string.advice_never_share
    Advice.DO_NOT_OPEN_OR_PAY -> R.string.advice_do_not_open
    Advice.STOP_NOW -> R.string.advice_stop_now
    Advice.REPORT_1930 -> R.string.advice_report_1930
    Advice.UNKNOWN_REPUTATION_NOT_SAFE -> R.string.advice_unknown_not_safe
    Advice.CHECK_FULL_ADDRESS -> R.string.advice_check_address
    Advice.CONFIRM_PAYEE -> R.string.advice_confirm_payee
    Advice.SCANNING_SENDS_MONEY -> R.string.advice_scanning_sends_money
    Advice.AVOID_PAYMENTS_ON_NETWORK -> R.string.advice_avoid_payments_network
    Advice.JOIN_KNOWN_NETWORKS -> R.string.advice_join_known_networks
}

@StringRes
fun ContentKind.label(): Int = when (this) {
    ContentKind.MESSAGE -> R.string.kind_message
    ContentKind.URL -> R.string.kind_url
    ContentKind.QR_URL -> R.string.kind_qr_url
    ContentKind.QR_UPI -> R.string.kind_qr_upi
    ContentKind.QR_WIFI -> R.string.kind_qr_wifi
    ContentKind.QR_TEXT -> R.string.kind_qr_text
    ContentKind.QR_OTHER -> R.string.kind_qr_other
    ContentKind.UPI -> R.string.kind_upi
}

@StringRes
fun decodedFieldLabel(key: String): Int = when (key) {
    "upi_id" -> R.string.field_upi_id
    "payee_name" -> R.string.field_payee_name
    "amount" -> R.string.field_amount
    "currency" -> R.string.field_currency
    "note" -> R.string.field_note
    "merchant_code" -> R.string.field_merchant_code
    "transaction_ref" -> R.string.field_transaction_ref
    "action" -> R.string.field_action
    "url" -> R.string.field_url
    "ssid" -> R.string.field_ssid
    "security" -> R.string.field_security
    "hidden" -> R.string.field_hidden
    "password_present" -> R.string.field_password_present
    "scheme" -> R.string.field_scheme
    else -> R.string.field_text
}

@StringRes
fun DeviceCheck.label(): Int = when (this) {
    DeviceCheck.OS_VERSION -> R.string.check_os_version
    DeviceCheck.PATCH_LEVEL -> R.string.check_patch_level
    DeviceCheck.PATCH_VERY_OLD -> R.string.check_patch_level
    DeviceCheck.SCREEN_LOCK -> R.string.check_screen_lock
    DeviceCheck.ROOT_INDICATORS -> R.string.check_root
    DeviceCheck.EMULATOR_INDICATORS -> R.string.check_emulator
    DeviceCheck.DEVELOPER_OPTIONS -> R.string.check_developer_options
    DeviceCheck.USB_DEBUGGING -> R.string.check_usb_debugging
}

/** What to do when a check needs attention (DEV-008). */
@StringRes
fun DeviceCheck.recommendation(): Int = when (this) {
    DeviceCheck.OS_VERSION -> R.string.fix_os_version
    DeviceCheck.PATCH_LEVEL -> R.string.fix_patch_level
    DeviceCheck.PATCH_VERY_OLD -> R.string.fix_patch_very_old
    DeviceCheck.SCREEN_LOCK -> R.string.fix_screen_lock
    DeviceCheck.ROOT_INDICATORS -> R.string.fix_root
    DeviceCheck.EMULATOR_INDICATORS -> R.string.fix_emulator
    DeviceCheck.DEVELOPER_OPTIONS -> R.string.fix_developer_options
    DeviceCheck.USB_DEBUGGING -> R.string.fix_usb_debugging
}

@StringRes
fun CheckState.label(): Int = when (this) {
    CheckState.PASS -> R.string.check_state_pass
    CheckState.ATTENTION -> R.string.check_state_attention
    CheckState.UNKNOWN -> R.string.check_state_unknown
}

@StringRes
fun SensitivePermission.label(): Int = when (this) {
    SensitivePermission.ACCESSIBILITY -> R.string.perm_accessibility
    SensitivePermission.DEVICE_ADMIN -> R.string.perm_device_admin
    SensitivePermission.OVERLAY -> R.string.perm_overlay
    SensitivePermission.READ_SMS -> R.string.perm_read_sms
    SensitivePermission.RECEIVE_SMS -> R.string.perm_receive_sms
    SensitivePermission.CALL_LOG -> R.string.perm_call_log
    SensitivePermission.INSTALL_PACKAGES -> R.string.perm_install_packages
    SensitivePermission.CONTACTS -> R.string.perm_contacts
    SensitivePermission.LOCATION -> R.string.perm_location
    SensitivePermission.MICROPHONE -> R.string.perm_microphone
    SensitivePermission.CAMERA -> R.string.perm_camera
    SensitivePermission.ALL_FILES -> R.string.perm_all_files
}

@StringRes
fun InstallSource.label(): Int = when (this) {
    InstallSource.PLAY_STORE -> R.string.source_play
    InstallSource.PREINSTALLED -> R.string.source_preinstalled
    InstallSource.OTHER_STORE -> R.string.source_other_store
    InstallSource.SIDELOADED -> R.string.source_sideloaded
    InstallSource.UNKNOWN -> R.string.source_unknown
}

@StringRes
fun NetworkFinding.label(): Int = when (this) {
    NetworkFinding.OPEN_WIFI -> R.string.net_finding_open
    NetworkFinding.WEP_WIFI -> R.string.net_finding_wep
    NetworkFinding.OLD_WPA -> R.string.net_finding_wpa
    NetworkFinding.NOT_VALIDATED -> R.string.net_finding_not_validated
}

@StringRes
fun WifiSecurity.label(): Int = when (this) {
    WifiSecurity.OPEN -> R.string.wifi_open
    WifiSecurity.WEP -> R.string.wifi_wep
    WifiSecurity.WPA -> R.string.wifi_wpa
    WifiSecurity.WPA2_OR_BETTER -> R.string.wifi_wpa2
    WifiSecurity.UNKNOWN -> R.string.wifi_unknown
}

@StringRes
fun NetworkType.label(): Int = when (this) {
    NetworkType.WIFI -> R.string.network_wifi
    NetworkType.MOBILE -> R.string.network_mobile
    NetworkType.ETHERNET -> R.string.network_ethernet
    NetworkType.VPN -> R.string.network_vpn_type
    NetworkType.OTHER -> R.string.network_other
    NetworkType.OFFLINE -> R.string.network_offline
    NetworkType.UNKNOWN -> R.string.network_unknown
}

@StringRes
fun ScreeningOutcome.label(): Int = when (this) {
    ScreeningOutcome.ALLOW -> R.string.screen_allowed
    ScreeningOutcome.WARN -> R.string.screen_warned
    ScreeningOutcome.BLOCK -> R.string.screen_blocked
}

/** CALL-012: every blocked or allowed call carries a plain-language reason. */
@StringRes
fun ScreeningReason.label(): Int = when (this) {
    ScreeningReason.TRUSTED_ALLOWLIST -> R.string.reason_allowlist
    ScreeningReason.EXPLICIT_BLOCKLIST -> R.string.reason_blocklist
    ScreeningReason.VERIFIED_HIGH_CONFIDENCE -> R.string.reason_verified
    ScreeningReason.UNKNOWN_OR_STALE_EVIDENCE -> R.string.reason_unknown
    ScreeningReason.SCREENING_DISABLED -> R.string.reason_disabled
    ScreeningReason.BLOCKING_NOT_OPTED_IN -> R.string.reason_not_opted_in
}

@StringRes
fun ReportCategory.label(): Int = when (this) {
    ReportCategory.SPAM -> R.string.report_spam
    ReportCategory.FRAUD -> R.string.report_fraud
    ReportCategory.IMPERSONATION -> R.string.report_impersonation
    ReportCategory.TELEMARKETING -> R.string.report_telemarketing
    ReportCategory.OTHER -> R.string.report_other
}

@StringRes
fun IncidentType.label(): Int = when (this) {
    IncidentType.MONEY_LOST -> R.string.incident_money_lost
    IncidentType.ACCOUNT_COMPROMISED -> R.string.incident_account
    IncidentType.SUSPICIOUS_APP -> R.string.incident_app
    IncidentType.SCAM_CONTACT -> R.string.incident_contact
    IncidentType.OTHER -> R.string.incident_other
}

@StringRes
fun IncidentStatus.label(): Int = when (this) {
    IncidentStatus.OPEN -> R.string.incident_status_open
    IncidentStatus.IN_PROGRESS -> R.string.incident_status_progress
    IncidentStatus.RESOLVED -> R.string.incident_status_resolved
}

@StringRes
fun RecoveryStep.label(): Int = when (this) {
    RecoveryStep.CALL_1930 -> R.string.step_call_1930
    RecoveryStep.CONTACT_BANK -> R.string.step_contact_bank
    RecoveryStep.FILE_PORTAL_COMPLAINT -> R.string.step_portal
    RecoveryStep.CHANGE_PASSWORDS -> R.string.step_passwords
    RecoveryStep.ENABLE_SCREEN_LOCK -> R.string.step_screen_lock
    RecoveryStep.REVIEW_TRANSACTIONS -> R.string.step_review_transactions
    RecoveryStep.KEEP_EVIDENCE -> R.string.step_keep_evidence
    RecoveryStep.REMOVE_APPS -> R.string.step_remove_apps
    RecoveryStep.STOP_CONTACT -> R.string.step_stop_contact
}

@StringRes
fun AssistantTopic.answer(): Int = when (this) {
    AssistantTopic.ASSESSMENT -> R.string.assistant_answer_assessment
    AssistantTopic.UPI_SAFETY -> R.string.assistant_answer_upi
    AssistantTopic.OTP_SAFETY -> R.string.assistant_answer_otp
    AssistantTopic.MONEY_LOST -> R.string.assistant_answer_money_lost
    AssistantTopic.KYC_SCAM -> R.string.assistant_answer_kyc
    AssistantTopic.QR_SAFETY -> R.string.assistant_answer_qr
    AssistantTopic.DIGITAL_ARREST -> R.string.assistant_answer_digital_arrest
    AssistantTopic.REMOTE_ACCESS -> R.string.assistant_answer_remote
    AssistantTopic.JOB_SCAM -> R.string.assistant_answer_job
    AssistantTopic.REPORTING -> R.string.assistant_answer_reporting
    AssistantTopic.CLARIFY -> R.string.assistant_answer_clarify
}
