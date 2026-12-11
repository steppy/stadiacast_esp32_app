package com.example.data.local

import com.example.data.model.StadiacastStatus
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class EspProfileRepository(
    private val dao: EspProfileDao,
    val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    private val passphraseCipher: PassphraseCipher = AndroidKeystorePassphraseCipher(),
) {
    private val statusAdapter = moshi.adapter(StadiacastStatus::class.java)

    val profiles: Flow<List<EspProfileEntity>> = dao.observeAllProfiles()
        .map { list -> list.map { it.withDecryptedPassphrase() } }

    val activeProfile: Flow<EspProfileEntity?> = dao.observeActiveProfile()
        .map { it?.withDecryptedPassphrase() }

    suspend fun ensureSeeded() {
        if (dao.getProfileCount() == 0) {
            dao.insert(
                EspProfileEntity(
                    name = "StadiaCast ESP32 Adapter",
                    apSsid = "STADIA_ESP32",
                    apPassphrase = "stadiacast",
                    baseUrl = "http://192.168.4.1",
                    isActive = true,
                ).withEncryptedPassphrase()
            )
            return
        }

        // Migrate any pre-existing plaintext passphrases to Keystore-encrypted storage
        dao.getAllOnce().forEach { stored ->
            if (stored.apPassphrase.isNotEmpty() && !stored.apPassphrase.startsWith(PassphraseCipher.ENC_PREFIX)) {
                dao.update(stored.withEncryptedPassphrase())
            }
        }
    }

    suspend fun saveProfile(profile: EspProfileEntity, activate: Boolean = false): Long {
        val encrypted = profile.withEncryptedPassphrase()
        val id = if (profile.id == 0L) {
            dao.insert(encrypted.copy(isActive = activate))
        } else {
            dao.update(encrypted)
            profile.id
        }
        if (activate) {
            dao.setActiveProfile(id)
        }
        return id
    }

    suspend fun setActiveProfile(id: Long) {
        dao.setActiveProfile(id)
    }

    suspend fun duplicateProfile(profile: EspProfileEntity): Long {
        val copy = profile.copy(
            id = 0,
            name = "${profile.name} (2)",
            isActive = false,
            lastStatusJson = null,
            lastUsbLogJson = null,
            lastSyncEpochMs = null,
            lastSyncDurationMs = null,
            lastSyncViaLan = false,
        ).withEncryptedPassphrase()
        return dao.insert(copy)
    }

    suspend fun deleteProfile(profile: EspProfileEntity, remainingProfiles: List<EspProfileEntity>) {
        dao.deleteById(profile.id)
        if (profile.isActive) {
            val fallback = remainingProfiles.firstOrNull { it.id != profile.id }
            if (fallback != null) {
                dao.setActiveProfile(fallback.id)
            } else {
                ensureSeeded()
            }
        }
    }

    suspend fun saveStatusSnapshot(
        profileId: Long,
        status: StadiacastStatus,
        rawJson: String,
        durationMs: Long,
        viaLan: Boolean,
    ) {
        val normalizedJson = runCatching { statusAdapter.toJson(status) }.getOrDefault(rawJson)
        dao.updateSyncSnapshot(
            id = profileId,
            statusJson = normalizedJson,
            syncEpochMs = System.currentTimeMillis(),
            durationMs = durationMs,
            viaLan = viaLan,
        )
    }

    suspend fun saveUsbLog(profileId: Long, rawLog: String) {
        dao.updateUsbLog(profileId, rawLog)
    }

    suspend fun getProfileById(profileId: Long): EspProfileEntity? =
        dao.getById(profileId)?.withDecryptedPassphrase()

    suspend fun updateSoftApCredentials(
        profileId: Long,
        newSsid: String,
        newPassphrase: String?,
    ): EspProfileEntity? {
        val existing = dao.getById(profileId)?.withDecryptedPassphrase() ?: return null
        val updatedPlain = existing.copy(
            apSsid = newSsid.ifBlank { existing.apSsid },
            apPassphrase = if (!newPassphrase.isNullOrBlank()) newPassphrase else existing.apPassphrase,
        )
        dao.update(updatedPlain.withEncryptedPassphrase())
        return updatedPlain
    }

    suspend fun updateTargetCredentials(
        profileId: Long,
        targetSsid: String,
        targetPassphrase: String,
        targetBssid: String,
        lanUrl: String,
    ) {
        val existing = dao.getById(profileId) ?: return
        val updatedPlain = existing.copy(
            apSsid = targetSsid.trim().ifBlank { "STADIA_ESP32" },
            apPassphrase = targetPassphrase,
            apBssid = targetBssid.trim(),
            lanUrl = lanUrl.trim(),
        )
        dao.update(updatedPlain.withEncryptedPassphrase())
    }

    fun parseCachedStatus(json: String?): StadiacastStatus? {
        if (json.isNullOrBlank()) return null
        return runCatching { statusAdapter.fromJson(json) }.getOrNull()
    }

    private fun EspProfileEntity.withEncryptedPassphrase(): EspProfileEntity =
        copy(apPassphrase = passphraseCipher.encrypt(apPassphrase))

    private fun EspProfileEntity.withDecryptedPassphrase(): EspProfileEntity =
        copy(apPassphrase = passphraseCipher.decrypt(apPassphrase))
}
