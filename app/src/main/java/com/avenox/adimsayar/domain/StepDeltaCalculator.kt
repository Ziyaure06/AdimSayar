package com.avenox.adimsayar.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SensorCheckpoint(
    val lastSensorTotal: Long,
    val lastSensorDate: String,
    val lastBootCount: Int = -1,
    val lastEventElapsedMs: Long = -1L
)

data class StepDeltaResult(
    val deltaSteps: Int,
    val newCheckpoint: SensorCheckpoint,
    val isNewDay: Boolean,
    val wasRebootOrReset: Boolean
)

object StepDeltaCalculator {
    private const val MAX_SINGLE_DELTA = 25_000L
    private const val MAX_REBOOT_DELTA = 5_000L

    fun calculate(
        currentSensorTotal: Long,
        todayDate: String,
        previous: SensorCheckpoint,
        currentBootCount: Int = -1,
        currentElapsedMs: Long = -1L
    ): StepDeltaResult {
        val bootCountChanged = previous.lastBootCount >= 0 && currentBootCount >= 0 &&
            currentBootCount != previous.lastBootCount
        val isZeroBlip = currentSensorTotal == 0L && (
            previous.lastSensorTotal < 0L || (previous.lastSensorTotal > 0L && !bootCountChanged)
        )
        if (currentSensorTotal < 0L || isZeroBlip) {
            return StepDeltaResult(0, previous, isNewDay = false, wasRebootOrReset = false)
        }

        val checkpoint = SensorCheckpoint(currentSensorTotal, todayDate, currentBootCount, currentElapsedMs)
        if (previous.lastSensorTotal < 0L || previous.lastSensorDate.isBlank()) {
            return StepDeltaResult(0, checkpoint, isNewDay = true, wasRebootOrReset = false)
        }

        val wasRebootOrReset = bootCountChanged ||
            (currentSensorTotal > 0L && currentSensorTotal < previous.lastSensorTotal)
        val dayGap = ChronoUnit.DAYS.between(
            LocalDate.parse(previous.lastSensorDate),
            LocalDate.parse(todayDate)
        )
        val rawDelta = when {
            dayGap > 1 -> 0L
            wasRebootOrReset && currentSensorTotal > MAX_REBOOT_DELTA -> 0L
            wasRebootOrReset -> currentSensorTotal
            else -> currentSensorTotal - previous.lastSensorTotal
        }
        val exceedsPhysicalRate = !bootCountChanged && previous.lastEventElapsedMs >= 0L &&
            currentElapsedMs > previous.lastEventElapsedMs &&
            rawDelta > ((currentElapsedMs - previous.lastEventElapsedMs) / 1000.0 * 6.0 + 30.0).toLong()

        return StepDeltaResult(
            deltaSteps = if (exceedsPhysicalRate || rawDelta > MAX_SINGLE_DELTA) 0 else rawDelta.toInt(),
            newCheckpoint = checkpoint,
            isNewDay = todayDate != previous.lastSensorDate,
            wasRebootOrReset = wasRebootOrReset
        )
    }
}
