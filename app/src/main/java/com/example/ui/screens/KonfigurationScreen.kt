package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LocalizedOption
import com.example.data.model.SettingsDraft
import com.example.data.model.StadiacastCatalog
import com.example.data.model.StadiacastLinks
import com.example.data.model.StadiacastVersionInfo
import com.example.ui.FeedbackTone
import com.example.ui.StadiaBridgeUiState
import com.example.ui.components.CockpitCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceHigh
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanDim
import com.example.ui.theme.StadiaCoral
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class PendingConfirmAction {
    RESET_SOFTAP,
    START_STA_OTA,
    REBOOT_NORMAL,
    REBOOT_BOOTLOADER,
}

private data class PendingOtaFile(
    val uri: Uri,
    val displayName: String,
    val displayPath: String,
    val sizeBytes: Long?,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KonfigurationScreen(
    state: StadiaBridgeUiState,
    onUpdateDraft: ((SettingsDraft) -> SettingsDraft) -> Unit,
    onSaveLiveBatch: () -> Unit,
    onSaveSimpleDeadzone: () -> Unit,
    onDiscardDraft: () -> Unit,
    onApplyUsbModeAndReboot: () -> Unit,
    onApplyPlayersAndReboot: () -> Unit,
    onScanBle: () -> Unit,
    onSaveStaWifi: () -> Unit,
    onTriggerStaOta: () -> Unit,
    onUploadOtaBinary: (Uri) -> Unit,
    onSaveSoftApAndReboot: () -> Unit,
    onResetSoftAp: () -> Unit,
    onReboot: (Boolean) -> Unit,
    onOpenUsbLog: () -> Unit,
    onShowFeedback: (String, FeedbackTone) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val noBrowserMsg = stringResource(R.string.msg_no_browser)
    var confirmAction by remember { mutableStateOf<PendingConfirmAction?>(null) }
    var pendingOtaFile by remember { mutableStateOf<PendingOtaFile?>(null) }
    var showStaPass by remember { mutableStateOf(false) }
    var showApPass by remember { mutableStateOf(false) }
    var customLedExpanded by remember(state.draft.ledType, state.draft.ledGpio) {
        val matchesPreset = StadiacastCatalog.ledPresets.any {
            it.type == state.draft.ledType && it.gpio == state.draft.ledGpio
        }
        mutableStateOf(!matchesPreset)
    }

    val otaFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                pendingOtaFile = resolveSelectedOtaFile(context, uri)
            }
        },
    )

    val pendingPatch = state.draft.buildLiveSettingsPatch(state.cachedStatus)
    val hasPendingBatch = state.cachedStatus != null && pendingPatch.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Sticky/top Batch Send Card for Live Parameters (Advanced Mode only)
        AnimatedVisibility(visible = state.isAdvancedMode && (hasPendingBatch || state.cachedStatus == null)) {
            CockpitCard(
                containerColor = if (hasPendingBatch) StatusAmberBg else CarbonSurfaceHigh,
                borderColor = if (hasPendingBatch) StatusAmber.copy(alpha = 0.6f) else HairlineBorder,
            ) {
                Text(
                    text = if (hasPendingBatch) {
                        stringResource(R.string.batch_pending_title_fmt, pendingPatch.size)
                    } else {
                        stringResource(R.string.batch_direct_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (hasPendingBatch) StatusAmber else TextPrimary,
                )
                Text(
                    text = if (hasPendingBatch) {
                        stringResource(R.string.batch_pending_desc)
                    } else {
                        stringResource(
                            R.string.batch_direct_desc,
                            state.activeProfile?.baseUrl ?: "http://192.168.4.1",
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onSaveLiveBatch,
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = StadiaCoral),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_live_batch_button"),
                    ) {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = stringResource(R.string.batch_send_btn),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.batch_send_btn))
                    }
                    if (hasPendingBatch) {
                        TextButton(
                            onClick = onDiscardDraft,
                            enabled = !state.isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("discard_draft_button"),
                        ) {
                            Text(stringResource(R.string.action_discard))
                        }
                    }
                }
            }
        }

        // 1. Basic / Gamepad & Audio Card (Simple shows USB Mode, Players + Audio Hint, Deadzone)
        CockpitCard {
            SectionHeader(
                title = stringResource(
                    if (state.isAdvancedMode) R.string.cfg_gamepad_title else R.string.cfg_simple_title
                ),
                subtitle = stringResource(
                    if (state.isAdvancedMode) R.string.cfg_gamepad_sub else R.string.cfg_simple_sub
                ),
            )

            val usbModeLabels = StadiacastCatalog.usbModes.map { it.value to resolveOptionLabel(it) }
            val selectedUsbLabel = usbModeLabels.firstOrNull { it.first == state.draft.usbMode }?.second
                ?: "#${state.draft.usbMode}"

            DropdownSelectorField(
                label = stringResource(R.string.cfg_usb_mode_label),
                selectedText = selectedUsbLabel,
                options = usbModeLabels,
                onSelect = { mode -> onUpdateDraft { it.copy(usbMode = mode) } },
                testTag = "usb_mode_dropdown",
            )
            Button(
                onClick = onApplyUsbModeAndReboot,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_usb_mode_button"),
            ) {
                Text(stringResource(R.string.cfg_usb_mode_apply))
            }

            val playerLabels = StadiacastCatalog.playerCounts.map { it.value to resolveOptionLabel(it) }
            val selectedPlayerLabel = playerLabels.firstOrNull { it.first == state.draft.maxPlayers }?.second
                ?: "${state.draft.maxPlayers}P"

            DropdownSelectorField(
                label = stringResource(R.string.cfg_players_label),
                selectedText = selectedPlayerLabel,
                options = playerLabels,
                onSelect = { players -> onUpdateDraft { it.copy(maxPlayers = players) } },
                testTag = "players_dropdown",
            )

            // Explicit hint that only 1-Player mode supports the integrated 3.5 mm audio jack
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (state.draft.maxPlayers > 1) StatusAmberBg else SignalCyanDim)
                    .border(
                        width = 1.dp,
                        color = if (state.draft.maxPlayers > 1) {
                            StatusAmber.copy(alpha = 0.45f)
                        } else {
                            SignalCyan.copy(alpha = 0.35f)
                        },
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Headset,
                    contentDescription = stringResource(R.string.stat_headset),
                    tint = if (state.draft.maxPlayers > 1) StatusAmber else SignalCyan,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.cfg_players_audio_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                )
            }

            OutlinedButton(
                onClick = onApplyPlayersAndReboot,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_players_button"),
            ) {
                Text(stringResource(R.string.cfg_players_apply))
            }

            if (state.isAdvancedMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.cfg_mic_mute_title), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text(stringResource(R.string.cfg_mic_mute_sub), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = state.draft.micMuted,
                        onCheckedChange = { checked -> onUpdateDraft { it.copy(micMuted = checked) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = StadiaCoral),
                        modifier = Modifier.testTag("mic_mute_switch"),
                    )
                }

                Text(stringResource(R.string.cfg_mic_gain_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StadiacastCatalog.micGains.forEach { gain ->
                        FilterChip(
                            selected = state.draft.micGainQ8 == gain.value,
                            onClick = { onUpdateDraft { it.copy(micGainQ8 = gain.value) } },
                            label = { Text(resolveOptionLabel(gain)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanDim,
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.testTag("mic_gain_${gain.value}_chip"),
                        )
                    }
                }
            }

            Text(stringResource(R.string.cfg_deadzone_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StadiacastCatalog.stickDeadzones.forEach { dz ->
                    FilterChip(
                        selected = state.draft.stickDz == dz.value,
                        onClick = { onUpdateDraft { it.copy(stickDz = dz.value) } },
                        label = { Text(resolveOptionLabel(dz)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyanDim,
                            selectedLabelColor = SignalCyan,
                        ),
                        modifier = Modifier.testTag("deadzone_${dz.value}_chip"),
                    )
                }
            }

            if (!state.isAdvancedMode) {
                Button(
                    onClick = onSaveSimpleDeadzone,
                    enabled = !state.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = StadiaCoral),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_simple_deadzone_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = stringResource(R.string.cfg_deadzone_save_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.cfg_deadzone_save_btn))
                }
            } else {
                Text(stringResource(R.string.cfg_tx_power_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StadiacastCatalog.wifiTxPowers.forEach { tx ->
                        FilterChip(
                            selected = state.draft.wifiTxQdbm == tx.value,
                            onClick = { onUpdateDraft { it.copy(wifiTxQdbm = tx.value) } },
                            label = { Text(resolveOptionLabel(tx)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanDim,
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.testTag("wifi_tx_${tx.value}_chip"),
                        )
                    }
                }

                val currentPreset = StadiacastCatalog.ledPresets.firstOrNull {
                    it.type == state.draft.ledType && it.gpio == state.draft.ledGpio
                }
                val ledOptions = StadiacastCatalog.ledPresets.mapIndexed { index, preset ->
                    index to stringResource(preset.labelRes)
                } + (-1 to stringResource(R.string.cfg_led_custom_item))

                DropdownSelectorField(
                    label = stringResource(R.string.cfg_led_preset_label),
                    selectedText = if (!customLedExpanded && currentPreset != null) {
                        stringResource(currentPreset.labelRes)
                    } else {
                        stringResource(R.string.cfg_led_custom_selected_fmt, state.draft.ledType, state.draft.ledGpio)
                    },
                    options = ledOptions,
                    onSelect = { idx ->
                        if (idx == -1) {
                            customLedExpanded = true
                        } else {
                            customLedExpanded = false
                            val preset = StadiacastCatalog.ledPresets[idx]
                            onUpdateDraft { it.copy(ledType = preset.type, ledGpio = preset.gpio) }
                        }
                    },
                    testTag = "led_preset_dropdown",
                )

                AnimatedVisibility(visible = customLedExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val ledTypeLabels = StadiacastCatalog.ledTypes.map { it.value to resolveOptionLabel(it) }
                        val selectedTypeLabel = ledTypeLabels.firstOrNull { it.first == state.draft.ledType }?.second
                            ?: "#${state.draft.ledType}"
                        DropdownSelectorField(
                            label = stringResource(R.string.cfg_led_type_label),
                            selectedText = selectedTypeLabel,
                            options = ledTypeLabels,
                            onSelect = { type -> onUpdateDraft { it.copy(ledType = type) } },
                            testTag = "led_type_dropdown",
                        )
                        OutlinedTextField(
                            value = state.draft.ledGpio.toString(),
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.take(2).toIntOrNull()
                                if (parsed != null) {
                                    onUpdateDraft { it.copy(ledGpio = parsed) }
                                } else if (raw.isEmpty()) {
                                    onUpdateDraft { it.copy(ledGpio = 0) }
                                }
                            },
                            label = { Text(stringResource(R.string.cfg_led_gpio_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("led_gpio_input"),
                        )
                    }
                }
            }
        }

        if (state.isAdvancedMode) {
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.cfg_ble_title),
                subtitle = stringResource(R.string.cfg_ble_sub),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cfg_ble_auto_label), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Text(
                        text = state.cachedStatus?.bleStatus?.ifBlank { "OK" }
                            ?: stringResource(R.string.cfg_ble_status_unknown),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Switch(
                    checked = state.draft.bleAuto,
                    onCheckedChange = { checked -> onUpdateDraft { it.copy(bleAuto = checked) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = StatusEmerald),
                    modifier = Modifier.testTag("ble_auto_switch"),
                )
            }
            OutlinedButton(
                onClick = onScanBle,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ble_scan_pair_button"),
            ) {
                Text(stringResource(R.string.cfg_ble_scan_btn))
            }
        }

        // 3. Home Wi-Fi, Project Website Firmware Link & Local Binary Upload
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.cfg_ota_title),
                subtitle = stringResource(R.string.cfg_ota_sub),
            )

            // Firmware Project Website Link Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.cfg_fw_website_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    val installedVer = state.cachedStatus?.version?.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "--"
                    Text(
                        text = stringResource(R.string.cfg_fw_website_installed_fmt, installedVer),
                        style = MonoDataStyle,
                        color = SignalCyan,
                    )
                    Text(
                        text = stringResource(
                            R.string.cfg_fw_website_known_fmt,
                            StadiacastVersionInfo.KNOWN_FIRMWARE_VERSION,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = stringResource(R.string.cfg_fw_website_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    OutlinedButton(
                        onClick = {
                            val opened = runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(StadiacastLinks.PROJECT_PAGE_URL),
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }.isSuccess
                            if (!opened) {
                                onShowFeedback(noBrowserMsg, FeedbackTone.ERROR)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_firmware_website_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cfg_fw_website_btn),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.cfg_fw_website_btn))
                    }
                }
            }

            // Local Binary OTA Upload (kept right below the firmware website download link)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.cfg_local_ota_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.cfg_local_ota_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (state.otaProgress != null) {
                        val pct = (state.otaProgress * 100).toInt()
                        LinearProgressIndicator(
                            progress = { state.otaProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = StadiaCoral,
                            trackColor = CarbonSurfaceHigh,
                        )
                        Text(
                            text = stringResource(R.string.cfg_local_ota_progress_fmt, pct),
                            style = MonoDataStyle,
                            color = SignalCyan,
                        )
                    }
                    OutlinedButton(
                        onClick = { otaFileLauncher.launch(arrayOf("*/*")) },
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_ota_bin_button"),
                    ) {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = stringResource(R.string.cfg_local_ota_pick_btn),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.cfg_local_ota_pick_btn))
                    }
                }
            }

            OutlinedTextField(
                value = state.draft.staSsid,
                onValueChange = { valStr -> onUpdateDraft { it.copy(staSsid = valStr.take(32)) } },
                label = { Text(stringResource(R.string.cfg_sta_ssid_label)) },
                placeholder = { Text(stringResource(R.string.cfg_sta_ssid_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sta_ssid_input"),
            )
            OutlinedTextField(
                value = state.draft.staPass,
                onValueChange = { valStr -> onUpdateDraft { it.copy(staPass = valStr.take(63)) } },
                label = { Text(stringResource(R.string.cfg_sta_pass_label)) },
                singleLine = true,
                visualTransformation = if (showStaPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showStaPass = !showStaPass }) {
                        Icon(
                            imageVector = if (showStaPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(R.string.cd_show_password),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sta_pass_input"),
            )
            OutlinedTextField(
                value = state.draft.otaUrl,
                onValueChange = { valStr -> onUpdateDraft { it.copy(otaUrl = valStr.take(190)) } },
                label = { Text(stringResource(R.string.cfg_ota_url_label)) },
                textStyle = MonoDataStyle,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ota_url_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSaveStaWifi,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_sta_wifi_button"),
                ) {
                    Text(stringResource(R.string.cfg_sta_save_btn))
                }
                Button(
                    onClick = { confirmAction = PendingConfirmAction.START_STA_OTA },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("trigger_sta_ota_button"),
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = stringResource(R.string.cfg_sta_ota_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.cfg_sta_ota_btn))
                }
            }
        }

        // 4. ESP32 Adapter SoftAP Credentials & System Actions
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.cfg_ap_title),
                subtitle = stringResource(R.string.cfg_ap_sub),
            )
            OutlinedTextField(
                value = state.draft.apSsid,
                onValueChange = { valStr -> onUpdateDraft { it.copy(apSsid = valStr.take(32)) } },
                label = { Text(stringResource(R.string.cfg_ap_ssid_label)) },
                textStyle = MonoDataStyle,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ap_ssid_input"),
            )
            OutlinedTextField(
                value = state.draft.apPass,
                onValueChange = { valStr -> onUpdateDraft { it.copy(apPass = valStr.take(63)) } },
                label = { Text(stringResource(R.string.cfg_ap_pass_label)) },
                singleLine = true,
                visualTransformation = if (showApPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApPass = !showApPass }) {
                        Icon(
                            imageVector = if (showApPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(R.string.cd_show_password),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ap_pass_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSaveSoftApAndReboot,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_softap_button"),
                ) {
                    Text(stringResource(R.string.cfg_ap_save_btn))
                }
                OutlinedButton(
                    onClick = { confirmAction = PendingConfirmAction.RESET_SOFTAP },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_softap_button"),
                ) {
                    Icon(
                        Icons.Default.SettingsBackupRestore,
                        contentDescription = stringResource(R.string.cfg_ap_reset_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.cfg_ap_reset_btn))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { confirmAction = PendingConfirmAction.REBOOT_NORMAL },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reboot_dongle_button"),
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = stringResource(R.string.cfg_sys_reboot_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.cfg_sys_reboot_btn))
                }
                Button(
                    onClick = { confirmAction = PendingConfirmAction.REBOOT_BOOTLOADER },
                    enabled = !state.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("usb_bootloader_button"),
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = stringResource(R.string.cfg_sys_bootloader_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.cfg_sys_bootloader_btn))
                }
            }

            TextButton(
                onClick = onOpenUsbLog,
                enabled = !state.isBusy,
                modifier = Modifier.testTag("config_usb_log_button"),
            ) {
                Text(stringResource(R.string.cfg_sys_usb_log_btn))
            }
        }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    when (confirmAction) {
        PendingConfirmAction.RESET_SOFTAP -> ConfirmActionDialog(
            title = stringResource(R.string.dlg_reset_ap_title),
            message = stringResource(R.string.dlg_reset_ap_msg),
            confirmLabel = stringResource(R.string.dlg_reset_ap_confirm),
            isDestructive = true,
            onConfirm = {
                confirmAction = null
                onResetSoftAp()
            },
            onDismiss = { confirmAction = null },
        )
        PendingConfirmAction.START_STA_OTA -> ConfirmActionDialog(
            title = stringResource(R.string.dlg_sta_ota_title),
            message = stringResource(R.string.dlg_sta_ota_msg),
            confirmLabel = stringResource(R.string.dlg_sta_ota_confirm),
            onConfirm = {
                confirmAction = null
                onTriggerStaOta()
            },
            onDismiss = { confirmAction = null },
        )
        PendingConfirmAction.REBOOT_NORMAL -> ConfirmActionDialog(
            title = stringResource(R.string.dlg_reboot_title),
            message = stringResource(R.string.dlg_reboot_msg),
            confirmLabel = stringResource(R.string.dlg_reboot_confirm),
            onConfirm = {
                confirmAction = null
                onReboot(false)
            },
            onDismiss = { confirmAction = null },
        )
        PendingConfirmAction.REBOOT_BOOTLOADER -> ConfirmActionDialog(
            title = stringResource(R.string.dlg_bootloader_title),
            message = stringResource(R.string.dlg_bootloader_msg),
            confirmLabel = stringResource(R.string.dlg_bootloader_confirm),
            isDestructive = true,
            onConfirm = {
                confirmAction = null
                onReboot(true)
            },
            onDismiss = { confirmAction = null },
        )
        null -> Unit
    }

    pendingOtaFile?.let { selected ->
        LocalOtaConfirmDialog(
            file = selected,
            onConfirm = {
                val uri = selected.uri
                pendingOtaFile = null
                onUploadOtaBinary(uri)
            },
            onDismiss = { pendingOtaFile = null },
        )
    }
}

