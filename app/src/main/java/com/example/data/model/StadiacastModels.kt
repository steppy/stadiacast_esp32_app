package com.example.data.model

import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PlayerSlotStatus(
    val ready: Boolean = false,
    val batt: Int = -1,
)

@JsonClass(generateAdapter = true)
data class StadiacastStatus(
    val version: String = "",
    val slot: String = "",
    val ready: Boolean = false,
    @Json(name = "max_players") val maxPlayers: Int = 1,
    @Json(name = "connected_count") val connectedCount: Int = 0,
    val players: List<PlayerSlotStatus> = emptyList(),
    @Json(name = "battery_pct") val batteryPct: Int = -1,
    @Json(name = "usb_mode") val usbMode: Int = 0,
    val headset: Boolean = false,
    @Json(name = "mic_muted") val micMuted: Boolean = false,
    @Json(name = "mic_gain_q8") val micGainQ8: Int = 256,
    @Json(name = "stick_dz") val stickDz: Int = 0,
    @Json(name = "wifi_tx_qdbm") val wifiTxQdbm: Int = 52,
    @Json(name = "ap_ssid") val apSsid: String = "STADIA_ESP32",
    @Json(name = "led_type") val ledType: Int = 0,
    @Json(name = "led_gpio") val ledGpio: Int = 21,
    @Json(name = "ble_auto") val bleAuto: Boolean = true,
    @Json(name = "ble_status") val bleStatus: String = "",
    @Json(name = "sta_ssid") val staSsid: String = "",
    @Json(name = "ota_url") val otaUrl: String = "",
    @Json(name = "ota_msg") val otaMsg: String = "",
    @Json(name = "uptime_s") val uptimeS: Long = 0,
    @Json(name = "total_dram") val totalDram: Long = 0,
    @Json(name = "free_dram") val freeDram: Long = 0,
    @Json(name = "total_psram") val totalPsram: Long = 0,
    @Json(name = "free_psram") val freePsram: Long = 0,
) {
    val dramUsedPercent: Int
        get() = if (totalDram > 0) (((totalDram - freeDram) * 100) / totalDram).toInt().coerceIn(0, 100) else 0

    val psramUsedPercent: Float
        get() = if (totalPsram > 0) ((totalPsram - freePsram) * 100f) / totalPsram else 0f
}

@JsonClass(generateAdapter = true)
data class StadiacastActionResponse(
    val ok: Boolean = false,
    val msg: String? = null,
)

@JsonClass(generateAdapter = true)
data class ControllerInputSnapshot(
    val lt: Int = 0,
    val rt: Int = 0,
    val lx: Int = 0,
    val ly: Int = 0,
    val rx: Int = 0,
    val ry: Int = 0,
    val b: Int = 0,
) {
    fun isPressed(bit: Int): Boolean = (b and (1 shl bit)) != 0
}

data class SettingsDraft(
    val usbMode: Int = 0,
    val maxPlayers: Int = 1,
    val micMuted: Boolean = false,
    val micGainQ8: Int = 256,
    val stickDz: Int = 0,
    val wifiTxQdbm: Int = 52,
    val ledType: Int = 0,
    val ledGpio: Int = 21,
    val bleAuto: Boolean = true,
    val staSsid: String = "",
    val staPass: String = "",
    val otaUrl: String = "",
    val apSsid: String = "STADIA_ESP32",
    val apPass: String = "",
) {
    companion object {
        fun fromStatus(status: StadiacastStatus): SettingsDraft =
            SettingsDraft(
                usbMode = status.usbMode,
                maxPlayers = status.maxPlayers.coerceIn(1, 4),
                micMuted = status.micMuted,
                micGainQ8 = status.micGainQ8,
                stickDz = status.stickDz,
                wifiTxQdbm = status.wifiTxQdbm,
                ledType = status.ledType,
                ledGpio = status.ledGpio,
                bleAuto = status.bleAuto,
                staSsid = status.staSsid,
                staPass = "",
                otaUrl = status.otaUrl,
                apSsid = status.apSsid.ifBlank { "STADIA_ESP32" },
                apPass = "",
            )
    }

    fun buildLiveSettingsPatch(baseline: StadiacastStatus?): Map<String, Any> {
        val patch = linkedMapOf<String, Any>()
        if (baseline == null || micMuted != baseline.micMuted) patch["mic_muted"] = micMuted
        if (baseline == null || micGainQ8 != baseline.micGainQ8) patch["mic_gain_q8"] = micGainQ8
        if (baseline == null || stickDz != baseline.stickDz) patch["stick_dz"] = stickDz
        if (baseline == null || wifiTxQdbm != baseline.wifiTxQdbm) patch["wifi_tx_qdbm"] = wifiTxQdbm
        if (baseline == null || ledType != baseline.ledType || ledGpio != baseline.ledGpio) {
            patch["led_type"] = ledType
            patch["led_gpio"] = ledGpio
        }
        if (baseline == null || bleAuto != baseline.bleAuto) patch["ble_auto"] = bleAuto
        return patch
    }
}

data class LocalizedOption<T>(
    val value: T,
    @StringRes val labelRes: Int? = null,
    val staticLabel: String? = null,
)

