package org.example.mobile.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import org.example.mobile.ui.components.CardGradients
import org.example.mobile.ui.components.IosPrimaryButton
import org.example.mobile.ui.components.IosSegmentedControl
import org.example.mobile.ui.components.IosTintedButton
import org.example.mobile.ui.components.VividHero
import org.example.mobile.ui.components.entrance
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Sms
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.PageHero
import androidx.compose.runtime.remember
import org.example.mobile.ui.components.ActionStepsCard
import org.example.mobile.ui.components.HighlightedText
import org.example.mobile.ui.components.RiskHaptics
import org.example.mobile.core.domain.risk.Assessment
import org.example.mobile.core.domain.risk.ContentKind
import org.example.mobile.core.domain.risk.RiskEngine
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.core.domain.risk.ThreatRules
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.InfoRow
import org.example.mobile.ui.components.RiskHeader
import org.example.mobile.ui.components.RowKind
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.components.riskColor
import org.example.mobile.ui.state.ManualCheckMode
import org.example.mobile.ui.state.ManualCheckUiState
import org.example.mobile.ui.text.decodedFieldLabel
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.SecuritySpacing

@Composable
fun ManualCheckScreen(
    state: ManualCheckUiState,
    onModeChange: (ManualCheckMode) -> Unit,
    onInputChange: (String) -> Unit,
    onClear: () -> Unit,
    onAnalyze: () -> Unit,
) {
    val context = LocalContext.current
    val (label, placeholder, limit) = when (state.mode) {
        ManualCheckMode.MESSAGE -> Triple(
            R.string.manual_message_label,
            R.string.manual_message_placeholder,
            ThreatRules.MAX_MESSAGE_LENGTH,
        )
        ManualCheckMode.URL -> Triple(R.string.manual_url_label, R.string.manual_url_placeholder, ThreatRules.MAX_URL_LENGTH)
        ManualCheckMode.UPI -> Triple(R.string.manual_upi_label, R.string.manual_upi_placeholder, ThreatRules.MAX_URL_LENGTH)
    }
    ScreenColumn {
        val (heroIcon, heroTitle, _) = when (state.mode) {
            ManualCheckMode.MESSAGE -> Triple(Icons.Outlined.Sms, R.string.check_hero_message, AccentGradients.blue)
            ManualCheckMode.URL -> Triple(Icons.Outlined.Link, R.string.check_hero_link, AccentGradients.teal)
            ManualCheckMode.UPI -> Triple(Icons.Outlined.CurrencyRupee, R.string.check_hero_upi, AccentGradients.amber)
        }
        val cardColors = when (state.mode) {
            ManualCheckMode.MESSAGE -> CardGradients.blue
            ManualCheckMode.URL -> CardGradients.teal
            ManualCheckMode.UPI -> CardGradients.amber
        }
        VividHero(cardColors, Modifier.entrance(0)) {
            Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(heroIcon, contentDescription = null, tint = Color.White)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(heroTitle),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        stringResource(R.string.home_actions_subtitle),
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        IosSegmentedControl(
            options = ManualCheckMode.entries.map {
                stringResource(
                    when (it) {
                        ManualCheckMode.MESSAGE -> R.string.manual_message_tab
                        ManualCheckMode.URL -> R.string.manual_url_tab
                        ManualCheckMode.UPI -> R.string.manual_upi_tab
                    },
                )
            },
            icons = listOf(Icons.Outlined.Sms, Icons.Outlined.Link, Icons.Outlined.CurrencyRupee),
            selectedIndex = ManualCheckMode.entries.indexOf(state.mode),
            onSelect = { onModeChange(ManualCheckMode.entries[it]) },
            modifier = Modifier.entrance(1),
        )
        TextField(
            value = state.currentInput,
            onValueChange = onInputChange,
            label = { Text(stringResource(label)) },
            placeholder = { Text(stringResource(placeholder)) },
            minLines = if (state.mode == ManualCheckMode.MESSAGE) 6 else 2,
            maxLines = if (state.mode == ManualCheckMode.MESSAGE) 12 else 4,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (state.mode == ManualCheckMode.MESSAGE) KeyboardType.Text else KeyboardType.Uri,
                imeAction = if (state.mode == ManualCheckMode.MESSAGE) ImeAction.Default else ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(onSearch = { if (state.canAnalyze) onAnalyze() }),
            supportingText = {
                Text(stringResource(R.string.manual_chars, state.currentInput.length, limit))
            },
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().entrance(2).testTag("manual_input"),
        )
        if (state.inputWasTrimmed) {
            NoteText(stringResource(R.string.manual_trimmed))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            IosTintedButton(
                text = stringResource(R.string.manual_paste),
                icon = Icons.Outlined.ContentPaste,
                onClick = { pasteFromClipboard(context)?.let(onInputChange) },
                modifier = Modifier.weight(1f),
            )
            IosTintedButton(
                text = stringResource(R.string.manual_clear),
                onClick = onClear,
                enabled = state.currentInput.isNotEmpty(),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        IosPrimaryButton(
            text = stringResource(R.string.manual_analyze),
            icon = Icons.Outlined.Search,
            onClick = onAnalyze,
            enabled = state.canAnalyze,
        )
        if (state.mode == ManualCheckMode.MESSAGE && state.currentInput.isEmpty()) {
            val example = stringResource(R.string.check_example_message)
            TextButton(
                onClick = { onInputChange(example) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.check_try_example), fontWeight = FontWeight.SemiBold) }
        }
        NoteText(stringResource(R.string.manual_privacy_notice_v2))
    }
}

private fun pasteFromClipboard(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

/**
 * Threat details (SRS 5.2 / 5.3 / 5.4 / 5.5). Content is never opened automatically;
 * the user confirms first, with a stronger warning for high-risk results.
 */
@Composable
fun ThreatResultScreen(
    assessment: Assessment?,
    onCheckAnother: () -> Unit,
    onStartRecovery: () -> Unit,
) {
    if (assessment == null) {
        ScreenColumn {
            EmptyState(
                title = stringResource(R.string.result_none_title),
                message = stringResource(R.string.result_none_body),
                icon = Icons.Outlined.Search,
                colors = AccentGradients.blue,
            )
            Button(onClick = onCheckAnother, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_check_something))
            }
        }
        return
    }
    val context = LocalContext.current
    var confirmOpen by rememberSaveable { mutableStateOf(false) }
    val levelText = stringResource(assessment.level.label())
    val kindText = stringResource(assessment.kind.label())
    val adviceTexts = assessment.advice.map { stringResource(it.label()) }
    val shareSubject = stringResource(R.string.share_result_subject)
    val shareBody = stringResource(R.string.share_result_body, kindText, levelText, adviceTexts.joinToString("\n• ", "• "))

    RiskHaptics(assessment.level, key = assessment)
    ScreenColumn {
        RiskHeader(assessment, modifier = Modifier.entrance(0).testTag("risk_header"))

        // The most important thing first: what to do now.
        androidx.compose.foundation.layout.Box(Modifier.entrance(1)) {
            ActionStepsCard(
                title = stringResource(R.string.result_actions_title),
                steps = adviceTexts,
                level = assessment.level,
            )
        }

        TitledCard(title = stringResource(R.string.result_findings_title), modifier = Modifier.entrance(2)) {
            val visible = assessment.findings.filter { it.points > 0 }
            if (visible.isEmpty()) {
                InfoRow(stringResource(R.string.result_no_findings), RowKind.UNKNOWN)
            } else {
                visible.forEach { finding ->
                    InfoRow(
                        stringResource(finding.label()),
                        RowKind.FINDING,
                        tint = riskColor(if (finding.points >= 35) RiskLevel.HIGH else RiskLevel.MODERATE),
                    )
                }
            }
        }

        if (assessment.redactedInput.isNotBlank() && assessment.decoded.isEmpty()) {
            val isMessage = assessment.kind == ContentKind.MESSAGE
            val spans = remember(assessment.redactedInput) {
                if (isMessage) ThreatRules.warningSpans(assessment.redactedInput) else emptyList()
            }
            TitledCard(
                modifier = Modifier.entrance(3),
                title = stringResource(R.string.result_checked_content),
                supporting = if (spans.isNotEmpty()) stringResource(R.string.result_highlight_legend) else null,
            ) {
                HighlightedText(
                    text = assessment.redactedInput,
                    spans = spans,
                    highlight = riskColor(assessment.level),
                    fontFamily = if (isMessage) null else FontFamily.Monospace,
                    modifier = Modifier.testTag("checked_text"),
                )
            }
        }

        if (assessment.decoded.isNotEmpty()) {
            TitledCard(
                title = stringResource(R.string.result_decoded_title),
                supporting = stringResource(R.string.result_decoded_supporting),
            ) {
                assessment.decoded.forEach { (key, value) ->
                    Column {
                        NoteText(stringResource(decodedFieldLabel(key)))
                        Text(value, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        if (assessment.isFinancial && assessment.level >= RiskLevel.HIGH) {
            EmergencyCard(
                title = stringResource(R.string.emergency_financial_title),
                body = stringResource(R.string.emergency_financial_body),
                onStartRecovery = onStartRecovery,
            )
        }

        if (assessment.openTarget != null) {
            IosTintedButton(
                text = stringResource(
                    if (assessment.kind == ContentKind.QR_UPI || assessment.kind == ContentKind.UPI) {
                        R.string.action_open_payment_app
                    } else {
                        R.string.action_open_link
                    },
                ),
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = { confirmOpen = true },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            IosTintedButton(
                text = stringResource(R.string.action_share_warning),
                icon = Icons.Outlined.Share,
                onClick = { ExternalActions.shareText(context, shareSubject, shareBody) },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            )
            IosPrimaryButton(
                text = stringResource(R.string.action_check_another),
                onClick = onCheckAnother,
                modifier = Modifier.weight(1f),
            )
        }

        NoteText(
            stringResource(
                R.string.result_method_note,
                assessment.evidenceCoverage?.let { (it * 100).toInt() } ?: 0,
                RiskEngine.MODEL_VERSION,
            ),
        )
    }

    if (confirmOpen && assessment.openTarget != null) {
        val risky = assessment.level >= RiskLevel.HIGH || assessment.level == RiskLevel.UNKNOWN
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text(stringResource(R.string.confirm_open_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                    Text(
                        stringResource(
                            if (risky) R.string.confirm_open_risky else R.string.confirm_open_body,
                            levelText,
                        ),
                    )
                    Text(assessment.openTarget, fontFamily = FontFamily.Monospace, maxLines = 4)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmOpen = false
                        ExternalActions.openLink(context, assessment.openTarget)
                    },
                    colors = if (risky) {
                        ButtonDefaults.textButtonColors(contentColor = riskColor(RiskLevel.CRITICAL))
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                ) { Text(stringResource(R.string.action_open_anyway)) }
            },
            dismissButton = {
                Button(onClick = { confirmOpen = false }) { Text(stringResource(R.string.action_dont_open)) }
            },
        )
    }
}
