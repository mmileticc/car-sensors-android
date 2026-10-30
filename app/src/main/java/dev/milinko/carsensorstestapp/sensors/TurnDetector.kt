package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.LowPass
import dev.milinko.carsensorstestapp.model.TurnInfo
import dev.milinko.carsensorstestapp.model.TurnKind
import kotlin.math.abs
import kotlin.math.max

/**
 * Detects turns by the angular rate around the vertical axis. A finished turn is
 * classified by total heading change and duration (thresholds are initial guesses).
 * Known limitation: an S-bend within one second of calm is merged into one turn, and its
 * opposite angles cancel, so it is usually reported as no turn at all.
 */
class TurnDetector {
    private val yawFilter = LowPass(YAW_TAU_S)

    var inTurn = false
        private set
    var lastTurn: TurnInfo? = null
        private set

    /** Filtered angular rate, rad/s; positive = left. */
    val yawRate: Float get() = yawFilter.value

    private var time = 0f
    private var angle = 0f
    private var peak = 0f
    private var quietTime = 0f

    fun clearHistory() {
        lastTurn = null
    }

    fun update(yaw: Float, dt: Float, speedMs: Float, lateral: Float?, nowMs: Long) {
        val filtered = yawFilter.update(yaw, dt)
        val lateralAbs = abs(lateral ?: 0f)
        if (!inTurn) {
            if (abs(filtered) > ON_RAD_S && speedMs > MIN_SPEED_MS) {
                accumulate(yaw, dt, lateralAbs)
                if (time > MIN_ONSET_S) inTurn = true
            } else {
                resetAccumulators()
            }
        } else {
            accumulate(yaw, dt, lateralAbs)
            if (abs(filtered) < OFF_RAD_S) {
                quietTime += dt
                if (quietTime > END_QUIET_S) finish(nowMs)
            } else {
                quietTime = 0f
            }
        }
    }

    private fun accumulate(yaw: Float, dt: Float, lateralAbs: Float) {
        time += dt
        angle += yaw * dt
        peak = max(peak, lateralAbs)
    }

    private fun resetAccumulators() {
        time = 0f; angle = 0f; peak = 0f; quietTime = 0f
    }

    private fun finish(nowMs: Long) {
        val deg = Math.toDegrees(angle.toDouble()).toFloat()
        val duration = time - quietTime
        if (abs(deg) >= MIN_TURN_DEG) {
            val kind = if (abs(deg) >= INTERSECTION_MIN_DEG && duration < INTERSECTION_MAX_S)
                TurnKind.INTERSECTION else TurnKind.CURVE
            lastTurn = TurnInfo(deg > 0, abs(deg), duration, peak, kind, nowMs)
        }
        inTurn = false
        resetAccumulators()
    }

    private companion object {
        const val YAW_TAU_S = 0.15f
        const val ON_RAD_S = 0.05f
        const val OFF_RAD_S = 0.03f
        const val MIN_SPEED_MS = 2f
        const val MIN_ONSET_S = 0.5f
        const val END_QUIET_S = 1.0f
        const val MIN_TURN_DEG = 15f
        const val INTERSECTION_MIN_DEG = 60f
        const val INTERSECTION_MAX_S = 12f
    }
}
