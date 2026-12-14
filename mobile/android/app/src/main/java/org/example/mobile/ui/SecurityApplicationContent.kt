package org.example.mobile.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.example.mobile.R
import org.example.mobile.ui.navigation.SecurityRoutes
import org.example.mobile.ui.screens.AccountActions
import org.example.mobile.ui.screens.AccountScreen
import org.example.mobile.ui.screens.AppPrivacyScreen
import org.example.mobile.ui.screens.AssistantScreen
import org.example.mobile.ui.screens.CallActions
import org.example.mobile.ui.screens.CallProtectionScreen
import org.example.mobile.ui.screens.DeviceHealthScreen
import org.example.mobile.ui.screens.FamilyScreen
import org.example.mobile.ui.screens.HomeScreen
import org.example.mobile.ui.screens.IncidentActions
import org.example.mobile.ui.screens.IncidentsScreen
import org.example.mobile.ui.screens.ManualCheckScreen
import org.example.mobile.ui.screens.NetworkScreen
import org.example.mobile.ui.screens.AlertsScreen
import org.example.mobile.ui.screens.FileScanActions
import org.example.mobile.ui.screens.FileScanScreen
import org.example.mobile.ui.screens.OnboardingScreen
import org.example.mobile.ui.screens.OtpPrivacyScreen
import org.example.mobile.ui.screens.ProtectionCenterScreen
import org.example.mobile.ui.screens.QrScannerScreen
import org.example.mobile.ui.screens.ScanCenterScreen
import org.example.mobile.ui.screens.SettingsScreen
import org.example.mobile.ui.screens.ThreatResultScreen
import org.example.mobile.ui.state.AccountViewModel
import org.example.mobile.ui.state.ManualCheckMode
import org.example.mobile.ui.state.SecurityAppUiState
import org.example.mobile.ui.state.SecurityAppViewModel
import org.example.mobile.ui.state.AlertsViewModel
import org.example.mobile.ui.state.FileScanViewModel
import org.example.mobile.ui.state.ServerFeatureViewModelFactory
import org.example.mobile.BuildConfig
import org.example.mobile.SecurityApplication
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import org.example.mobile.ui.theme.SecuritySpacing

private data class MainDestination(val route: String, val label: Int, val icon: ImageVector)

private val mainDestinations = listOf(
    MainDestination(SecurityRoutes.HOME, R.string.nav_home, Icons.Outlined.Home),
    MainDestination(SecurityRoutes.PROTECTION, R.string.nav_protection, Icons.Outlined.Security),
    MainDestination(SecurityRoutes.SCAN, R.string.nav_scan, Icons.Outlined.QrCodeScanner),
    MainDestination(SecurityRoutes.ASSISTANT, R.string.nav_assistant, Icons.Outlined.ChatBubbleOutline),
    MainDestination(SecurityRoutes.SETTINGS, R.string.nav_settings, Icons.Outlined.Settings),
)

@Composable
fun SecurityApplicationContent(
    state: SecurityAppUiState,
    viewModel: SecurityAppViewModel,
    accountViewModel: AccountViewModel,
    sharedText: String,
    shareEvent: Int,
    onLanguageChanged: () -> Unit,
    openAlertsEvent: Int = 0,
) {
    if (!state.onboardingComplete) {
        OnboardingScreen(onComplete = viewModel::completeOnboarding)
    } else {
        SecurityNavigation(state, viewModel, accountViewModel, sharedText, shareEvent, openAlertsEvent, onLanguageChanged)
    }
}

