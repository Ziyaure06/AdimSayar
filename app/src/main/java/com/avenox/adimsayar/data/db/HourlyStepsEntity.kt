package com.avenox.adimsayar.data.db

import androidx.room.Entity

@Entity(tableName = "hourly_steps", primaryKeys = ["date", "hour"])
data class HourlyStepsEntity(val date: String, val hour: Int, val steps: Int)
