package dev.milinko.carsensorstestapp.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.milinko.carsensorstestapp.logging.DerivedSample
import dev.milinko.carsensorstestapp.logging.DeviceMonitor
import dev.milinko.carsensorstestapp.logging.SessionLogger
import dev.milinko.carsensorstestapp.logging.SessionSummary
import dev.milinko.carsensorstestapp.math.LowPassVec3
import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.AccelUi
import dev.milinko.carsensorstestapp.model.DiagnosticsUi
import dev.milinko.carsensorstestapp.model.SpeedUi
import dev.milinko.carsensorstestapp.model.TimerUi
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.model.TurnUi
import dev.milinko.carsensorstestapp.model.UiState
import dev.milinko.carsensorstestapp.model.VideoInfo
import dev.milinko.carsensorstestapp.model.VibrationUi

/**
 * Wires sensors and GPS to the computation classes, publishes [state] every 100 ms and,
 * while a session is being recorded, hands every sample to a [SessionLogger].
 * All events arrive on a single thread (HandlerThread), so no synchronization is needed inside.
 */
class SensorEngine(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val thread = HandlerThread("sensor-engine").also { it.start() }
    private val handler = Handler(thread.looper)

    var state by mutableStateOf(UiState())
        private set

    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val usedSensors = listOfNotNull(accelerometer, gyroscope, gravitySensor)

    private val gravity = GravityTracker()
    private val forwardAxis = ForwardAxisEstimator()
    private val vibration = VibrationMeter()
    private val turns = TurnDetector()
    private val timer = SessionTimer()
    private val deviceMonitor = DeviceMonitor(appContext)
    private val gps = GpsTracker(
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager,
    ) { fix -> onGpsFix(fix) }

    private val accelRate = RateTracker(RATE_WINDOW_NS)
    private val gyroRate = RateTracker(RATE_WINDOW_NS)

    private val smoothedHorizontal = LowPassVec3(HORIZONTAL_TAU_S)
    private var horizontalSum = Vec3.ZERO
    private var horizontalCount = 0

    private var lastAccelTs = 0L
    private var lastGyroTs = 0L
    private var lateralNow: Float? = null
    private var active = false
    private var screenVisible = false
    private var serviceActive = false
    private var tickCount = 0L
    private var gpsEnabled = true
    private var accelEventCount = 0L

    // recording
    private var logger: SessionLogger? = null
    private var startError: String? = null
    private var lastLoggedTurn: TurnInfo? = null
    private var clockLagMinNs = Long.MAX_VALUE
    private var clockLagMaxNs = Long.MIN_VALUE

    private val ticker = object : Runnable {
        override fun run() {
            publish()
            handler.postDelayed(this, PUBLISH_PERIOD_MS)
        }
    }

    /** The screen needs live values only while it is visible. */
    fun setScreenVisible(visible: Boolean) {
        handler.post {
            screenVisible = visible
            refreshActive()
        }
    }

    /** The recording service keeps sensors alive in the background while it runs. */
    fun setServiceActive(running: Boolean) {
        handler.post {
            serviceActive = running
            refreshActive()
        }
    }

    /** Starts a session called [name]; [onResult] runs on the engine thread with whether it started. */
    fun startRecording(name: String, video: VideoInfo?, onResult: (Boolean) -> Unit) {
        handler.post { onResult(beginSession(name, video)) }
    }

    /** Ends the session; [onDone] runs on the engine thread after the files are closed. */
    fun stopRecording(onDone: () -> Unit) {
        handler.post {
            endSession()
            onDone()
        }
    }

    /** Shows [message] in red under the timer until the next session starts. */
    fun reportError(message: String) {
        handler.post { startError = message }
    }

    /** Sensors and GPS run only while the screen is visible, the service runs, or a session is recording. */
    private fun refreshActive() {
        if (screenVisible || serviceActive || timer.running) startSensors() else stopSensors()
    }

    private fun startSensors() {
        if (active) return
        active = true
        accelRate.reset(); gyroRate.reset()
        lastAccelTs = 0L; lastGyroTs = 0L
        smoothedHorizontal.reset()
        usedSensors.forEach {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, handler)
        }
        gps.start(thread.looper)
        handler.postDelayed(ticker, PUBLISH_PERIOD_MS)
    }

    private fun stopSensors() {
        if (!active) return
        active = false
        sensorManager.unregisterListener(this)
        gps.stop()
        handler.removeCallbacks(ticker)
    }

    private fun beginSession(name: String, video: VideoInfo?): Boolean {
        if (timer.running) return false
        if (!active) {
            startError = "Senzori nisu aktivni (da li je data dozvola za lokaciju?)"
            return false
        }
        val opened = try {
            SessionLogger.open(appContext, usedSensors, name, video)
        } catch (e: Exception) {
            startError = "Ne mogu da otvorim sesiju: ${e.message ?: e.javaClass.simpleName}"
            return false
        }
        startError = null
        logger = opened
        // Zero of the on-screen timer == start_elapsed_ns in session.json, so video and log line up exactly.
        timer.toggle(opened.startElapsedNs / NS_PER_MS)
        vibration.clear()
        turns.clearHistory()
        lastLoggedTurn = null
        clockLagMinNs = Long.MAX_VALUE
        clockLagMaxNs = Long.MIN_VALUE
        return true
    }

    private fun endSession() {
        if (!timer.running) return
        timer.toggle(SystemClock.elapsedRealtime())
        val finished = logger ?: return
        logger = null
        val summary = SessionSummary(
            endElapsedNs = SystemClock.elapsedRealtimeNanos(),
            accelRate = accelRate.rate,
            gyroRate = gyroRate.rate,
            gpsRate = gps.rate.rate,
            sensorClockLagMinNs = clockLagMinNs.takeIf { it != Long.MAX_VALUE },
            sensorClockLagMaxNs = clockLagMaxNs.takeIf { it != Long.MIN_VALUE },
            linesWritten = finished.linesWritten,
            writeError = finished.error,
        )
        startError = finished.close(summary)?.let { "Upis nije uspeo: $it" }
        refreshActive()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_GRAVITY -> {
                val g = Vec3.of(e.values)
                gravity.onGravitySensor(g)
                logger?.gravity(e.timestamp, g)
            }
            Sensor.TYPE_ACCELEROMETER -> onAccelerometer(e)
            Sensor.TYPE_GYROSCOPE -> onGyroscope(e)
        }
    }

    private fun onAccelerometer(e: SensorEvent) {
        val dt = deltaSeconds(lastAccelTs, e.timestamp)
        lastAccelTs = e.timestamp
        accelRate.add(e.timestamp)

        val a = Vec3.of(e.values)
        logger?.accel(e.timestamp, a)
        trackClockLag(e.timestamp)

        gravity.onAccelerometer(a, dt)
        val up = gravity.up ?: return

        val linear = a - gravity.gravity
        val horizontal = linear - up * (linear dot up)

        vibration.onLinearAccel(linear, dt)
        smoothedHorizontal.update(horizontal, dt)
        horizontalSum += horizontal
        horizontalCount++
    }

    /** Samples (now - event timestamp) now and then; its minimum approximates the clock offset. */
    private fun trackClockLag(eventTsNs: Long) {
        if (++accelEventCount % CLOCK_LAG_SAMPLE_EVERY != 0L) return
        val lag = SystemClock.elapsedRealtimeNanos() - eventTsNs
        if (lag < clockLagMinNs) clockLagMinNs = lag
        if (lag > clockLagMaxNs) clockLagMaxNs = lag
    }

    private fun onGyroscope(e: SensorEvent) {
        val dt = deltaSeconds(lastGyroTs, e.timestamp)
        lastGyroTs = e.timestamp
        gyroRate.add(e.timestamp)

        val w = Vec3.of(e.values)
        logger?.gyro(e.timestamp, w)

        val up = gravity.up ?: return
        val now = SystemClock.elapsedRealtime()
        val speed = gps.fresh(now)?.speedMs ?: 0f
        // angular rate around the vertical axis; positive = left turn
        turns.update(w dot up, dt, speed, lateralNow, now)
    }

    private fun onGpsFix(fix: GpsFix) {
        logger?.gps(fix)
        if (horizontalCount > 0) forwardAxis.offer(horizontalSum / horizontalCount.toFloat(), fix)
        horizontalSum = Vec3.ZERO
        horizontalCount = 0
    }

    private fun publish() {
        val now = SystemClock.elapsedRealtime()
        val nowNs = SystemClock.elapsedRealtimeNanos()
        val vibRms = vibration.closeWindow()
        if (tickCount++ % GPS_ENABLED_EVERY_TICKS == 0L) gpsEnabled = gps.enabled

        val up = gravity.up
        val axes = up?.let { forwardAxis.axes(it) }
        val horizontal = smoothedHorizontal.value
        val longitudinal = axes?.longitudinal(horizontal)
        lateralNow = axes?.lateral(horizontal)
        val fix = gps.fresh(now)

        logTick(nowNs, now, fix, axes, up, longitudinal, vibRms)

        state = UiState(
            gpsEnabled = gpsEnabled,
            timer = TimerUi(
                running = timer.running,
                elapsedMs = timer.elapsedMs(now),
                sessionPath = logger?.relativePath,
                linesWritten = logger?.linesWritten ?: 0L,
                error = logger?.error ?: startError,
            ),
            speed = SpeedUi(
                kmh = fix?.let { it.speedMs * MS_TO_KMH },
                gpsAccuracyM = fix?.accuracyM,
                speedAccuracyKmh = fix?.speedAccuracyMs?.let { it * MS_TO_KMH },
            ),
            accel = AccelUi(gps = fix?.accelSmoothed, sensor = longitudinal),
            turn = TurnUi(
                inTurn = turns.inTurn,
                yawDegS = Math.toDegrees(turns.yawRate.toDouble()).toFloat(),
                last = turns.lastTurn,
                nowMs = now,
                lateral = lateralNow,
            ),
            vibration = VibrationUi(vibration.current, vibration.history),
            diagnostics = DiagnosticsUi(
                accelerometer = accelRate.rate,
                gyroscope = gyroRate.rate,
                gps = gps.rate.rate,
                gravityFromSensor = gravity.fromSensor,
                axesCalibrated = axes != null,
            ),
        )
    }

    /** Writes the 10 Hz derived row, the 1 Hz device row and any newly finished turn. */
    private fun logTick(
        nowNs: Long,
        nowMs: Long,
        fix: GpsFix?,
        axes: VehicleAxes?,
        up: Vec3?,
        longitudinal: Float?,
        vibRms: Float,
    ) {
        val log = logger ?: return
        log.derived(
            DerivedSample(
                tNs = nowNs,
                gpsAgeMs = fix?.let { nowMs - it.receivedAtMs },
                speedMs = fix?.speedMs,
                gpsAccuracyM = fix?.accuracyM,
                speedAccuracyMs = fix?.speedAccuracyMs,
                gpsAccel = fix?.accelSmoothed,
                longAccel = longitudinal,
                latAccel = lateralNow,
                yawRate = turns.yawRate,
                vibRms = vibRms,
                vibSmoothed = vibration.current,
                inTurn = turns.inTurn,
                up = up,
                forward = axes?.forward,
                left = axes?.left,
                accelHz = accelRate.rate.hz,
                gyroHz = gyroRate.rate.hz,
            ),
        )
        if (tickCount % DEVICE_EVERY_TICKS == 0L) log.device(nowNs, deviceMonitor.read())
        turns.lastTurn?.let { turn ->
            if (turn !== lastLoggedTurn) {
                log.turn(turn)
                lastLoggedTurn = turn
            }
        }
    }

    private fun deltaSeconds(lastTsNs: Long, tsNs: Long): Float =
        if (lastTsNs == 0L) 0f else ((tsNs - lastTsNs) / 1e9f).coerceIn(0f, MAX_DT_S)

    private companion object {
        const val RATE_WINDOW_NS = 1_000_000_000L
        const val PUBLISH_PERIOD_MS = 100L
        const val DEVICE_EVERY_TICKS = 10L
        const val GPS_ENABLED_EVERY_TICKS = 10L
        const val CLOCK_LAG_SAMPLE_EVERY = 200L
        const val HORIZONTAL_TAU_S = 0.5f
        const val MAX_DT_S = 0.1f
        const val MS_TO_KMH = 3.6f
        const val NS_PER_MS = 1_000_000L
    }
}
