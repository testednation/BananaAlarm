package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.model.CustomRingtoneEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomRingtoneDao {

    @Query("SELECT * FROM custom_ringtones ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<CustomRingtoneEntity>>

    @Query("SELECT * FROM custom_ringtones WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): CustomRingtoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ringtone: CustomRingtoneEntity)

    @Delete
    suspend fun delete(ringtone: CustomRingtoneEntity)
}
