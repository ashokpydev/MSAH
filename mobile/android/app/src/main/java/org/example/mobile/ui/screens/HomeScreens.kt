package org.example.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.posture.CheckState
import org.example.mobile.core.domain.posture.OtpPrivacyLevel
import org.example.mobile.core.domain.posture.OtpPrivacyRules
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.BannerCard
import org.example.mobile.ui.components.CelebrationBurst
import org.example.mobile.ui.components.ConsolePanel
import org.example.mobile.ui.components.Eyebrow
import org.example.mobile.ui.components.GaugeRing
import org.example.mobile.ui.components.InlineEmpty
import org.example.mobile.ui.components.LivePill
import org.example.mobile.ui.components.ProtectionSummaryPanel
import org.example.mobile.ui.components.ProtectionTally
import org.example.mobile.ui.components.RiskHaptics
import org.example.mobile.ui.components.SafetyTip
import org.example.mobile.ui.components.SectionRow
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatTile
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusRow
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.ThinDivider
import org.example.mobile.ui.components.TipCarousel
import org.example.mobile.ui.components.ToolTile
import org.example.mobile.ui.components.riskColor
import org.example.mobile.ui.components.tone
import org.example.mobile.ui.navigation.SecurityRoutes
import org.example.mobile.ui.state.ManualCheckMode
import org.example.mobile.ui.state.SecurityAppUiState
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing

@Composable
fun HomeScreen(
    state: SecurityAppUiState,
    onNavigate: (String) -> Unit,
    onCheck: (ManualCheckMode) -> Unit,
) {
    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow(todayLabel())
            Text(
                stringResource(greeting()),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
        }
        ProtectionHero(state, onReview = { onNavigate(SecurityRoutes.DEVICE) })
        HomeStats(state)
        if (state.offlineMode) {
            org.example.mobile.ui.components.OfflineModeBanner(
                message = stringResource(
                    if (state.offlineLocked) R.string.home_offline_build_body else R.string.home_offline_mode_body,
                ),
                actionLabel = if (state.offlineLocked) null else stringResource(R.string.offline_mode_manage),
                onAction = { onNavigate(SecurityRoutes.SETTINGS) },
            )
        }
        SectionRow(
            stringResource(R.string.home_tools_title),
            action = stringResource(R.string.action_view_all),
            onAction = { onNavigate(SecurityRoutes.SCAN) },
        )
        QuickActionGrid(onNavigate = onNavigate, onCheck = onCheck)
        BannerCard(
            title = stringResource(R.string.assistant_hero_title),
            body = stringResource(R.string.home_assistant_body),
            icon = Icons.Outlined.Forum,
            accent = MaterialTheme.colorScheme.secondary,
            onClick = { onNavigate(SecurityRoutes.ASSISTANT) },
        )
        SectionRow(
            stringResource(R.string.protection_status_title),
            action = stringResource(R.string.action_view_all),
            onAction = { onNavigate(SecurityRoutes.PROTECTION) },
        )
        ProtectionStatusCard(state, onNavigate)
        RecentChecksCard(state)
        SectionTitle(stringResource(R.string.home_tips_title), stringResource(R.string.home_tips_subtitle))
        TipCarousel(safetyTips())
        EmergencyCard(onStartRecovery = { onNavigate(SecurityRoutes.INCIDENTS) })
    }
}

private fun greeting(): Int = when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.home_greeting_morning
    in 12..16 -> R.string.home_greeting_afternoon
    else -> R.string.home_greeting_evening
}

/** "Tuesday, 8 December" in the app's current language. */
@Composable
private fun todayLabel(): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) {
        java.text.SimpleDateFormat(
            android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"),
            locale,
        ).format(java.util.Date())
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = SecuritySpacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (subtitle != null) NoteText(subtitle)
    }
}

/**
 * Device posture hero. Every figure shown comes from on-device evidence; with no evidence the
 * gauge shows "?" in the neutral unknown colour, never a green or a zero score.
 */
