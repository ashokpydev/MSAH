package org.example.mobile.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Dangerous
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.alerts.AccountAlert
import org.example.mobile.core.domain.filescan.FileKind
import org.example.mobile.core.domain.filescan.FileScanFinding
import org.example.mobile.core.domain.filescan.FileScanReport
import org.example.mobile.core.domain.filescan.FileScanRules
import org.example.mobile.core.domain.filescan.FileScanVerdict
import org.example.mobile.core.domain.push.PushAlertType
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.ErrorBanner
import org.example.mobile.ui.components.GradientHero
import org.example.mobile.ui.components.IconWell
import org.example.mobile.ui.components.InfoRow
import org.example.mobile.ui.components.LoadingState
import org.example.mobile.ui.components.RowKind
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.components.UnavailableState
import org.example.mobile.ui.components.accentTint
import org.example.mobile.ui.components.heroColors
import org.example.mobile.ui.state.AlertsUiState
import org.example.mobile.ui.state.FileScanUiState
import org.example.mobile.ui.state.PickedFile
import org.example.mobile.ui.state.ServerAccess
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing
import java.io.InputStream

data class FileScanActions(
    val onShown: () -> Unit,
    val onConsentChange: (Boolean) -> Unit,
    val onScan: (PickedFile, () -> ByteArray?) -> Unit,
    val onClear: () -> Unit,
    val onOpenAccount: () -> Unit,
)

@Composable
fun FileScanScreen(state: FileScanUiState, actions: FileScanActions) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { actions.onShown() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val file = describe(context, uri)
            actions.onScan(file) { readBounded(context, uri) }
        }
    }

    ScreenColumn {
        NoteText(stringResource(R.string.files_intro))
        when (state.blocked) {
            ServerAccess.UNAVAILABLE_IN_BUILD -> UnavailableState(
                title = stringResource(R.string.state_not_connected),
                message = stringResource(R.string.files_blocked_build),
            )
            ServerAccess.OFFLINE_MODE -> UnavailableState(
                title = stringResource(R.string.state_not_connected),
                message = stringResource(R.string.files_blocked_offline),
            )
            ServerAccess.SIGN_IN_REQUIRED -> SecurityCard {
                Column(Modifier.padding(SecuritySpacing.md), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                    Text(stringResource(R.string.files_blocked_sign_in), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = actions.onOpenAccount, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.files_go_sign_in))
                    }
                }
            }
            null -> {
                ConsentAndPicker(
                    state = state,
                    onConsentChange = actions.onConsentChange,
                    onPick = {
                        actions.onClear()
                        picker.launch(arrayOf("*/*"))
                    },
                )
                state.failure?.let { ErrorBanner(stringResource(fileFailureText(it))) }
                state.report?.let { FileScanResult(it, state.picked) }
            }
        }
    }
}

@Composable
private fun ConsentAndPicker(state: FileScanUiState, onConsentChange: (Boolean) -> Unit, onPick: () -> Unit) {
    SecurityCard {
        Column(Modifier.padding(SecuritySpacing.md), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = state.consent,
                        enabled = !state.busy,
                        role = Role.Checkbox,
                        onValueChange = onConsentChange,
                    ),
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = state.consent, onCheckedChange = null, enabled = !state.busy)
                Text(stringResource(R.string.files_consent), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
            NoteText(stringResource(R.string.files_limit))
            if (state.busy) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text(
                        state.picked?.let { stringResource(R.string.files_picked, it.displayName, stringResource(R.string.files_scanning)) }
                            ?: stringResource(R.string.files_scanning),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                Button(
                    onClick = onPick,
                    enabled = state.consent,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(if (state.report == null) R.string.files_choose else R.string.files_choose_another),
                        modifier = Modifier.padding(start = SecuritySpacing.xs),
                    )
                }
                if (!state.consent) NoteText(stringResource(R.string.files_consent_needed))
            }
        }
    }
}

