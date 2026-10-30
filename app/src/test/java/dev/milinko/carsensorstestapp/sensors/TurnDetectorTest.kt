package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.TurnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnDetectorTest {
    private val dt = 0.01f

    /** Runs [seconds] of constant [yaw], then 2 s of straight driving. */
    private fun drive(d: TurnDetector, yaw: Float, seconds: Float, speed: Float = 10f) {
        var t = 0L
        repeat((seconds / dt).toInt()) { d.update(yaw, dt, speed, 3f, t); t += 10 }
        repeat(200) { d.update(0f, dt, speed, 0f, t); t += 10 }
    }

    @Test
    fun shortLeftTurnIsAnIntersection() {
        val d = TurnDetector()
        drive(d, yaw = 0.3f, seconds = 5f) // about 86 degrees in 5 s
        val turn = d.lastTurn
        assertNotNull(turn)
        assertTrue(turn!!.left)
        assertEquals(86f, turn.angleDeg, 3f)
        // The yaw filter (tau 0.15 s) lags about 0.35 s at the end of a turn, so the duration reads slightly long.
        assertEquals(5f, turn.durationS, 0.5f)
        assertEquals(TurnKind.INTERSECTION, turn.kind)
        assertFalse(d.inTurn)
    }

    @Test
    fun longGentleRightTurnIsACurve() {
        val d = TurnDetector()
        drive(d, yaw = -0.1f, seconds = 15f)
        val turn = d.lastTurn!!
        assertFalse(turn.left)
        assertEquals(TurnKind.CURVE, turn.kind)
    }

    @Test
    fun smallHeadingChangeIsNotATurn() {
        val d = TurnDetector()
        drive(d, yaw = 0.1f, seconds = 1f) // under 6 degrees
        assertNull(d.lastTurn)
    }

    @Test
    fun nothingIsDetectedWhenAlmostStationary() {
        val d = TurnDetector()
        drive(d, yaw = 0.3f, seconds = 5f, speed = 1f)
        assertNull(d.lastTurn)
    }

    @Test
    fun reportsInTurnWhileTurning() {
        val d = TurnDetector()
        repeat(200) { d.update(0.3f, dt, 10f, 3f, 0L) }
        assertTrue(d.inTurn)
    }
}
