package dev.milinko.carsensorstestapp.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTimerTest {
    @Test
    fun measuresTimeOnlyWhileRunning() {
        val t = SessionTimer()
        assertEquals(0L, t.elapsedMs(5000))
        t.toggle(1000)
        assertTrue(t.running)
        assertEquals(2500L, t.elapsedMs(3500))
        t.toggle(4000)
        assertFalse(t.running)
        assertEquals(3000L, t.elapsedMs(9000)) // keeps showing the length of the finished session
        t.toggle(10000)
        assertEquals(500L, t.elapsedMs(10500)) // a new start begins from zero again
    }
}