object StadiacastCatalog {
    val usbModes = listOf(
        LocalizedOption(0, labelRes = R.string.usb_mode_0),
        LocalizedOption(1, labelRes = R.string.usb_mode_1),
        LocalizedOption(2, labelRes = R.string.usb_mode_2),
        LocalizedOption(3, labelRes = R.string.usb_mode_3),
        LocalizedOption(4, labelRes = R.string.usb_mode_4),
    )

    val playerCounts = listOf(
        LocalizedOption(1, labelRes = R.string.players_1),
        LocalizedOption(2, labelRes = R.string.players_2),
        LocalizedOption(3, labelRes = R.string.players_3),
        LocalizedOption(4, labelRes = R.string.players_4),
    )

    val micGains = listOf(
        LocalizedOption(256, staticLabel = "1.0x"),
        LocalizedOption(384, staticLabel = "1.5x"),
        LocalizedOption(512, staticLabel = "2.0x"),
        LocalizedOption(640, staticLabel = "2.5x"),
    )

    val stickDeadzones = listOf(
        LocalizedOption(0, labelRes = R.string.deadzone_0),
        LocalizedOption(1310, staticLabel = "4%"),
        LocalizedOption(2621, staticLabel = "8%"),
    )

    val wifiTxPowers = listOf(
        LocalizedOption(32, labelRes = R.string.tx_32),
        LocalizedOption(44, labelRes = R.string.tx_44),
        LocalizedOption(52, labelRes = R.string.tx_52),
        LocalizedOption(64, labelRes = R.string.tx_64),
        LocalizedOption(80, labelRes = R.string.tx_80),
    )

    data class LedPreset(val type: Int, val gpio: Int, @StringRes val labelRes: Int)

    val ledPresets = listOf(
        LedPreset(0, 21, R.string.led_preset_0),
        LedPreset(2, 48, R.string.led_preset_1),
        LedPreset(2, 21, R.string.led_preset_2),
        LedPreset(2, 38, R.string.led_preset_3),
        LedPreset(3, 21, R.string.led_preset_4),
    )

    val ledTypes = listOf(
        LocalizedOption(0, labelRes = R.string.led_type_0),
        LocalizedOption(1, labelRes = R.string.led_type_1),
        LocalizedOption(2, labelRes = R.string.led_type_2),
        LocalizedOption(3, labelRes = R.string.led_type_3),
    )

    data class StadiaButton(val bit: Int, @StringRes val labelRes: Int)

    val buttons = listOf(
        StadiaButton(0, R.string.btn_up),
        StadiaButton(1, R.string.btn_down),
        StadiaButton(2, R.string.btn_left),
        StadiaButton(3, R.string.btn_right),
        StadiaButton(8, R.string.btn_l1),
        StadiaButton(9, R.string.btn_r1),
        StadiaButton(6, R.string.btn_l3),
        StadiaButton(7, R.string.btn_r3),
        StadiaButton(5, R.string.btn_options),
        StadiaButton(4, R.string.btn_menu),
        StadiaButton(10, R.string.btn_asst),
        StadiaButton(11, R.string.btn_capture),
        StadiaButton(16, R.string.btn_stadia),
        StadiaButton(12, R.string.btn_a),
        StadiaButton(13, R.string.btn_b),
        StadiaButton(14, R.string.btn_x),
        StadiaButton(15, R.string.btn_y),
    )

    @StringRes
    fun usbModeShortRes(mode: Int): Int? = when (mode) {
        0 -> R.string.usb_short_0
        1 -> R.string.usb_short_1
        2 -> R.string.usb_short_2
        3 -> R.string.usb_short_3
        4 -> R.string.usb_short_4
        else -> null
    }
}

object StadiacastLinks {
    const val PROJECT_PAGE_URL = "https://erikb-lab.github.io/stadiacast-esp32/"
    const val GITHUB_ESP32_REPO_URL = "https://github.com/erikb-lab/stadiacast-esp32"
    const val GITHUB_UPSTREAM_REPO_URL = "https://github.com/jkfran/stadiacast"
}

object StadiacastVersionInfo {
    const val KNOWN_FIRMWARE_VERSION = "1.8.10"

    fun parseVersionParts(raw: String?): List<Int>? {
        val cleaned = raw?.trim()
            ?.removePrefix("v")
            ?.removePrefix("V")
            ?.substringBefore('-')
            ?.substringBefore('+')
            ?.substringBefore(' ')
            ?.trim()
            ?: return null
        if (cleaned.isEmpty()) return null

        val parts = cleaned.split('.')
        val numbers = parts.map { segment ->
            segment.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        }
        return numbers.ifEmpty { null }
    }

    fun isNewerThanKnown(
        firmwareVersion: String?,
        knownVersion: String = KNOWN_FIRMWARE_VERSION,
    ): Boolean {
        val current = parseVersionParts(firmwareVersion) ?: return false
        val known = parseVersionParts(knownVersion) ?: return false
        val maxLen = maxOf(current.size, known.size)
        for (i in 0 until maxLen) {
            val c = current.getOrElse(i) { 0 }
            val k = known.getOrElse(i) { 0 }
            if (c != k) return c > k
        }
        return false
    }
}
