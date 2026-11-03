package dev.milinko.carsensorstestapp.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlgorithmInfoTest {
    @Test
    fun textsContainTheRealNumbersAndNoUnexpandedTemplates() {
        val d = AlgorithmInfo.descriptions()
        d.forEach { (key, text) ->
            assertFalse("$key still has a template: $text", text.contains("\$") || text.contains("{") || text.contains("}"))
        }
        assertTrue(d.getValue("vib_engine").contains("10.0 Hz"))
        assertTrue(d.getValue("vib_road").contains("1.0 to 10.0 Hz"))
        assertTrue(d.getValue("marker_span").contains("0.4 m/s2"))
        assertTrue(d.getValue("marker_span").contains("5.0 s and 0.3 s"))
    }

    @Test
    fun everyKeyIsPresent() {
        assertEquals(setOf("filters", "vib_engine", "vib_road", "marker_span"), AlgorithmInfo.descriptions().keys)
    }
}
