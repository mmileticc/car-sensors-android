package dev.milinko.carsensorstestapp.ui

import dev.milinko.carsensorstestapp.model.GraphRange
import dev.milinko.carsensorstestapp.model.GraphUi
import java.util.Locale

/** Number with a fixed count of decimals (dot separator, same as in the logs); "--" when unknown. */
fun formatNumber(v: Float?, decimals: Int = 1): String =
    if (v == null) "--" else String.format(Locale.US, "%.${decimals}f", v)

fun formatSigned(v: Float?, decimals: Int = 2): String =
    if (v == null) "--" else String.format(Locale.US, "%+.${decimals}f", v)

fun formatClock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

/** Length of a time span for axis labels: "30 s" below a minute, "2:30" from a minute up. */
fun formatSpan(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s < 60) "$s s" else String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

/** Left, middle and right label of the graph's time axis. */
fun graphAxisLabels(g: GraphUi): Triple<String, String, String> {
    val span = g.toMs - g.fromMs
    return if (g.range == GraphRange.ALL) {
        // whole session: time since the start of the recording, the same clock as the on-screen timer
        Triple(
            formatClock(g.fromMs - g.zeroMs),
            formatClock(g.fromMs + span / 2 - g.zeroMs),
            formatClock(g.toMs - g.zeroMs),
        )
    } else {
        Triple("-" + formatSpan(span), "-" + formatSpan(span / 2), "sad")
    }
}
