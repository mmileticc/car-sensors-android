package dev.milinko.carsensorstestapp.analysis

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.UUID

sealed interface AnalysisResult {
    /** The self-contained HTML report. */
    data class Report(val html: String) : AnalysisResult

    /** [message] is ready to show to the user; [retryable] means the server may simply not be ready yet. */
    data class Failure(
        val message: String,
        val retryable: Boolean = false,
        /** The hosting platform answered with its "waking up" page: only a visit in a browser wakes the container. */
        val sleeping: Boolean = false,
    ) : AnalysisResult
}

/** The multipart/form-data body of one zip upload, with its exact length (needed to stream it). */
class MultipartBody(val boundary: String, fileName: String, val fileLength: Long) {
    val head: ByteArray = (
        "--$boundary\r\n" +
            "Content-Disposition: form-data; name=\"file\"; filename=\"${fileName.replace("\"", "_")}\"\r\n" +
            "Content-Type: application/zip\r\n\r\n"
        ).toByteArray(Charsets.UTF_8)
    val tail: ByteArray = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
    val totalLength: Long get() = head.size + fileLength + tail.size
    val contentType: String get() = "multipart/form-data; boundary=$boundary"
}

/** Sends a session zip to the analysis service (POST /analyze, header X-Token) and returns its report. */
class AnalysisClient(
    private val connectTimeoutMs: Int = 20_000,
    /** A cold service needs up to about a minute to wake and the analysis itself up to 100 s. */
    private val readTimeoutMs: Int = 180_000,
) {

    /**
     * [send], repeated while the server is not ready (a sleeping container answers 503 or refuses the
     * connection for a while), for at most [maxWaitMs] in total. [onWaiting] gets the attempt number
     * before each pause. Other failures and successes are returned at once.
     */
    fun sendPatiently(
        serverUrl: String,
        token: String,
        zip: File,
        maxWaitMs: Long = 150_000,
        retryDelayMs: Long = 8_000,
        onWaiting: (attempt: Int) -> Unit,
        onProgress: (Float) -> Unit,
    ): AnalysisResult {
        val start = System.nanoTime()
        var attempt = 1
        while (true) {
            val result = send(serverUrl, token, zip, onProgress)
            if (result !is AnalysisResult.Failure || !result.retryable) return result
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            if (elapsedMs + retryDelayMs > maxWaitMs) return result
            // Waiting longer does not help a sleeping server nobody visits; hand over to the user's browser.
            if (result.sleeping && attempt >= MAX_WAKE_ATTEMPTS) return result
            attempt++
            onWaiting(attempt)
            if (result.sleeping) wakeUp(serverUrl)
            try {
                Thread.sleep(retryDelayMs)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                return result
            }
        }
    }

    /**
     * Visits the server's home page the way a browser does. The hosting platform only wakes a sleeping
     * container for browser visits, so this may not be enough; the app then offers to open the browser.
     */
    fun wakeUp(serverUrl: String) {
        val url = try { baseUrl(serverUrl) } catch (e: IllegalArgumentException) { return }
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            connection.responseCode
        } catch (e: IOException) {
            // Nothing to do: the next attempt shows how it went.
        } finally {
            connection.disconnect()
        }
    }

    fun send(serverUrl: String, token: String, zip: File, onProgress: (Float) -> Unit): AnalysisResult {
        val url = try {
            analyzeUrl(serverUrl)
        } catch (e: IllegalArgumentException) {
            return AnalysisResult.Failure(e.message ?: "Adresa servera nije ispravna.")
        }
        val body = MultipartBody(UUID.randomUUID().toString().replace("-", ""), zip.name, zip.length())
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.instanceFollowRedirects = false   // a redirected POST would silently become a GET
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("X-Token", token)
            connection.setRequestProperty("Content-Type", body.contentType)
            connection.setRequestProperty("Accept", "text/html")
            connection.setFixedLengthStreamingMode(body.totalLength)

            // Connecting happens here, outside the inner try, so connection errors keep their own messages.
            val out = connection.outputStream
            try {
                out.use {
                    it.write(body.head)
                    zip.inputStream().use { input -> copyWithProgress(input, it, zip.length(), onProgress) }
                    it.write(body.tail)
                    it.flush()
                }
            } catch (e: SocketTimeoutException) {
                throw e
            } catch (e: IOException) {
                // The service may refuse an upload (wrong token, too big) before it has read all of it,
                // and then the write fails although a clear answer may be waiting.
                val early = readReply(connection)
                if (early != null) return early
                return AnalysisResult.Failure(
                    "Server je prekinuo slanje (pogrešan token ili prevelik snimak?): ${e.message ?: e.javaClass.simpleName}",
                )
            }
            return readReply(connection)
                ?: AnalysisResult.Failure("Server nije vratio odgovor.")
        } catch (e: UnknownHostException) {
            return AnalysisResult.Failure("Adresa servera nije nađena. Proveri adresu i internet.")
        } catch (e: ConnectException) {
            return AnalysisResult.Failure("Ne mogu da se povežem sa serverom.", retryable = true)
        } catch (e: SocketTimeoutException) {
            return AnalysisResult.Failure(
                "Server nije odgovorio na vreme. Prvi poziv posle mirovanja može da traje oko minut, pokušaj ponovo.",
            )
        } catch (e: IOException) {
            return AnalysisResult.Failure("Veza sa serverom nije uspela: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            connection.disconnect()
        }
    }

    /** Null when there is no HTTP answer at all. */
    private fun readReply(connection: HttpURLConnection): AnalysisResult? {
        val code = try {
            connection.responseCode
        } catch (e: IOException) {
            return null
        }
        if (code <= 0) return null
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        val text = try {
            stream?.let { readLimited(it, MAX_RESPONSE_BYTES) } ?: ""
        } catch (e: ResponseTooLarge) {
            return AnalysisResult.Failure("Odgovor servera je prevelik.")
        }
        return mapResponse(code, text)
    }

    private class ResponseTooLarge : IOException()

    private fun readLimited(input: InputStream, limit: Int): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        input.use {
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                if (out.size() + read > limit) throw ResponseTooLarge()
                out.write(buffer, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun copyWithProgress(input: InputStream, out: java.io.OutputStream, total: Long, onProgress: (Float) -> Unit) {
        val buffer = ByteArray(64 * 1024)
        var sent = 0L
        var lastReported = -1
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            sent += read
            val percent = if (total > 0) (sent * 100 / total).toInt() else 100
            if (percent != lastReported) {
                lastReported = percent
                onProgress(percent / 100f)
            }
        }
    }

    companion object {
        private const val MAX_WAKE_ATTEMPTS = 3
        const val MAX_RESPONSE_BYTES = 16 * 1024 * 1024
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36"

        /** The service's home page, the address to open in a browser to wake it. */
        fun baseUrl(serverUrl: String): URL {
            val analyze = analyzeUrl(serverUrl).toString()
            return URL(analyze.removeSuffix("/analyze") + "/")
        }

        /** Accepts "host", "https://host" and "https://host/"; plain http only for testing against a local server. */
        fun analyzeUrl(serverUrl: String): URL {
            val trimmed = serverUrl.trim().trimEnd('/')
            require(trimmed.isNotEmpty()) { "Adresa servera nije upisana." }
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            val uri = try {
                URI(withScheme)
            } catch (e: Exception) {
                throw IllegalArgumentException("Adresa servera nije ispravna.")
            }
            require(uri.scheme == "https" || uri.scheme == "http") { "Adresa servera mora da počne sa https://" }
            require(!uri.host.isNullOrEmpty()) { "Adresa servera nije ispravna." }
            return URL("$withScheme/analyze")
        }

        /** Turns the service's answer into a result for the user. */
        fun mapResponse(code: Int, body: String): AnalysisResult {
            val detail = extractDetail(body)
            return when {
                code == 200 ->
                    if (body.contains("<html", ignoreCase = true)) AnalysisResult.Report(body)
                    else AnalysisResult.Failure("Odgovor servera nije izveštaj.")
                code in 300..399 ->
                    AnalysisResult.Failure("Server preusmerava zahtev. Proveri da adresa počinje sa https:// i da je tačna.")
                code == 401 -> AnalysisResult.Failure("Pogrešan token. Proveri ga u podešavanjima.")
                code == 404 || code == 405 ->
                    AnalysisResult.Failure("Ova adresa ne izgleda kao servis za analizu (HTTP $code).")
                code == 413 -> AnalysisResult.Failure("Snimak je prevelik za server.")
                code == 422 ->
                    AnalysisResult.Failure("Server ne može da analizira ovaj snimak" + (detail?.let { ": $it" } ?: "."))
                code == 503 && detail?.contains("API_TOKEN") == true ->
                    AnalysisResult.Failure("Server nema podešen token (API_TOKEN).")
                code == 503 && detail?.contains("Another analysis") == true ->
                    AnalysisResult.Failure("Server radi drugu analizu. Pokušaj ponovo za minut.", retryable = true)
                // Any other 503 comes from the hosting platform (e.g. the container is still waking up).
                code == 503 && body.contains("<html", ignoreCase = true) ->
                    AnalysisResult.Failure(
                        "Server spava. Dugme „Probudi server“ ga otvara u pregledaču (oko minut), pa pokušaj ponovo.",
                        retryable = true, sleeping = true,
                    )
                code == 503 || code == 502 ->
                    AnalysisResult.Failure("Server nije dostupan. Pokušaj ponovo za minut.", retryable = true)
                code == 504 -> AnalysisResult.Failure("Analiza je predugo trajala i prekinuta je.")
                code in 500..599 -> AnalysisResult.Failure("Greška na serveru pri analizi (HTTP $code).")
                else -> AnalysisResult.Failure("Neočekivan odgovor servera (HTTP $code).")
            }
        }

        private val DETAIL = Regex("\"detail\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

        /** The "detail" text of the service's JSON error, or null when the body has none. */
        fun extractDetail(body: String): String? {
            val raw = DETAIL.find(body)?.groupValues?.get(1) ?: return null
            return unescapeJson(raw)
        }

        private fun unescapeJson(text: String): String {
            val out = StringBuilder()
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c != '\\' || i + 1 >= text.length) {
                    out.append(c); i++; continue
                }
                when (val next = text[i + 1]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    'r' -> out.append('\r')
                    'u' -> {
                        val hex = text.substring(i + 2, minOf(i + 6, text.length))
                        val code = hex.takeIf { it.length == 4 }?.toIntOrNull(16)
                        if (code != null) { out.append(code.toChar()); i += 6; continue }
                        out.append('u')
                    }
                    else -> out.append(next)
                }
                i += 2
            }
            return out.toString()
        }
    }
}
