package dev.milinko.carsensorstestapp.logging

import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.sensors.GpsFix

/*
 * One function per CSV file. Each must produce exactly as many fields as the matching
 * CsvSpec in SessionFormat has columns (checked by unit tests).
 */

private const val NS_PER_MS = 1_000_000L

fun vectorRow(tNs: Long, v: Vec3): String = CsvLine().add(tNs).add(v.x).add(v.y).add(v.z).toString()

fun GpsFix.toCsvRow(): String =
    CsvLine().add(fixElapsedNs).add(receivedElapsedNs)
        .add(latitude).add(longitude)
        .add(speedMs).add(speedAccuracyMs).add(accuracyM)
        .add(bearingDeg).add(altitudeM)
        .add(accelRaw).add(accelSmoothed)
        .toString()

fun DerivedSample.toCsvRow(): String =
    CsvLine().add(tNs).add(gpsAgeMs)
        .add(speedMs).add(gpsAccuracyM).add(speedAccuracyMs).add(gpsAccel)
        .add(longAccel).add(latAccel).add(yawRate).add(speedTimesYaw)
        .add(vibTotal).add(vibEngine).add(vibRoad).add(inTurn).add(up != null && forward != null)
        .add(up?.x).add(up?.y).add(up?.z)
        .add(forward?.x).add(forward?.y).add(forward?.z)
        .add(left?.x).add(left?.y).add(left?.z)
        .add(accelHz).add(gyroHz)
        .toString()

fun deviceRow(tNs: Long, r: DeviceReading): String =
    CsvLine().add(tNs).add(r.batteryTempC).add(r.batteryPercent?.toLong()).add(r.thermalStatus?.toLong())
        .toString()

fun TurnInfo.toCsvRow(): String =
    CsvLine().add(endedAtMs * NS_PER_MS).add("turn")
        .add(if (left) "left" else "right")
        .add(angleDeg).add(durationS).add(peakLateral).add(kind.label)
        .toString()

/** One row of events.csv; empty fields stay empty. */
fun eventRow(tNs: Long, type: String, kind: String? = null, durationS: Float? = null): String =
    CsvLine().add(tNs).add(type).blank(2).add(durationS).blank(1).add(kind ?: "").toString()
