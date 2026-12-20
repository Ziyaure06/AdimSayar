package com.avenox.adimsayar.sensor

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingPeriodicityFilterTest {
    @Test
    fun walkingSineRemainsPeriodicAfterTheBufferWraps() {
        val filter = WalkingPeriodicityFilter()
        repeat(200) { index ->
            val sample = 2.5f * sin(2 * PI * 1.8 * index / 50).toFloat()
            filter.push(sample, index * 20_000_000L)
        }

        assertTrue(filter.isPeriodicWalking())
        filter.reset()
        assertFalse(filter.isPeriodicWalking())
    }

    @Test
    fun erraticImpulsesAreNotPeriodic() {
        val filter = WalkingPeriodicityFilter()
        val random = Random(42)
        repeat(200) { index ->
            val sample = if (random.nextInt(8) == 0) (random.nextFloat() - 0.5f) * 20f else 0f
            filter.push(sample, index * 20_000_000L)
        }

        assertFalse(filter.isPeriodicWalking())
    }

    @Test
    fun fewerThanSixtySamplesCannotConfirmWalking() {
        val filter = WalkingPeriodicityFilter()
        repeat(59) { index ->
            filter.push(sin(2 * PI * 1.8 * index / 50).toFloat(), index * 20_000_000L)
        }

        assertFalse(filter.isPeriodicWalking())
    }
}
