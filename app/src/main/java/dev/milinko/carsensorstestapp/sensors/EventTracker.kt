package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.model.MarkerKind
import dev.milinko.carsensorstestapp.model.MarkerOverlay
import dev.milinko.carsensorstestapp.model.TimeSpan

/**
 * Keeps the driver's button presses: idle ("lero") intervals and point markers. A marker's
 * raised-vibration region is found only after enough data has arrived to know the level afterwards.
 */
class EventTracker {

    class Finalized(val kind: MarkerKind, val atMs: Long, val span: TimeSpan?)

    private class Marker(val kind: MarkerKind, val atMs: Long) {
        var span: TimeSpan? = null
        var done = false
    }

    private var idleStartMs: Long? = null
    private val idleSpans = ArrayList<TimeSpan>()
    private val markers = ArrayList<Marker>()

    /** The last button press, shown briefly on screen so it also appears in the screen recording. */
    var lastLabel: String? = null
        private set
    var lastAtMs = 0L
        private set

    val idleActive: Boolean get() = idleStartMs != null

    fun clear() {
        idleStartMs = null
        idleSpans.clear()
        markers.clear()
        lastLabel = null
    }

    /** Returns true if idle started, false if it just ended. */
    fun toggleIdle(nowMs: Long): Boolean {
        val start = idleStartMs
        return if (start == null) {
            idleStartMs = nowMs
            lastLabel = "LERO počelo"
            lastAtMs = nowMs
            true
        } else {
            idleSpans.add(TimeSpan(start, nowMs))
            idleStartMs = null
            lastLabel = "LERO završeno"
            lastAtMs = nowMs
            false
        }
    }

    fun addMarker(kind: MarkerKind, nowMs: Long) {
        markers.add(Marker(kind, nowMs))
        lastLabel = kind.label
        lastAtMs = nowMs
    }

    /** Detects regions for markers old enough to have data after them; [force] does it for all (session end). */
    fun finalizeDue(nowMs: Long, timeline: VibrationTimeline, force: Boolean = false): List<Finalized> {
        val out = ArrayList<Finalized>()
        for (m in markers) {
            if (m.done || (!force && nowMs - m.atMs < FINALIZE_AFTER_MS)) continue
            m.span = SpanDetector.detect(timeline, m.atMs)
            m.done = true
            out.add(Finalized(m.kind, m.atMs, m.span))
        }
        return out
    }

    /** Idle intervals (the running one reaches [nowMs]) and markers that touch [fromMs, toMs]. */
    fun overlays(fromMs: Long, toMs: Long, nowMs: Long): Pair<List<TimeSpan>, List<MarkerOverlay>> {
        val idle = ArrayList<TimeSpan>(idleSpans)
        idleStartMs?.let { idle.add(TimeSpan(it, nowMs)) }
        val visibleIdle = idle.filter { it.endMs >= fromMs && it.startMs <= toMs }
        val visibleMarkers = markers
            .filter { it.atMs in fromMs..toMs || (it.span?.let { s -> s.endMs >= fromMs && s.startMs <= toMs } == true) }
            .map { MarkerOverlay(it.kind, it.atMs, it.span) }
        return visibleIdle to visibleMarkers
    }

    private companion object {
        const val FINALIZE_AFTER_MS = 5_000L
    }
}
