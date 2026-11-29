package dev.milinko.carsensorstestapp.analysis

import android.content.Context
import java.io.File

/** Keeps the HTML report of each analyzed session on the phone, so it can be opened again without the server. */
class ReportStore(private val dir: File) {

    constructor(context: Context) : this(File(context.filesDir, "reports"))

    fun file(sessionName: String): File = File(dir, safeName(sessionName) + ".html")

    fun exists(sessionName: String): Boolean = file(sessionName).isFile

    fun read(sessionName: String): String? = file(sessionName).takeIf { it.isFile }?.readText(Charsets.UTF_8)

    /** Written to a temporary file first, so a failure never leaves a half report behind. */
    fun save(sessionName: String, html: String) {
        dir.mkdirs()
        val target = file(sessionName)
        val temp = File(dir, target.name + ".tmp")
        temp.writeText(html, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.delete()
            check(temp.renameTo(target)) { "Cannot save the report of $sessionName" }
        }
    }

    companion object {
        /** Session names are timestamps, but the name becomes a file name, so be strict. */
        fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9_.-]"), "_")
    }
}
