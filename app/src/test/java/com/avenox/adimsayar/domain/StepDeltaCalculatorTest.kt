package com.avenox.adimsayar.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StepDeltaCalculatorTest {
    private val yesterday = "2026-12-18"
    private val today = "2026-12-19"

    @Test
    fun firstReadingInitializesBaseline() {
        val previous = SensorCheckpoint(-1, today)

        assertReading(500, previous, 0, isNewDay = true)
    }

    @Test
    fun blankCheckpointDateInitializesBaseline() {
        assertReading(500, SensorCheckpoint(800, " "), 0, isNewDay = true)
    }

    @Test
    fun normalIncrementCountsDifference() {
        assertReading(530, SensorCheckpoint(500, today), 30)
    }

    @Test
    fun sameSensorValueAddsNoSteps() {
        assertReading(500, SensorCheckpoint(500, today), 0)
    }

    @Test
    fun rebootCountsStepsSinceReset() {
        assertReading(12, SensorCheckpoint(500, today), 12, wasRebootOrReset = true)
    }

    @Test
    fun bootCountChangeDetectsRebootEvenWhenTotalHasIncreased() {
        assertReading(
            530, SensorCheckpoint(500, today, lastBootCount = 10), 530,
            wasRebootOrReset = true, currentBootCount = 11
        )
    }

    @Test
    fun unknownPreviousBootCountDoesNotSignalReboot() {
        assertReading(530, SensorCheckpoint(500, today), 30, currentBootCount = 11)
    }

    @Test
    fun midnightRolloverRetainsSensorDifference() {
        assertReading(530, SensorCheckpoint(500, yesterday), 30, isNewDay = true)
    }

    @Test
    fun rebootAcrossMidnightSetsBothFlags() {
        assertReading(
            12, SensorCheckpoint(500, yesterday), 12,
            isNewDay = true, wasRebootOrReset = true
        )
    }

    @Test
    fun multiDayGapRebaselinesEvenAfterReboot() {
        val priorDate = "2026-12-17"
        val previous = SensorCheckpoint(500, priorDate, lastBootCount = 10)
        assertReading(530, previous, 0, isNewDay = true, currentBootCount = 10)
        assertReading(
            530, previous, 0, isNewDay = true,
            wasRebootOrReset = true, currentBootCount = 11
        )
    }

    @Test
    fun negativeReadingLeavesCheckpointAndFlagsUnchanged() {
        val previous = SensorCheckpoint(500, yesterday)

        assertEquals(
            StepDeltaResult(0, previous, isNewDay = false, wasRebootOrReset = false),
            StepDeltaCalculator.calculate(-1, today, previous)
        )
    }

    @Test
    fun spikesAreDroppedAndNextReadingUsesTheNewBaseline() {
        val previous = SensorCheckpoint(500, today)
        val spike = StepDeltaCalculator.calculate(25_501, today, previous)
        assertEquals(StepDeltaResult(0, SensorCheckpoint(25_501, today), false, false), spike)
        assertReading(25_502, spike.newCheckpoint, 1)
        assertReading(
            25_001, SensorCheckpoint(Long.MAX_VALUE, today), 0,
            wasRebootOrReset = true
        )
    }

    @Test
    fun deltaExactlyAtSanityCapIsCounted() {
        assertReading(25_500, SensorCheckpoint(500, today), 25_000)
    }

    private fun assertReading(
        sensorTotal: Long,
        previous: SensorCheckpoint,
        delta: Int,
        isNewDay: Boolean = false,
        wasRebootOrReset: Boolean = false,
        currentBootCount: Int = -1
    ) {
        assertEquals(
            StepDeltaResult(
                delta, SensorCheckpoint(sensorTotal, today, currentBootCount), isNewDay, wasRebootOrReset
            ),
            StepDeltaCalculator.calculate(sensorTotal, today, previous, currentBootCount)
        )
    }
}