@Composable
private fun SecurityNavigation(
    state: SecurityAppUiState,
    viewModel: SecurityAppViewModel,
    accountViewModel: AccountViewModel,
    sharedText: String,
    shareEvent: Int,
    openAlertsEvent: Int,
    onLanguageChanged: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val largeLayout = LocalConfiguration.current.screenWidthDp >= 600
    val navigate: (String) -> Unit = { navController.navigate(it) { launchSingleTop = true } }
    val openCheck: (ManualCheckMode) -> Unit = {
        viewModel.setManualCheckMode(it)
        navigate(SecurityRoutes.CHECK)
    }

    // The call-screening role can change outside the app (system settings, reinstall), so
    // re-check it on every resume; Home and Protection summaries depend on it too.
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshCallProtection(ExternalActions.isCallScreeningRoleHeld(context))
        }
    }

    LaunchedEffect(shareEvent, sharedText) {
        if (shareEvent > 0 && sharedText.isNotBlank()) {
            viewModel.acceptSharedText(sharedText)
            navigate(SecurityRoutes.CHECK)
        }
    }

    LaunchedEffect(openAlertsEvent) {
        if (openAlertsEvent > 0) navigate(SecurityRoutes.NOTIFICATIONS)
    }

    val serverFeatures = remember(context) {
        (context.applicationContext as SecurityApplication).container.let(::ServerFeatureViewModelFactory)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SecurityTopBar(
                title = stringResource(routeTitle(route, state)),
                showBack = route !in mainDestinations.map { it.route },
                onBack = { navController.navigateUp() },
                openIncidents = state.incidents.count { it.status != IncidentStatus.RESOLVED },
                onIncidents = { navigate(SecurityRoutes.INCIDENTS) },
                onAccount = { navigate(SecurityRoutes.ACCOUNT) },
            )
        },
        bottomBar = {
            if (!largeLayout) {
                MainNavigationBar(selectedDestination(route)) { navigateToMainDestination(navController, it) }
            }
        },
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            if (largeLayout) {
                MainNavigationRail(selectedDestination(route)) { navigateToMainDestination(navController, it) }
            }
            NavHost(
                navController = navController,
                startDestination = SecurityRoutes.HOME,
                modifier = Modifier.weight(1f),
                enterTransition = { fadeIn(tween(160)) + slideInHorizontally(tween(160)) { it / 12 } },
                exitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { -it / 16 } },
                popEnterTransition = { fadeIn(tween(140)) + slideInHorizontally(tween(140)) { -it / 16 } },
                popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { it / 16 } },
            ) {
                composable(SecurityRoutes.HOME) {
                    HomeScreen(state = state, onNavigate = navigate, onCheck = openCheck)
                }
                composable(SecurityRoutes.PROTECTION) {
                    ProtectionCenterScreen(state = state, onNavigate = navigate)
                }
                composable(SecurityRoutes.SCAN) {
                    ScanCenterScreen(
                        onNavigate = navigate,
                        onCheck = openCheck,
                        fileScanAvailable = !BuildConfig.OFFLINE_ONLY && BuildConfig.BACKEND_BASE_URL.isNotBlank(),
                    )
                }
                composable(SecurityRoutes.FILES) {
                    val files: FileScanViewModel = viewModel(factory = serverFeatures)
                    val fileState by files.state.collectAsStateWithLifecycle()
                    FileScanScreen(
                        state = fileState,
                        actions = FileScanActions(
                            onShown = files::refreshAccess,
                            onConsentChange = files::setConsent,
                            onScan = files::scan,
                            onClear = files::clear,
                            onOpenAccount = { navigate(SecurityRoutes.ACCOUNT) },
                        ),
                    )
                }
                composable(SecurityRoutes.ASSISTANT) {
                    AssistantScreen(
                        chat = state.chat,
                        onSend = viewModel::sendChat,
                        onClear = viewModel::clearChat,
                        onOpenDetails = {
                            viewModel.showResult(it)
                            navigate(SecurityRoutes.RESULT)
                        },
                    )
                }
                composable(SecurityRoutes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        onThemeChange = viewModel::setThemePreference,
                        onLanguageChange = {
                            viewModel.setLanguagePreference(it)
                            onLanguageChanged()
                        },
                        onDeleteLocalData = viewModel::deleteLocalData,
                        onNavigate = navigate,
                        onOfflineModeChange = viewModel::setOfflineMode,
                    )
                }
                composable(SecurityRoutes.CHECK) {
                    ManualCheckScreen(
                        state = state.manualCheck,
                        onModeChange = viewModel::setManualCheckMode,
                        onInputChange = viewModel::updateInput,
                        onClear = viewModel::clearManualInput,
                        onAnalyze = {
                            if (viewModel.analyzeManualInput()) navigate(SecurityRoutes.RESULT)
                        },
                    )
                }
                composable(SecurityRoutes.RESULT) {
                    ThreatResultScreen(
                        assessment = state.result,
                        onCheckAnother = {
                            navController.navigate(SecurityRoutes.SCAN) {
                                popUpTo(SecurityRoutes.SCAN) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onStartRecovery = { navigate(SecurityRoutes.INCIDENTS) },
                    )
                }
                composable(SecurityRoutes.QR) {
                    QrScannerScreen(onPayload = { payload ->
                        viewModel.analyzeQr(payload)
                        navController.navigate(SecurityRoutes.RESULT) {
                            popUpTo(SecurityRoutes.QR) { inclusive = true }
                        }
                    })
                }
                composable(SecurityRoutes.CALLS) {
                    CallProtectionScreen(
                        state = state.call,
                        actions = CallActions(
                            onRoleChecked = viewModel::refreshCallProtection,
                            onScreeningChange = viewModel::setScreeningEnabled,
                            onAutoBlockChange = viewModel::setAutoBlock,
                            onBlock = { viewModel.blockNumber(it) },
                            onAllow = { viewModel.allowNumber(it) },
                            onReport = viewModel::reportNumber,
                            onRemove = viewModel::removeNumber,
                            onClearHistory = viewModel::clearScreeningHistory,
                        ),
                    )
                }
                composable(SecurityRoutes.DEVICE) {
                    DeviceHealthScreen(state.devicePosture, state.device, viewModel::refreshPosture)
                }
                composable(SecurityRoutes.NETWORK) {
                    NetworkScreen(state.networkPosture, state.network, viewModel::refreshPosture)
                }
                composable(SecurityRoutes.APPS) {
                    AppPrivacyScreen(state.apps, state.appsLoading, viewModel::loadApps)
                }
                composable(SecurityRoutes.INCIDENTS) {
                    IncidentsScreen(
                        incidents = state.incidents,
                        actions = IncidentActions(
                            onCreate = { type, note -> viewModel.createIncident(type, note) },
                            onToggleStep = viewModel::toggleRecoveryStep,
                            onResolved = viewModel::setIncidentResolved,
                            onDelete = viewModel::deleteIncident,
                        ),
                    )
                }
                composable(SecurityRoutes.ACCOUNT) {
                    val account by accountViewModel.state.collectAsStateWithLifecycle()
                    AccountScreen(
                        state = account,
                        actions = AccountActions(
                            onModeChange = accountViewModel::setMode,
                            onSubmitCredentials = accountViewModel::submitCredentials,
                            onSubmitCode = accountViewModel::submitCode,
                            onCancelVerification = accountViewModel::cancelVerification,
                            onRetry = accountViewModel::refreshProfile,
                            onSignOut = accountViewModel::signOut,
                            onDelete = accountViewModel::deleteAccount,
                            onTurnOffOfflineMode = { viewModel.setOfflineMode(false) },
                        ),
                    )
                }
                composable(SecurityRoutes.NOTIFICATIONS) {
                    val alerts: AlertsViewModel = viewModel(factory = serverFeatures)
                    val alertState by alerts.state.collectAsStateWithLifecycle()
                    AlertsScreen(alertState, onRefresh = alerts::refresh, onOpenAccount = { navigate(SecurityRoutes.ACCOUNT) })
                }
                composable(SecurityRoutes.FAMILY) { FamilyScreen() }
                composable(SecurityRoutes.OTP_PRIVACY) { OtpPrivacyScreen() }
            }
        }
    }
}

