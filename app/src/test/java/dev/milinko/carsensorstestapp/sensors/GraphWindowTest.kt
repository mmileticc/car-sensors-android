package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.GraphRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphWindowTest {
    private val buckets = 240

    @Test
    fun rollingWindowKeepsItsBucketGridWhileTimeAdvances() {
        val width = 30_000L / buckets // 125 ms
        val first = GraphWindow.compute(GraphRange.SEC_30, nowMs = 1_000_000L, zeroMs = 0L, buckets = buckets)
        assertEquals(0L, first.fromMs % width)
        // 100 ms later the grid is either unchanged or has moved by whole buckets, never by a fraction.
        for (step in 1..50) {
            val r = GraphWindow.compute(GraphRange.SEC_30, 1_000_000L + step * 100L, 0L, buckets)
            assertEquals(0L, (r.fromMs - first.fromMs) % width)
            assertEquals(width * buckets, r.toMs - r.fromMs)
        }
    }

    @Test
    fun rollingWindowEndsJustAfterNowAndStartsJustAfterNowMinusWindow() {
        val now = 987_654L
        val width = 300_000L / buckets // 1250 ms
        val r = GraphWindow.compute(GraphRange.MIN_5, now, 0L, buckets)
        assertTrue("to must include now", r.toMs >= now)
        assertTrue("at most one bucket of empty future", r.toMs - now < width)
        assertTrue(r.fromMs >= now - 300_000L)
        assertTrue(r.fromMs - (now - 300_000L) < width)
    }

    @Test
    fun wholeSessionStartsAtTheSessionStartAndCoversEverythingSoFar() {
        val r = GraphWindow.compute(GraphRange.ALL, nowMs = 500_000L, zeroMs = 100_000L, buckets = buckets)
        assertEquals(100_000L, r.fromMs)
        assertTrue(r.toMs >= 500_000L)
    }

    @Test
    fun wholeSessionGridIsStableBetweenWidthSteps() {
        val a = GraphWindow.compute(GraphRange.ALL, 100_000L, 0L, buckets)
        val b = GraphWindow.compute(GraphRange.ALL, 100_100L, 0L, buckets)
        assertEquals(a.toMs - a.fromMs, b.toMs - b.fromMs) // same bucket width for a 100 ms later frame
    }

    @Test
    fun aVeryYoungSessionShowsAtLeastTenSeconds() {
        val r = GraphWindow.compute(GraphRange.ALL, nowMs = 1_000L, zeroMs = 0L, buckets = buckets)
        assertTrue(r.toMs - r.fromMs >= 10_000L)
    }
}
