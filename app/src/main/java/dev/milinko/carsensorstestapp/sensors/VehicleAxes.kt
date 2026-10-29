package dev.milinko.carsensorstestapp.sensors

import dev.milinko.carsensorstestapp.math.Vec3

/** Orthonormal vehicle axes expressed in phone coordinates. */
class VehicleAxes(val up: Vec3, val forward: Vec3, val left: Vec3) {
    fun longitudinal(horizontal: Vec3): Float = horizontal dot forward
    fun lateral(horizontal: Vec3): Float = horizontal dot left
}
