package dev.milinko.carsensorstestapp.sensors

/**
 * Recording timer; the same clock is shown on screen to align the video with the log.
 * After stopping it keeps showing the length of the finished session until the next start.
 */
class SessionTimer {
    var running = false
        private set
    private var startMs = 0L
    private var finishedMs = 0L

    fun toggle(nowMs: Long) {
        running = !running
        if (running) {
            startMs = nowMs
            finishedMs = 0L
        } else {
            finishedMs = nowMs - startMs
        }
    }

    fun elapsedMs(nowMs: Long): Long = if (running) nowMs - startMs else finishedMs
}
