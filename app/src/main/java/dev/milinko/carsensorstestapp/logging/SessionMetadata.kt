package dev.milinko.carsensorstestapp.logging

import android.content.Context
import android.hardware.Sensor
import android.os.Build
import dev.milinko.carsensorstestapp.model.RateInfo
import dev.milinko.carsensorstestapp.model.VideoInfo
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What is known only when the session ends. */
class SessionSummary(
    val endElapsedNs: Long,
    val accelRate: RateInfo,
    val gyroRate: RateInfo,
    val gpsRate: RateInfo,
    /** Smallest/largest (now - sensor event timestamp) seen; the minimum approximates the clock offset. */
    val sensorClockLagMinNs: Long?,
    val sensorClockLagMaxNs: Long?,
    val linesWritten: Long,
    val writeError: String?,
)

/** Builds session.json: device, sensors, clock information and a description of every file. */
object SessionMetadata {

    fun build(
        context: Context,
        sessionName: String,
        relativePath: String,
        startElapsedNs: Long,
        startWallMs: Long,
        sensors: List<Sensor>,
        video: VideoInfo?,
        summary: SessionSummary?,
    ): String {
        val root = JSONObject()
        root.put("format_version", SessionFormat.VERSION)
        root.put("session_name", sessionName)
        root.put("path", relativePath)
        root.put("app", appInfo(context))
        root.put("device", deviceInfo())
        root.put("time", timeInfo(startElapsedNs, startWallMs, summary))
        root.put("sensors", JSONArray(sensors.map(::sensorInfo)))
        root.put("video", video?.let(::videoInfo) ?: JSONObject.NULL)
        root.put("conventions", conventions())
        root.put("algorithms", algorithms())
        root.put("files", filesInfo())
        if (summary != null) root.put("summary", summaryInfo(summary))
        return root.toString(2)
    }

    private fun appInfo(context: Context): JSONObject {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return JSONObject()
            .put("package", context.packageName)
            .put("version_name", info.versionName)
            .put("version_code", info.longVersionCode)
    }

    private fun deviceInfo() = JSONObject()
        .put("manufacturer", Build.MANUFACTURER)
        .put("model", Build.MODEL)
        .put("device", Build.DEVICE)
        .put("android_release", Build.VERSION.RELEASE)
        .put("sdk_int", Build.VERSION.SDK_INT)
        .put("build_display", Build.DISPLAY)
        .put("build_incremental", Build.VERSION.INCREMENTAL)

    private fun timeInfo(startElapsedNs: Long, startWallMs: Long, summary: SessionSummary?): JSONObject {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        val time = JSONObject()
            .put("start_wall", iso.format(Date(startWallMs)))
            .put("start_elapsed_ns", startElapsedNs)
            .put("time_base", "t_ns columns use SystemClock.elapsedRealtimeNanos()")
            .put("screen_timer_zero", "the on-screen timer counts seconds since start_elapsed_ns")
        if (summary != null) {
            time.put("end_elapsed_ns", summary.endElapsedNs)
            time.put("duration_s", (summary.endElapsedNs - startElapsedNs) / 1e9)
        }
        return time
    }

    private fun videoInfo(v: VideoInfo) = JSONObject()
        .put("path", v.relativePath)
        .put("file", v.fileName)
        .put("width_px", v.widthPx)
        .put("height_px", v.heightPx)
        .put("bitrate_bps", v.bitrateBps)
        .put("frame_rate", v.frameRate)
        .put("audio", "microphone (narration + cabin sound), AAC mono")
        .put("start_elapsed_ns", v.startElapsedNs)
        .put("alignment_note", "video start_elapsed_ns is approximate (~100-300 ms); " +
            "align exactly with the on-screen timer, which counts since the session start_elapsed_ns")

    private fun sensorInfo(s: Sensor) = JSONObject()
        .put("type", s.stringType)
        .put("name", s.name)
        .put("vendor", s.vendor)
        .put("version", s.version)
        .put("max_range", s.maximumRange.toDouble())
        .put("resolution", s.resolution.toDouble())
        .put("min_delay_us", s.minDelay)
        .put("max_delay_us", s.maxDelay)
        .put("power_ma", s.power.toDouble())
        .put("fifo_max_events", s.fifoMaxEventCount)
        .put("wake_up", s.isWakeUpSensor)
        .put("requested_rate", "SENSOR_DELAY_FASTEST")

    private fun conventions() = JSONObject()
        .put("phone_axes", "Android sensor frame: x right, y up the screen, z out of the screen")
        .put("longitudinal", "positive = forward, estimated from GPS acceleration correlation")
        .put("lateral", "positive = left")
        .put("yaw", "rad/s about the up axis, positive = left turn")
        .put("markers", "the driver presses RUPA / LEŽEĆI / OSTALO after passing something; " +
            "the button tap itself shakes the phone, so ignore about 0.3 s after each marker")
        .put("up", "unit vector from a slow low-pass of the accelerometer (3 s at standstill, up to 40 s driving), in phone axes")
        .put("video", "null = log-only session (no screen video, no audio); all other files are identical")

    /** Settings of the on-phone algorithms, so a session can be interpreted after they change. */
    private fun algorithms() = JSONObject().also { o ->
        AlgorithmInfo.descriptions().forEach { (key, text) -> o.put(key, text) }
    }

    private fun filesInfo(): JSONObject {
        val files = JSONObject()
        SessionFormat.ALL.forEach { spec ->
            files.put(
                spec.fileName,
                JSONObject().put("columns", JSONArray(spec.columns)).put("description", spec.description),
            )
        }
        return files
    }

    private fun summaryInfo(s: SessionSummary) = JSONObject()
        .put("accelerometer", rate(s.accelRate))
        .put("gyroscope", rate(s.gyroRate))
        .put("gps", rate(s.gpsRate))
        .put("sensor_clock_lag_min_ns", s.sensorClockLagMinNs ?: JSONObject.NULL)
        .put("sensor_clock_lag_max_ns", s.sensorClockLagMaxNs ?: JSONObject.NULL)
        .put("lines_written", s.linesWritten)
        .put("write_error", s.writeError ?: JSONObject.NULL)

    private fun rate(r: RateInfo) = JSONObject()
        .put("hz", r.hz.toDouble())
        .put("jitter_ms", r.jitterMs.toDouble())
}
