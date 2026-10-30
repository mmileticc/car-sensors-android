package dev.milinko.carsensorstestapp.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Vec3Test {
    @Test
    fun dotAndCrossFollowRightHandRule() {
        val x = Vec3(1f, 0f, 0f)
        val y = Vec3(0f, 1f, 0f)
        assertEquals(0f, x dot y, 1e-6f)
        assertEquals(Vec3(0f, 0f, 1f), x cross y)
    }

    @Test
    fun normalizedHasUnitLengthAndTinyVectorsAreRejected() {
        assertEquals(1f, Vec3(3f, 4f, 0f).normalizedOrNull()!!.norm, 1e-6f)
        assertNull(Vec3(0.1f, 0f, 0f).normalizedOrNull(minNorm = 1f))
    }
}
