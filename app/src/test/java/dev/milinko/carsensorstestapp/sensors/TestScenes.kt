package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.RateInfo

/** A phone mounted in some arbitrary orientation, with the vehicle axes it should recover. */
class Mounting {
    val up = Vec3(0.1f, 0.3f, 0.95f).normalizedOrNull()!!
    private val rawForward = Vec3(0.9f, -0.3f, 0.1f)
    val forward = (rawForward - up * (rawForward dot up)).normalizedOrNull()!!
    val left = up cross forward
}

fun gpsFix(speedMs: Float = 10f, accel: Float? = null, accuracyM: Float = 3f) = GpsFix(
    latitude = 44.8, longitude = 20.4, speedMs = speedMs, accuracyM = accuracyM,
    speedAccuracyMs = 0.3f, bearingDeg = null, altitudeM = null,
    accelRaw = accel, accelSmoothed = accel,
    fixElapsedNs = 0L, receivedElapsedNs = 0L, receivedAtMs = 0L,
)

/** Feeds alternating accelerate/brake intervals, as the phone would sense them, and returns the axes. */
fun calibrate(m: Mounting, estimator: ForwardAxisEstimator = ForwardAxisEstimator()): VehicleAxes? {
    repeat(20) { i ->
        val ga = if (i % 2 == 0) 1.5f else -2.0f
        estimator.offer(m.forward * ga, gpsFix(accel = ga))
    }
    return estimator.axes(m.up)
}

val NO_RATE = RateInfo()
