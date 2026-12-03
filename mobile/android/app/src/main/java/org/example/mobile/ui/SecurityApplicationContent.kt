package org.example.mobile.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.example.mobile.R
import org.example.mobile.ui.navigation.SecurityFeature
import org.example.mobile.ui.navigation.SecurityRoutes
import org.example.mobile.ui.screens.AccountScreen
import org.example.mobile.ui.screens.AssistantScreen
import org.example.mobile.ui.screens.FamilyScreen
import org.example.mobile.ui.screens.HomeScreen
import org.example.mobile.ui.screens.IncidentsScreen
import org.example.mobile.ui.screens.ManualCheckScreen
import org.example.mobile.ui.screens.NotificationsScreen
import org.example.mobile.ui.screens.OnboardingScreen
import org.example.mobile.ui.screens.ProtectionCenterScreen
import org.example.mobile.ui.screens.ScanCenterScreen
import org.example.mobile.ui.screens.SecurityFeatureScreen
import org.example.mobile.ui.screens.SecurityReportScreen
import org.example.mobile.ui.screens.SettingsScreen
import org.example.mobile.ui.state.ManualCheckMode
import org.example.mobile.ui.state.SecurityAppUiState
import org.example.mobile.ui.state.SecurityAppViewModel
import org.example.mobile.ui.theme.SecuritySpacing

private data class MainDestination(
    val route: String,
    val label: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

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
    sharedText: String,
    shareEvent: Int,
    onLanguageChanged: () -> Unit,
) {
    if (!state.onboardingComplete) {
        OnboardingScreen(onComplete = viewModel::completeOnboarding)
    } else {
        SecurityNavigation(
            state = state,
            viewModel = viewModel,
            sharedText = sharedText,
            shareEvent = shareEvent,
            onLanguageChanged = onLanguageChanged,
        )
    }
}

@Composable
private fun SecurityNavigation(
    state: SecurityAppUiState,
    viewModel: SecurityAppViewModel,
    sharedText: String,
    shareEvent: Int,
    onLanguageChanged: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val featureId = backStackEntry?.arguments?.getString("featureId")
    val currentFeature = SecurityFeature.fromRouteId(featureId)
    val selectedDestination = selectedDestination(route, currentFeature)
    val largeLayout = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600

    LaunchedEffect(shareEvent, sharedText) {
        if (shareEvent > 0 && sharedText.isNotBlank()) {
            viewModel.acceptSharedText(sharedText)
            navController.navigate(SecurityRoutes.CHECK) {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SecurityTopBar(
                title = routeTitle(route, currentFeature, state),
                showBack = route !in mainDestinations.map { it.route },
                onBack = { navController.navigateUp() },
                onAccount = {
                    navController.navigate(SecurityRoutes.ACCOUNT) {
                        launchSingleTop = true
                    }
                },
                onNotifications = {
                    navController.navigate(SecurityRoutes.NOTIFICATIONS) {
                        launchSingleTop = true
                    }
                },
            )
        },
        bottomBar = {
            if (!largeLayout) {
                MainNavigationBar(
                    selectedRoute = selectedDestination,
                    onSelect = { routeName -> navigateToMainDestination(navController, routeName) },
                )
            }
        },
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (largeLayout) {
                MainNavigationRail(
                    selectedRoute = selectedDestination,
                    onSelect = { routeName -> navigateToMainDestination(navController, routeName) },
                )
            }
            NavHost(
                navController = navController,
                startDestination = SecurityRoutes.HOME,
                modifier = Modifier.weight(1f),
                enterTransition = {
                    fadeIn(tween(160)) + slideInHorizontally(tween(160)) { it / 12 }
                },
                exitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { -it / 16 } },
                popEnterTransition = { fadeIn(tween(140)) + slideInHorizontally(tween(140)) { -it / 16 } },
                popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { it / 16 } },
            ) {
                composable(SecurityRoutes.HOME) {
                    HomeScreen(
                        state = state,
                        onRunDeviceCheck = viewModel::runAvailableDeviceCheck,
                        onOpenFeature = { feature ->
                            openFeature(navController, viewModel, feature)
                        },
                        onOpenAssistant = {
                            navigateToMainDestination(navController, SecurityRoutes.ASSISTANT)
                        },
                    )
                }
                composable(SecurityRoutes.PROTECTION) {
                    ProtectionCenterScreen(
                        onOpenFeature = { feature ->
                            openFeature(navController, viewModel, feature)
                        },
                    )
                }
                composable(SecurityRoutes.SCAN) {
                    ScanCenterScreen(
                        onOpenMessageCheck = {
                            viewModel.setManualCheckMode(ManualCheckMode.MESSAGE)
                            navController.navigate(SecurityRoutes.CHECK)
                        },
                        onOpenUrlCheck = {
                            viewModel.setManualCheckMode(ManualCheckMode.URL)
                            navController.navigate(SecurityRoutes.CHECK)
                        },
                        onOpenFeature = { feature ->
                            openFeature(navController, viewModel, feature)
                        },
                    )
                }
                composable(SecurityRoutes.ASSISTANT) {
                    AssistantScreen(
                        onOpenMessageCheck = {
                            viewModel.setManualCheckMode(ManualCheckMode.MESSAGE)
                            navController.navigate(SecurityRoutes.CHECK)
                        },
                        onOpenUrlCheck = {
                            viewModel.setManualCheckMode(ManualCheckMode.URL)
                            navController.navigate(SecurityRoutes.CHECK)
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
                        onNavigate = { navController.navigate(it) },
                    )
                }
                composable(SecurityRoutes.CHECK) {
                    ManualCheckScreen(
                        state = state.manualCheck,
                        onModeChange = viewModel::setManualCheckMode,
                        onMessageChange = viewModel::updateMessage,
                        onUrlChange = viewModel::updateUrl,
                        onClear = viewModel::clearManualInput,
                        onAnalyze = viewModel::analyzeManualInput,
                        onOpenReport = { navController.navigate(SecurityRoutes.REPORT) },
                    )
                }
                composable(SecurityRoutes.ACCOUNT) { AccountScreen() }
                composable(SecurityRoutes.NOTIFICATIONS) { NotificationsScreen() }
                composable(SecurityRoutes.INCIDENTS) { IncidentsScreen() }
                composable(SecurityRoutes.FAMILY) { FamilyScreen() }
                composable(SecurityRoutes.REPORT) {
                    SecurityReportScreen(result = state.manualCheck.result)
                }
                composable(
                    route = SecurityRoutes.FEATURE,
                    arguments = listOf(navArgument("featureId") { type = NavType.StringType }),
                ) { entry ->
                    val feature = SecurityFeature.fromRouteId(entry.arguments?.getString("featureId"))
                    if (feature == null) {
                        AccountScreen()
                    } else {
                        SecurityFeatureScreen(
                            feature = feature,
                            state = state,
                            onRunDeviceCheck = viewModel::runAvailableDeviceCheck,
                            onRefreshNetwork = viewModel::refreshNetworkStatus,
                        )
                    }
                }
            }
        }
    }
}