@Composable
private fun FileScanResult(report: FileScanReport, picked: PickedFile?) {
    val context = LocalContext.current
    val (level, icon, title, body) = when (report.verdict) {
        FileScanVerdict.MALICIOUS -> Verdict(RiskLevel.CRITICAL, Icons.Outlined.Dangerous, R.string.files_verdict_malicious, R.string.files_verdict_malicious_body)
        FileScanVerdict.SUSPICIOUS -> Verdict(RiskLevel.MODERATE, Icons.Outlined.WarningAmber, R.string.files_verdict_suspicious, R.string.files_verdict_suspicious_body)
        FileScanVerdict.UNKNOWN -> Verdict(RiskLevel.UNKNOWN, Icons.AutoMirrored.Outlined.HelpOutline, R.string.files_verdict_unknown, R.string.files_verdict_unknown_body)
    }
    GradientHero(heroColors(level), Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                if (picked != null) {
                    Text(
                        picked.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
                Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
    if (!report.complete) {
        InfoRow(stringResource(R.string.files_incomplete), RowKind.UNKNOWN)
    }
    if (report.findings.isNotEmpty()) {
        TitledCard(stringResource(R.string.files_findings_title)) {
            report.findings.forEach { finding ->
                InfoRow(
                    text = findingText(finding),
                    kind = RowKind.FINDING,
                    supporting = stringResource(sourceLabel(finding.source)),
                    tint = if (report.verdict == FileScanVerdict.MALICIOUS) LocalSecuritySemanticColors.current.critical else null,
                )
            }
        }
    }
    TitledCard(stringResource(R.string.files_details_title)) {
        DetailRow(stringResource(R.string.files_detail_type), stringResource(kindLabel(report.kind)))
        DetailRow(stringResource(R.string.files_detail_size), Formatter.formatShortFileSize(context, report.sizeBytes))
        report.packageName?.let { DetailRow(stringResource(R.string.files_detail_package), it, monospace = true) }
        if (report.sha256.isNotEmpty()) {
            DetailRow(stringResource(R.string.files_detail_hash), FileScanRules.shortHash(report.sha256) + "…", monospace = true)
        }
        if (report.sensitivePermissions.isNotEmpty()) {
            DetailRow(
                stringResource(R.string.files_detail_permissions),
                report.sensitivePermissions.joinToString("\n") { FileScanRules.shortPermission(it) },
                monospace = true,
            )
        }
    }
}

private data class Verdict(val level: RiskLevel, val icon: ImageVector, @StringRes val title: Int, @StringRes val body: Int)

@Composable
private fun DetailRow(label: String, value: String, monospace: Boolean = false) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
        )
    }
}

@Composable
private fun findingText(finding: FileScanFinding): String = when (finding.rule) {
    "accessibility_with_sms" -> stringResource(R.string.files_finding_accessibility_with_sms)
    "accessibility_with_overlay" -> stringResource(R.string.files_finding_accessibility_with_overlay)
    "sms_read_and_send" -> stringResource(R.string.files_finding_sms_read_and_send)
    "notification_listener_with_sms" -> stringResource(R.string.files_finding_notification_listener_with_sms)
    "device_admin_with_install" -> stringResource(R.string.files_finding_device_admin_with_install)
    "malformed_archive" -> stringResource(R.string.files_finding_malformed_archive)
    // Signature and rule names are technical identifiers; they are shown as-is.
    else -> finding.rule
}

@StringRes
private fun sourceLabel(source: String): Int = when (source) {
    "clamav" -> R.string.files_source_clamav
    "apk_manifest" -> R.string.files_source_manifest
    else -> R.string.files_source_yara
}

@StringRes
private fun kindLabel(kind: FileKind): Int = when (kind) {
    FileKind.APK -> R.string.files_kind_apk
    FileKind.ZIP -> R.string.files_kind_zip
    FileKind.PDF -> R.string.files_kind_pdf
    FileKind.EXECUTABLE -> R.string.files_kind_executable
    FileKind.OTHER -> R.string.files_kind_other
}

@StringRes
private fun fileFailureText(failure: AccountFailure): Int = when (failure) {
    AccountFailure.FILE_TOO_LARGE -> R.string.files_error_too_large
    AccountFailure.FILE_EMPTY -> R.string.files_error_empty
    AccountFailure.RATE_LIMITED -> R.string.files_error_rate
    AccountFailure.UNAVAILABLE -> R.string.files_error_unavailable
    AccountFailure.OFFLINE -> R.string.files_error_offline
    AccountFailure.OFFLINE_MODE -> R.string.files_blocked_offline
    AccountFailure.SESSION_EXPIRED -> R.string.files_error_session
    else -> R.string.files_error_server
}

