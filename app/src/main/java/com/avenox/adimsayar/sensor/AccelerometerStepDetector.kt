package com.avenox.adimsayar.sensor

import com.avenox.adimsayar.data.prefs.StepSensitivity
import kotlin.math.abs
import kotlin.math.sqrt

class AccelerometerStepDetector(sensitivity: StepSensitivity = StepSensitivity.MEDIUM) {
    @Volatile
    private var thresholds = thresholdsFor(sensitivity)
    private var appliedThresholds = thresholds
    private val cadence = CadenceStepGate()
    private var lastSampleNs = -1L
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var smooth = 0f

    private var phase = Phase.WAITING_FOR_PEAK
    private var peakValue = 0f
    private var peakTimestampNs = 0L
    private var valleyValue = 0f

    fun setSensitivity(sensitivity: StepSensitivity) {
        val updated = thresholdsFor(sensitivity)
        if (thresholds == updated) return
        thresholds = updated
    }

    fun reset() {
        lastSampleNs = -1L
        smooth = 0f
        resetCycle()
        cadence.reset()
    }

    fun processSample(ax: Float, ay: Float, az: Float, timestampNs: Long): Int {
        val sampleThresholds = thresholds
        if (appliedThresholds !== sampleThresholds) {
            appliedThresholds = sampleThresholds
            resetCycle()
            cadence.reset()
        }

        val dt = if (lastSampleNs < 0L) {
            0f
        } else {
            (timestampNs - lastSampleNs).coerceIn(1_000_000L, 200_000_000L) / 1e9f
        }
        if (lastSampleNs < 0L) {
            gx = ax
            gy = ay
            gz = az
        } else {
            val alpha = 0.25f / (0.25f + dt)
            gx = alpha * gx + (1 - alpha) * ax
            gy = alpha * gy + (1 - alpha) * ay
            gz = alpha * gz + (1 - alpha) * az
        }
        lastSampleNs = timestampNs

        val gMag = sqrt(gx * gx + gy * gy + gz * gz)
        if (gMag < 5f || gMag > 15f) {
            rejectMotion()
            return 0
        }
        val verticalAcc = (ax * gx + ay * gy + az * gz) / gMag - gMag
        if (abs(verticalAcc) > 28f) {
            resetCycle()
            return 0
        }
        val smoothAlpha = dt / (dt + 0.06f)
        smooth += smoothAlpha * (verticalAcc - smooth)

        when (phase) {
            Phase.WAITING_FOR_PEAK -> {
                if (smooth >= sampleThresholds.minPeak && smooth > peakValue) {
                    peakValue = smooth
                    peakTimestampNs = timestampNs
                } else if (peakValue > 0f && smooth < peakValue - 0.35f) {
                    phase = Phase.WAITING_FOR_VALLEY
                    valleyValue = smooth
                }
            }
            Phase.WAITING_FOR_VALLEY -> {
                if (timestampNs - peakTimestampNs > 900_000_000L) {
                    resetCycle()
                    return 0
                }
                valleyValue = minOf(valleyValue, smooth)
                if (smooth <= sampleThresholds.minValley &&
                    peakValue - valleyValue >= sampleThresholds.minSwing &&
                    smooth > valleyValue + 0.20f
                ) {
                    val steps = cadence.onCandidateStep(peakTimestampNs)
                    resetCycle()
                    return steps
                }
            }
        }
        return 0
    }

    private fun resetCycle() {
        phase = Phase.WAITING_FOR_PEAK
        peakValue = 0f
        peakTimestampNs = 0L
        valleyValue = 0f
    }

    private fun rejectMotion() {
        smooth = 0f
        resetCycle()
        cadence.reset()
    }

    private enum class Phase { WAITING_FOR_PEAK, WAITING_FOR_VALLEY }

    private data class Thresholds(val minPeak: Float, val minValley: Float, val minSwing: Float)

    private companion object {
        fun thresholdsFor(sensitivity: StepSensitivity): Thresholds = when (sensitivity) {
            StepSensitivity.LOW -> Thresholds(1.45f, -0.85f, 2.6f)
            StepSensitivity.MEDIUM -> Thresholds(1.10f, -0.65f, 2.0f)
            StepSensitivity.HIGH -> Thresholds(0.80f, -0.45f, 1.45f)
        }
    }
}
