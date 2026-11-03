package dev.milinko.carsensorstestapp.logging

import dev.milinko.carsensorstestapp.math.Vec3

/** One row of derived_10hz.csv; see [SessionFormat.DERIVED] for the meaning of the fields. */
data class DerivedSample(
    val tNs: Long,
    val gpsAgeMs: Long?,
    val speedMs: Float?,
    val gpsAccuracyM: Float?,
    val speedAccuracyMs: Float?,
    val gpsAccel: Float?,
    val longAccel: Float?,
    val latAccel: Float?,
    val yawRate: Float,
    val vibTotal: Float,
    val vibEngine: Float,
    val vibRoad: Float,
    val inTurn: Boolean,
    val up: Vec3?,
    val forward: Vec3?,
    val left: Vec3?,
    val accelHz: Float,
    val gyroHz: Float,
) {
    /** Speed times yaw rate: an independent estimate of the lateral acceleration. */
    val speedTimesYaw: Float? get() = speedMs?.let { it * yawRate }
}
