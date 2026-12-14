package org.example.mobile.ui.screens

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.example.mobile.BuildConfig
import org.example.mobile.R
import androidx.compose.material.icons.outlined.AccountCircle
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.PageHero
import org.example.mobile.core.domain.account.AccountFailure
import org.example.mobile.core.domain.account.AccountProfile
import org.example.mobile.core.domain.account.AccountRules
import org.example.mobile.core.domain.account.CodeDelivery
import org.example.mobile.ui.components.LoadingState
import org.example.mobile.ui.components.OfflineModeBanner
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.StatusPill
import org.example.mobile.ui.components.StatusTone
import org.example.mobile.ui.components.UnavailableState
import org.example.mobile.ui.state.AccountMode
import org.example.mobile.ui.state.AccountNotice
import org.example.mobile.ui.state.AccountStage
import org.example.mobile.ui.state.AccountUiState
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing

data class AccountActions(
    val onModeChange: (AccountMode) -> Unit,
    /** identifier, password, backend locale. */
    val onSubmitCredentials: (String, String, String) -> Unit,
    val onSubmitCode: (String) -> Unit,
    val onCancelVerification: () -> Unit,
    val onRetry: () -> Unit,
    val onSignOut: () -> Unit,
    val onDelete: () -> Unit,
    val onTurnOffOfflineMode: () -> Unit = {},
)

@Composable
fun AccountScreen(
    state: AccountUiState,
    actions: AccountActions,
    developmentServer: Boolean = BuildConfig.DEBUG,
) {
    ScreenColumn {
        if (state.offlineMode) {
            OfflineModeBanner(
                message = stringResource(
                    if (state.offlineLocked) R.string.account_offline_build_body else R.string.account_offline_mode_body,
                ),
                actionLabel = if (state.offlineLocked) null else stringResource(R.string.offline_mode_turn_off),
                onAction = actions.onTurnOffOfflineMode,
            )
            return@ScreenColumn
        }
        if (!state.configured) {
            UnavailableState(
                title = stringResource(R.string.state_not_connected),
                message = stringResource(R.string.account_not_configured),
            )
            return@ScreenColumn
        }
        if (state.stage != AccountStage.SIGNED_IN) {
            PageHero(
                icon = Icons.Outlined.AccountCircle,
                title = stringResource(R.string.account_hero_title),
                body = stringResource(R.string.account_hero_body),
                colors = AccentGradients.indigo,
            )
        }
        state.notice?.let { NoticeCard(it) }
        when (state.stage) {
            AccountStage.LOADING -> LoadingState(stringResource(R.string.account_loading))
            AccountStage.SIGNED_OUT -> CredentialsCard(state, actions)
            AccountStage.VERIFY -> VerificationCard(state, actions, developmentServer)
            AccountStage.SIGNED_IN -> ProfileCard(state, actions)
        }
        if (developmentServer && state.stage != AccountStage.SIGNED_IN) {
            DevelopmentServerNote()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CredentialsCard(state: AccountUiState, actions: AccountActions) {
    var identifier by rememberSaveable { mutableStateOf("") }
    // Deliberately not saveable: a password must not end up in saved instance state.
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val backendLocale = if (LocalConfiguration.current.locales[0].language == "te") "te-IN" else "en-IN"
    val creating = state.mode == AccountMode.CREATE
    val submit = {
        focus.clearFocus()
        actions.onSubmitCredentials(identifier, password, backendLocale)
    }

    SecurityCard {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                AccountMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.mode == mode,
                        onClick = { actions.onModeChange(mode) },
                        enabled = !state.busy,
                        shape = SegmentedButtonDefaults.itemShape(index, AccountMode.entries.size),
                    ) {
                        Text(
                            stringResource(
                                if (mode == AccountMode.SIGN_IN) R.string.account_tab_sign_in
                                else R.string.account_tab_create,
                            ),
                        )
                    }
                }
            }
            NoteText(stringResource(R.string.account_intro))
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it.take(254) },
                label = { Text(stringResource(R.string.account_identifier)) },
                supportingText = {
                    if (state.failure == AccountFailure.INVALID_IDENTIFIER) {
                        Text(failureMessage(state.failure))
                    } else {
                        Text(stringResource(R.string.account_identifier_hint))
                    }
                },
                isError = state.failure == AccountFailure.INVALID_IDENTIFIER,
                singleLine = true,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.Username },
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(AccountRules.MAX_PASSWORD) },
                label = { Text(stringResource(R.string.account_password)) },
                supportingText = when {
                    state.failure == AccountFailure.WEAK_PASSWORD -> {
                        { Text(failureMessage(state.failure)) }
                    }
                    creating -> {
                        { Text(stringResource(R.string.account_password_rule)) }
                    }
                    else -> null
                },
                isError = state.failure == AccountFailure.WEAK_PASSWORD,
                singleLine = true,
                enabled = !state.busy,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (showPassword) R.string.account_hide_password else R.string.account_show_password,
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentType = if (creating) ContentType.NewPassword else ContentType.Password
                    },
            )
            FailureText(state.failure.takeUnless { it in FIELD_FAILURES })
            BusyButton(
                label = stringResource(
                    if (creating) R.string.account_submit_create else R.string.account_submit_sign_in,
                ),
                busy = state.busy,
                enabled = identifier.isNotBlank() && password.isNotEmpty(),
                onClick = submit,
            )
        }
    }
}

