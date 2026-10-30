package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GravityTrackerTest {
    @Test
    fun noGravityMeansNoUpVector() {
        assertNull(GravityTracker().up)
    }

    @Test
    fun fallbackFilterFindsUpFromAFlatPhone() {
        val g = GravityTracker()
        repeat(500) { g.onAccelerometer(Vec3(0f, 0f, 9.81f), 0.01f) }
        assertFalse(g.fromSensor)
        assertEquals(1f, g.up!!.z, 1e-3f)
    }

    @Test
    fun gravitySensorTakesOverFromTheFilter() {
        val g = GravityTracker()
        g.onGravitySensor(Vec3(0f, 9.81f, 0f))
        g.onAccelerometer(Vec3(0f, 0f, 9.81f), 0.01f)
        assertTrue(g.fromSensor)
        assertEquals(1f, g.up!!.y, 1e-6f)
    }
}
