package dev.milinko.carsensorstestapp.math

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Second-order Butterworth filter (RBJ cookbook), transposed direct form II.
 * State and coefficients are Double: a 1 Hz filter sampled at 420 Hz has poles very close to 1,
 * which Float cannot represent well enough.
 */
class Biquad private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Float): Float {
        val xd = x.toDouble()
        val y = b0 * xd + z1
        z1 = b1 * xd - a1 * y + z2
        z2 = b2 * xd - a2 * y
        return y.toFloat()
    }

    companion object {
        private const val Q = 0.70710678

        fun lowPass(cutoffHz: Double, sampleHz: Double) = design(cutoffHz, sampleHz, high = false)
        fun highPass(cutoffHz: Double, sampleHz: Double) = design(cutoffHz, sampleHz, high = true)

        private fun design(cutoffHz: Double, sampleHz: Double, high: Boolean): Biquad {
            val w0 = 2 * PI * cutoffHz / sampleHz
            val alpha = sin(w0) / (2 * Q)
            val c = cos(w0)
            val a0 = 1 + alpha
            val (b0, b1, b2) =
                if (high) Triple((1 + c) / 2, -(1 + c), (1 + c) / 2)
                else Triple((1 - c) / 2, 1 - c, (1 - c) / 2)
            return Biquad(b0 / a0, b1 / a0, b2 / a0, -2 * c / a0, (1 - alpha) / a0)
        }
    }
}
