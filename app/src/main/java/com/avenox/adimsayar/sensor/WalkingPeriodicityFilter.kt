package com.avenox.adimsayar.sensor

import kotlin.math.ceil

class WalkingPeriodicityFilter {
    private val samples = FloatArray(256)
    private var nextIndex = 0
    private var count = 0
    private var lastTimestampNs = 0L
    private var avgDtSec = 0.02f

    fun push(sample: Float, timestampNs: Long) {
        if (count > 0 && timestampNs > lastTimestampNs) {
            val dtSec = ((timestampNs - lastTimestampNs) / 1e9f).coerceIn(0.004f, 0.05f)
            avgDtSec += 0.1f * (dtSec - avgDtSec)
        }
        lastTimestampNs = timestampNs
        samples[nextIndex] = sample
        nextIndex = (nextIndex + 1) and samples.lastIndex
        if (count < samples.size) count++
    }

    fun isPeriodicWalking(): Boolean {
        if (count < 60) return false
        val n = count
        val start = nextIndex - n
        var sum = 0f
        for (i in 0 until n) {
            sum += samples[(start + i) and samples.lastIndex]
        }
        val mean = sum / n
        var r0 = 0f
        for (i in 0 until n) {
            val centered = samples[(start + i) and samples.lastIndex] - mean
            r0 += centered * centered
        }
        if (r0 <= 1e-2f) return false

        val minLag = ceil(0.33f / avgDtSec).toInt()
        val maxLag = minOf((1.15f / avgDtSec).toInt(), n - 1)
        val step = if (maxLag - minLag > 60) 2 else 1
        for (lag in minLag..maxLag step step) {
            var correlation = 0f
            for (i in 0 until n - lag) {
                val first = samples[(start + i) and samples.lastIndex] - mean
                val second = samples[(start + i + lag) and samples.lastIndex] - mean
                correlation += first * second
            }
            if (correlation / r0 >= 0.35f) return true
        }
        return false
    }

    fun reset() {
        samples.fill(0f)
        nextIndex = 0
        count = 0
        lastTimestampNs = 0L
        avgDtSec = 0.02f
    }
}
