package dev.milinko.carsensorstestapp.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import dev.milinko.carsensorstestapp.CarSensorsApp
import dev.milinko.carsensorstestapp.MainActivity
import dev.milinko.carsensorstestapp.logging.SessionNaming
import dev.milinko.carsensorstestapp.model.VideoInfo

/**
 * Foreground service that keeps sensors and GPS (and, when requested, the microphone and the
 * screen recording) alive while the app is in the background. With a screen recording the start
 * order is: video first, then the session log, so the on-screen timer is already visible
 * (at 00:00) in the first video frames. Without it only the sensor log runs.
 */
class RecordingService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val engine get() = (application as CarSensorsApp).engine
    private var recorder: ScreenRecorder? = null
    private var sessionStarted = false
    private var stopRequested = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> handleStop()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        // Also covers the system destroying the service: never leave a session or sensors running.
        engine.stopRecording { }
        recorder?.stop()
        recorder = null
        engine.setServiceActive(false)
        super.onDestroy()
    }

    private fun handleStart(intent: Intent) {
        val withScreen = intent.getBooleanExtra(EXTRA_RECORD_SCREEN, false)
        // startForegroundService() obliges us to call startForeground() every time, even if
        // a recording is already running (e.g. a double tap on START); otherwise Android kills the app.
        try {
            startAsForeground(withScreen)
        } catch (e: Exception) {
            fail("Ne mogu da pokrenem servis za snimanje: ${e.message ?: e.javaClass.simpleName}")
            return
        }
        if (sessionStarted) return
        sessionStarted = true

        val name = SessionNaming.newName()
        if (withScreen) {
            startWithScreen(intent, name)
        } else {
            engine.setServiceActive(true)
            startSession(name, null)
        }
    }

    private fun startWithScreen(intent: Intent, name: String) {
        @Suppress("DEPRECATION")
        val consent: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_CONSENT, Intent::class.java) else intent.getParcelableExtra(EXTRA_CONSENT)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        if (consent == null) {
            fail("Nedostaje odobrenje za snimanje ekrana.")
            return
        }

        val screen = ScreenRecorder(this, name) { handleStop() }
        engine.setServiceActive(true)
        val video = try {
            screen.start(resultCode, consent)
        } catch (e: Exception) {
            fail("Snimanje ekrana nije uspelo: ${e.message ?: e.javaClass.simpleName}")
            return
        }
        recorder = screen
        startSession(name, video)
    }

    private fun startSession(name: String, video: VideoInfo?) {
        engine.startRecording(name, video) { started ->
            if (!started) mainHandler.post { handleStop() }
        }
    }

    private fun handleStop() {
        if (stopRequested) return
        stopRequested = true
        engine.stopRecording { mainHandler.post(::scheduleFinish) }
    }

    private fun scheduleFinish() {
        // With a video, keep recording a moment longer so it ends on the frozen timer.
        val delayMs = if (recorder != null) VIDEO_TAIL_MS else 0L
        mainHandler.postDelayed({ finishAndStop() }, delayMs)
    }

    private fun finishAndStop() {
        recorder?.stop()?.let { engine.reportError(it) }
        recorder = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun fail(message: String) {
        engine.reportError(message)
        recorder?.stop()
        recorder = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startAsForeground(withScreen: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Snimanje vožnje", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Snimanje vožnje u toku")
            .setContentText(
                if (withScreen) "Senzori, GPS, ekran i mikrofon se snimaju" else "Senzori i GPS se snimaju (bez ekrana)",
            )
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .build()
        // Only declare the types that are really in use: microphone and projection types need
        // their own permission/consent and make startForeground() throw without it.
        val types = if (withScreen) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        startForeground(NOTIFICATION_ID, notification, types)
    }

    companion object {
        private const val ACTION_START = "dev.milinko.carsensorstestapp.action.START"
        private const val ACTION_STOP = "dev.milinko.carsensorstestapp.action.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_CONSENT = "consent"
        private const val EXTRA_RECORD_SCREEN = "record_screen"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private const val VIDEO_TAIL_MS = 700L

        /** Starts a session with screen video. [consent] is the Intent returned by the screen-capture dialog. */
        fun start(context: Context, resultCode: Int, consent: Intent) {
            val intent = Intent(context, RecordingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RECORD_SCREEN, true)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_CONSENT, consent)
            context.startForegroundService(intent)
        }

        /** Starts a session that only writes the sensor log: no video, no microphone. */
        fun startLogOnly(context: Context) {
            val intent = Intent(context, RecordingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RECORD_SCREEN, false)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
        }
    }
}
