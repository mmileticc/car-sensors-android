package dev.milinko.carsensorstestapp.sensors

/** One GPS reading, with acceleration derived from the speed difference of two consecutive readings. */
data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val speedMs: Float,
    val accuracyM: Float?,
    val speedAccuracyMs: Float?,
    val bearingDeg: Float?,
    val altitudeM: Double?,
    /** Raw acceleration from the last two readings; null for the first reading. */
    val accelRaw: Float?,
    /** Smoothed acceleration, for display. */
    val accelSmoothed: Float?,
    /** Time of the fix, SystemClock.elapsedRealtimeNanos() base. */
    val fixElapsedNs: Long,
    /** When the app received the fix, SystemClock.elapsedRealtimeNanos() base. */
    val receivedElapsedNs: Long,
    /** Same moment as [receivedElapsedNs], in milliseconds, for age checks. */
    val receivedAtMs: Long,
)
