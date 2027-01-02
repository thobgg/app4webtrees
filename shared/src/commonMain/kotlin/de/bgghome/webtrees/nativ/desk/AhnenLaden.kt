package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.WtClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Vorfahren bis [generationen] tief. Wer in der obersten gelieferten Reihe steht und Eltern hat, bekommt eine
 * eigene Anfrage - aber nur, wenn [weiter] fuer seine Nummer zustimmt (bei Linien nur die Linie selbst).
 * [geschwister]: die Geschwister gleich mitliefern lassen (ab Stufe 15; aeltere Module lassen sie weg, dann null).
 */
suspend fun ahnenLaden(client: WtClient, tree: String, xref: String, generationen: Int, geschwister: Boolean = false, weiter: (Long) -> Boolean = { true }): Map<Long, AhnenEintrag> {
    val alle = HashMap<Long, AhnenEintrag>()
    suspend fun holen(wurzel: Long, x: String, gen0: Int): List<Long> {
        val tiefe = minOf(12, generationen - gen0)
        if (tiefe < 1) return emptyList()
        val r = client.pedigree(tree, x, tiefe, geschwister)
        val g = r.generations.coerceAtLeast(1)
        val neu = ArrayList<Long>()
        r.ancestors.forEach { a ->
            val k = a.n.toLong(); val gk = reihe(k)
            val n = (wurzel shl gk) + (k - (1L shl gk))
            if (n !in alle) alle[n] = AhnenEintrag(a.person, a.hasParents, a.siblings)
            // Rand dieser Antwort: dort geht es mit einer neuen Anfrage weiter
            if (gk == g - 1 && a.hasParents && gen0 + gk + 1 < generationen && gk > 0) neu += n
        }
        return neu
    }
    var rand = holen(1L, xref, 0)
    while (rand.isNotEmpty()) {
        val naechste = rand.filter(weiter)
        rand = coroutineScope {
            naechste.chunked(8).flatMap { gruppe ->
                gruppe.map { n -> async { holen(n, alle.getValue(n).person.xref, reihe(n)) } }.awaitAll().flatten()
            }
        }
    }
    return alle
}

/**
 * Nachfahren bis [generationen] tief. api4webtrees liefert ab 1.8.0 bis 10 Generationen am Stueck, aeltere nur 4 -
 * dann holt die Tafel die fehlenden Ebenen je Blatt nach (die Antwort nennt die gelieferte Tiefe).
 */
suspend fun nachfahrenLaden(client: WtClient, tree: String, xref: String, generationen: Int): DescendantNode {
    val r = client.descendants(tree, xref, generationen)
    if (r.generations >= generationen || r.generations < 1) return r.tree
    suspend fun erweitern(k: DescendantNode, tiefe: Int): DescendantNode =
        if (tiefe == r.generations) {
            if (k.person.isPrivate || k.person.xref.isEmpty()) k else nachfahrenLaden(client, tree, k.person.xref, generationen - tiefe + 1)
        } else k.copy(families = k.families.map { f -> f.copy(children = f.children.map { erweitern(it, tiefe + 1) }) })
    return erweitern(r.tree, 1)
}

/** Nummern einer Linie von der Ausgangsperson (1) bis zu ihrem Ende. */
internal fun linie(art: TafelArt, ahnen: Map<Long, AhnenEintrag>): List<Long> = when (art) {
    TafelArt.Stammlinie -> generateSequence(1L) { it * 2 }.takeWhile { it in ahnen }.toList()
    TafelArt.Mutterstamm -> generateSequence(1L) { it * 2 + 1 }.takeWhile { it in ahnen }.toList()
    else -> {
        // Aeltester Vorfahr: frueheste bekannte Geburt; ohne Geburtsdaten der entfernteste
        val ziel = ahnen.entries.filter { (it.value.person.birth?.date?.jd ?: 0) > 0 }.minByOrNull { it.value.person.birth!!.date!!.jd }?.key
            ?: ahnen.keys.maxByOrNull(::reihe) ?: 1L
        generateSequence(ziel) { if (it > 1) it / 2 else null }.toList().reversed()
    }
}
