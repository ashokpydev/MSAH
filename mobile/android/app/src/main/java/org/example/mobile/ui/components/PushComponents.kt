package org.example.mobile.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import org.example.mobile.core.domain.push.PushRegistrar
import org.example.mobile.core.domain.push.PushStatus
import org.example.mobile.ui.theme.SecuritySpacing

/** Switch for self-hosted push alerts. Hidden in builds without push support. */
@Composable
fun PushAlertsSetting(registrar: PushRegistrar) {
    if (!registrar.available) return
    val context = LocalContext.current
    val status by registrar.status.collectAsState()
    var permissionDenied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        if (granted) context.findActivity()?.let(registrar::enable)
    }
    val checked = status == PushStatus.ON || status == PushStatus.CONNECTING

    fun turnOn() {
        permissionDenied = false
        // Check sign-in and offline mode first: only ask for the notification
        // permission once alerts can actually be turned on.
        if (!registrar.readyToEnable()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !context.canPostNotifications()) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.findActivity()?.let(registrar::enable)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = status != PushStatus.CONNECTING,
                role = Role.Switch,
                onValueChange = { on -> if (on) turnOn() else registrar.disable() },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        IconWell(Icons.Outlined.NotificationsActive, accentTint(AccentGradients.blue), size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.push_setting_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.push_setting_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val note = when {
                permissionDenied -> R.string.push_status_permission
                status == PushStatus.ON -> R.string.push_status_on
                status == PushStatus.CONNECTING -> R.string.push_status_connecting
                status == PushStatus.NO_DISTRIBUTOR -> R.string.push_status_no_distributor
                status == PushStatus.SIGN_IN_REQUIRED -> R.string.push_status_sign_in
                status == PushStatus.PAUSED_OFFLINE -> R.string.push_status_offline
                status == PushStatus.FAILED -> R.string.push_status_failed
                else -> null
            }
            if (note != null) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status == PushStatus.FAILED || permissionDenied) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = status != PushStatus.CONNECTING,
            colors = securitySwitchColors(),
        )
    }
}

private fun Context.canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
