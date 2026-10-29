package dev.milinko.carsensorstestapp.ui

import java.util.Locale

/** Number with a fixed count of decimals (dot separator, same as in the logs); "--" when unknown. */
fun formatNumber(v: Float?, decimals: Int = 1): String =
    if (v == null) "--" else String.format(Locale.US, "%.${decimals}f", v)

fun formatSigned(v: Float?, decimals: Int = 2): String =
    if (v == null) "--" else String.format(Locale.US, "%+.${decimals}f", v)

fun formatClock(ms: Long): String {
    val s = ms / 1000
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}
