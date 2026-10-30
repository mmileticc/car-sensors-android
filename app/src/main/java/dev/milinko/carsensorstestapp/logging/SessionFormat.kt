package dev.milinko.carsensorstestapp.logging

/** Describes one CSV file of a session; the same description is written into session.json. */
class CsvSpec(val fileName: String, val columns: List<String>, val description: String) {
    val header: String get() = columns.joinToString(",")
}

/**
 * Layout of a recorded session. All timestamps (`t_ns`) are in the
 * SystemClock.elapsedRealtimeNanos() time base, the same base as sensor events.
 */
object SessionFormat {
    const val VERSION = 1
    const val ROOT_DIR = "Documents/CarSensors"

    val ACCEL = CsvSpec(
        "accel.csv", listOf("t_ns", "x", "y", "z"),
        "Raw accelerometer (TYPE_ACCELEROMETER), phone axes, m/s^2, includes gravity.",
    )
    val GYRO = CsvSpec(
        "gyro.csv", listOf("t_ns", "x", "y", "z"),
        "Raw gyroscope (TYPE_GYROSCOPE), phone axes, rad/s.",
    )
    val GRAVITY = CsvSpec(
        "gravity.csv", listOf("t_ns", "x", "y", "z"),
        "TYPE_GRAVITY vector, phone axes, m/s^2. At rest it equals the accelerometer reading, so it points up.",
    )
    val GPS = CsvSpec(
        "gps.csv",
        listOf(
            "t_ns", "received_ns", "lat", "lon", "speed_ms", "speed_acc_ms", "acc_m",
            "bearing_deg", "altitude_m", "accel_raw_ms2", "accel_smoothed_ms2",
        ),
        "GPS fixes. t_ns = fix time, received_ns = when the app got it. accel_* = acceleration " +
            "derived from the speed difference of consecutive fixes (empty for the first fix).",
    )
    val DERIVED = CsvSpec(
        "derived_10hz.csv",
        listOf(
            "t_ns", "gps_age_ms", "speed_ms", "gps_acc_m", "speed_acc_ms", "gps_accel_ms2",
            "long_accel_ms2", "lat_accel_ms2", "yaw_rate_rad_s", "speed_x_yaw_ms2",
            "vib_rms_ms2", "vib_smoothed_ms2", "in_turn", "axes_calibrated",
            "up_x", "up_y", "up_z", "fwd_x", "fwd_y", "fwd_z", "left_x", "left_y", "left_z",
            "acc_hz", "gyro_hz",
        ),
        "Values computed live on the phone, 10 Hz. long = positive forward, lat = positive left, " +
            "yaw = positive left turn. speed_x_yaw_ms2 = speed * yaw rate, which should match lat_accel. " +
            "Axis vectors are in phone coordinates (empty until calibrated).",
    )
    val DEVICE = CsvSpec(
        "device.csv", listOf("t_ns", "battery_temp_c", "battery_pct", "thermal_status"),
        "1 Hz device state. thermal_status: PowerManager THERMAL_STATUS_* (0 none ... 6 shutdown).",
    )
    val EVENTS = CsvSpec(
        "events.csv",
        listOf("t_ns", "type", "direction", "angle_deg", "duration_s", "peak_lateral_ms2", "kind"),
        "Session start/stop and detected turns. For turns, t_ns is when the end was detected " +
            "(about 1 s after the motion ended).",
    )

    val ALL = listOf(ACCEL, GYRO, GRAVITY, GPS, DERIVED, DEVICE, EVENTS)
    const val METADATA_FILE = "session.json"
}
