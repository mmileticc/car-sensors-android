package dev.milinko.carsensorstestapp.sensors

/** One GPS reading, with acceleration derived from the speed difference of two consecutive readings. */
data class GpsFix(
    val speedMs: Float,
    val accuracyM: Float?,
    val speedAccuracyMs: Float?,
    /** Raw acceleration from the last two readings; null for the first reading. */
    val accelRaw: Float?,
    /** Smoothed acceleration, for display. */
    val accelSmoothed: Float?,
    val receivedAtMs: Long,
)
