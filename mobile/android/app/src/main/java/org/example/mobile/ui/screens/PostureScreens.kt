package org.example.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import androidx.compose.ui.graphics.Color
import org.example.mobile.ui.components.HeroScoreRing
import org.example.mobile.ui.components.HeroWhiteButton
import org.example.mobile.ui.components.InsetDivider
import org.example.mobile.ui.components.InsetGroup
import org.example.mobile.ui.components.InsetRow
import org.example.mobile.ui.components.VividHero
import org.example.mobile.ui.components.entrance
import org.example.mobile.ui.components.heroColors
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.posture.AppAssessment
import org.example.mobile.core.domain.posture.CheckState
import org.example.mobile.core.domain.posture.DeviceCheck
import org.example.mobile.core.domain.posture.DeviceFacts
import org.example.mobile.core.domain.posture.NetworkAssessment
import org.example.mobile.core.domain.posture.NetworkFacts
import org.example.mobile.core.domain.posture.PostureAssessment
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.ConsolePanel
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.Eyebrow
import org.example.mobile.ui.components.GaugeRing
import org.example.mobile.ui.components.InfoRow
import org.example.mobile.ui.components.RowKind
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.components.riskColor
import org.example.mobile.ui.components.tone
import org.example.mobile.ui.text.label
import org.example.mobile.ui.text.recommendation
import org.example.mobile.ui.theme.SecuritySpacing

/**
 * Colourful posture hero: gradient by risk level (unknown stays navy, never green), animated
 * score ring, level, explanation and a white re-check button.
 */
