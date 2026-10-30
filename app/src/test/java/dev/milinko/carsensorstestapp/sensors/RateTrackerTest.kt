package dev.milinko.carsensorstestapp.sensors

import org.junit.Assert.assertEquals
import org.junit.Test

class RateTrackerTest {
    @Test
    fun steady200HzHasNoJitter() {
        val r = RateTracker(1_000_000_000L)
        for (i in 0..600) r.add(i * 5_000_000L + 1)
        assertEquals(200f, r.rate.hz, 0.5f)
        assertEquals(0f, r.rate.jitterMs, 0.01f)
    }

    @Test
    fun alternatingIntervalsShowAsJitter() {
        val r = RateTracker(1_000_000_000L)
        var t = 1L
        for (i in 0..600) {
            r.add(t)
            t += if (i % 2 == 0) 4_000_000L else 6_000_000L
        }
        assertEquals(200f, r.rate.hz, 1f)
        assertEquals(1f, r.rate.jitterMs, 0.05f)
    }
}
