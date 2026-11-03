package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Biquad
import dev.milinko.carsensorstestapp.math.LowPassVec3
import dev.milinko.carsensorstestapp.math.Vec3
import kotlin.math.abs
import kotlin.math.sqrt

/** RMS values of one window, all in m/s^2. */
data class VibrationWindow(val total: Float, val engine: Float, val road: Float)

/**
 * Vibration measure in three numbers per window:
 *  - total:  all axes, everything above ~0.5 Hz (what the app showed before);
 *  - engine: all axes above [ENGINE_HP_HZ], where engine harmonics live (14 Hz and up);
 *  - road:   only the vertical axis between [ROAD_HP_HZ] and [ROAD_LP_HZ], where bumps, potholes
 *            and body motion show up without the engine on top of them.
 * A window is closed by [closeWindow]. Filters are designed for the real sensor rate, see [retune].
 */
class VibrationMeter {
    private val slowPart = LowPassVec3(TOTAL_HP_TAU_S)

    private var designedHz = 0.0
    private lateinit var engineHp: Array<Biquad>
    private lateinit var roadHp: Biquad
    private lateinit var roadLp: Biquad

    private var sumTotal = 0.0
    private var sumEngine = 0.0
    private var sumRoad = 0.0
    private var n = 0

    /** Samples still to skip: freshly designed filters start from zero and need time to settle. */
    private var warmupLeft = 0

    init {
        retune(DEFAULT_SAMPLE_HZ)
    }

    /** True when the measured sensor rate is far enough from the design rate to justify new filters. */
    fun needsRetune(sampleHz: Double): Boolean =
        sampleHz > MIN_SAMPLE_HZ && abs(sampleHz - designedHz) / designedHz > RETUNE_TOLERANCE

    /** Starts the filters from scratch (with warm-up), e.g. when sensors resume after a pause. */
    fun restart() = retune(designedHz)

    fun retune(sampleHz: Double) {
        designedHz = sampleHz
        engineHp = Array(3) { Biquad.highPass(ENGINE_HP_HZ, sampleHz) }
        roadHp = Biquad.highPass(ROAD_HP_HZ, sampleHz)
        roadLp = Biquad.lowPass(ROAD_LP_HZ, sampleHz)
        warmupLeft = (WARMUP_S * sampleHz).toInt()
    }

    fun onLinearAccel(linear: Vec3, up: Vec3, dt: Float) {
        val slowlyVarying = slowPart.update(linear, dt)
        val total = linear - slowlyVarying
        val ex = engineHp[0].process(linear.x)
        val ey = engineHp[1].process(linear.y)
        val ez = engineHp[2].process(linear.z)
        val road = roadLp.process(roadHp.process(linear dot up))

        if (warmupLeft > 0) {
            warmupLeft--
            return
        }
        sumTotal += (total dot total).toDouble()
        sumEngine += (ex * ex + ey * ey + ez * ez).toDouble()
        sumRoad += (road * road).toDouble()
        n++
    }

    fun closeWindow(): VibrationWindow {
        val w = if (n == 0) VibrationWindow(0f, 0f, 0f) else VibrationWindow(
            sqrt(sumTotal / n).toFloat(),
            sqrt(sumEngine / n).toFloat(),
            sqrt(sumRoad / n).toFloat(),
        )
        sumTotal = 0.0; sumEngine = 0.0; sumRoad = 0.0; n = 0
        return w
    }

    /** Drops the old baseline, e.g. at the start of a session, so there is no startup spike. */
    fun clear() {
        slowPart.reset()
        sumTotal = 0.0; sumEngine = 0.0; sumRoad = 0.0; n = 0
    }

    companion object {
        const val ENGINE_HP_HZ = 10.0
        const val ROAD_HP_HZ = 1.0
        const val ROAD_LP_HZ = 10.0
        private const val TOTAL_HP_TAU_S = 0.3f
        private const val WARMUP_S = 2.0
        private const val DEFAULT_SAMPLE_HZ = 420.0
        private const val MIN_SAMPLE_HZ = 50.0
        private const val RETUNE_TOLERANCE = 0.05
    }
}
