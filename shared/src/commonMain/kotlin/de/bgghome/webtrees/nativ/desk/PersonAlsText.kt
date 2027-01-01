package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.angaben
import de.bgghome.webtrees.nativ.api.halfSiblings
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.data.Markdown
import de.bgghome.webtrees.nativ.data.MdBlock
import de.bgghome.webtrees.nativ.data.NotizFormat
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import de.bgghome.webtrees.nativ.data.notizenOhnePaten
import de.bgghome.webtrees.nativ.data.ohneDoppelteAsso
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/*
 * Alle Daten einer Person als Textzeilen - fuer das gedruckte Personenblatt und fuer die Zwischenablage.
 */

/** Ein Textabschnitt einer Liste: Einrueckung, fett oder normal, Text. */
data class Zeile(
    val text: String, val einzug: Int = 0, val fett: Boolean = false, val gross: Boolean = false,
    /** Tabellenzeile: Spalten mit ihren Anteilen an der Breite (leer = Fliesstext). */
    val spalten: List<String> = emptyList(), val anteile: List<Float> = emptyList(),
)

private fun ereignis(f: FactJson?): String = f?.let {
    listOfNotNull(it.date?.text?.takeIf(String::isNotBlank), Ortsanzeige.text(it.place?.name).takeIf(String::isNotBlank), it.value.takeIf { v -> v.isNotBlank() })
        .joinToString(", ")
}.orEmpty()

private fun kurz(p: Person) = p.name.ifBlank { "?" } + jahre(p).let { if (it.isNotEmpty()) " ($it)" else "" }

/** Personenblatt: alle Daten einer Person auf einer (oder mehr) Seiten. */
fun personenblattZeilen(d: IndividualDetail): List<Zeile> = buildList {
    val p = d.person
    add(Zeile(p.name, gross = true))
    listOf(p.lifespan, d.relationship.replaceFirstChar { it.uppercase() }, p.xref).filter(String::isNotBlank).joinToString(" · ").takeIf(String::isNotBlank)?.let { add(Zeile(it)) }
    add(Zeile(""))
    add(Zeile(Texte.t(Res.string.desk_tab_data), fett = true))
    d.facts.filter { it.known && it.tag != "NOTE" }.ohneDoppelteAsso().forEach { f ->
        // Ein Ereignis, das nur eine Notiz hat (Biografie), steht nur unter Notizen - keine leere Zeile unter Daten
        if (ereignis(f).isBlank() && f.angaben.isEmpty() && patenZeilenText(f).isEmpty() && f.notizenOhnePaten().any(String::isNotBlank)) return@forEach
        add(Zeile("${f.label}: ${ereignis(f)}".trimEnd(':', ' '), 1))
        patenZeilenText(f).forEach { add(Zeile(it, 2)) }
        f.angaben.forEach { add(Zeile(it.text, 2 + it.level)) }
    }
    d.parentFamilies.firstOrNull()?.let { fam ->
        add(Zeile("")); add(Zeile(Texte.t(Res.string.desk_tab_parents), fett = true))
        fam.husband?.let { add(Zeile("${Texte.t(Res.string.rel_father)}: ${kurz(it)}", 1)) }
        fam.wife?.let { add(Zeile("${Texte.t(Res.string.rel_mother)}: ${kurz(it)}", 1)) }
        d.parentFamilies.flatMap { it.children }.filter { it.xref != p.xref }.distinctBy { it.xref }.forEach { add(Zeile("${Texte.t(Res.string.desk_siblings)}: ${kurz(it)}", 1)) }
        d.halfSiblings().forEach { add(Zeile("${Texte.t(if (it.paternal) Res.string.half_siblings_paternal else Res.string.half_siblings_maternal)}: ${kurz(it.person)}", 1)) }
    }
    if (d.spouseFamilies.isNotEmpty()) {
        add(Zeile("")); add(Zeile(Texte.t(Res.string.desk_tab_partners), fett = true))
        d.spouseFamilies.forEach { fam ->
            val heiraten = fam.facts.filter { it.tag == "MARR" }
            val heirat = if (heiraten.isEmpty()) fam.marriage?.let { m -> listOfNotNull(m.date?.text?.takeIf(String::isNotBlank), m.place?.name?.takeIf(String::isNotBlank)).joinToString(", ") }.orEmpty()
                else heiraten.joinToString("; ") { h -> listOfNotNull(h.date?.text?.takeIf(String::isNotBlank), h.place?.name?.takeIf(String::isNotBlank)).joinToString(", ") + if (heiraten.size > 1) heiratsartKlammer(h) else "" }
            val wer = fam.spouse?.let(::kurz) ?: Texte.t(when (p.sex) { "M" -> Res.string.desk_unknown_mother; "F" -> Res.string.desk_unknown_father; else -> Res.string.desk_unknown_partner })
            add(Zeile(listOfNotNull(wer, heirat.takeIf(String::isNotBlank)?.let { "⚭ $it" }).joinToString("  "), 1, fett = true))
            heiraten.forEach { h -> patenZeilenText(h).forEach { add(Zeile(it, 2)) } }
            fam.children.forEach { add(Zeile(kurz(it), 2)) }
        }
    }
    val notizen = notizenVon(d)
    if (notizen.isNotEmpty()) {
        add(Zeile("")); add(Zeile(Texte.t(Res.string.desk_tab_notes), fett = true))
        notizen.forEach { (wo, text) ->
            if (!NotizFormat.markdown) add(Zeile(if (wo.isBlank()) text else "$wo: $text", 1))
            else {
                // Markdown wie in webtrees: das Ereignis als Zwischenzeile, darunter die Notiz mit Absaetzen und Punkten
                if (wo.isNotBlank()) add(Zeile(wo, 1, fett = true))
                addAll(notizZeilen(text, if (wo.isBlank()) 1 else 2))
            }
        }
    }
    val quellen = quellenVon(d)
    if (quellen.isNotEmpty()) { add(Zeile("")); add(Zeile(Texte.t(Res.string.desk_tab_sources), fett = true)); quellen.forEach { q -> add(Zeile("${q.titel} – ${q.wo.joinToString(", ")}", 1)); q.texte.forEach { add(Zeile(it, 2)) } } }
}