@Composable
private fun PostureHeader(
    title: String,
    level: RiskLevel,
    score: Int?,
    caption: String,
    body: String,
    onRefresh: () -> Unit,
) {
    val colors = heroColors(level)
    VividHero(colors, Modifier.entrance(0)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroScoreRing(score, caption, size = 108.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                Eyebrow(title, color = Color.White.copy(alpha = 0.85f))
                Text(
                    stringResource(level.label()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
            }
        }
        HeroWhiteButton(stringResource(R.string.action_recheck), textColor = colors.first(), onClick = onRefresh)
        Text(
            stringResource(R.string.home_hero_foot),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

/** SRS 5.8 device security. Indicators are reported as indicators, never as proof. */
@Composable
fun DeviceHealthScreen(posture: PostureAssessment?, facts: DeviceFacts?, onRefresh: () -> Unit) {
    val context = LocalContext.current
    ScreenColumn {
        val level = posture?.level ?: RiskLevel.UNKNOWN
        PostureHeader(
            title = stringResource(R.string.device_score_title),
            level = level,
            score = posture?.securityScore,
            caption = stringResource(R.string.device_score_caption),
            body = stringResource(if (posture?.securityScore == null) R.string.device_score_unknown else level.descriptionForDevice()),
            onRefresh = onRefresh,
        )
        val checks = posture?.checks.orEmpty()
        val attention = checks.filter { it.state == CheckState.ATTENTION }
        if (attention.isNotEmpty()) {
            TitledCard(title = stringResource(R.string.device_attention_title), modifier = Modifier.entrance(1)) {
                attention.forEach { result ->
                    Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                        InfoRow(
                            stringResource(result.check.label()),
                            RowKind.FINDING,
                            supporting = stringResource(result.check.recommendation()),
                        )
                        val fix: (() -> Boolean)? = when (result.check) {
                            DeviceCheck.SCREEN_LOCK -> ({ ExternalActions.openSecuritySettings(context) })
                            DeviceCheck.PATCH_LEVEL, DeviceCheck.PATCH_VERY_OLD, DeviceCheck.OS_VERSION ->
                                ({ ExternalActions.openSystemUpdate(context) })
                            DeviceCheck.DEVELOPER_OPTIONS, DeviceCheck.USB_DEBUGGING ->
                                ({ ExternalActions.openDeveloperSettings(context) })
                            else -> null
                        }
                        if (fix != null) {
                            TextButton(onClick = { fix() }, modifier = Modifier.padding(start = 36.dp).heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.action_open_settings))
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    null,
                                    Modifier.padding(start = SecuritySpacing.xxs).size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        InsetGroup(header = stringResource(R.string.device_all_checks), modifier = Modifier.entrance(2)) {
            checks.forEachIndexed { index, result ->
                if (index > 0) InsetDivider(startIndent = SecuritySpacing.md)
                InsetRow(
                    title = stringResource(result.check.label()),
                    value = stringResource(result.state.label()),
                    valueTone = when (result.state) {
                        CheckState.PASS -> StatusTone.SUCCESS
                        CheckState.ATTENTION -> StatusTone.WARNING
                        CheckState.UNKNOWN -> StatusTone.UNKNOWN
                    },
                )
            }
        }
        if (facts != null) {
            TitledCard(title = stringResource(R.string.device_available_facts)) {
                FactLine(stringResource(R.string.device_android_version), facts.androidRelease)
                FactLine(stringResource(R.string.device_api_level), facts.apiLevel.toString())
                FactLine(
                    stringResource(R.string.device_security_patch),
                    facts.securityPatch ?: stringResource(R.string.value_unknown),
                )
                FactLine(stringResource(R.string.device_screen_lock), yesNo(facts.screenLockEnabled))
            }
        }
        NoteText(stringResource(R.string.device_indicator_note))
    }
}

private fun RiskLevel.descriptionForDevice(): Int = when (this) {
    RiskLevel.LOW -> R.string.device_desc_low
    RiskLevel.MODERATE -> R.string.device_desc_moderate
    RiskLevel.HIGH, RiskLevel.CRITICAL -> R.string.device_desc_high
    RiskLevel.UNKNOWN -> R.string.device_score_unknown
}

@Composable
private fun FactLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun yesNo(value: Boolean?): String = stringResource(
    when (value) {
        true -> R.string.value_yes
        false -> R.string.value_no
        null -> R.string.value_unknown
    },
)

/** SRS 5.9: connection posture only; traffic and content are never inspected. */
@Composable
fun NetworkScreen(assessment: NetworkAssessment?, facts: NetworkFacts?, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val level = assessment?.level ?: RiskLevel.UNKNOWN
    ScreenColumn {
        PostureHeader(
            title = stringResource(R.string.network_title),
            level = level,
            score = assessment?.score,
            caption = stringResource(R.string.risk_score_caption),
            body = stringResource(level.networkDescription()),
            onRefresh = onRefresh,
        )
        if (facts != null) {
            TitledCard(title = stringResource(R.string.network_details_title)) {
                FactLine(stringResource(R.string.network_type), stringResource(facts.type.label()))
                if (facts.type == NetworkType.WIFI) {
                    FactLine(
                        stringResource(R.string.network_wifi_security),
                        stringResource(facts.wifiSecurity?.label() ?: R.string.wifi_unknown),
                    )
                }
                FactLine(stringResource(R.string.network_vpn), yesNo(facts.vpnActive))
                FactLine(stringResource(R.string.network_validated), yesNo(facts.validated))
            }
        }
        val findings = assessment?.findings.orEmpty()
        TitledCard(title = stringResource(R.string.result_findings_title)) {
            if (findings.isEmpty()) {
                InfoRow(
                    stringResource(if (level == RiskLevel.LOW) R.string.network_no_findings else R.string.network_not_enough),
                    if (level == RiskLevel.LOW) RowKind.PASS else RowKind.UNKNOWN,
                )
            }
            findings.forEach { InfoRow(stringResource(it.label()), RowKind.FINDING) }
            if (findings.isNotEmpty()) {
                InfoRow(stringResource(R.string.advice_avoid_payments_network), RowKind.ADVICE)
            }
        }
        OutlinedButton(
            onClick = { ExternalActions.openWifiSettings(context) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.action_wifi_settings)) }
        NoteText(stringResource(R.string.network_privacy_note))
    }
}

private fun RiskLevel.networkDescription(): Int = when (this) {
    RiskLevel.LOW -> R.string.network_desc_low
    RiskLevel.UNKNOWN -> R.string.network_desc_unknown
    else -> R.string.network_desc_risky
}

/** SRS 5.7 application privacy review. The app never removes permissions or apps itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppPrivacyScreen(apps: List<AppAssessment>?, loading: Boolean, onLoad: () -> Unit) {
    val context = LocalContext.current
    var onlyAttention by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { if (apps == null) onLoad() }
    ScreenColumn {
        NoteText(stringResource(R.string.apps_intro))
        if (apps == null || loading) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.heightIn(max = 24.dp))
                Text(stringResource(R.string.apps_loading))
            }
            return@ScreenColumn
        }
        val attention = apps.filter { it.level >= RiskLevel.MODERATE }
        SecurityCard {
            Row(
                Modifier.padding(SecuritySpacing.md),
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        pluralStringResource(R.plurals.apps_reviewed, apps.size, apps.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(pluralStringResource(R.plurals.apps_to_review, attention.size, attention.size))
                }
                TextButton(onClick = onLoad) {
                    Icon(Icons.Outlined.Refresh, null)
                    Text(stringResource(R.string.action_recheck), Modifier.padding(start = SecuritySpacing.xs))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
            FilterChip(
                selected = onlyAttention,
                onClick = { onlyAttention = true },
                label = { Text(stringResource(R.string.apps_filter_attention)) },
            )
            FilterChip(
                selected = !onlyAttention,
                onClick = { onlyAttention = false },
                label = { Text(stringResource(R.string.apps_filter_all)) },
            )
        }
        val shown = if (onlyAttention) attention else apps
        if (shown.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.apps_none_title),
                message = stringResource(R.string.apps_none_body),
                icon = Icons.Outlined.Apps,
                colors = AccentGradients.teal,
            )
        }
        shown.forEach { item ->
            SecurityCard {
                Column(
                    Modifier.padding(SecuritySpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.app.label, style = MaterialTheme.typography.titleSmall)
                            NoteText(stringResource(item.app.installSource.label()))
                        }
                        StatusPill(stringResource(item.level.label()), item.level.tone())
                    }
                    if (item.app.permissions.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
                            item.app.permissions.sortedByDescending { it.high }.forEach { permission ->
                                AssistChip(onClick = {}, label = { Text(stringResource(permission.label())) })
                            }
                        }
                    }
                    if (item.accessibilityWithOverlay) {
                        InfoRow(stringResource(R.string.apps_combo_warning), RowKind.FINDING)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                        OutlinedButton(
                            onClick = { ExternalActions.openAppSettings(context, item.app.packageName) },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        ) { Text(stringResource(R.string.action_manage_permissions)) }
                        if (!item.app.isSystem) {
                            Button(
                                onClick = { ExternalActions.requestUninstall(context, item.app.packageName) },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            ) { Text(stringResource(R.string.action_uninstall)) }
                        }
                    }
                }
            }
        }
        NoteText(stringResource(R.string.apps_note))
    }
}
