package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.RateInfo
import kotlin.math.max
import kotlin.math.sqrt

/** Measures the actual rate and jitter from event timestamps (nanoseconds). */
class RateTracker(private val windowNs: Long) {
    private var lastTs = 0L
    private var windowStart = 0L
    private var n = 0
    private var sum = 0.0
    private var sum2 = 0.0

    var rate = RateInfo()
        private set

    fun reset() {
        lastTs = 0L; windowStart = 0L; n = 0; sum = 0.0; sum2 = 0.0
        rate = RateInfo()
    }

    fun add(tsNs: Long) {
        if (lastTs != 0L) {
            val dtMs = (tsNs - lastTs) / 1e6
            sum += dtMs; sum2 += dtMs * dtMs; n++
        }
        lastTs = tsNs
        if (windowStart == 0L) windowStart = tsNs
        if (tsNs - windowStart >= windowNs && n > 1) {
            val mean = sum / n
            val sd = sqrt(max(0.0, sum2 / n - mean * mean))
            rate = RateInfo((1000.0 / mean).toFloat(), sd.toFloat())
            n = 0; sum = 0.0; sum2 = 0.0
            windowStart = tsNs
        }
    }
}
