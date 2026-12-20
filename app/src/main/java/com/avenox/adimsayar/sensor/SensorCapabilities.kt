package com.avenox.adimsayar.sensor

data class SensorCapabilities(
    val hasStepCounter: Boolean = false,
    val hasStepDetector: Boolean = false,
    val hasAccelerometer: Boolean = false,
    val hasGyroscope: Boolean = false
)
