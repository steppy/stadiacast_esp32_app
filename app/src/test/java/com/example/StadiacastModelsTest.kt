package com.example

import com.example.data.model.ControllerInputSnapshot
import com.example.data.model.SettingsDraft
import com.example.data.model.StadiacastStatus
import com.example.network.GitHubFirmwareClient
import com.example.network.GitHubReleaseDto
import com.example.network.StadiacastApiClient
import com.example.ui.CockpitTab
import com.example.ui.StadiaBridgeUiState
import com.example.ui.StadiaBridgeViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StadiacastModelsTest {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Test
    fun `parses full stadiacast status json accurately`() {
        val sampleJson = """
            {
              "version": "1.8.8",
              "slot": "ota_0",
              "ready": true,
              "max_players": 2,
              "connected_count": 1,
              "players": [
                {"ready": true, "batt": 84},
                {"ready": false, "batt": -1}
              ],
              "battery_pct": 84,
              "usb_mode": 1,
              "headset": true,
              "mic_muted": false,
              "mic_gain_q8": 384,
              "stick_dz": 1310,
              "wifi_tx_qdbm": 64,
              "ap_ssid": "STADIA_ESP32",
              "led_type": 2,
              "led_gpio": 48,
              "ble_auto": true,
              "ble_status": "Auto-scanning...",
              "sta_ssid": "HomeRouter",
              "ota_url": "",
              "ota_msg": "OK",
              "uptime_s": 761,
              "total_dram": 327680,
              "free_dram": 60416,
              "total_psram": 8388608,
              "free_psram": 8100000
            }
        """.trimIndent()

        val status = moshi.adapter(StadiacastStatus::class.java).fromJson(sampleJson)
        assertNotNull(status)
        status!!
        assertEquals("1.8.8", status.version)
        assertEquals(2, status.maxPlayers)
        assertEquals(2, status.players.size)
        assertEquals(84, status.players[0].batt)
        assertEquals(1, status.usbMode)
        assertEquals(384, status.micGainQ8)
        assertEquals(48, status.ledGpio)
        assertEquals("HomeRouter", status.staSsid)
    }

    @Test
    fun `settings draft builds minimal patch for changed live parameters`() {
        val baseline = StadiacastStatus(
            micMuted = false,
            micGainQ8 = 256,
            stickDz = 0,
            wifiTxQdbm = 52,
            ledType = 0,
            ledGpio = 21,
            bleAuto = true,
        )
        val draft = SettingsDraft.fromStatus(baseline).copy(
            micGainQ8 = 512,
            stickDz = 1310,
        )
        val patch = draft.buildLiveSettingsPatch(baseline)
        assertEquals(2, patch.size)
        assertEquals(512, patch["mic_gain_q8"])
        assertEquals(1310, patch["stick_dz"])
        assertFalse(patch.containsKey("mic_muted"))
    }

    @Test
    fun `controller input bitmask decodes buttons correctly`() {
        // A (bit 12) + Stadia (bit 16)
        val input = ControllerInputSnapshot(b = (1 shl 12) or (1 shl 16))
        assertTrue(input.isPressed(12))
        assertTrue(input.isPressed(16))
        assertFalse(input.isPressed(13))
    }

    @Test
    fun `resolveUrl normalizes base url and path slashes`() {
        assertEquals("http://192.168.4.1/api/status", StadiacastApiClient.resolveUrl("192.168.4.1/", "api/status"))
        assertEquals("http://192.168.4.1/api/settings", StadiacastApiClient.resolveUrl("http://192.168.4.1", "/api/settings"))
    }

    @Test
    fun `parses github release dto and compares firmware versions`() {
        val releaseJson = """
            {
              "tag_name": "v1.9.0",
              "name": "v1.9.0",
              "html_url": "https://github.com/erikb-lab/stadiacast-esp32/releases/tag/v1.9.0",
              "published_at": "2026-04-01T12:00:00Z",
              "assets": [
                {
                  "name": "stadiacast-esp32.bin",
                  "browser_download_url": "https://github.com/erikb-lab/stadiacast-esp32/releases/download/v1.9.0/stadiacast-esp32.bin",
                  "size": 1048576
                }
              ]
            }
        """.trimIndent()

        val release = moshi.adapter(GitHubReleaseDto::class.java).fromJson(releaseJson)
        assertNotNull(release)
        release!!
        assertEquals("v1.9.0", release.tagName)
        assertEquals(1, release.assets.size)
        assertEquals("stadiacast-esp32.bin", release.assets[0].name)

        assertEquals("1.9.0", GitHubFirmwareClient.normalizeVersion("v1.9.0-rc1"))
        assertTrue(GitHubFirmwareClient.isNewerVersion("1.8.8", "v1.9.0"))
        assertTrue(GitHubFirmwareClient.isNewerVersion(null, "v1.9.0"))
        assertFalse(GitHubFirmwareClient.isNewerVersion("1.9.0", "v1.9.0"))
        assertFalse(GitHubFirmwareClient.isNewerVersion("1.9.2", "v1.9.0"))
    }

    @Test
    fun `default ui state starts in simple mode with three tabs and 20s softap timeout`() {
        val defaultState = StadiaBridgeUiState()
        assertFalse(defaultState.isAdvancedMode)
        assertEquals(listOf(CockpitTab.COCKPIT, CockpitTab.KONFIGURATION, CockpitTab.HELP), CockpitTab.entries)
        assertEquals(20, StadiaBridgeViewModel.SOFTAP_RECONNECT_TIMEOUT_SEC)
    }
}
