package dev.milinko.carsensorstestapp.logging

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One name is shared by the session folder and the video file, so they are easy to pair. */
object SessionNaming {
    fun newName(): String = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
}
