package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EspProfileEntity
import com.example.ui.SoftApReconnectStatus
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
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdapterControlBar(
    activeProfile: EspProfileEntity?,
    hasSyncedStatus: Boolean,
    isBusy: Boolean,
    onOpenSwitcher: () -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val synced = hasSyncedStatus && activeProfile?.lastSyncEpochMs != null
    val statusColor = when {
        isBusy -> SignalCyan
        synced -> StatusEmerald
        else -> StatusAmber
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonSurface)
            .border(
                width = 1.dp,
                color = if (isBusy) SignalCyan.copy(alpha = 0.55f) else HairlineBorder,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Synchronized / Targeted ESP32 Device Selector
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isBusy, onClick = onOpenSwitcher)
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("adapter_switcher_trigger"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = activeProfile?.name ?: "StadiaCast ESP32 Adapter",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_switch_adapter),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                val targetSsid = activeProfile?.apSsid ?: "STADIA_ESP32"
                val baseUrl = activeProfile?.baseUrl ?: "http://192.168.4.1"
                Text(
                    text = stringResource(R.string.adapter_bar_target_fmt, targetSsid, baseUrl),
                    style = MonoDataStyle,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                val syncSubtitle = activeProfile?.lastSyncEpochMs?.let { epoch ->
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epoch))
                    val routeStr = stringResource(
                        if (activeProfile.lastSyncViaLan) R.string.cockpit_route_lan else R.string.cockpit_route_burst
                    )
                    stringResource(R.string.adapter_bar_synced_fmt, timeStr, routeStr)
                } ?: stringResource(R.string.adapter_bar_not_synced)

                Text(
                    text = syncSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (synced) StatusEmerald else TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Connect / Refresh Icon Button
        FilledIconButton(
            onClick = onSyncNow,
            enabled = !isBusy && activeProfile != null,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = StadiaCoral,
                contentColor = Color.White,
                disabledContainerColor = CarbonSurfaceHigh,
                disabledContentColor = TextMuted,
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("sync_now_button"),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = SignalCyan,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh_sync),
                )
            }
        }
    }
}

@Composable
fun SoftApReconnectBanner(
    status: SoftApReconnectStatus?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = status != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        if (status != null) {
            val fraction = (status.elapsedSeconds.toFloat() / status.timeoutSeconds.toFloat())
                .coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusAmberBg)
                    .border(1.dp, StatusAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("softap_reconnect_banner"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = StatusAmber,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.softap_reconnect_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusAmber,
                        )
                        Text(
                            text = stringResource(
                                R.string.softap_reconnect_body_fmt,
                                status.targetSsid,
                                status.elapsedSeconds,
                                status.timeoutSeconds,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.WifiFind,
                        contentDescription = stringResource(R.string.softap_reconnect_title),
                        tint = StatusAmber,
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = StatusAmber,
                    trackColor = CarbonSurfaceHigh,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdapterSwitcherSheet(
    profiles: List<EspProfileEntity>,
    activeProfileId: Long?,
    isAdvancedMode: Boolean,
    onSelectProfile: (Long) -> Unit,
    onSaveProfile: (EspProfileEntity, Boolean) -> Unit,
    onDuplicateProfile: (EspProfileEntity) -> Unit,
    onDeleteProfile: (EspProfileEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingProfile by remember { mutableStateOf<EspProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<EspProfileEntity?>(null) }
    val defaultNewName = stringResource(R.string.profiles_new_default_name)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                title = stringResource(R.string.switcher_title),
                subtitle = stringResource(
                    if (isAdvancedMode) R.string.switcher_sub_advanced else R.string.switcher_sub_simple
                ),
                badge = stringResource(R.string.profiles_count_fmt, profiles.size),
            )

            if (isAdvancedMode) {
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
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.profiles_add_btn),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.profiles_add_btn))
                }
            }

            profiles.forEach { profile ->
                val isSelected = profile.id == activeProfileId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) SignalCyan.copy(alpha = 0.7f) else HairlineBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable {
                            onSelectProfile(profile.id)
                            onDismiss()
                        }
                        .padding(12.dp)
                        .testTag("switcher_profile_${profile.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = profile.name,
                                tint = if (isSelected) SignalCyan else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "SSID: ${profile.apSsid} • ${profile.baseUrl}",
                                    style = MonoDataStyle,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isSelected) {
                            StatusPill(
                                text = stringResource(R.string.profiles_active_pill),
                                containerColor = StatusEmeraldBg,
                                contentColor = StatusEmerald,
                                leadingDot = true,
                            )
                        }
                    }

                    if (isAdvancedMode) {
                        if (profile.lanUrl.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.profiles_lan_fmt, profile.lanUrl),
                                style = MonoDataStyle,
                                color = SignalCyan,
                            )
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
                            if (!isSelected) {
                                OutlinedButton(
                                    onClick = {
                                        onSelectProfile(profile.id)
                                        onDismiss()
                                    },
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

                            if (profiles.size > 1) {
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
            }

            if (!isAdvancedMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SignalCyanDim)
                        .border(1.dp, SignalCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = stringResource(R.string.switcher_simple_hint),
                        tint = SignalCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.switcher_simple_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                }
            }
        }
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
