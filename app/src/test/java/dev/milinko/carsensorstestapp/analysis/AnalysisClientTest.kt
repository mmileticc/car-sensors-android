package dev.milinko.carsensorstestapp.analysis

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files

class AnalysisClientTest {

    @Test
    fun analyzeUrlAcceptsHostWithOrWithoutSchemeAndSlash() {
        assertEquals("https://a.b.io/analyze", AnalysisClient.analyzeUrl("a.b.io").toString())
        assertEquals("https://a.b.io/analyze", AnalysisClient.analyzeUrl(" https://a.b.io/ ").toString())
        assertEquals("http://localhost:8000/analyze", AnalysisClient.analyzeUrl("http://localhost:8000").toString())
    }

    private fun rejects(url: String): Boolean =
        try { AnalysisClient.analyzeUrl(url); false } catch (e: IllegalArgumentException) { true }

    @Test
    fun analyzeUrlRejectsBlankAndOtherSchemes() {
        assertTrue(rejects("  "))
        assertTrue(rejects("ftp://x.y"))
    }

    @Test
    fun mapsStatusCodes() {
        assertTrue(AnalysisClient.mapResponse(200, "<html>ok</html>") is AnalysisResult.Report)
        fun msg(code: Int, body: String = "") = (AnalysisClient.mapResponse(code, body) as AnalysisResult.Failure).message
        assertTrue(msg(200, "plain").contains("nije izveštaj"))
        assertTrue(msg(401).contains("token"))
        assertTrue(msg(413).contains("prevelik"))
        assertTrue(msg(422, "{\"detail\":\"No session.json\"}").contains("No session.json"))
        assertTrue(msg(503, "{\"detail\":\"API_TOKEN not set\"}").contains("API_TOKEN"))
        assertTrue(msg(503, "{\"detail\":\"Another analysis is running, try again in a minute.\"}").contains("drugu analizu"))
        assertTrue(msg(503, "<html>Service Unavailable</html>").contains("spava"))
        assertTrue(msg(503, "").contains("nije dostupan"))
        assertTrue(msg(504).contains("predugo"))
        assertTrue(msg(500).contains("500"))
        assertTrue(msg(302).contains("preusmerava"))
        assertTrue(msg(404).contains("servis za analizu"))
    }

    @Test
    fun extractsAndUnescapesDetail() {
        assertEquals("a \"b\"\nč", AnalysisClient.extractDetail("{\"detail\":\"a \\\"b\\\"\\nčc\"}")?.replace("čc", "č"))
        assertEquals("č", AnalysisClient.extractDetail("{\"detail\":\"\\u010d\"}"))
        assertEquals(null, AnalysisClient.extractDetail("<html>"))
    }

    @Test
    fun multipartLengthMatchesParts() {
        val b = MultipartBody("XYZ", "a.zip", 100)
        assertEquals((b.head.size + 100 + b.tail.size).toLong(), b.totalLength)
        assertTrue(b.contentType.endsWith("boundary=XYZ"))
    }

