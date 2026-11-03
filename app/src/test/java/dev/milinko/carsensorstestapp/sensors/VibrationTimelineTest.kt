package dev.milinko.carsensorstestapp.sensors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationTimelineTest {
    @Test
    fun bucketMaxKeepsTheLargestValueAndMarksEmptyBucketsAsNaN() {
        val t = VibrationTimeline()
        for (i in 0 until 10) t.add(i * 100L, engineRms = i.toFloat(), roadRms = 10f - i)
        t.add(2_500L, 99f, 99f) // lands in the third bucket
        val b = t.bucketMax(0L, 4000L, 4) // buckets of 1 s: [0,1) [1,2) [2,3) [3,4)
        assertEquals(9f, b.engine[0], 1e-6f)  // max of 0..9 in the first second
        assertTrue(b.engine[1].isNaN())
        assertEquals(99f, b.engine[2], 1e-6f)
        assertTrue(b.engine[3].isNaN())
        assertEquals(10f, b.road[0], 1e-6f)
    }

    @Test
    fun sliceReturnsOnlyPointsInRange() {
        val t = VibrationTimeline()
        for (i in 0 until 100) t.add(i * 100L, 0f, i.toFloat())
        val s = t.roadSlice(2_000L, 2_500L)
        assertEquals(6, s.values.size) // 2000, 2100 ... 2500
        assertEquals(20f, s.values.first(), 1e-6f)
        assertEquals(25f, s.values.last(), 1e-6f)
    }

    @Test
    fun oldestHalfIsDroppedAtCapacityAndTimeStaysSorted() {
        val t = VibrationTimeline(maxPoints = 1000)
        for (i in 0 until 1500) t.add(i * 100L, 0f, i.toFloat())
        assertTrue("size was ${t.size}", t.size <= 1000)
        assertTrue("the oldest points must be gone", t.firstMs!! > 0L)
        val s = t.roadSlice(0L, 1_000_000L)
        assertEquals(1499f, s.values.last(), 1e-6f)
        for (i in 1 until s.times.size) assertTrue(s.times[i] > s.times[i - 1])
    }

    @Test
    fun clearEmptiesTheTimeline() {
        val t = VibrationTimeline()
        t.add(0L, 1f, 1f)
        t.clear()
        assertEquals(0, t.size)
    }
}
