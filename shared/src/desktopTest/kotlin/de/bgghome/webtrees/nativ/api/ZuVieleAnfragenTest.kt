package de.bgghome.webtrees.nativ.api

import com.sun.net.httpserver.HttpServer
import de.bgghome.webtrees.nativ.data.Ablage
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Issue 91: ein vorgeschalteter Cache antwortet mit 429 "Too Many Requests". Lesende Anfragen warten und kommen noch
 * einmal; bleibt es dabei, kommt der Fehler nach drei Wiederholungen. Aenderungen werden nie von selbst wiederholt.
 */
class ZuVieleAnfragenTest {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val gets = AtomicInteger()
    private val posts = AtomicInteger()
    /** So viele Anfragen (ohne Info) weist der Server zuerst mit 429 ab. */
    private var abweisen = 0

    init {
        server.createContext("/") { ex ->
            val route = ex.requestURI.query.orEmpty().split('&').firstOrNull { it.startsWith("route=") }.orEmpty()
            fun senden(code: Int, typ: String, text: String) {
                val b = text.toByteArray()
                ex.responseHeaders.add("Content-Type", typ)
                if (code == 429) ex.responseHeaders.add("Retry-After", "1")
                ex.sendResponseHeaders(code, b.size.toLong())
                ex.responseBody.use { it.write(b) }
            }
            when {
                route.endsWith("Info") -> senden(200, "application/json", """{"api":17,"module":"1.9.5","csrf":"T"}""")
                (if (ex.requestMethod == "POST") posts else gets).getAndIncrement() < abweisen -> senden(429, "text/html", "<h1>Error 429 Too Many Requests</h1>")
                ex.requestMethod == "POST" -> senden(200, "application/json", """{"ok":true,"xref":"I1"}""")
                else -> senden(200, "application/json", """{"data":[],"page":1,"total":0}""")
            }
        }
        server.start()
    }

    @AfterTest fun stop() = server.stop(0)

    private fun client() = WtClient(DrosselAblage(), DrosselAblage(), userAgent = "test").also {
        it.baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @Test fun lesenWartetUndKommtNochEinmal() = runBlocking {
        abweisen = 2
        val start = System.currentTimeMillis()
        client().individuals("baum", "", 1)
        assertEquals(3, gets.get())
        assertTrue(System.currentTimeMillis() - start >= 1900, "zweimal Retry-After von einer Sekunde")
    }

    @Test fun nachDreiWiederholungenKommtDerFehler() {
        abweisen = 99
        // Retry-After 1 s: drei Wiederholungen, dann die Meldung des Servers
        val e = assertFailsWith<NotJsonException> { runBlocking { client().individuals("baum", "", 1) } }
        assertEquals(429, e.httpStatus)
        assertEquals(1 + WtClient.ZU_VIELE_WIEDERHOLUNGEN, gets.get())
    }

    @Test fun aendernWirdNichtWiederholt() {
        abweisen = 1
        assertFailsWith<Exception> { runBlocking { client().deleteFact("baum", "I1", "abc") } }
        assertEquals(1, posts.get())
    }

    @Test fun wartezeit() {
        assertEquals(5000, WtClient.wartezeitBei429("5", 0))
        assertEquals(20000, WtClient.wartezeitBei429("3600", 0))
        assertEquals(1000, WtClient.wartezeitBei429(null, 0))
        assertEquals(4000, WtClient.wartezeitBei429("Wed, 21 Oct 2026 07:28:00 GMT", 2))
    }
}
private class DrosselAblage : Ablage {
    private val m = mutableMapOf<String, Any>()
    override fun getString(key: String, default: String?) = m[key] as? String ?: default
    override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
    override fun leeren() = m.clear()
}
