package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.LowPassVec3
import dev.milinko.carsensorstestapp.math.Vec3

/**
 * Direction of gravity in phone coordinates. Uses TYPE_GRAVITY if present,
 * otherwise a low-pass filter of the accelerometer.
 */
class GravityTracker {
    var gravity = Vec3.ZERO
        private set
    var fromSensor = false
        private set

    private val fallback = LowPassVec3(FALLBACK_TAU_S)

    /** Unit "up" vector, or null while there is no meaningful gravity reading. */
    val up: Vec3? get() = gravity.normalizedOrNull(MIN_GRAVITY)

    fun onGravitySensor(g: Vec3) {
        gravity = g
        fromSensor = true
    }

    fun onAccelerometer(a: Vec3, dt: Float) {
        val filtered = fallback.update(a, dt)
        if (!fromSensor) gravity = filtered
    }

    private companion object {
        const val FALLBACK_TAU_S = 1.5f
        const val MIN_GRAVITY = 1f
    }
}
