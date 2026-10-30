package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The signs of lateral acceleration and yaw rate must agree for a left turn, whatever the mounting. */
class SignConventionTest {
    private val m = Mounting()
    private val axes = calibrate(m)!!

    @Test
    fun leftTurnGivesPositiveLateralAndPositiveYaw() {
        val speed = 10f
        val yaw = 0.3f
        // The phone senses the centripetal acceleration, directed to the left of the car.
        val horizontalAccel = m.left * (speed * yaw)
        // The gyroscope sees a rotation vector pointing up for a left (counter-clockwise) turn.
        val gyro = m.up * yaw

        val lateral = axes.lateral(horizontalAccel)
        val measuredYaw = gyro dot axes.up

        assertTrue(lateral > 0f)
        assertTrue(measuredYaw > 0f)
        assertEquals("speed * yaw should equal lateral acceleration", lateral, speed * measuredYaw, 1e-4f)
    }

    @Test
    fun forwardAccelerationIsPositiveLongitudinal() {
        assertEquals(1.5f, axes.longitudinal(m.forward * 1.5f), 1e-4f)
        assertEquals(-2f, axes.longitudinal(m.forward * -2f), 1e-4f)
        assertEquals(0f, axes.longitudinal(m.left * 3f), 1e-4f)
    }

    @Test
    fun axesAreOrthonormalAndRightHanded() {
        assertEquals(0f, axes.forward dot axes.left, 1e-5f)
        assertEquals(0f, axes.forward dot axes.up, 1e-5f)
        assertEquals(1f, axes.left.norm, 1e-5f)
        assertEquals(axes.up.x, (axes.forward cross axes.left).x, 1e-5f)
    }
}
