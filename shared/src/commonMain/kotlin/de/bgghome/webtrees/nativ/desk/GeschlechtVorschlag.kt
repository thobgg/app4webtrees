package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.mutableStateMapOf
import de.bgghome.webtrees.nativ.api.TreeExport
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.pruefung.geschlechtNachListe

/*
 * Geschlecht nach dem Vornamen vorschlagen (Issue 80), wie es freie Genealogieprogramme tun: gezaehlt wird, wie oft der
 * erste Vorname im eigenen Stammbaum bei Maennern und bei Frauen vorkommt. Vorgeschlagen wird nur bei klarer Mehrheit
 * (mehr als doppelt so oft). Fuer Namen, die der Baum nicht kennt, das Woerterbuch [Vornamen] in der Sprache des Programms,
 * zuletzt die feste Liste der Regel 330.
 * Es bleibt ein Vorschlag: die Wahl im Dialog geht immer vor.
 */
object GeschlechtVorschlag {
    /** Je Stammbaum: Vorname (klein) -> [Maenner, Frauen]. */
    private val zaehler = mutableStateMapOf<String, Map<String, IntArray>>()
    private val laeuft = mutableSetOf<String>()

    /** Der erste Vorname, ohne Rufnamen-Stern und Anfuehrungszeichen, klein geschrieben. */
    fun schluessel(vornamen: String): String =
        vornamen.replace("*", "").replace("\"", "").trim().split(' ', '-').firstOrNull { it.isNotBlank() }.orEmpty().lowercase()

    fun zaehlen(baum: TreeExport): Map<String, IntArray> {
        val m = HashMap<String, IntArray>()
        baum.individuals.values.forEach { i ->
            val p = i.person
            if (p.isPrivate) return@forEach
            val k = schluessel(p.given).takeIf { it.length > 1 } ?: return@forEach
            when (p.sex) {
                "M" -> m.getOrPut(k) { IntArray(2) }[0]++
                "F" -> m.getOrPut(k) { IntArray(2) }[1]++
            }
        }
        return m
    }

    /** "M", "F" oder null, aus den Zahlen [z] des Baums, sonst aus dem Woerterbuch und der Liste. */
    fun aus(z: Map<String, IntArray>?, vornamen: String, sprache: String = java.util.Locale.getDefault().language): String? {
        val k = schluessel(vornamen)
        if (k.length < 2) return null
        z?.get(k)?.let { (maenner, frauen) ->
            if (maenner > 2 * frauen) return "M"
            if (frauen > 2 * maenner) return "F"
            return null
        }
        return Vornamen.geschlecht(k, sprache) ?: geschlechtNachListe(k.replaceFirstChar { it.uppercase() })
    }

    fun fuer(tree: String?, vornamen: String): String? = aus(tree?.let { zaehler[it] }, vornamen)

    /** Einmal je Programmlauf und Stammbaum die Zahlen holen (aus dem gespeicherten Baum, sonst einmal geladen). */
    suspend fun vorbereiten(client: WtClient, tree: String) {
        synchronized(laeuft) { if (tree in zaehler || !laeuft.add(tree)) return }
        try {
            BaumSpeicher.fuerStatistik(client, tree)?.let { zaehler[tree] = zaehlen(it) }
        } finally {
            synchronized(laeuft) { laeuft.remove(tree) }
        }
    }
}
