package dev.milinko.carsensorstestapp.logging

import java.io.BufferedWriter
import java.io.Closeable
import java.io.OutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Writes lines to several streams on one dedicated thread, so that file I/O never
 * blocks the sensor thread. Streams are flushed about once per second, which bounds
 * the data lost if the app is killed.
 */
class LineWriter : Closeable {

    class Channel internal constructor(
        private val owner: LineWriter,
        internal val out: BufferedWriter,
    ) {
        fun write(line: String) = owner.queue.put(Entry(this, line))
    }

    private class Entry(val channel: Channel?, val line: String?)

    private val queue = LinkedBlockingQueue<Entry>()
    private val channels = CopyOnWriteArrayList<Channel>()
    private val lines = AtomicLong()
    private val thread = Thread(::loop, "session-writer").also { it.start() }

    @Volatile
    var error: String? = null
        private set

    /** Number of data lines (headers excluded) written so far. */
    val linesWritten: Long get() = lines.get()

    fun open(stream: OutputStream, header: String): Channel {
        val out = stream.bufferedWriter(Charsets.UTF_8)
        out.write(header)
        out.write("\n")
        val channel = Channel(this, out)
        channels.add(channel)
        return channel
    }

    override fun close() {
        queue.put(CLOSE)
        thread.join(JOIN_TIMEOUT_MS)
    }

    private fun loop() {
        var lastFlushNs = System.nanoTime()
        while (true) {
            val entry = queue.poll(FLUSH_PERIOD_MS, TimeUnit.MILLISECONDS)
            if (entry === CLOSE) break
            if (entry != null) write(entry)
            if (System.nanoTime() - lastFlushNs > FLUSH_PERIOD_MS * 1_000_000L) {
                flushAll()
                lastFlushNs = System.nanoTime()
            }
        }
        while (true) {
            val rest = queue.poll() ?: break
            if (rest !== CLOSE) write(rest)
        }
        flushAll()
        channels.forEach { attempt { it.out.close() } }
    }

    private fun write(entry: Entry) {
        val channel = entry.channel ?: return
        if (error != null) return // after the first error nothing more is written
        attempt {
            channel.out.write(entry.line)
            channel.out.write("\n")
            lines.incrementAndGet()
        }
    }

    private fun flushAll() = channels.forEach { ch -> attempt { ch.out.flush() } }

    /**
     * Remembers the first error for the UI; later flush and close are still attempted so streams get released.
     * Any exception is caught, not only IOException: if the writer thread died, the queue would grow without
     * limit in RAM during a long drive.
     */
    private inline fun attempt(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (error == null) error = e.message ?: e.javaClass.simpleName
        }
    }

    private companion object {
        const val FLUSH_PERIOD_MS = 1000L
        const val JOIN_TIMEOUT_MS = 5000L
        val CLOSE = Entry(null, null)
    }
}
