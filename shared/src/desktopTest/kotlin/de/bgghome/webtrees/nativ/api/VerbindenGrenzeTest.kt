package de.bgghome.webtrees.nativ.api

import de.bgghome.webtrees.nativ.data.Ablage
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Ein Server, der die Verbindung annimmt und dann schweigt: beim Verbinden und Anmelden endet der Aufruf an der
 * Gesamtgrenze mit einem Fehler, statt die Lesegrenze von einer Minute abzuwarten.
 */
class VerbindenGrenzeTest {
    private val stumm = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val offen = java.util.Collections.synchronizedList(mutableListOf<Socket>())

    init {
        thread(isDaemon = true) { runCatching { while (true) offen += stumm.accept() } }
    }

    @AfterTest fun stop() {
        offen.forEach { runCatching { it.close() } }
        stumm.close()
    }

    private fun client() = WtClient(StummAblage(), StummAblage(), userAgent = "test", verbindenGrenzeS = 2).also {
        it.baseUrl = "http://127.0.0.1:${stumm.localPort}"
    }

    private fun dauer(block: suspend () -> Unit): Long {
        val start = System.currentTimeMillis()
        assertFailsWith<IOException> { runBlocking { block() } }
        return System.currentTimeMillis() - start
    }

    @Test fun verbindenEndetAnDerGesamtgrenze() {
        val ms = dauer { client().infoMitGeraet(begrenzt = true) }
        assertTrue(ms in 1500..10_000, "nach etwa zwei Sekunden, war $ms ms")
    }

    @Test fun anmeldenEndetAnDerGesamtgrenze() {
        val ms = dauer { client().login("x", "y", begrenzt = true) }
        assertTrue(ms in 1500..10_000, "nach etwa zwei Sekunden, war $ms ms")
    }
}

private class StummAblage : Ablage {
    private val m = mutableMapOf<String, Any>()
    override fun getString(key: String, default: String?) = m[key] as? String ?: default
    override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
    override fun leeren() = m.clear()
}
