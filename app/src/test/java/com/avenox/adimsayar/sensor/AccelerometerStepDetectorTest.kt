package com.avenox.adimsayar.sensor

import com.avenox.adimsayar.data.prefs.StepSensitivity
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccelerometerStepDetectorTest {
    @Test
    fun steadyVerticalWalkingWithoutGyroscopeCountsOneStepPerCycle() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 1.8, amplitude = 2.5f, cycles = 20)
        simulation.rest()

        assertTrue("Expected 18..22 steps, counted ${simulation.steps}", simulation.steps in 18..22)
    }

    @Test
    fun realisticWalkingGyroscopeMotionStillCountsSteps() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 1.8, amplitude = 2.5f, cycles = 20, gyroRadPerSec = 1.8f)
        simulation.rest()

        assertTrue("Expected 18..22 steps, counted ${simulation.steps}", simulation.steps in 18..22)
    }

    @Test
    fun vigorousGyroscopeRotationRejectsRhythmicHandShake() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 1.8, amplitude = 5f, cycles = 20, gyroRadPerSec = 7.5f)
        simulation.rest()

        assertEquals(0, simulation.steps)
    }

    @Test
    fun tiltedPocketWalkingCountsOneStepPerCycle() {
        val simulation = Simulation(tiltRadians = PI / 3)
        simulation.sine(frequencyHz = 1.8, amplitude = 2.5f, cycles = 15)
        simulation.rest()

        assertTrue("Expected 13..17 steps, counted ${simulation.steps}", simulation.steps in 13..17)
    }

    @Test
    fun singleJoltDoesNotCount() {
        val simulation = Simulation()
        simulation.sample(12f)
        simulation.rest()

        assertEquals(0, simulation.steps)
    }

    @Test
    fun threeHandShakesDoNotConfirmWalking() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 1.8, amplitude = 5f, cycles = 3)
        simulation.rest()

        assertEquals(0, simulation.steps)
    }

    @Test
    fun highFrequencyBuzzDoesNotCount() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 8.0, amplitude = 3f, cycles = 80)
        simulation.rest()

        assertEquals(0, simulation.steps)
    }

    @Test
    fun extremeWhipDoesNotCountEvenAtWalkingCadence() {
        val simulation = Simulation()
        simulation.sine(frequencyHz = 1.8, amplitude = 22f, cycles = 20)
        simulation.rest()

        assertEquals(0, simulation.steps)
    }

    @Test
    fun sensitivityChangeAppliesToTheCurrentDetector() {
        val detector = AccelerometerStepDetector(StepSensitivity.LOW)
        val simulation = Simulation(detector)
        simulation.sine(frequencyHz = 1.8, amplitude = 1.4f, cycles = 10)
        simulation.rest()
        assertEquals(0, simulation.steps)

        detector.setSensitivity(StepSensitivity.HIGH)
        simulation.sine(frequencyHz = 1.8, amplitude = 1.4f, cycles = 10)
        simulation.rest()
        assertTrue("Expected 8..12 steps, counted ${simulation.steps}", simulation.steps in 8..12)
    }

    private class Simulation(
        private val detector: AccelerometerStepDetector = AccelerometerStepDetector(),
        tiltRadians: Double = 0.0
    ) {
        private val horizontal = (sin(tiltRadians) * cos(PI / 4)).toFloat()
        private val vertical = cos(tiltRadians).toFloat()
        private var timestampNs = 0L
        var steps = 0
            private set

        init {
            rest()
        }

        fun sample(verticalAcceleration: Float, gyroRadPerSec: Float? = null) {
            if (gyroRadPerSec != null) {
                detector.processGyroSample(0f, gyroRadPerSec, 0f, timestampNs)
            }
            val totalAcceleration = 9.81f + verticalAcceleration
            steps += detector.processSample(
                totalAcceleration * horizontal,
                totalAcceleration * horizontal,
                totalAcceleration * vertical,
                timestampNs
            )
            timestampNs += 20_000_000L
        }

        fun sine(frequencyHz: Double, amplitude: Float, cycles: Int, gyroRadPerSec: Float? = null) {
            val samples = ceil(cycles * 50 / frequencyHz).toInt()
            repeat(samples) { index ->
                sample(amplitude * sin(2 * PI * frequencyHz * index / 50).toFloat(), gyroRadPerSec)
            }
        }

        fun rest() = repeat(50) { sample(0f) }
    }
}
