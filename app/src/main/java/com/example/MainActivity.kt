package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.security.PermissionHelper
import com.example.ui.SentinelleViewModel
import com.example.ui.navigation.Routes
import com.example.ui.navigation.TopLevelDestination
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AlertDetailScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.CaptureScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LocationScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.ProtectionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SentinelleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SentinelleRootApp()
        }
    }
}

@Composable
fun SentinelleRootApp(
    viewModel: SentinelleViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemState()
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemState()
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemState()
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestAllPermissions: () -> Unit = {
        permissionsLauncher.launch(PermissionHelper.requiredRuntimePermissions())
    }
    val requestDeviceAdmin: () -> Unit = {
        runCatching { deviceAdminLauncher.launch(PermissionHelper.buildDeviceAdminIntent(context)) }
    }
    val requestBatteryExemption: () -> Unit = {
        runCatching { batteryLauncher.launch(PermissionHelper.buildBatteryOptimizationIntent(context)) }
    }
    val openAppSettings: () -> Unit = {
        runCatching { context.startActivity(PermissionHelper.buildAppSettingsIntent(context)) }
    }
    val openLocationSettings: () -> Unit = {
        runCatching { context.startActivity(PermissionHelper.buildLocationSettingsIntent()) }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelChrome = currentRoute in TopLevelDestination.entries.map { it.route }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    SentinelleTheme(themeMode = uiState.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showTopLevelChrome && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopLevelDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showTopLevelChrome && useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(Modifier.weight(1f))
                            TopLevelDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("${dest.testTag}_rail")
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() },
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                onToggleProtection = viewModel::setProtectionEnabled,
                                onRequestPermissions = requestAllPermissions,
                                onTestCapture = viewModel::triggerRealTestCapture,
                                onRetryPending = viewModel::retryAllPendingEmails,
                                onCancelPendingDelay = viewModel::cancelPendingAlerts,
                                onNavigateToProtection = { navigateTopLevel(Routes.PROTECTION) },
                                onNavigateToCapture = { navController.navigate(Routes.CAPTURE) },
                                onNavigateToLocation = { navController.navigate(Routes.LOCATION) },
                                onNavigateToAlerts = { navController.navigate(Routes.ALERTS) },
                                onNavigateToHistory = { navigateTopLevel(Routes.HISTORY) },
                                onNavigateToAbout = { navController.navigate(Routes.ABOUT) },
                                onOpenAlertDetail = { id -> navController.navigate(Routes.alertDetail(id)) }
                            )
                        }

                        composable(Routes.PROTECTION) {
                            ProtectionScreen(
                                uiState = uiState,
                                onToggleProtection = viewModel::setProtectionEnabled,
                                onRequestDeviceAdmin = requestDeviceAdmin,
                                onDisableDeviceAdmin = {
                                    PermissionHelper.removeDeviceAdmin(context)
                                    viewModel.refreshSystemState()
                                },
                                onSetDelaySeconds = viewModel::setFalseAlertDelaySeconds,
                                onSetKeepCancelled = viewModel::setKeepCancelledEvidence,
                                onToggleSimAlert = viewModel::setSimChangeAlertEnabled,
                                onRegisterSimBaseline = viewModel::registerCurrentSimAsReference,
                                onToggleBootAlert = viewModel::setBootAlertEnabled,
                                onNavigateToCapture = { navController.navigate(Routes.CAPTURE) },
                                onNavigateToLocation = { navController.navigate(Routes.LOCATION) }
                            )
                        }

                        composable(Routes.CAPTURE) {
                            CaptureScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleFront = viewModel::setFrontCameraEnabled,
                                onSetBurstCount = viewModel::setFrontBurstCount,
                                onToggleRear = viewModel::setRearCameraEnabled,
                                onToggleVideo = viewModel::setVideoEnabled,
                                onSetVideoDuration = viewModel::setVideoDurationSeconds,
                                onToggleAudio = viewModel::setAudioEnabled,
                                onRequestPermissions = requestAllPermissions,
                                onTestCapture = viewModel::triggerRealTestCapture,
                                onOpenAlertDetail = { id -> navController.navigate(Routes.alertDetail(id)) }
                            )
                        }

                        composable(Routes.LOCATION) {
                            LocationScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleLocation = viewModel::setLocationEnabled,
                                onFetchLocation = viewModel::fetchLiveLocation,
                                onRequestPermissions = requestAllPermissions,
                                onOpenLocationSettings = openLocationSettings,
                                onNavigateToMap = { navigateTopLevel(Routes.MAP) }
                            )
                        }

                        composable(Routes.ALERTS) {
                            AlertsScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleEmailAlerts = viewModel::setEmailAlertsEnabled,
                                onSaveConfig = viewModel::saveEmailSettings,
                                onClearPassword = viewModel::clearSavedSmtpPassword,
                                onSendTestEmail = viewModel::sendTestEmail,
                                onRetryPendingQueue = viewModel::retryAllPendingEmails
                            )
                        }

                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                uiState = uiState,
                                onRetryPending = viewModel::retryAllPendingEmails,
                                onOpenAlertDetail = { id -> navController.navigate(Routes.alertDetail(id)) }
                            )
                        }

                        composable(
                            route = Routes.ALERT_DETAIL,
                            arguments = listOf(navArgument("alertId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val alertId = backStackEntry.arguments?.getLong("alertId") ?: -1L
                            val alert by viewModel.observeAlert(alertId)
                                .collectAsStateWithLifecycle(initialValue = uiState.alerts.firstOrNull { it.id == alertId })
                            AlertDetailScreen(
                                alert = alert,
                                onBack = { navController.popBackStack() },
                                onRetrySend = viewModel::retrySingleAlertEmail,
                                onDelete = viewModel::deleteAlert
                            )
                        }

                        composable(Routes.MAP) {
                            MapScreen(
                                uiState = uiState,
                                onFetchLocation = viewModel::fetchLiveLocation,
                                onOpenAlertDetail = { id -> navController.navigate(Routes.alertDetail(id)) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onRequestPermissions = requestAllPermissions,
                                onRequestDeviceAdmin = requestDeviceAdmin,
                                onRequestBatteryExemption = requestBatteryExemption,
                                onOpenAppSettings = openAppSettings,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetMaxAlerts = viewModel::setMaxAlertsStored,
                                onDeleteAllData = viewModel::deleteAllAlerts,
                                onNavigateToAlerts = { navController.navigate(Routes.ALERTS) },
                                onNavigateToCapture = { navController.navigate(Routes.CAPTURE) },
                                onNavigateToLocation = { navController.navigate(Routes.LOCATION) },
                                onNavigateToAbout = { navController.navigate(Routes.ABOUT) }
                            )
                        }

                        composable(Routes.ABOUT) {
                            AboutScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
