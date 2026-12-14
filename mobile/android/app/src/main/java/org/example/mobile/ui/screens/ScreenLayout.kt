package org.example.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecurityShapes
import org.example.mobile.ui.theme.SecuritySpacing
import java.text.DateFormat
import java.util.Date

/** Scrollable, width-limited page body shared by every screen. */
@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = SecuritySpacing.md, vertical = SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            content = content,
        )
    }
}

fun formatTime(at: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at))

/**
 * Official reporting card (SRS 5.12). Opens the dialler or the portal only when the user
 * taps; nothing is called or submitted automatically.
 */
@Composable
fun EmergencyCard(
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.emergency_title),
    body: String = stringResource(R.string.emergency_body),
    onStartRecovery: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val critical = LocalSecuritySemanticColors.current.critical
    SecurityCard(modifier = modifier, shape = SecurityShapes.featuredCard) {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = critical, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                Button(
                    onClick = { ExternalActions.dialHelpline(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = critical),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Call, null)
                    Text(stringResource(R.string.action_call_1930), Modifier.padding(start = SecuritySpacing.xs))
                }
                OutlinedButton(
                    onClick = { ExternalActions.openPortal(context) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Language, null)
                    Text(stringResource(R.string.action_open_portal), Modifier.padding(start = SecuritySpacing.xs))
                }
            }
            if (onStartRecovery != null) {
                OutlinedButton(onClick = onStartRecovery, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.action_start_recovery))
                }
            }
        }
    }
}

@Composable
fun NoteText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
