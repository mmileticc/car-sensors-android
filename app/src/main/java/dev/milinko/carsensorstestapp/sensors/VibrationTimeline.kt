package dev.milinko.carsensorstestapp.sensors

import kotlin.math.max

/**
 * Append-only history of the two vibration bands, one point per 100 ms window, for the whole
 * session. Only the engine thread touches it. When [maxPoints] is reached the oldest half is dropped.
 */
class VibrationTimeline(private val maxPoints: Int = MAX_POINTS) {
    private var times = LongArray(INITIAL_CAPACITY)
    private var engine = FloatArray(INITIAL_CAPACITY)
    private var road = FloatArray(INITIAL_CAPACITY)

    var size = 0
        private set

    val firstMs: Long? get() = if (size == 0) null else times[0]

    fun clear() {
        size = 0
    }

    fun add(tMs: Long, engineRms: Float, roadRms: Float) {
        if (size == maxPoints) dropOldestHalf()
        if (size == times.size) grow()
        times[size] = tMs
        engine[size] = engineRms
        road[size] = roadRms
        size++
    }

    /** Maximum of each band per equally wide time bucket in [fromMs, toMs); NaN where a bucket has no data. */
    class Buckets(val engine: FloatArray, val road: FloatArray)

    fun bucketMax(fromMs: Long, toMs: Long, count: Int): Buckets {
        val e = FloatArray(count) { Float.NaN }
        val r = FloatArray(count) { Float.NaN }
        val span = max(1L, toMs - fromMs)
        var i = lowerBound(fromMs)
        while (i < size && times[i] < toMs) {
            val b = ((times[i] - fromMs) * count / span).toInt().coerceIn(0, count - 1)
            if (e[b].isNaN() || engine[i] > e[b]) e[b] = engine[i]
            if (r[b].isNaN() || road[i] > r[b]) r[b] = road[i]
            i++
        }
        return Buckets(e, r)
    }

    /** Road band samples with time in [fromMs, toMs]. */
    class Series(val times: LongArray, val values: FloatArray)

    fun roadSlice(fromMs: Long, toMs: Long): Series {
        val start = lowerBound(fromMs)
        var end = start
        while (end < size && times[end] <= toMs) end++
        return Series(times.copyOfRange(start, end), road.copyOfRange(start, end))
    }

    /** Index of the first point with time >= [tMs]. */
    private fun lowerBound(tMs: Long): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (times[mid] < tMs) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun grow() {
        val n = times.size * 2
        times = times.copyOf(n)
        engine = engine.copyOf(n)
        road = road.copyOf(n)
    }

    private fun dropOldestHalf() {
        val keep = size / 2
        times.copyInto(times, 0, size - keep, size)
        engine.copyInto(engine, 0, size - keep, size)
        road.copyInto(road, 0, size - keep, size)
        size = keep
    }

    private companion object {
        const val INITIAL_CAPACITY = 4096
        const val MAX_POINTS = 6 * 3600 * 10 // six hours at 10 points per second
    }
}
