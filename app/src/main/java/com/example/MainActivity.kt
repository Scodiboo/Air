package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.liteboost.core.model.MaintenanceDeepLinkTarget
import com.example.liteboost.core.model.WizardStepId
import com.example.liteboost.data.maintenance.MaintenanceNotificationHelper
import com.example.liteboost.feature.apps.AppManagerScreen
import com.example.liteboost.feature.apps.AppManagerViewModel
import com.example.liteboost.feature.background.BackgroundHelperScreen
import com.example.liteboost.feature.background.BackgroundHelperViewModel
import com.example.liteboost.feature.cleaner.StorageCleanerScreen
import com.example.liteboost.feature.cleaner.StorageCleanerViewModel
import com.example.liteboost.feature.dashboard.DashboardScreen
import com.example.liteboost.feature.dashboard.DashboardViewModel
import com.example.liteboost.feature.focus.FocusModeScreen
import com.example.liteboost.feature.focus.FocusModeViewModel
import com.example.liteboost.feature.maintenance.MaintenanceScreen
import com.example.liteboost.feature.maintenance.MaintenanceViewModel
import com.example.liteboost.feature.shizuku.ShizukuScreen
import com.example.liteboost.feature.shizuku.ShizukuViewModel
import com.example.liteboost.feature.tools.ToolsHubScreen
import com.example.liteboost.feature.wizard.PerformanceWizardScreen
import com.example.liteboost.feature.wizard.PerformanceWizardViewModel
import com.example.ui.theme.LiteBoostTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object CleanerRoute

@Serializable
data object AppsRoute

@Serializable
data object BackgroundRoute

@Serializable
data object ToolsRoute

@Serializable
data object WizardRoute

@Serializable
data object ShizukuRoute

@Serializable
data object MaintenanceRoute

