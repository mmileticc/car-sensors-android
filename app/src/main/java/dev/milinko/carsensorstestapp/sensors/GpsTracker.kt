package dev.milinko.carsensorstestapp.sensors

import android.annotation.SuppressLint
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock

/** GPS speed, accuracy and speed-derived acceleration; calls [onFix] for every reading. */
class GpsTracker(
    private val locationManager: LocationManager,
    private val onFix: (GpsFix) -> Unit,
) : LocationListener {

    val rate = RateTracker(RATE_WINDOW_NS)
    var last: GpsFix? = null
        private set

    val enabled: Boolean get() = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)

    private var prevTsNs = 0L
    private var prevSpeed = 0f
    private var smoothedAccel: Float? = null

    @SuppressLint("MissingPermission")
    fun start(looper: Looper) {
        rate.reset()
        prevTsNs = 0L
        smoothedAccel = null
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, looper)
        } catch (_: SecurityException) {
            // permission not granted; the screen already shows that
        }
    }

    fun stop() = locationManager.removeUpdates(this)

    /** The last reading if it is fresh enough, otherwise null. */
    fun fresh(nowMs: Long): GpsFix? = last?.takeIf { nowMs - it.receivedAtMs < MAX_AGE_MS }

    override fun onLocationChanged(loc: Location) {
        // A fix without speed would read as 0 m/s and produce a false braking spike.
        if (!loc.hasSpeed()) return
        val ts = loc.elapsedRealtimeNanos
        rate.add(ts)

        var raw: Float? = null
        if (prevTsNs != 0L) {
            val dt = (ts - prevTsNs) / 1e9f
            if (dt in MIN_DT_S..MAX_DT_S) {
                raw = (loc.speed - prevSpeed) / dt
                smoothedAccel = smoothedAccel?.let { 0.5f * it + 0.5f * raw } ?: raw
            }
        }
        prevTsNs = ts
        prevSpeed = loc.speed

        val fix = GpsFix(
            latitude = loc.latitude,
            longitude = loc.longitude,
            speedMs = loc.speed,
            accuracyM = if (loc.hasAccuracy()) loc.accuracy else null,
            speedAccuracyMs = if (Build.VERSION.SDK_INT >= 26 && loc.hasSpeedAccuracy())
                loc.speedAccuracyMetersPerSecond else null,
            bearingDeg = if (loc.hasBearing()) loc.bearing else null,
            altitudeM = if (loc.hasAltitude()) loc.altitude else null,
            accelRaw = raw,
            accelSmoothed = smoothedAccel,
            fixElapsedNs = ts,
            receivedElapsedNs = SystemClock.elapsedRealtimeNanos(),
            receivedAtMs = SystemClock.elapsedRealtime(),
        )
        last = fix
        onFix(fix)
    }

    private companion object {
        const val RATE_WINDOW_NS = 5_000_000_000L
        const val MAX_AGE_MS = 3000L
        const val MIN_DT_S = 0.5f
        const val MAX_DT_S = 2.5f
    }
}
