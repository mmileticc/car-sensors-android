package dev.milinko.carsensorstestapp.logging

import android.content.Context
import android.hardware.Sensor
import android.os.SystemClock
import dev.milinko.carsensorstestapp.math.Vec3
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
    private val startElapsedNs: Long,
    private val startWallMs: Long,
) {
    private val metadataFile = store.create(SessionFormat.METADATA_FILE, "application/json")

    private val accelOut = channel(SessionFormat.ACCEL)
    private val gyroOut = channel(SessionFormat.GYRO)
    private val gravityOut = channel(SessionFormat.GRAVITY)
    private val gpsOut = channel(SessionFormat.GPS)
    private val derivedOut = channel(SessionFormat.DERIVED)
    private val deviceOut = channel(SessionFormat.DEVICE)
    private val eventsOut = channel(SessionFormat.EVENTS)

    val relativePath: String get() = store.relativePath
    val linesWritten: Long get() = writer.linesWritten
    val error: String? get() = writer.error

    init {
        writeMetadata(null)
        video?.let { eventsOut.write(CsvLine().add(it.startElapsedNs).add("video_start").blank(5).toString()) }
        eventsOut.write(CsvLine().add(startElapsedNs).add("session_start").blank(5).toString())
    }

    private fun channel(spec: CsvSpec): LineWriter.Channel =
        writer.open(store.create(spec.fileName, "text/csv").openStream(), spec.header)

    fun accel(tNs: Long, v: Vec3) = vec(accelOut, tNs, v)
    fun gyro(tNs: Long, v: Vec3) = vec(gyroOut, tNs, v)
    fun gravity(tNs: Long, v: Vec3) = vec(gravityOut, tNs, v)

    private fun vec(out: LineWriter.Channel, tNs: Long, v: Vec3) {
        out.write(CsvLine().add(tNs).add(v.x).add(v.y).add(v.z).toString())
    }

    fun gps(fix: GpsFix) {
        gpsOut.write(
            CsvLine().add(fix.fixElapsedNs).add(fix.receivedElapsedNs)
                .add(fix.latitude).add(fix.longitude)
                .add(fix.speedMs).add(fix.speedAccuracyMs).add(fix.accuracyM)
                .add(fix.bearingDeg).add(fix.altitudeM)
                .add(fix.accelRaw).add(fix.accelSmoothed)
                .toString(),
        )
    }

    fun derived(s: DerivedSample) {
        derivedOut.write(
            CsvLine().add(s.tNs).add(s.gpsAgeMs)
                .add(s.speedMs).add(s.gpsAccuracyM).add(s.speedAccuracyMs).add(s.gpsAccel)
                .add(s.longAccel).add(s.latAccel).add(s.yawRate).add(s.speedTimesYaw)
                .add(s.vibRms).add(s.vibSmoothed).add(s.inTurn).add(s.up != null && s.forward != null)
                .add(s.up?.x).add(s.up?.y).add(s.up?.z)
                .add(s.forward?.x).add(s.forward?.y).add(s.forward?.z)
                .add(s.left?.x).add(s.left?.y).add(s.left?.z)
                .add(s.accelHz).add(s.gyroHz)
                .toString(),
        )
    }

    fun device(tNs: Long, r: DeviceReading) {
        deviceOut.write(
            CsvLine().add(tNs).add(r.batteryTempC).add(r.batteryPercent?.toLong()).add(r.thermalStatus?.toLong())
                .toString(),
        )
    }

    fun turn(t: TurnInfo) {
        eventsOut.write(
            CsvLine().add(t.endedAtMs * NS_PER_MS).add("turn")
                .add(if (t.left) "left" else "right")
                .add(t.angleDeg).add(t.durationS).add(t.peakLateral).add(t.kind.label)
                .toString(),
        )
    }

    /** Finishes the files and writes the final session.json. Returns an error message, if any. */
    fun close(summary: SessionSummary): String? {
        eventsOut.write(CsvLine().add(summary.endElapsedNs).add("session_stop").blank(5).toString())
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
