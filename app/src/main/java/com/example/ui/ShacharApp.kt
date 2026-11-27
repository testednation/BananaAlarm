package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.model.AlarmEntity
import com.example.ui.components.AlarmEditorSheet
import com.example.ui.components.LocationPickerSheet
import com.example.ui.components.QuickAlarmSheet
import com.example.ui.components.TestModeSheet
import com.example.ui.components.ZmanimDisplayPickerSheet
import com.example.ui.screens.ActiveAlarmOverlay
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.AmbientDisplayScreen
import com.example.ui.screens.NightlightScreen
import com.example.ui.screens.SoundsWeatherScreen
import com.example.ui.screens.ZmanimScreen
import com.example.viewmodel.ShacharViewModel

const val ROUTE_ALARMS = "alarms"
const val ROUTE_SOUNDS = "sounds"
const val ROUTE_ZMANIM = "zmanim"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val MAIN_TABS = listOf(
    NavTab(ROUTE_ALARMS, R.string.nav_alarms, Icons.Rounded.Alarm, Icons.Outlined.Alarm),
    NavTab(ROUTE_SOUNDS, R.string.nav_sounds, Icons.Rounded.Forest, Icons.Outlined.Forest),
    NavTab(ROUTE_ZMANIM, R.string.nav_zmanim, Icons.Rounded.WbTwilight, Icons.Outlined.WbTwilight)
)

