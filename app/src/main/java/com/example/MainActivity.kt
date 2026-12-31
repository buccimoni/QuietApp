package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.PermissionHelper
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.QuietAppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as QuietAppApplication
        MainViewModel.Factory(app, app.container.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuietAppTheme(darkTheme = true) {
                QuietAppRoot(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.DoNotDisturbOn,
        unselectedIcon = Icons.Outlined.DoNotDisturbOn
    ),
    NavDestination(
        tab = AppTab.APPS,
        labelRes = R.string.nav_apps,
        selectedIcon = Icons.Rounded.Apps,
        unselectedIcon = Icons.Outlined.Apps
    ),
    NavDestination(
        tab = AppTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune
    )
)

@Composable
private fun QuietAppRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshSystemState()
    }

    val openUsageAccess: () -> Unit = {
        runCatching { context.startActivity(PermissionHelper.usageAccessIntent(context)) }
            .onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("設定画面を開けませんでした")
                }
            }
    }

    val openDndAccess: () -> Unit = {
        runCatching { context.startActivity(PermissionHelper.dndAccessIntent()) }
            .onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("DND設定画面を開けませんでした")
                }
            }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runCatching {
                context.startActivity(PermissionHelper.appNotificationSettingsIntent(context))
            }
        }
    }

    val openNotificationSettings: () -> Unit = {
        runCatching {
            context.startActivity(PermissionHelper.appNotificationSettingsIntent(context))
        }
    }

    val openBatteryOptimization: () -> Unit = {
        runCatching {
            context.startActivity(PermissionHelper.batteryOptimizationIntent())
        }.onFailure {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("バッテリー設定画面を開けませんでした")
            }
        }
    }

    val handleToggleMonitoring: (Boolean) -> Unit = { enabled ->
        if (enabled && !uiState.permissionStatus.allRequiredGranted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("先に必要な権限を許可してください")
            }
        } else if (enabled && !uiState.permissionStatus.isIgnoringBatteryOptimization) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("安定動作のためバッテリー最適化を「制限なし」にしてください")
            }
        }
        viewModel.setMonitoringEnabled(enabled)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Destinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tab.testTag)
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(1f))
                        Destinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tab.testTag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(
                        targetState = uiState.currentTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onToggleMonitoring = handleToggleMonitoring,
                                onOpenUsageAccess = openUsageAccess,
                                onOpenDndAccess = openDndAccess,
                                onOpenBatteryOptimization = openBatteryOptimization,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onNavigateToApps = { viewModel.selectTab(AppTab.APPS) },
                                onNavigateToSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                                loadAppIcon = viewModel::loadAppIcon
                            )

                            AppTab.APPS -> AppsScreen(
                                uiState = uiState,
                                onBack = { viewModel.selectTab(AppTab.HOME) },
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setAppFilter,
                                onShowSystemAppsChange = viewModel::setShowSystemApps,
                                onRefreshApps = viewModel::refreshApps,
                                onToggleAppRule = viewModel::toggleAppRule,
                                onSaveAppRule = viewModel::saveAppRule,
                                onClearAppRuleOverride = viewModel::clearAppRuleOverride,
                                loadAppIcon = viewModel::loadAppIcon
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onBack = { viewModel.selectTab(AppTab.HOME) },
                                onSelectDefaultDndMode = viewModel::setDefaultDndMode,
                                onSelectExitDelay = viewModel::setExitDelaySeconds,
                                onToggleRestorePrevious = viewModel::setRestorePreviousFilter,
                                onToggleIgnoreSystemUi = viewModel::setIgnoreSystemUi,
                                onOpenUsageAccess = openUsageAccess,
                                onOpenDndAccess = openDndAccess,
                                onOpenNotificationSettings = openNotificationSettings,
                                onOpenBatteryOptimization = openBatteryOptimization,
                                onClearAllLogs = viewModel::clearAllLogs
                            )
                        }
                    }
                }
            }
        }
    }
}
