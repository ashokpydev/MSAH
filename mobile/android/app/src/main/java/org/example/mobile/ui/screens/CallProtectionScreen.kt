package org.example.mobile.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import org.example.mobile.R
import org.example.mobile.ui.components.securitySwitchColors
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import org.example.mobile.ui.components.InlineEmpty
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.PhoneLocked
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.HeroStat
import org.example.mobile.ui.components.PageHero
import org.example.mobile.ui.components.heroColors
import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.call.NumberEntry
import org.example.mobile.core.domain.call.PhoneNumbers
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.state.CallUiState
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.SecuritySpacing

data class CallActions(
    val onRoleChecked: (Boolean) -> Unit,
    val onScreeningChange: (Boolean) -> Unit,
    val onAutoBlockChange: (Boolean) -> Unit,
    val onBlock: (String) -> Boolean,
    val onAllow: (String) -> Boolean,
    val onReport: (String, ReportCategory) -> Boolean,
    val onRemove: (String) -> Unit,
    val onClearHistory: () -> Unit,
)

/** SRS 5.1. Screening needs the system call-screening role, which the user grants. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallProtectionScreen(state: CallUiState, actions: CallActions) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        actions.onRoleChecked(ExternalActions.isCallScreeningRoleHeld(context))
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            actions.onRoleChecked(ExternalActions.isCallScreeningRoleHeld(context))
        }
    }
    var number by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ReportCategory.SPAM) }
    var feedback by rememberSaveable { mutableStateOf<Int?>(null) }

    ScreenColumn {
        val active = state.roleHeld && state.settings.screeningEnabled
        PageHero(
            icon = if (active) Icons.Outlined.PhoneLocked else Icons.Outlined.PhoneDisabled,
            title = stringResource(if (active) R.string.calls_hero_on else R.string.calls_hero_off),
            body = stringResource(if (active) R.string.calls_hero_on_body else R.string.calls_hero_off_body),
            colors = if (active) heroColors(RiskLevel.LOW) else AccentGradients.slate,
        ) {
            Row(
                Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            ) {
                HeroStat(
                    state.blocked.size.toString(),
                    stringResource(R.string.calls_stat_blocked),
                    Modifier.weight(1f).fillMaxHeight(),
                )
                HeroStat(
                    state.allowed.size.toString(),
                    stringResource(R.string.calls_stat_allowed),
                    Modifier.weight(1f).fillMaxHeight(),
                )
                HeroStat(
                    state.history.size.toString(),
                    stringResource(R.string.calls_stat_screened),
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        TitledCard(
            title = stringResource(R.string.calls_role_title),
            supporting = stringResource(if (state.roleHeld) R.string.calls_role_held else R.string.calls_role_needed),
        ) {
            StatusPill(
                stringResource(if (state.roleHeld) R.string.protection_on else R.string.protection_off),
                if (state.roleHeld) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            if (!state.roleHeld) {
                val intent = ExternalActions.callScreeningRoleIntent(context)
                Button(
                    onClick = { intent?.let(roleLauncher::launch) },
                    enabled = intent != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.action_enable_screening)) }
                if (intent == null) NoteText(stringResource(R.string.calls_role_unavailable))
            }
        }

        TitledCard(title = stringResource(R.string.calls_settings_title)) {
            SwitchRow(
                title = stringResource(R.string.calls_screening_switch),
                body = stringResource(R.string.calls_screening_switch_body),
                checked = state.settings.screeningEnabled,
                onChange = actions.onScreeningChange,
            )
            SwitchRow(
                title = stringResource(R.string.calls_autoblock_switch),
                body = stringResource(R.string.calls_autoblock_switch_body),
                checked = state.settings.autoBlockEnabled,
                onChange = actions.onAutoBlockChange,
            )
        }

        TitledCard(
            title = stringResource(R.string.calls_number_title),
            supporting = stringResource(R.string.calls_number_supporting),
        ) {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it.take(20); feedback = null },
                label = { Text(stringResource(R.string.calls_number_label)) },
                singleLine = true,
                isError = state.inputError,
                supportingText = if (state.inputError) {
                    { Text(stringResource(R.string.calls_number_invalid)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                Button(
                    onClick = {
                        if (actions.onBlock(number)) { number = ""; feedback = R.string.calls_feedback_blocked }
                    },
                    enabled = number.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Block, null)
                    Text(stringResource(R.string.action_block), Modifier.padding(start = SecuritySpacing.xs))
                }
                OutlinedButton(
                    onClick = {
                        if (actions.onAllow(number)) { number = ""; feedback = R.string.calls_feedback_allowed }
                    },
                    enabled = number.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircle, null)
                    Text(stringResource(R.string.action_allow), Modifier.padding(start = SecuritySpacing.xs))
                }
            }
            Text(stringResource(R.string.calls_report_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
                ReportCategory.entries.forEach { value ->
                    FilterChip(
                        selected = value == category,
                        onClick = { category = value },
                        label = { Text(stringResource(value.label())) },
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    if (actions.onReport(number, category)) { number = ""; feedback = R.string.calls_feedback_reported }
                },
                enabled = number.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Flag, null)
                Text(stringResource(R.string.action_report_number), Modifier.padding(start = SecuritySpacing.xs))
            }
            feedback?.let { NoteText(stringResource(it)) }
            NoteText(pluralStringResource(R.plurals.calls_reports_saved, state.reportCount, state.reportCount))
        }

        NumberListCard(R.string.calls_blocked_title, state.blocked, actions.onRemove)
        NumberListCard(R.string.calls_allowed_title, state.allowed, actions.onRemove)

        TitledCard(
            title = stringResource(R.string.calls_history_title),
            supporting = stringResource(R.string.calls_history_supporting),
        ) {
            if (state.history.isEmpty()) {
                InlineEmpty(stringResource(R.string.calls_history_empty), Icons.Outlined.History, colors = AccentGradients.blue)
            } else {
                state.history.take(50).forEach { event ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(event.maskedNumber, style = MaterialTheme.typography.bodyLarge)
                            NoteText(stringResource(event.reason.label()))
                            NoteText(formatTime(event.at))
                        }
                        StatusPill(
                            stringResource(event.outcome.label()),
                            when (event.outcome) {
                                ScreeningOutcome.BLOCK -> StatusTone.CRITICAL
                                ScreeningOutcome.WARN -> StatusTone.WARNING
                                ScreeningOutcome.ALLOW -> StatusTone.SUCCESS
                            },
                        )
                    }
                }
                TextButton(onClick = actions.onClearHistory) { Text(stringResource(R.string.action_clear_history)) }
            }
        }
        NoteText(stringResource(R.string.calls_privacy_note))
    }
}

@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            NoteText(body)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = securitySwitchColors())
    }
}

@Composable
private fun NumberListCard(title: Int, entries: List<NumberEntry>, onRemove: (String) -> Unit) {
    TitledCard(title = stringResource(title)) {
        if (entries.isEmpty()) {
            InlineEmpty(stringResource(R.string.calls_list_empty), Icons.Outlined.Inbox)
        }
        entries.forEach { entry ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(PhoneNumbers.mask(entry.key), style = MaterialTheme.typography.bodyLarge)
                    if (entry.label.isNotBlank()) NoteText(entry.label)
                }
                IconButton(onClick = { onRemove(entry.key) }) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.cd_remove_number))
                }
            }
        }
    }
}
