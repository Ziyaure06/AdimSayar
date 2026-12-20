package com.avenox.adimsayar.ui

import com.avenox.adimsayar.data.prefs.Gender
import com.avenox.adimsayar.data.prefs.StepSensitivity
import com.avenox.adimsayar.data.prefs.StepSourceMode
import com.avenox.adimsayar.data.prefs.ThemeMode
import com.avenox.adimsayar.domain.DailyStepSummary
import com.avenox.adimsayar.domain.HistoryRange
import com.avenox.adimsayar.domain.HistoryStats
import com.avenox.adimsayar.domain.HourlyStepSummary
import com.avenox.adimsayar.sensor.ActiveSensorType
import com.avenox.adimsayar.sensor.SensorCapabilities

data class MainUiState(
    val todayDate: String = "",
    val todaySteps: Int = 0,
    val dailyGoal: Int = 8000,
    val progress: Float = 0f,
    val overGoalProgress: Float = 0f,
    val completedLaps: Int = 0,
    val distanceKm: Double = 0.0,
    val caloriesKcal: Int = 0,
    val currentStreak: Int = 0,
    val weightKg: Int = 70,
    val heightCm: Int = 168,
    val age: Int = 35,
    val gender: Gender = Gender.FEMALE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trackingEnabled: Boolean = true,
    val hasActivityPermission: Boolean = true,
    val activeSensorType: ActiveSensorType = ActiveSensorType.NONE,
    val selectedRange: HistoryRange = HistoryRange.WEEK,
    val selectedDayOffset: Int = 0,
    val selectedDayDate: String = "",
    val hourlySteps: List<HourlyStepSummary> = emptyList(),
    val selectedWeekOffset: Int = 0,
    val weekStartDate: String = "",
    val weekEndDate: String = "",
    val historyDays: List<DailyStepSummary> = emptyList(),
    val historyStats: HistoryStats = HistoryStats(0L, 0, 0, 0, 0),
    val shouldCelebrateGoal: Boolean = false,
    val isLoaded: Boolean = false,
    val sensitivity: StepSensitivity = StepSensitivity.MEDIUM,
    val stepSourceMode: StepSourceMode = StepSourceMode.AUTO,
    val keepCpuAwakeInAccelMode: Boolean = false,
    val sensorCapabilities: SensorCapabilities = SensorCapabilities()
)