@Composable
private fun VerificationCard(state: AccountUiState, actions: AccountActions, developmentServer: Boolean) {
    var code by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        actions.onSubmitCode(code)
    }
    SecurityCard {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        ) {
            Text(
                stringResource(R.string.account_verify_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.account_verify_body, state.pendingIdentifier.orEmpty()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = AccountRules.cleanCode(it) },
                label = { Text(stringResource(R.string.account_code)) },
                supportingText = when {
                    state.failure == AccountFailure.INVALID_CODE -> {
                        { Text(failureMessage(state.failure)) }
                    }
                    state.codeDelivery == CodeDelivery.EMAIL -> {
                        {
                            Text(
                                stringResource(
                                    if (developmentServer) {
                                        R.string.account_code_email_dev
                                    } else {
                                        R.string.account_code_email
                                    },
                                ),
                            )
                        }
                    }
                    developmentServer && state.codeDelivery != CodeDelivery.EMAIL -> {
                        { Text(stringResource(R.string.account_dev_code)) }
                    }
                    else -> null
                },
                isError = state.failure == AccountFailure.INVALID_CODE,
                singleLine = true,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.SmsOtpCode },
            )
            FailureText(state.failure.takeUnless { it == AccountFailure.INVALID_CODE })
            BusyButton(
                label = stringResource(R.string.account_verify),
                busy = state.busy,
                enabled = code.length >= 4,
                onClick = submit,
            )
            TextButton(
                onClick = actions.onCancelVerification,
                enabled = !state.busy,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text(stringResource(R.string.account_use_different)) }
        }
    }
}

@Composable
private fun ProfileCard(state: AccountUiState, actions: AccountActions) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val profile = state.profile
    SecurityCard {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            ) {
                Icon(
                    Icons.Outlined.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
                    Text(
                        profile?.let(::displayName) ?: stringResource(R.string.account_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    StatusPill(stringResource(R.string.account_signed_in), StatusTone.SUCCESS)
                }
            }
            if (profile != null) {
                profile.email?.let { DetailRow(stringResource(R.string.account_email), it) }
                // A phone-only account already shows its number as the heading.
                if (profile.email != null) {
                    profile.phone?.let { DetailRow(stringResource(R.string.account_phone), formatPhone(it)) }
                }
                DetailRow(
                    stringResource(R.string.account_language),
                    stringResource(if (profile.locale == "te-IN") R.string.language_telugu else R.string.language_english),
                )
            } else {
                Text(
                    stringResource(R.string.account_profile_unavailable),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FailureText(state.failure)
            if (profile == null || state.failure != null) {
                OutlinedButton(
                    onClick = actions.onRetry,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.account_retry)) }
            }
            BusyButton(
                label = stringResource(R.string.account_sign_out),
                busy = state.busy,
                enabled = true,
                onClick = actions.onSignOut,
            )
            TextButton(
                onClick = { confirmDelete = true },
                enabled = !state.busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.account_delete)) }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.account_delete_title)) },
            text = { Text(stringResource(R.string.account_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        actions.onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.account_delete_confirm)) }
            },
            dismissButton = {
                Button(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun BusyButton(label: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(label)
        }
    }
}

@Composable
private fun FailureText(failure: AccountFailure?) {
    val message = failure?.let { failureMessage(it) } ?: return
    Text(
        message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun NoticeCard(notice: AccountNotice) {
    SecurityCard {
        Row(
            Modifier.padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = LocalSecuritySemanticColors.current.success)
            Text(
                stringResource(
                    when (notice) {
                        AccountNotice.SIGNED_OUT -> R.string.account_notice_signed_out
                        AccountNotice.DELETED -> R.string.account_notice_deleted
                        AccountNotice.CREATED -> R.string.account_notice_created
                    },
                ),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun DevelopmentServerNote() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = SecuritySpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
    ) {
        Icon(Icons.Outlined.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.account_dev_title), style = MaterialTheme.typography.labelLarge)
            NoteText(stringResource(R.string.account_dev_body))
        }
    }
}

@Composable
private fun failureMessage(failure: AccountFailure): String = stringResource(
    when (failure) {
        AccountFailure.NOT_CONFIGURED -> R.string.account_not_configured
        AccountFailure.OFFLINE -> R.string.account_error_offline
        AccountFailure.OFFLINE_MODE -> R.string.account_offline_mode_body
        AccountFailure.INVALID_IDENTIFIER -> R.string.account_error_identifier
        AccountFailure.WEAK_PASSWORD -> R.string.account_error_password
        AccountFailure.INVALID_CREDENTIALS -> R.string.account_error_credentials
        AccountFailure.ALREADY_EXISTS -> R.string.account_error_exists
        AccountFailure.INVALID_CODE -> R.string.account_error_code
        AccountFailure.CODE_EXPIRED -> R.string.account_error_code_expired
        AccountFailure.SESSION_EXPIRED -> R.string.account_error_session
        AccountFailure.CODE_NOT_DELIVERED -> R.string.account_error_code_not_delivered
        AccountFailure.SERVER, AccountFailure.UNAVAILABLE, AccountFailure.FILE_TOO_LARGE,
        AccountFailure.FILE_EMPTY, AccountFailure.RATE_LIMITED,
        -> R.string.account_error_server
    },
)

/** Shown inside the matching field instead of below the form. */
private val FIELD_FAILURES = setOf(AccountFailure.INVALID_IDENTIFIER, AccountFailure.WEAK_PASSWORD)

private fun displayName(profile: AccountProfile): String =
    profile.email?.substringBefore('@') ?: formatPhone(profile.phone.orEmpty())

/** +919876501234 -> +91 98765 01234; other numbers are shown as stored. */
private fun formatPhone(phone: String): String =
    if (phone.length == 13 && phone.startsWith("+91")) {
        "+91 ${phone.substring(3, 8)} ${phone.substring(8)}"
    } else {
        phone
    }
