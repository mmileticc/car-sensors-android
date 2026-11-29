package dev.milinko.carsensorstestapp.analysis

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.Executors

/** One line of the "Snimci" list. */
data class SessionRowUi(val name: String, val sizeBytes: Long, val usable: Boolean, val hasReport: Boolean)

/** What the progress dialog shows; [progress] is null while the length of the wait is unknown. */
data class BusyUi(val sessionName: String, val stage: String, val progress: Float?)

/**
 * Everything about sending sessions for analysis: the list of recorded sessions, the offer made when a
 * recording ends, the upload itself and the stored reports. It lives in the Application (like the sensor
 * engine), so an upload keeps going when the screen is rotated or the activity is recreated. All work runs
 * on one background thread, so only one analysis happens at a time.
 */
class AnalysisController(context: Context) {

    private val appContext = context.applicationContext
    val prefs = AnalysisPrefs(appContext)
    private val repository = SessionRepository(appContext.contentResolver)
    private val reports = ReportStore(appContext)
    private val client = AnalysisClient()
    private val executor = Executors.newSingleThreadExecutor()

    var sessions by mutableStateOf<List<SessionRowUi>>(emptyList())
        private set

    var busy by mutableStateOf<BusyUi?>(null)
        private set

    /** Name of the session just recorded, offered for analysis; null when there is no offer. */
    var offer by mutableStateOf<String?>(null)
        private set

    /** The last problem, shown in a dialog until dismissed. */
    var message by mutableStateOf<String?>(null)
        private set

    /** True when the last failure was a sleeping server, which the user can wake in a browser. */
    var canWake by mutableStateOf(false)
        private set

    /** The session whose report is on screen, and its HTML (null while it is being read). */
    var openedReport by mutableStateOf<String?>(null)
        private set
    var reportHtml by mutableStateOf<String?>(null)
        private set

    var serverUrl by mutableStateOf(prefs.serverUrl)
        private set
    var token by mutableStateOf(prefs.token)
        private set
    var autoOffer by mutableStateOf(prefs.autoOffer)
        private set

    private var lastOffered: String? = null

    fun saveSettings(url: String, newToken: String, auto: Boolean) {
        prefs.serverUrl = url
        prefs.token = newToken
        prefs.autoOffer = auto
        serverUrl = prefs.serverUrl
        token = prefs.token
        autoOffer = prefs.autoOffer
    }

    fun refreshSessions() {
        executor.execute { reload() }
    }

    private fun reload() {
        sessions = try {
            repository.list().map { SessionRowUi(it.name, it.sizeBytes, it.isUsable, reports.exists(it.name)) }
        } catch (e: Exception) {
            message = "Ne mogu da pročitam snimke: ${e.message ?: e.javaClass.simpleName}"
            emptyList()
        }
    }

    /** Called when a recording has ended and its files are closed; offers the analysis once per session. */
    fun onSessionFinished(name: String) {
        refreshSessions()
        if (name == lastOffered) return
        lastOffered = name
        if (prefs.autoOffer && prefs.configured) offer = name
    }

    fun declineOffer() {
        offer = null
    }

    fun dismissMessage() {
        message = null
        canWake = false
    }

    /** The address that wakes the server when opened in a browser, or null when none is set. */
    fun wakeUrl(): String? = try { AnalysisClient.baseUrl(prefs.serverUrl).toString() } catch (e: IllegalArgumentException) { null }

    fun analyze(name: String) {
        offer = null
        if (busy != null) return
        if (!prefs.configured) {
            message = "Prvo upiši adresu servera i token (Snimci → Server za analizu)."
            return
        }
        busy = BusyUi(name, STAGE_PACKING, null)
        executor.execute {
            val result = try {
                run(name)
            } catch (e: Exception) {
                AnalysisResult.Failure("Neočekivana greška: ${e.message ?: e.javaClass.simpleName}")
            }
            busy = null
            when (result) {
                is AnalysisResult.Report -> {
                    try {
                        reports.save(name, result.html)
                        reload()
                        showReport(name, result.html)
                    } catch (e: Exception) {
                        message = "Izveštaj je stigao, ali ne mogu da ga sačuvam: ${e.message ?: e.javaClass.simpleName}"
                    }
                }
                is AnalysisResult.Failure -> {
                    canWake = result.sleeping
                    message = result.message
                }
            }
        }
    }

    private fun run(name: String): AnalysisResult {
        val session = repository.list().firstOrNull { it.name == name }
            ?: return AnalysisResult.Failure("Snimak $name nije nađen.")
        if (!session.isUsable) {
            return AnalysisResult.Failure("Snimak nema podatke za analizu (session.json i accel.csv).")
        }
        if (session.sizeBytes > MAX_UNPACKED_BYTES) {
            return AnalysisResult.Failure(
                "Snimak ima ${session.sizeBytes / MB} MB, a server prima do ${MAX_UNPACKED_BYTES / MB} MB " +
                    "(oko 20 minuta vožnje). Duže snimke analiziraj na laptopu.",
            )
        }
        val dir = File(appContext.cacheDir, "analysis").also { it.mkdirs() }
        dir.listFiles()?.forEach { it.delete() }        // leftovers of an earlier, interrupted upload
        val zip = File(dir, "$name.zip")
        try {
            zip.outputStream().buffered().use { out ->
                SessionZip.write(SessionZip.sources(session, repository::open), out)
            }
            busy = BusyUi(name, STAGE_SENDING, 0f)
            return client.sendPatiently(
                prefs.serverUrl, prefs.token, zip,
                onWaiting = { attempt -> busy = BusyUi(name, "$STAGE_WAKING (pokušaj $attempt)", null) },
            ) { progress ->
                busy = if (progress < 1f) BusyUi(name, STAGE_SENDING, progress) else BusyUi(name, STAGE_WAITING, null)
            }
        } finally {
            zip.delete()
        }
    }

    fun openReport(name: String) {
        openedReport = name
        reportHtml = null
        executor.execute {
            reportHtml = try {
                reports.read(name)
            } catch (e: Exception) {
                null
            } ?: "<html><body>Izveštaj nije nađen ili se ne može pročitati.</body></html>"
        }
    }

    private fun showReport(name: String, html: String) {
        openedReport = name
        reportHtml = html
    }

    fun closeReport() {
        openedReport = null
        reportHtml = null
    }

    companion object {
        /** Matches the service's default limit; a bigger session would be refused after a useless upload. */
        const val MAX_UNPACKED_BYTES = 45L * 1024 * 1024
        private const val MB = 1024L * 1024
        private const val STAGE_PACKING = "Pakujem snimak…"
        private const val STAGE_SENDING = "Šaljem na server…"
        private const val STAGE_WAKING = "Server se budi ili je zauzet, čekam…"
        private const val STAGE_WAITING = "Analiza na serveru (prvi poziv može da traje do minut)…"
    }
}
