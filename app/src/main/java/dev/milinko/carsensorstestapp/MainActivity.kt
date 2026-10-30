package dev.milinko.carsensorstestapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.milinko.carsensorstestapp.sensors.SensorEngine
import dev.milinko.carsensorstestapp.ui.MainScreen

class MainActivity : ComponentActivity() {

    private lateinit var engine: SensorEngine
    private var locationPermitted by mutableStateOf(false)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            locationPermitted = granted
            if (granted) engine.start()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        engine = SensorEngine(applicationContext)
        locationPermitted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

        setContent {
            MainScreen(
                state = engine.state,
                locationPermitted = locationPermitted,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                onToggleRecording = engine::toggleRecording,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (locationPermitted) engine.start()
    }

    override fun onPause() {
        super.onPause()
        engine.pauseIfIdle()
    }

    override fun onDestroy() {
        super.onDestroy()
        engine.release()
    }
}
