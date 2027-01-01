package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.SourceRef
import de.bgghome.webtrees.nativ.data.notizAnzeige
import de.bgghome.webtrees.nativ.data.notizenOhnePaten
import de.bgghome.webtrees.nativ.res.*
import org.jetbrains.compose.resources.StringResource

/*
 * Notizen und Quellen einer Person, zusammengetragen aus ihren Ereignissen und Familien.
 */

/** Notizen einer Person: eigene NOTE-Eintraege und die Notizen an Ereignissen, jeweils mit dem Ereignis davor. */
fun notizenVon(d: IndividualDetail): List<Pair<String, String>> =
    d.facts.filter { it.tag == "NOTE" && it.value.isNotBlank() }.map { "" to it.notizAnzeige } +
        (d.facts + d.spouseFamilies.flatMap { it.facts }).filter { it.tag != "NOTE" }.flatMap { f -> f.notizenOhnePaten().filter(String::isNotBlank).map { f.label to it } }

/** Eine Quelle der Person: Titel, die Ereignisse, die sie belegt, und der Text der Fundstellen ("Geburt – Text: ..."). */
data class QuelleDerPerson(
    val titel: String, val wo: List<String>, val texte: List<String>,
    /** Kennung des Quellendatensatzes; null bei einer Quelle, die nur als Text am Ereignis steht. */
    val xref: String? = null,
    /** Medien der Fundstellen (Scan der Seite), jedes einmal. */
    val medien: List<de.bgghome.webtrees.nativ.api.MediaJson> = emptyList(),
)

/** Quellen einer Person: Titel und die Ereignisse, die sie belegen (mit Seitenangabe in Klammern), dazu der Quellentext. */
fun quellenVon(d: IndividualDetail): List<QuelleDerPerson> =
    (d.facts + d.spouseFamilies.flatMap { it.facts }).flatMap { f -> f.sources.map { q -> f to q } }
        .groupBy { (_, q) -> q.title.ifBlank { q.xref } }
        .map { (titel, belege) ->
            QuelleDerPerson(titel,
                belege.map { (f, q) -> f.label + q.page.replace('\n', ' ').trim().let { if (it.isEmpty()) "" else " ($it)" } }.distinct(),
                belege.mapNotNull { (f, q) -> q.textZeile?.let { "${f.label} – ${Texte.t(Res.string.fact_text)}: $it" } }.distinct(),
                belege.firstOrNull { (_, q) -> !q.istText && q.xref.isNotBlank() }?.second?.xref,
                belege.flatMap { (_, q) -> q.media }.distinctBy { it.xref })
        }

/** Text der Fundstelle (DATA/TEXT) in einer Zeile, null ohne. */
internal val SourceRef.textZeile: String? get() = text.replace(Regex("\\s*\\n\\s*"), " ").trim().takeIf(String::isNotEmpty)

/** Die Qualitaet eines Verweises (GEDCOM QUAY) als Text. */
fun qualitaet(q: Int?): StringResource? = de.bgghome.webtrees.nativ.ui.qualitaetText(q)
