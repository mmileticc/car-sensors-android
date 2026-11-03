package dev.milinko.carsensorstestapp.logging

import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.model.TurnKind
import dev.milinko.carsensorstestapp.sensors.GpsFix
import dev.milinko.carsensorstestapp.sensors.gpsFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every row must have as many fields as its file header has columns. */
class CsvRowsTest {
    private fun fields(row: String) = row.split(",").size

    @Test
    fun vectorRowMatchesAccelAndGyroHeaders() {
        val row = vectorRow(5L, Vec3(1f, 2f, 3f))
        assertEquals(SessionFormat.ACCEL.columns.size, fields(row))
        assertEquals(SessionFormat.GYRO.columns.size, fields(row))
    }

    @Test
    fun gpsRowMatchesHeader() {
        assertEquals(SessionFormat.GPS.columns.size, fields(gpsFix(accel = 1f).toCsvRow()))
        assertEquals(SessionFormat.GPS.columns.size, fields(gpsFix(accel = null).toCsvRow()))
    }

    private fun sample(speedMs: Float? = 10f, axes: Boolean = true) = DerivedSample(
        tNs = 1L, gpsAgeMs = speedMs?.let { 100L }, speedMs = speedMs, gpsAccuracyM = speedMs?.let { 3f },
        speedAccuracyMs = speedMs?.let { 0.3f }, gpsAccel = null, longAccel = null, latAccel = null,
        yawRate = 0.3f, vibTotal = 1f, vibEngine = 0.9f, vibRoad = 0.2f, inTurn = true,
        up = if (axes) Vec3(0f, 0f, 1f) else null,
        forward = if (axes) Vec3(1f, 0f, 0f) else null,
        left = if (axes) Vec3(0f, 1f, 0f) else null,
        accelHz = 420f, gyroHz = 420f,
    )

    @Test
    fun derivedRowMatchesHeaderWithAndWithoutAxes() {
        assertEquals(SessionFormat.DERIVED.columns.size, fields(sample().toCsvRow()))
        assertEquals(SessionFormat.DERIVED.columns.size, fields(sample(speedMs = null, axes = false).toCsvRow()))
    }

    @Test
    fun speedTimesYawIsTheProductAndEmptyWithoutGps() {
        assertEquals(3f, sample().speedTimesYaw!!, 1e-6f)
        assertTrue(sample(speedMs = null).speedTimesYaw == null)
    }

    @Test
    fun deviceTurnAndMarkerRowsMatchHeaders() {
        assertEquals(SessionFormat.DEVICE.columns.size, fields(deviceRow(1L, DeviceReading(30.5f, 80, 0))))
        assertEquals(SessionFormat.DEVICE.columns.size, fields(deviceRow(1L, DeviceReading(null, null, null))))
        val turn = TurnInfo(true, 87f, 5f, 3f, TurnKind.INTERSECTION, 12_000L)
        assertEquals(SessionFormat.EVENTS.columns.size, fields(turn.toCsvRow()))
        assertEquals(SessionFormat.EVENTS.columns.size, fields(eventRow(1L, "session_start")))
        assertEquals(SessionFormat.EVENTS.columns.size, fields(eventRow(1L, "marker", "pothole")))
        assertEquals(SessionFormat.EVENTS.columns.size, fields(eventRow(1L, "marker_span", "pothole", 0.8f)))
    }

    @Test
    fun turnTimestampIsConvertedFromMillisToNanos() {
        val turn = TurnInfo(false, 90f, 4f, 2f, TurnKind.CURVE, 12_000L)
        assertEquals("12000000000", turn.toCsvRow().split(",")[0])
    }

    @Test
    fun eventRowPutsKindAndDurationInTheirColumns() {
        val cols = SessionFormat.EVENTS.columns
        val row = eventRow(7L, "marker_span", "speed_bump", 0.8f).split(",")
        assertEquals("marker_span", row[cols.indexOf("type")])
        assertEquals("0.8", row[cols.indexOf("duration_s")])
        assertEquals("speed_bump", row[cols.indexOf("kind")])
        assertEquals("", row[cols.indexOf("direction")])
    }

    @Test
    fun everyDerivedValueLandsInTheColumnWithItsName() {
        val sample = DerivedSample(
            tNs = 11L, gpsAgeMs = 22L, speedMs = 3.5f, gpsAccuracyM = 4.5f, speedAccuracyMs = 5.5f,
            gpsAccel = 6.5f, longAccel = 7.5f, latAccel = 8.5f, yawRate = 9.5f,
            vibTotal = 10.5f, vibEngine = 11.5f, vibRoad = 12.5f, inTurn = true,
            up = Vec3(13.5f, 14.5f, 15.5f), forward = Vec3(16.5f, 17.5f, 18.5f), left = Vec3(19.5f, 20.5f, 21.5f),
            accelHz = 22.5f, gyroHz = 23.5f,
        )
        val cols = SessionFormat.DERIVED.columns
        val row = sample.toCsvRow().split(",")
        fun at(name: String) = row[cols.indexOf(name)]
        assertEquals("11", at("t_ns"))
        assertEquals("22", at("gps_age_ms"))
        assertEquals("3.5", at("speed_ms"))
        assertEquals("4.5", at("gps_acc_m"))
        assertEquals("5.5", at("speed_acc_ms"))
        assertEquals("6.5", at("gps_accel_ms2"))
        assertEquals("7.5", at("long_accel_ms2"))
        assertEquals("8.5", at("lat_accel_ms2"))
        assertEquals("9.5", at("yaw_rate_rad_s"))
        assertEquals("10.5", at("vib_total_ms2"))
        assertEquals("11.5", at("vib_engine_ms2"))
        assertEquals("12.5", at("vib_road_ms2"))
        assertEquals("1", at("in_turn"))
        assertEquals("1", at("axes_calibrated"))
        assertEquals("13.5", at("up_x")); assertEquals("15.5", at("up_z"))
        assertEquals("16.5", at("fwd_x")); assertEquals("18.5", at("fwd_z"))
        assertEquals("19.5", at("left_x")); assertEquals("21.5", at("left_z"))
        assertEquals("22.5", at("acc_hz"))
        assertEquals("23.5", at("gyro_hz"))
        assertEquals("33.25", at("speed_x_yaw_ms2"))
    }

    @Test
    fun everyGpsValueLandsInTheColumnWithItsName() {
        val fix = GpsFix(
            latitude = 44.5, longitude = 20.25, speedMs = 3.5f, accuracyM = 4.5f, speedAccuracyMs = 5.5f,
            bearingDeg = 6.5f, altitudeM = 7.5, accelRaw = 8.5f, accelSmoothed = 9.5f,
            fixElapsedNs = 111L, receivedElapsedNs = 222L, receivedAtMs = 333L,
        )
        val cols = SessionFormat.GPS.columns
        val row = fix.toCsvRow().split(",")
        fun at(name: String) = row[cols.indexOf(name)]
        assertEquals("111", at("t_ns")); assertEquals("222", at("received_ns"))
        assertEquals("44.5", at("lat")); assertEquals("20.25", at("lon"))
        assertEquals("3.5", at("speed_ms")); assertEquals("5.5", at("speed_acc_ms")); assertEquals("4.5", at("acc_m"))
        assertEquals("6.5", at("bearing_deg")); assertEquals("7.5", at("altitude_m"))
        assertEquals("8.5", at("accel_raw_ms2")); assertEquals("9.5", at("accel_smoothed_ms2"))
    }
}
