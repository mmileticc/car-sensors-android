package dev.milinko.carsensorstestapp.math

/** First-order low-pass filter; the first sample initializes the state. */
class LowPass(private val tauS: Float) {
    var value = 0f
        private set
    private var initialized = false

    fun update(x: Float, dt: Float): Float {
        if (!initialized) {
            value = x
            initialized = true
        } else {
            value += dt / (tauS + dt) * (x - value)
        }
        return value
    }
}

class LowPassVec3(private val tauS: Float) {
    var value = Vec3.ZERO
        private set
    private var initialized = false

    fun reset() {
        initialized = false
    }

    fun update(v: Vec3, dt: Float): Vec3 {
        if (!initialized) {
            value = v
            initialized = true
        } else {
            value += (v - value) * (dt / (tauS + dt))
        }
        return value
    }
}
