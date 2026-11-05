package dev.milinko.carsensorstestapp.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

class LineWriterTest {
    @Test
    fun writesHeaderAndAllLinesInOrderToEachChannel() {
        val a = ByteArrayOutputStream()
        val b = ByteArrayOutputStream()
        val w = LineWriter()
        val ca = w.open(a, "h1")
        val cb = w.open(b, "h2")
        repeat(1000) { ca.write("a$it"); if (it % 10 == 0) cb.write("b$it") }
        w.close()
        val la = a.toString().lines().filter { it.isNotEmpty() }
        assertEquals(1001, la.size)
        assertEquals("h1", la[0])
        assertEquals("a999", la.last())
        assertEquals(101, b.toString().lines().count { it.isNotEmpty() })
        assertEquals(1100L, w.linesWritten)
        assertNull(w.error)
    }

    @Test
    fun ioErrorIsReportedAndDoesNotCrash() {
        val broken = object : OutputStream() {
            override fun write(b: Int) = throw IOException("disk full")
        }
        val w = LineWriter()
        val c = w.open(broken, "h")
        repeat(10) { c.write("x") }
        w.close()
        assertNotNull(w.error)
    }

    @Test
    fun streamsAreClosedEvenAfterAnIoError() {
        var closed = false
        val broken = object : OutputStream() {
            override fun write(b: Int) = throw IOException("disk full")
            override fun close() { closed = true }
        }
        val w = LineWriter()
        w.open(broken, "h").write("x")
        w.close()
        assertNotNull(w.error)
        assertTrue("stream must be closed to release the file descriptor", closed)
    }

    @Test
    fun anyExceptionFromTheStreamIsReportedAndTheWriterStillCloses() {
        var closed = false
        val broken = object : OutputStream() {
            override fun write(b: Int) = throw IllegalStateException("stream state")
            override fun close() { closed = true }
        }
        val w = LineWriter()
        val c = w.open(broken, "h")
        repeat(5) { c.write("x") }
        w.close()
        // A non-IO exception must not kill the writer thread silently.
        assertNotNull(w.error)
        assertTrue(closed)
    }
}
