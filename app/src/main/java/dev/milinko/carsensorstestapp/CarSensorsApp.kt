package dev.milinko.carsensorstestapp

import android.app.Application
import dev.milinko.carsensorstestapp.analysis.AnalysisController
import dev.milinko.carsensorstestapp.sensors.SensorEngine

/** Holds the one [SensorEngine] shared by the screen and the recording service, and the analysis uploads. */
class CarSensorsApp : Application() {
    val engine: SensorEngine by lazy { SensorEngine(this) }
    val analysis: AnalysisController by lazy { AnalysisController(this) }
}