/**
 * Eine Markdown-Notiz als Druckzeilen: Absaetze mit Leerzeile dazwischen, Ueberschriften und ganz fette Zeilen fett,
 * Punkte mit "•" bzw. Nummer eingerueckt, Links mit Adresse. Fett und kursiv mitten in der Zeile kennt das Blatt nicht -
 * dort entfallen nur die Zeichen.
 */
internal fun notizZeilen(text: String, einzug: Int): List<Zeile> = buildList {
    val bloecke = Markdown.bloecke(text)
    bloecke.forEachIndexed { i, b ->
        // Leerzeile zwischen Bloecken, nicht zwischen zwei Punkten einer Aufzaehlung
        if (i > 0 && !(b is MdBlock.Punkt && bloecke[i - 1] is MdBlock.Punkt)) add(Zeile("", einzug))
        when (b) {
            is MdBlock.Absatz -> b.zeilen.forEach { z -> add(Zeile(Markdown.text(z), einzug, fett = z.isNotEmpty() && z.all { it.fett || it.text.isBlank() })) }
            is MdBlock.Ueberschrift -> add(Zeile(Markdown.text(b.laeufe), einzug, fett = true))
            is MdBlock.Punkt -> add(Zeile(b.marke + " " + b.zeilen.joinToString("\n") { Markdown.text(it) }, einzug + 1 + b.tiefe))
            MdBlock.Trenner -> add(Zeile("―――", einzug))
        }
    }
}

/** Personentext in die Zwischenablage - fuer E-Mail oder Textverarbeitung. */
fun personentextKopieren(d: de.bgghome.webtrees.nativ.api.IndividualDetail) =
    inZwischenablage(personenblattZeilen(d).joinToString("\n") { "  ".repeat(it.einzug) + it.text })

/** Personentext einer beliebigen Person (Rechtsklick, Strg+C): die gewaehlte sofort, eine andere erst abrufen. */
fun personentextKopieren(viewModel: AppViewModel, xref: String) {
    val st = viewModel.uiState.value
    st.detail?.takeIf { it.person.xref == xref }?.let { personentextKopieren(it); return }
    val tree = st.tree?.name ?: return
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        runCatching { viewModel.client.individual(tree, xref) }.getOrNull()?.let { personentextKopieren(it) }
    }
}

// ── Baumwahl in der Symbolleiste ─────────────────────────────────────
