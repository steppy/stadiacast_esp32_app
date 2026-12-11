# StadiaCast ESP32 Bridge

**StadiaCast ESP32 Bridge** is a native Android companion app google AI studio built with Kotlin and Jetpack Compose for configuring **ESP32-S3 Stadia Wireless Adapter** boards running [`stadiacast-esp32`](https://github.com/erikb-lab/stadiacast-esp32) directly from your phone—without having to manually switch Wi-Fi networks and open `192.168.4.1` in a browser.

## Key Features

- **Burst-Sync Wi-Fi Management**: Temporarily binds to the ESP32 Adapter's SoftAP (`STADIA_ESP32`) via Android's `WifiNetworkSpecifier` (Android 10+) only when loading or saving data, then immediately releases the connection to minimize disruption to your normal Wi-Fi (with Dual-STA concurrency detection and optional Home LAN IP fast-path).
- **Multi-Adapter Profiles**: Save and quickly switch between multiple ESP32 Adapters in your household, with editable Target SoftAP SSID/password credentials directly from the cockpit.
- **Full Native Configuration**: Manage USB mode, microphone mute/gain, stick deadzone, Wi-Fi TX power, SoftAP & Home Wi-Fi (Station) credentials, status LED settings, BLE provisioning, and reboot/bootloader modes.
- **Live Telemetry & Diagnostics**: Monitor connected controllers, battery levels, uptime, memory usage, live controller button/axis input, rumble testing, and USB logs.
- **Automatic GitHub OTA Updates**: Downloads the latest `stadiacast-esp32.bin` release over your regular internet connection and flashes it to the ESP32 Adapter via Burst-Sync (plus manual `.bin` file upload and Home Wi-Fi OTA URL triggers).
- **Built-in Hotkey Reference & Localization**: Includes a Help tab with documented controller hotkeys and upstream links, with English as the default language and automatic German localization based on Android system settings.

## Credits & Upstream Projects

All ESP32 firmware and protocol work belongs to the open-source authors of the underlying projects:
- **Project Page & Docs:** [erikb-lab.github.io/stadiacast-esp32](https://erikb-lab.github.io/stadiacast-esp32/)
- **ESP32 Wireless Adapter Firmware:** [github.com/erikb-lab/stadiacast-esp32](https://github.com/erikb-lab/stadiacast-esp32)
- **Original StadiaCast Project that, through its reverse engineering, laid the foundation for everything.:** [github.com/jkfran/stadiacast](https://github.com/jkfran/stadiacast)
