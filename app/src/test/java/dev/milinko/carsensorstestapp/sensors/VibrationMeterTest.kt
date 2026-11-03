package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VibrationMeterTest {
    private val fs = 420.0
    private val up = Vec3(0f, 0f, 1f)

    /** Feeds [seconds] of a sine on one axis and returns the last full 1 s window. */
    private fun run(hz: Double, amplitude: Float, axis: Vec3, seconds: Int = 4): VibrationWindow {
        val m = VibrationMeter()
        var last = VibrationWindow(0f, 0f, 0f)
        var i = 0
        repeat(seconds) {
            repeat(fs.toInt()) {
                val s = (amplitude * sin(2 * PI * hz * i / fs)).toFloat()
                m.onLinearAccel(axis * s, up, (1 / fs).toFloat())
                i++
            }
            last = m.closeWindow()
        }
        return last
    }

    private val rms = 0.5f / 1.4142135f

    @Test
    fun engineFrequencyShowsInEngineBandNotInRoadBand() {
        val w = run(28.0, 0.5f, Vec3(0f, 0f, 1f)) // 28 Hz = engine ignition frequency at idle
        assertEquals(rms, w.engine, 0.03f)
        assertEquals(rms, w.total, 0.03f)
        assertTrue("road was ${w.road}", w.road < 0.06f)
    }

    @Test
    fun bumpFrequencyShowsInRoadBandNotInEngineBand() {
        val w = run(4.0, 1.0f, Vec3(0f, 0f, 1f))
        assertEquals(0.707f, w.road, 0.05f)
        assertTrue("engine was ${w.engine}", w.engine < 0.15f)
    }

    @Test
    fun horizontalShakingDoesNotCountAsRoad() {
        val w = run(4.0, 1.0f, Vec3(1f, 0f, 0f))
        assertTrue("road was ${w.road}", w.road < 0.01f)
    }

    @Test
    fun steadyAccelerationIsNotVibration() {
        val m = VibrationMeter()
        var w = VibrationWindow(1f, 1f, 1f)
        repeat(4) {
            repeat(fs.toInt()) { m.onLinearAccel(Vec3(3f, 0f, 2f), up, (1 / fs).toFloat()) }
            w = m.closeWindow()
        }
        assertEquals(0f, w.total, 0.05f)
        assertEquals(0f, w.engine, 0.05f)
        assertEquals(0f, w.road, 0.05f)
    }

    @Test
    fun windowsStayZeroWhileFiltersSettleAfterStartOrRetune() {
        val m = VibrationMeter()
        // A step makes freshly started filters ring; that must not be reported as vibration.
        repeat((fs * 1.5).toInt()) { m.onLinearAccel(Vec3(0f, 0f, 3f), up, (1 / fs).toFloat()) }
        val w = m.closeWindow()
        assertEquals(0f, w.road, 1e-6f)
        assertEquals(0f, w.engine, 1e-6f)
    }

    @Test
    fun clearDropsTheOldBaselineSoThereIsNoStartupSpike() {
        val m = VibrationMeter()
        repeat(200) { m.onLinearAccel(Vec3(5f, 0f, 0f), up, 0.005f) }
        m.closeWindow()
        m.clear()
        repeat(200) { m.onLinearAccel(Vec3.ZERO, up, 0.005f) }
        assertEquals(0f, m.closeWindow().total, 0.01f)
    }

    @Test
    fun retuneIsRequestedOnlyForARealRateChange() {
        val m = VibrationMeter()
        assertFalse(m.needsRetune(421.0))
        assertTrue(m.needsRetune(200.0))
        assertFalse(m.needsRetune(10.0)) // implausible measurement
    }

    @Test
    fun restartRemovesTheStaleFilterStateAndWarmsUpAgain() {
        val m = VibrationMeter()
        repeat((fs * 3).toInt()) { m.onLinearAccel(Vec3(0f, 0f, 4f), up, (1 / fs).toFloat()) } // settled on an old level
        m.closeWindow()
        m.restart()
        repeat(fs.toInt()) { m.onLinearAccel(Vec3(0f, 0f, 0f), up, (1 / fs).toFloat()) } // resumes at a different level
        val w = m.closeWindow()
        assertEquals(0f, w.road, 1e-6f) // still inside the warm-up, so nothing is reported
        assertEquals(0f, w.engine, 1e-6f)
    }
}
