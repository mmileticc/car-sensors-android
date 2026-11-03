package dev.milinko.carsensorstestapp.sensors

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpanDetectorTest {
    /** 60 s of road-band values at 10 Hz: a calm baseline plus the given bursts (startMs, endMs, height). */
    private fun timeline(vararg bursts: Triple<Long, Long, Float>, baseline: Float = 0.2f): VibrationTimeline {
        val t = VibrationTimeline()
        for (i in 0 until 600) {
            val ms = 10_000L + i * 100L
            var v = baseline + if (i % 2 == 0) 0.02f else -0.02f
            for ((from, to, h) in bursts) if (ms in from until to) v = h
            t.add(ms, 1.5f, v)
        }
        return t
    }

    @Test
    fun findsTheBumpTheDriverMarkedHalfASecondLater() {
        val tl = timeline(Triple(30_000L, 30_800L, 1.5f))
        val span = SpanDetector.detect(tl, markerMs = 31_300L)
        assertNotNull(span)
        val found = span!!
        assertTrue("start was ${found.startMs}", kotlin.math.abs(found.startMs - 30_000L) <= 150L)
        assertTrue("end was ${found.endMs}", kotlin.math.abs(found.endMs - 30_900L) <= 250L)
    }

    @Test
    fun picksTheStrongestOfTwoBumps() {
        val tl = timeline(Triple(28_000L, 28_300L, 0.9f), Triple(30_000L, 30_400L, 2.5f))
        val span = SpanDetector.detect(tl, markerMs = 31_000L)!!
        assertTrue(span.startMs in 29_800L..30_100L)
    }

    @Test
    fun noRiseMeansNoSpan() {
        assertNull(SpanDetector.detect(timeline(), markerMs = 31_000L))
    }

    @Test
    fun aTapShockRightAtTheMarkerIsNotMistakenForABump() {
        val tl = timeline(Triple(31_000L, 31_300L, 3.0f)) // the finger hitting the phone
        assertNull(SpanDetector.detect(tl, markerMs = 31_000L))
    }

    @Test
    fun bridgesAShortDipInsideOneBump() {
        val tl = timeline(Triple(30_000L, 30_400L, 1.5f), Triple(30_500L, 30_900L, 1.4f)) // 0.1 s dip between
        val span = SpanDetector.detect(tl, markerMs = 31_400L)!!
        assertTrue("span was $span", span.endMs - span.startMs >= 800L)
    }

    @Test
    fun tooLittleDataGivesNothing() {
        val t = VibrationTimeline()
        for (i in 0 until 20) t.add(30_000L + i * 100L, 0f, 1f)
        assertNull(SpanDetector.detect(t, markerMs = 31_500L))
    }

    @Test
    fun aRiseThatIsOnlyRoadNoiseIsNotABump() {
        // Found on a real drive: with a 0.25 m/s2 minimum, 60% of presses after plain road noise
        // (peaks 0.4 to 0.6 over a baseline of 0.22) got a highlighted region.
        val tl = timeline(Triple(30_000L, 30_300L, 0.55f), baseline = 0.22f)
        assertNull(SpanDetector.detect(tl, markerMs = 31_000L))
    }
}