@Serializable
data object FocusRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink = intent.getStringExtra(MaintenanceNotificationHelper.EXTRA_DEEP_LINK_ROUTE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink = intent?.getStringExtra(MaintenanceNotificationHelper.EXTRA_DEEP_LINK_ROUTE)

        setContent {
            LiteBoostTheme {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDest = backStackEntry?.destination

                LaunchedEffect(pendingDeepLink) {
                    val target = pendingDeepLink ?: return@LaunchedEffect
                    pendingDeepLink = null
                    when (target) {
                        MaintenanceDeepLinkTarget.CLEANER.routeArg -> {
                            navController.navigate(CleanerRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                        MaintenanceDeepLinkTarget.APPS.routeArg -> {
                            navController.navigate(AppsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                        else -> Unit
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<DashboardRoute>() == true,
                                onClick = {
                                    navController.navigate(DashboardRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_dashboard),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_dashboard)) },
                                modifier = Modifier.testTag("nav_dashboard")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<CleanerRoute>() == true,
                                onClick = {
                                    navController.navigate(CleanerRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_clean),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_cleaner)) },
                                modifier = Modifier.testTag("nav_cleaner")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppsRoute>() == true,
                                onClick = {
                                    navController.navigate(AppsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_apps),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_apps)) },
                                modifier = Modifier.testTag("nav_apps")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<BackgroundRoute>() == true,
                                onClick = {
                                    navController.navigate(BackgroundRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_background),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_background)) },
                                modifier = Modifier.testTag("nav_background")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<ToolsRoute>() == true ||
                                    currentDest?.hasRoute<WizardRoute>() == true ||
                                    currentDest?.hasRoute<ShizukuRoute>() == true ||
                                    currentDest?.hasRoute<MaintenanceRoute>() == true ||
                                    currentDest?.hasRoute<FocusRoute>() == true,
                                onClick = {
                                    navController.navigate(ToolsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_tools),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_tools)) },
                                modifier = Modifier.testTag("nav_tools")
                            )
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute
                    ) {
                        composable<DashboardRoute> {
                            val viewModel: DashboardViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.scanDevice()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            DashboardScreen(
                                uiState = uiState,
                                onScanNow = viewModel::scanDevice,
                                onSaveBaseline = viewModel::saveCurrentAsBaseline,
                                onClearBaseline = viewModel::clearBaseline,
                                onShowScoreBreakdown = viewModel::setScoreBreakdownVisible,
                                onShowHonestySheet = viewModel::setHonestySheetVisible,
                                contentPadding = innerPadding
                            )
                        }

                        composable<CleanerRoute> {
                            val viewModel: StorageCleanerViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.refreshPermissions()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            StorageCleanerScreen(
                                uiState = uiState,
                                onRequestScan = viewModel::startScan,
                                onCancelScan = viewModel::cancelScan,
                                onThresholdChanged = viewModel::setLargeFileThresholdMb,
                                onSelectCategory = viewModel::selectCategory,
                                onToggleItem = viewModel::toggleItemSelection,
                                onSelectAllVisible = viewModel::selectAllVisible,
                                onClearSelection = viewModel::clearSelection,
                                onOpenPreview = viewModel::openPreview,
                                onRequestDeleteConfirmation = viewModel::requestDeleteConfirmation,
                                onDismissDeleteConfirmation = viewModel::dismissDeleteConfirmation,
                                onConfirmDeleteSelected = viewModel::confirmDeleteSelected,
                                onLegacyPermissionResult = viewModel::onLegacyPermissionResult,
                                onDismissPermissionExplanation = {
                                    viewModel.setPermissionExplanationVisible(false)
                                },
                                onSafFolderPicked = viewModel::onSafFolderPicked,
                                onRemoveSafFolder = viewModel::removeSafFolder,
                                onSystemDeleteConsentResult = viewModel::onSystemDeleteConsentResult,
                                onDismissCleanupResult = viewModel::dismissCleanupResult,
                                contentPadding = innerPadding
                            )
                        }

                        composable<AppsRoute> {
                            val viewModel: AppManagerViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.onResumeRefresh()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            AppManagerScreen(
                                uiState = uiState,
                                onRefresh = viewModel::refreshApps,
                                onSortChanged = viewModel::setSortOrder,
                                onFilterChanged = viewModel::setFilterMode,
                                onSearchChanged = viewModel::setSearchQuery,
                                onSelectApp = viewModel::selectApp,
                                onOpenUsageAccessSettings = {
                                    startActivity(viewModel.usageAccessSettingsIntent())
                                },
                                onShowUsageExplanation = viewModel::setUsageExplanationVisible,
                                onLaunchUninstall = { app ->
                                    viewModel.recordPendingSystemAction(app)
                                    startActivity(
                                        Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                                    )
                                },
                                onLaunchAppInfo = { app ->
                                    viewModel.recordPendingSystemAction(app)
                                    startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${app.packageName}")
                                        )
                                    )
                                },
                                onDismissActionOutcome = viewModel::dismissActionOutcome,
                                contentPadding = innerPadding
                            )
                        }

                        composable<BackgroundRoute> {
                            val viewModel: BackgroundHelperViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.onResumeRefresh()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            BackgroundHelperScreen(
                                uiState = uiState,
                                onRefresh = viewModel::refresh,
                                onSelectFilter = viewModel::setFilterMode,
                                onShowUsageExplanation = viewModel::setUsageExplanationVisible,
                                onOpenUsageAccessSettings = {
                                    startActivity(viewModel.usageAccessSettingsIntent())
                                },
                                onOpenBatteryUsageSummary = {
                                    viewModel.resolveBatteryUsageIntent()?.let { startActivity(it) }
                                },
                                onOpenBatteryOptimizationSettings = {
                                    viewModel.resolveBatteryOptimizationIntent()?.let { startActivity(it) }
                                },
                                onOpenAppRestriction = { pkg ->
                                    viewModel.resolveAppRestrictionIntent(pkg)?.let { startActivity(it) }
                                },
                                onDismissIntentNotice = viewModel::dismissIntentNotice,
                                contentPadding = innerPadding
                            )
                        }

                        composable<ToolsRoute> {
                            val wizardViewModel: PerformanceWizardViewModel = hiltViewModel()
                            val shizukuViewModel: ShizukuViewModel = hiltViewModel()
                            val maintenanceViewModel: MaintenanceViewModel = hiltViewModel()
                            val focusViewModel: FocusModeViewModel = hiltViewModel()
                            val wizardState by wizardViewModel.uiState.collectAsStateWithLifecycle()
                            val shizukuState by shizukuViewModel.uiState.collectAsStateWithLifecycle()
                            val maintenanceState by maintenanceViewModel.uiState.collectAsStateWithLifecycle()
                            val focusState by focusViewModel.uiState.collectAsStateWithLifecycle()

                            ToolsHubScreen(
                                shizukuAdvancedEnabled = shizukuState.advancedModeEnabled,
                                verifiedWizardStepsCount = wizardState.verifiedSteps.size,
                                totalWizardStepsCount = WizardStepId.entries.size,
                                maintenanceEnabled = maintenanceState.settings.enabled,
                                focusChecklistCount = focusState.checklist.completedStepsCount,
                                onOpenWizard = { navController.navigate(WizardRoute) },
                                onOpenMaintenance = { navController.navigate(MaintenanceRoute) },
                                onOpenFocusMode = { navController.navigate(FocusRoute) },
                                onOpenShizuku = { navController.navigate(ShizukuRoute) },
                                contentPadding = innerPadding
                            )
                        }

                        composable<WizardRoute> {
                            val viewModel: PerformanceWizardViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.onResumeReEvaluate()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            PerformanceWizardScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onRefresh = viewModel::refreshReadings,
                                onGoToStep = viewModel::goToStep,
                                onPreviousStep = viewModel::previousStep,
                                onSkipStep = viewModel::skipCurrentStep,
                                onNextStep = viewModel::nextStep,
                                onResetProgress = viewModel::resetProgress,
                                onOpenDeveloperOrAbout = {
                                    viewModel.openDeveloperOrAboutSettings()?.let { runCatching { startActivity(it) } }
                                },
                                onOpenDataSaver = {
                                    viewModel.openDataSaverSettings()?.let { runCatching { startActivity(it) } }
                                },
                                onOpenWallpaperPicker = {
                                    viewModel.openWallpaperPicker()?.let { runCatching { startActivity(it) } }
                                },
                                onOpenLiteAppStore = { pkg ->
                                    viewModel.openLiteAppStore(pkg)?.let { runCatching { startActivity(it) } }
                                },
                                onDismissIntentNotice = viewModel::dismissIntentNotice,
                                contentPadding = innerPadding
                            )
                        }

                        composable<ShizukuRoute> {
                            val viewModel: ShizukuViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.onResumeRefresh()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            ShizukuScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleAdvancedMode = viewModel::setAdvancedModeEnabled,
                                onRefreshStatus = viewModel::refreshStatusAndData,
                                onRequestPermission = viewModel::requestShizukuPermission,
                                onOpenOrGetShizuku = {
                                    viewModel.resolveOpenOrGetShizukuIntent()?.let { runCatching { startActivity(it) } }
                                },
                                onSearchChanged = viewModel::setSearchQuery,
                                onApplyAnimationScale = viewModel::applyAnimationScales,
                                onRequestDisableApp = viewModel::requestDisableApp,
                                onDismissDisableDialog = viewModel::dismissDisableDialog,
                                onConfirmDisableApp = viewModel::confirmDisablePendingApp,
                                onEnablePackage = viewModel::enablePackage,
                                onRequestReenableAll = viewModel::requestReenableAllConfirmation,
                                onConfirmReenableAll = viewModel::confirmReenableAll,
                                onClearCache = viewModel::clearAppCache,
                                onClearLog = viewModel::clearActionLog,
                                onDismissFeedback = viewModel::dismissFeedback,
                                onDismissIntentNotice = viewModel::dismissIntentNotice,
                                contentPadding = innerPadding
                            )
                        }

                        composable<MaintenanceRoute> {
                            val viewModel: MaintenanceViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.refreshPermissionState()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            MaintenanceScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleEnabled = viewModel::onToggleEnabled,
                                onDismissPermissionExplanation = viewModel::dismissPermissionExplanation,
                                onNotificationPermissionResult = viewModel::onNotificationPermissionResult,
                                onSelectDayOfWeek = viewModel::onSelectDayOfWeek,
                                onToggleRequireCharging = viewModel::onToggleRequireCharging,
                                onRunCheckNow = viewModel::runCheckNow,
                                onOpenNotificationSettings = {
                                    viewModel.resolveNotificationSettingsIntent()?.let {
                                        runCatching { startActivity(it) }
                                    }
                                },
                                onDismissIntentNotice = viewModel::dismissIntentNotice,
                                contentPadding = innerPadding
                            )
                        }

                        composable<FocusRoute> {
                            val viewModel: FocusModeViewModel = hiltViewModel()
                            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(lifecycleOwner) {
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        viewModel.onResumeRefresh()
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }

                            FocusModeScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onRefresh = { viewModel.refreshSession(isInitial = false) },
                                onShowDndExplanation = viewModel::setDndExplanationVisible,
                                onOpenDndPolicySettings = {
                                    viewModel.resolveDndAccessIntent()?.let {
                                        runCatching { startActivity(it) }
                                    }
                                },
                                onToggleDnd = viewModel::toggleDnd,
                                onOpenAppInfo = { pkg ->
                                    viewModel.resolveAppInfoIntent(pkg)?.let {
                                        runCatching { startActivity(it) }
                                    }
                                },
                                onOpenUsageAccessSettings = {
                                    runCatching { startActivity(viewModel.resolveUsageAccessIntent()) }
                                },
                                onToggleRecentAppsReviewed = viewModel::toggleRecentAppsReviewed,
                                onOpenWizard = { navController.navigate(WizardRoute) },
                                onToggleBatteryChecked = viewModel::toggleBatteryChecked,
                                onShowGamePicker = viewModel::setGamePickerVisible,
                                onGameSearchChanged = viewModel::setGameSearchQuery,
                                onSelectGame = viewModel::selectGame,
                                onLaunchSelectedGame = {
                                    viewModel.resolveSelectedGameLaunchIntent()?.let {
                                        runCatching { startActivity(it) }
                                    }
                                },
                                onEndFocusMode = viewModel::endFocusMode,
                                onDismissIntentNotice = viewModel::dismissIntentNotice,
                                onDismissSessionEndedNotice = viewModel::dismissSessionEndedNotice,
                                contentPadding = innerPadding
                            )
                        }
                    }
                }
            }
        }
    }
}