/** Display name and size from the document provider; neither leaves the phone. */
private fun describe(context: Context, uri: Uri): PickedFile {
    var name: String? = null
    var size: Long? = null
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
    }
    return PickedFile(displayName = name?.take(80) ?: "—", sizeBytes = size)
}

/** Reads at most MAX_BYTES + 1 bytes so an oversized file is detected without loading it all. */
private fun readBounded(context: Context, uri: Uri): ByteArray? =
    context.contentResolver.openInputStream(uri)?.use { it.readUpTo(FileScanRules.MAX_BYTES.toInt() + 1) }

private fun InputStream.readUpTo(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

// --- Alerts inbox -----------------------------------------------------------------------------

@Composable
fun AlertsScreen(state: AlertsUiState, onRefresh: () -> Unit, onOpenAccount: () -> Unit) {
    LaunchedEffect(Unit) { onRefresh() }
    ScreenColumn {
        when {
            state.blocked == ServerAccess.UNAVAILABLE_IN_BUILD -> EmptyState(
                title = stringResource(R.string.notifications_empty),
                message = stringResource(R.string.notifications_unavailable),
                icon = Icons.Outlined.NotificationsNone,
                colors = AccentGradients.blue,
            )
            state.blocked == ServerAccess.OFFLINE_MODE -> UnavailableState(
                title = stringResource(R.string.state_not_connected),
                message = stringResource(R.string.alerts_offline),
            )
            state.blocked == ServerAccess.SIGN_IN_REQUIRED -> EmptyState(
                title = stringResource(R.string.notifications_empty),
                message = stringResource(R.string.alerts_sign_in),
                icon = Icons.Outlined.NotificationsNone,
                colors = AccentGradients.blue,
                action = {
                    Button(onClick = onOpenAccount, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.files_go_sign_in))
                    }
                },
            )
            state.loading && !state.loaded -> LoadingState(stringResource(R.string.alerts_loading), rows = 3)
            state.failure != null && !state.loaded -> {
                ErrorBanner(stringResource(R.string.alerts_error))
                OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.account_retry))
                }
            }
            state.alerts.isEmpty() -> EmptyState(
                title = stringResource(R.string.notifications_empty),
                message = stringResource(R.string.alerts_empty_body),
                icon = Icons.Outlined.NotificationsNone,
                colors = AccentGradients.blue,
                action = { RefreshButton(state.loading, onRefresh) },
            )
            else -> {
                if (state.failure != null) ErrorBanner(stringResource(R.string.alerts_error))
                state.alerts.forEach { AlertRow(it) }
                RefreshButton(state.loading, onRefresh, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun RefreshButton(loading: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onRefresh, enabled = !loading, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.alerts_refresh), modifier = Modifier.padding(start = SecuritySpacing.xs))
    }
}

@Composable
private fun AlertRow(alert: AccountAlert) {
    val (title, body, colors) = when (alert.type) {
        PushAlertType.INCIDENT -> Triple(R.string.alerts_type_incident, R.string.alerts_body_incident, AccentGradients.amber)
        PushAlertType.INVESTIGATION -> Triple(R.string.alerts_type_investigation, R.string.alerts_body_investigation, AccentGradients.indigo)
        PushAlertType.ACCOUNT -> Triple(R.string.alerts_type_account, R.string.alerts_body_account, AccentGradients.slate)
        PushAlertType.SECURITY_ALERT -> Triple(R.string.alerts_type_security, R.string.alerts_body_security, AccentGradients.rose)
    }
    SecurityCard(Modifier.semantics(mergeDescendants = true) {}) {
        Row(
            Modifier.padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            IconWell(Icons.Outlined.NotificationsNone, accentTint(colors), size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    if (!alert.read) StatusPill(stringResource(R.string.alerts_new), StatusTone.NEUTRAL)
                }
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                alert.createdAt?.let { NoteText(formatTime(it.toEpochMilli())) }
            }
        }
    }
}
