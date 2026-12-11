package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EspProfileEntity
import com.example.ui.StadiaBridgeUiState
import com.example.ui.components.CockpitCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FeedbackBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanDim
import com.example.ui.theme.StadiaCoral
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    state: StadiaBridgeUiState,
    onSelectProfile: (Long) -> Unit,
    onSaveProfile: (EspProfileEntity, Boolean) -> Unit,
    onDuplicateProfile: (EspProfileEntity) -> Unit,
    onDeleteProfile: (EspProfileEntity) -> Unit,
    onDismissFeedback: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onNavigateBack)

    var editingProfile by remember { mutableStateOf<EspProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<EspProfileEntity?>(null) }
    val defaultNewName = stringResource(R.string.profiles_new_default_name)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FeedbackBannerCard(banner = state.feedback, onDismiss = onDismissFeedback)

        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.profiles_title),
                subtitle = stringResource(R.string.profiles_sub),
                badge = stringResource(R.string.profiles_count_fmt, state.profiles.size),
            )
            Button(
                onClick = {
                    editingProfile = EspProfileEntity(
                        name = defaultNewName,
                        apSsid = "STADIA_ESP32",
                        apPassphrase = "stadiacast",
                        baseUrl = "http://192.168.4.1",
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = StadiaCoral),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_profile_button"),
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.profiles_add_btn),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.profiles_add_btn))
            }
        }

        state.profiles.forEach { profile ->
            CockpitCard(
                borderColor = if (profile.isActive) SignalCyan.copy(alpha = 0.65f) else HairlineBorder,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "SSID: ${profile.apSsid} • ${profile.baseUrl}",
                            style = MonoDataStyle,
                            color = TextSecondary,
                        )
                        if (profile.lanUrl.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.profiles_lan_fmt, profile.lanUrl),
                                style = MonoDataStyle,
                                color = SignalCyan,
                            )
                        }
                    }
                    if (profile.isActive) {
                        StatusPill(
                            text = stringResource(R.string.profiles_active_pill),
                            containerColor = StatusEmeraldBg,
                            contentColor = StatusEmerald,
                            leadingDot = true,
                        )
                    }
                }

                val lastSyncLabel = profile.lastSyncEpochMs?.let { epoch ->
                    val time = SimpleDateFormat("dd.MM. HH:mm", Locale.getDefault()).format(Date(epoch))
                    val dur = profile.lastSyncDurationMs?.let {
                        String.format(Locale.getDefault(), "%.1f s", it / 1000.0)
                    } ?: "--"
                    stringResource(R.string.profiles_last_sync_fmt, time, dur)
                } ?: stringResource(R.string.profiles_never_synced)

                Text(
                    text = stringResource(R.string.profiles_meta_fmt, lastSyncLabel, profile.syncTimeoutSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!profile.isActive) {
                        Button(
                            onClick = { onSelectProfile(profile.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCyanDim,
                                contentColor = SignalCyan,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("activate_profile_${profile.id}_button"),
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = stringResource(R.string.action_activate),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_activate))
                        }
                    }

                    OutlinedButton(
                        onClick = { editingProfile = profile },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_profile_${profile.id}_button"),
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_edit))
                    }

                    OutlinedButton(
                        onClick = { onDuplicateProfile(profile) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("duplicate_profile_${profile.id}_button"),
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.action_copy),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_copy))
                    }

                    if (state.profiles.size > 1) {
                        OutlinedButton(
                            onClick = { deletingProfile = profile },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("delete_profile_${profile.id}_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = StatusDanger,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete), color = StatusDanger)
                        }
                    }
                }
            }
        }

        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.profiles_burst_guide_title),
                subtitle = stringResource(R.string.profiles_burst_guide_sub),
            )
            Text(
                text = stringResource(R.string.profiles_burst_guide_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    editingProfile?.let { target ->
        ProfileEditorDialog(
            initial = target,
            onSave = { updated, activate ->
                editingProfile = null
                onSaveProfile(updated, activate)
            },
            onDismiss = { editingProfile = null },
        )
    }

    deletingProfile?.let { target ->
        ConfirmActionDialog(
            title = stringResource(R.string.profiles_delete_title),
            message = stringResource(R.string.profiles_delete_msg_fmt, target.name),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                deletingProfile = null
                onDeleteProfile(target)
            },
            onDismiss = { deletingProfile = null },
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initial: EspProfileEntity,
    onSave: (EspProfileEntity, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    var name by remember { mutableStateOf(initial.name) }
    var apSsid by remember { mutableStateOf(initial.apSsid) }
    var apPass by remember { mutableStateOf(initial.apPassphrase) }
    var apBssid by remember { mutableStateOf(initial.apBssid) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var lanUrl by remember { mutableStateOf(initial.lanUrl) }
    var timeoutSec by remember { mutableStateOf(initial.syncTimeoutSeconds.toString()) }
    var activate by remember { mutableStateOf(initial.id == 0L || initial.isActive) }
    var showPass by remember { mutableStateOf(false) }
    var showEndpoints by remember { mutableStateOf(false) }

    var statusPath by remember { mutableStateOf(initial.statusPath) }
    var settingsPath by remember { mutableStateOf(initial.settingsPath) }
    var inputPath by remember { mutableStateOf(initial.inputPath) }
    var rumblePath by remember { mutableStateOf(initial.rumblePath) }
    var bleProvPath by remember { mutableStateOf(initial.bleProvPath) }
    var otaPath by remember { mutableStateOf(initial.otaPath) }
    var otaStaPath by remember { mutableStateOf(initial.otaStaPath) }
    var rebootPath by remember { mutableStateOf(initial.rebootPath) }
    var usbLogPath by remember { mutableStateOf(initial.usbLogPath) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = stringResource(
                    if (initial.id == 0L) R.string.profile_editor_new_title else R.string.profile_editor_edit_title
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.profile_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                )
                OutlinedTextField(
                    value = apSsid,
                    onValueChange = { apSsid = it.take(32) },
                    label = { Text(stringResource(R.string.profile_field_ssid)) },
                    textStyle = MonoDataStyle,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_ap_ssid_input"),
                )
                OutlinedTextField(
                    value = apPass,
                    onValueChange = { apPass = it.take(63) },
                    label = { Text(stringResource(R.string.profile_field_pass)) },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(R.string.cd_show_password),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("profile_ap_pass_input"),
                )
                OutlinedTextField(
                    value = apBssid,
                    onValueChange = { apBssid = it.take(17) },
                    label = { Text(stringResource(R.string.profile_field_bssid)) },
                    textStyle = MonoDataStyle,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_ap_bssid_input"),
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(stringResource(R.string.profile_field_base_url)) },
                    textStyle = MonoDataStyle,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_base_url_input"),
                )
                OutlinedTextField(
                    value = lanUrl,
                    onValueChange = { lanUrl = it },
                    label = { Text(stringResource(R.string.profile_field_lan_url)) },
                    placeholder = { Text(stringResource(R.string.profile_field_lan_hint)) },
                    textStyle = MonoDataStyle,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_lan_url_input"),
                )
                OutlinedTextField(
                    value = timeoutSec,
                    onValueChange = { timeoutSec = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.profile_field_timeout)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_timeout_input"),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = activate,
                        onCheckedChange = { activate = it },
                        modifier = Modifier.testTag("profile_activate_checkbox"),
                    )
                    Text(stringResource(R.string.profile_field_activate), color = TextPrimary)
                }

                TextButton(
                    onClick = { showEndpoints = !showEndpoints },
                    modifier = Modifier.testTag("toggle_endpoints_button"),
                ) {
                    Icon(
                        imageVector = if (showEndpoints) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = stringResource(R.string.profile_endpoints_toggle),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.profile_endpoints_toggle))
                }

                AnimatedVisibility(visible = showEndpoints) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EndpointField("Status GET", statusPath) { statusPath = it }
                        EndpointField("Settings POST", settingsPath) { settingsPath = it }
                        EndpointField("Input GET", inputPath) { inputPath = it }
                        EndpointField("Rumble POST", rumblePath) { rumblePath = it }
                        EndpointField("BLE Provision POST", bleProvPath) { bleProvPath = it }
                        EndpointField("OTA Upload POST", otaPath) { otaPath = it }
                        EndpointField("Auto-OTA STA POST", otaStaPath) { otaStaPath = it }
                        EndpointField("Reboot POST", rebootPath) { rebootPath = it }
                        EndpointField("USB Log GET", usbLogPath) { usbLogPath = it }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { "StadiaCast ESP32 Adapter" }
                    val cleanSsid = apSsid.trim().ifBlank { "STADIA_ESP32" }
                    val cleanUrl = baseUrl.trim().ifBlank { "http://192.168.4.1" }
                    val cleanTimeout = (timeoutSec.toIntOrNull() ?: 12).coerceIn(5, 30)
                    onSave(
                        initial.copy(
                            name = cleanName,
                            apSsid = cleanSsid,
                            apPassphrase = apPass,
                            apBssid = apBssid.trim(),
                            baseUrl = cleanUrl,
                            lanUrl = lanUrl.trim(),
                            syncTimeoutSeconds = cleanTimeout,
                            statusPath = statusPath.trim().ifBlank { "/api/status" },
                            settingsPath = settingsPath.trim().ifBlank { "/api/settings" },
                            inputPath = inputPath.trim().ifBlank { "/api/input" },
                            rumblePath = rumblePath.trim().ifBlank { "/api/rumble" },
                            bleProvPath = bleProvPath.trim().ifBlank { "/api/ble-prov" },
                            otaPath = otaPath.trim().ifBlank { "/api/ota" },
                            otaStaPath = otaStaPath.trim().ifBlank { "/api/ota-sta" },
                            rebootPath = rebootPath.trim().ifBlank { "/api/reboot" },
                            usbLogPath = usbLogPath.trim().ifBlank { "/api/usb-log" },
                        ),
                        activate,
                    )
                },
                modifier = Modifier.testTag("save_profile_dialog_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_profile_dialog_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EndpointField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        textStyle = MonoDataStyle,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
