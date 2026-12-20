package com.avenox.adimsayar.data

import android.os.SystemClock
import androidx.room.withTransaction
import com.avenox.adimsayar.data.db.AdimSayarDatabase
import com.avenox.adimsayar.data.db.DailyStepsEntity
import com.avenox.adimsayar.data.db.HourlyStepsEntity
import com.avenox.adimsayar.data.db.SensorCheckpointEntity
import com.avenox.adimsayar.data.prefs.Gender
import com.avenox.adimsayar.data.prefs.PreferencesRepository
import com.avenox.adimsayar.data.prefs.StepSourceMode
import com.avenox.adimsayar.data.prefs.ThemeMode
import com.avenox.adimsayar.data.prefs.UserPreferences
import com.avenox.adimsayar.domain.DailyStepSummary
import com.avenox.adimsayar.domain.HistoryRange
import com.avenox.adimsayar.domain.HourlyStepSummary
import com.avenox.adimsayar.domain.SensorCheckpoint
import com.avenox.adimsayar.domain.StepDeltaCalculator
import com.avenox.adimsayar.domain.StepMetricsCalculator
import com.avenox.adimsayar.widget.StepWidgetUpdater
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class StepRepository(
    private val database: AdimSayarDatabase,
    private val preferencesRepository: PreferencesRepository,
    private val widgetUpdater: StepWidgetUpdater,
    private val bootCountProvider: () -> Int,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val hourProvider: () -> Int = { LocalTime.now().hour },
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private val writes = Mutex()
    private val dailyStepsDao = database.dailyStepsDao()
    private val hourlyStepsDao = database.hourlyStepsDao()
    private val sensorCheckpointDao = database.sensorCheckpointDao()

    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferencesFlow

    suspend fun ensureTodayRow(): DailyStepsEntity = writes.withLock {
        val date = dateProvider().toString()
        ensureRow(date, preferencesRepository.getSnapshot().dailyGoal)
    }

    suspend fun getTodaySnapshot(): Pair<Int, Int> = writes.withLock {
        val steps = dailyStepsDao.getByDate(dateProvider().toString())?.steps ?: 0
        steps to preferencesRepository.getSnapshotStrict().dailyGoal
    }

    suspend fun recordSensorTotal(sensorTotal: Long, sourceMode: StepSourceMode? = null): Int = writes.withLock {
        val date = dateProvider().toString()
        val hour = hourProvider()
        val prefs = preferencesRepository.getSnapshotStrict()
        if (!prefs.trackingEnabled || sensorTotal < 0L || prefs.stepSourceMode == StepSourceMode.ACCELEROMETER ||
            (sourceMode != null && sourceMode != prefs.stepSourceMode)
        ) {
            return@withLock dailyStepsDao.getByDate(date)?.steps ?: 0
        }
        val bootCount = bootCountProvider()
        val elapsedMs = elapsedRealtimeProvider()
        database.withTransaction {
            val baseline = sensorCheckpointDao.get() ?: SensorCheckpointEntity()
            val previous = SensorCheckpoint(
                baseline.lastSensorTotal, baseline.lastSensorDate, baseline.lastBootCount, baseline.lastEventElapsedMs
            )
            val result = StepDeltaCalculator.calculate(sensorTotal, date, previous, bootCount, elapsedMs)
            val row = ensureRow(date, prefs.dailyGoal)
            val steps = addSteps(row, hour, result.deltaSteps)

            val checkpoint = result.newCheckpoint
            if (checkpoint != previous) {
                sensorCheckpointDao.upsert(
                    baseline.copy(
                        lastSensorTotal = checkpoint.lastSensorTotal,
                        lastSensorDate = checkpoint.lastSensorDate,
                        lastBootCount = checkpoint.lastBootCount,
                        lastEventElapsedMs = checkpoint.lastEventElapsedMs
                    )
                )
            }
            steps
        }
    }

    suspend fun recordDetectedSteps(count: Int, sourceMode: StepSourceMode? = null): Int = writes.withLock {
        val date = dateProvider().toString()
        val hour = hourProvider()
        val prefs = preferencesRepository.getSnapshotStrict()
        if (!prefs.trackingEnabled || (sourceMode != null && sourceMode != prefs.stepSourceMode)) {
            return@withLock dailyStepsDao.getByDate(date)?.steps ?: 0
        }
        database.withTransaction {
            addSteps(ensureRow(date, prefs.dailyGoal), hour, count)
        }
    }

    suspend fun adjustManualSteps(delta: Int): Int = writes.withLock {
        val date = dateProvider().toString()
        val adjustment = delta.coerceIn(-50_000, 50_000)
        if (adjustment == 0) return@withLock dailyStepsDao.getByDate(date)?.steps ?: 0
        val hour = hourProvider()
        val goal = preferencesRepository.getSnapshotStrict().dailyGoal
        val steps = database.withTransaction {
            val existing = ensureRow(date, goal)
            val newSteps = (existing.steps.toLong() + adjustment)
                .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            val actualDelta = newSteps - existing.steps
            if (actualDelta == 0) return@withTransaction newSteps
            if (actualDelta > 0) return@withTransaction addSteps(existing, hour, actualDelta)

            dailyStepsDao.upsert(existing.copy(steps = newSteps, updatedAtMillis = System.currentTimeMillis()))
            var remaining = -actualDelta
            val hourlyRows = hourlyStepsDao.getAllByDate(date)
                .sortedWith(compareByDescending<HourlyStepsEntity> { it.hour == hour }.thenByDescending { it.hour })
            for (row in hourlyRows) {
                if (remaining == 0) break
                if (row.steps <= 0) continue
                val deduction = minOf(row.steps, remaining)
                hourlyStepsDao.upsert(row.copy(steps = row.steps - deduction))
                remaining -= deduction
            }
            newSteps
        }
        widgetUpdater.updateWidgets()
        steps
    }

    suspend fun updateDailyGoal(goal: Int) = writes.withLock {
        val date = dateProvider().toString()
        withContext(NonCancellable) {
            val steps = dailyStepsDao.getByDate(date)?.steps ?: 0
            preferencesRepository.updateDailyGoal(goal, date, steps)
            ensureRow(date, preferencesRepository.getSnapshotStrict().dailyGoal)
            widgetUpdater.updateWidgets()
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) = writes.withLock {
        preferencesRepository.updateThemeMode(mode)
    }

    suspend fun updateStepSourceMode(mode: StepSourceMode) = writes.withLock {
        val previousMode = preferencesRepository.getSnapshotStrict().stepSourceMode
        if (mode == previousMode) return@withLock
        withContext(NonCancellable) {
            // Invalidate the checkpoint before publishing the mode change to sensor readers.
            if (mode == StepSourceMode.ACCELEROMETER) sensorCheckpointDao.clear()
            preferencesRepository.updateStepSourceMode(mode)
        }
    }

    suspend fun updateKeepCpuAwakeInAccelMode(enabled: Boolean) {
        preferencesRepository.updateKeepCpuAwakeInAccelMode(enabled)
    }

    suspend fun updateWeightKg(weightKg: Int) = writes.withLock {
        preferencesRepository.updateWeightKg(weightKg)
        widgetUpdater.updateWidgets()
    }

    suspend fun markGoalCelebrated(date: String) = writes.withLock {
        preferencesRepository.updateLastCelebratedDate(date)
    }

    suspend fun updatePersonalInfo(weightKg: Int, heightCm: Int, age: Int, gender: Gender) = writes.withLock {
        preferencesRepository.updatePersonalInfo(weightKg, heightCm, age, gender)
        widgetUpdater.updateWidgets()
    }

    suspend fun setTrackingEnabled(enabled: Boolean) = writes.withLock {
        if (!enabled) sensorCheckpointDao.clear()
        preferencesRepository.setTrackingEnabled(enabled)
    }

    fun observeToday(todayDate: String): Flow<DailyStepsEntity?> =
        dailyStepsDao.observeByDate(todayDate).distinctUntilChanged()

    fun observeHistoryRange(range: HistoryRange, todayDate: String): Flow<List<DailyStepSummary>> =
        observeHistoryWithPreferences(range, todayDate).map { it.first }

    internal fun observeHistoryWithPreferences(
        range: HistoryRange,
        todayDate: String
    ): Flow<Pair<List<DailyStepSummary>, UserPreferences>> {
        val today = LocalDate.parse(todayDate)
        val (start, end) = when (range) {
            HistoryRange.DAILY -> today to today
            HistoryRange.WEEK -> StepMetricsCalculator.weekBounds(today, 0)
            HistoryRange.MONTH_30 -> today.minusDays(29) to today
        }
        return observeDateRangeWithPreferences(start, end)
    }

    fun observeHourlySteps(date: String): Flow<List<HourlyStepSummary>> =
        hourlyStepsDao.observeByDate(date).map { rows ->
            val stepsByHour = IntArray(24)
            for (row in rows) stepsByHour[row.hour] = row.steps
            List(24) { hour -> HourlyStepSummary(hour, stepsByHour[hour]) }
        }.distinctUntilChanged()

    fun observeDateRangeWithPreferences(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<Pair<List<DailyStepSummary>, UserPreferences>> {
        val dayCount = Math.toIntExact((ChronoUnit.DAYS.between(startDate, endDate) + 1).coerceAtLeast(0))
        val rowsFlow = dailyStepsDao.observeBetween(startDate.toString(), endDate.toString())
        return combine(rowsFlow, preferencesFlow) { rows, prefs ->
            val byDate = rows.associateBy { it.date }
            val summaries = List(dayCount) { index ->
                val date = startDate.plusDays(index.toLong()).toString()
                summary(date, byDate[date], prefs)
            }
            summaries to prefs
        }.distinctUntilChanged()
    }

    internal fun observeCurrentStreak(todayDate: String): Flow<Int> {
        val today = LocalDate.parse(todayDate)
        val start = today.minusDays(366).toString()
        return combine(dailyStepsDao.observeSince(start), preferencesFlow) { rows, prefs ->
            val byDate = rows.associateBy { it.date }
            val recentDays = mutableListOf(summary(todayDate, byDate[todayDate], prefs))
            var date = today.minusDays(1)
            while (true) {
                val row = byDate[date.toString()] ?: break
                recentDays.add(summary(row.date, row, prefs))
                if (row.steps < row.goal) break
                date = date.minusDays(1)
            }
            StepMetricsCalculator.calculateStreak(recentDays.asReversed(), todayDate)
        }.distinctUntilChanged()
    }

    private suspend fun ensureRow(date: String, goal: Int): DailyStepsEntity {
        val row = dailyStepsDao.getByDate(date)
        if (row == null) {
            return DailyStepsEntity(date, 0, goal, System.currentTimeMillis())
                .also { dailyStepsDao.upsert(it) }
        }
        if (row.goal == goal) return row

        val updated = row.copy(goal = goal, updatedAtMillis = System.currentTimeMillis())
        dailyStepsDao.updateGoal(date, updated.goal, updated.updatedAtMillis)
        return updated
    }

    private suspend fun addSteps(row: DailyStepsEntity, hour: Int, count: Int): Int {
        val delta = count.coerceIn(0, Int.MAX_VALUE - row.steps)
        if (delta == 0) return row.steps

        val total = row.steps + delta
        dailyStepsDao.upsert(row.copy(steps = total, updatedAtMillis = System.currentTimeMillis()))
        val hourly = hourlyStepsDao.getByDateAndHour(row.date, hour)?.steps ?: 0
        hourlyStepsDao.upsert(HourlyStepsEntity(row.date, hour, hourly + delta))
        return total
    }

    private fun summary(date: String, row: DailyStepsEntity?, prefs: UserPreferences): DailyStepSummary {
        val steps = row?.steps ?: 0
        val goal = row?.goal ?: prefs.dailyGoal
        return DailyStepSummary(
            date = date,
            steps = steps,
            goal = goal,
            distanceKm = StepMetricsCalculator.distanceKm(steps, prefs.heightCm, prefs.gender),
            caloriesKcal = StepMetricsCalculator.caloriesKcal(
                steps, prefs.weightKg, prefs.heightCm, prefs.age, prefs.gender
            ),
            progress = StepMetricsCalculator.progress(steps, goal)
        )
    }
}