@Composable
fun ShacharApp(viewModel: ShacharViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_ALARMS

    var isAmbientMode by remember { mutableStateOf(false) }
    LaunchedEffect(isAmbientMode) {
        viewModel.setAmbientModeActive(isAmbientMode)
    }
    var showLocationPicker by remember { mutableStateOf(false) }
    var showTestModeSheet by remember { mutableStateOf(false) }
    var showZmanDisplayPicker by remember { mutableStateOf(false) }
    var showQuickAlarmSheet by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var showAlarmEditor by remember { mutableStateOf(false) }

    val customMusicPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomRingtone(uri)
        }
    }

    fun launchCustomMusicPicker() {
        customMusicPickerLauncher.launch(arrayOf("audio/*"))
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.detectCoarseLocation()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully by service fallback */ }

    fun ensureNotificationPermissionIfNeeded() {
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

    fun requestLocationDetection() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.detectCoarseLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    fun navigateToTab(route: String) {
        viewModel.stopPreviewSound()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (uiState.isNightlightOpen) {
            NightlightScreen(
                uiState = uiState,
                onExit = viewModel::closeNightlight,
                onSelectPreset = viewModel::setNightlightPreset,
                onBrightnessChange = viewModel::setNightlightBrightness,
                onToggleBreathing = viewModel::setNightlightBreathing,
                onSelectTimerMinutes = viewModel::setNightlightTimerMinutes,
                onToggleMiniClock = viewModel::setNightlightMiniClock,
                onSelectLullaby = viewModel::setNightlightLullaby
            )
        } else if (isAmbientMode) {
            AmbientDisplayScreen(
                uiState = uiState,
                onExit = { isAmbientMode = false },
                onOpenNightlight = {
                    isAmbientMode = false
                    viewModel.openNightlight()
                },
                onOpenZmanDisplayPicker = { showZmanDisplayPicker = true },
                onSelectStyle = viewModel::setAmbientThemeStyle,
                onDimChange = viewModel::setAmbientDimLevel,
                onToggleSeconds = viewModel::setAmbientShowSeconds,
                onToggleDrift = viewModel::setOledDriftEnabled,
                onToggleBatterySaver = viewModel::setAmbientBatterySaverEnabled,
                onTestGentleWakeup = {
                    viewModel.triggerTestAlarm(uiState.alarms.firstOrNull { it.isEnabled })
                }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 640.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            MAIN_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(id = tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(id = tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_rail_${tab.route}")
                                )
                            }
                            NavigationRailItem(
                                selected = false,
                                onClick = {
                                    viewModel.stopPreviewSound()
                                    isAmbientMode = true
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Bedtime,
                                        contentDescription = stringResource(id = R.string.nav_ambient)
                                    )
                                },
                                label = { Text(stringResource(id = R.string.nav_ambient)) },
                                modifier = Modifier.testTag("nav_rail_ambient")
                            )
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        floatingActionButton = {
                            if (currentRoute == ROUTE_ALARMS) {
                                FloatingActionButton(
                                    onClick = {
                                        editingAlarm = null
                                        showAlarmEditor = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("add_alarm_fab")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(id = R.string.action_add_alarm)
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp
                                ) {
                                    MAIN_TABS.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(id = tab.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(id = tab.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                                        )
                                    }
                                    NavigationBarItem(
                                        selected = false,
                                        onClick = {
                                            viewModel.stopPreviewSound()
                                            isAmbientMode = true
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Bedtime,
                                                contentDescription = stringResource(id = R.string.nav_ambient)
                                            )
                                        },
                                        label = { Text(stringResource(id = R.string.nav_ambient)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_tab_ambient")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_ALARMS,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(ROUTE_ALARMS) {
                                AlarmsScreen(
                                    uiState = uiState,
                                    onOpenLocationPicker = { showLocationPicker = true },
                                    onRefreshWeather = { viewModel.refreshWeather() },
                                    onOpenAmbientMode = {
                                        viewModel.stopPreviewSound()
                                        isAmbientMode = true
                                    },
                                    onOpenNightlight = {
                                        viewModel.openNightlight()
                                    },
                                    onOpenTestMode = {
                                        showTestModeSheet = true
                                    },
                                    onOpenZmanDisplayPicker = {
                                        showZmanDisplayPicker = true
                                    },
                                    onCreateQuickAlarm = { mins ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.createQuickAlarm(minutesFromNow = mins)
                                    },
                                    onOpenQuickAlarmSheet = {
                                        showQuickAlarmSheet = true
                                    },
                                    onClearTestOverride = {
                                        viewModel.setTestWeatherOverride(null)
                                    },
                                    onCancelDelayedTest = {
                                        viewModel.cancelDelayedAlarmTest()
                                    },
                                    onTestGentleWakeup = { alarm -> viewModel.triggerTestAlarm(alarm) },
                                    onEditAlarm = { alarm ->
                                        editingAlarm = alarm
                                        showAlarmEditor = true
                                    },
                                    onToggleAlarm = { alarm, enabled ->
                                        if (enabled) ensureNotificationPermissionIfNeeded()
                                        viewModel.toggleAlarm(alarm, enabled)
                                    },
                                    onAddAlarmClick = {
                                        editingAlarm = null
                                        showAlarmEditor = true
                                    }
                                )
                            }

                            composable(ROUTE_SOUNDS) {
                                SoundsWeatherScreen(
                                    uiState = uiState,
                                    onTogglePreviewSound = viewModel::togglePreviewSound,
                                    onTestSoundAlarm = { sound ->
                                        viewModel.triggerTestAlarm(
                                            AlarmEntity(
                                                id = 888,
                                                hour = 7,
                                                minute = 0,
                                                label = "${sound.title} Preview",
                                                durationSeconds = uiState.settings.defaultDurationSeconds,
                                                soundId = sound.id,
                                                weatherVolumeEnabled = uiState.settings.weatherVolumeEnabled
                                            )
                                        )
                                    },
                                    onImportCustomRingtone = { launchCustomMusicPicker() },
                                    onTogglePreviewCustomRingtone = viewModel::togglePreviewCustomRingtone,
                                    onTestCustomRingtoneAlarm = { ringtone ->
                                        viewModel.triggerTestAlarm(
                                            AlarmEntity(
                                                id = 889,
                                                hour = 7,
                                                minute = 0,
                                                label = "${ringtone.title} Preview",
                                                durationSeconds = uiState.settings.defaultDurationSeconds,
                                                soundId = ringtone.id,
                                                weatherVolumeEnabled = uiState.settings.weatherVolumeEnabled
                                            )
                                        )
                                    },
                                    onDeleteCustomRingtone = viewModel::deleteCustomRingtone,
                                    onSetSmartSnoozeMode = viewModel::setSmartSnoozeMode,
                                    onToggleWeatherVolume = viewModel::setWeatherVolumeEnabled,
                                    onSetVolumeScalingBasis = viewModel::setVolumeScalingBasis,
                                    onGentlenessChange = viewModel::setGentlenessBias,
                                    onSetDefaultDuration = viewModel::setDefaultDurationSeconds,
                                    onToggleCelsius = viewModel::setUseCelsius,
                                    onToggle24Hour = viewModel::setUse24HourClock,
                                    onToggleBatterySaver = viewModel::setAmbientBatterySaverEnabled
                                )
                            }

                            composable(ROUTE_ZMANIM) {
                                ZmanimScreen(
                                    uiState = uiState,
                                    onOpenLocationPicker = { showLocationPicker = true },
                                    onOpenZmanDisplayPicker = { showZmanDisplayPicker = true },
                                    onSelectProvider = viewModel::setZmanimProvider,
                                    onDownloadOfflinePack = viewModel::downloadOfflineZmanimPack,
                                    onClearOfflinePack = viewModel::clearOfflineZmanimPack,
                                    onSaveProxyUrl = viewModel::saveMyZmanimProxyUrl,
                                    onSyncMyZmanim = { viewModel.syncMyZmanim(preferOfflineCache = false, announce = true) },
                                    onImportMyZmanimPostal = viewModel::importMyZmanimByPostal,
                                    onTogglePinZman = viewModel::togglePinnedZmanKey,
                                    onShiftDay = viewModel::shiftZmanimDay,
                                    onResetToday = viewModel::resetZmanimToday,
                                    onSetAlarmForZman = { zman ->
                                        ensureNotificationPermissionIfNeeded()
                                        viewModel.createAlarmForZman(zman, minutesBefore = 15)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Status Banner
        AnimatedVisibility(
            visible = uiState.statusBanner != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Full-Screen Active Alarm Ringing Overlay (10s default gentle wakeup)
        AnimatedVisibility(
            visible = uiState.ringState.isRinging,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ActiveAlarmOverlay(
                ringState = uiState.ringState,
                onSmartSnooze = viewModel::smartSnoozeActiveAlarm,
                onDismiss = viewModel::dismissActiveAlarm
            )
        }
    }

    // Modal Bottom Sheets
    if (showAlarmEditor) {
        AlarmEditorSheet(
            initialAlarm = editingAlarm,
            defaultDurationSeconds = uiState.settings.defaultDurationSeconds,
            use24Hour = uiState.settings.use24HourClock,
            customRingtones = uiState.customRingtones,
            previewingSoundId = uiState.previewingSoundId,
            onPreviewSound = viewModel::togglePreviewSound,
            onPreviewCustomRingtone = viewModel::togglePreviewCustomRingtone,
            onAddCustomMusic = { launchCustomMusicPicker() },
            onStopPreview = viewModel::stopPreviewSound,
            onDismiss = {
                showAlarmEditor = false
                editingAlarm = null
            },
            onSave = { saved ->
                ensureNotificationPermissionIfNeeded()
                viewModel.saveAlarm(saved)
                showAlarmEditor = false
                editingAlarm = null
            },
            onDelete = { toDelete ->
                viewModel.deleteAlarm(toDelete)
                showAlarmEditor = false
                editingAlarm = null
            }
        )
    }

    if (showQuickAlarmSheet) {
        QuickAlarmSheet(
            nowMillis = uiState.nowMillis,
            defaultDurationSeconds = uiState.settings.defaultDurationSeconds,
            use24Hour = uiState.settings.use24HourClock,
            customRingtones = uiState.customRingtones,
            previewingSoundId = uiState.previewingSoundId,
            onPreviewNaturalSound = viewModel::togglePreviewSound,
            onPreviewCustomRingtone = viewModel::togglePreviewCustomRingtone,
            onStopPreview = viewModel::stopPreviewSound,
            onAddCustomMusic = { launchCustomMusicPicker() },
            onDismiss = { showQuickAlarmSheet = false },
            onCreateQuickAlarm = { mins, label, durSec, soundId ->
                ensureNotificationPermissionIfNeeded()
                viewModel.createQuickAlarm(
                    minutesFromNow = mins,
                    label = label,
                    durationSeconds = durSec,
                    soundId = soundId
                )
                showQuickAlarmSheet = false
            }
        )
    }

    if (showLocationPicker) {
        LocationPickerSheet(
            currentLocation = uiState.settings.location,
            searchResults = uiState.citySearchResults,
            isSearching = uiState.isSearchingCities,
            onSearchQueryChange = viewModel::searchCities,
            onUseCurrentLocation = { requestLocationDetection() },
            onSelectLocation = viewModel::selectLocation,
            onDismiss = { showLocationPicker = false }
        )
    }

    if (showTestModeSheet) {
        TestModeSheet(
            uiState = uiState,
            onRunDiagnostics = viewModel::runSystemDiagnostics,
            onSelectWeatherOverride = viewModel::setTestWeatherOverride,
            onRingNow10s = { viewModel.triggerTestAlarm(uiState.alarms.firstOrNull { it.isEnabled }) },
            onStartDelayedAlarmTest = { viewModel.startDelayedAlarmTest(delaySeconds = 5) },
            onCancelDelayedAlarmTest = viewModel::cancelDelayedAlarmTest,
            onTestMyZmanimSync = { viewModel.syncMyZmanim(announce = true) },
            onOpenNightlight = { viewModel.openNightlight() },
            onToggleSimulateUnplugged = viewModel::setTestUnpluggedOverride,
            onDismiss = { showTestModeSheet = false }
        )
    }

    if (showZmanDisplayPicker) {
        ZmanimDisplayPickerSheet(
            dailyZmanim = uiState.todayZmanim,
            pinnedKeys = uiState.settings.pinnedZmanKeys,
            showAutoNext = uiState.settings.showAutoNextZman,
            use24Hour = uiState.settings.use24HourClock,
            onToggleAutoNext = viewModel::setShowAutoNextZman,
            onToggleZmanKey = viewModel::togglePinnedZmanKey,
            onApplyPreset = viewModel::applyPinnedZmanPreset,
            onDismiss = { showZmanDisplayPicker = false }
        )
    }
}