    private fun withServer(handler: (com.sun.net.httpserver.HttpExchange) -> Unit, block: (String) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/analyze") { ex -> handler(ex); ex.close() }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }

    private fun zipFile(size: Int): File {
        val f = Files.createTempFile("t", ".zip").toFile()
        f.writeBytes(ByteArray(size) { (it % 200).toByte() })
        return f
    }

    @Test
    fun uploadsFileWithTokenAndReturnsReport() {
        var gotToken: String? = null
        var gotBody = ByteArray(0)
        var gotType: String? = null
        val html = "<html>izveštaj</html>".toByteArray()
        withServer({ ex ->
            gotToken = ex.requestHeaders.getFirst("X-Token")
            gotType = ex.requestHeaders.getFirst("Content-Type")
            gotBody = ex.requestBody.readBytes()
            ex.sendResponseHeaders(200, html.size.toLong())
            ex.responseBody.write(html)
        }) { url ->
            val zip = zipFile(300_000)
            var last = 0f
            val r = AnalysisClient().send(url, "tok", zip) { last = it }
            assertEquals("<html>izveštaj</html>", (r as AnalysisResult.Report).html)
            assertEquals("tok", gotToken)
            assertTrue(gotType!!.startsWith("multipart/form-data; boundary="))
            assertEquals(1f, last, 0f)
            val body = String(gotBody, Charsets.ISO_8859_1)
            assertTrue(body.contains("name=\"file\"; filename=\"${zip.name}\""))
            assertTrue(gotBody.size > 300_000)
        }
    }

    @Test
    fun wrongTokenGivesClearMessage() {
        withServer({ ex ->
            ex.sendResponseHeaders(401, -1)
        }) { url ->
            val r = AnalysisClient().send(url, "bad", zipFile(1000)) {}
            assertTrue((r as AnalysisResult.Failure).message.contains("token"))
        }
    }

    @Test
    fun refusalBeforeBodyIsReadStillGivesTheAnswer() {
        withServer({ ex ->
            val msg = "{\"detail\":\"too big\"}".toByteArray()
            ex.sendResponseHeaders(413, msg.size.toLong())
            ex.responseBody.write(msg)
        }) { url ->
            val r = AnalysisClient().send(url, "t", zipFile(8_000_000)) {}
            val m = (r as AnalysisResult.Failure).message
            assertTrue(m, m.contains("prevelik"))  // either the 413 answer or the aborted-upload message, both mention it
        }
    }

    @Test
    fun unreachableServerIsAFailureNotACrash() {
        val r = AnalysisClient(connectTimeoutMs = 1000).send("http://127.0.0.1:1", "t", zipFile(10)) {}
        assertTrue((r as AnalysisResult.Failure).message.contains("povežem"))
    }

    @Test
    fun waitsAndRetriesWhileTheServerIsWakingUp() {
        var calls = 0
        val html = "<html>ok</html>".toByteArray()
        withServer({ ex ->
            ex.requestBody.readBytes()
            calls++
            if (calls < 3) {
                ex.sendResponseHeaders(503, -1)
            } else {
                ex.sendResponseHeaders(200, html.size.toLong())
                ex.responseBody.write(html)
            }
        }) { url ->
            val waits = mutableListOf<Int>()
            val r = AnalysisClient().sendPatiently(url, "t", zipFile(1000), 10_000, 50, { waits += it }, {})
            assertTrue(r is AnalysisResult.Report)
            assertEquals(3, calls)
            assertEquals(listOf(2, 3), waits)
        }
    }

    @Test
    fun givesUpWhenTheServerStaysUnavailable() {
        var calls = 0
        withServer({ ex ->
            ex.requestBody.readBytes()
            calls++
            ex.sendResponseHeaders(503, -1)
        }) { url ->
            val r = AnalysisClient().sendPatiently(url, "t", zipFile(1000), 300, 100, {}, {})
            assertTrue((r as AnalysisResult.Failure).message.contains("nije dostupan"))
            assertTrue(calls in 2..4)
        }
    }

    @Test
    fun doesNotRetryAWrongToken() {
        var calls = 0
        withServer({ ex ->
            ex.requestBody.readBytes()
            calls++
            ex.sendResponseHeaders(401, -1)
        }) { url ->
            AnalysisClient().sendPatiently(url, "t", zipFile(1000), 5_000, 50, {}, {})
            assertEquals(1, calls)
        }
    }

    @Test
    fun baseUrlIsTheHomePage() {
        assertEquals("https://a.b.io/", AnalysisClient.baseUrl("a.b.io/").toString())
    }

    @Test
    fun aSleepingServerGetsABrowserLikeVisitBetweenAttempts() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var agent: String? = null
        server.createContext("/analyze") { ex ->
            ex.requestBody.readBytes()
            val page = "<html>waking up</html>".toByteArray()
            ex.sendResponseHeaders(503, page.size.toLong())
            ex.responseBody.write(page)
            ex.close()
        }
        server.createContext("/") { ex ->
            if (ex.requestURI.path == "/") agent = ex.requestHeaders.getFirst("User-Agent")
            ex.sendResponseHeaders(200, -1)
            ex.close()
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}"
            val r = AnalysisClient().sendPatiently(url, "t", zipFile(100), 300, 100, {}, {})
            assertTrue((r as AnalysisResult.Failure).sleeping)
            assertTrue(agent.orEmpty().startsWith("Mozilla/5.0"))
        } finally {
            server.stop(0)
        }
    }
}
