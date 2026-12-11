package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EspProfileDao {
    @Query("SELECT * FROM esp_profiles ORDER BY isActive DESC, id ASC")
    fun observeAllProfiles(): Flow<List<EspProfileEntity>>

    @Query("SELECT * FROM esp_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<EspProfileEntity?>

    @Query("SELECT COUNT(*) FROM esp_profiles")
    suspend fun getProfileCount(): Int

    @Query("SELECT * FROM esp_profiles")
    suspend fun getAllOnce(): List<EspProfileEntity>

    @Query("SELECT * FROM esp_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): EspProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: EspProfileEntity): Long

    @Update
    suspend fun update(profile: EspProfileEntity)

    @Query("UPDATE esp_profiles SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE esp_profiles SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    @Transaction
    suspend fun setActiveProfile(id: Long) {
        clearActiveFlags()
        markActive(id)
    }

    @Query("DELETE FROM esp_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        UPDATE esp_profiles
        SET lastStatusJson = :statusJson,
            lastSyncEpochMs = :syncEpochMs,
            lastSyncDurationMs = :durationMs,
            lastSyncViaLan = :viaLan
        WHERE id = :id
        """
    )
    suspend fun updateSyncSnapshot(
        id: Long,
        statusJson: String,
        syncEpochMs: Long,
        durationMs: Long,
        viaLan: Boolean,
    )

    @Query("UPDATE esp_profiles SET lastUsbLogJson = :usbLogJson WHERE id = :id")
    suspend fun updateUsbLog(id: Long, usbLogJson: String)
}
