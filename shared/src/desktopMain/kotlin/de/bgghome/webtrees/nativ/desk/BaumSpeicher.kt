package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.Desktop
import de.bgghome.webtrees.nativ.api.API_EXPORT
import de.bgghome.webtrees.nativ.api.ExportCache
import de.bgghome.webtrees.nativ.api.TreeExport
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.api.exportTree
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.res.Res
import de.bgghome.webtrees.nativ.res.desk_list_needs_export
import java.io.File

/*
 * Der ganze Baum fuer Buecher und Listen (26.09.2026): aus dem Zwischenspeicher, solange lastChange in Info gleich
 * geblieben ist, sonst ueber die Route Export (ab Stufe 17) - aber nur, wenn das Werk einen guten Teil des Baums
 * braucht. Fuer wenige Personen und bei aelteren Servern bleibt es bei Einzelabfragen (Ergebnis null).
 */
object BaumSpeicher {
    /** Export lohnt sich ab etwa jeder 15. Person des Baums: 250 je Seite gegen 8 Einzelabfragen gleichzeitig. */
    private const val ANTEIL = 15

    private val cache: ExportCache? by lazy {
        runCatching { ExportCache(File(Desktop.plattform.cacheOrdner, "baeume")) }.getOrNull()
    }

    /**
     * [personen]: wie viele Personen das Werk hoechstens braucht (Schaetzung). Fragt Info neu, damit Aenderungen seit
     * dem Start - auch aus diesem Programm - erkannt werden. Fehler beim Export: null, der Aufrufer laedt einzeln.
     */
    suspend fun holen(client: WtClient, tree: String, personen: Int, fortschritt: (Int, Int) -> Unit = { _, _ -> }): TreeExport? {
        val info = runCatching { client.info() }.getOrNull() ?: return null
        val t = info.trees.firstOrNull { it.name == tree } ?: return null
        val stand = t.lastChange
        if (!info.hat(API_EXPORT) || stand == null) return null
        val c = cache
        val key = c?.schluessel(client.baseUrl, tree, info.user.userName, t.role)
        if (c != null && key != null) c.laden(key, stand)?.let { return it }
        if (personen.toLong() * ANTEIL < t.individuals) return null
        val baum = runCatching { client.exportTree(tree, fortschritt) }.onFailure { letzterFehler = it }.getOrNull() ?: return null
        if (c != null && key != null) c.sichern(key, baum)
        return baum
    }

    /**
     * Der ganze Baum fuer Statistiken: ein schon gespeicherter Stand, auch ein aelterer; sonst wird er einmal geladen
     * (und gespeichert, wie fuer Listen und Prüfung). null, wenn der Server ihn nicht liefert.
     */
    suspend fun fuerStatistik(client: WtClient, tree: String): TreeExport? {
        val info = runCatching { client.info() }.getOrNull() ?: return null
        val t = info.trees.firstOrNull { it.name == tree } ?: return null
        val c = cache
        val key = c?.schluessel(client.baseUrl, tree, info.user.userName, t.role)
        if (c != null && key != null) c.letzter(key)?.let { return it }
        return holen(client, tree, Int.MAX_VALUE / 64)
    }

    /** Warum der letzte Export scheiterte - damit Fenster, die den ganzen Baum brauchen, den wahren Grund nennen. */
    @Volatile private var letzterFehler: Throwable? = null

    /**
     * Der ganze Baum fuer Fenster, die ohne ihn nicht arbeiten (Prüfung, Personenliste, Suche, Zusammenführen). Scheitert
     * das Laden, kommt der eigentliche Fehler (Verbindung, Server, Zeit) - der Hinweis auf eine zu alte Fassung von
     * api4webtrees nur, wenn der Server die Route wirklich nicht hat (Issue 78: stand auch im Stammbaum auf diesem PC).
     */
    suspend fun ganz(client: WtClient, tree: String, fortschritt: (Int, Int) -> Unit = { _, _ -> }): TreeExport {
        val info = client.info()
        val t = info.trees.firstOrNull { it.name == tree } ?: error(Texte.t(Res.string.desk_list_needs_export))
        if (!info.hat(API_EXPORT) || t.lastChange == null) error(Texte.t(Res.string.desk_list_needs_export))
        letzterFehler = null
        return holen(client, tree, Int.MAX_VALUE / 64, fortschritt) ?: throw (letzterFehler ?: IllegalStateException(Texte.t(Res.string.desk_list_needs_export)))
    }
}

/** Vorfahren mit Kekule-Nummern aus dem ganzen Baum - dieselbe Form wie ahnenLaden, ohne weitere Anfragen. */
fun ahnenAusBaum(baum: TreeExport, xref: String, generationen: Int): Map<Long, AhnenEintrag> {
    val alle = HashMap<Long, AhnenEintrag>()
    fun hatEltern(x: String) = baum.parents(x).let { (v, m) -> v != null || m != null }
    var reihe = listOfNotNull(baum.person(xref)?.let { 1L to it })
    var g = 0
    while (reihe.isNotEmpty() && g < generationen) {
        reihe.forEach { (n, p) -> alle[n] = AhnenEintrag(p, hatEltern(p.xref)) }
        reihe = if (g + 1 >= generationen) emptyList() else reihe.flatMap { (n, p) ->
            val (v, m) = baum.parents(p.xref)
            listOfNotNull(v?.let { 2 * n to it }, m?.let { 2 * n + 1 to it })
        }
        g++
    }
    return alle
}
