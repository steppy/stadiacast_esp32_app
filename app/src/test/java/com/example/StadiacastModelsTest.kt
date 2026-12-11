package com.example

import com.example.data.model.ControllerInputSnapshot
import com.example.data.model.SettingsDraft
import com.example.data.model.StadiacastLinks
import com.example.data.model.StadiacastStatus
import com.example.data.model.StadiacastVersionInfo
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
    fun `stadiacast links point to official project page and github repos`() {
        assertEquals("https://erikb-lab.github.io/stadiacast-esp32/", StadiacastLinks.PROJECT_PAGE_URL)
        assertEquals("https://github.com/erikb-lab/stadiacast-esp32", StadiacastLinks.GITHUB_ESP32_REPO_URL)
        assertEquals("https://github.com/jkfran/stadiacast", StadiacastLinks.GITHUB_UPSTREAM_REPO_URL)
    }

    @Test
    fun `detects firmware newer than known baseline 1_8_10 correctly`() {
        assertEquals("1.8.10", StadiacastVersionInfo.KNOWN_FIRMWARE_VERSION)
        assertFalse(StadiacastVersionInfo.isNewerThanKnown("1.8.10"))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown("v1.8.10"))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown("1.8.9"))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown("1.8.8"))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown(null))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown(""))
        assertFalse(StadiacastVersionInfo.isNewerThanKnown("unknown"))

        assertTrue(StadiacastVersionInfo.isNewerThanKnown("1.8.11"))
        assertTrue(StadiacastVersionInfo.isNewerThanKnown("v1.9.0"))
        assertTrue(StadiacastVersionInfo.isNewerThanKnown("1.9"))
        assertTrue(StadiacastVersionInfo.isNewerThanKnown("v1.9.0-rc1"))
        assertTrue(StadiacastVersionInfo.isNewerThanKnown("2.0.0"))
    }

    @Test
    fun `default ui state starts in simple mode with three tabs and 20s softap timeout`() {
        val defaultState = StadiaBridgeUiState()
        assertFalse(defaultState.isAdvancedMode)
        assertFalse(defaultState.newerFirmwareWarningDisabled)
        assertEquals(listOf(CockpitTab.COCKPIT, CockpitTab.KONFIGURATION, CockpitTab.HELP), CockpitTab.entries)
        assertEquals(20, StadiaBridgeViewModel.SOFTAP_RECONNECT_TIMEOUT_SEC)
    }
}
