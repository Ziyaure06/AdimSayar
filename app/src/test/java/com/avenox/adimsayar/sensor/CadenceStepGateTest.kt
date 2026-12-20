package com.avenox.adimsayar.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class CadenceStepGateTest {
    @Test
    fun periodicityIsCheckedOnlyForAnInitialBurstAndRejectionKeepsTheLatestStep() {
        val gate = CadenceStepGate()
        var checks = 0
        fun stepAt(ms: Long) = gate.onCandidateStep(ms * 1_000_000L) { ++checks > 1 }

        assertEquals(listOf(0, 0, 0, 0, 0), (0L..2_000L step 500L).map(::stepAt))
        assertEquals(1, checks)
        assertEquals(listOf(0, 0, 0, 5), (2_500L..4_000L step 500L).map(::stepAt))
        assertEquals(1, stepAt(4_500L))
        assertEquals(2, checks)
    }

    @Test
    fun releasesFiveRhythmicStepsTogetherAndOneAtATimeUntilPause() {
        val gate = CadenceStepGate()
        fun stepAt(ms: Long) = gate.onCandidateStep(ms * 1_000_000L)

        // Three isolated taps expire without being committed.
        assertEquals(listOf(0, 0, 0), listOf(0L, 500L, 1_000L).map(::stepAt))
        assertEquals(listOf(0, 0, 0, 0, 5), (3_000L..5_000L step 500L).map(::stepAt))
        assertEquals(0, stepAt(5_200L))
        assertEquals(1, stepAt(5_500L))
        assertEquals(listOf(0, 0, 0, 0, 5), (7_500L..9_500L step 500L).map(::stepAt))
    }

    @Test
    fun gapBeyondMaximumIntervalStartsANewSequence() {
        val gate = CadenceStepGate(requiredConsecutiveSteps = 4)
        fun stepAt(ms: Long) = gate.onCandidateStep(ms * 1_000_000L)

        assertEquals(listOf(0, 0, 0, 4), (0L..1_500L step 500L).map(::stepAt))
        assertEquals(listOf(0, 0, 0, 4), (2_800L..4_300L step 500L).map(::stepAt))
        gate.reset()
        assertEquals(0, stepAt(4_800L))
    }
}
