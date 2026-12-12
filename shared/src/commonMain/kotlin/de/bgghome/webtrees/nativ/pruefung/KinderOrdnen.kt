package de.bgghome.webtrees.nativ.pruefung

import de.bgghome.webtrees.nativ.api.TreeExport

/**
 * Die Kinder einer Familie in der Reihenfolge ihrer Geburt. Kinder ohne lesbares Geburtsdatum (auch private) behalten
 * ihren Platz, die uebrigen ruecken auf den Plaetzen der datierten nach dem Datum zurecht; bei gleichem Datum bleibt
 * die bisherige Folge. null: es gibt nichts zu aendern.
 */
fun kinderNachGeburt(b: TreeExport, familie: String): List<String>? {
    val kinder = b.families[familie]?.children ?: return null
    fun geburt(x: String) = b.person(x)?.birth?.date?.gedcom?.takeIf(String::isNotBlank)?.let { PruefDatum.aus(it) }?.takeIf { it.jahr != null }
    val datiert = kinder.mapIndexedNotNull { i, x -> geburt(x)?.let { Triple(i, x, it.min) } }
    val sortiert = datiert.sortedBy { it.third }.map { it.second }.iterator()
    val plaetze = datiert.map { it.first }.toSet()
    val neu = kinder.mapIndexed { i, x -> if (i in plaetze) sortiert.next() else x }
    return neu.takeIf { it != kinder }
}
