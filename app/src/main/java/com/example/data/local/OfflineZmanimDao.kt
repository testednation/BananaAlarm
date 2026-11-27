package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.model.OfflineZmanimEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineZmanimDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<OfflineZmanimEntity>)

    @Query(
        "SELECT * FROM offline_zmanim WHERE providerId = :providerId AND dateIso = :dateIso " +
            "AND latKey = :latKey AND lonKey = :lonKey LIMIT 1"
    )
    suspend fun findByProviderAndDate(
        providerId: String,
        dateIso: String,
        latKey: String,
        lonKey: String
    ): OfflineZmanimEntity?

    @Query(
        "SELECT * FROM offline_zmanim WHERE dateIso = :dateIso " +
            "AND latKey = :latKey AND lonKey = :lonKey ORDER BY downloadedAtMillis DESC LIMIT 1"
    )
    suspend fun findAnyProviderByDate(
        dateIso: String,
        latKey: String,
        lonKey: String
    ): OfflineZmanimEntity?

    @Query("SELECT * FROM offline_zmanim WHERE latKey = :latKey AND lonKey = :lonKey ORDER BY dateIso ASC")
    fun observeForLocation(latKey: String, lonKey: String): Flow<List<OfflineZmanimEntity>>

    @Query("DELETE FROM offline_zmanim WHERE providerId = :providerId AND latKey = :latKey AND lonKey = :lonKey")
    suspend fun clearForProviderAndLocation(providerId: String, latKey: String, lonKey: String)
}