@Composable
private fun ProtectionHero(state: SecurityAppUiState, onReview: () -> Unit) {
    val posture = state.devicePosture
    val level = posture?.level ?: RiskLevel.UNKNOWN
    val attention = posture?.checks?.count { it.state == CheckState.ATTENTION } ?: 0
    val unknown = posture?.checks?.count { it.state == CheckState.UNKNOWN } ?: 0
    val accent = riskColor(level)
    // Reward only real, complete evidence: every check known and passing.
    val allPassed = posture != null && level == RiskLevel.LOW && attention == 0 && unknown == 0
    val celebrate = remember(allPassed) { allPassed && CelebrationOnce.claim() }
    Box {
        ConsolePanel(accent) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(R.string.device_score_title), Modifier.weight(1f))
                LivePill(stringResource(R.string.home_live_pill), MaterialTheme.colorScheme.primary)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GaugeRing(posture?.securityScore, accent, stringResource(R.string.score_out_of_100))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                    Text(
                        stringResource(
                            when (level) {
                                RiskLevel.LOW -> R.string.home_hero_low
                                RiskLevel.MODERATE -> R.string.home_hero_moderate
                                RiskLevel.HIGH, RiskLevel.CRITICAL -> R.string.home_hero_high
                                RiskLevel.UNKNOWN -> R.string.home_hero_unknown
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        when {
                            attention > 0 -> pluralStringResource(R.plurals.checks_need_attention, attention, attention)
                            unknown > 0 -> pluralStringResource(R.plurals.checks_unknown, unknown, unknown)
                            else -> stringResource(R.string.checks_all_passed)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoteText(stringResource(R.string.home_hero_foot), Modifier.weight(1f))
                Button(onClick = onReview, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.action_review_device),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = SecuritySpacing.xs),
                    )
                }
            }
        }
        if (celebrate) {
            CelebrationBurst(Modifier.matchParentSize())
            RiskHaptics(RiskLevel.LOW, key = Unit)
        }
    }
}

