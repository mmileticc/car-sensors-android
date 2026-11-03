package dev.milinko.carsensorstestapp.recording

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.view.WindowManager
import dev.milinko.carsensorstestapp.model.VideoInfo
import java.io.FileDescriptor
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Records the whole screen plus microphone into Movies/CarSensors/<sessionName>.mp4.
 * The file stays "pending" (hidden from the gallery) until [stop] finishes it.
 * Not thread-safe; use from the main thread.
 */
class ScreenRecorder(
    private val context: Context,
    private val sessionName: String,
    /** Called when the system or the user ends the projection (e.g. via the status bar chip). */
    private val onProjectionStopped: () -> Unit,
) {
    private val resolver = context.contentResolver
    private val mainHandler = Handler(Looper.getMainLooper())

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var videoUri: Uri? = null
    private var stopping = false

    /** Starts recording; throws if anything fails, after cleaning up everything it opened. */
    fun start(resultCode: Int, consent: Intent): VideoInfo {
        val size = captureSize()
        val uri = insertVideoRow()
        videoUri = uri
        try {
            // MediaRecorder rejects a write-only descriptor: the MP4 muxer needs read and seek access.
            val descriptor = resolver.openFileDescriptor(uri, "rw") ?: throw IOException("Cannot open $uri")
            pfd = descriptor
            val rec = newRecorder()
            recorder = rec
            configure(rec, size, descriptor.fileDescriptor)
            rec.prepare()

            val manager = context.getSystemService(MediaProjectionManager::class.java)
            val proj = manager.getMediaProjection(resultCode, consent)
                ?: throw IOException("MediaProjection nije dostupan (odobrenje je isteklo)")
            projection = proj
            // Required before createVirtualDisplay on Android 14+.
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (!stopping) mainHandler.post { onProjectionStopped() }
                }
            }, mainHandler)
            display = proj.createVirtualDisplay(
                "CarSensorsScreen", size.width, size.height, size.dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rec.surface, null, null,
            )
            rec.start()
            return VideoInfo(
                relativePath = RELATIVE_PATH,
                fileName = "$sessionName.mp4",
                widthPx = size.width,
                heightPx = size.height,
                bitrateBps = VIDEO_BITRATE_BPS,
                frameRate = FRAME_RATE,
                startElapsedNs = SystemClock.elapsedRealtimeNanos(),
            )
        } catch (e: Exception) {
            stopping = true // our own cleanup must not trigger [onProjectionStopped]
            releaseAll()
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Finishes the file and makes it visible in the gallery. Returns an error message, if any. */
    fun stop(): String? {
        stopping = true
        var error: String? = null
        try {
            recorder?.stop()
        } catch (e: RuntimeException) {
            error = "Video nije ispravno završen: ${e.message ?: e.javaClass.simpleName}"
        }
        releaseAll()
        videoUri?.let { uri ->
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            try {
                resolver.update(uri, done, null, null)
            } catch (e: Exception) {
                error = error ?: "Ne mogu da završim video fajl: ${e.message}"
            }
        }
        return error
    }

    private fun releaseAll() {
        display?.release(); display = null
        recorder?.let {
            runCatching { it.reset() }
            it.release()
        }
        recorder = null
        projection?.stop(); projection = null
        runCatching { pfd?.close() }; pfd = null
    }

    private class CaptureSize(val width: Int, val height: Int, val dpi: Int)

    /** Full screen scaled down to [TARGET_WIDTH]; both sides rounded to a multiple of 16 for the encoder. */
    private fun captureSize(): CaptureSize {
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val scale = min(1f, TARGET_WIDTH / bounds.width().toFloat())
        fun align(v: Float) = ((v / 16f).roundToInt().coerceAtLeast(1)) * 16
        return CaptureSize(
            align(bounds.width() * scale),
            align(bounds.height() * scale),
            context.resources.configuration.densityDpi,
        )
    }

    private fun insertVideoRow(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$sessionName.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IOException("Cannot create $RELATIVE_PATH/$sessionName.mp4")
    }

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()

    private fun configure(rec: MediaRecorder, size: CaptureSize, out: FileDescriptor) {
        // The order of these calls matters to MediaRecorder.
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        rec.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setVideoSize(size.width, size.height)
        rec.setVideoFrameRate(FRAME_RATE)
        rec.setVideoEncodingBitRate(VIDEO_BITRATE_BPS)
        rec.setAudioChannels(1)
        rec.setAudioSamplingRate(AUDIO_SAMPLE_RATE)
        rec.setAudioEncodingBitRate(AUDIO_BITRATE_BPS)
        rec.setOutputFile(out)
    }

    private companion object {
        const val RELATIVE_PATH = "Movies/CarSensors"
        const val TARGET_WIDTH = 720f
        const val FRAME_RATE = 30
        const val VIDEO_BITRATE_BPS = 4_000_000
        const val AUDIO_SAMPLE_RATE = 44_100
        const val AUDIO_BITRATE_BPS = 96_000
    }
}
