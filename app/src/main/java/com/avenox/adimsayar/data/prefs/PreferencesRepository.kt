package com.avenox.adimsayar.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.stepPreferences by preferencesDataStore(name = "adim_sayar_prefs")

class PreferencesRepository(context: Context) {
    private val store = context.applicationContext.stepPreferences
    private val defaults = UserPreferences()

    val preferencesFlow: Flow<UserPreferences> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map(::toUserPreferences)
        .distinctUntilChanged()

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun getSnapshotStrict(): UserPreferences = toUserPreferences(store.data.first())

    private fun toUserPreferences(prefs: Preferences): UserPreferences =
        UserPreferences(
            dailyGoal = prefs[DAILY_GOAL] ?: defaults.dailyGoal,
            weightKg = (prefs[WEIGHT] ?: defaults.weightKg).coerceIn(30, 200),
            heightCm = (prefs[HEIGHT] ?: defaults.heightCm).coerceIn(120, 220),
            age = (prefs[AGE] ?: defaults.age).coerceIn(10, 100),
            gender = Gender.entries.find { it.name == prefs[GENDER] } ?: defaults.gender,
            themeMode = ThemeMode.entries.find { it.name == prefs[THEME] } ?: defaults.themeMode,
            trackingEnabled = prefs[TRACKING_ENABLED] ?: defaults.trackingEnabled,
            lastCelebratedDate = prefs[LAST_CELEBRATED_DATE] ?: defaults.lastCelebratedDate,
            sensitivity = StepSensitivity.entries.find { it.name == prefs[STEP_SENSITIVITY] }
                ?: defaults.sensitivity,
            stepSourceMode = StepSourceMode.entries.find { it.name == prefs[STEP_SOURCE_MODE] }
                ?: defaults.stepSourceMode,
            keepCpuAwakeInAccelMode = prefs[KEEP_CPU_AWAKE_ACCEL] ?: defaults.keepCpuAwakeInAccelMode
        )

    suspend fun updateDailyGoal(goal: Int, todayDate: String, todaySteps: Int) {
        val newGoal = goal.coerceIn(1000, 50000)
        store.edit {
            it[DAILY_GOAL] = newGoal
            if (newGoal > todaySteps && it[LAST_CELEBRATED_DATE] == todayDate) {
                it[LAST_CELEBRATED_DATE] = ""
            }
        }
    }

    suspend fun updateWeightKg(weightKg: Int) {
        store.edit { it[WEIGHT] = weightKg.coerceIn(30, 200) }
    }

    suspend fun updateLastCelebratedDate(date: String) {
        store.edit { it[LAST_CELEBRATED_DATE] = date }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        store.edit { it[THEME] = mode.name }
    }

    suspend fun updateSensitivity(sensitivity: StepSensitivity) {
        store.edit { it[STEP_SENSITIVITY] = sensitivity.name }
    }

    suspend fun updateStepSourceMode(mode: StepSourceMode) {
        store.edit { it[STEP_SOURCE_MODE] = mode.name }
    }

    suspend fun updateKeepCpuAwakeInAccelMode(enabled: Boolean) {
        store.edit { it[KEEP_CPU_AWAKE_ACCEL] = enabled }
    }

    suspend fun updatePersonalInfo(weightKg: Int, heightCm: Int, age: Int, gender: Gender) {
        store.edit {
            it[WEIGHT] = weightKg.coerceIn(30, 200)
            it[HEIGHT] = heightCm.coerceIn(120, 220)
            it[AGE] = age.coerceIn(10, 100)
            it[GENDER] = gender.name
        }
    }

    suspend fun setTrackingEnabled(enabled: Boolean) {
        store.edit { it[TRACKING_ENABLED] = enabled }
    }

    private companion object {
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val WEIGHT = intPreferencesKey("weight_kg")
        val HEIGHT = intPreferencesKey("height_cm")
        val AGE = intPreferencesKey("age_years")
        val GENDER = stringPreferencesKey("gender")
        val THEME = stringPreferencesKey("theme_mode")
        val TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")
        val LAST_CELEBRATED_DATE = stringPreferencesKey("last_celebrated_date")
        val STEP_SENSITIVITY = stringPreferencesKey("step_sensitivity")
        val STEP_SOURCE_MODE = stringPreferencesKey("step_source_mode")
        val KEEP_CPU_AWAKE_ACCEL = booleanPreferencesKey("keep_cpu_awake_accel")
    }
}
