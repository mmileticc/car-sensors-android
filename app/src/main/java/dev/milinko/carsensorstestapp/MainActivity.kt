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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.milinko.carsensorstestapp.recording.RecordingService
import dev.milinko.carsensorstestapp.sensors.SensorEngine
import dev.milinko.carsensorstestapp.ui.MainScreen

class MainActivity : ComponentActivity() {

    private val engine: SensorEngine get() = (application as CarSensorsApp).engine
    private var locationPermitted by mutableStateOf(false)

    private val locationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            locationPermitted = granted // onResume follows and turns the sensors on
        }

    /** Microphone is required; the notification permission is optional (the service runs without it). */
    private val recordPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (isGranted(Manifest.permission.RECORD_AUDIO)) askScreenCapture()
            else engine.reportError("Treba dozvola za mikrofon (zvuk kabine i naracija).")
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

        setContent {
            MainScreen(
                state = engine.state,
                locationPermitted = locationPermitted,
                onRequestPermission = { locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                onToggleRecording = ::onToggleRecording,
            )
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
            !locationPermitted -> locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            else -> requestRecordPermissions()
        }
    }

    private fun requestRecordPermissions() {
        val missing = buildList {
            if (!isGranted(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && !isGranted(Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isEmpty()) askScreenCapture() else recordPermissionsLauncher.launch(missing.toTypedArray())
    }

    private fun askScreenCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun isGranted(permission: String) =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
