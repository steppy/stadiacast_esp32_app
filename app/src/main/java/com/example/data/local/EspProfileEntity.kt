package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "esp_profiles")
data class EspProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val apSsid: String = "STADIA_ESP32",
    val apPassphrase: String = "stadiacast",
    val apBssid: String = "",
    val baseUrl: String = "http://192.168.4.1",
    val lanUrl: String = "",
    val syncTimeoutSeconds: Int = 12,
    val statusPath: String = "/api/status",
    val settingsPath: String = "/api/settings",
    val inputPath: String = "/api/input",
    val rumblePath: String = "/api/rumble",
    val bleProvPath: String = "/api/ble-prov",
    val otaPath: String = "/api/ota",
    val otaStaPath: String = "/api/ota-sta",
    val rebootPath: String = "/api/reboot",
    val usbLogPath: String = "/api/usb-log",
    val isActive: Boolean = false,
    val lastStatusJson: String? = null,
    val lastUsbLogJson: String? = null,
    val lastSyncEpochMs: Long? = null,
    val lastSyncDurationMs: Long? = null,
    val lastSyncViaLan: Boolean = false,
)
