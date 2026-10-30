package dev.milinko.carsensorstestapp

import android.app.Application
import dev.milinko.carsensorstestapp.sensors.SensorEngine

/** Holds the one [SensorEngine] shared by the screen and the recording service. */
class CarSensorsApp : Application() {
    val engine: SensorEngine by lazy { SensorEngine(this) }
}
