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
import dev.milinko.carsensorstestapp.math.LowPassVec3
import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.AccelUi
import dev.milinko.carsensorstestapp.model.DiagnosticsUi
import dev.milinko.carsensorstestapp.model.SpeedUi
import dev.milinko.carsensorstestapp.model.TimerUi
import dev.milinko.carsensorstestapp.model.TurnUi
import dev.milinko.carsensorstestapp.model.UiState
import dev.milinko.carsensorstestapp.model.VibrationUi

/**
 * Wires sensors and GPS to the computation classes and publishes [state] every 100 ms.
 * All events arrive on a single thread (HandlerThread), so no synchronization is needed inside.
 */
class SensorEngine(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val thread = HandlerThread("sensor-engine").also { it.start() }
    private val handler = Handler(thread.looper)

    var state by mutableStateOf(UiState())
        private set

    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)

    private val gravity = GravityTracker()
    private val forwardAxis = ForwardAxisEstimator()
    private val vibration = VibrationMeter()
    private val turns = TurnDetector()
    private val timer = SessionTimer()
    private val gps = GpsTracker(
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager,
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

    private val ticker = object : Runnable {
        override fun run() {
            publish()
            handler.postDelayed(this, PUBLISH_PERIOD_MS)
        }
    }

    fun start() {
        handler.post {
            if (active) return@post
            active = true
            accelRate.reset(); gyroRate.reset()
            lastAccelTs = 0L; lastGyroTs = 0L
            listOfNotNull(accelerometer, gyroscope, gravitySensor).forEach {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, handler)
            }
            gps.start(thread.looper)
            handler.postDelayed(ticker, PUBLISH_PERIOD_MS)
        }
    }

    fun stop() {
        handler.post {
            if (!active) return@post
            active = false
            sensorManager.unregisterListener(this)
            gps.stop()
            handler.removeCallbacks(ticker)
        }
    }

    fun toggleRecording() {
        handler.post {
            timer.toggle(SystemClock.elapsedRealtime())
            if (timer.running) {
                vibration.clear()
                turns.clearHistory()
            }
        }
    }

    fun release() {
        stop()
        thread.quitSafely()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_GRAVITY -> gravity.onGravitySensor(Vec3.of(e.values))
            Sensor.TYPE_ACCELEROMETER -> onAccelerometer(e)
            Sensor.TYPE_GYROSCOPE -> onGyroscope(e)
        }
    }

    private fun onAccelerometer(e: SensorEvent) {
        val dt = deltaSeconds(lastAccelTs, e.timestamp)
        lastAccelTs = e.timestamp
        accelRate.add(e.timestamp)

        val a = Vec3.of(e.values)
        gravity.onAccelerometer(a, dt)
        val up = gravity.up ?: return

        val linear = a - gravity.gravity
        val horizontal = linear - up * (linear dot up)

        vibration.onLinearAccel(linear, dt)
        smoothedHorizontal.update(horizontal, dt)
        horizontalSum += horizontal
        horizontalCount++
    }

    private fun onGyroscope(e: SensorEvent) {
        val dt = deltaSeconds(lastGyroTs, e.timestamp)
        lastGyroTs = e.timestamp
        gyroRate.add(e.timestamp)

        val up = gravity.up ?: return
        val now = SystemClock.elapsedRealtime()
        val speed = gps.fresh(now)?.speedMs ?: 0f
        // angular rate around the vertical axis; positive = left turn
        turns.update(Vec3.of(e.values) dot up, dt, speed, lateralNow, now)
    }

    private fun onGpsFix(fix: GpsFix) {
        if (horizontalCount > 0) forwardAxis.offer(horizontalSum / horizontalCount.toFloat(), fix)
        horizontalSum = Vec3.ZERO
        horizontalCount = 0
    }

    private fun publish() {
        val now = SystemClock.elapsedRealtime()
        vibration.closeWindow()

        val axes = gravity.up?.let { forwardAxis.axes(it) }
        val horizontal = smoothedHorizontal.value
        val longitudinal = axes?.longitudinal(horizontal)
        lateralNow = axes?.lateral(horizontal)

        val fix = gps.fresh(now)
        state = UiState(
            gpsEnabled = gps.enabled,
            timer = TimerUi(timer.running, timer.elapsedMs(now)),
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

    private fun deltaSeconds(lastTsNs: Long, tsNs: Long): Float =
        if (lastTsNs == 0L) 0f else ((tsNs - lastTsNs) / 1e9f).coerceIn(0f, MAX_DT_S)

    private companion object {
        const val RATE_WINDOW_NS = 1_000_000_000L
        const val PUBLISH_PERIOD_MS = 100L
        const val HORIZONTAL_TAU_S = 0.5f
        const val MAX_DT_S = 0.1f
        const val MS_TO_KMH = 3.6f
    }
}
