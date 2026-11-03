package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.GraphRange

/**
 * Time window of the vibration graph. Bucket boundaries are fixed in absolute time, so a data
 * point stays in the same bucket while the graph scrolls and the line does not shimmer.
 */
object GraphWindow {
    class Result(val fromMs: Long, val toMs: Long)

    private const val MIN_ALL_SPAN_MS = 10_000L
    private const val ALL_WIDTH_STEP_MS = 100L

    fun compute(range: GraphRange, nowMs: Long, zeroMs: Long, buckets: Int): Result {
        val window = range.windowMs
        if (window != null) {
            val width = window / buckets
            // rounded up, so the newest bucket always contains the current moment
            val from = Math.floorDiv(nowMs - window + width - 1, width) * width
            return Result(from, from + width * buckets)
        }
        // Whole session: starts at the session start; the bucket width grows in steps of 100 ms.
        val span = maxOf(MIN_ALL_SPAN_MS, nowMs - zeroMs)
        val perBucket = (span + buckets - 1) / buckets
        val width = (perBucket + ALL_WIDTH_STEP_MS - 1) / ALL_WIDTH_STEP_MS * ALL_WIDTH_STEP_MS
        return Result(zeroMs, zeroMs + width * buckets)
    }
}
