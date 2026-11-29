package dev.milinko.carsensorstestapp.analysis

import android.content.Context

/**
 * Where to send a finished session for analysis. The token is a password for the service, so it lives
 * only here on the phone and never in the source code. Nothing is preset: the address and the token
 * are typed once on the "Snimci" screen.
 */
class AnalysisPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_URL, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_URL, value.trim()).apply()
        }

    var token: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    /** Whether the app offers the analysis by itself when a recording ends. */
    var autoOffer: Boolean
        get() = prefs.getBoolean(KEY_AUTO_OFFER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_OFFER, value).apply()
        }

    val configured: Boolean get() = serverUrl.isNotBlank() && token.isNotBlank()

    private companion object {
        const val FILE = "analysis_prefs"
        const val KEY_URL = "server_url"
        const val KEY_TOKEN = "token"
        const val KEY_AUTO_OFFER = "auto_offer"
    }
}
