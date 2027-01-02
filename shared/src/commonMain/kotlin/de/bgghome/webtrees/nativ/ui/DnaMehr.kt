package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bgghome.webtrees.nativ.api.DnaAlt
import de.bgghome.webtrees.nativ.api.DnaCluster
import de.bgghome.webtrees.nativ.api.DnaEinordnung
import de.bgghome.webtrees.nativ.api.DnaEinschaetzung
import de.bgghome.webtrees.nativ.api.DnaKarte
import de.bgghome.webtrees.nativ.api.DnaStrAbstand
import de.bgghome.webtrees.nativ.api.DnaWikiTree
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.api.kennungen
import de.bgghome.webtrees.nativ.desk.zielHoehe
import de.bgghome.webtrees.nativ.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

/*
 * Weitere Teile der DNA-Ansicht aus dem Modul dna4webtrees: Einschaetzung des Grads an Treffern, gemeinsame Treffer,
 * Treffer ausserhalb des Baums einordnen, Y-STR-Vergleich, WikiTree (nur auf Tipp), und am PC die Bereiche Gruppen,
 * Chromosomen-Karte und alte DNA. Alles kommt aus dem Modul; hier wird nur gezeigt.
 */

/** "43,5 %" in der Schreibweise der Sprache. */
internal fun prozentText(anteil: Double): String = java.text.NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }.format(anteil)

/** Millionen Basenpaare mit einer Stelle ("73,7"). */
internal fun mb(wert: Long): String = String.format(Locale.getDefault(), "%.1f", wert / 1_000_000.0)

/** "1 : 12" - Zahlen ab 10 ohne Nachkommastelle. */
internal fun verhaeltnis(n: Double): String = if (n >= 10) String.format(Locale.getDefault(), "%.0f", n) else String.format(Locale.getDefault(), "%.1f", n)

/** Die Grade mit mindestens 5 % in Worten, wahrscheinlichster zuerst ("3. Grad 88 %, 4. Grad 12 %"). */
@Composable
internal fun einschaetzungText(e: DnaEinschaetzung): String? {
    val grade = e.degrees.filter { it.probability >= 0.05 }.sortedByDescending { it.probability }
    if (grade.isEmpty()) return null
    val teile = grade.map { g ->
        val name = when {
            g.degree == 1 && e.firstDegree == "parent-child" -> stringResource(Res.string.dna_degree_pc)
            g.degree == 1 && e.firstDegree == "full-siblings" -> stringResource(Res.string.dna_degree_sib)
            g.orMore -> stringResource(Res.string.dna_degree_more, g.degree)
            else -> stringResource(Res.string.dna_degree, g.degree)
        }
        name + " " + prozentText(g.probability)
    }
    return stringResource(Res.string.dna_estimate, teile.joinToString(", "))
}

/** Unter einem Treffer: wer auch mit ihm uebereinstimmt; Kennungen als Namen. */
@Composable
internal fun GemeinsameTreffer(liste: List<String>, name: (String) -> String) {
    if (liste.isEmpty()) return
    DnaKlein(stringResource(Res.string.dna_shared_matches, liste.joinToString(", ") { name(it) }))
}

/**
 * Treffer mit jemandem ausserhalb des Baums: auf Wunsch die wahrscheinlichsten Plaetze im Baum, aus allen Treffern,
 * die unter diesem Namen eingetragen sind. Gerechnet wird erst auf den Klick.
 */
