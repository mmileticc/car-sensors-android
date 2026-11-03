package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.MarkerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTrackerTest {
    private fun calm(): VibrationTimeline {
        val t = VibrationTimeline()
        for (i in 0 until 400) t.add(i * 100L, 1f, 0.2f + if (i % 2 == 0) 0.02f else -0.02f)
        return t
    }

    @Test
    fun idleTogglesAndAnOngoingIdleReachesNow() {
        val e = EventTracker()
        assertTrue(e.toggleIdle(5_000L))
        assertTrue(e.idleActive)
        val (idle, _) = e.overlays(0L, 20_000L, nowMs = 9_000L)
        assertEquals(1, idle.size)
        assertEquals(9_000L, idle[0].endMs)
        assertFalse(e.toggleIdle(10_000L))
        assertFalse(e.idleActive)
        assertEquals(10_000L, e.overlays(0L, 20_000L, 12_000L).first[0].endMs)
    }

    @Test
    fun markerIsFinalizedOnlyAfterEnoughDataFollows() {
        val tl = calm()
        val e = EventTracker()
        e.addMarker(MarkerKind.RUPA, nowMs = 20_000L)
        assertTrue(e.finalizeDue(nowMs = 23_000L, timeline = tl).isEmpty())
        val done = e.finalizeDue(nowMs = 25_500L, timeline = tl)
        assertEquals(1, done.size)
        assertEquals(MarkerKind.RUPA, done[0].kind)
        assertNull(done[0].span) // nothing stood out in a calm signal
        assertTrue(e.finalizeDue(nowMs = 30_000L, timeline = tl).isEmpty()) // not reported twice
    }

    @Test
    fun forceFinalizesEverythingAtSessionEnd() {
        val e = EventTracker()
        e.addMarker(MarkerKind.LEZECI, nowMs = 20_000L)
        assertEquals(1, e.finalizeDue(nowMs = 20_100L, timeline = calm(), force = true).size)
    }

    @Test
    fun overlaysIncludeOnlyWhatTouchesTheVisibleWindow() {
        val e = EventTracker()
        e.addMarker(MarkerKind.OSTALO, nowMs = 5_000L)
        e.addMarker(MarkerKind.RUPA, nowMs = 25_000L)
        val markers = e.overlays(20_000L, 30_000L, 30_000L).second
        assertEquals(1, markers.size)
        assertEquals(MarkerKind.RUPA, markers[0].kind)
    }

    @Test
    fun lastLabelIsRememberedForTheOnScreenFlash() {
        val e = EventTracker()
        assertNull(e.lastLabel)
        e.addMarker(MarkerKind.LEZECI, nowMs = 1_000L)
        assertEquals("LEŽEĆI", e.lastLabel)
        assertEquals(1_000L, e.lastAtMs)
        e.clear()
        assertNull(e.lastLabel)
    }
}
