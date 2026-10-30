package dev.milinko.carsensorstestapp.model

/** Describes the screen video recorded alongside a session. */
data class VideoInfo(
    val relativePath: String,
    val fileName: String,
    val widthPx: Int,
    val heightPx: Int,
    val bitrateBps: Int,
    val frameRate: Int,
    /** SystemClock.elapsedRealtimeNanos() right after the recorder started; accurate to ~100-300 ms. */
    val startElapsedNs: Long,
)
