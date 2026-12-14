package org.example.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import androidx.compose.material.icons.outlined.VerifiedUser
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentGuidance
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.example.mobile.core.domain.risk.ThreatRules
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.SecuritySpacing

data class IncidentActions(
    val onCreate: (IncidentType, String) -> Unit,
    val onToggleStep: (String, RecoveryStep) -> Unit,
    val onResolved: (String, Boolean) -> Unit,
    val onDelete: (String) -> Unit,
)

/** SRS 5.12: local, guided recovery. Nothing is reported on the user's behalf. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncidentsScreen(incidents: List<Incident>, actions: IncidentActions) {
    var type by rememberSaveable { mutableStateOf(IncidentType.MONEY_LOST) }
    var note by rememberSaveable { mutableStateOf("") }
    ScreenColumn {
        EmergencyCard()
        TitledCard(
            title = stringResource(R.string.incident_new_title),
            supporting = stringResource(R.string.incident_new_supporting),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
            ) {
                IncidentType.entries.forEach { value ->
                    FilterChip(
                        selected = value == type,
                        onClick = { type = value },
                        label = { Text(stringResource(value.label())) },
                        modifier = Modifier.heightIn(min = 44.dp),
                    )
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                label = { Text(stringResource(R.string.incident_note_label)) },
                supportingText = { Text(stringResource(R.string.incident_note_warning)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    // Mask anything that looks like an OTP, PIN or card number before saving.
                    actions.onCreate(type, ThreatRules.redact(note.trim()))
                    note = ""
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_start_recovery)) }
        }
        if (incidents.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.incidents_none),
                message = stringResource(R.string.incidents_none_body),
                icon = Icons.Outlined.VerifiedUser,
                colors = AccentGradients.teal,
            )
        }
        incidents.forEach { incident -> IncidentCard(incident, actions) }
        NoteText(stringResource(R.string.incidents_privacy_note))
    }
}

@Composable
private fun IncidentCard(incident: Incident, actions: IncidentActions) {
    val context = LocalContext.current
    var confirmDelete by rememberSaveable(incident.id) { mutableStateOf(false) }
    val steps = IncidentGuidance.stepsFor(incident.type)
    val done = steps.count { it in incident.completedSteps }
    val typeText = stringResource(incident.type.label())
    val statusText = stringResource(incident.status.label())
    val stepTexts = steps.map { step ->
        (if (step in incident.completedSteps) "[x] " else "[ ] ") + stringResource(step.label())
    }
    val shareSubject = stringResource(R.string.incident_share_subject)
    val shareBody = stringResource(
        R.string.incident_share_body,
        typeText,
        formatTime(incident.createdAt),
        statusText,
        incident.note.ifBlank { "-" },
        stepTexts.joinToString("\n"),
    )

    SecurityCard {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(typeText, style = MaterialTheme.typography.titleMedium)
                    NoteText(formatTime(incident.createdAt))
                }
                StatusPill(
                    statusText,
                    when (incident.status) {
                        IncidentStatus.OPEN -> StatusTone.HIGH
                        IncidentStatus.IN_PROGRESS -> StatusTone.WARNING
                        IncidentStatus.RESOLVED -> StatusTone.SUCCESS
                    },
                )
            }
            if (incident.note.isNotBlank()) Text(incident.note, style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { if (steps.isEmpty()) 0f else done.toFloat() / steps.size },
                modifier = Modifier.fillMaxWidth(),
            )
            NoteText(stringResource(R.string.incident_progress, done, steps.size))
            steps.forEach { step ->
                val checked = step in incident.completedSteps
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Checkbox) { actions.onToggleStep(incident.id, step) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(
                        stringResource(step.label()),
                        Modifier.weight(1f).padding(start = SecuritySpacing.xs),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    when (step) {
                        RecoveryStep.CALL_1930 -> TextButton(onClick = { ExternalActions.dialHelpline(context) }) {
                            Text(stringResource(R.string.action_call))
                        }
                        RecoveryStep.FILE_PORTAL_COMPLAINT -> TextButton(onClick = { ExternalActions.openPortal(context) }) {
                            Text(stringResource(R.string.action_open))
                        }
                        else -> Unit
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { actions.onResolved(incident.id, incident.status != IncidentStatus.RESOLVED) },
                ) {
                    Text(
                        stringResource(
                            if (incident.status == IncidentStatus.RESOLVED) {
                                R.string.action_reopen
                            } else {
                                R.string.action_mark_resolved
                            },
                        ),
                    )
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = { ExternalActions.shareText(context, shareSubject, shareBody) }) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.cd_share_incident))
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.cd_delete_incident))
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.incident_delete_title)) },
            text = { Text(stringResource(R.string.incident_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    actions.onDelete(incident.id)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