private fun openFeature(
    navController: NavHostController,
    viewModel: SecurityAppViewModel,
    feature: SecurityFeature,
) {
    when (feature) {
        SecurityFeature.MESSAGE -> {
            viewModel.setManualCheckMode(ManualCheckMode.MESSAGE)
            navController.navigate(SecurityRoutes.CHECK)
        }

        SecurityFeature.URL -> {
            viewModel.setManualCheckMode(ManualCheckMode.URL)
            navController.navigate(SecurityRoutes.CHECK)
        }

        else -> navController.navigate(SecurityRoutes.feature(feature.routeId))
    }
}

private fun navigateToMainDestination(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun selectedDestination(
    route: String?,
    feature: SecurityFeature?,
): String = when {
    route == SecurityRoutes.HOME -> SecurityRoutes.HOME
    route == SecurityRoutes.SCAN ||
        route == SecurityRoutes.CHECK ||
        route == SecurityRoutes.REPORT -> SecurityRoutes.SCAN
    route == SecurityRoutes.ASSISTANT -> SecurityRoutes.ASSISTANT
    route == SecurityRoutes.SETTINGS ||
        route == SecurityRoutes.ACCOUNT ||
        route == SecurityRoutes.NOTIFICATIONS -> SecurityRoutes.SETTINGS
    feature != null -> SecurityRoutes.PROTECTION
    else -> SecurityRoutes.PROTECTION
}

@Composable
private fun routeTitle(
    route: String?,
    feature: SecurityFeature?,
    state: SecurityAppUiState,
): String {
    val title = when (route) {
        SecurityRoutes.HOME -> R.string.home_title
        SecurityRoutes.PROTECTION -> R.string.protection_center_title
        SecurityRoutes.SCAN -> R.string.scan_title
        SecurityRoutes.ASSISTANT -> R.string.assistant_title
        SecurityRoutes.SETTINGS -> R.string.settings_title
        SecurityRoutes.CHECK -> if (state.manualCheck.mode == ManualCheckMode.MESSAGE) {
            R.string.manual_message_title
        } else {
            R.string.manual_url_title
        }

        SecurityRoutes.ACCOUNT -> R.string.account_title
        SecurityRoutes.NOTIFICATIONS -> R.string.notifications_title
        SecurityRoutes.INCIDENTS -> R.string.incidents_title
        SecurityRoutes.FAMILY -> R.string.family_title
        SecurityRoutes.REPORT -> R.string.report_title
        else -> feature?.title ?: R.string.home_title
    }
    return stringResource(title)
}

@Composable
private fun SecurityTopBar(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onAccount: () -> Unit,
    onNotifications: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SecuritySpacing.xs)
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = SecuritySpacing.sm),
                )
            }
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = SecuritySpacing.sm),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
            )
            IconButton(onClick = onNotifications) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = stringResource(R.string.cd_notifications),
                )
            }
            IconButton(onClick = onAccount) {
                Icon(
                    imageVector = Icons.Outlined.AccountCircle,
                    contentDescription = stringResource(R.string.cd_profile),
                )
            }
        }
    }
}

@Composable
private fun MainNavigationBar(
    selectedRoute: String,
    onSelect: (String) -> Unit,
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        mainDestinations.forEach { destination ->
            val label = stringResource(destination.label)
            NavigationBarItem(
                selected = destination.route == selectedRoute,
                onClick = { onSelect(destination.route) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = label,
                    )
                },
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun MainNavigationRail(
    selectedRoute: String,
    onSelect: (String) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.width(88.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        mainDestinations.forEach { destination ->
            val label = stringResource(destination.label)
            NavigationRailItem(
                selected = destination.route == selectedRoute,
                onClick = { onSelect(destination.route) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = label,
                    )
                },
                label = { Text(label, maxLines = 1) },
                alwaysShowLabel = true,
            )
        }
    }
}
