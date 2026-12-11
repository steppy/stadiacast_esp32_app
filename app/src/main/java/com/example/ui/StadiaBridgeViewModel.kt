package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.EspProfileEntity
import com.example.data.local.EspProfileRepository
import com.example.data.model.ControllerInputSnapshot
import com.example.data.model.SettingsDraft
import com.example.data.model.StadiacastStatus
import com.example.network.BoundWifiSession
import com.example.network.BurstSyncManager
import com.example.network.BurstSyncPhase
import com.example.network.GitHubFirmwareClient
import com.example.network.LatestFirmwareRelease
import com.example.network.StadiacastApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

enum class CockpitTab {
    COCKPIT,
    KONFIGURATION,
    HELP,
}

enum class FeedbackTone {
    SUCCESS,
    INFO,
    ERROR,
}

data class FeedbackBanner(
    val message: String,
    val tone: FeedbackTone,
    val detail: String? = null,
)

data class SoftApReconnectStatus(
    val targetSsid: String,
    val elapsedSeconds: Int,
    val timeoutSeconds: Int = 20,
)

data class StadiaBridgeUiState(
    val currentTab: CockpitTab = CockpitTab.COCKPIT,
    val isAdvancedMode: Boolean = false,
    val profiles: List<EspProfileEntity> = emptyList(),
    val activeProfile: EspProfileEntity? = null,
    val cachedStatus: StadiacastStatus? = null,
    val draft: SettingsDraft = SettingsDraft(),
    val burstPhase: BurstSyncPhase = BurstSyncPhase.IDLE,
    val softApReconnect: SoftApReconnectStatus? = null,
    val isBusy: Boolean = false,
    val dualStaSupported: Boolean = false,
    val wifiBootstrapSupported: Boolean = true,
    val feedback: FeedbackBanner? = null,
    val liveMonitorActive: Boolean = false,
    val liveSlot: Int = 0,
    val liveInput: ControllerInputSnapshot = ControllerInputSnapshot(),
    val otaProgress: Float? = null,
    val usbLogModalText: String? = null,
    val latestRelease: LatestFirmwareRelease? = null,
    val isCheckingGithub: Boolean = false,
    val githubDownloadProgress: Float? = null,
    val cachedFirmwarePath: String? = null,
    val cachedFirmwareVersion: String? = null,
    val cachedFirmwareSizeKb: Int = 0,
)

class StadiaBridgeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = EspProfileRepository(database.espProfileDao())
    private val burstSyncManager = BurstSyncManager(application)
    private val apiClient = StadiacastApiClient(repository.moshi)
    private val githubClient = GitHubFirmwareClient(repository.moshi)

    private val _uiState = MutableStateFlow(
        StadiaBridgeUiState(
            dualStaSupported = burstSyncManager.isDualStaSupported(),
            wifiBootstrapSupported = burstSyncManager.isWifiBootstrapSupported(),
        )
    )
    val uiState: StateFlow<StadiaBridgeUiState> = _uiState.asStateFlow()

    private var liveSession: BoundWifiSession? = null
    private var livePollJob: Job? = null
    private var observedProfileId: Long? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            repository.profiles.collect { list ->
                _uiState.update { it.copy(profiles = list) }
            }
        }
        viewModelScope.launch {
            repository.activeProfile.collect { profile ->
                val parsedStatus = repository.parseCachedStatus(profile?.lastStatusJson)
                val profileChanged = profile?.id != observedProfileId
                if (profileChanged && _uiState.value.liveMonitorActive) {
                    stopLiveMonitorInternal(silent = true)
                }
                observedProfileId = profile?.id
                _uiState.update { state ->
                    state.copy(
                        activeProfile = profile,
                        cachedStatus = parsedStatus,
                        draft = if (profileChanged) {
                            parsedStatus?.let { SettingsDraft.fromStatus(it) }
                                ?: SettingsDraft(apSsid = profile?.apSsid ?: "STADIA_ESP32")
                        } else {
                            state.draft
                        },
                    )
                }
            }
        }
    }

    private fun str(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    fun selectTab(tab: CockpitTab) {
        if (tab != CockpitTab.COCKPIT && _uiState.value.liveMonitorActive) {
            stopLiveMonitorInternal(silent = false)
        }
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun setAdvancedMode(advanced: Boolean) {
        _uiState.update { it.copy(isAdvancedMode = advanced) }
    }

    fun toggleAdvancedMode() {
        _uiState.update { it.copy(isAdvancedMode = !it.isAdvancedMode) }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    fun showFeedback(message: String, tone: FeedbackTone, detail: String? = null) {
        _uiState.update { it.copy(feedback = FeedbackBanner(message, tone, detail)) }
    }

    fun closeUsbLogModal() {
        _uiState.update { it.copy(usbLogModalText = null) }
    }

    fun updateDraft(transform: (SettingsDraft) -> SettingsDraft) {
        _uiState.update { it.copy(draft = transform(it.draft)) }
    }

    fun discardDraftChanges() {
        val status = _uiState.value.cachedStatus
        val profile = _uiState.value.activeProfile
        _uiState.update {
            it.copy(
                draft = status?.let { s -> SettingsDraft.fromStatus(s) }
                    ?: SettingsDraft(apSsid = profile?.apSsid ?: "STADIA_ESP32"),
                feedback = FeedbackBanner(str(R.string.msg_discarded_changes), FeedbackTone.INFO),
            )
        }
    }

    fun updateTargetWifiCredentials(
        ssid: String,
        passphrase: String,
        bssid: String,
        lanUrl: String,
    ) {
        val profile = _uiState.value.activeProfile ?: return
        viewModelScope.launch {
            repository.updateTargetCredentials(
                profileId = profile.id,
                targetSsid = ssid,
                targetPassphrase = passphrase,
                targetBssid = bssid,
                lanUrl = lanUrl,
            )
            _uiState.update {
                it.copy(
                    feedback = FeedbackBanner(
                        message = str(R.string.msg_target_wifi_updated),
                        tone = FeedbackTone.SUCCESS,
                    )
                )
            }
        }
    }

    fun syncStatus() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (status, rawJson), durationMs, viaLan ->
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            draft = SettingsDraft.fromStatus(status),
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(str(R.string.msg_status_updated), durationMs, viaLan),
                                tone = FeedbackTone.SUCCESS,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                apiClient.fetchStatus(profile, baseUrl, client)
            }
        }
    }

    fun toggleMicMute() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val nextMuted = !(_uiState.value.cachedStatus?.micMuted ?: _uiState.value.draft.micMuted)

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (resp, statusTuple), durationMs, viaLan ->
                    val (status, rawJson) = statusTuple
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            draft = it.draft.copy(micMuted = status.micMuted),
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(
                                    str(if (status.micMuted) R.string.msg_mic_muted else R.string.msg_mic_unmuted),
                                    durationMs,
                                    viaLan,
                                ),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                val resp = apiClient.postSettings(profile, baseUrl, client, mapOf("mic_muted" to nextMuted))
                val refreshed = apiClient.fetchStatus(profile, baseUrl, client)
                resp to refreshed
            }
        }
    }

    fun saveLiveSettingsBatch() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val state = _uiState.value
        val patch = state.draft.buildLiveSettingsPatch(state.cachedStatus)
        if (patch.isEmpty()) {
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_no_pending_changes), FeedbackTone.INFO))
            }
            return
        }
        val gpio = state.draft.ledGpio
        if (gpio !in 0..48) {
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_invalid_gpio), FeedbackTone.ERROR))
            }
            return
        }

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (resp, refreshed), durationMs, viaLan ->
                    val (status, rawJson) = refreshed
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            draft = SettingsDraft.fromStatus(status),
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(
                                    str(R.string.msg_settings_sent_fmt, patch.size),
                                    durationMs,
                                    viaLan,
                                ),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                val resp = apiClient.postSettings(profile, baseUrl, client, patch)
                val refreshed = apiClient.fetchStatus(profile, baseUrl, client)
                resp to refreshed
            }
        }
    }

    fun saveSimpleDeadzone() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val deadzone = _uiState.value.draft.stickDz

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (resp, refreshed), durationMs, viaLan ->
                    val (status, rawJson) = refreshed
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            draft = SettingsDraft.fromStatus(status),
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(str(R.string.msg_deadzone_saved), durationMs, viaLan),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                val resp = apiClient.postSettings(profile, baseUrl, client, mapOf("stick_dz" to deadzone))
                val refreshed = apiClient.fetchStatus(profile, baseUrl, client)
                resp to refreshed
            }
        }
    }

    fun applyUsbModeAndReboot() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val mode = _uiState.value.draft.usbMode
        postRebootingSetting(
            profile = profile,
            payload = mapOf("usb_mode" to mode),
            successLabel = str(R.string.msg_usb_mode_saved),
        )
    }

    fun applyPlayersAndReboot() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val players = _uiState.value.draft.maxPlayers.coerceIn(1, 4)
        postRebootingSetting(
            profile = profile,
            payload = mapOf("max_players" to players),
            successLabel = str(R.string.msg_players_saved_fmt, players),
        )
    }

    fun saveStaWifiAndOtaUrl() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val draft = _uiState.value.draft
        val payload = linkedMapOf<String, Any>(
            "sta_ssid" to draft.staSsid.trim(),
            "sta_pass" to draft.staPass,
            "ota_url" to draft.otaUrl.trim(),
        )

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (resp, refreshed), durationMs, viaLan ->
                    val (status, rawJson) = refreshed
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            draft = SettingsDraft.fromStatus(status),
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(str(R.string.msg_sta_saved), durationMs, viaLan),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                val resp = apiClient.postSettings(profile, baseUrl, client, payload)
                val refreshed = apiClient.fetchStatus(profile, baseUrl, client)
                resp to refreshed
            }
        }
    }

    fun saveSoftApAndReboot() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        val ssid = _uiState.value.draft.apSsid.trim()
        val pass = _uiState.value.draft.apPass
        if (ssid.isEmpty() || ssid.length > 32) {
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_invalid_ap_ssid), FeedbackTone.ERROR))
            }
            return
        }
        if (pass.isNotEmpty() && (pass.length < 8 || pass.length > 63)) {
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_invalid_ap_pass), FeedbackTone.ERROR))
            }
            return
        }

        val payload = linkedMapOf<String, Any>(
            "ap_ssid" to ssid,
            "ap_pass" to pass,
        )
        applySoftApChangeAndVerifyReconnect(
            profile = profile,
            payload = payload,
            newSsid = ssid,
            newPassphrase = pass.ifBlank { null },
        )
    }

    fun resetSoftApToDefault() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        applySoftApChangeAndVerifyReconnect(
            profile = profile,
            payload = mapOf("ap_reset" to true),
            newSsid = "STADIA_ESP32",
            newPassphrase = "stadiacast",
        )
    }

    private fun applySoftApChangeAndVerifyReconnect(
        profile: EspProfileEntity,
        payload: Map<String, Any>,
        newSsid: String,
        newPassphrase: String?,
    ) {
        viewModelScope.launch {
            if (_uiState.value.liveMonitorActive) {
                stopLiveMonitorInternal(silent = true)
            }
            _uiState.update {
                it.copy(
                    isBusy = true,
                    feedback = null,
                    softApReconnect = null,
                )
            }
            try {
                burstSyncManager.runBurst(
                    profile = profile,
                    onPhaseChange = { phase -> _uiState.update { it.copy(burstPhase = phase) } },
                ) { client, baseUrl, _ ->
                    apiClient.postSettings(profile, baseUrl, client, payload)
                }

                val updatedProfile = repository.updateSoftApCredentials(
                    profileId = profile.id,
                    newSsid = newSsid,
                    newPassphrase = newPassphrase,
                ) ?: profile.copy(
                    apSsid = newSsid,
                    apPassphrase = newPassphrase ?: profile.apPassphrase,
                )

                _uiState.update {
                    it.copy(
                        draft = it.draft.copy(apSsid = newSsid, apPass = ""),
                        burstPhase = BurstSyncPhase.IDLE,
                        softApReconnect = SoftApReconnectStatus(
                            targetSsid = newSsid,
                            elapsedSeconds = 0,
                            timeoutSeconds = SOFTAP_RECONNECT_TIMEOUT_SEC,
                        ),
                    )
                }

                reconnectAndVerifySoftAp(updatedProfile)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        feedback = FeedbackBanner(
                            message = t.message ?: str(R.string.msg_sync_failed),
                            tone = FeedbackTone.ERROR,
                        )
                    )
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        burstPhase = BurstSyncPhase.IDLE,
                        softApReconnect = null,
                    )
                }
            }
        }
    }

    private suspend fun reconnectAndVerifySoftAp(updatedProfile: EspProfileEntity) {
        val timeoutMs = SOFTAP_RECONNECT_TIMEOUT_SEC * 1000L
        val startedAt = System.currentTimeMillis()
        val deadlineMs = startedAt + timeoutMs

        coroutineScope {
            val tickerJob = launch {
                while (isActive) {
                    val elapsed = ((System.currentTimeMillis() - startedAt) / 1000L)
                        .toInt()
                        .coerceIn(0, SOFTAP_RECONNECT_TIMEOUT_SEC)
                    _uiState.update { state ->
                        state.copy(
                            softApReconnect = state.softApReconnect?.copy(elapsedSeconds = elapsed)
                        )
                    }
                    if (System.currentTimeMillis() >= deadlineMs) break
                    delay(1000L)
                }
            }

            try {
                // Allow ESP32-S3 time to persist NVS and restart its SoftAP radio
                delay(2500L)

                while (System.currentTimeMillis() < deadlineMs) {
                    val remainingMs = (deadlineMs - System.currentTimeMillis()).coerceAtLeast(1000L)
                    val attemptTimeoutSec = (remainingMs / 1000L).coerceIn(3L, 10L)

                    val syncResult = withTimeoutOrNull(remainingMs) {
                        runCatching {
                            burstSyncManager.runBurst(
                                profile = updatedProfile,
                                timeoutOverrideSeconds = attemptTimeoutSec,
                                onPhaseChange = { phase ->
                                    _uiState.update { it.copy(burstPhase = phase) }
                                },
                            ) { client, baseUrl, _ ->
                                apiClient.fetchStatus(updatedProfile, baseUrl, client)
                            }
                        }.getOrNull()
                    }

                    if (syncResult != null) {
                        val (status, rawJson) = syncResult.value
                        repository.saveStatusSnapshot(
                            profileId = updatedProfile.id,
                            status = status,
                            rawJson = rawJson,
                            durationMs = syncResult.durationMs,
                            viaLan = syncResult.viaLan,
                        )
                        _uiState.update {
                            it.copy(
                                cachedStatus = status,
                                draft = SettingsDraft.fromStatus(status),
                                feedback = FeedbackBanner(
                                    message = formatSyncSuccess(
                                        str(R.string.msg_softap_reconnected_fmt, updatedProfile.apSsid),
                                        syncResult.durationMs,
                                        syncResult.viaLan,
                                    ),
                                    tone = FeedbackTone.SUCCESS,
                                ),
                            )
                        }
                        return@coroutineScope
                    }

                    val pauseMs = minOf(1500L, (deadlineMs - System.currentTimeMillis()).coerceAtLeast(0L))
                    if (pauseMs <= 0L) break
                    delay(pauseMs)
                }

                _uiState.update {
                    it.copy(
                        feedback = FeedbackBanner(
                            message = str(
                                R.string.msg_softap_reconnect_timeout_fmt,
                                updatedProfile.apSsid,
                                SOFTAP_RECONNECT_TIMEOUT_SEC,
                            ),
                            tone = FeedbackTone.ERROR,
                            detail = str(R.string.msg_softap_reconnect_timeout_detail),
                        )
                    )
                }
            } finally {
                tickerJob.cancel()
            }
        }
    }

    companion object {
        const val SOFTAP_RECONNECT_TIMEOUT_SEC = 20
    }

    fun triggerBleScanAndPair() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { (resp, refreshed), durationMs, viaLan ->
                    val (status, rawJson) = refreshed
                    repository.saveStatusSnapshot(profile.id, status, rawJson, durationMs, viaLan)
                    _uiState.update {
                        it.copy(
                            cachedStatus = status,
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(str(R.string.msg_ble_triggered), durationMs, viaLan),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                val resp = apiClient.postBleProv(profile, baseUrl, client)
                val refreshed = apiClient.fetchStatus(profile, baseUrl, client)
                resp to refreshed
            }
        }
    }

    fun triggerStaOta() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { resp, durationMs, viaLan ->
                    _uiState.update {
                        it.copy(
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(str(R.string.msg_sta_ota_started), durationMs, viaLan),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            ),
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                apiClient.postOtaSta(profile, baseUrl, client)
            }
        }
    }

    fun checkLatestGithubRelease() {
        if (_uiState.value.isCheckingGithub || _uiState.value.githubDownloadProgress != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingGithub = true, feedback = null) }
            runCatching { githubClient.fetchLatestRelease() }
                .onSuccess { release ->
                    _uiState.update {
                        it.copy(
                            isCheckingGithub = false,
                            latestRelease = release,
                            feedback = FeedbackBanner(
                                message = str(R.string.msg_gh_checked_fmt, release.tagName),
                                tone = FeedbackTone.INFO,
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingGithub = false,
                            feedback = FeedbackBanner(
                                message = str(R.string.msg_gh_check_failed),
                                tone = FeedbackTone.ERROR,
                                detail = err.message,
                            ),
                        )
                    }
                }
        }
    }

    fun downloadLatestGithubFirmware() {
        val release = _uiState.value.latestRelease ?: return
        if (_uiState.value.githubDownloadProgress != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(githubDownloadProgress = 0f, feedback = null) }
            val cacheFile = File(getApplication<Application>().cacheDir, "stadiacast-esp32-latest.bin")
            runCatching {
                githubClient.downloadFirmware(release, cacheFile) { progress ->
                    _uiState.update { it.copy(githubDownloadProgress = progress) }
                }
            }.onSuccess { downloadedFile ->
                val sizeKb = (downloadedFile.length() / 1024L).toInt().coerceAtLeast(1)
                _uiState.update {
                    it.copy(
                        githubDownloadProgress = null,
                        cachedFirmwarePath = downloadedFile.absolutePath,
                        cachedFirmwareVersion = release.tagName,
                        cachedFirmwareSizeKb = sizeKb,
                        feedback = FeedbackBanner(
                            message = str(R.string.msg_gh_downloaded_fmt, release.tagName, sizeKb),
                            tone = FeedbackTone.SUCCESS,
                        ),
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        githubDownloadProgress = null,
                        feedback = FeedbackBanner(
                            message = str(R.string.msg_gh_download_failed),
                            tone = FeedbackTone.ERROR,
                            detail = err.message,
                        ),
                    )
                }
            }
        }
    }

    fun flashCachedGithubFirmware() {
        val path = _uiState.value.cachedFirmwarePath ?: return
        val file = File(path)
        if (!file.exists()) {
            _uiState.update {
                it.copy(
                    cachedFirmwarePath = null,
                    feedback = FeedbackBanner(str(R.string.msg_ota_read_error), FeedbackTone.ERROR),
                )
            }
            return
        }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
            if (bytes == null || bytes.isEmpty()) {
                _uiState.update {
                    it.copy(feedback = FeedbackBanner(str(R.string.msg_ota_read_error), FeedbackTone.ERROR))
                }
                return@launch
            }
            flashOtaBytes(bytes)
        }
    }

    fun uploadOtaFirmware(uri: Uri) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
            if (bytes == null || bytes.isEmpty()) {
                _uiState.update {
                    it.copy(feedback = FeedbackBanner(str(R.string.msg_ota_read_error), FeedbackTone.ERROR))
                }
                return@launch
            }
            flashOtaBytes(bytes)
        }
    }

    private suspend fun flashOtaBytes(bytes: ByteArray) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return
        if (_uiState.value.liveMonitorActive) {
            stopLiveMonitorInternal(silent = true)
        }

        _uiState.update { it.copy(isBusy = true, otaProgress = 0f, feedback = null) }
        try {
            val result = burstSyncManager.runBurst(
                profile = profile,
                readTimeoutSeconds = 60L,
                onPhaseChange = { phase -> _uiState.update { it.copy(burstPhase = phase) } },
            ) { client, baseUrl, _ ->
                apiClient.uploadOtaBinary(profile, baseUrl, client, bytes) { progress ->
                    _uiState.update { it.copy(otaProgress = progress) }
                }
            }
            _uiState.update {
                it.copy(
                    otaProgress = null,
                    feedback = FeedbackBanner(
                        message = formatSyncSuccess(
                            str(R.string.msg_ota_flashed_fmt, bytes.size / 1024),
                            result.durationMs,
                            result.viaLan,
                        ),
                        tone = if (result.value.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                        detail = result.value.msg ?: str(R.string.msg_ota_reboot_detail),
                    ),
                )
            }
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(
                    otaProgress = null,
                    feedback = FeedbackBanner(
                        message = t.message ?: str(R.string.msg_ota_upload_failed),
                        tone = FeedbackTone.ERROR,
                    ),
                )
            }
        } finally {
            _uiState.update { it.copy(isBusy = false, burstPhase = BurstSyncPhase.IDLE, otaProgress = null) }
        }
    }

    fun testRumble(slot: Int = _uiState.value.liveSlot) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy && !_uiState.value.liveMonitorActive) return

        viewModelScope.launch {
            val existingSession = liveSession
            if (existingSession != null && _uiState.value.liveMonitorActive) {
                runCatching {
                    apiClient.postRumble(profile, existingSession.baseUrl, existingSession.client, slot)
                }.onSuccess {
                    _uiState.update {
                        it.copy(feedback = FeedbackBanner(str(R.string.msg_rumble_sent_fmt, slot + 1), FeedbackTone.SUCCESS))
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(feedback = FeedbackBanner(err.message ?: str(R.string.msg_rumble_failed), FeedbackTone.ERROR))
                    }
                }
            } else {
                runManagedAction(
                    profile = profile,
                    onSuccess = { _, durationMs, viaLan ->
                        _uiState.update {
                            it.copy(
                                feedback = FeedbackBanner(
                                    message = formatSyncSuccess(str(R.string.msg_rumble_sent_fmt, slot + 1), durationMs, viaLan),
                                    tone = FeedbackTone.SUCCESS,
                                )
                            )
                        }
                    },
                ) { client, baseUrl, _ ->
                    apiClient.postRumble(profile, baseUrl, client, slot)
                }
            }
        }
    }

    fun rebootAdapter(bootloader: Boolean) {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { _, durationMs, viaLan ->
                    val label = str(if (bootloader) R.string.msg_bootloader_entered else R.string.msg_adapter_rebooting)
                    _uiState.update {
                        it.copy(
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(label, durationMs, viaLan),
                                tone = FeedbackTone.SUCCESS,
                            )
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                apiClient.postReboot(profile, baseUrl, client, bootloader)
            }
        }
    }

    fun loadUsbHandshakeLog() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy && !_uiState.value.liveMonitorActive) return

        viewModelScope.launch {
            val activeSession = liveSession
            if (activeSession != null && _uiState.value.liveMonitorActive) {
                runCatching {
                    apiClient.fetchUsbLog(profile, activeSession.baseUrl, activeSession.client)
                }.onSuccess { logText ->
                    repository.saveUsbLog(profile.id, logText)
                    _uiState.update { it.copy(usbLogModalText = logText) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(feedback = FeedbackBanner(err.message ?: str(R.string.msg_usb_log_failed), FeedbackTone.ERROR))
                    }
                }
            } else {
                runManagedAction(
                    profile = profile,
                    onSuccess = { logText, _, _ ->
                        repository.saveUsbLog(profile.id, logText)
                        _uiState.update { it.copy(usbLogModalText = logText) }
                    },
                ) { client, baseUrl, _ ->
                    apiClient.fetchUsbLog(profile, baseUrl, client)
                }
            }
        }
    }

    fun openCachedUsbLog() {
        val cached = _uiState.value.activeProfile?.lastUsbLogJson
        if (!cached.isNullOrBlank()) {
            _uiState.update { it.copy(usbLogModalText = cached) }
        } else {
            loadUsbHandshakeLog()
        }
    }

    fun selectLiveSlot(slot: Int) {
        _uiState.update { it.copy(liveSlot = slot.coerceIn(0, 3)) }
    }

    fun toggleLiveMonitor() {
        if (_uiState.value.liveMonitorActive) {
            stopLiveMonitorInternal(silent = false)
        } else {
            startLiveMonitor()
        }
    }

    fun stopLiveMonitorIfRunning() {
        if (_uiState.value.liveMonitorActive) {
            stopLiveMonitorInternal(silent = true)
        }
    }

    private fun startLiveMonitor() {
        val profile = _uiState.value.activeProfile ?: return
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            try {
                val session = burstSyncManager.openSession(
                    profile = profile,
                    readTimeoutSeconds = 3L,
                    onPhaseChange = { phase -> _uiState.update { it.copy(burstPhase = phase) } },
                )
                liveSession = session
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        burstPhase = BurstSyncPhase.IDLE,
                        liveMonitorActive = true,
                        feedback = FeedbackBanner(
                            message = str(if (session.viaLan) R.string.msg_live_lan else R.string.msg_live_ap),
                            tone = FeedbackTone.INFO,
                        ),
                    )
                }
                livePollJob?.cancel()
                livePollJob = viewModelScope.launch {
                    while (isActive && _uiState.value.liveMonitorActive) {
                        val slot = _uiState.value.liveSlot
                        val result = runCatching {
                            apiClient.fetchInput(profile, session.baseUrl, session.client, slot)
                        }
                        result.onSuccess { snapshot ->
                            _uiState.update { it.copy(liveInput = snapshot) }
                        }
                        delay(40L)
                    }
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        burstPhase = BurstSyncPhase.IDLE,
                        liveMonitorActive = false,
                        feedback = FeedbackBanner(t.message ?: str(R.string.msg_live_failed), FeedbackTone.ERROR),
                    )
                }
            }
        }
    }

    private fun stopLiveMonitorInternal(silent: Boolean) {
        livePollJob?.cancel()
        livePollJob = null
        runCatching { liveSession?.close() }
        liveSession = null
        _uiState.update {
            it.copy(
                liveMonitorActive = false,
                burstPhase = BurstSyncPhase.IDLE,
                feedback = if (silent) {
                    it.feedback
                } else {
                    FeedbackBanner(str(R.string.msg_live_stopped), FeedbackTone.SUCCESS)
                },
            )
        }
    }

    fun selectProfile(profileId: Long) {
        val target = _uiState.value.profiles.firstOrNull { it.id == profileId }
        viewModelScope.launch {
            repository.setActiveProfile(profileId)
            _uiState.update {
                it.copy(
                    feedback = FeedbackBanner(
                        str(R.string.msg_profile_switched_fmt, target?.name ?: "ESP32 Adapter"),
                        FeedbackTone.INFO,
                    )
                )
            }
        }
    }

    fun saveProfile(profile: EspProfileEntity, activate: Boolean) {
        viewModelScope.launch {
            repository.saveProfile(profile, activate = activate)
            _uiState.update {
                it.copy(
                    feedback = FeedbackBanner(
                        message = if (profile.id == 0L) {
                            str(R.string.msg_profile_created_fmt, profile.name)
                        } else {
                            str(R.string.msg_profile_updated_fmt, profile.name)
                        },
                        tone = FeedbackTone.SUCCESS,
                    )
                )
            }
        }
    }

    fun duplicateProfile(profile: EspProfileEntity) {
        viewModelScope.launch {
            repository.duplicateProfile(profile)
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_profile_duplicated_fmt, profile.name), FeedbackTone.INFO))
            }
        }
    }

    fun deleteProfile(profile: EspProfileEntity) {
        viewModelScope.launch {
            repository.deleteProfile(profile, _uiState.value.profiles)
            _uiState.update {
                it.copy(feedback = FeedbackBanner(str(R.string.msg_profile_deleted_fmt, profile.name), FeedbackTone.INFO))
            }
        }
    }

    private fun postRebootingSetting(
        profile: EspProfileEntity,
        payload: Map<String, Any>,
        successLabel: String,
    ) {
        viewModelScope.launch {
            runManagedAction(
                profile = profile,
                onSuccess = { resp, durationMs, viaLan ->
                    _uiState.update {
                        it.copy(
                            feedback = FeedbackBanner(
                                message = formatSyncSuccess(successLabel, durationMs, viaLan),
                                tone = if (resp.ok) FeedbackTone.SUCCESS else FeedbackTone.ERROR,
                                detail = resp.msg,
                            )
                        )
                    }
                },
            ) { client, baseUrl, _ ->
                apiClient.postSettings(profile, baseUrl, client, payload)
            }
        }
    }

    private suspend fun <T> runManagedAction(
        profile: EspProfileEntity,
        onSuccess: suspend (T, Long, Boolean) -> Unit,
        block: suspend (client: okhttp3.OkHttpClient, baseUrl: String, viaLan: Boolean) -> T,
    ) {
        if (_uiState.value.liveMonitorActive) {
            stopLiveMonitorInternal(silent = true)
        }
        _uiState.update { it.copy(isBusy = true, feedback = null) }
        try {
            val result = burstSyncManager.runBurst(
                profile = profile,
                onPhaseChange = { phase -> _uiState.update { it.copy(burstPhase = phase) } },
                block = block,
            )
            onSuccess(result.value, result.durationMs, result.viaLan)
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(
                    feedback = FeedbackBanner(
                        message = t.message ?: str(R.string.msg_sync_failed),
                        tone = FeedbackTone.ERROR,
                    )
                )
            }
        } finally {
            _uiState.update { it.copy(isBusy = false, burstPhase = BurstSyncPhase.IDLE) }
        }
    }

    private fun formatSyncSuccess(label: String, durationMs: Long, viaLan: Boolean): String {
        val sec = String.format(Locale.getDefault(), "%.1f", durationMs / 1000.0)
        return if (viaLan) {
            str(R.string.msg_sync_via_lan_fmt, label, sec)
        } else {
            str(R.string.msg_sync_via_burst_fmt, label, sec)
        }
    }

    override fun onCleared() {
        livePollJob?.cancel()
        runCatching { liveSession?.close() }
        super.onCleared()
    }
}
