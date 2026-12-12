package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CockpitTab
import com.example.ui.StadiaBridgeViewModel
import com.example.ui.components.AdapterControlBar
import com.example.ui.components.AdapterSwitcherSheet
import com.example.ui.components.BurstSyncBanner
import com.example.ui.components.FeedbackBannerCard
import com.example.ui.components.NewerFirmwareWarningBanner
import com.example.ui.components.SoftApReconnectBanner
import com.example.ui.components.UsbLogDialog
import com.example.ui.screens.CockpitScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.KonfigurationScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanDim
import com.example.ui.theme.StadiaBridgeTheme
import com.example.ui.theme.StadiaCoral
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
    var showAdapterSwitcher by remember { mutableStateOf(false) }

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
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    actions = {
                        ModeSegmentedToggle(
                            isAdvancedMode = state.isAdvancedMode,
                            onSelectMode = viewModel::setAdvancedMode,
                            modifier = Modifier.padding(end = 10.dp),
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

                    if (state.currentTab == CockpitTab.HELP) {
                        HelpScreen(
                            state = state,
                            onShowFeedback = viewModel::showFeedback,
                            onDismissFeedback = viewModel::dismissFeedback,
                            onToggleNewerFirmwareWarning = { disabled ->
                                viewModel.setNewerFirmwareWarningDisabled(disabled, notifyUser = false)
                            },
                            onNavigateBack = { viewModel.selectTab(CockpitTab.COCKPIT) },
                            modifier = contentModifier,
                        )
                    } else {
                        Column(
                            modifier = contentModifier.fillMaxSize(),
                        ) {
                            // Unified Adapter Control Bar & Status Banners pinned identically above Cockpit and Settings
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AdapterControlBar(
                                    activeProfile = state.activeProfile,
                                    hasSyncedStatus = state.cachedStatus != null,
                                    isBusy = state.isBusy,
                                    onOpenSwitcher = { showAdapterSwitcher = true },
                                    onSyncNow = viewModel::syncStatus,
                                )
                                NewerFirmwareWarningBanner(
                                    connectedVersion = state.cachedStatus?.version,
                                    warningDisabled = state.newerFirmwareWarningDisabled,
                                    onDisableWarning = {
                                        viewModel.setNewerFirmwareWarningDisabled(disabled = true, notifyUser = true)
                                    },
                                )
                                SoftApReconnectBanner(status = state.softApReconnect)
                                BurstSyncBanner(phase = state.burstPhase)
                                FeedbackBannerCard(
                                    banner = state.feedback,
                                    onDismiss = viewModel::dismissFeedback,
                                )
                            }

                            val pullToRefreshState = rememberPullToRefreshState()
                            PullToRefreshBox(
                                isRefreshing = state.isSyncing,
                                onRefresh = viewModel::syncStatus,
                                state = pullToRefreshState,
                                indicator = {
                                    PullToRefreshDefaults.Indicator(
                                        state = pullToRefreshState,
                                        isRefreshing = state.isSyncing,
                                        containerColor = CarbonSurfaceHigh,
                                        color = StadiaCoral,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("pull_to_refresh_container"),
                            ) {
                                when (state.currentTab) {
                                    CockpitTab.COCKPIT -> CockpitScreen(
                                        state = state,
                                        onToggleMicMute = viewModel::toggleMicMute,
                                        onTestRumble = viewModel::testRumble,
                                        onScanBle = viewModel::triggerBleScanAndPair,
                                        onToggleLiveMonitor = viewModel::toggleLiveMonitor,
                                        onSelectLiveSlot = viewModel::selectLiveSlot,
                                        onOpenUsbLog = viewModel::openCachedUsbLog,
                                    )

                                    CockpitTab.KONFIGURATION -> KonfigurationScreen(
                                        state = state,
                                        onUpdateDraft = viewModel::updateDraft,
                                        onSaveLiveBatch = viewModel::saveLiveSettingsBatch,
                                        onSaveSimpleDeadzone = viewModel::saveSimpleDeadzone,
                                        onDiscardDraft = viewModel::discardDraftChanges,
                                        onApplyUsbModeAndReboot = viewModel::applyUsbModeAndReboot,
                                        onApplyPlayersAndReboot = viewModel::applyPlayersAndReboot,
                                        onScanBle = viewModel::triggerBleScanAndPair,
                                        onSaveStaWifi = viewModel::saveStaWifiAndOtaUrl,
                                        onTriggerStaOta = viewModel::triggerStaOta,
                                        onUploadOtaBinary = viewModel::uploadOtaFirmware,
                                        onSaveSoftApAndReboot = viewModel::saveSoftApAndReboot,
                                        onResetSoftAp = viewModel::resetSoftApToDefault,
                                        onReboot = viewModel::rebootAdapter,
                                        onOpenUsbLog = viewModel::loadUsbHandshakeLog,
                                        onShowFeedback = viewModel::showFeedback,
                                        onNavigateBack = { viewModel.selectTab(CockpitTab.COCKPIT) },
                                    )

                                    CockpitTab.HELP -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdapterSwitcher) {
        AdapterSwitcherSheet(
            profiles = state.profiles,
            activeProfileId = state.activeProfile?.id,
            isAdvancedMode = state.isAdvancedMode,
            onSelectProfile = viewModel::selectProfile,
            onSaveProfile = viewModel::saveProfile,
            onDuplicateProfile = viewModel::duplicateProfile,
            onDeleteProfile = viewModel::deleteProfile,
            onDismiss = { showAdapterSwitcher = false },
        )
    }

    state.usbLogModalText?.let { logText ->
        UsbLogDialog(
            logText = logText,
            onRefresh = viewModel::loadUsbHandshakeLog,
            onDismiss = viewModel::closeUsbLogModal,
        )
    }
}

@Composable
private fun ModeSegmentedToggle(
    isAdvancedMode: Boolean,
    onSelectMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggleCd = stringResource(R.string.cd_toggle_mode)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(CarbonSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(99.dp))
            .padding(3.dp)
            .semantics { contentDescription = toggleCd },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeSegmentChip(
            label = stringResource(R.string.mode_simple),
            selected = !isAdvancedMode,
            activeBg = SignalCyanDim,
            activeFg = SignalCyan,
            onClick = { onSelectMode(false) },
            modifier = Modifier.testTag("mode_simple_button"),
        )
        ModeSegmentChip(
            label = stringResource(R.string.mode_advanced),
            selected = isAdvancedMode,
            activeBg = StadiaCoral.copy(alpha = 0.24f),
            activeFg = StadiaCoral,
            onClick = { onSelectMode(true) },
            modifier = Modifier.testTag("mode_advanced_button"),
        )
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) activeBg else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) activeFg else TextSecondary,
            maxLines = 1,
        )
    }
}
