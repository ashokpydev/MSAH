package org.example.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.DeviceSecuritySnapshot
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.ManualPreview
import org.example.mobile.core.domain.ManualPreviewStatus
import org.example.mobile.core.domain.NetworkSecuritySnapshot
import org.example.mobile.core.domain.NetworkType
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.FeatureCard
import org.example.mobile.ui.components.MetricCard
import org.example.mobile.ui.components.SectionHeader
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.UnavailableState
import org.example.mobile.ui.navigation.FeatureGroup
import org.example.mobile.ui.navigation.SecurityFeature
import org.example.mobile.ui.state.ManualCheckMode
import org.example.mobile.ui.state.ManualCheckUiState
import org.example.mobile.ui.state.SecurityAppUiState
import org.example.mobile.ui.theme.SecuritySpacing

@Composable
fun HomeScreen(
    state: SecurityAppUiState,
    onRunDeviceCheck: () -> Unit,
    onOpenFeature: (SecurityFeature) -> Unit,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.lg),
    ) {
        Text(
            stringResource(R.string.home_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SecurityCard {
            Column(
                modifier = Modifier.padding(SecuritySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeader(stringResource(R.string.assessment_title))
                    StatusPill(
                        label = stringResource(
                            if (state.deviceStatus == null) {
                                R.string.assessment_not_assessed
                            } else {
                                R.string.assessment_complete
                            },
                        ),
                        tone = if (state.deviceStatus == null) {
                            StatusTone.WARNING
                        } else {
                            StatusTone.NEUTRAL
                        },
                    )
                }
                Text(
                    stringResource(R.string.assessment_no_score),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.assessment_explanation),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onRunDeviceCheck,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Security, contentDescription = null)
                    Text(
                        stringResource(R.string.run_device_check),
                        modifier = Modifier.padding(start = SecuritySpacing.xs),
                    )
                }
                Text(
                    stringResource(R.string.assessment_scope_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionHeader(
            title = stringResource(R.string.metrics_title),
            supportingText = stringResource(R.string.metric_modules_none),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            MetricCard(
                title = stringResource(R.string.metric_threats_blocked),
                value = stringResource(R.string.metric_not_connected),
                supportingText = stringResource(R.string.metric_not_connected),
                icon = Icons.Outlined.Security,
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = stringResource(R.string.metric_active_modules),
                value = stringResource(R.string.metric_modules_none),
                supportingText = stringResource(R.string.metric_modules_none),
                icon = Icons.Outlined.CheckCircle,
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader(
            title = stringResource(R.string.protection_center_title),
            supportingText = stringResource(R.string.protection_summary),
        )
        listOf(
            SecurityFeature.CALL,
            SecurityFeature.MESSAGE,
            SecurityFeature.URL,
            SecurityFeature.DEVICE,
            SecurityFeature.NETWORK,
        ).forEach { feature ->
            FeatureCard(
                title = stringResource(feature.title),
                description = stringResource(feature.description),
                status = stringResource(feature.availability.label),
                icon = feature.icon,
                tone = feature.availability.tone.toStatusTone(),
                onClick = { onOpenFeature(feature) },
            )
        }

        SecurityCard {
            Column(
                modifier = Modifier.padding(SecuritySpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            ) {
                SectionHeader(
                    title = stringResource(R.string.home_assistant_title),
                    supportingText = stringResource(R.string.home_assistant_body),
                )
                Button(
                    onClick = onOpenAssistant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.open_assistant))
                }
            }
        }

        SectionHeader(title = stringResource(R.string.recent_activity))
        EmptyState(
            title = stringResource(R.string.no_security_events),
            message = stringResource(R.string.no_security_events_body),
            icon = Icons.Outlined.Notifications,
        )
        Text(
            stringResource(R.string.privacy_local_only),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ProtectionCenterScreen(
    onOpenFeature: (SecurityFeature) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.lg),
    ) {
        Text(
            stringResource(R.string.protection_summary),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FeatureGroup.entries.forEach { group ->
            SectionHeader(title = stringResource(group.title))
            SecurityFeature.entries
                .filter { it.group == group }
                .forEach { feature ->
                    FeatureCard(
                        title = stringResource(feature.title),
                        description = stringResource(feature.description),
                        status = stringResource(feature.availability.label),
                        icon = feature.icon,
                        tone = feature.availability.tone.toStatusTone(),
                        onClick = { onOpenFeature(feature) },
                    )
                }
        }
    }
}

@Composable
fun ScanCenterScreen(
    onOpenMessageCheck: () -> Unit,
    onOpenUrlCheck: () -> Unit,
    onOpenFeature: (SecurityFeature) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        Text(
            stringResource(R.string.scan_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FeatureCard(
            title = stringResource(R.string.scan_message_action),
            description = stringResource(R.string.feature_message_description),
            status = stringResource(R.string.state_local_preview),
            icon = SecurityFeature.MESSAGE.icon,
            tone = StatusTone.NEUTRAL,
            onClick = onOpenMessageCheck,
        )
        FeatureCard(
            title = stringResource(R.string.scan_url_action),
            description = stringResource(R.string.feature_url_description),
            status = stringResource(R.string.state_local_preview),
            icon = SecurityFeature.URL.icon,
            tone = StatusTone.NEUTRAL,
            onClick = onOpenUrlCheck,
        )
        FeatureCard(
            title = stringResource(R.string.scan_qr_action),
            description = stringResource(R.string.feature_qr_description),
            status = stringResource(R.string.state_not_implemented),
            icon = SecurityFeature.QR_UPI.icon,
            onClick = { onOpenFeature(SecurityFeature.QR_UPI) },
        )
        FeatureCard(
            title = stringResource(R.string.scan_financial_action),
            description = stringResource(R.string.feature_financial_description),
            status = stringResource(R.string.state_not_connected),
            icon = Icons.Outlined.Payment,
            onClick = { onOpenFeature(SecurityFeature.FINANCIAL) },
        )
        FeatureCard(
            title = stringResource(R.string.scan_apps_action),
            description = stringResource(R.string.feature_app_description),
            status = stringResource(R.string.state_not_supported),
            icon = SecurityFeature.APPLICATIONS.icon,
            onClick = { onOpenFeature(SecurityFeature.APPLICATIONS) },
        )
        FeatureCard(
            title = stringResource(R.string.scan_device_action),
            description = stringResource(R.string.feature_device_description),
            status = stringResource(R.string.state_not_assessed),
            icon = SecurityFeature.DEVICE.icon,
            onClick = { onOpenFeature(SecurityFeature.DEVICE) },
        )
    }
}

@Composable
fun ManualCheckScreen(
    state: ManualCheckUiState,
    onModeChange: (ManualCheckMode) -> Unit,
    onMessageChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onClear: () -> Unit,
    onAnalyze: () -> Unit,
    onOpenReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isMessage = state.mode == ManualCheckMode.MESSAGE
    val currentInput = state.currentInput
    val maxLength = if (isMessage) {
        org.example.mobile.core.domain.LocalPreviewAnalyzer.MAX_MESSAGE_LENGTH
    } else {
        org.example.mobile.core.domain.LocalPreviewAnalyzer.MAX_URL_LENGTH
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        Text(
            stringResource(R.string.manual_privacy_notice),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
            FilterChip(
                selected = isMessage,
                onClick = { onModeChange(ManualCheckMode.MESSAGE) },
                label = { Text(stringResource(R.string.manual_message_tab)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            FilterChip(
                selected = !isMessage,
                onClick = { onModeChange(ManualCheckMode.URL) },
                label = { Text(stringResource(R.string.manual_url_tab)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        OutlinedTextField(
            value = currentInput,
            onValueChange = if (isMessage) onMessageChange else onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(
                    stringResource(
                        if (isMessage) R.string.manual_message_label else R.string.manual_url_label,
                    ),
                )
            },
            placeholder = {
                Text(
                    stringResource(
                        if (isMessage) {
                            R.string.manual_message_placeholder
                        } else {
                            R.string.manual_url_placeholder
                        },
                    ),
                )
            },
            minLines = if (isMessage) 5 else 1,
            maxLines = if (isMessage) 8 else 1,
            keyboardOptions = KeyboardOptions(
                capitalization = if (isMessage) {
                    KeyboardCapitalization.Sentences
                } else {
                    KeyboardCapitalization.None
                },
                keyboardType = if (isMessage) KeyboardType.Text else KeyboardType.Uri,
            ),
            supportingText = {
                Text(stringResource(R.string.manual_chars, currentInput.length, maxLength))
            },
        )
        if (state.inputWasTrimmed) {
            Text(
                stringResource(R.string.manual_trimmed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
            TextButton(
                onClick = {
                    val clip = clipboard.primaryClip
                    if (clip != null && clip.itemCount > 0) {
                        val text = clip.getItemAt(0).coerceToText(context).toString()
                        if (isMessage) onMessageChange(text) else onUrlChange(text)
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.manual_paste))
            }
            TextButton(
                onClick = onClear,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = currentInput.isNotEmpty(),
            ) {
                Text(stringResource(R.string.manual_clear))
            }
        }
        Button(
            onClick = onAnalyze,
            enabled = state.canAnalyze,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.manual_analyze))
        }
        if (state.result != null) {
            TextButton(
                onClick = onOpenReport,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.open_security_report))
            }
        }
        Text(
            stringResource(
                if (isMessage) R.string.manual_message_disclaimer else R.string.manual_url_disclaimer,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AnimatedVisibility(state.result != null) {
            state.result?.let { ManualPreviewResult(it) }
        }
    }
}

@Composable
private fun ManualPreviewResult(result: ManualPreview) {
    val tone = when (result.status) {
        ManualPreviewStatus.NEEDS_REVIEW -> StatusTone.WARNING
        ManualPreviewStatus.NO_OBVIOUS_INDICATORS -> StatusTone.NEUTRAL
        ManualPreviewStatus.REPUTATION_UNKNOWN -> StatusTone.WARNING
        ManualPreviewStatus.INVALID_INPUT -> StatusTone.CRITICAL
    }
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val localizedActions = result.actions.map { stringResource(it.stringResourceId()) }
    val recommendationsLabel = stringResource(R.string.manual_recommendations)
    SecurityCard {
        Column(
            modifier = Modifier.padding(SecuritySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Text(stringResource(R.string.manual_result_title), style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = stringResource(result.status.labelResourceId()),
                tone = tone,
            )
            Text(
                stringResource(result.title.stringResourceId()),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                stringResource(result.summary.stringResourceId()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (result.indicators.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.manual_indicators))
                result.indicators.forEach { item ->
                    Text(
                        text = "• ${stringResource(item.stringResourceId())}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (result.actions.isNotEmpty()) {
                SectionHeader(title = stringResource(R.string.manual_recommendations))
                result.actions.forEach { item ->
                    Text(
                        text = "• ${stringResource(item.stringResourceId())}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(
                    onClick = {
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(recommendationsLabel, localizedActions.joinToString("\n")),
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Text(
                        stringResource(R.string.copy_recommendations),
                        modifier = Modifier.padding(start = SecuritySpacing.xs),
                    )
                }
            }
        }
    }
}

@Composable
fun AssistantScreen(
    onOpenMessageCheck: () -> Unit,
    onOpenUrlCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        UnavailableState(
            title = stringResource(R.string.assistant_not_available),
            message = stringResource(R.string.assistant_not_connected_body),
        )
        EmptyState(
            title = stringResource(R.string.assistant_empty_history),
            message = stringResource(R.string.assistant_empty_history_body),
            icon = Icons.Outlined.Security,
        )
        Text(
            stringResource(R.string.assistant_suggestions),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onOpenMessageCheck,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.scan_message_action))
        }
        TextButton(
            onClick = onOpenUrlCheck,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Link, contentDescription = null)
            Text(
                stringResource(R.string.scan_url_action),
                modifier = Modifier.padding(start = SecuritySpacing.xs),
            )
        }
        OutlinedTextField(
            value = "",
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            enabled = false,
            label = { Text(stringResource(R.string.assistant_title)) },
            placeholder = { Text(stringResource(R.string.assistant_composer_unavailable)) },
        )
    }
}

@Composable
fun SettingsScreen(
    state: SecurityAppUiState,
    onThemeChange: (ThemePreference) -> Unit,
    onLanguageChange: (LanguagePreference) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.lg),
    ) {
        PreferenceGroup(title = stringResource(R.string.settings_appearance)) {
            PreferenceChoices(
                label = stringResource(R.string.settings_theme),
                selected = state.themePreference,
                values = ThemePreference.entries,
                valueLabel = {
                    stringResource(
                        when (it) {
                            ThemePreference.SYSTEM -> R.string.theme_system
                            ThemePreference.LIGHT -> R.string.theme_light
                            ThemePreference.DARK -> R.string.theme_dark
                        },
                    )
                },
                onSelect = onThemeChange,
            )
            PreferenceChoices(
                label = stringResource(R.string.settings_language),
                selected = state.languagePreference,
                values = LanguagePreference.entries,
                valueLabel = {
                    stringResource(
                        when (it) {
                            LanguagePreference.SYSTEM -> R.string.language_system
                            LanguagePreference.ENGLISH -> R.string.language_english
                            LanguagePreference.TELUGU -> R.string.language_telugu
                        },
                    )
                },
                onSelect = onLanguageChange,
            )
        }
        PreferenceGroup(title = stringResource(R.string.settings_services)) {
            Text(
                stringResource(R.string.settings_backend_status),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.settings_backend_unavailable),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.assistant_not_connected_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PreferenceGroup(title = stringResource(R.string.settings_privacy)) {
            Text(
                stringResource(R.string.settings_privacy_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.privacy_permissions_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PreferenceGroup(title = stringResource(R.string.settings_support)) {
            SettingsLink(
                title = stringResource(R.string.settings_account),
                icon = Icons.Outlined.AccountCircle,
                onClick = { onNavigate(org.example.mobile.ui.navigation.SecurityRoutes.ACCOUNT) },
            )
            SettingsLink(
                title = stringResource(R.string.settings_notifications),
                icon = Icons.Outlined.Notifications,
                onClick = { onNavigate(org.example.mobile.ui.navigation.SecurityRoutes.NOTIFICATIONS) },
            )
            SettingsLink(
                title = stringResource(R.string.settings_incidents),
                icon = Icons.Outlined.Info,
                onClick = { onNavigate(org.example.mobile.ui.navigation.SecurityRoutes.INCIDENTS) },
            )
            SettingsLink(
                title = stringResource(R.string.settings_family),
                icon = Icons.Outlined.Lock,
                onClick = { onNavigate(org.example.mobile.ui.navigation.SecurityRoutes.FAMILY) },
            )
        }
        Text(
            stringResource(R.string.application_identity_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slides = listOf(
        R.string.onboarding_title_1 to R.string.onboarding_body_1,
        R.string.onboarding_title_2 to R.string.onboarding_body_2,
        R.string.onboarding_title_3 to R.string.onboarding_body_3,
    )
    val pageState = rememberSaveable { mutableIntStateOf(0) }
    val page = pageState.intValue.coerceIn(0, slides.lastIndex)
    val setPage: (Int) -> Unit = { pageState.intValue = it.coerceIn(0, slides.lastIndex) }
    androidx.compose.animation.Crossfade(
        targetState = page,
        label = "onboarding-page",
    ) { visiblePage ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SecuritySpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onComplete) {
                    Text(stringResource(R.string.action_skip))
                }
            }
            SecurityCard {
                Column(
                    modifier = Modifier.padding(SecuritySpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
                ) {
                    Icon(
                        Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        stringResource(slides[visiblePage].first),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        stringResource(slides[visiblePage].second),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(R.string.onboarding_page, visiblePage + 1, slides.size),
                modifier = Modifier.align(Alignment.CenterHorizontally),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            ) {
                if (visiblePage > 0) {
                    TextButton(
                        onClick = { setPage(visiblePage - 1) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                }
                Button(
                    onClick = {
                        if (visiblePage == slides.lastIndex) onComplete() else setPage(visiblePage + 1)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (visiblePage == slides.lastIndex) {
                                R.string.action_get_started
                            } else {
                                R.string.action_continue
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun SecurityFeatureScreen(
    feature: SecurityFeature,
    state: SecurityAppUiState,
    onRunDeviceCheck: () -> Unit,
    onRefreshNetwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SecuritySpacing.lg, vertical = SecuritySpacing.md),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(
            title = stringResource(feature.title),
            supportingText = stringResource(feature.description),
        )
        when (feature) {
            SecurityFeature.CALL -> CallProtectionDetails()
            SecurityFeature.MESSAGE,
            SecurityFeature.URL,
            -> UnavailableState(
                title = stringResource(R.string.feature_unavailable_title),
                message = stringResource(R.string.feature_unavailable_body),
            )

            SecurityFeature.QR_UPI -> UnavailableState(
                title = stringResource(R.string.qr_title),
                message = stringResource(R.string.qr_unavailable),
            )

            SecurityFeature.FINANCIAL -> UnavailableState(
                title = stringResource(R.string.financial_title),
                message = stringResource(R.string.financial_unavailable),
            )

            SecurityFeature.APPLICATIONS -> UnavailableState(
                title = stringResource(R.string.apps_title),
                message = stringResource(R.string.apps_unavailable),
            )

            SecurityFeature.DEVICE -> DeviceSecurityDetails(
                snapshot = state.deviceStatus,
                onRunCheck = onRunDeviceCheck,
            )

            SecurityFeature.NETWORK -> NetworkSecurityDetails(
                snapshot = state.networkStatus,
                onRefresh = onRefreshNetwork,
            )

            SecurityFeature.PRIVACY -> UnavailableState(
                title = stringResource(R.string.privacy_title),
                message = stringResource(R.string.privacy_data_summary),
            )

            SecurityFeature.INCIDENTS -> UnavailableState(
                title = stringResource(R.string.incidents_title),
                message = stringResource(R.string.incidents_unavailable),
            )

            SecurityFeature.FAMILY -> UnavailableState(
                title = stringResource(R.string.family_title),
                message = stringResource(R.string.family_unavailable),
            )

            SecurityFeature.NOTIFICATIONS -> UnavailableState(
                title = stringResource(R.string.notifications_title),
                message = stringResource(R.string.notifications_unavailable),
            )
        }
        Text(
            stringResource(R.string.feature_unavailable_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CallProtectionDetails() {
    UnavailableState(
        title = stringResource(R.string.call_title),
        message = stringResource(R.string.call_unavailable),
    )
    StatusDetail(
        label = stringResource(R.string.call_screening_status),
        value = stringResource(R.string.state_not_implemented),
    )
    StatusDetail(
        label = stringResource(R.string.call_blocking_status),
        value = stringResource(R.string.state_disabled),
    )
    Text(
        stringResource(R.string.unknown_reputation),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DeviceSecurityDetails(
    snapshot: DeviceSecuritySnapshot?,
    onRunCheck: () -> Unit,
) {
    if (snapshot == null) {
        UnavailableState(
            title = stringResource(R.string.state_not_assessed),
            message = stringResource(R.string.device_not_assessed),
        )
        Button(
            onClick = onRunCheck,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.run_device_check))
        }
    } else {
        StatusDetail(
            label = stringResource(R.string.device_android_version),
            value = snapshot.androidRelease,
        )
        StatusDetail(
            label = stringResource(R.string.device_api_level),
            value = snapshot.apiLevel.toString(),
        )
        StatusDetail(
            label = stringResource(R.string.device_security_patch),
            value = snapshot.securityPatch ?: stringResource(R.string.value_unknown),
        )
        StatusDetail(
            label = stringResource(R.string.device_screen_lock),
            value = when (snapshot.screenLockEnabled) {
                true -> stringResource(R.string.value_yes)
                false -> stringResource(R.string.value_no)
                null -> stringResource(R.string.value_unknown)
            },
        )
        StatusDetail(
            label = stringResource(R.string.device_root_status),
            value = stringResource(R.string.value_unknown),
        )
        StatusDetail(
            label = stringResource(R.string.device_integrity_status),
            value = stringResource(R.string.value_unknown),
        )
        Button(
            onClick = onRunCheck,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Refresh, contentDescription = null)
            Text(
                stringResource(R.string.action_retry),
                modifier = Modifier.padding(start = SecuritySpacing.xs),
            )
        }
    }
    Text(
        stringResource(R.string.device_scope_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NetworkSecurityDetails(
    snapshot: NetworkSecuritySnapshot?,
    onRefresh: () -> Unit,
) {
    if (snapshot == null) {
        UnavailableState(
            title = stringResource(R.string.state_not_assessed),
            message = stringResource(R.string.device_not_assessed),
        )
    } else {
        StatusDetail(
            label = stringResource(R.string.network_type),
            value = stringResource(snapshot.networkType.stringResourceId()),
        )
        StatusDetail(
            label = stringResource(R.string.network_vpn),
            value = stringResource(
                if (snapshot.vpnActive == true) {
                    R.string.network_vpn_active
                } else if (snapshot.vpnActive == false) {
                    R.string.network_vpn_inactive
                } else {
                    R.string.network_vpn_unknown
                },
            ),
        )
    }
    StatusDetail(
        label = stringResource(R.string.network_protection),
        value = stringResource(R.string.state_not_implemented),
    )
    UnavailableState(
        title = stringResource(R.string.feature_unavailable_title),
        message = stringResource(R.string.network_protection_unavailable),
    )
    TextButton(
        onClick = onRefresh,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(Icons.Outlined.Refresh, contentDescription = null)
        Text(
            stringResource(R.string.action_retry),
            modifier = Modifier.padding(start = SecuritySpacing.xs),
        )
    }
}

@Composable
private fun StatusDetail(
    label: String,
    value: String,
) {
    SecurityCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun AccountScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(title = stringResource(R.string.account_title))
        UnavailableState(
            title = stringResource(R.string.state_not_connected),
            message = stringResource(R.string.account_not_configured),
        )
    }
}

@Composable
fun NotificationsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(title = stringResource(R.string.notifications_title))
        EmptyState(
            title = stringResource(R.string.notifications_empty),
            message = stringResource(R.string.notifications_unavailable),
            icon = Icons.Outlined.Notifications,
        )
    }
}

@Composable
fun IncidentsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(title = stringResource(R.string.incidents_title))
        EmptyState(
            title = stringResource(R.string.incidents_empty),
            message = stringResource(R.string.incidents_unavailable),
            icon = Icons.Outlined.Info,
        )
    }
}

@Composable
fun FamilyScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(title = stringResource(R.string.family_title))
        UnavailableState(
            title = stringResource(R.string.state_not_connected),
            message = stringResource(R.string.family_unavailable),
        )
    }
}

@Composable
fun SecurityReportScreen(
    result: ManualPreview?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        SectionHeader(title = stringResource(R.string.report_title))
        if (result == null) {
            EmptyState(
                title = stringResource(R.string.report_unknown),
                message = stringResource(R.string.report_no_result),
                icon = Icons.Outlined.Info,
            )
        } else {
            StatusPill(
                label = stringResource(result.status.labelResourceId()),
                tone = when (result.status) {
                    ManualPreviewStatus.NEEDS_REVIEW -> StatusTone.WARNING
                    ManualPreviewStatus.NO_OBVIOUS_INDICATORS -> StatusTone.NEUTRAL
                    ManualPreviewStatus.REPUTATION_UNKNOWN -> StatusTone.WARNING
                    ManualPreviewStatus.INVALID_INPUT -> StatusTone.CRITICAL
                },
            )
            Text(stringResource(result.title.stringResourceId()), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(result.summary.stringResourceId()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UnavailableState(
                title = stringResource(R.string.report_not_saved),
                message = stringResource(R.string.report_storage_unavailable),
            )
        }
    }
}

@Composable
private fun PreferenceGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    SecurityCard {
        Column(
            modifier = Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun <T> PreferenceChoices(
    label: String,
    selected: T,
    values: List<T>,
    valueLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        values.forEach { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(valueLabel(value)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun SettingsLink(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = { Icon(Icons.Outlined.ArrowForward, contentDescription = null) },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
    )
}

private fun NetworkType.stringResourceId(): Int = when (this) {
    NetworkType.WIFI -> R.string.network_wifi
    NetworkType.MOBILE -> R.string.network_mobile
    NetworkType.ETHERNET -> R.string.network_ethernet
    NetworkType.VPN -> R.string.network_vpn_type
    NetworkType.OTHER -> R.string.network_other
    NetworkType.OFFLINE -> R.string.network_offline
    NetworkType.UNKNOWN -> R.string.network_unknown
}

private fun org.example.mobile.ui.navigation.FeatureTone.toStatusTone(): StatusTone = when (this) {
    org.example.mobile.ui.navigation.FeatureTone.NEUTRAL -> StatusTone.NEUTRAL
    org.example.mobile.ui.navigation.FeatureTone.WARNING -> StatusTone.WARNING
}