private fun navigateToMainDestination(navController: NavHostController, route: String) {
    var current = navController.currentBackStackEntry?.destination?.route
    val start = navController.graph.findStartDestination()
    // Pages opened from the top bar (account, incidents, alerts) belong to another tab than the
    // one whose stack they were pushed on. Close them first, or saving and restoring that tab
    // would bring them back instead of the tab's own page.
    val tabRoot = mainDestinations.map { it.route }
        .filter { it != start.route }
        .firstOrNull { tab -> runCatching { navController.getBackStackEntry(tab) }.isSuccess }
        ?: SecurityRoutes.HOME
    if (current != null && current !in mainDestinations.map { it.route } &&
        selectedDestination(current) != selectedDestination(tabRoot)
    ) {
        navController.popBackStack(tabRoot, inclusive = false)
        current = navController.currentBackStackEntry?.destination?.route
    }
    // The start tab is always at the bottom of the back stack. Pages opened from it (for example
    // Device security from Home) are saved under it by the save/restore below, so navigating to
    // it with restoreState would bring that page straight back. Pop to it instead.
    if (route == start.route) {
        navController.popBackStack(start.id, inclusive = false)
        return
    }
    // Re-selecting the current tab from one of its sub-pages returns to the tab's top page
    // instead of restoring the sub-page.
    if (current != route && selectedDestination(current) == route &&
        navController.popBackStack(route, inclusive = false)
    ) {
        return
    }
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun selectedDestination(route: String?): String = when (route) {
    SecurityRoutes.HOME -> SecurityRoutes.HOME
    SecurityRoutes.SCAN, SecurityRoutes.CHECK, SecurityRoutes.RESULT, SecurityRoutes.QR,
    SecurityRoutes.APPS, SecurityRoutes.FILES -> SecurityRoutes.SCAN
    SecurityRoutes.ASSISTANT -> SecurityRoutes.ASSISTANT
    SecurityRoutes.SETTINGS, SecurityRoutes.ACCOUNT, SecurityRoutes.NOTIFICATIONS -> SecurityRoutes.SETTINGS
    else -> SecurityRoutes.PROTECTION
}

private fun routeTitle(route: String?, state: SecurityAppUiState): Int = when (route) {
    SecurityRoutes.HOME -> R.string.home_title
    SecurityRoutes.PROTECTION -> R.string.protection_center_title
    SecurityRoutes.SCAN -> R.string.scan_title
    SecurityRoutes.ASSISTANT -> R.string.assistant_title
    SecurityRoutes.SETTINGS -> R.string.settings_title
    SecurityRoutes.CHECK -> when (state.manualCheck.mode) {
        ManualCheckMode.MESSAGE -> R.string.manual_message_title
        ManualCheckMode.URL -> R.string.manual_url_title
        ManualCheckMode.UPI -> R.string.manual_upi_title
    }
    SecurityRoutes.RESULT -> R.string.result_title
    SecurityRoutes.QR -> R.string.qr_title
    SecurityRoutes.CALLS -> R.string.calls_title
    SecurityRoutes.DEVICE -> R.string.device_title
    SecurityRoutes.NETWORK -> R.string.network_title
    SecurityRoutes.APPS -> R.string.apps_title
    SecurityRoutes.FILES -> R.string.files_title
    SecurityRoutes.ACCOUNT -> R.string.account_title
    SecurityRoutes.NOTIFICATIONS -> R.string.notifications_title
    SecurityRoutes.INCIDENTS -> R.string.incidents_title
    SecurityRoutes.FAMILY -> R.string.family_title
    SecurityRoutes.OTP_PRIVACY -> R.string.otp_title
    else -> R.string.home_title
}

/**
 * Top bar. Main tabs show the shield mark and quick links to incidents (with a dot while any are
 * open) and the account; sub-pages show a back arrow instead.
 */
@Composable
private fun SecurityTopBar(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    openIncidents: Int,
    onIncidents: () -> Unit,
    onAccount: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.statusBarsPadding(), color = colors.background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SecuritySpacing.xs, end = SecuritySpacing.md)
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
            } else {
                Box(
                    Modifier
                        .padding(start = SecuritySpacing.xs)
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
            }
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = SecuritySpacing.sm)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
            )
            if (!showBack) {
                val incidentsLabel = stringResource(
                    R.string.cd_open_incidents,
                    if (openIncidents == 0) {
                        stringResource(R.string.state_none_open)
                    } else {
                        pluralStringResource(R.plurals.incidents_open, openIncidents, openIncidents)
                    },
                )
                TopBarIcon(Icons.Outlined.Report, incidentsLabel, onIncidents, showDot = openIncidents > 0)
                TopBarIcon(Icons.Outlined.AccountCircle, stringResource(R.string.cd_open_account), onAccount)
            }
        }
    }
}

@Composable
private fun TopBarIcon(icon: ImageVector, label: String, onClick: () -> Unit, showDot: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val dot = LocalSecuritySemanticColors.current.critical
    Box(
        Modifier
            .padding(start = SecuritySpacing.xs)
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
        }
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun MainNavigationBar(selectedRoute: String, onSelect: (String) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            mainDestinations.forEach { destination ->
                val label = stringResource(destination.label)
                val selected = destination.route == selectedRoute
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(destination.route) },
                    icon = { Icon(destination.icon, contentDescription = null) },
                    label = { Text(label, maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                    colors = navItemColors(),
                )
            }
        }
    }
}

@Composable
private fun MainNavigationRail(selectedRoute: String, onSelect: (String) -> Unit) {
    NavigationRail(modifier = Modifier.width(88.dp), containerColor = MaterialTheme.colorScheme.surface) {
        mainDestinations.forEach { destination ->
            val label = stringResource(destination.label)
            NavigationRailItem(
                selected = destination.route == selectedRoute,
                onClick = { onSelect(destination.route) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(label, maxLines = 1) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}
