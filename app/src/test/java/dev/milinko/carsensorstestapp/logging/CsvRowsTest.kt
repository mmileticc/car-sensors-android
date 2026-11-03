package dev.milinko.carsensorstestapp.logging

import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.model.TurnKind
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
}
