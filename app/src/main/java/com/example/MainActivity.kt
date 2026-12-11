package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CockpitTab
import com.example.ui.StadiaBridgeViewModel
import com.example.ui.components.StatusPill
import com.example.ui.components.UsbLogDialog
import com.example.ui.screens.CockpitScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.KonfigurationScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanDim
import com.example.ui.theme.StadiaBridgeTheme
import com.example.ui.theme.StadiaCoral
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(CarbonSurface.toArgb()),
        )
        setContent {
            StadiaBridgeTheme {
                StadiaBridgeApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: CockpitTab,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navDestinations = listOf(
    NavDestination(
        tab = CockpitTab.COCKPIT,
        labelRes = R.string.tab_cockpit,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_cockpit",
    ),
    NavDestination(
        tab = CockpitTab.KONFIGURATION,
        labelRes = R.string.tab_config,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_konfiguration",
    ),
    NavDestination(
        tab = CockpitTab.PROFILE,
        labelRes = R.string.tab_profiles,
        selectedIcon = Icons.Filled.Router,
        unselectedIcon = Icons.Outlined.Router,
        testTag = "nav_profile",
    ),
    NavDestination(
        tab = CockpitTab.HELP,
        labelRes = R.string.tab_help,
        selectedIcon = Icons.AutoMirrored.Filled.Help,
        unselectedIcon = Icons.AutoMirrored.Outlined.HelpOutline,
        testTag = "nav_help",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StadiaBridgeApp(
    viewModel: StadiaBridgeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.stopLiveMonitorIfRunning()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        val badgeText = stringResource(
                            when {
                                state.liveMonitorActive -> R.string.badge_live_25hz
                                state.dualStaSupported -> R.string.badge_dual_sta
                                else -> R.string.badge_burst_sync
                            }
                        )
                        StatusPill(
                            text = badgeText,
                            containerColor = if (state.liveMonitorActive || state.dualStaSupported) {
                                StatusEmeraldBg
                            } else {
                                SignalCyanDim
                            },
                            contentColor = if (state.liveMonitorActive || state.dualStaSupported) {
                                StatusEmerald
                            } else {
                                SignalCyan
                            },
                            leadingDot = true,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianBg,
                        titleContentColor = TextPrimary,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CarbonSurface,
                        tonalElevation = 0.dp,
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StadiaCoral,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = StadiaCoral.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CarbonSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StadiaCoral,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = StadiaCoral.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier.widthIn(max = 840.dp)
                    when (state.currentTab) {
                        CockpitTab.COCKPIT -> CockpitScreen(
                            state = state,
                            onSelectProfile = viewModel::selectProfile,
                            onUpdateTargetWifi = viewModel::updateTargetWifiCredentials,
                            onSyncNow = viewModel::syncStatus,
                            onToggleMicMute = viewModel::toggleMicMute,
                            onTestRumble = viewModel::testRumble,
                            onScanBle = viewModel::triggerBleScanAndPair,
                            onToggleLiveMonitor = viewModel::toggleLiveMonitor,
                            onSelectLiveSlot = viewModel::selectLiveSlot,
                            onOpenUsbLog = viewModel::openCachedUsbLog,
                            onDismissFeedback = viewModel::dismissFeedback,
                            modifier = contentModifier,
                        )

                        CockpitTab.KONFIGURATION -> KonfigurationScreen(
                            state = state,
                            onUpdateDraft = viewModel::updateDraft,
                            onSaveLiveBatch = viewModel::saveLiveSettingsBatch,
                            onDiscardDraft = viewModel::discardDraftChanges,
                            onApplyUsbModeAndReboot = viewModel::applyUsbModeAndReboot,
                            onApplyPlayersAndReboot = viewModel::applyPlayersAndReboot,
                            onScanBle = viewModel::triggerBleScanAndPair,
                            onCheckGithubRelease = viewModel::checkLatestGithubRelease,
                            onDownloadGithubFirmware = viewModel::downloadLatestGithubFirmware,
                            onFlashGithubFirmware = viewModel::flashCachedGithubFirmware,
                            onSaveStaWifi = viewModel::saveStaWifiAndOtaUrl,
                            onTriggerStaOta = viewModel::triggerStaOta,
                            onUploadOtaBinary = viewModel::uploadOtaFirmware,
                            onSaveSoftApAndReboot = viewModel::saveSoftApAndReboot,
                            onResetSoftAp = viewModel::resetSoftApToDefault,
                            onReboot = viewModel::rebootAdapter,
                            onOpenUsbLog = viewModel::loadUsbHandshakeLog,
                            onDismissFeedback = viewModel::dismissFeedback,
                            onNavigateBack = { viewModel.selectTab(CockpitTab.COCKPIT) },
                            modifier = contentModifier,
                        )

                        CockpitTab.PROFILE -> ProfileScreen(
                            state = state,
                            onSelectProfile = viewModel::selectProfile,
                            onSaveProfile = viewModel::saveProfile,
                            onDuplicateProfile = viewModel::duplicateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onDismissFeedback = viewModel::dismissFeedback,
                            onNavigateBack = { viewModel.selectTab(CockpitTab.COCKPIT) },
                            modifier = contentModifier,
                        )

                        CockpitTab.HELP -> HelpScreen(
                            state = state,
                            onShowFeedback = viewModel::showFeedback,
                            onDismissFeedback = viewModel::dismissFeedback,
                            onNavigateBack = { viewModel.selectTab(CockpitTab.COCKPIT) },
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    state.usbLogModalText?.let { logText ->
        UsbLogDialog(
            logText = logText,
            onRefresh = viewModel::loadUsbHandshakeLog,
            onDismiss = viewModel::closeUsbLogModal,
        )
    }
}
