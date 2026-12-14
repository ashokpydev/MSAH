package org.example.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.example.mobile.BuildConfig
import org.example.mobile.R
import org.example.mobile.ui.components.ThinDivider
import org.example.mobile.core.domain.LanguagePreference
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.IconWell
import org.example.mobile.ui.components.OfflineModeSwitch
import org.example.mobile.ui.components.PageDots
import org.example.mobile.ui.components.SecurityCard
import org.example.mobile.ui.components.UnavailableState
import org.example.mobile.ui.components.accentTint
import org.example.mobile.ui.navigation.SecurityRoutes
import org.example.mobile.ui.state.SecurityAppUiState
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing
import androidx.compose.ui.platform.LocalContext
import org.example.mobile.SecurityApplication
import org.example.mobile.ui.components.PushAlertsSetting
import org.example.mobile.ui.components.entrance
import org.example.mobile.ui.components.pressScale

@Composable
fun SettingsScreen(
    state: SecurityAppUiState,
    onThemeChange: (ThemePreference) -> Unit,
    onLanguageChange: (LanguagePreference) -> Unit,
    onDeleteLocalData: () -> Unit,
    onNavigate: (String) -> Unit,
    onOfflineModeChange: (Boolean) -> Unit = {},
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var deleted by rememberSaveable { mutableStateOf(false) }
    ScreenColumn {
        AccountCard(onClick = { onNavigate(SecurityRoutes.ACCOUNT) }, modifier = Modifier.entrance(0))
        PreferenceGroup(
            title = stringResource(R.string.settings_appearance),
            icon = Icons.Outlined.Palette,
            colors = AccentGradients.violet,
        ) {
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
        PreferenceGroup(
            title = stringResource(R.string.settings_services),
            icon = Icons.Outlined.CloudSync,
            colors = AccentGradients.blue,
        ) {
            OfflineModeSwitch(
                enabled = state.offlineMode,
                onChange = onOfflineModeChange,
                locked = state.offlineLocked,
            )
            val push = (LocalContext.current.applicationContext as? SecurityApplication)?.container?.push
            if (push != null && !state.offlineLocked) PushAlertsSetting(push)
            ThinDivider()
            Text(stringResource(R.string.settings_protection_mode), style = MaterialTheme.typography.titleSmall)
            NoteText(stringResource(R.string.settings_protection_mode_body))
            ThinDivider()
            val accountServer = BuildConfig.BACKEND_BASE_URL.isNotBlank()
            Text(
                stringResource(
                    when {
                        state.offlineLocked -> R.string.settings_account_server_offline_build
                        state.offlineMode -> R.string.settings_account_server_paused
                        accountServer -> R.string.settings_account_server_dev
                        else -> R.string.settings_account_server_none
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            NoteText(
                stringResource(
                    when {
                        state.offlineLocked -> R.string.settings_account_server_offline_build_body
                        state.offlineMode -> R.string.settings_account_server_paused_body
                        accountServer -> R.string.settings_account_server_dev_body
                        else -> R.string.settings_account_server_none_body
                    },
                ),
            )
        }
        PreferenceGroup(
            title = stringResource(R.string.settings_privacy),
            icon = Icons.Outlined.Lock,
            colors = AccentGradients.teal,
        ) {
            NoteText(stringResource(R.string.settings_privacy_body))
            NoteText(stringResource(R.string.privacy_permissions_summary))
            if (deleted) Text(stringResource(R.string.settings_data_deleted), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalSecuritySemanticColors.current.critical),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_delete_local_data)) }
        }
        PreferenceGroup(
            title = stringResource(R.string.settings_support),
            icon = Icons.Outlined.SupportAgent,
            colors = AccentGradients.amber,
        ) {
            SettingsLink(stringResource(R.string.settings_incidents), Icons.Outlined.HealthAndSafety) {
                onNavigate(SecurityRoutes.INCIDENTS)
            }
            SettingsLink(stringResource(R.string.settings_account), Icons.Outlined.AccountCircle) {
                onNavigate(SecurityRoutes.ACCOUNT)
            }
            SettingsLink(stringResource(R.string.settings_notifications), Icons.Outlined.Notifications) {
                onNavigate(SecurityRoutes.NOTIFICATIONS)
            }
            SettingsLink(stringResource(R.string.settings_family), Icons.Outlined.Lock) {
                onNavigate(SecurityRoutes.FAMILY)
            }
        }
        NoteText(stringResource(R.string.application_identity_notice))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_data_title)) },
            text = { Text(stringResource(R.string.delete_data_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteLocalData()
                    deleted = true
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PreferenceGroup(
    title: String,
    icon: ImageVector,
    colors: List<Color>,
    content: @Composable () -> Unit,
) {
    SecurityCard {
        Column(
            modifier = Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconWell(icon, accentTint(colors), size = 36.dp)
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
            }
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
        // No check icon: the fill already marks the choice, and the icon would wrap longer labels.
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            values.forEachIndexed { index, value ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, values.size),
                    icon = {},
                    modifier = Modifier.fillMaxHeight().heightIn(min = 48.dp),
                ) { Text(valueLabel(value), textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun SettingsLink(title: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = SecuritySpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
    }
}

private val ONBOARDING_ART = listOf(
    Icons.Outlined.Security to AccentGradients.indigo.plus(Color(0xFF7C3AED)),
    Icons.Outlined.Smartphone to listOf(Color(0xFF065F46), Color(0xFF0F766E), Color(0xFF0891B2)),
    Icons.Outlined.TouchApp to listOf(Color(0xFF4338CA), Color(0xFF7C3AED), Color(0xFFC026D3)),
    Icons.AutoMirrored.Outlined.HelpOutline to listOf(Color(0xFF334155), Color(0xFF1E3A8A), Color(0xFF1D4ED8)),
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val slides = listOf(
        R.string.onboarding_title_1 to R.string.onboarding_body_1,
        R.string.onboarding_title_2 to R.string.onboarding_body_2,
        R.string.onboarding_title_3 to R.string.onboarding_body_3,
        R.string.onboarding_title_4 to R.string.onboarding_body_4,
    )
    var page by rememberSaveable { mutableIntStateOf(0) }
    AnimatedContent(
        targetState = page.coerceIn(0, slides.lastIndex),
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(tween(320)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(320))) togetherWith
                (slideOutHorizontally(tween(240)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(200)))
        },
        label = "onboarding-page",
    ) { visiblePage ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SecuritySpacing.xl, vertical = SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.lg),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onComplete) { Text(stringResource(R.string.action_skip)) }
            }
            val art = ONBOARDING_ART[visiblePage]
            val accent = org.example.mobile.ui.components.accentTint(art.second)
            org.example.mobile.ui.components.ConsolePanel(accent) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = SecuritySpacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(172.dp).background(accent.copy(alpha = 0.06f), CircleShape))
                    Box(Modifier.size(128.dp).background(accent.copy(alpha = 0.10f), CircleShape))
                    org.example.mobile.ui.components.IconWell(art.first, accent, size = 88.dp)
                }
            }
            Text(
                stringResource(slides[visiblePage].first),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(slides[visiblePage].second),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val pageLabel = stringResource(R.string.onboarding_page, visiblePage + 1, slides.size)
            PageDots(
                count = slides.size,
                selected = visiblePage,
                modifier = Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = pageLabel },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
                if (visiblePage > 0) {
                    TextButton(
                        onClick = { page = visiblePage - 1 },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.action_back)) }
                }
                Button(
                    onClick = { if (visiblePage == slides.lastIndex) onComplete() else page = visiblePage + 1 },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (visiblePage == slides.lastIndex) R.string.action_get_started else R.string.action_continue,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun FamilyScreen() {
    ScreenColumn {
        UnavailableState(
            title = stringResource(R.string.state_not_connected),
            message = stringResource(R.string.family_unavailable),
        )
    }
}

/** Gradient card at the top of Settings that opens the optional account page. */
@Composable
private fun AccountCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(
                        androidx.compose.ui.graphics.Color(0xFF0F766E),
                        androidx.compose.ui.graphics.Color(0xFF0E7490),
                        androidx.compose.ui.graphics.Color(0xFF4338CA),
                    ),
                ),
            )
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(SecuritySpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.AccountCircle,
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.account_hero_title),
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            Text(
                stringResource(R.string.account_hero_body),
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = androidx.compose.ui.graphics.Color.White,
        )
    }
}
