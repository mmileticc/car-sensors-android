package dev.milinko.carsensorstestapp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.milinko.carsensorstestapp.recording.RecordingService
import dev.milinko.carsensorstestapp.sensors.SensorEngine
import dev.milinko.carsensorstestapp.settings.RecordingPrefs
import dev.milinko.carsensorstestapp.ui.AnalysisDialogs
import dev.milinko.carsensorstestapp.ui.MainScreen
import dev.milinko.carsensorstestapp.ui.ReportScreen
import dev.milinko.carsensorstestapp.ui.SessionsScreen

class MainActivity : ComponentActivity() {

    private val engine: SensorEngine get() = (application as CarSensorsApp).engine
    private val prefs by lazy { RecordingPrefs(this) }
    private var locationPermitted by mutableStateOf(false)
    private var recordScreen by mutableStateOf(true)
    private var showSessions by mutableStateOf(false)
    private val analysis get() = (application as CarSensorsApp).analysis

    /** Android 12+ needs fine and coarse location in one request, otherwise the dialog may not even appear. */
    private val locationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            locationPermitted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true // onResume follows
        }

    /**
     * Microphone is required only when the screen is recorded; the notification permission is
     * optional (the service runs without it).
     */
    private val recordPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (recordScreen && !isGranted(Manifest.permission.RECORD_AUDIO)) {
                engine.reportError("Treba dozvola za mikrofon (zvuk kabine i naracija).")
            } else {
                startSession()
            }
        }

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val consent = result.data
            if (result.resultCode == RESULT_OK && consent != null) {
                RecordingService.start(this, result.resultCode, consent)
            } else {
                engine.reportError("Snimanje ekrana nije odobreno.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is always black, so the system bars need light icons whatever the phone theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        locationPermitted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        recordScreen = prefs.recordScreen

        setContent {
            val finished = engine.state.timer.finishedSession
            LaunchedEffect(finished) { if (finished != null) analysis.onSessionFinished(finished) }

            val reportName = analysis.openedReport
            when {
                reportName != null ->
                    ReportScreen(reportName, analysis.reportHtml, onBack = analysis::closeReport)
                showSessions ->
                    SessionsScreen(analysis, recording = engine.state.timer.running, onBack = { showSessions = false })
                else -> MainScreen(
                    state = engine.state,
                    locationPermitted = locationPermitted,
                    onRequestPermission = { requestLocation() },
                    onToggleRecording = ::onToggleRecording,
                    recordScreen = recordScreen,
                    onRecordScreenChange = { recordScreen = it; prefs.recordScreen = it },
                    onGraphRange = engine::setGraphRange,
                    onToggleIdle = engine::toggleIdle,
                    onMarker = engine::addMarker,
                    onOpenSessions = { showSessions = true },
                )
            }
            AnalysisDialogs(analysis)
        }
    }

    override fun onResume() {
        super.onResume()
        engine.setScreenVisible(locationPermitted)
    }

    override fun onPause() {
        super.onPause()
        engine.setScreenVisible(false)
    }

    private fun onToggleRecording() {
        when {
            engine.state.timer.running -> RecordingService.stop(this)
            !locationPermitted -> requestLocation()
            else -> requestRecordPermissions()
        }
    }

    private fun requestLocation() {
        locationLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
    }

    private fun requestRecordPermissions() {
        val missing = buildList {
            if (recordScreen && !isGranted(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && !isGranted(Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isEmpty()) startSession() else recordPermissionsLauncher.launch(missing.toTypedArray())
    }

    /** Permissions are settled: record with the screen (asks for consent first) or the sensor log only. */
    private fun startSession() {
        if (recordScreen) askScreenCapture() else RecordingService.startLogOnly(this)
    }

    private fun askScreenCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun isGranted(permission: String) =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
