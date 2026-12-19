package com.avenox.adimsayar.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HourlyStepsDao {
    @Query("SELECT * FROM hourly_steps WHERE date = :date ORDER BY hour ASC")
    fun observeByDate(date: String): Flow<List<HourlyStepsEntity>>

    @Query("SELECT * FROM hourly_steps WHERE date = :date ORDER BY hour ASC")
    suspend fun getAllByDate(date: String): List<HourlyStepsEntity>

    @Query("SELECT * FROM hourly_steps WHERE date = :date AND hour = :hour LIMIT 1")
    suspend fun getByDateAndHour(date: String, hour: Int): HourlyStepsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HourlyStepsEntity)
}
