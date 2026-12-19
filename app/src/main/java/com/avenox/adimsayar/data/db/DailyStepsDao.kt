package com.avenox.adimsayar.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStepsDao {
    @Query("SELECT * FROM daily_steps WHERE date = :date")
    fun observeByDate(date: String): Flow<DailyStepsEntity?>

    @Query("SELECT * FROM daily_steps WHERE date >= :startDate ORDER BY date ASC")
    fun observeSince(startDate: String): Flow<List<DailyStepsEntity>>

    @Query("SELECT * FROM daily_steps WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<DailyStepsEntity>>

    @Query("SELECT * FROM daily_steps WHERE date = :date")
    suspend fun getByDate(date: String): DailyStepsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyStepsEntity)

    @Query("UPDATE daily_steps SET goal = :goal, updatedAtMillis = :updatedAtMillis WHERE date = :date")
    suspend fun updateGoal(date: String, goal: Int, updatedAtMillis: Long)
}
