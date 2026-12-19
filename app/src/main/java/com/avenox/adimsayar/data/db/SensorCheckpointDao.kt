package com.avenox.adimsayar.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface SensorCheckpointDao {
    @Query("SELECT * FROM sensor_checkpoint WHERE id = 1")
    suspend fun get(): SensorCheckpointEntity?

    @Upsert
    suspend fun upsert(entity: SensorCheckpointEntity)

    @Query("DELETE FROM sensor_checkpoint")
    suspend fun clear()
}
