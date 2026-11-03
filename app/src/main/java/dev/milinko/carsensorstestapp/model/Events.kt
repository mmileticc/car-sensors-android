package dev.milinko.carsensorstestapp.model

/** A button the driver can press while driving; each press is a labelled point in time. */
enum class MarkerKind(val label: String, val csvName: String) {
    RUPA("RUPA", "pothole"),
    LEZECI("LEŽEĆI", "speed_bump"),
    OSTALO("OSTALO", "other"),
}

/** Time range in SystemClock.elapsedRealtime() milliseconds. */
data class TimeSpan(val startMs: Long, val endMs: Long)

/** A marker on the graph; [span] is the stretch where the road vibration was raised, if one was found. */
data class MarkerOverlay(val kind: MarkerKind, val atMs: Long, val span: TimeSpan?)

/** How much history the vibration graph shows; [windowMs] is null for the whole session. */
enum class GraphRange(val label: String, val windowMs: Long?) {
    SEC_30("30 s", 30_000L),
    MIN_5("5 min", 300_000L),
    ALL("Sve", null),
}
