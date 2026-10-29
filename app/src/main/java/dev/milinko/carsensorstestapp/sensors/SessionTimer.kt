package dev.milinko.carsensorstestapp.sensors

/** Recording timer; the same clock is shown on screen to align the video with the log. */
class SessionTimer {
    var running = false
        private set
    private var startMs = 0L

    fun toggle(nowMs: Long) {
        running = !running
        if (running) startMs = nowMs
    }

    fun elapsedMs(nowMs: Long): Long = if (running) nowMs - startMs else 0L
}