@Composable
internal fun EinordnenKnopf(client: WtClient, tree: String, xref: String, name: String, onPerson: (String) -> Unit) {
    var offen by remember { mutableStateOf(false) }
    if (!offen) {
        TextButton(onClick = { offen = true }) { Text(stringResource(Res.string.dna_place_button)) }
        return
    }
    val ergebnis by produceState<Result<Pair<DnaEinordnung, Map<String, Person>>>?>(null, tree, xref, name) {
        value = withContext(Dispatchers.IO) { runCatching { client.dnaEinordnung(tree, xref, name).let { it to dnaPersonenLaden(client, tree, it.kennungen()) } } }
    }
    val e = ergebnis
    when {
        e == null -> CircularProgressIndicator(Modifier.padding(8.dp))
        e.isFailure -> Text(meldung(e.exceptionOrNull()), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        else -> {
            val (d, personen) = e.getOrThrow()
            fun n(x: String?) = x?.let { personen[it]?.takeIf { p -> !p.isPrivate }?.name?.ifEmpty { null } ?: it } ?: "…"
            Column(Modifier.padding(start = 8.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (d.groups.isEmpty()) { DnaKlein(stringResource(Res.string.dna_place_none)); return@Column }
                Text(stringResource(Res.string.dna_place_title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                d.groups.take(5).forEach { g ->
                    Text(stringResource(Res.string.dna_place_ratio, verhaeltnis(g.ratio)), style = MaterialTheme.typography.labelMedium)
                    g.places.take(6).forEach { p ->
                        val text = if (p.withPartner && p.partner != null) pluralStringResource(Res.plurals.dna_place_entry_pair, p.down, p.down, n(p.anchor), n(p.partner))
                        else pluralStringResource(Res.plurals.dna_place_entry, p.down, p.down, n(p.anchor))
                        // zielHoehe wirkt nur in der vollstaendigen Ansicht am Tablet
                        Text(text, Modifier.padding(start = 12.dp).let { m -> p.anchor?.let { a -> m.zielHoehe().clickableOhneZeichen { onPerson(a) }.wrapContentHeight(Alignment.CenterVertically) } ?: m },
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (g.places.size > 6) DnaKlein("… +" + (g.places.size - 6), Modifier.padding(start = 12.dp))
                    g.relationships.forEach { r -> DnaKlein(stringResource(Res.string.dna_place_rel, n(r.tested), r.text), Modifier.padding(start = 12.dp)) }
                }
                DnaKlein(stringResource(Res.string.dna_place_hint))
            }
        }
    }
}

/** Klick ohne Wellen-Effekt fuer Textzeilen. */
internal fun Modifier.clickableOhneZeichen(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

/** Y-STR-Vergleich: andere Maenner mit Ergebnis, naechste zuerst, mit Hinweis bei Abstand ueber der Grenze auf derselben Linie. */
internal fun LazyListScope.strVergleich(liste: List<DnaStrAbstand>, person: (String) -> Person, onPerson: (String) -> Unit) {
    if (liste.isEmpty()) return
    item("strt") { DnaTitel(stringResource(Res.string.dna_ystr_title)) }
    items(liste, key = { "str" + it.xref }) { a ->
        Column {
            PersonRow(person(a.xref), onClick = { onPerson(a.xref) })
            val zeile = if (a.distance != null && a.level > 0) stringResource(Res.string.dna_ystr_entry, a.distance, a.level)
            else stringResource(Res.string.dna_ystr_all, a.distanceAll?.toString() ?: "–", a.markers)
            DnaKlein(zeile + if (a.sameLine) " · " + stringResource(Res.string.dna_ystr_same) else "", Modifier.padding(start = 76.dp, end = 16.dp))
            if (a.sameLine && a.distance != null && a.limit != null && a.distance > a.limit) {
                DnaWarnzeile(stringResource(Res.string.dna_ystr_warn, a.limit), Modifier.padding(start = 76.dp, end = 16.dp))
            }
        }
    }
}

/** WikiTree: erst auf Tipp abfragen (Regel von WikiTree), nichts speichern - das Ergebnis lebt nur, solange die Ansicht offen ist. */
@Composable
internal fun WikiTreeAbschnitt(client: WtClient, tree: String, xref: String, onLink: (String) -> Unit) {
    var gefragt by remember(xref) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!gefragt) {
            OutlinedButton(onClick = { gefragt = true }) { Text(stringResource(Res.string.dna_wikitree_button)) }
            DnaKlein(stringResource(Res.string.dna_wikitree_hint))
            return@Column
        }
        val ergebnis by produceState<Result<DnaWikiTree>?>(null, tree, xref) {
            value = withContext(Dispatchers.IO) { runCatching { client.dnaWikiTree(tree, xref) } }
        }
        val e = ergebnis
        when {
            e == null -> CircularProgressIndicator(Modifier.padding(8.dp))
            e.isFailure -> Text(meldung(e.exceptionOrNull()), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> {
                val w = e.getOrThrow()
                when (w.wikiTreeError) {
                    "not-found" -> DnaKlein(stringResource(Res.string.dna_wikitree_notfound))
                    "unreachable" -> DnaKlein(stringResource(Res.string.dna_wikitree_unreachable))
                    "unreadable" -> DnaKlein(stringResource(Res.string.dna_wikitree_unreadable))
                    else -> {
                        Text(stringResource(Res.string.dna_wikitree_counts, w.counts["au"] ?: 0, w.counts["y"] ?: 0, w.counts["mt"] ?: 0, w.counts["other"] ?: 0),
                            style = MaterialTheme.typography.bodyMedium)
                        if (w.yHaplogroups.isNotEmpty()) DnaKlein(stringResource(Res.string.dna_wikitree_y, w.yHaplogroups.joinToString(", ")))
                        if (w.mtHaplogroups.isNotEmpty()) DnaKlein(stringResource(Res.string.dna_wikitree_mt, w.mtHaplogroups.joinToString(", ")))
                        w.yContradiction?.let { DnaWarnzeile(stringResource(Res.string.dna_contradiction, it.names.joinToString(", ")), Modifier) }
                        w.mtContradiction?.let { DnaWarnzeile(stringResource(Res.string.dna_contradiction, it.names.joinToString(", ")), Modifier) }
                    }
                }
                w.url?.let { u -> TextButton(onClick = { onLink(u) }) { Text(stringResource(Res.string.dna_wikitree_open) + " ↗") } }
            }
        }
    }
}

// ── Bereiche nur am PC ──

/** Gruppen gemeinsamer Treffer (Leeds) und Triangulation. */
internal fun LazyListScope.gruppen(d: DnaCluster, person: (String) -> Person, name: (String) -> String, onPerson: (String) -> Unit) {
    item("gh") {
        DnaAbsatz(stringResource(Res.string.dna_groups_hint, cmText(d.minimumCm), cmText(d.maximumCm)))
    }
    // Nur Gruppen mit mehr als einem Mitglied sind Gruppen; sonst sind keine gemeinsamen Treffer eingetragen
    val echte = d.groups.indices.filter { i -> d.matches.count { i in it.groups } > 1 }
    if (echte.isEmpty()) item("gk") { DnaAbsatz(stringResource(Res.string.dna_groups_none)) }
    echte.forEach { i ->
        item("g$i") { DnaTitel(stringResource(Res.string.dna_group_title, i + 1)) }
        items(d.matches.filter { i in it.groups }, key = { "g$i" + (it.other ?: it.name) }) { m -> clusterZeile(m.other, m.name, m.private, m.cm, person, onPerson) }
    }
    if (d.unknownSharedNames.isNotEmpty()) item("gu") { DnaKlein(stringResource(Res.string.dna_groups_unknown, d.unknownSharedNames.joinToString(", ")), Modifier.padding(16.dp)) }
    d.triangulation?.let { t ->
        item("tt") { DnaTitel(stringResource(Res.string.dna_tri_title)) }
        if (t.groups.isEmpty()) item("tk") { DnaAbsatz(stringResource(Res.string.dna_tri_none)) }
        items(t.groups, key = { "t" + it.members.joinToString() }) { g ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(g.members.joinToString(" · ") { name(it) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                g.regions.forEach { r -> DnaKlein(stringResource(Res.string.dna_tri_region, r.chromosome, mb(r.start), mb(r.end), cmText(r.cm))) }
            }
        }
        if (t.unchecked > 0) item("tu") { DnaKlein(pluralStringResource(Res.plurals.dna_tri_unchecked, t.unchecked, t.unchecked), Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun clusterZeile(other: String?, name: String?, privat: Boolean, cm: Double, person: (String) -> Person, onPerson: (String) -> Unit) {
    val p = when {
        other != null -> person(other)
        privat -> Person("", isPrivate = true)
        else -> Person("", name = name.orEmpty())
    }
    PersonRow(p, onClick = other?.let { { onPerson(it) } }, trailing = { Text(stringResource(Res.string.dna_match_cm, cmText(cm)), style = MaterialTheme.typography.labelMedium) })
}

/** Chromosomen-Karte: das SVG des Moduls nachgezeichnet, dazu Abdeckung, Legende und Ueberlappungen. */
internal fun LazyListScope.karte(d: DnaKarte, name: (String) -> String) {
    item("kv") {
        Column(Modifier.padding(16.dp)) {
            d.coverage?.let { c ->
                DnaKlein(stringResource(Res.string.dna_map_coverage, c.paternal?.let { prozentText(it / 100) } ?: "–", c.maternal?.let { prozentText(it / 100) } ?: "–"))
            }
            SvgKarte(d.svg, Modifier.fillMaxWidth().widthIn(max = 1100.dp))
        }
    }
    items(d.legend, key = { "kl" + it.colour }) { l ->
        Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
            Text("■ " + stringResource(Res.string.dna_map_legend, l.commonAncestors.joinToString(", ") { name(it) }, l.matches.joinToString(", ") { name(it) }),
                color = farbe(l.colour) ?: MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (d.overlaps.isNotEmpty()) {
        item("ko") { DnaTitel(stringResource(Res.string.dna_map_overlaps)) }
        items(d.overlaps.take(60), key = { "ko" + it.chromosome + it.start + it.first + it.second }) { o ->
            DnaKlein(stringResource(Res.string.dna_map_overlap, o.chromosome, mb(o.start), mb(o.end), o.first, o.second), Modifier.padding(horizontal = 16.dp))
        }
        if (d.overlapsLeftOut > 0 || d.overlaps.size > 60) item("kr") { DnaKlein("… +" + (d.overlapsLeftOut + maxOf(0, d.overlaps.size - 60)), Modifier.padding(horizontal = 16.dp)) }
    }
    if (d.matchesWithoutSegments > 0) item("kw") { DnaKlein(pluralStringResource(Res.plurals.dna_map_without, d.matchesWithoutSegments, d.matchesWithoutSegments), Modifier.padding(16.dp)) }
}

private fun farbe(hex: String): Color? = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }

private class SvgRechteck(val x: Float, val y: Float, val b: Float, val h: Float, val rx: Float, val farbe: Color?, val deckkraft: Float, val klasse: String?)
private class SvgText(val x: Float, val y: Float, val text: String, val ende: Boolean)

/**
 * Zeichnet das SVG des Moduls nach. Es besteht nur aus Rechtecken (fill oder Klasse) und Beschriftungen; die Klassen
 * stehen im style-Block des SVG. "currentColor" wird die Schriftfarbe der App.
 */
@Composable
private fun SvgKarte(svg: String, modifier: Modifier) {
    val vb = Regex("""viewBox="0 0 ([\d.]+) ([\d.]+)"""").find(svg)?.groupValues ?: return
    val breite = vb[1].toFloat(); val hoehe = vb[2].toFloat()
    val klassen = remember(svg) {
        Regex("""\.([\w-]+)\{([^}]*)\}""").findAll(svg).associate { m ->
            val props = m.groupValues[2].split(';').mapNotNull { it.split(':').takeIf { p -> p.size == 2 }?.let { p -> p[0].trim() to p[1].trim() } }.toMap()
            m.groupValues[1] to props
        }
    }
    val rechtecke = remember(svg) {
        Regex("""<rect ([^>]*?)/?>""").findAll(svg).map { m ->
            val a = attribute(m.groupValues[1])
            SvgRechteck(a["x"]?.toFloat() ?: 0f, a["y"]?.toFloat() ?: 0f, a["width"]?.toFloat() ?: 0f, a["height"]?.toFloat() ?: 0f, a["rx"]?.toFloat() ?: 0f,
                a["fill"]?.let(::farbe), a["fill-opacity"]?.toFloat() ?: 1f, a["class"])
        }.toList()
    }
    val texte = remember(svg) {
        Regex("""<text ([^>]*)>([^<]*)</text>""").findAll(svg).map { m ->
            val a = attribute(m.groupValues[1])
            SvgText(a["x"]?.toFloat() ?: 0f, a["y"]?.toFloat() ?: 0f, m.groupValues[2], a["text-anchor"] == "end")
        }.toList()
    }
    val schrift = MaterialTheme.colorScheme.onSurface
    val messer = rememberTextMeasurer()
    Canvas(modifier.aspectRatio(breite / hoehe)) {
        val f = size.width / breite
        rechtecke.forEach { r ->
            val k = r.klasse?.let { klassen[it] }
            val grund = r.farbe ?: k?.get("fill")?.let { if (it == "currentColor") schrift else farbe(it) } ?: return@forEach
            val alpha = (k?.get("fill-opacity")?.toFloatOrNull() ?: 1f) * r.deckkraft
            drawRoundRect(grund.copy(alpha = alpha), Offset(r.x * f, r.y * f), Size(r.b * f, r.h * f), CornerRadius(r.rx * f, r.rx * f))
        }
        texte.forEach { t ->
            val stil = TextStyle(color = schrift, fontSize = (12 * f).coerceAtLeast(6f).toSp())
            val m = messer.measure(t.text, stil)
            val x = if (t.ende) t.x * f - m.size.width else t.x * f
            drawText(m, topLeft = Offset(x, t.y * f - m.size.height * 0.8f))
        }
    }
}

private fun attribute(text: String): Map<String, String> = Regex("""([\w-]+)="([^"]*)"""").findAll(text).associate { it.groupValues[1] to it.groupValues[2] }

/** Alte DNA: je Linie die naechsten Proben aus der AADR, aelteste zuerst, mit Quelle. */
internal fun LazyListScope.altDna(d: DnaAlt, name: (String) -> String, onLink: (String) -> Unit) {
    listOf("y" to Res.string.dna_line_y, "mt" to Res.string.dna_line_mt).forEach { (linie, titel) ->
        item("at$linie") { DnaTitel(stringResource(titel)) }
        val l = d.lines[linie]
        if (l == null) {
            item("as$linie") {
                DnaAbsatz(stringResource(when (d.status[linie]) {
                    "none" -> Res.string.dna_ancient_none
                    "far" -> Res.string.dna_ancient_far
                    else -> Res.string.dna_ancient_unplaced
                }))
            }
            return@forEach
        }
        item("ak$linie") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(stringResource(Res.string.dna_ancient_line, l.haplogroup + if (l.calculated) " " + stringResource(Res.string.dna_ancient_calc) else "", name(l.from),
                    l.shared, l.tmrca?.let { String.format(Locale.getDefault(), "%,d", it) } ?: "–", l.count), style = MaterialTheme.typography.bodyMedium)
                l.contradiction?.let { DnaWarnzeile(stringResource(Res.string.dna_contradiction, it.names.joinToString(", ")), Modifier) }
            }
        }
        items(l.samples, key = { "ap$linie" + it.id }) { p ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 3.dp)) {
                Text(p.id + " · " + p.haplogroup, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                DnaKlein(listOf(p.date, p.locality, p.country).filter { it.isNotBlank() }.joinToString(" · "))
                p.doi?.takeIf { it.isNotBlank() }?.let { doi -> TextButton(onClick = { onLink(doi) }) { Text(p.publication.ifBlank { "DOI" } + " ↗", style = MaterialTheme.typography.labelMedium) } }
            }
        }
    }
    // Die Daten stehen unter CC0; die Quelle nennt das Modul ausdruecklich
    item("aq") { DnaKlein(stringResource(Res.string.dna_ancient_source, d.version), Modifier.padding(16.dp)) }
}
