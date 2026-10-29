package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import kotlin.math.abs

/**
 * Estimates the "forward" direction in phone coordinates: horizontal acceleration
 * from the accelerometer correlated with GPS-derived acceleration. The sign of the
 * acceleration gives the direction (braking correlates with negative GPS acceleration).
 */
class ForwardAxisEstimator {
    private var sum = Vec3.ZERO
    private var samples = 0

    /** Offers a sample; accepted only with strong enough acceleration and a good GPS signal. */
    fun offer(meanHorizontal: Vec3, fix: GpsFix) {
        val ga = fix.accelRaw ?: return
        val goodSignal = (fix.accuracyM ?: Float.MAX_VALUE) < MAX_ACCURACY_M
        if (fix.speedMs > MIN_SPEED_MS && abs(ga) > MIN_ACCEL && goodSignal) {
            sum = sum * DECAY + meanHorizontal * ga
            samples++
        }
    }

    fun axes(up: Vec3): VehicleAxes? {
        if (samples < MIN_SAMPLES) return null
        val horizontalSum = sum - up * (sum dot up)
        val forward = horizontalSum.normalizedOrNull(MIN_SUM_NORM) ?: return null
        return VehicleAxes(up, forward, left = up cross forward)
    }

    private companion object {
        const val DECAY = 0.9f
        const val MIN_SAMPLES = 5
        const val MIN_SPEED_MS = 2f
        const val MIN_ACCEL = 0.5f
        const val MAX_ACCURACY_M = 25f
        const val MIN_SUM_NORM = 0.2f
    }
}
