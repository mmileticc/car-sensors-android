package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VibrationMeterTest {
    @Test
    fun sineVibrationGivesAmplitudeOverRootTwo() {
        val v = VibrationMeter()
        val dt = 0.005f
        var rms = 0f
        repeat(3) { second ->
            repeat(200) { i ->
                val t = (second * 200 + i) * dt
                v.onLinearAccel(Vec3(0.5f * sin(2 * PI * 20 * t).toFloat(), 0f, 0f), dt)
            }
            rms = v.closeWindow()
        }
        assertEquals(0.5f / 1.4142135f, rms, 0.03f)
    }

    @Test
    fun steadyAccelerationIsNotVibration() {
        val v = VibrationMeter()
        repeat(600) { v.onLinearAccel(Vec3(3f, 0f, 0f), 0.005f) }
        assertEquals(0f, v.closeWindow(), 0.01f)
    }

    @Test
    fun historyIsBoundedAndCurrentIsAverageOfRecentWindows() {
        val v = VibrationMeter()
        repeat(150) { v.closeWindow() }
        assertEquals(100, v.history.size)
        assertEquals(0f, v.current, 1e-6f)
    }

    @Test
    fun clearDropsTheOldBaselineSoThereIsNoStartupSpike() {
        val v = VibrationMeter()
        repeat(200) { v.onLinearAccel(Vec3(5f, 0f, 0f), 0.005f) } // old baseline far from zero
        v.closeWindow()
        v.clear()
        repeat(200) { v.onLinearAccel(Vec3(0f, 0f, 0f), 0.005f) }
        assertEquals(0f, v.closeWindow(), 0.01f)
    }
}
