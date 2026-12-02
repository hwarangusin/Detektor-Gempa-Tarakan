package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.AiAssistantSheet
import com.example.ui.components.EmergencyAlertOverlay
import com.example.ui.components.QuakeDetailSheet
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.QuakeFeedScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SafetyScreen
import com.example.ui.screens.WeatherTarakanScreen
import com.example.ui.theme.TarakanQuakeTheme

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    MONITOR("monitor", "Monitor", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    RADAR("radar", "Radar", Icons.Filled.Radar, Icons.Outlined.Radar),
    WEATHER("weather", "Cuaca", Icons.Filled.Cloud, Icons.Outlined.Cloud),
    FEED("feed", "Gempa", Icons.Filled.Public, Icons.Outlined.Public),
    SAFETY("safety", "Siaga", Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety)
}

@Composable
fun TarakanQuakeApp(viewModel: SeismicViewModel) {
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tremorLogs by viewModel.tremorLogs.collectAsStateWithLifecycle()
    val filteredQuakes by viewModel.filteredQuakeEvents.collectAsStateWithLifecycle()
    val tarakanQuakes by viewModel.tarakanZoneQuakes.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val syncState by viewModel.feedSyncState.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val usingLiveLocation by viewModel.usingLiveLocation.collectAsStateWithLifecycle()
    val alertOverlay by viewModel.alertOverlay.collectAsStateWithLifecycle()
    val sosTorchActive by viewModel.sosTorchActive.collectAsStateWithLifecycle()
    val selectedQuake by viewModel.selectedQuake.collectAsStateWithLifecycle()
    val weatherUiState by viewModel.weatherUiState.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val isAiSheetOpen by viewModel.isAiSheetOpen.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    TarakanQuakeTheme(darkTheme = settings.darkThemeEnabled) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                floatingActionButton = {
                    ExtendedFloatingActionButton(
                        onClick = viewModel::openAiAssistant,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = "Buka Asisten Suara AI Indonesia, Info BMKG/USGS & Evakuasi"
                            )
                        },
                        text = { Text("Suara AI") },
                        modifier = Modifier.testTag("voice_ai_fab")
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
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
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = AppDestination.MONITOR.route
                        ) {
                            composable(AppDestination.MONITOR.route) {
                                MonitorScreen(
                                    telemetry = telemetry,
                                    settings = settings,
                                    tremorLogs = tremorLogs,
                                    latestTarakanQuake = tarakanQuakes.firstOrNull() ?: filteredQuakes.firstOrNull(),
                                    userLocation = userLocation,
                                    networkStatus = networkStatus,
                                    onToggleMonitoring = viewModel::toggleMonitoring,
                                    onStartCalibration = viewModel::startCalibration,
                                    onTestAlarm = viewModel::triggerTestAlarm,
                                    onToggleAlarmMaster = {
                                        viewModel.setAlarmMasterEnabled(!settings.alarmMasterEnabled)
                                    },
                                    onTestMagnitudeScale = viewModel::triggerTestBmkgScaleAlarm,
                                    onTriggerTsunamiAlarm = { zoneLabel ->
                                        viewModel.triggerTsunamiAlarm(zoneLabel, isTest = true)
                                    },
                                    onSelectSensitivity = viewModel::setSensitivityProfile,
                                    onMarkLogFalsePositive = viewModel::markLogFalsePositive,
                                    onClearLogs = viewModel::clearTremorLogs
                                )
                            }
                            composable(AppDestination.RADAR.route) {
                                RadarScreen(
                                    userLocation = userLocation,
                                    usingLiveLocation = usingLiveLocation,
                                    tarakanQuakes = tarakanQuakes,
                                    allQuakes = filteredQuakes,
                                    radiusKm = settings.tarakanRadiusKm,
                                    onRefreshLocation = viewModel::refreshUserLocation,
                                    onQuakeClick = viewModel::selectQuakeForDetail
                                )
                            }
                            composable(AppDestination.WEATHER.route) {
                                WeatherTarakanScreen(
                                    weatherState = weatherUiState,
                                    networkStatus = networkStatus,
                                    onRefreshWeather = viewModel::refreshTarakanWeather,
                                    onSelectWindyLayer = viewModel::selectWindyLayer
                                )
                            }
                            composable(AppDestination.FEED.route) {
                                QuakeFeedScreen(
                                    events = filteredQuakes,
                                    selectedFilter = selectedFilter,
                                    syncState = syncState,
                                    networkStatus = networkStatus,
                                    onSelectFilter = viewModel::setFeedFilter,
                                    onRefresh = viewModel::refreshQuakeFeeds,
                                    onQuakeClick = viewModel::selectQuakeForDetail
                                )
                            }
                            composable(AppDestination.SAFETY.route) {
                                SafetyScreen(
                                    settings = settings,
                                    sosTorchActive = sosTorchActive,
                                    hasFlashlight = viewModel.hasFlashlight,
                                    isDndBypassGranted = viewModel.isDndBypassGranted,
                                    onToggleSosTorch = viewModel::toggleSosTorch,
                                    onTestAlarm = viewModel::triggerTestAlarm,
                                    onAlarmMasterToggle = viewModel::setAlarmMasterEnabled,
                                    onBmkgAutoAlarmToggle = viewModel::setBmkgAutoAlarmEnabled,
                                    onOpenDndSettings = { viewModel.openDndPolicySettings(context) },
                                    onSirenToggle = viewModel::setSirenEnabled,
                                    onTorchToggle = viewModel::setTorchStrobeEnabled,
                                    onVibrationToggle = viewModel::setVibrationEnabled,
                                    onRadiusChange = viewModel::setTarakanRadiusKm,
                                    onDarkThemeToggle = viewModel::setDarkThemeEnabled
                                )
                            }
                        }
                    }
                }
            }

            if (isAiSheetOpen) {
                AiAssistantSheet(
                    aiState = aiUiState,
                    userLocation = userLocation,
                    recentQuakes = filteredQuakes,
                    onSendMessage = viewModel::sendAiMessage,
                    onQuakeSelect = { quake ->
                        viewModel.closeAiAssistant()
                        viewModel.selectQuakeForDetail(quake)
                    },
                    onDismiss = viewModel::closeAiAssistant
                )
            }

            selectedQuake?.let { quake ->
                QuakeDetailSheet(
                    quake = quake,
                    onDismiss = { viewModel.selectQuakeForDetail(null) }
                )
            }

            alertOverlay?.let { alert ->
                EmergencyAlertOverlay(
                    alert = alert,
                    onStopAlarm = { viewModel.dismissAlarm(markFalsePositive = false) },
                    onDisableAlarmMode = { viewModel.setAlarmMasterEnabled(false) },
                    onMarkFalsePositive = { viewModel.dismissAlarm(markFalsePositive = true) }
                )
            }
        }
    }
}
