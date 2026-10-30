package dev.milinko.carsensorstestapp.logging

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvLineTest {
    @Test
    fun nullsBecomeEmptyFieldsAndBooleansBecomeDigits() {
        val line = CsvLine().add(1L).add(null as Float?).add(2.5).add(null as Long?).add(true).add("x")
        assertEquals("1,,2.5,,1,x", line.toString())
    }

    @Test
    fun blankAppendsEmptyFields() {
        assertEquals("a,,", CsvLine().add("a").blank(2).toString())
    }
}
