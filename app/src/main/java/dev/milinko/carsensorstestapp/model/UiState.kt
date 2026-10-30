package dev.milinko.carsensorstestapp.model

/** Everything the screen shows, split by screen section. */
data class UiState(
    val gpsEnabled: Boolean = true,
    val timer: TimerUi = TimerUi(),
    val speed: SpeedUi = SpeedUi(),
    val accel: AccelUi = AccelUi(),
    val turn: TurnUi = TurnUi(),
    val vibration: VibrationUi = VibrationUi(),
    val diagnostics: DiagnosticsUi = DiagnosticsUi(),
)

data class TimerUi(
    val running: Boolean = false,
    val elapsedMs: Long = 0L,
    /** Where the current session is written (relative to shared storage), while recording. */
    val sessionPath: String? = null,
    val linesWritten: Long = 0L,
    /** Last problem starting or writing a session; null if everything is fine. */
    val error: String? = null,
)

data class SpeedUi(
    val kmh: Float? = null,
    val gpsAccuracyM: Float? = null,
    val speedAccuracyKmh: Float? = null,
)

/** [sensor] is null until the "forward" axis is calibrated. */
data class AccelUi(val gps: Float? = null, val sensor: Float? = null)

data class TurnUi(
    val inTurn: Boolean = false,
    val yawDegS: Float = 0f,
    val last: TurnInfo? = null,
    val nowMs: Long = 0L,
    /** Lateral acceleration, positive = left; null until the axes are calibrated. */
    val lateral: Float? = null,
)

data class TurnInfo(
    val left: Boolean,
    val angleDeg: Float,
    val durationS: Float,
    val peakLateral: Float,
    val kind: TurnKind,
    val endedAtMs: Long,
)

enum class TurnKind(val label: String) { CURVE("krivina"), INTERSECTION("raskrsnica") }

data class VibrationUi(val current: Float = 0f, val history: List<Float> = emptyList())

data class RateInfo(val hz: Float = 0f, val jitterMs: Float = 0f)

data class DiagnosticsUi(
    val accelerometer: RateInfo = RateInfo(),
    val gyroscope: RateInfo = RateInfo(),
    val gps: RateInfo = RateInfo(),
    val gravityFromSensor: Boolean = false,
    val axesCalibrated: Boolean = false,
)
