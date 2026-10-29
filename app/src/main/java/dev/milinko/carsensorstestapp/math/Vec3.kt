package dev.milinko.carsensorstestapp.math

import kotlin.math.sqrt

/** Small immutable 3D vector so that the code reads like the formulas on paper. */
data class Vec3(val x: Float, val y: Float, val z: Float) {

    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)
    operator fun div(k: Float) = Vec3(x / k, y / k, z / k)

    infix fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x,
    )

    val norm: Float get() = sqrt(this dot this)

    /** Unit vector, or null if the vector is shorter than [minNorm]. */
    fun normalizedOrNull(minNorm: Float = 1e-6f): Vec3? {
        val n = norm
        return if (n < minNorm) null else this / n
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        fun of(values: FloatArray) = Vec3(values[0], values[1], values[2])
    }
}
