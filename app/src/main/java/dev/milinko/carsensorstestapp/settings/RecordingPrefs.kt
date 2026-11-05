package dev.milinko.carsensorstestapp.settings

import android.content.Context

/** Remembers whether a session also records the screen (video + narration) or only the sensor log. */
class RecordingPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Default is on, which is the original behaviour. */
    var recordScreen: Boolean
        get() = prefs.getBoolean(KEY_RECORD_SCREEN, true)
        set(value) {
            prefs.edit().putBoolean(KEY_RECORD_SCREEN, value).apply()
        }

    private companion object {
        const val FILE = "recording_prefs"
        const val KEY_RECORD_SCREEN = "record_screen"
    }
}
