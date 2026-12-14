package org.example.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.ui.theme.SecuritySpacing

/** Switch row for the Offline mode preference. The whole row is one accessible switch. */
@Composable
fun OfflineModeSwitch(enabled: Boolean, onChange: (Boolean) -> Unit, locked: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = enabled, enabled = !locked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        IconWell(Icons.Outlined.CloudOff, accentTint(AccentGradients.indigo), size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.offline_mode_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(if (locked) R.string.offline_only_build_body else R.string.offline_mode_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null, enabled = !locked, colors = securitySwitchColors())
    }
}

/** Shown while Offline mode is on, so the user always knows why sign-in is paused. */
@Composable
fun OfflineModeBanner(
    message: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SecurityCard(modifier) {
        Row(
            Modifier.padding(SecuritySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        ) {
            IconWell(Icons.Outlined.CloudOff, accentTint(AccentGradients.indigo), size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.offline_mode_on), style = MaterialTheme.typography.titleSmall)
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (actionLabel != null) {
                    TextButton(
                        onClick = onAction,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(actionLabel) }
                }
            }
        }
    }
}
