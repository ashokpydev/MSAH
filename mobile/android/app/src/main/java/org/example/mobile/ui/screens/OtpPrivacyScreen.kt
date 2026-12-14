package org.example.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.example.mobile.R
import org.example.mobile.core.data.OtpPrivacySource
import org.example.mobile.core.domain.posture.LockScreenContent
import org.example.mobile.core.domain.posture.OtpPrivacyFacts
import org.example.mobile.core.domain.posture.OtpPrivacyLevel
import org.example.mobile.core.domain.posture.OtpPrivacyRules
import org.example.mobile.ui.ExternalActions
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.TitledCard
import org.example.mobile.ui.theme.SecuritySpacing

/** Reads the lock-screen settings now and again whenever the user comes back from Settings. */
@Composable
fun rememberOtpPrivacyFacts(): OtpPrivacyFacts? {
    val context = LocalContext.current
    val source = remember(context) { OtpPrivacySource(context) }
    var facts by remember { mutableStateOf<OtpPrivacyFacts?>(null) }
    LifecycleResumeEffect(source) {
        facts = source.read()
        onPauseOrDispose { }
    }
    return facts
}

fun OtpPrivacyLevel.statusLabel(): Int = when (this) {
    OtpPrivacyLevel.PROTECTED -> R.string.otp_status_protected
    OtpPrivacyLevel.NEEDS_ATTENTION -> R.string.otp_status_attention
    OtpPrivacyLevel.UNKNOWN -> R.string.otp_status_unknown
}

fun OtpPrivacyLevel.statusTone(): StatusTone = when (this) {
    OtpPrivacyLevel.PROTECTED -> StatusTone.SUCCESS
    OtpPrivacyLevel.NEEDS_ATTENTION -> StatusTone.WARNING
    OtpPrivacyLevel.UNKNOWN -> StatusTone.UNKNOWN
}

/**
 * Guide for keeping one-time codes hidden until the phone is unlocked, using the phone's own
 * settings. The app never reads messages or notifications.
 */
@Composable
fun OtpPrivacyScreen() {
    val context = LocalContext.current
    val facts = rememberOtpPrivacyFacts()
    val level = facts?.let(OtpPrivacyRules::level) ?: OtpPrivacyLevel.UNKNOWN
    ScreenColumn {
        TitledCard(title = stringResource(R.string.otp_status_title)) {
            StatusPill(stringResource(level.statusLabel()), level.statusTone())
            Text(
                stringResource(
                    when {
                        facts?.screenLock == false -> R.string.otp_body_no_lock
                        level == OtpPrivacyLevel.PROTECTED -> R.string.otp_body_protected
                        level == OtpPrivacyLevel.NEEDS_ATTENTION -> R.string.otp_body_attention
                        else -> R.string.otp_body_unknown
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            FactRow(
                stringResource(R.string.otp_fact_screen_lock),
                stringResource(
                    when (facts?.screenLock) {
                        true -> R.string.otp_value_on
                        false -> R.string.otp_value_off
                        null -> R.string.value_unknown
                    },
                ),
            )
            FactRow(
                stringResource(R.string.otp_fact_lock_screen_text),
                stringResource(
                    when (facts?.lockScreenContent ?: LockScreenContent.UNKNOWN) {
                        LockScreenContent.HIDDEN -> R.string.otp_value_hidden
                        LockScreenContent.SHOWN -> R.string.otp_value_shown
                        LockScreenContent.NOTIFICATIONS_OFF -> R.string.otp_value_not_shown
                        LockScreenContent.UNKNOWN -> R.string.value_unknown
                    },
                ),
            )
            if (facts?.screenLock == false) {
                StepButton(stringResource(R.string.otp_action_screen_lock)) {
                    ExternalActions.openSecuritySettings(context)
                }
            }
        }
        TitledCard(
            title = stringResource(R.string.otp_step1_title),
            supporting = stringResource(R.string.otp_step1_body),
        ) {
            StepButton(stringResource(R.string.otp_step1_action)) { ExternalActions.openLockScreenSettings(context) }
        }
        TitledCard(
            title = stringResource(R.string.otp_step2_title),
            supporting = stringResource(R.string.otp_step2_body),
        ) {
            StepButton(stringResource(R.string.otp_step2_action)) { ExternalActions.openAppLockSettings(context) }
        }
        TitledCard(
            title = stringResource(R.string.otp_step3_title),
            supporting = stringResource(R.string.otp_step3_body),
        ) {}
        NoteText(stringResource(R.string.otp_privacy_note))
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = { onClick() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
}
