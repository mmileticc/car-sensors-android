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
    fun vectorRowMatchesAccelGyroGravityHeaders() {
        val row = vectorRow(5L, Vec3(1f, 2f, 3f))
        assertEquals(SessionFormat.ACCEL.columns.size, fields(row))
        assertEquals(SessionFormat.GYRO.columns.size, fields(row))
        assertEquals(SessionFormat.GRAVITY.columns.size, fields(row))
    }

    @Test
    fun gpsRowMatchesHeader() {
        assertEquals(SessionFormat.GPS.columns.size, fields(gpsFix(accel = 1f).toCsvRow()))
        assertEquals(SessionFormat.GPS.columns.size, fields(gpsFix(accel = null).toCsvRow()))
    }

    @Test
    fun derivedRowMatchesHeaderWithAndWithoutAxes() {
        val full = DerivedSample(
            1L, 100L, 10f, 3f, 0.3f, 0.5f, 0.4f, 1f, 0.2f, 0.01f, 0.02f, true,
            Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f), 400f, 400f,
        )
        val empty = DerivedSample(
            1L, null, null, null, null, null, null, null, 0f, 0f, 0f, false,
            null, null, null, 0f, 0f,
        )
        assertEquals(SessionFormat.DERIVED.columns.size, fields(full.toCsvRow()))
        assertEquals(SessionFormat.DERIVED.columns.size, fields(empty.toCsvRow()))
    }

    @Test
    fun speedTimesYawIsTheProductAndEmptyWithoutGps() {
        val s = DerivedSample(
            1L, null, 10f, null, null, null, null, null, 0.3f, 0f, 0f, false, null, null, null, 0f, 0f,
        )
        assertEquals(3f, s.speedTimesYaw!!, 1e-6f)
        assertTrue(s.copy(speedMs = null).speedTimesYaw == null)
    }

    @Test
    fun deviceTurnAndMarkerRowsMatchHeaders() {
        assertEquals(SessionFormat.DEVICE.columns.size, fields(deviceRow(1L, DeviceReading(30.5f, 80, 0))))
        assertEquals(SessionFormat.DEVICE.columns.size, fields(deviceRow(1L, DeviceReading(null, null, null))))
        val turn = TurnInfo(true, 87f, 5f, 3f, TurnKind.INTERSECTION, 12_000L)
        assertEquals(SessionFormat.EVENTS.columns.size, fields(turn.toCsvRow()))
        assertEquals(SessionFormat.EVENTS.columns.size, fields(markerRow(1L, "session_start")))
    }

    @Test
    fun turnTimestampIsConvertedFromMillisToNanos() {
        val turn = TurnInfo(false, 90f, 4f, 2f, TurnKind.CURVE, 12_000L)
        assertEquals("12000000000", turn.toCsvRow().split(",")[0])
    }
}
