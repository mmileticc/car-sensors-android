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
    /** True between pressing LERO to start and to end an idle interval. */
    val idleActive: Boolean = false,
    /** The last button press for about two seconds, so it is also visible in the screen recording. */
    val flash: String? = null,
    /**
     * Name of the session that was just finished and whose files are completely written and closed;
     * null until a session ends cleanly, and again once the next one starts.
     */
    val finishedSession: String? = null,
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

data class VibrationUi(
    /** Engine band (above 10 Hz), averaged over the last second, m/s^2. */
    val engine: Float = 0f,
    /** Road band (vertical, 1 to 10 Hz), averaged over the last second, m/s^2. */
    val road: Float = 0f,
    val graph: GraphUi = GraphUi(),
)

/** Everything the vibration graph draws; times are SystemClock.elapsedRealtime() milliseconds. */
data class GraphUi(
    val range: GraphRange = GraphRange.SEC_30,
    /** Maximum per time bucket; NaN where there is no data. */
    val engine: List<Float> = emptyList(),
    val road: List<Float> = emptyList(),
    val fromMs: Long = 0L,
    val toMs: Long = 0L,
    /** The moment shown as 0:00 on the whole-session axis (session start). */
    val zeroMs: Long = 0L,
    val idle: List<TimeSpan> = emptyList(),
    val markers: List<MarkerOverlay> = emptyList(),
)

data class RateInfo(val hz: Float = 0f, val jitterMs: Float = 0f)

data class DiagnosticsUi(
    val accelerometer: RateInfo = RateInfo(),
    val gyroscope: RateInfo = RateInfo(),
    val gps: RateInfo = RateInfo(),
    val axesCalibrated: Boolean = false,
)
