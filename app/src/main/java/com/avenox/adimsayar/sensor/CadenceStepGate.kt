package com.avenox.adimsayar.sensor

class CadenceStepGate(
    private val requiredConsecutiveSteps: Int = 5,
    private val minIntervalNs: Long = 330_000_000L,
    private val maxIntervalNs: Long = 1_200_000_000L,
    private val resetGapNs: Long = 1_600_000_000L
) {
    private val pendingIntervals = LongArray(requiredConsecutiveSteps.coerceAtLeast(1) - 1)
    private var lastAcceptedTimestampNs: Long? = null
    private var isWalking = false
    private var pendingCount = 0

    fun onCandidateStep(timestampNs: Long): Int {
        lastAcceptedTimestampNs?.let { lastTimestamp ->
            val intervalNs = timestampNs - lastTimestamp
            if (intervalNs < minIntervalNs) return 0
            if (intervalNs > resetGapNs || intervalNs > maxIntervalNs) {
                reset()
            } else if (pendingCount > 0) {
                pendingIntervals[pendingCount - 1] = intervalNs
            }
        }

        lastAcceptedTimestampNs = timestampNs
        if (isWalking) return 1

        pendingCount++
        if (pendingCount < requiredConsecutiveSteps) return 0

        if (pendingIntervals.isNotEmpty() &&
            pendingIntervals.max() > (pendingIntervals.min() * 1.75).toLong()
        ) {
            pendingCount = 1
            return 0
        }

        isWalking = true
        val burst = pendingCount
        pendingCount = 0
        return burst
    }

    fun reset() {
        lastAcceptedTimestampNs = null
        isWalking = false
        pendingCount = 0
    }
}
