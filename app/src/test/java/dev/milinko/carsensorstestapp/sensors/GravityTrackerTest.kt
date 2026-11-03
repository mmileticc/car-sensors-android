package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.acos

class GravityTrackerTest {
    private val dt = 0.01f

    private fun feed(g: GravityTracker, a: Vec3, seconds: Float, stationary: Boolean) =
        repeat((seconds / dt).toInt()) { g.onAccelerometer(a, dt, stationary) }

    private fun angleDeg(a: Vec3, b: Vec3): Float =
        Math.toDegrees(acos(((a dot b) / (a.norm * b.norm)).coerceIn(-1f, 1f)).toDouble()).toFloat()

    @Test
    fun noReadingMeansNoUpVector() {
        assertNull(GravityTracker().up)
    }

    @Test
    fun findsUpFromAFlatPhone() {
        val g = GravityTracker()
        feed(g, Vec3(0f, 0f, 9.81f), 5f, stationary = true)
        assertEquals(1f, g.up!!.z, 1e-3f)
    }

    @Test
    fun adaptsQuicklyWhenStandingStillAfterThePhoneWasMoved() {
        val g = GravityTracker()
        feed(g, Vec3(0f, 0f, 9.81f), 60f, stationary = false)
        feed(g, Vec3(0f, 9.81f, 0f), 15f, stationary = true) // phone put into the holder
        assertTrue(angleDeg(g.up!!, Vec3(0f, 1f, 0f)) < 2f)
    }

    @Test
    fun hardlyMovesDuringShortDrivingAcceleration() {
        // 60 s of rest, then 5 s of strong forward acceleration (2 m/s^2) while moving.
        val g = GravityTracker()
        feed(g, Vec3(0f, 0f, 9.81f), 60f, stationary = true)
        feed(g, Vec3(2f, 0f, 9.81f), 5f, stationary = false)
        val tilt = angleDeg(g.up!!, Vec3(0f, 0f, 1f))
        assertTrue("tilt was $tilt deg", tilt < 1.5f) // a 3 s filter would tilt by ~7 degrees
    }

    @Test
    fun resetForgetsTheOldEstimate() {
        val g = GravityTracker()
        feed(g, Vec3(0f, 0f, 9.81f), 60f, stationary = false)
        g.reset()
        g.onAccelerometer(Vec3(0f, 9.81f, 0f), dt, stationary = false)
        assertEquals(1f, g.up!!.y, 1e-6f)
    }
}
