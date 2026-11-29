package dev.milinko.carsensorstestapp.analysis

import android.content.ContentResolver
import android.content.ContentUris
import android.provider.MediaStore
import dev.milinko.carsensorstestapp.logging.SessionFormat
import java.io.IOException
import java.io.InputStream

/** One file of a session as MediaStore reports it. */
data class FileRow(val id: Long, val displayName: String, val relativePath: String, val sizeBytes: Long)

/** The files of one session folder. */
data class SessionInfo(val name: String, val files: List<FileRow>) {
    val sizeBytes: Long get() = files.sumOf { it.sizeBytes }

    /** Without the metadata file and the accelerometer log there is nothing to analyze. */
    val isUsable: Boolean
        get() = files.any { it.displayName == SessionFormat.METADATA_FILE } &&
            files.any { it.displayName == SessionFormat.ACCEL.fileName }
}

/**
 * Groups MediaStore rows into sessions: a session is a folder directly under [root].
 * Newest first (the folder name is the start time). Anything else under [root] is ignored.
 */
fun groupSessions(rows: List<FileRow>, root: String = SessionFormat.ROOT_DIR): List<SessionInfo> {
    val prefix = root.trimEnd('/') + "/"
    return rows
        .mapNotNull { row ->
            if (!row.relativePath.startsWith(prefix)) return@mapNotNull null
            val folder = row.relativePath.removePrefix(prefix).trimEnd('/')
            if (folder.isEmpty() || folder.contains('/')) null else folder to row
        }
        .groupBy({ it.first }, { it.second })
        .map { (name, files) -> SessionInfo(name, files.sortedBy { it.displayName }) }
        .sortedByDescending { it.name }
}

/**
 * Reads the sessions this app recorded. Files created by an app are readable by it through MediaStore
 * without any storage permission (they would not be after an uninstall and reinstall).
 */
class SessionRepository(private val resolver: ContentResolver) {

    private val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    fun list(): List<SessionInfo> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.SIZE,
        )
        val rows = mutableListOf<FileRow>()
        resolver.query(
            collection, projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("${SessionFormat.ROOT_DIR}/%"), null,
        )?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val path = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            while (cursor.moveToNext()) {
                rows += FileRow(cursor.getLong(id), cursor.getString(name), cursor.getString(path), cursor.getLong(size))
            }
        }
        return groupSessions(rows)
    }

    fun open(file: FileRow): InputStream =
        resolver.openInputStream(ContentUris.withAppendedId(collection, file.id))
            ?: throw IOException("Cannot open ${file.displayName}")
}
