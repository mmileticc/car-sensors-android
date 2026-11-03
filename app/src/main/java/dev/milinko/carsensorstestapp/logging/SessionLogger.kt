package dev.milinko.carsensorstestapp.logging

import android.content.Context
import android.hardware.Sensor
import android.os.SystemClock
import dev.milinko.carsensorstestapp.math.Vec3
import dev.milinko.carsensorstestapp.model.MarkerKind
import dev.milinko.carsensorstestapp.model.TimeSpan
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.model.VideoInfo
import dev.milinko.carsensorstestapp.sensors.GpsFix
import java.io.IOException

/**
 * One recording session: owns the output files and turns samples into CSV lines.
 * Create with [open]; every method is cheap because I/O happens on the writer thread.
 */
class SessionLogger private constructor(
    private val context: Context,
    private val store: SessionStore,
    private val writer: LineWriter,
    private val sensors: List<Sensor>,
    private val video: VideoInfo?,
    /** Session start in SystemClock.elapsedRealtimeNanos(); the on-screen timer counts from here. */
    val startElapsedNs: Long,
    private val startWallMs: Long,
) {
    private val metadataFile = store.create(SessionFormat.METADATA_FILE, "application/json")

    private val accelOut = channel(SessionFormat.ACCEL)
    private val gyroOut = channel(SessionFormat.GYRO)
    private val gpsOut = channel(SessionFormat.GPS)
    private val derivedOut = channel(SessionFormat.DERIVED)
    private val deviceOut = channel(SessionFormat.DEVICE)
    private val eventsOut = channel(SessionFormat.EVENTS)

    val relativePath: String get() = store.relativePath
    val linesWritten: Long get() = writer.linesWritten
    val error: String? get() = writer.error

    init {
        writeMetadata(null)
        video?.let { eventsOut.write(eventRow(it.startElapsedNs, "video_start")) }
        eventsOut.write(eventRow(startElapsedNs, "session_start"))
    }

    private fun channel(spec: CsvSpec): LineWriter.Channel =
        writer.open(store.create(spec.fileName, "text/csv").openStream(), spec.header)

    fun accel(tNs: Long, v: Vec3) = accelOut.write(vectorRow(tNs, v))
    fun gyro(tNs: Long, v: Vec3) = gyroOut.write(vectorRow(tNs, v))
    fun gps(fix: GpsFix) = gpsOut.write(fix.toCsvRow())
    fun derived(s: DerivedSample) = derivedOut.write(s.toCsvRow())
    fun device(tNs: Long, r: DeviceReading) = deviceOut.write(deviceRow(tNs, r))
    fun turn(t: TurnInfo) = eventsOut.write(t.toCsvRow())

    /** The LERO button: [started] true when idle begins, false when it ends. */
    fun idle(started: Boolean, tNs: Long) =
        eventsOut.write(eventRow(tNs, if (started) "idle_start" else "idle_stop"))

    fun marker(kind: MarkerKind, tNs: Long) = eventsOut.write(eventRow(tNs, "marker", kind.csvName))

    /** Result of the automatic search for the raised-vibration stretch behind a marker. */
    fun markerSpan(kind: MarkerKind, markerMs: Long, span: TimeSpan?) {
        eventsOut.write(
            if (span == null) eventRow(markerMs * NS_PER_MS, "marker_nospan", kind.csvName)
            else eventRow(span.startMs * NS_PER_MS, "marker_span", kind.csvName, (span.endMs - span.startMs) / 1000f),
        )
    }

    /** Finishes the files and writes the final session.json. Returns an error message, if any. */
    fun close(summary: SessionSummary): String? {
        eventsOut.write(eventRow(summary.endElapsedNs, "session_stop"))
        writer.close()
        val finalSummary = SessionSummary(
            summary.endElapsedNs, summary.accelRate, summary.gyroRate, summary.gpsRate,
            summary.sensorClockLagMinNs, summary.sensorClockLagMaxNs,
            writer.linesWritten, writer.error,
        )
        return try {
            writeMetadata(finalSummary)
            writer.error
        } catch (e: IOException) {
            e.message ?: "Cannot write ${SessionFormat.METADATA_FILE}"
        }
    }

    private fun writeMetadata(summary: SessionSummary?) {
        metadataFile.overwrite(
            SessionMetadata.build(
                context, store.name, store.relativePath, startElapsedNs, startWallMs, sensors, video, summary,
            ),
        )
    }

    companion object {
        private const val NS_PER_MS = 1_000_000L

        /** Creates the session folder and files; throws on any storage problem. */
        fun open(context: Context, sensors: List<Sensor>, name: String, video: VideoInfo?): SessionLogger {
            val store = SessionStore(context.contentResolver, name)
            val writer = LineWriter()
            try {
                return SessionLogger(
                    context.applicationContext, store, writer, sensors, video,
                    SystemClock.elapsedRealtimeNanos(), System.currentTimeMillis(),
                )
            } catch (e: Exception) {
                writer.close()
                throw e
            }
        }
    }
}
