package com.avenox.adimsayar.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_checkpoint")
data class SensorCheckpointEntity(
    @PrimaryKey val id: Int = 1,
    val lastSensorTotal: Long = -1L,
    val lastSensorDate: String = "",
    val lastBootCount: Int = -1
)
