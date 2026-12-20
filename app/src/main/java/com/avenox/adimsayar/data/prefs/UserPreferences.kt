package com.avenox.adimsayar.data.prefs

data class UserPreferences(
    val dailyGoal: Int = 8000,
    val weightKg: Int = 70,
    val heightCm: Int = 168,
    val age: Int = 35,
    val gender: Gender = Gender.FEMALE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trackingEnabled: Boolean = true,
    val lastCelebratedDate: String = "",
    val sensitivity: StepSensitivity = StepSensitivity.MEDIUM,
    val stepSourceMode: StepSourceMode = StepSourceMode.AUTO,
    val keepCpuAwakeInAccelMode: Boolean = false
) {
    // The legacy widget passes this value to distanceKm, whose second argument is now height.
    val strideLengthCm: Int get() = heightCm
}
