package dev.milinko.carsensorstestapp.logging

/** Builds one CSV line without locale-dependent formatting; null values become empty fields. */
class CsvLine {
    private val sb = StringBuilder(128)
    private var first = true

    private fun separator() {
        if (first) first = false else sb.append(',')
    }

    fun add(v: Long): CsvLine { separator(); sb.append(v); return this }
    fun add(v: Int): CsvLine { separator(); sb.append(v); return this }
    fun add(v: Boolean): CsvLine { separator(); sb.append(if (v) 1 else 0); return this }
    fun add(v: String): CsvLine { separator(); sb.append(v); return this }
    fun add(v: Float?): CsvLine { separator(); if (v != null) sb.append(v); return this }
    fun add(v: Double?): CsvLine { separator(); if (v != null) sb.append(v); return this }
    fun add(v: Long?): CsvLine { separator(); if (v != null) sb.append(v); return this }

    /** Appends [count] empty fields. */
    fun blank(count: Int = 1): CsvLine { repeat(count) { separator() }; return this }

    override fun toString(): String = sb.toString()
}