/** Three figures under the hero. Colours repeat the words; they are never the only cue. */
@Composable
private fun HomeStats(state: SecurityAppUiState) {
    val semantic = LocalSecuritySemanticColors.current
    val callActive = state.call.roleHeld && state.call.settings.screeningEnabled
    val openIncidents = state.incidents.count { it.status != IncidentStatus.RESOLVED }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
        StatTile(
            state.recent.size.toString(),
            stringResource(R.string.home_stat_checks),
            Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            stringResource(if (callActive) R.string.protection_on else R.string.protection_off),
            stringResource(R.string.home_stat_calls),
            Modifier.weight(1f).fillMaxHeight(),
            valueColor = if (callActive) semantic.success else semantic.warning,
        )
        StatTile(
            openIncidents.toString(),
            stringResource(R.string.home_stat_incidents),
            Modifier.weight(1f).fillMaxHeight(),
            valueColor = if (openIncidents > 0) semantic.critical else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun QuickActionGrid(onNavigate: (String) -> Unit, onCheck: (ManualCheckMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            ToolTile(
                title = stringResource(R.string.scan_qr_title),
                subtitle = stringResource(R.string.scan_qr_subtitle),
                icon = Icons.Outlined.QrCodeScanner,
                colors = AccentGradients.violet,
                onClick = { onNavigate(SecurityRoutes.QR) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ToolTile(
                title = stringResource(R.string.check_message_title),
                subtitle = stringResource(R.string.check_message_subtitle),
                icon = Icons.Outlined.Sms,
                colors = AccentGradients.blue,
                onClick = { onCheck(ManualCheckMode.MESSAGE) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            ToolTile(
                title = stringResource(R.string.check_link_title),
                subtitle = stringResource(R.string.check_link_subtitle),
                icon = Icons.Outlined.Link,
                colors = AccentGradients.teal,
                onClick = { onCheck(ManualCheckMode.URL) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ToolTile(
                title = stringResource(R.string.check_upi_title),
                subtitle = stringResource(R.string.check_upi_subtitle),
                icon = Icons.Outlined.CurrencyRupee,
                colors = AccentGradients.amber,
                onClick = { onCheck(ManualCheckMode.UPI) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun safetyTips(): List<SafetyTip> = listOf(
    SafetyTip(Icons.Outlined.Password, AccentGradients.rose, stringResource(R.string.tip_otp_title), stringResource(R.string.tip_otp_body)),
    SafetyTip(Icons.Outlined.CurrencyRupee, AccentGradients.amber, stringResource(R.string.tip_upi_title), stringResource(R.string.tip_upi_body)),
    SafetyTip(Icons.Outlined.Link, AccentGradients.teal, stringResource(R.string.tip_link_title), stringResource(R.string.tip_link_body)),
    SafetyTip(Icons.Outlined.Gavel, AccentGradients.indigo, stringResource(R.string.tip_arrest_title), stringResource(R.string.tip_arrest_body)),
    SafetyTip(Icons.Outlined.InstallMobile, AccentGradients.violet, stringResource(R.string.tip_apk_title), stringResource(R.string.tip_apk_body)),
)

@Composable
private fun ProtectionStatusCard(state: SecurityAppUiState, onNavigate: (String) -> Unit) {
    val call = state.call
    val callActive = call.roleHeld && call.settings.screeningEnabled
    val network = state.networkPosture?.level ?: RiskLevel.UNKNOWN
    val openIncidents = state.incidents.count { it.status != IncidentStatus.RESOLVED }
    val appsAttention = state.apps?.count { it.level >= RiskLevel.HIGH }
    SecurityCard {
        Column {
            StatusRow(
                title = stringResource(R.string.calls_title),
                supporting = stringResource(R.string.calls_supporting),
                status = stringResource(if (callActive) R.string.protection_on else R.string.protection_off),
                tone = if (callActive) StatusTone.SUCCESS else StatusTone.WARNING,
                icon = Icons.Outlined.Phone,
                iconGradient = AccentGradients.blue,
                onClick = { onNavigate(SecurityRoutes.CALLS) },
            )
            ThinDivider()
            StatusRow(
                title = stringResource(R.string.network_title),
                supporting = stringResource(R.string.network_supporting),
                status = stringResource(network.label()),
                tone = network.tone(),
                icon = Icons.Outlined.Wifi,
                iconGradient = AccentGradients.teal,
                onClick = { onNavigate(SecurityRoutes.NETWORK) },
            )
            ThinDivider()
            StatusRow(
                title = stringResource(R.string.apps_title),
                supporting = stringResource(R.string.apps_supporting),
                status = when {
                    appsAttention == null -> stringResource(R.string.state_not_scanned)
                    appsAttention == 0 -> stringResource(R.string.state_reviewed)
                    else -> pluralStringResource(R.plurals.apps_to_review, appsAttention, appsAttention)
                },
                tone = when {
                    appsAttention == null -> StatusTone.UNKNOWN
                    appsAttention == 0 -> StatusTone.SUCCESS
                    else -> StatusTone.WARNING
                },
                icon = Icons.Outlined.Apps,
                iconGradient = AccentGradients.violet,
                onClick = { onNavigate(SecurityRoutes.APPS) },
            )
            ThinDivider()
            StatusRow(
                title = stringResource(R.string.incidents_title),
                supporting = stringResource(R.string.incidents_supporting),
                status = if (openIncidents == 0) {
                    stringResource(R.string.state_none_open)
                } else {
                    pluralStringResource(R.plurals.incidents_open, openIncidents, openIncidents)
                },
                tone = if (openIncidents == 0) StatusTone.NEUTRAL else StatusTone.HIGH,
                icon = Icons.Outlined.Report,
                iconGradient = AccentGradients.rose,
                onClick = { onNavigate(SecurityRoutes.INCIDENTS) },
            )
        }
    }
}

@Composable
private fun RecentChecksCard(state: SecurityAppUiState) {
    SecurityCard {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Text(stringResource(R.string.recent_checks_title), style = MaterialTheme.typography.titleMedium)
            if (state.recent.isEmpty()) {
                InlineEmpty(stringResource(R.string.recent_checks_empty), Icons.Outlined.History, colors = AccentGradients.blue)
            } else {
                state.recent.forEach { check ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(check.kind.label()), fontWeight = FontWeight.Medium)
                            NoteText(formatTime(check.at))
                        }
                        StatusPill(stringResource(check.level.label()), check.level.tone())
                    }
                }
                NoteText(stringResource(R.string.recent_checks_note))
            }
        }
    }
}

private data class ProtectionArea(
    val title: String,
    val supporting: String,
    val status: String,
    val tone: StatusTone,
    val icon: ImageVector,
    val colors: List<Color>,
    val route: String,
)

@Composable
fun ProtectionCenterScreen(state: SecurityAppUiState, onNavigate: (String) -> Unit) {
    val device = state.devicePosture?.level ?: RiskLevel.UNKNOWN
    val network = state.networkPosture?.level ?: RiskLevel.UNKNOWN
    val callActive = state.call.roleHeld && state.call.settings.screeningEnabled
    val otpLevel = rememberOtpPrivacyFacts()?.let(OtpPrivacyRules::level) ?: OtpPrivacyLevel.UNKNOWN
    val openIncidents = state.incidents.count { it.status != IncidentStatus.RESOLVED }
    val areas = listOf(
        ProtectionArea(
            stringResource(R.string.calls_title),
            stringResource(R.string.calls_supporting),
            stringResource(if (callActive) R.string.protection_on else R.string.protection_off),
            if (callActive) StatusTone.SUCCESS else StatusTone.WARNING,
            Icons.Outlined.Phone,
            AccentGradients.blue,
            SecurityRoutes.CALLS,
        ),
        ProtectionArea(
            stringResource(R.string.device_title),
            stringResource(R.string.device_supporting),
            stringResource(device.label()),
            device.tone(),
            Icons.Outlined.Smartphone,
            AccentGradients.indigo,
            SecurityRoutes.DEVICE,
        ),
        ProtectionArea(
            stringResource(R.string.otp_title),
            stringResource(R.string.otp_supporting),
            stringResource(otpLevel.statusLabel()),
            otpLevel.statusTone(),
            Icons.Outlined.Sms,
            AccentGradients.rose,
            SecurityRoutes.OTP_PRIVACY,
        ),
        ProtectionArea(
            stringResource(R.string.network_title),
            stringResource(R.string.network_supporting),
            stringResource(network.label()),
            network.tone(),
            Icons.Outlined.Wifi,
            AccentGradients.teal,
            SecurityRoutes.NETWORK,
        ),
        ProtectionArea(
            stringResource(R.string.apps_title),
            stringResource(R.string.apps_supporting),
            stringResource(if (state.apps == null) R.string.state_not_scanned else R.string.state_reviewed),
            if (state.apps == null) StatusTone.UNKNOWN else StatusTone.NEUTRAL,
            Icons.Outlined.Apps,
            AccentGradients.violet,
            SecurityRoutes.APPS,
        ),
        ProtectionArea(
            stringResource(R.string.incidents_title),
            stringResource(R.string.incidents_supporting),
            if (openIncidents == 0) {
                stringResource(R.string.state_none_open)
            } else {
                pluralStringResource(R.plurals.incidents_open, openIncidents, openIncidents)
            },
            if (openIncidents == 0) StatusTone.NEUTRAL else StatusTone.HIGH,
            Icons.Outlined.HealthAndSafety,
            AccentGradients.amber,
            SecurityRoutes.INCIDENTS,
        ),
        ProtectionArea(
            stringResource(R.string.family_title),
            stringResource(R.string.family_supporting),
            stringResource(R.string.state_not_connected),
            StatusTone.UNKNOWN,
            Icons.Outlined.People,
            AccentGradients.teal,
            SecurityRoutes.FAMILY,
        ),
        ProtectionArea(
            stringResource(R.string.notifications_title),
            stringResource(R.string.notifications_supporting),
            stringResource(R.string.state_not_connected),
            StatusTone.UNKNOWN,
            Icons.Outlined.Notifications,
            AccentGradients.slate,
            SecurityRoutes.NOTIFICATIONS,
        ),
    )
    ScreenColumn {
        ProtectionSummaryPanel(ProtectionTally.of(areas.map { it.tone }))
        NoteText(stringResource(R.string.protection_summary_body))
        SecurityCard {
            Column {
                areas.forEachIndexed { index, area ->
                    if (index > 0) ThinDivider()
                    StatusRow(
                        title = area.title,
                        supporting = area.supporting,
                        status = area.status,
                        tone = area.tone,
                        icon = area.icon,
                        iconGradient = area.colors,
                        onClick = { onNavigate(area.route) },
                    )
                }
            }
        }
    }
}

@Composable
fun ScanCenterScreen(onNavigate: (String) -> Unit, onCheck: (ManualCheckMode) -> Unit) {
    ScreenColumn {
        NoteText(stringResource(R.string.scan_center_body))
        SectionRow(stringResource(R.string.quick_actions_title))
        QuickActionGrid(onNavigate = onNavigate, onCheck = onCheck)
        SectionRow(stringResource(R.string.scan_device_section))
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            ToolTile(
                title = stringResource(R.string.apps_title),
                subtitle = stringResource(R.string.apps_supporting),
                icon = Icons.Outlined.Apps,
                colors = AccentGradients.violet,
                onClick = { onNavigate(SecurityRoutes.APPS) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ToolTile(
                title = stringResource(R.string.device_title),
                subtitle = stringResource(R.string.device_supporting),
                icon = Icons.Outlined.Smartphone,
                colors = AccentGradients.indigo,
                onClick = { onNavigate(SecurityRoutes.DEVICE) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        ToolTile(
            title = stringResource(R.string.network_title),
            subtitle = stringResource(R.string.network_supporting),
            icon = Icons.Outlined.Wifi,
            colors = AccentGradients.teal,
            onClick = { onNavigate(SecurityRoutes.NETWORK) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The all-clear celebration plays once per app launch, not every time Home is shown. */
private object CelebrationOnce {
    private var shown = false

    fun claim(): Boolean {
        if (shown) return false
        shown = true
        return true
    }
}
