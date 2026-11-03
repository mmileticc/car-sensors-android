package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.TimeSpan

/**
 * Finds the stretch of raised road vibration that a marker refers to. The driver presses the
 * button after the bump, so the search looks backwards from the marker. The level before and
 * after is the baseline; a region counts only if it rises clearly above it.
 */
object SpanDetector {

    fun detect(timeline: VibrationTimeline, markerMs: Long): TimeSpan? {
        val s = timeline.roadSlice(markerMs - BASELINE_BEFORE_MS, markerMs + BASELINE_AFTER_END_MS)
        if (s.values.isEmpty()) return null

        val searchFrom = markerMs - SEARCH_BEFORE_MS
        val searchTo = markerMs - TAP_SHOCK_MS
        val baseline = baseline(s, markerMs) ?: return null

        var peak = -1
        for (i in s.values.indices) {
            val t = s.times[i]
            if (t in searchFrom..searchTo && (peak < 0 || s.values[i] > s.values[peak])) peak = i
        }
        if (peak < 0) return null
        val rise = s.values[peak] - baseline
        if (rise < MIN_RISE) return null

        val threshold = baseline + maxOf(MIN_RISE, RELATIVE_THRESHOLD * rise)
        var left = peak
        var right = peak
        // Walk outwards, bridging short dips below the threshold.
        while (true) {
            val next = nextAbove(s, left, -1, threshold)
            if (next < 0) break
            left = next
        }
        while (true) {
            val next = nextAbove(s, right, +1, threshold)
            if (next < 0 || s.times[next] > markerMs) break
            right = next
        }
        return TimeSpan(s.times[left], s.times[right] + WINDOW_MS)
    }

    /** Median of the calm stretches before and after the search window; null if there is too little data. */
    private fun baseline(s: VibrationTimeline.Series, markerMs: Long): Float? {
        val calm = ArrayList<Float>()
        for (i in s.values.indices) {
            val t = s.times[i]
            val before = t < markerMs - SEARCH_BEFORE_MS
            val after = t >= markerMs + BASELINE_AFTER_START_MS
            if (before || after) calm.add(s.values[i])
        }
        if (calm.size < MIN_BASELINE_POINTS) return null
        calm.sort()
        return calm[calm.size / 2]
    }

    /** Index of the nearest point above [threshold] in [dir] within the allowed gap, else -1. */
    private fun nextAbove(s: VibrationTimeline.Series, from: Int, dir: Int, threshold: Float): Int {
        var j = from + dir
        while (j in s.values.indices && kotlin.math.abs(s.times[j] - s.times[from]) <= MAX_GAP_MS) {
            if (s.values[j] > threshold) return j
            j += dir
        }
        return -1
    }

    private const val WINDOW_MS = 100L
    internal const val SEARCH_BEFORE_MS = 5_000L
    internal const val TAP_SHOCK_MS = 300L
    private const val BASELINE_BEFORE_MS = 12_000L
    private const val BASELINE_AFTER_START_MS = 1_000L
    private const val BASELINE_AFTER_END_MS = 4_000L
    private const val MIN_BASELINE_POINTS = 10
    internal const val MIN_RISE = 0.4f
    private const val RELATIVE_THRESHOLD = 0.25f
    private const val MAX_GAP_MS = 300L
}