@Composable
private fun LocalOtaConfirmDialog(
    file: PendingOtaFile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val suspiciousFile = file.displayName.contains("merged", ignoreCase = true) ||
        !file.displayName.endsWith(".bin", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = stringResource(R.string.dlg_local_ota_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.dlg_local_ota_msg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.dlg_local_ota_file_label)} ${file.displayName}",
                        style = MonoDataStyle,
                        color = SignalCyan,
                    )
                    Text(
                        text = "${stringResource(R.string.dlg_local_ota_path_label)} ${file.displayPath}",
                        style = MonoDataStyle,
                        color = TextPrimary,
                    )
                    file.sizeBytes?.let { bytes ->
                        val sizeKb = (bytes / 1024L).toInt().coerceAtLeast(1)
                        Text(
                            text = stringResource(R.string.dlg_local_ota_size_fmt, sizeKb),
                            style = MonoDataStyle,
                            color = TextSecondary,
                        )
                    }
                }
                if (suspiciousFile) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StatusDangerBg)
                            .border(1.dp, StatusDanger.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = stringResource(R.string.dlg_local_ota_merged_warn),
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.dlg_local_ota_merged_warn),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = StadiaCoral),
                modifier = Modifier.testTag("confirm_local_ota_flash_button"),
            ) {
                Text(stringResource(R.string.dlg_local_ota_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_local_ota_flash_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun resolveSelectedOtaFile(context: Context, uri: Uri): PendingOtaFile {
    var displayName: String? = null
    var sizeBytes: Long? = null

    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
    }

    val decodedPath = when (uri.scheme) {
        "file" -> uri.path ?: uri.toString()
        else -> {
            val rawPath = Uri.decode(uri.path ?: uri.toString())
            val afterDoc = rawPath.substringAfter("/document/", "")
            when {
                afterDoc.isNotBlank() -> afterDoc
                rawPath.isNotBlank() -> rawPath
                else -> Uri.decode(uri.toString())
            }
        }
    }

    val resolvedName = displayName?.takeIf { it.isNotBlank() }
        ?: decodedPath.substringAfterLast('/').substringAfterLast(':').ifBlank { "firmware.bin" }

    return PendingOtaFile(
        uri = uri,
        displayName = resolvedName,
        displayPath = decodedPath,
        sizeBytes = sizeBytes,
    )
}

@Composable
private fun <T> resolveOptionLabel(option: LocalizedOption<T>): String =
    option.labelRes?.let { stringResource(it) } ?: option.staticLabel.orEmpty()

@Composable
private fun <T> DropdownSelectorField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    testTag: String,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = label,
                    tint = TextSecondary,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CarbonSurfaceHigh),
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, color = TextPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}
