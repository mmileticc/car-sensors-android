package dev.milinko.carsensorstestapp.logging

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionFormatTest {
    @Test
    fun fileNamesAndColumnNamesAreUnique() {
        assertEquals(SessionFormat.ALL.size, SessionFormat.ALL.map { it.fileName }.toSet().size)
        SessionFormat.ALL.forEach { assertEquals(it.fileName, it.columns.size, it.columns.toSet().size) }
    }

    @Test
    fun everyFileStartsWithTheTimestampColumn() {
        SessionFormat.ALL.forEach { assertEquals(it.fileName, "t_ns", it.columns.first()) }
    }
}
