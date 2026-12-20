package com.avenox.adimsayar.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.avenox.adimsayar.AdimSayarApp
import com.avenox.adimsayar.data.prefs.Gender
import com.avenox.adimsayar.data.prefs.StepSensitivity
import com.avenox.adimsayar.data.prefs.StepSourceMode
import com.avenox.adimsayar.data.prefs.ThemeMode
import com.avenox.adimsayar.domain.HistoryRange
import com.avenox.adimsayar.domain.StepMetricsCalculator
import com.avenox.adimsayar.sensor.StepTrackingService
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val app: AdimSayarApp) : ViewModel() {
    private val repository = app.container.stepRepository
    private val preferences = app.container.preferencesRepository
    private val selectedRange = MutableStateFlow(HistoryRange.WEEK)
    private val selectedDayOffset = MutableStateFlow(0)
    private val selectedWeekOffset = MutableStateFlow(0)
    private val todayDate = MutableStateFlow(LocalDate.now().toString())
    private val hasActivityPermission = MutableStateFlow(
        StepTrackingService.hasActivityRecognitionPermission(app)
    )
    private val trackingActions = Mutex()
    private val sensorManager = app.container.stepSensorManager
    private val sensorCapabilities = sensorManager.capabilities()

    val uiState: StateFlow<MainUiState> = todayDate.flatMapLatest { date ->
        combine(
            repository.observeToday(date),
            repository.preferencesFlow,
            repository.observeCurrentStreak(date),
            hasActivityPermission,
            observeHistory(LocalDate.parse(date))
        ) { today, prefs, streak, permission, history ->
            val steps = today?.steps ?: 0
            val goal = prefs.dailyGoal
            history.copy(
                todayDate = date,
                todaySteps = steps,
                dailyGoal = goal,
                progress = StepMetricsCalculator.progress(steps, goal),
                overGoalProgress = StepMetricsCalculator.overGoalProgress(steps, goal),
                completedLaps = StepMetricsCalculator.completedLaps(steps, goal),
                distanceKm = StepMetricsCalculator.distanceKm(steps, prefs.heightCm, prefs.gender),
                caloriesKcal = StepMetricsCalculator.caloriesKcal(
                    steps, prefs.weightKg, prefs.heightCm, prefs.age, prefs.gender
                ),
                currentStreak = streak,
                weightKg = prefs.weightKg,
                heightCm = prefs.heightCm,
                age = prefs.age,
                gender = prefs.gender,
                themeMode = prefs.themeMode,
                trackingEnabled = prefs.trackingEnabled,
                hasActivityPermission = permission,
                sensitivity = prefs.sensitivity,
                stepSourceMode = prefs.stepSourceMode,
                keepCpuAwakeInAccelMode = prefs.keepCpuAwakeInAccelMode,
                sensorCapabilities = sensorCapabilities,
                shouldCelebrateGoal = goal > 0 && steps >= goal && prefs.lastCelebratedDate != date,
                isLoaded = true
            )
        }
    }.let { stateFlow ->
        combine(stateFlow, sensorManager.activeSensorType, StepTrackingService.running) { state, sensorType, running ->
            state.copy(
                activeSensorType = if (running) sensorType else sensorManager.availableSensorType(state.stepSourceMode)
            )
        }
    }.distinctUntilChanged().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        MainUiState(
            todayDate = todayDate.value,
            hasActivityPermission = hasActivityPermission.value,
            activeSensorType = if (StepTrackingService.isRunning) {
                sensorManager.activeSensorType.value
            } else {
                sensorManager.availableSensorType()
            },
            sensorCapabilities = sensorCapabilities
        )
    )

    private fun observeHistory(today: LocalDate): Flow<MainUiState> =
        combine(selectedRange, selectedDayOffset, selectedWeekOffset) { range, dayOffset, weekOffset ->
            Triple(range, dayOffset, weekOffset)
        }.flatMapLatest { (range, dayOffset, weekOffset) ->
            val (weekStart, weekEnd) = StepMetricsCalculator.weekBounds(today, weekOffset)
            val selection = MainUiState(
                selectedRange = range,
                selectedDayOffset = dayOffset,
                selectedDayDate = today.plusDays(dayOffset.toLong()).toString(),
                selectedWeekOffset = weekOffset,
                weekStartDate = weekStart.toString(),
                weekEndDate = weekEnd.toString()
            )
            when (range) {
                HistoryRange.DAILY -> repository.observeHourlySteps(selection.selectedDayDate)
                    .map { selection.copy(hourlySteps = it) }
                HistoryRange.WEEK, HistoryRange.MONTH_30 -> {
                    val (start, end) = if (range == HistoryRange.WEEK) {
                        weekStart to weekEnd
                    } else {
                        today.minusDays(29) to today
                    }
                    repository.observeDateRangeWithPreferences(start, end).map { (days, _) ->
                        selection.copy(
                            historyDays = days,
                            historyStats = StepMetricsCalculator.calculateHistoryStats(days, today.toString())
                        )
                    }
                }
            }
        }

    private val dateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshToday()
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(app, dateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshToday()
    }

    fun selectHistoryRange(range: HistoryRange) {
        selectedRange.value = range
    }

    fun shiftDay(delta: Int) {
        selectedDayOffset.update { (it.toLong() + delta).coerceIn(Int.MIN_VALUE.toLong(), 0L).toInt() }
    }

    fun shiftWeek(delta: Int) {
        selectedWeekOffset.update { (it.toLong() + delta).coerceIn(Int.MIN_VALUE.toLong(), 0L).toInt() }
    }

    fun updateDailyGoal(goal: Int) {
        viewModelScope.launch { repository.updateDailyGoal(goal) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun updateSensitivity(sensitivity: StepSensitivity) {
        viewModelScope.launch { preferences.updateSensitivity(sensitivity) }
    }

    fun updateStepSourceMode(mode: StepSourceMode) {
        viewModelScope.launch { repository.updateStepSourceMode(mode) }
    }

    fun updateKeepCpuAwakeInAccelMode(enabled: Boolean) {
        viewModelScope.launch { repository.updateKeepCpuAwakeInAccelMode(enabled) }
    }

    fun updateWeightKg(weightKg: Int) {
        viewModelScope.launch { repository.updateWeightKg(weightKg) }
    }

    fun addManualSteps(delta: Int, context: Context) = adjustManualSteps(delta, context)

    fun adjustManualSteps(delta: Int, context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            repository.adjustManualSteps(delta)
            StepTrackingService.syncNotification(appContext)
        }
    }

    fun onCelebrationConsumed() {
        val state = uiState.value
        if (state.todaySteps < state.dailyGoal || state.dailyGoal <= 0) return
        val date = todayDate.value
        viewModelScope.launch { repository.markGoalCelebrated(date) }
    }

    fun updatePersonalInfo(weightKg: Int, heightCm: Int, age: Int, gender: Gender) {
        viewModelScope.launch { repository.updatePersonalInfo(weightKg, heightCm, age, gender) }
    }

    fun setTrackingEnabled(enabled: Boolean, context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            trackingActions.withLock {
                repository.setTrackingEnabled(enabled)
                if (enabled) StepTrackingService.start(appContext)
                else StepTrackingService.stop(appContext)
            }
        }
    }

    fun onPermissionStateChanged(hasActivityPermission: Boolean, context: Context) {
        val appContext = context.applicationContext
        this.hasActivityPermission.value = hasActivityPermission
        viewModelScope.launch {
            trackingActions.withLock {
                if (this@MainViewModel.hasActivityPermission.value &&
                    preferences.getSnapshot().trackingEnabled
                ) {
                    StepTrackingService.start(appContext)
                } else {
                    StepTrackingService.stop(appContext)
                }
            }
        }
    }

    fun refreshToday() {
        val date = LocalDate.now().toString()
        if (date != todayDate.value) {
            selectedDayOffset.value = 0
            selectedWeekOffset.value = 0
            todayDate.value = date
        }
        app.container.stepSensorManager.flush()
        viewModelScope.launch { repository.ensureTodayRow() }
    }

    override fun onCleared() {
        app.unregisterReceiver(dateReceiver)
        super.onCleared()
    }

    companion object {
        fun factory(app: AdimSayarApp): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass == MainViewModel::class.java)
                    return MainViewModel(app) as T
                }
            }
    }
}
