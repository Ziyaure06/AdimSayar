package com.avenox.adimsayar.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

enum class ActiveSensorType { STEP_COUNTER, STEP_DETECTOR, ACCELEROMETER_FALLBACK, NONE }

class StepSensorManager(context: Context) {
    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    private var activeListener: SensorEventListener? = null

    fun availableSensorType(): ActiveSensorType =
        sensorTypes.firstOrNull { (_, type) -> sensorManager?.getDefaultSensor(type) != null }?.first
            ?: ActiveSensorType.NONE

    fun start(onStepCounterTotal: (Long) -> Unit, onStepsDetected: (Int) -> Unit): ActiveSensorType {
        stop()
        val manager = sensorManager ?: return ActiveSensorType.NONE
        for ((activeType, sensorType) in sensorTypes) {
            val sensor = manager.getDefaultSensor(sensorType) ?: continue
            val candidate = object : SensorEventListener {
                private val detector = if (activeType == ActiveSensorType.ACCELEROMETER_FALLBACK) {
                    AccelerometerStepDetector()
                } else {
                    null
                }

                override fun onSensorChanged(event: SensorEvent) {
                    if (activeListener !== this) return
                    when (activeType) {
                        ActiveSensorType.STEP_COUNTER -> {
                            val total = event.values[0]
                            if (total.isFinite() && total >= 0f) onStepCounterTotal(total.toLong())
                        }
                        ActiveSensorType.STEP_DETECTOR -> {
                            if (event.values[0] > 0f) onStepsDetected(1)
                        }
                        ActiveSensorType.ACCELEROMETER_FALLBACK -> {
                            if (detector?.isStep(event.values, event.timestamp) == true) onStepsDetected(1)
                        }
                        ActiveSensorType.NONE -> Unit
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            val latencyUs = when (activeType) {
                ActiveSensorType.STEP_COUNTER -> 5_000_000
                ActiveSensorType.STEP_DETECTOR -> 2_000_000
                else -> 0
            }
            val registered = try {
                manager.registerListener(candidate, sensor, SensorManager.SENSOR_DELAY_NORMAL, latencyUs)
            } catch (_: SecurityException) {
                false
            }
            if (registered) {
                activeListener = candidate
                return activeType
            }
        }
        return ActiveSensorType.NONE
    }

    fun stop() {
        activeListener?.let { sensorManager?.unregisterListener(it) }
        activeListener = null
    }

    fun flush() {
        activeListener?.let { sensorManager?.flush(it) }
    }

    private class AccelerometerStepDetector {
        private var gravity = 0f
        private var noise = 0f
        private var previous = 0f
        private var previousTimestamp = 0L
        private var wasRising = false
        private var lastStepTimestamp = 0L

        fun isStep(values: FloatArray, timestamp: Long): Boolean {
            val (x, y, z) = values
            val magnitude = sqrt(x * x + y * y + z * z)
            val threshold = gravity + maxOf(1.4f, noise * 1.5f)
            val lastStep = lastStepTimestamp
            val step = previousTimestamp != 0L && wasRising &&
                previous > magnitude && previous >= threshold &&
                (lastStep == 0L || previousTimestamp - lastStep >= 300_000_000L)

            if (step) lastStepTimestamp = previousTimestamp
            if (previousTimestamp == 0L) {
                gravity = magnitude
            } else {
                val elapsedSeconds = (timestamp - previousTimestamp).coerceAtLeast(0L) / 1_000_000_000f
                val alpha = elapsedSeconds / (0.8f + elapsedSeconds)
                gravity += alpha * (magnitude - gravity)
                noise += alpha * (abs(magnitude - gravity) - noise)
            }
            wasRising = previousTimestamp != 0L && magnitude > previous
            previous = magnitude
            previousTimestamp = timestamp
            return step
        }
    }

    private companion object {
        val sensorTypes = listOf(
            ActiveSensorType.STEP_COUNTER to Sensor.TYPE_STEP_COUNTER,
            ActiveSensorType.STEP_DETECTOR to Sensor.TYPE_STEP_DETECTOR,
            ActiveSensorType.ACCELEROMETER_FALLBACK to Sensor.TYPE_ACCELEROMETER
        )
    }
}
