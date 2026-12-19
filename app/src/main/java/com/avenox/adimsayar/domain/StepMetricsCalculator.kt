package com.avenox.adimsayar.domain

import com.avenox.adimsayar.data.prefs.Gender
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

object StepMetricsCalculator {
    fun estimateStrideMeters(heightCm: Int, gender: Gender): Double {
        val h = heightCm.coerceIn(120, 220)
        val factor = when (gender) {
            Gender.FEMALE -> 0.413
            Gender.MALE -> 0.415
        }
        return (h * factor) / 100.0
    }

    fun distanceKm(steps: Int, heightCm: Int = 168, gender: Gender = Gender.FEMALE): Double {
        if (steps <= 0) return 0.0
        return (steps * estimateStrideMeters(heightCm, gender)) / 1000.0
    }

    fun caloriesKcal(
        steps: Int,
        weightKg: Int,
        heightCm: Int = 168,
        age: Int = 35,
        gender: Gender = Gender.FEMALE
    ): Int {
        if (steps <= 0) return 0
        val w = weightKg.coerceIn(30, 200).toDouble()
        val h = heightCm.coerceIn(120, 220).toDouble()
        val a = age.coerceIn(10, 100).toDouble()
        val bmr = when (gender) {
            Gender.MALE -> 10.0 * w + 6.25 * h - 5.0 * a + 5.0
            Gender.FEMALE -> 10.0 * w + 6.25 * h - 5.0 * a - 161.0
        }
        val bmrPerHour = maxOf(bmr, 800.0) / 24.0
        val km = distanceKm(steps, heightCm, gender)
        val hours = km / 4.8
        return (3.5 * bmrPerHour * hours).roundToInt().coerceAtLeast(0)
    }

    fun progress(steps: Int, goal: Int): Float {
        if (goal <= 0) return 0f
        return (steps.toFloat() / goal).coerceIn(0f, 1f)
    }

    fun overGoalProgress(steps: Int, goal: Int): Float {
        if (goal <= 0 || steps <= goal) return 0f
        val extra = steps - goal
        val rem = extra % goal
        val lapSteps = if (rem == 0) goal else rem
        return (lapSteps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }

    fun completedLaps(steps: Int, goal: Int): Int =
        if (goal <= 0 || steps <= 0) 0 else steps / goal

    fun weekBounds(today: LocalDate, weekOffset: Int): Pair<LocalDate, LocalDate> {
        val monday = today.plusWeeks(weekOffset.coerceAtMost(0).toLong())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday to monday.plusDays(6)
    }

    fun calculateStreak(orderedAscDays: List<DailyStepSummary>, todayDate: String): Int {
        val latestIndex = orderedAscDays.indexOfLast { it.date <= todayDate }
        if (latestIndex < 0) return 0

        val today = LocalDate.parse(todayDate)
        val latest = orderedAscDays[latestIndex]
        val reachedToday = latest.date == todayDate && latest.steps >= latest.goal
        var expectedDate = if (reachedToday) today else today.minusDays(1)
        var streak = 0

        for (index in latestIndex downTo 0) {
            val day = orderedAscDays[index]
            if (!reachedToday && day.date == todayDate) continue
            if (day.date != expectedDate.toString() || day.steps < day.goal) break
            streak++
            expectedDate = expectedDate.minusDays(1)
        }

        return streak
    }

    fun calculateHistoryStats(orderedAscDays: List<DailyStepSummary>, todayDate: String): HistoryStats {
        if (orderedAscDays.isEmpty()) return HistoryStats(0L, 0, 0, 0, 0)

        val totalSteps = orderedAscDays.sumOf { it.steps.toLong() }
        return HistoryStats(
            totalSteps = totalSteps,
            averageSteps = (totalSteps.toDouble() / orderedAscDays.size).roundToInt(),
            bestDaySteps = orderedAscDays.maxOf { it.steps },
            goalReachedDays = orderedAscDays.count { it.steps >= it.goal },
            currentStreak = calculateStreak(orderedAscDays, todayDate)
        )
    }
}
