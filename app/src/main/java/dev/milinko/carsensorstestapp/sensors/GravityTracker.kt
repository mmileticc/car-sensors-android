package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import kotlin.math.max
import kotlin.math.min

/**
 * Direction of "up" in phone coordinates, from a slow low-pass filter of the accelerometer.
 *
 * The phone is fixed in the car, so its tilt hardly changes, while driving accelerations average
 * out. The filter is fast (3 s) while the car stands still, where the accelerometer reads gravity
 * exactly, and slow (up to 40 s) while driving.
 *
 * TYPE_GRAVITY is deliberately not used: on the test phone (Xiaomi 23090RA98G) it leaked driving
 * acceleration into the vertical estimate (4 degrees off on average, 10 at worst), which dropped the
 * correlation of the forward acceleration with GPS from 0.87 to 0.17.
 */
class GravityTracker {
    var gravity = Vec3.ZERO
        private set

    private var initialized = false
    private var elapsedS = 0f

    /** Unit "up" vector, or null while there is no meaningful reading. */
    val up: Vec3? get() = gravity.normalizedOrNull(MIN_GRAVITY)

    /** Forgets the old estimate, e.g. after sensors were off and the phone may have been moved. */
    fun reset() {
        initialized = false
        elapsedS = 0f
    }

    fun onAccelerometer(a: Vec3, dt: Float, stationary: Boolean) {
        if (!initialized) {
            gravity = a
            initialized = true
            return
        }
        elapsedS += dt
        // Right after a reset the filter behaves like a running average that slows down over time.
        val tau = if (stationary) FAST_TAU_S else min(SLOW_TAU_S, max(FAST_TAU_S, elapsedS))
        gravity += (a - gravity) * (dt / (tau + dt))
    }

    private companion object {
        const val FAST_TAU_S = 3f
        const val SLOW_TAU_S = 40f
        const val MIN_GRAVITY = 1f
    }
}
