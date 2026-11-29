package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.data.Ablage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Kein Test im ueblichen Lauf, sondern eine Probe gegen einen echten Server: holt das Commons-Bild zu einem Ort, haengt es
 * wie "Als Ortsbild uebernehmen" an den Ortsdatensatz, liest es zurueck und loescht das Medienobjekt wieder.
 *   WT_ORTSBILDPROBE=1 WT_URL WT_BAUM WT_ORT ("Celle, Niedersachsen, Deutschland") WT_USER WT_PASS
 */
class OrtsbildProbe {
    private class Speicher : Ablage {
        private val m = mutableMapOf<String, Any?>()
        override fun getString(key: String, default: String?) = m[key] as? String ?: default
        override fun putString(key: String, value: String?) { m[key] = value }
        override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
        override fun putBoolean(key: String, value: Boolean) { m[key] = value }
        override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
        override fun leeren() = m.clear()
    }

    @Test
    fun uebernehmenUndEntfernen() {
        System.getenv("WT_ORTSBILDPROBE") ?: return
        val client = WtClient(Speicher(), Speicher(), "wtTux/dev (Ortsbild-Probe)").apply { baseUrl = System.getenv("WT_URL")!! }
        val tree = System.getenv("WT_BAUM")!!; val ort = System.getenv("WT_ORT")!!
        runBlocking {
            client.login(System.getenv("WT_USER")!!, System.getenv("WT_PASS").orEmpty())
            val o = client.place(tree, ort)
            // wie OrtPflege.locXref: fehlt der Ortsdatensatz, wird er angelegt (und am Ende wieder geloescht)
            val angelegt = o.location?.xref == null
            val loc = o.location?.xref ?: client.savePlace(tree, de.bgghome.webtrees.nativ.api.PlaceRequest(o.name)).xref
            val vorher = o.location?.media.orEmpty().map { it.xref }.toSet()
            val aussen = ortAussen(o, null)
            val b = aussen.wiki.bild ?: aussen.wiki.galerie.firstOrNull() ?: error("kein Commons-Bild zu $ort")
            println("Bild: ${b.bild} · ${b.urheber} · ${b.lizenz} · ${b.seite}")
            val bytes = OrtExtern.bildLaden(b.bild) ?: error("Bild nicht ladbar")
            println("Bytes: ${bytes.size}")
            val datei = java.net.URLDecoder.decode(b.seite.substringAfterLast("File:").substringAfterLast('/'), "UTF-8")
            val notiz = listOfNotNull(b.urheber?.let { "© $it" }, b.lizenz, "Wikimedia Commons: " + b.seite).joinToString("\n")
            val w = client.uploadMedia(tree, loc, bytes, datei, "image/jpeg", "Probe Ortsbild", type = "photo", note = notiz)
            println("Antwort: $w")
            val nachher = client.place(tree, ort).location?.media.orEmpty()
            val neu = nachher.filter { it.xref !in vorher }
            println("neu am Ort: " + neu.map { "${it.xref} ${it.title} ${it.thumb != null}" })
            try {
                assertTrue(neu.size == 1, "genau ein neues Medium erwartet")
            } finally {
                neu.forEach { client.deleteRecord(tree, it.xref) }
                if (angelegt) client.deleteRecord(tree, loc)
                println("danach: " + client.place(tree, ort).location?.media.orEmpty().map { it.xref })
            }
        }
    }
}
