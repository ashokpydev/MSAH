package org.example.mobile.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.shape.RoundedCornerShape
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
import org.example.mobile.ui.components.InsetDivider
import org.example.mobile.ui.components.InsetGroup
import org.example.mobile.ui.components.InsetRow
import org.example.mobile.ui.components.IosSegmentedControl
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
        InsetGroup(header = stringResource(R.string.settings_support)) {
            InsetRow(
                title = stringResource(R.string.settings_incidents),
                icon = Icons.Outlined.HealthAndSafety,
                colors = AccentGradients.amber,
                onClick = { onNavigate(SecurityRoutes.INCIDENTS) },
            )
            InsetDivider()
            InsetRow(
                title = stringResource(R.string.settings_account),
                icon = Icons.Outlined.AccountCircle,
                colors = AccentGradients.blue,
                onClick = { onNavigate(SecurityRoutes.ACCOUNT) },
            )
            InsetDivider()
            InsetRow(
                title = stringResource(R.string.settings_notifications),
                icon = Icons.Outlined.Notifications,
                colors = AccentGradients.rose,
                onClick = { onNavigate(SecurityRoutes.NOTIFICATIONS) },
            )
            InsetDivider()
            InsetRow(
                title = stringResource(R.string.settings_family),
                icon = Icons.Outlined.Lock,
                colors = AccentGradients.violet,
                onClick = { onNavigate(SecurityRoutes.FAMILY) },
            )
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

/** iOS-style settings section: a header (small icon and title) above a rounded card. */
@Composable
private fun PreferenceGroup(
    title: String,
    icon: ImageVector,
    colors: List<Color>,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.padding(start = SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = accentTint(colors), modifier = Modifier.size(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
        }
        SecurityCard(shape = 18.dp) {
            Column(
                modifier = Modifier.padding(SecuritySpacing.md),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            ) { content() }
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
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        IosSegmentedControl(
            options = values.map { valueLabel(it) },
            selectedIndex = values.indexOf(selected),
            onSelect = { onSelect(values[it]) },
        )
    }
}

private val ONBOARDING_ART = listOf(
    Icons.Outlined.Security to listOf(Color(0xFF312E81), Color(0xFF4338CA), Color(0xFF7C3AED)),
    Icons.Outlined.Smartphone to listOf(Color(0xFF0F766E), Color(0xFF0E7490), Color(0xFF1D4ED8)),
    Icons.Outlined.TouchApp to listOf(Color(0xFF6D28D9), Color(0xFF9333EA), Color(0xFFC026D3)),
    Icons.AutoMirrored.Outlined.HelpOutline to listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF1D4ED8)),
)

/**
 * Welcome pages. Swipe or tap Continue; the colour panel blends between pages as you swipe and
 * the icon floats gently (still when animations are off).
 */
@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val slides = listOf(
        R.string.onboarding_title_1 to R.string.onboarding_body_1,
        R.string.onboarding_title_2 to R.string.onboarding_body_2,
        R.string.onboarding_title_3 to R.string.onboarding_body_3,
        R.string.onboarding_title_4 to R.string.onboarding_body_4,
    )
    val pager = androidx.compose.foundation.pager.rememberPagerState { slides.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val reduced = org.example.mobile.ui.components.rememberReducedMotion()
    val tick = org.example.mobile.ui.components.rememberSelectionHaptic()
    var artBottom by remember { mutableIntStateOf(0) }
    val float = androidx.compose.animation.core.rememberInfiniteTransition(label = "welcome-float").animateFloat(
        initialValue = 0f,
        targetValue = if (reduced) 0f else 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "welcome-float-t",
    )
    androidx.compose.runtime.LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.currentPage }.collect { tick() }
    }
    // White status-bar icons over the colour panel; restored when the welcome pages close.
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Colour panel behind the artwork; it ends just below the icon area.
        Box(
            Modifier
                .fillMaxWidth()
                .height(with(androidx.compose.ui.platform.LocalDensity.current) { artBottom.toDp() })
                .clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
                .drawBehind {
                    val position = pager.currentPage + pager.currentPageOffsetFraction
                    ONBOARDING_ART.forEachIndexed { index, art ->
                        val alpha = (1f - kotlin.math.abs(position - index)).coerceIn(0f, 1f)
                        if (alpha > 0f) drawRect(Brush.linearGradient(art.second), alpha = alpha)
                    }
                    val t = float.value
                    drawCircle(Color.White.copy(alpha = 0.10f), size.width * 0.5f, Offset(size.width * (0.95f - 0.06f * t), size.height * 0.05f))
                    drawCircle(Color.White.copy(alpha = 0.07f), size.width * 0.32f, Offset(size.width * (0.04f + 0.05f * t), size.height * 0.95f))
                },
        )
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = SecuritySpacing.sm), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onComplete) {
                    Text(stringResource(R.string.action_skip), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            androidx.compose.foundation.pager.HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .onGloballyPositioned { if (index == 0) artBottom = (it.positionInRoot().y + it.size.height).toInt() + 24 },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(200.dp)
                                .drawBehind {
                                    val pulse = float.value
                                    drawCircle(Color.White.copy(alpha = 0.10f + 0.05f * pulse), size.minDimension * (0.48f + 0.03f * pulse))
                                    drawCircle(Color.White.copy(alpha = 0.16f), size.minDimension * 0.36f)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .graphicsLayer { translationY = (float.value - 0.5f) * 14.dp.toPx() }
                                    .size(108.dp)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(Color.White.copy(alpha = 0.95f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    ONBOARDING_ART[index].first,
                                    contentDescription = null,
                                    tint = ONBOARDING_ART[index].second[1],
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(0.8f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = SecuritySpacing.xl)
                            .padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                    ) {
                        Text(
                            stringResource(slides[index].first),
                            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-0.5).sp),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(slides[index].second),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            val visiblePage = pager.currentPage
            val pageLabel = stringResource(R.string.onboarding_page, visiblePage + 1, slides.size)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = SecuritySpacing.xl, vertical = SecuritySpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            ) {
                PageDots(
                    count = slides.size,
                    selected = visiblePage,
                    modifier = Modifier.semantics { contentDescription = pageLabel },
                )
                org.example.mobile.ui.components.IosPrimaryButton(
                    text = stringResource(
                        if (visiblePage == slides.lastIndex) R.string.action_get_started else R.string.action_continue,
                    ),
                    onClick = {
                        if (visiblePage == slides.lastIndex) {
                            onComplete()
                        } else {
                            scope.launch { pager.animateScrollToPage(visiblePage + 1) }
                        }
                    },
                    container = ONBOARDING_ART[visiblePage].second[1],
                    content = Color.White,
                )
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
