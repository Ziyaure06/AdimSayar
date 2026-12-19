package com.avenox.adimsayar.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.avenox.adimsayar.data.prefs.StepSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ActiveSensorType { STEP_COUNTER, STEP_DETECTOR, ACCELEROMETER_FALLBACK, NONE }

class StepSensorManager(context: Context) {
    private val sensorManager = context.applicationContext.getSystemService(SensorManager::class.java)
    @Volatile
    private var activeListener: SensorEventListener? = null
    private var accelerometerThread: HandlerThread? = null
    private var activeAccelerometer: AccelerometerStepDetector? = null
    private var currentSensitivity = StepSensitivity.MEDIUM
    private val _activeSensorType = MutableStateFlow(ActiveSensorType.NONE)
    val activeSensorType: StateFlow<ActiveSensorType> = _activeSensorType.asStateFlow()

    fun availableSensorType(): ActiveSensorType =
        sensorTypes.firstOrNull { (_, type) -> sensorManager?.getDefaultSensor(type) != null }?.first
            ?: ActiveSensorType.NONE

    fun start(onStepCounterTotal: (Long) -> Unit, onStepsDetected: (Int) -> Unit): ActiveSensorType {
        stop()
        val manager = sensorManager ?: return ActiveSensorType.NONE
        for ((activeType, sensorType) in sensorTypes) {
            val sensor = manager.getDefaultSensor(sensorType) ?: continue
            val accelerometer = if (activeType == ActiveSensorType.ACCELEROMETER_FALLBACK) {
                AccelerometerStepDetector(currentSensitivity)
            } else {
                null
            }
            val cadence = if (activeType == ActiveSensorType.STEP_DETECTOR) {
                CadenceStepGate(requiredConsecutiveSteps = 4)
            } else {
                null
            }
            val candidate = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (activeListener !== this) return
                    when (activeType) {
                        ActiveSensorType.STEP_COUNTER -> {
                            val total = event.values[0]
                            if (total.isFinite() && total >= 0f) onStepCounterTotal(total.toLong())
                        }
                        ActiveSensorType.STEP_DETECTOR -> {
                            if (event.values[0] > 0f) {
                                val steps = requireNotNull(cadence).onCandidateStep(event.timestamp)
                                if (steps > 0) onStepsDetected(steps)
                            }
                        }
                        ActiveSensorType.ACCELEROMETER_FALLBACK -> {
                            val (ax, ay, az) = event.values
                            val steps = requireNotNull(accelerometer).processSample(ax, ay, az, event.timestamp)
                            if (steps > 0) onStepsDetected(steps)
                        }
                        ActiveSensorType.NONE -> Unit
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            val thread = accelerometer?.let {
                HandlerThread("AdimSayarAccel", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
            }
            activeListener = candidate
            var registered = false
            try {
                registered = if (thread != null) {
                    val handler = Handler(thread.looper)
                    manager.registerListener(candidate, sensor, SensorManager.SENSOR_DELAY_GAME, handler)
                } else {
                    manager.registerListener(candidate, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                }
            } catch (_: SecurityException) {
                // Try the next available sensor.
            } finally {
                if (!registered) {
                    activeListener = null
                    thread?.quitSafely()
                }
            }
            if (registered) {
                accelerometerThread = thread
                activeAccelerometer = accelerometer
                _activeSensorType.value = activeType
                return activeType
            }
        }
        return ActiveSensorType.NONE
    }

    fun stop() {
        val listener = activeListener
        activeListener = null
        listener?.let { sensorManager?.unregisterListener(it) }
        accelerometerThread?.quitSafely()
        accelerometerThread = null
        activeAccelerometer = null
        _activeSensorType.value = ActiveSensorType.NONE
    }

    fun updateSensitivity(sensitivity: StepSensitivity) {
        currentSensitivity = sensitivity
        activeAccelerometer?.setSensitivity(sensitivity)
    }

    fun flush() {
        activeListener?.let { sensorManager?.flush(it) }
    }

    private companion object {
        val sensorTypes = listOf(
            ActiveSensorType.STEP_COUNTER to Sensor.TYPE_STEP_COUNTER,
            ActiveSensorType.STEP_DETECTOR to Sensor.TYPE_STEP_DETECTOR,
            ActiveSensorType.ACCELEROMETER_FALLBACK to Sensor.TYPE_ACCELEROMETER
        )
    }
}
