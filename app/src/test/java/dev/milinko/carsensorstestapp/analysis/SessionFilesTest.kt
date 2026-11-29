package dev.milinko.carsensorstestapp.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionFilesTest {

    private fun row(id: Long, name: String, path: String, size: Long = 10L) = FileRow(id, name, path, size)

    @Test
    fun groupsFilesByFolderNewestFirst() {
        val rows = listOf(
            row(1, "accel.csv", "Documents/CarSensors/2026-11-24_19-41-03/"),
            row(2, "session.json", "Documents/CarSensors/2026-11-25_13-31-23/"),
            row(3, "gyro.csv", "Documents/CarSensors/2026-11-24_19-41-03/"),
            row(4, "accel.csv", "Documents/CarSensors/2026-11-25_13-31-23/"),
        )
        val sessions = groupSessions(rows)
        assertEquals(listOf("2026-11-25_13-31-23", "2026-11-24_19-41-03"), sessions.map { it.name })
        assertEquals(listOf("accel.csv", "gyro.csv"), sessions[1].files.map { it.displayName })
    }

    @Test
    fun ignoresFilesOutsideTheRootAndOutsideSessionFolders() {
        val rows = listOf(
            row(1, "notes.txt", "Documents/CarSensors/"),                       // directly in the root
            row(2, "deep.csv", "Documents/CarSensors/2026-11-24_19-41-03/sub/"), // nested deeper
            row(3, "other.csv", "Documents/Other/2026-11-24_19-41-03/"),         // another app folder
            row(4, "similar.csv", "Documents/CarSensorsOld/2026-11-24_19-41-03/"),
            row(5, "accel.csv", "Documents/CarSensors/2026-11-26_08-00-00/"),
        )
        assertEquals(listOf("2026-11-26_08-00-00"), groupSessions(rows).map { it.name })
    }

    @Test
    fun sessionIsUsableOnlyWithMetadataAndAccelerometerLog() {
        val full = SessionInfo("s", listOf(row(1, "session.json", "p"), row(2, "accel.csv", "p")))
        val noMetadata = SessionInfo("s", listOf(row(2, "accel.csv", "p")))
        val noAccel = SessionInfo("s", listOf(row(1, "session.json", "p")))
        assertTrue(full.isUsable)
        assertFalse(noMetadata.isUsable)
        assertFalse(noAccel.isUsable)
    }

    @Test
    fun sizeIsTheSumOfTheFiles() {
        val session = SessionInfo("s", listOf(row(1, "a", "p", 100L), row(2, "b", "p", 250L)))
        assertEquals(350L, session.sizeBytes)
    }

    @Test
    fun emptyInputGivesNoSessions() {
        assertTrue(groupSessions(emptyList()).isEmpty())
    }
}
