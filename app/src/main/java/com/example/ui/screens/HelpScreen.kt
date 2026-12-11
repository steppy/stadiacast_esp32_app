package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.StadiacastLinks
import com.example.data.model.StadiacastVersionInfo
import com.example.ui.FeedbackTone
import com.example.ui.StadiaBridgeUiState
import com.example.ui.components.CockpitCard
import com.example.ui.components.FeedbackBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.StadiaCoral
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HelpScreen(
    state: StadiaBridgeUiState,
    onShowFeedback: (String, FeedbackTone) -> Unit,
    onDismissFeedback: () -> Unit,
    onToggleNewerFirmwareWarning: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onNavigateBack)
    val context = LocalContext.current
    val noBrowserMsg = stringResource(R.string.msg_no_browser)

    fun launchExternalUrl(url: String) {
        openExternalUrl(context, url) {
            onShowFeedback(noBrowserMsg, FeedbackTone.ERROR)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FeedbackBannerCard(banner = state.feedback, onDismiss = onDismissFeedback)

        // Overview Header Card
        CockpitCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = stringResource(R.string.help_hero_title),
                    tint = StadiaCoral,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.help_hero_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.help_hero_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // App Version & Known Firmware Baseline Card
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.help_version_title),
                subtitle = stringResource(R.string.help_version_sub),
            )
            val adapterVer = state.cachedStatus?.version?.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "--"
            val isNewer = StadiacastVersionInfo.isNewerThanKnown(state.cachedStatus?.version)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VersionMetricBox(
                    label = stringResource(R.string.help_version_app_label),
                    value = "v${BuildConfig.VERSION_NAME}",
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                VersionMetricBox(
                    label = stringResource(R.string.help_version_known_fw_label),
                    value = "v${StadiacastVersionInfo.KNOWN_FIRMWARE_VERSION}",
                    accent = SignalCyan,
                    modifier = Modifier.weight(1f),
                )
                VersionMetricBox(
                    label = stringResource(R.string.help_version_connected_fw_label),
                    value = adapterVer,
                    accent = if (isNewer) StatusAmber else StatusEmerald,
                    modifier = Modifier.weight(1f),
                )
            }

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
                        imageVector = Icons.Default.Verified,
                        contentDescription = stringResource(R.string.help_version_warning_toggle_title),
                        tint = if (state.newerFirmwareWarningDisabled) TextMuted else StatusAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.help_version_warning_toggle_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = stringResource(
                                R.string.help_version_warning_toggle_sub,
                                StadiacastVersionInfo.KNOWN_FIRMWARE_VERSION,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = !state.newerFirmwareWarningDisabled,
                    onCheckedChange = { enabled -> onToggleNewerFirmwareWarning(!enabled) },
                    colors = SwitchDefaults.colors(checkedThumbColor = StatusAmber),
                    modifier = Modifier.testTag("newer_fw_warning_switch"),
                )
            }
        }

        // Documented Controller Hotkeys
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.help_hotkeys_title),
                subtitle = stringResource(R.string.help_hotkeys_sub),
            )

            HotkeyRow(
                combo = stringResource(R.string.hk_ota_combo),
                description = stringResource(R.string.hk_ota_desc),
            )
            HotkeyRow(
                combo = stringResource(R.string.hk_boot_combo),
                description = stringResource(R.string.hk_boot_desc),
            )
            HotkeyRow(
                combo = stringResource(R.string.hk_ble_combo),
                description = stringResource(R.string.hk_ble_desc),
            )
            HotkeyRow(
                combo = stringResource(R.string.hk_audio_combo),
                description = stringResource(R.string.hk_audio_desc),
            )

            OutlinedButton(
                onClick = { launchExternalUrl(StadiacastLinks.PROJECT_PAGE_URL) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("help_open_hotkeys_docs_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.help_hotkeys_open_docs),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.help_hotkeys_open_docs))
            }
        }

        // Open-Source Projects & Credits
        CockpitCard {
            SectionHeader(
                title = stringResource(R.string.help_credits_title),
                subtitle = stringResource(R.string.help_credits_sub),
            )

            CreditLinkCard(
                title = stringResource(R.string.credit_web_title),
                url = StadiacastLinks.PROJECT_PAGE_URL,
                description = stringResource(R.string.credit_web_desc),
                icon = Icons.Default.Language,
                testTag = "credit_project_page_card",
                onClick = { launchExternalUrl(StadiacastLinks.PROJECT_PAGE_URL) },
            )

            CreditLinkCard(
                title = stringResource(R.string.credit_esp32_title),
                url = StadiacastLinks.GITHUB_ESP32_REPO_URL,
                description = stringResource(R.string.credit_esp32_desc),
                icon = Icons.Default.Code,
                testTag = "credit_erikb_repo_card",
                onClick = { launchExternalUrl(StadiacastLinks.GITHUB_ESP32_REPO_URL) },
            )

            CreditLinkCard(
                title = stringResource(R.string.credit_upstream_title),
                url = StadiacastLinks.GITHUB_UPSTREAM_REPO_URL,
                description = stringResource(R.string.credit_upstream_desc),
                icon = Icons.Default.Gamepad,
                testTag = "credit_jkfran_repo_card",
                onClick = { launchExternalUrl(StadiacastLinks.GITHUB_UPSTREAM_REPO_URL) },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun VersionMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MonoDataStyle,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HotkeyRow(
    combo: String,
    description: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = combo,
            style = MonoDataStyle,
            fontWeight = FontWeight.SemiBold,
            color = SignalCyan,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun CreditLinkCard(
    title: String,
    url: String,
    description: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = StadiaCoral,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Text(
                text = url,
                style = MonoDataStyle,
                color = SignalCyan,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = stringResource(R.string.action_open_link),
            tint = TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onFailure: () -> Unit,
) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { onFailure() }
}
