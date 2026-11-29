package dev.milinko.carsensorstestapp.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ReportStoreTest {

    private fun store(): ReportStore = ReportStore(Files.createTempDirectory("reports").toFile().resolve("reports"))

    @Test
    fun savedReportCanBeReadBack() {
        val store = store()
        assertFalse(store.exists("2026-11-25_13-31-23"))
        store.save("2026-11-25_13-31-23", "<html>Analiza č ž š</html>")
        assertTrue(store.exists("2026-11-25_13-31-23"))
        assertEquals("<html>Analiza č ž š</html>", store.read("2026-11-25_13-31-23"))
    }

    @Test
    fun savingAgainReplacesTheReportAndLeavesNoTemporaryFile() {
        val store = store()
        store.save("s", "old")
        store.save("s", "new")
        assertEquals("new", store.read("s"))
        val files = store.file("s").parentFile!!.listFiles()!!.map(File::getName)
        assertEquals(listOf("s.html"), files)
    }

    @Test
    fun missingReportIsNull() {
        assertNull(store().read("nope"))
    }

    @Test
    fun nameCannotEscapeTheFolder() {
        assertEquals(".._.._evil", ReportStore.safeName("../../evil"))
        assertFalse(ReportStore.safeName("a/b\\c").contains('/'))
        assertFalse(ReportStore.safeName("a/b\\c").contains('\\'))
        assertEquals("2026-11-25_13-31-23", ReportStore.safeName("2026-11-25_13-31-23"))
    }
}
