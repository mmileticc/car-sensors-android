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

/**
 * Foreground service that keeps sensors, GPS, the microphone and the screen recording alive
 * while the app is in the background. Start order: video first, then the session log,
 * so the on-screen timer is already visible (at 00:00) in the first video frames.
 */
class RecordingService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val engine get() = (application as CarSensorsApp).engine
    private var recorder: ScreenRecorder? = null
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
        // startForegroundService() obliges us to call startForeground() every time, even if
        // a recording is already running (e.g. a double tap on START); otherwise Android kills the app.
        try {
            startAsForeground()
        } catch (e: Exception) {
            fail("Ne mogu da pokrenem servis za snimanje: ${e.message ?: e.javaClass.simpleName}")
            return
        }
        if (recorder != null) return

        @Suppress("DEPRECATION")
        val consent: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_CONSENT, Intent::class.java) else intent.getParcelableExtra(EXTRA_CONSENT)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        if (consent == null) {
            fail("Nedostaje odobrenje za snimanje ekrana.")
            return
        }

        val name = SessionNaming.newName()
        val screen = ScreenRecorder(this, name) { handleStop() }
        engine.setServiceActive(true)
        val video = try {
            screen.start(resultCode, consent)
        } catch (e: Exception) {
            fail("Snimanje ekrana nije uspelo: ${e.message ?: e.javaClass.simpleName}")
            return
        }
        recorder = screen
        engine.startRecording(name, video) { started ->
            if (!started) mainHandler.post { handleStop() }
        }
    }

    private fun handleStop() {
        if (stopRequested) return
        stopRequested = true
        engine.stopRecording {
            // Keep recording a moment longer so the video ends on the frozen timer.
            mainHandler.postDelayed({ finishVideoAndStop() }, VIDEO_TAIL_MS)
        }
    }

    private fun finishVideoAndStop() {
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

    private fun startAsForeground() {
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
            .setContentText("Senzori, GPS, ekran i mikrofon se snimaju")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .build()
        val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        startForeground(NOTIFICATION_ID, notification, types)
    }

    companion object {
        private const val ACTION_START = "dev.milinko.carsensorstestapp.action.START"
        private const val ACTION_STOP = "dev.milinko.carsensorstestapp.action.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_CONSENT = "consent"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private const val VIDEO_TAIL_MS = 700L

        /** [consent] is the Intent returned by the screen-capture permission dialog. */
        fun start(context: Context, resultCode: Int, consent: Intent) {
            val intent = Intent(context, RecordingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_CONSENT, consent)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
        }
    }
}
