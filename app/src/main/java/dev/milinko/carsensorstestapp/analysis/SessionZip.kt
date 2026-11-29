package dev.milinko.carsensorstestapp.analysis

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One file to put into the archive; [open] is called once, when its turn comes. */
class ZipSource(val entryName: String, val open: () -> InputStream)

object SessionZip {

    /** The entries of a session zip: `<session name>/<file>`, always with forward slashes. */
    fun sources(session: SessionInfo, open: (FileRow) -> InputStream): List<ZipSource> =
        session.files.map { file -> ZipSource("${session.name}/${file.displayName}") { open(file) } }

    /**
     * Writes [sources] as a zip into [out] (which the caller closes) and returns how many bytes the
     * files hold unpacked.
     */
    fun write(sources: List<ZipSource>, out: OutputStream): Long {
        val zip = ZipOutputStream(out)
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        for (source in sources) {
            zip.putNextEntry(ZipEntry(source.entryName))
            source.open().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    zip.write(buffer, 0, read)
                    total += read
                }
            }
            zip.closeEntry()
        }
        zip.finish()
        return total
    }

    private const val BUFFER_BYTES = 64 * 1024
}
