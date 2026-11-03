package dev.milinko.carsensorstestapp.ui

import dev.milinko.carsensorstestapp.model.GraphRange
import dev.milinko.carsensorstestapp.model.GraphUi
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @Test
    fun spanIsInSecondsBelowAMinuteAndMinutesWithSecondsAbove() {
        assertEquals("30 s", formatSpan(30_000L))
        assertEquals("15 s", formatSpan(15_000L))
        assertEquals("5:00", formatSpan(300_000L))
        assertEquals("2:30", formatSpan(150_000L))
    }

    @Test
    fun rollingRangesAreLabelledRelativeToNow() {
        val g = GraphUi(range = GraphRange.SEC_30, fromMs = 70_000L, toMs = 100_000L)
        assertEquals(Triple("-30 s", "-15 s", "sad"), graphAxisLabels(g))
        val g5 = GraphUi(range = GraphRange.MIN_5, fromMs = 0L, toMs = 300_000L)
        assertEquals(Triple("-5:00", "-2:30", "sad"), graphAxisLabels(g5))
    }

    @Test
    fun wholeSessionIsLabelledWithTheOnScreenTimerClock() {
        val g = GraphUi(range = GraphRange.ALL, fromMs = 5_000L, toMs = 125_000L, zeroMs = 5_000L)
        assertEquals(Triple("00:00", "01:00", "02:00"), graphAxisLabels(g))
    }

    @Test
    fun clockNeverShowsNegativeTime() {
        assertEquals("00:00", formatClock(-3_000L))
    }
}
