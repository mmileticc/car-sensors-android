package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.LowPassVec3
import dev.milinko.carsensorstestapp.math.Vec3

/**
 * Vibration measure: RMS of linear acceleration after a high-pass filter, so slow
 * acceleration and turning stay out of the measure. A window is closed by calling [closeWindow].
 */
class VibrationMeter {
    private val slowPart = LowPassVec3(HIGH_PASS_TAU_S)
    private var sumSq = 0.0
    private var n = 0
    private val rmsHistory = ArrayDeque<Float>()

    val history: List<Float> get() = rmsHistory.toList()

    /** Average of the last few windows, for the displayed number. */
    val current: Float
        get() = rmsHistory.takeLast(SMOOTHING_WINDOWS).let { if (it.isEmpty()) 0f else it.average().toFloat() }

    fun onLinearAccel(linear: Vec3, dt: Float) {
        val vibrating = linear - slowPart.update(linear, dt)
        sumSq += (vibrating dot vibrating).toDouble()
        n++
    }

    /** Closes the current window and returns its RMS. */
    fun closeWindow(): Float {
        val rms = if (n > 0) kotlin.math.sqrt(sumSq / n).toFloat() else 0f
        sumSq = 0.0
        n = 0
        rmsHistory.addLast(rms)
        while (rmsHistory.size > HISTORY_SIZE) rmsHistory.removeFirst()
        return rms
    }

    fun clear() {
        rmsHistory.clear()
        slowPart.reset()
        sumSq = 0.0
        n = 0
    }

    private companion object {
        const val HIGH_PASS_TAU_S = 0.3f
        const val SMOOTHING_WINDOWS = 10
        const val HISTORY_SIZE = 100
    }
}
