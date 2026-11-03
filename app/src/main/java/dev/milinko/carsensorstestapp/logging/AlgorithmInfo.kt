package dev.milinko.carsensorstestapp.logging

import dev.milinko.carsensorstestapp.sensors.SpanDetector
import dev.milinko.carsensorstestapp.sensors.VibrationMeter

/** Human-readable settings of the on-phone algorithms, written into session.json. */
object AlgorithmInfo {
    fun descriptions(): Map<String, String> = linkedMapOf(
        "filters" to "2nd-order Butterworth, designed for the measured accelerometer rate, 2 s warm-up",
        "vib_engine" to "all axes above ${VibrationMeter.ENGINE_HP_HZ} Hz, RMS per 100 ms",
        "vib_road" to "vertical axis, ${VibrationMeter.ROAD_HP_HZ} to ${VibrationMeter.ROAD_LP_HZ} Hz, RMS per 100 ms",
        "marker_span" to "highest road-band point between ${SpanDetector.SEARCH_BEFORE_MS / 1000f} s and " +
            "${SpanDetector.TAP_SHOCK_MS / 1000f} s before the press, if it exceeds the median of the calm " +
            "stretches before/after by at least ${SpanDetector.MIN_RISE} m/s2",
    )
}
