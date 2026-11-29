package dev.milinko.carsensorstestapp.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

class SessionZipTest {

    private class TrackedStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var closed = false
        override fun close() {
            closed = true
            super.close()
        }
    }

    private fun readZip(bytes: ByteArray): Map<String, String> {
        val result = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                result[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        return result
    }

    @Test
    fun entriesAreNamedSessionSlashFileAndKeepTheirContent() {
        val session = SessionInfo(
            "2026-11-25_13-31-23",
            listOf(FileRow(1, "accel.csv", "Documents/CarSensors/2026-11-25_13-31-23/", 9), FileRow(2, "session.json", "p", 2)),
        )
        val content = mapOf(1L to "t_ns,x\n1,2", 2L to "{}")
        val sources = SessionZip.sources(session) { ByteArrayInputStream(content.getValue(it.id).toByteArray()) }
        val out = ByteArrayOutputStream()
        val unpacked = SessionZip.write(sources, out)

        val entries = readZip(out.toByteArray())
        assertEquals(listOf("2026-11-25_13-31-23/accel.csv", "2026-11-25_13-31-23/session.json"), entries.keys.toList())
        assertEquals("t_ns,x\n1,2", entries["2026-11-25_13-31-23/accel.csv"])
        assertEquals("{}", entries["2026-11-25_13-31-23/session.json"])
        assertEquals(12L, unpacked)
        assertTrue("no backslashes in names", entries.keys.none { '\\' in it })
    }

    @Test
    fun everyInputStreamIsClosed() {
        val streams = listOf(TrackedStream(ByteArray(10)), TrackedStream(ByteArray(5)))
        val sources = streams.mapIndexed { i, s -> ZipSource("s/f$i") { s as InputStream } }
        SessionZip.write(sources, ByteArrayOutputStream())
        assertTrue(streams.all { it.closed })
    }

    @Test
    fun largeFilesAreCopiedCompletely() {
        val big = ByteArray(3 * 1024 * 1024 + 17) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        val unpacked = SessionZip.write(listOf(ZipSource("s/big.bin") { ByteArrayInputStream(big) }), out)
        assertEquals(big.size.toLong(), unpacked)
        var restored: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            zip.nextEntry
            restored = zip.readBytes()
        }
        assertTrue(big.contentEquals(restored))
    }
}
