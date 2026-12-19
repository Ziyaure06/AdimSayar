package com.avenox.adimsayar.domain

enum class HistoryRange { DAILY, WEEK, MONTH_30 }

data class HourlyStepSummary(val hour: Int, val steps: Int)

data class DailyStepSummary(
    val date: String,
    val steps: Int,
    val goal: Int,
    val distanceKm: Double,
    val caloriesKcal: Int,
    val progress: Float
)

data class HistoryStats(
    val totalSteps: Long,
    val averageSteps: Int,
    val bestDaySteps: Int,
    val goalReachedDays: Int,
    val currentStreak: Int
)
