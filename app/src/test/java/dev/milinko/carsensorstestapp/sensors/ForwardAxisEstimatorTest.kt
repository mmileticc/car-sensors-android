package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardAxisEstimatorTest {
    private val m = Mounting()

    @Test
    fun needsEnoughSamples() {
        val e = ForwardAxisEstimator()
        repeat(4) { e.offer(m.forward * 1.5f, gpsFix(accel = 1.5f)) }
        assertNull(e.axes(m.up))
    }

    @Test
    fun recoversForwardAndLeftFromAcceleratingAndBraking() {
        val axes = calibrate(m)
        assertNotNull(axes)
        assertTrue("forward", (axes!!.forward dot m.forward) > 0.999f)
        assertTrue("left", (axes.left dot m.left) > 0.999f)
    }

    @Test
    fun brakingAloneStillGivesForwardNotBackward() {
        val e = ForwardAxisEstimator()
        repeat(10) { e.offer(m.forward * -2.0f, gpsFix(accel = -2.0f)) }
        assertTrue((e.axes(m.up)!!.forward dot m.forward) > 0.999f)
    }

    @Test
    fun ignoresSlowSpeedWeakAccelerationAndBadGps() {
        val e = ForwardAxisEstimator()
        repeat(30) {
            e.offer(m.forward * 2f, gpsFix(speedMs = 1f, accel = 2f))
            e.offer(m.forward * 0.2f, gpsFix(accel = 0.2f))
            e.offer(m.forward * 2f, gpsFix(accel = 2f, accuracyM = 60f))
            e.offer(Vec3.ZERO, gpsFix(accel = null))
        }
        assertNull(e.axes(m.up))
    }
}
