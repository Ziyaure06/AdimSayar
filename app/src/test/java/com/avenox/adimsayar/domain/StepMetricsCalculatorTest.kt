package com.avenox.adimsayar.domain

import com.avenox.adimsayar.data.prefs.Gender
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StepMetricsCalculatorTest {
    private val today = "2026-12-19"

    @Test
    fun strideAndDistanceUseHeightAndGender() {
        assertEquals(0.69384, StepMetricsCalculator.estimateStrideMeters(168, Gender.FEMALE), 0.000001)
        assertEquals(0.69720, StepMetricsCalculator.estimateStrideMeters(168, Gender.MALE), 0.000001)
        assertEquals(6.9384, StepMetricsCalculator.distanceKm(10_000), 0.000001)
        assertEquals(6.9720, StepMetricsCalculator.distanceKm(10_000, 168, Gender.MALE), 0.000001)
    }

    @Test
    fun distanceClampsHeight() {
        assertEquals(0.4956, StepMetricsCalculator.distanceKm(1_000, 0), 0.000001)
        assertEquals(0.9086, StepMetricsCalculator.distanceKm(1_000, 250), 0.000001)
    }

    @Test
    fun caloriesUseGenderSpecificBmrAndWalkingMet() {
        assertEquals(298, StepMetricsCalculator.caloriesKcal(10_000, 70))
        assertEquals(335, StepMetricsCalculator.caloriesKcal(10_000, 70, 168, 35, Gender.MALE))
        assertEquals(149, StepMetricsCalculator.caloriesKcal(5_000, 70))
    }

    @Test
    fun caloriesDecreaseWithAgeAndIncreaseWithWeight() {
        assertEquals(309, StepMetricsCalculator.caloriesKcal(10_000, 70, age = 25))
        assertEquals(266, StepMetricsCalculator.caloriesKcal(10_000, 70, age = 65))
        assertEquals(266, StepMetricsCalculator.caloriesKcal(10_000, 55))
        assertEquals(330, StepMetricsCalculator.caloriesKcal(10_000, 85))
    }

    @Test
    fun caloriesClampProfileInputsAndApplyBmrFloor() {
        assertEquals(120, StepMetricsCalculator.caloriesKcal(10_000, 1, 100, 120))
        assertEquals(924, StepMetricsCalculator.caloriesKcal(10_000, 210, 250, 1, Gender.MALE))
    }

    @Test
    fun nonPositiveStepsReturnZeroDistanceAndCalories() {
        assertEquals(0.0, StepMetricsCalculator.distanceKm(0), 0.0)
        assertEquals(0.0, StepMetricsCalculator.distanceKm(-1), 0.0)
        assertEquals(0, StepMetricsCalculator.caloriesKcal(0, 70))
        assertEquals(0, StepMetricsCalculator.caloriesKcal(-1, 70))
    }

    @Test
    fun progressClampsAndHandlesInvalidGoals() {
        assertEquals(0.25f, StepMetricsCalculator.progress(2_500, 10_000), 0f)
        assertEquals(1f, StepMetricsCalculator.progress(10_000, 10_000), 0f)
        assertEquals(1f, StepMetricsCalculator.progress(12_000, 10_000), 0f)
        assertEquals(0f, StepMetricsCalculator.progress(-1, 10_000), 0f)
        assertEquals(0f, StepMetricsCalculator.progress(2_500, 0), 0f)
        assertEquals(0f, StepMetricsCalculator.progress(2_500, -1), 0f)
    }

    @Test
    fun overGoalProgressTracksTheCurrentExtraLap() {
        assertEquals(0f, StepMetricsCalculator.overGoalProgress(9_999, 10_000), 0f)
        assertEquals(0f, StepMetricsCalculator.overGoalProgress(10_000, 10_000), 0f)
        assertEquals(0.35f, StepMetricsCalculator.overGoalProgress(13_500, 10_000), 0f)
        assertEquals(1f, StepMetricsCalculator.overGoalProgress(20_000, 10_000), 0f)
        assertEquals(0.4f, StepMetricsCalculator.overGoalProgress(24_000, 10_000), 0f)
        assertEquals(0f, StepMetricsCalculator.overGoalProgress(24_000, 0), 0f)
    }

    @Test
    fun completedLapsCountsWholeGoalsAndHandlesInvalidInputs() {
        assertEquals(0, StepMetricsCalculator.completedLaps(9_999, 10_000))
        assertEquals(1, StepMetricsCalculator.completedLaps(10_000, 10_000))
        assertEquals(1, StepMetricsCalculator.completedLaps(13_500, 10_000))
        assertEquals(2, StepMetricsCalculator.completedLaps(20_000, 10_000))
        assertEquals(2, StepMetricsCalculator.completedLaps(24_000, 10_000))
        assertEquals(0, StepMetricsCalculator.completedLaps(24_000, 0))
        assertEquals(0, StepMetricsCalculator.completedLaps(-1, 10_000))
    }

    @Test
    fun weekBoundsStartsMondayAndClampsFutureOffsets() {
        val date = LocalDate.parse(today)
        val currentWeek = LocalDate.parse("2026-12-14") to LocalDate.parse("2026-12-20")
        val previousWeek = LocalDate.parse("2026-12-07") to LocalDate.parse("2026-12-13")

        assertEquals(currentWeek, StepMetricsCalculator.weekBounds(date, 0))
        assertEquals(previousWeek, StepMetricsCalculator.weekBounds(date, -1))
        assertEquals(currentWeek, StepMetricsCalculator.weekBounds(date, 1))
    }

    @Test
    fun streakIncludesTodayWhenGoalIsReached() {
        val days = listOf(day("2026-12-18", 12_000), day(today, 10_000))

        assertEquals(2, StepMetricsCalculator.calculateStreak(days, today))
    }

    @Test
    fun streakEndsYesterdayWhenTodayIsIncompleteOrMissing() {
        val completedDays = listOf(day("2026-12-17", 10_000), day("2026-12-18", 11_000))

        assertEquals(2, StepMetricsCalculator.calculateStreak(completedDays, today))
        assertEquals(2, StepMetricsCalculator.calculateStreak(completedDays + day(today, 100), today))
    }

    @Test
    fun streakStopsAtAnUnmetGoal() {
        val days = listOf(day("2026-12-17", 12_000), day("2026-12-18", 9_999), day(today, 10_000))

        assertEquals(1, StepMetricsCalculator.calculateStreak(days, today))
        assertEquals(0, StepMetricsCalculator.calculateStreak(days.dropLast(1), today))
    }

    @Test
    fun streakStopsAtMissingDatesAndIgnoresFutureDates() {
        val days = listOf(day("2026-12-16", 12_000), day("2026-12-18", 10_000))
        val futureDay = day("2026-12-20", 11_000)

        assertEquals(1, StepMetricsCalculator.calculateStreak(days + futureDay, today))
        assertEquals(0, StepMetricsCalculator.calculateStreak(days.take(1), today))
        assertEquals(0, StepMetricsCalculator.calculateStreak(listOf(futureDay), today))
    }

    @Test
    fun streakContinuesAcrossMonthAndYearBoundaries() {
        val days = listOf(day("2025-12-31", 10_000), day("2026-01-01", 11_000))

        assertEquals(2, StepMetricsCalculator.calculateStreak(days, "2026-01-01"))
    }

    @Test
    fun emptyHistoryReturnsZeroStats() {
        assertEquals(
            HistoryStats(0L, 0, 0, 0, 0),
            StepMetricsCalculator.calculateHistoryStats(emptyList(), today)
        )
    }

    @Test
    fun populatedHistoryUsesEachDaysGoalAndRoundsAverage() {
        val days = listOf(
            day("2026-12-17", 5_000),
            day("2026-12-18", 8_000, goal = 8_000),
            day(today, 12_001)
        )

        assertEquals(
            HistoryStats(25_001L, 8_334, 12_001, 2, 2),
            StepMetricsCalculator.calculateHistoryStats(days, today)
        )
    }

    @Test
    fun historyTotalCanExceedIntRange() {
        val days = listOf(day("2026-12-18", Int.MAX_VALUE), day(today, Int.MAX_VALUE))

        assertEquals(
            HistoryStats(2L * Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE, 2, 2),
            StepMetricsCalculator.calculateHistoryStats(days, today)
        )
    }

    private fun day(date: String, steps: Int, goal: Int = 10_000) =
        DailyStepSummary(date, steps, goal, distanceKm = 0.0, caloriesKcal = 0, progress = 0f)
}
