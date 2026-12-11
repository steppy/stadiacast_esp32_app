package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ControllerInputSnapshot
import com.example.data.model.StadiacastCatalog
import com.example.ui.StadiaBridgeUiState
import com.example.ui.components.BurstSyncBanner
import com.example.ui.components.CockpitCard
import com.example.ui.components.FeedbackBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TargetWifiCredentialsDialog
import com.example.ui.components.TelemetryStatTile
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceHigh
import com.example.ui.theme.ExperimentalViolet
import com.example.ui.theme.ExperimentalVioletBg
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanDim
import com.example.ui.theme.StadiaCoral
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CockpitScreen(
    state: StadiaBridgeUiState,
    onSelectProfile: (Long) -> Unit,
    onUpdateTargetWifi: (ssid: String, pass: String, bssid: String, lanUrl: String) -> Unit,
    onSyncNow: () -> Unit,
    onToggleMicMute: () -> Unit,
    onTestRumble: (Int) -> Unit,
    onScanBle: () -> Unit,
    onToggleLiveMonitor: () -> Unit,
    onSelectLiveSlot: (Int) -> Unit,
    onOpenUsbLog: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = state.activeProfile
    val status = state.cachedStatus
    var showTargetWifiDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BurstSyncBanner(phase = state.burstPhase)
        FeedbackBannerCard(banner = state.feedback, onDismiss = onDismissFeedback)

        // Quick Multi-Adapter Household Switcher
        if (state.profiles.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.cockpit_switch_adapter_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.profiles.forEach { item ->
                        FilterChip(
                            selected = item.id == profile?.id,
                            onClick = { if (item.id != profile?.id) onSelectProfile(item.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = item.name,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(item.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanDim,
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.testTag("quick_switch_profile_${item.id}"),
                        )
                    }
                }
            }
        }

        // Hero Banner & Primary Burst-Sync Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(CarbonSurface)
                .border(1.dp, HairlineBorder, MaterialTheme.shapes.large),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_cockpit_hero_1796404635150),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.62f),
                                ObsidianBg.copy(alpha = 0.90f),
                                CarbonSurface.copy(alpha = 0.97f),
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = when {
                            state.dualStaSupported -> stringResource(R.string.cockpit_dual_sta_pill)
                            state.wifiBootstrapSupported -> stringResource(R.string.cockpit_burst_pill)
                            else -> stringResource(R.string.cockpit_legacy_pill)
                        },
                        containerColor = if (state.dualStaSupported) StatusEmeraldBg else SignalCyanDim,
                        contentColor = if (state.dualStaSupported) StatusEmerald else SignalCyan,
                        leadingDot = true,
                    )
                    if (status?.version?.isNotBlank() == true) {
                        StatusPill(
                            text = "v${status.version}-exp",
                            containerColor = ExperimentalVioletBg,
                            contentColor = ExperimentalViolet,
                        )
                    }
                }

                Text(
                    text = profile?.name ?: "StadiaCast ESP32 Adapter",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )

                val targetLine = stringResource(
                    R.string.cockpit_target_wifi_fmt,
                    profile?.apSsid ?: "STADIA_ESP32",
                    profile?.baseUrl ?: "http://192.168.4.1",
                ) + if (!profile?.lanUrl.isNullOrBlank()) {
                    stringResource(R.string.cockpit_target_lan_suffix, profile!!.lanUrl)
                } else {
                    ""
                }

                Text(
                    text = targetLine,
                    style = MonoDataStyle,
                    color = TextSecondary,
                )

                val syncMeta = profile?.lastSyncEpochMs?.let { epoch ->
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epoch))
                    val durStr = profile.lastSyncDurationMs?.let {
                        String.format(Locale.getDefault(), "%.1f s", it / 1000.0)
                    } ?: "--"
                    val routeStr = stringResource(
                        if (profile.lastSyncViaLan) R.string.cockpit_route_lan else R.string.cockpit_route_burst
                    )
                    stringResource(R.string.cockpit_last_sync_fmt, timeStr, durStr, routeStr)
                } ?: stringResource(R.string.cockpit_no_sync_yet)

                Text(
                    text = syncMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !state.isBusy && profile != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sync_now_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = StadiaCoral),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.cockpit_btn_sync_now),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.cockpit_btn_sync_now),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = { showTargetWifiDialog = true },
                        enabled = !state.isBusy && profile != null,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_target_wifi_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiFind,
                            contentDescription = stringResource(R.string.cockpit_btn_edit_connection),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.cockpit_btn_edit_connection))
                    }
                }

                Text(
                    text = stringResource(R.string.cockpit_sync_help_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }

        // Controller Status & Telemetry Grid
        CockpitCard {
            val maxPlayers = status?.maxPlayers?.coerceIn(1, 4) ?: 1
            val connText = when {
                status == null -> stringResource(R.string.telemetry_waiting_first_sync)
                maxPlayers > 1 -> stringResource(R.string.telemetry_connected_multi_fmt, status.connectedCount, maxPlayers)
                status.ready -> stringResource(R.string.telemetry_connected_single)
                else -> stringResource(R.string.telemetry_waiting_controller)
            }
            val connOk = status != null && ((maxPlayers > 1 && status.connectedCount > 0) || (maxPlayers == 1 && status.ready))

            SectionHeader(
                title = stringResource(R.string.telemetry_title),
                subtitle = if (status != null) {
                    stringResource(R.string.telemetry_slot_fmt, status.slot.ifBlank { "ota_0" })
                } else {
                    stringResource(R.string.telemetry_offline_preview)
                },
            )

            StatusPill(
                text = connText,
                containerColor = if (connOk) StatusEmeraldBg else StatusAmberBg,
                contentColor = if (connOk) StatusEmerald else StatusAmber,
                leadingDot = true,
            )

            if (status == null) {
                Text(
                    text = stringResource(R.string.telemetry_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            } else {
                val usbModeName = StadiacastCatalog.usbModeShortRes(status.usbMode)
                    ?.let { stringResource(it) }
                    ?: "#${status.usbMode}"

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryStatTile(
                            label = stringResource(R.string.stat_battery),
                            value = if (status.batteryPct >= 0) "${status.batteryPct}%" else stringResource(R.string.stat_waiting),
                            icon = Icons.Default.BatteryChargingFull,
                            accentColor = if (status.batteryPct >= 25) StatusEmerald else TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryStatTile(
                            label = stringResource(R.string.stat_usb_mode),
                            value = usbModeName + if (maxPlayers > 1) " (${maxPlayers}P)" else "",
                            icon = Icons.Default.Usb,
                            accentColor = SignalCyan,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryStatTile(
                            label = stringResource(R.string.stat_headset),
                            value = when {
                                maxPlayers > 1 -> stringResource(R.string.stat_disabled_coop)
                                status.ready -> stringResource(
                                    if (status.headset) R.string.stat_headset_plugged else R.string.stat_headset_builtin
                                )
                                else -> "--"
                            },
                            icon = Icons.Default.Headset,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryStatTile(
                            label = stringResource(R.string.stat_mic),
                            value = when {
                                maxPlayers > 1 -> stringResource(R.string.stat_disabled_coop)
                                status.micMuted -> stringResource(R.string.stat_mic_muted)
                                else -> stringResource(R.string.stat_mic_live)
                            },
                            icon = if (status.micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            accentColor = if (status.micMuted) StatusAmber else StatusEmerald,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (maxPlayers > 1 && status.players.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        status.players.forEachIndexed { idx, player ->
                            val label = if (player.ready) {
                                val batt = if (player.batt >= 0) "${player.batt}%" else stringResource(R.string.player_slot_connected)
                                "P${idx + 1}: $batt"
                            } else {
                                "P${idx + 1}: ${stringResource(R.string.player_slot_waiting)}"
                            }
                            StatusPill(
                                text = label,
                                containerColor = if (player.ready) StatusEmeraldBg else StatusAmberBg,
                                contentColor = if (player.ready) StatusEmerald else StatusAmber,
                            )
                        }
                    }
                }

                if (status.otaMsg.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.ota_last_msg_fmt, status.otaMsg),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusEmerald,
                    )
                }
            }
        }

        // Quick Actions Card
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.quick_actions_title),
                subtitle = stringResource(R.string.quick_actions_sub),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val micMuted = status?.micMuted ?: state.draft.micMuted
                OutlinedButton(
                    onClick = onToggleMicMute,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_mic_mute_button"),
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = stringResource(R.string.stat_mic),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (micMuted) R.string.quick_btn_mic_unmute else R.string.quick_btn_mic_mute))
                }

                OutlinedButton(
                    onClick = { onTestRumble(state.liveSlot) },
                    enabled = !state.isBusy || state.liveMonitorActive,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_rumble_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Vibration,
                        contentDescription = stringResource(R.string.quick_btn_rumble),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.quick_btn_rumble))
                }

                OutlinedButton(
                    onClick = onScanBle,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("quick_ble_scan_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.BluetoothSearching,
                        contentDescription = stringResource(R.string.quick_btn_ble_scan),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.quick_btn_ble_scan))
                }

                OutlinedButton(
                    onClick = onOpenUsbLog,
                    enabled = !state.isBusy || state.liveMonitorActive,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_usb_log_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = stringResource(R.string.quick_btn_usb_log),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.quick_btn_usb_log))
                }
            }
        }

        // Live Controller Visualizer Card
        CockpitCard(
            borderColor = if (state.liveMonitorActive) SignalCyan.copy(alpha = 0.6f) else HairlineBorder,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.live_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.live_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onToggleLiveMonitor,
                    enabled = !state.isBusy || state.liveMonitorActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.liveMonitorActive) StadiaCoral else CarbonSurfaceHigh,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_live_monitor_button"),
                ) {
                    Icon(
                        imageVector = if (state.liveMonitorActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.live_title),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (state.liveMonitorActive) R.string.live_btn_stop else R.string.live_btn_start))
                }
            }

            if ((status?.maxPlayers ?: 1) > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.live_slot_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    (0 until (status?.maxPlayers ?: 1).coerceIn(1, 4)).forEach { slot ->
                        FilterChip(
                            selected = state.liveSlot == slot,
                            onClick = { onSelectLiveSlot(slot) },
                            label = { Text("P${slot + 1}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanDim,
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.testTag("live_slot_${slot}_chip"),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = state.liveMonitorActive) {
                LiveControllerVisualizer(input = state.liveInput)
            }
        }

        // BLE & Memory Diagnostics Card
        if (status != null) {
            CockpitCard {
                SectionHeader(
                    title = stringResource(R.string.sys_memory_title),
                    badge = stringResource(R.string.sys_uptime_fmt, status.uptimeS),
                )
                if (status.bleStatus.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.BluetoothSearching,
                            contentDescription = "BLE",
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.sys_ble_fmt, status.bleStatus),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                MemoryProgressRow(
                    label = stringResource(R.string.sys_dram_fmt, status.dramUsedPercent, status.freeDram / 1024),
                    fraction = status.dramUsedPercent / 100f,
                    accent = StadiaCoral,
                )
                if (status.totalPsram > 0) {
                    val psramPct = String.format(Locale.getDefault(), "%.1f", status.psramUsedPercent)
                    val freeMb = String.format(Locale.getDefault(), "%.1f", status.freePsram / 1048576.0)
                    MemoryProgressRow(
                        label = stringResource(R.string.sys_psram_fmt, psramPct, freeMb),
                        fraction = (status.psramUsedPercent / 100f).coerceIn(0f, 1f),
                        accent = SignalCyan,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = "SoftAP",
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.sys_wifi_summary_fmt, status.apSsid) +
                            if (status.staSsid.isNotBlank()) {
                                stringResource(R.string.sys_wifi_home_suffix, status.staSsid)
                            } else {
                                ""
                            },
                        style = MonoDataStyle,
                        color = TextSecondary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showTargetWifiDialog && profile != null) {
        TargetWifiCredentialsDialog(
            profile = profile,
            onSave = { ssid, pass, bssid, lanUrl ->
                showTargetWifiDialog = false
                onUpdateTargetWifi(ssid, pass, bssid, lanUrl)
            },
            onDismiss = { showTargetWifiDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveControllerVisualizer(input: ControllerInputSnapshot) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TriggerBarCard(
                label = stringResource(R.string.live_l2_trigger),
                value = input.lt,
                modifier = Modifier.weight(1f),
            )
            TriggerBarCard(
                label = stringResource(R.string.live_r2_trigger),
                value = input.rt,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalogStickCard(
                label = stringResource(R.string.live_left_stick),
                x = input.lx,
                y = input.ly,
                modifier = Modifier.weight(1f),
            )
            AnalogStickCard(
                label = stringResource(R.string.live_right_stick),
                x = input.rx,
                y = input.ry,
                modifier = Modifier.weight(1f),
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            StadiacastCatalog.buttons.forEach { btn ->
                val active = input.isPressed(btn.bit)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) StadiaCoral else ObsidianBg)
                        .border(
                            1.dp,
                            if (active) StadiaCoral else HairlineBorder,
                            RoundedCornerShape(7.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(btn.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color.White else TextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun TriggerBarCard(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0, 255)
    val pct = (clamped * 100f / 255f).roundToInt()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = "$clamped / 255 ($pct%)",
            style = MonoDataStyle,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(
            progress = { clamped / 255f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = StadiaCoral,
            trackColor = CarbonSurfaceHigh,
        )
    }
}

@Composable
private fun AnalogStickCard(
    label: String,
    x: Int,
    y: Int,
    modifier: Modifier = Modifier,
) {
    val xPct = (x * 100f / 32767f).roundToInt()
    val yPct = (y * 100f / 32767f).roundToInt()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 2f
            drawCircle(
                color = HairlineBorder,
                radius = radius,
                center = center,
                style = Stroke(width = 2f),
            )
            drawLine(
                color = HairlineBorder.copy(alpha = 0.6f),
                start = Offset(center.x, 0f),
                end = Offset(center.x, size.height),
                strokeWidth = 1f,
            )
            drawLine(
                color = HairlineBorder.copy(alpha = 0.6f),
                start = Offset(0f, center.y),
                end = Offset(size.width, center.y),
                strokeWidth = 1f,
            )
            val normX = (x / 32768f).coerceIn(-1f, 1f)
            val normY = (y / 32768f).coerceIn(-1f, 1f)
            val dotPos = Offset(
                x = center.x + normX * (radius * 0.84f),
                y = center.y - normY * (radius * 0.84f),
            )
            drawCircle(
                color = StadiaCoral,
                radius = 7f,
                center = dotPos,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = "X: $xPct%", style = MonoDataStyle, color = TextPrimary)
            Text(text = "Y: $yPct%", style = MonoDataStyle, color = TextPrimary)
        }
    }
}

@Composable
private fun MemoryProgressRow(
    label: String,
    fraction: Float,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Memory,
                contentDescription = label,
                tint = TextMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(text = label, style = MonoDataStyle, color = TextSecondary)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = ObsidianBg,
        )
    }
}
