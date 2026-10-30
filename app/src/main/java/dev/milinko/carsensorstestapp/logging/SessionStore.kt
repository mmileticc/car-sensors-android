package dev.milinko.carsensorstestapp.logging

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import java.io.IOException
import java.io.OutputStream

/**
 * Creates the files of one session under Documents/CarSensors/<name>/ through MediaStore,
 * which needs no storage permission and makes the files visible over USB.
 */
class SessionStore(private val resolver: ContentResolver, val name: String) {

    val relativePath: String = "${SessionFormat.ROOT_DIR}/$name"

    inner class SessionFile internal constructor(private val uri: Uri) {
        /** Opens the file for streaming writes. */
        fun openStream(): OutputStream =
            resolver.openOutputStream(uri, "w") ?: throw IOException("Cannot open $uri")

        /** Replaces the whole content (truncates first). */
        fun overwrite(text: String) {
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
            stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }
    }

    fun create(fileName: String, mimeType: String): SessionFile {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IOException("Cannot create $relativePath/$fileName")
        return SessionFile(uri)
    }
}
