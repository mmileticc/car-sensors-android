package dev.milinko.carsensorstestapp.math

import org.junit.Assert.assertEquals
import org.junit.Test

class LowPassTest {
    @Test
    fun firstSampleInitializesTheState() {
        val f = LowPass(1f)
        assertEquals(5f, f.update(5f, 0.01f), 1e-6f)
    }

    @Test
    fun convergesToConstantInput() {
        val f = LowPass(0.5f)
        f.update(0f, 0.01f)
        repeat(1000) { f.update(2f, 0.01f) } // 10 s, 20 time constants
        assertEquals(2f, f.value, 1e-3f)
    }

    @Test
    fun vectorVersionMatchesScalarVersion() {
        val v = LowPassVec3(0.5f)
        v.update(Vec3.ZERO, 0.01f)
        repeat(1000) { v.update(Vec3(1f, 2f, 3f), 0.01f) }
        assertEquals(3f, v.value.z, 1e-3f)
    }

    @Test
    fun resetForgetsOldStateSoTheNextSampleInitializesAgain() {
        val v = LowPassVec3(10f)
        v.update(Vec3(100f, 0f, 0f), 0.01f)
        v.reset()
        assertEquals(1f, v.update(Vec3(1f, 0f, 0f), 0f).x, 1e-6f)
    }
}
