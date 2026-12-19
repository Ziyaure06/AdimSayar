package com.avenox.adimsayar.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SensorCheckpoint(
    val lastSensorTotal: Long,
    val lastSensorDate: String,
    val lastBootCount: Int = -1
)

data class StepDeltaResult(
    val deltaSteps: Int,
    val newCheckpoint: SensorCheckpoint,
    val isNewDay: Boolean,
    val wasRebootOrReset: Boolean
)

object StepDeltaCalculator {
    private const val MAX_SINGLE_DELTA = 25_000L

    fun calculate(
        currentSensorTotal: Long,
        todayDate: String,
        previous: SensorCheckpoint,
        currentBootCount: Int = -1
    ): StepDeltaResult {
        if (currentSensorTotal < 0L) {
            return StepDeltaResult(0, previous, isNewDay = false, wasRebootOrReset = false)
        }

        val checkpoint = SensorCheckpoint(currentSensorTotal, todayDate, currentBootCount)
        if (previous.lastSensorTotal < 0L || previous.lastSensorDate.isBlank()) {
            return StepDeltaResult(0, checkpoint, isNewDay = true, wasRebootOrReset = false)
        }

        val bootCountChanged = previous.lastBootCount >= 0 && currentBootCount >= 0 &&
            currentBootCount != previous.lastBootCount
        val wasRebootOrReset = bootCountChanged || currentSensorTotal < previous.lastSensorTotal
        val dayGap = ChronoUnit.DAYS.between(
            LocalDate.parse(previous.lastSensorDate),
            LocalDate.parse(todayDate)
        )
        val rawDelta = when {
            dayGap > 1 -> 0L
            wasRebootOrReset -> currentSensorTotal
            else -> currentSensorTotal - previous.lastSensorTotal
        }

        return StepDeltaResult(
            deltaSteps = if (rawDelta > MAX_SINGLE_DELTA) 0 else rawDelta.toInt(),
            newCheckpoint = checkpoint,
            isNewDay = todayDate != previous.lastSensorDate,
            wasRebootOrReset = wasRebootOrReset
        )
    }
}
