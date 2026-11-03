package dev.milinko.carsensorstestapp.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class BiquadTest {
    private val fs = 420.0

    /** RMS gain of the filter for a unit sine of [hz], measured after the transient has died out. */
    private fun gain(filter: (Float) -> Float, hz: Double): Double {
        var sum = 0.0
        var n = 0
        val total = (fs * 6).toInt()
        for (i in 0 until total) {
            val y = filter(sin(2 * PI * hz * i / fs).toFloat())
            if (i > total / 2) { sum += y * y; n++ }
        }
        return sqrt(sum / n) * sqrt(2.0) // unit sine has RMS 1/sqrt(2)
    }

    @Test
    fun highPassPassesAboveAndBlocksBelowCutoff() {
        val f = Biquad.highPass(10.0, fs)
        assertEquals(1.0, gain(f::process, 40.0), 0.05)
        assertTrue(gain(Biquad.highPass(10.0, fs)::process, 2.0) < 0.05)
    }

    @Test
    fun lowPassPassesBelowAndBlocksAboveCutoff() {
        assertEquals(1.0, gain(Biquad.lowPass(10.0, fs)::process, 2.0), 0.05)
        assertTrue(gain(Biquad.lowPass(10.0, fs)::process, 40.0) < 0.1)
    }

    @Test
    fun cutoffIsMinusThreeDecibels() {
        assertEquals(0.707, gain(Biquad.highPass(10.0, fs)::process, 10.0), 0.03)
        assertEquals(0.707, gain(Biquad.lowPass(10.0, fs)::process, 10.0), 0.03)
    }

    @Test
    fun oneHertzHighPassBlocksConstantInput() {
        val f = Biquad.highPass(1.0, fs)
        var y = 0f
        repeat((fs * 15).toInt()) { y = f.process(5f) }
        assertEquals(0f, y, 0.01f)
    }
}
