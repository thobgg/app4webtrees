package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.angaben
import de.bgghome.webtrees.nativ.data.notizAnzeige
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import de.bgghome.webtrees.nativ.api.MediaJson
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.StringResource
import androidx.compose.ui.text.style.TextOverflow
import de.bgghome.webtrees.nativ.api.SourceRef
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.data.notizenOhnePaten
import de.bgghome.webtrees.nativ.data.ohneDoppelteAsso

/** Eine Zeile der Zeitleiste: eigenes Ereignis, Familienereignis (Heirat) oder Geburt eines Kindes. */
private data class TimelineRow(
    val sortKey: Int,
    val year: Int?,
    val label: String,
    val fact: FactJson,
    val editable: Boolean,
    /** Gesetzt bei "Geburt des Sohnes ...": ein Tipp fuehrt zum Kind. */
    val child: Person? = null,
    /** Familien-XREF, wenn das Ereignis an der Familie haengt (Heirat ...); null = an der Person */
    val record: String? = null,
    /** Beim Tod und bei der eigenen Heirat: das Alter, unter der Jahreszahl */
    val age: String? = null,
    /** Bei "Pate bei ...": die Person, zu der ein Tipp fuehrt (null: nicht anklickbar, z. B. Familie ohne Partner-XREF). */
    val link: String? = null,
)

/**
 * Reiter "Ereignisse" im Profil: der Lebenslauf als Zeitleiste mit grosser Jahreszahl links.
 * Eingereiht werden auch Heirat & Co. aus den Partnerschaften und die Geburten der Kinder.
 *
 * @param onEdit / onDelete bekommen neben dem Ereignis die Familien-XREF, wenn es an einer Familie haengt
 */
/** Desktop: eine Quelle in der Quellenverwaltung oeffnen; null (Handy, alte Server): Verweise nur als Text. */
val LocalSourceOpener = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Ein Medium eines Ereignisses oeffnen: alle Medien des Ereignisses und das angetippte (null: nur ansehen als Vorschau). */
val LocalEreignisMedienOeffnen = staticCompositionLocalOf<((List<MediaJson>, MediaJson) -> Unit)?> { null }

/**
 * Medien direkt am Ereignis (2 OBJE, ab API-Stufe 67), etwa der Scan der Urkunde: kleine Vorschaubilder unter dem
 * Ereignis; was kein Bild ist, als Feld mit dem Format (PDF). Antippen oeffnet das Medium. Ein Medium mit Notiz
 * (1 NOTE am Medienobjekt) bekommt eine eigene Zeile mit Titel und Notiz neben dem Bild.
 */
@Composable
internal fun EreignisMedien(media: List<MediaJson>, modifier: Modifier = Modifier) {
    if (media.isEmpty()) return
    val oeffnen = LocalEreignisMedienOeffnen.current
    val (beschrieben, uebrige) = media.partition { m -> m.notes.any(String::isNotBlank) }
    Column(modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        beschrieben.forEach { m ->
            Row(if (oeffnen != null) Modifier.clickable { oeffnen(media, m) } else Modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MedienKachel(m)
                Column(Modifier.weight(1f)) {
                    if (m.title.isNotBlank()) {
                        Text(m.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    m.notes.filter(String::isNotBlank).forEach {
                        NotizText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (uebrige.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                uebrige.forEach { m -> MedienKachel(m, if (oeffnen != null) Modifier.clickable { oeffnen(media, m) } else Modifier) }
            }
        }
    }
}

@Composable
private fun MedienKachel(m: MediaJson, klick: Modifier = Modifier) {
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)).then(klick), contentAlignment = Alignment.Center) {
        if (m.isImage && m.thumb != null) {
            Thumbnail(m.thumb, m.title, rounded = false)
        } else {
            Text(
                (m.format ?: m.mime.substringAfter('/').substringBefore(';')).uppercase().take(5).ifEmpty { "?" },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Die Qualitaet eines Verweises (GEDCOM QUAY) als Text. */
internal fun qualitaetText(q: Int?): StringResource? = when (q) {
    0 -> Res.string.desk_quality_0
    1 -> Res.string.desk_quality_1
    2 -> Res.string.desk_quality_2
    3 -> Res.string.desk_quality_3
    else -> null
}

/**
 * Was am Quellenverweis ausser Titel und Seite steht: der Wortlaut der Fundstelle (DATA/TEXT), die Notizen, das Datum
 * des Eintrags (DATA/DATE) und die Qualitaet (QUAY).
 */
@Composable
internal fun FundstellenAngaben(q: SourceRef) {
    val stil = MaterialTheme.typography.bodySmall
    val farbe = MaterialTheme.colorScheme.onSurfaceVariant
    val ein = Modifier.padding(start = 12.dp)
    if (q.text.isNotBlank()) Text(stringResource(Res.string.desk_citation_text) + ": " + q.text.trim(), ein, style = stil, color = farbe)
    q.notes.filter(String::isNotBlank).forEach { NotizText(it, ein, style = stil, color = farbe) }
    val rest = listOfNotNull(
        q.date?.text?.takeIf(String::isNotBlank)?.let { stringResource(Res.string.desk_citation_date) + ": " + it },
        qualitaetText(q.quality)?.let { stringResource(Res.string.desk_citation_quality) + ": " + stringResource(it) },
    ).joinToString(" · ")
    if (rest.isNotEmpty()) Text(rest, ein, style = stil, color = farbe)
}

/** Am Desktop: Ort in der Ortsverwaltung oeffnen (voller Ortsname); am Handy null - der Ort bleibt Text. */
val LocalPlaceOpener = staticCompositionLocalOf<((String) -> Unit)?> { null }

@Composable
fun Timeline(
    detail: IndividualDetail,
    canEdit: Boolean,
    onEdit: (FactJson, String?) -> Unit,
    onDelete: (FactJson, String?) -> Unit,
    onPerson: (String) -> Unit,
) {
    val rows = buildTimeline(detail, canEdit)
    val mehrereNamen = detail.facts.count { it.tag == "NAME" } > 1

    if (LocalDeskTeile.current != null) {
        // PC: dichte, gestreifte Zeilen ohne Trennlinien
        val streifen = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
            itemsIndexed(rows) { index, row ->
                DeskTimelineItem(row, if (index % 2 == 1) streifen else Color.Transparent, onEdit, onDelete, onPerson, mehrereNamen)
            }
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        // Kein key: Fakten-IDs sind Inhalts-Hashes, zwei gleichlautende Ereignisse haetten denselben.
        items(rows) { row ->
            TimelineItem(row, onEdit, onDelete, onPerson, mehrereNamen)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun buildTimeline(detail: IndividualDetail, canEdit: Boolean): List<TimelineRow> = buildList {
    // Eigene Ereignisse in der Reihenfolge von webtrees; undatierte erben den Platz des Vorgaengers.
    var last = Int.MIN_VALUE + 1

    val birth = detail.facts.firstOrNull { it.tag == "BIRT" }?.date
    // Tod (ersatzweise Begraebnis): was die Kinder danach erleben, gehoert nicht mehr in dieses Leben
    val todJd = (detail.facts.firstOrNull { it.tag == "DEAT" && (it.date?.jd ?: 0) > 0 } ?: detail.facts.firstOrNull { it.tag == "BURI" && (it.date?.jd ?: 0) > 0 })?.date?.jd ?: 0

    // Name und Geschlecht stehen vorn; unbekannte Hersteller-Tags (_INET ...) sagen dem Leser nichts.
    // 1 ASSO an der Person steht ab API-Stufe 19 schon bei der Taufe - den eigenen Fakt dann nicht doppelt zeigen.
    detail.facts.filter { it.known }.ohneDoppelteAsso().forEach { fact ->
        val key = when (fact.tag) { "NAME" -> Int.MIN_VALUE; "SEX" -> Int.MIN_VALUE + 1; else -> fact.date?.jd?.takeIf { it > 0 } ?: last }
        if (fact.tag != "NAME" && fact.tag != "SEX") last = key

        val label = faktLabelMitArt(fact)
        val age = if (fact.tag == "DEAT") ageAt(birth, fact.date) else null
        // Der Sperrvermerk (RESN) haengt an Rechten - vorerst nur in webtrees aendern.
        add(TimelineRow(key, fact.date?.year?.takeIf { it != 0 }, label, fact, editable = canEdit && fact.tag != "RESN", age = age))
    }

    detail.spouseFamilies.forEach { family ->
        // Heirat, Scheidung ... stehen in webtrees bei der Familie; geschrieben wird dann an die Familie, nicht an die Person.
        family.facts.forEach { fact ->
            val mitArt = faktLabelMitArt(fact)
            val label = family.spouse?.name?.let { stringResource(Res.string.fact_with_spouse, mitArt, it) } ?: mitArt
            add(
                TimelineRow(
                    fact.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, fact.date?.year?.takeIf { it != 0 }, label, fact,
                    editable = canEdit && fact.known, record = family.xref,
                    // Wie beim Tod: das Alter bei der eigenen Heirat
                    age = if (fact.tag == "MARR") ageAt(birth, fact.date) else null,
                )
            )
        }
        // Geburten der Kinder gehoeren in die Lebenslinie - als Kunst-Ereignis, das sich nicht bearbeiten laesst.
        family.children.forEach { child ->
            val date = child.birth?.date ?: return@forEach
            val label = stringResource(
                when (child.sex) {
                    "M" -> Res.string.timeline_birth_son
                    "F" -> Res.string.timeline_birth_daughter
                    else -> Res.string.timeline_birth_child
                },
                child.name,
            )
            val fact = FactJson(id = "child-" + child.xref, date = date, place = child.birth.place)
            add(TimelineRow(date.jd, date.year.takeIf { it != 0 }, label, fact, editable = false, child = child))
        }
        // Und ihre Heiraten (ab API-Stufe 10) - undatierte ans Ende, wie bei den Familienereignissen
        family.children.forEach { child ->
            child.marriages.forEach { marriage ->
                if (todJd > 0 && (marriage.date?.jd ?: 0) > todJd) return@forEach
                val who = stringResource(
                    when (child.sex) {
                        "M" -> Res.string.timeline_marriage_son
                        "F" -> Res.string.timeline_marriage_daughter
                        else -> Res.string.timeline_marriage_child
                    },
                    child.name,
                )
                val label = if (marriage.spouse.isNotEmpty()) stringResource(Res.string.fact_with_spouse, who, marriage.spouse) else who
                val fact = FactJson(id = "marriage-" + marriage.family, date = marriage.date, place = marriage.place)
                add(TimelineRow(marriage.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, marriage.date?.year?.takeIf { it != 0 }, label, fact, editable = false, child = child))
            }
        }
    }
    // Wo die Person selbst Pate oder Trauzeuge ist (ab API-Stufe 19): "Patin bei: Taufe von Heinrich Falkenrath"
    detail.associatedIn.forEach { a ->
        val wo = if (a.recordType == "FAM") a.label + " " + a.name else stringResource(Res.string.assoc_in_of, a.label, a.name)
        val label = stringResource(Res.string.assoc_in_role, a.label2.ifBlank { a.role }) + ": " + wo
        val fact = FactJson(id = "assoc-" + a.factId, tag = a.tag, date = a.date, place = a.place)
        val link = if (a.recordType == "FAM") a.husband ?: a.wife else a.record
        add(TimelineRow(a.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, a.date?.year?.takeIf { it != 0 }, label, fact, editable = false, link = link))
    }
}.sortedBy { it.sortKey }

/**
 * Das Alter beim Tod in ganzen Jahren, aus den Julianischen Tagen. Fehlt bei einem der Daten der Tag, ist es eine
 * Schaetzung ("etwa"); ohne beide Daten null.
 */
@Composable
private fun ageAt(birth: DateJson?, death: DateJson?): String? {
    if (birth == null || death == null || birth.jd <= 0 || death.jd <= 0 || death.jd < birth.jd) return null
    val years = ((death.jd - birth.jd) / 365.2425).toInt()
    val exact = isDayPrecise(birth) && isDayPrecise(death)
    return stringResource(if (exact) Res.string.timeline_age else Res.string.timeline_age_approx, years)
}

/** "14 MAR 1985" ist tagesgenau, "1985" oder "ABT 1985" nicht; ohne GEDCOM-Form (aeltere Module) gilt: nicht genau. */
private val DAY_PRECISE = Regex("^\\d{1,2} [A-Z]{3} \\d{1,4}$")

private fun isDayPrecise(date: DateJson): Boolean = DAY_PRECISE.matches(date.gedcom.trim())

@Composable
private fun TimelineItem(row: TimelineRow, onEdit: (FactJson, String?) -> Unit, onDelete: (FactJson, String?) -> Unit, onPerson: (String) -> Unit, mehrereNamen: Boolean = false) {
    val fact = row.fact
    val child = row.child

    Row(
        Modifier.fillMaxWidth()
            .then(if (child != null && !child.isPrivate) Modifier.clickable { onPerson(child.xref) } else if (row.link != null) Modifier.clickable { onPerson(row.link) } else Modifier)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Grosse Jahreszahl links, beim Tod das Alter darunter
        Column(Modifier.width(64.dp)) {
            Text(
                row.year?.toString().orEmpty(),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.primary,
            )
            row.age?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Column(Modifier.weight(1f)) {
            Text(row.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            val wert = when (fact.tag) {
                "NAME" -> de.bgghome.webtrees.nativ.data.GedcomName.aus(fact.value).anzeige()
                "SEX" -> sexText(fact.value)
                "NOTE" -> fact.notizAnzeige
                else -> fact.value
            }
            if (wert.isNotEmpty()) {
                if (fact.tag == "NOTE") NotizText(wert, style = MaterialTheme.typography.bodyMedium) else Text(wert, style = MaterialTheme.typography.bodyMedium)
            }

            val ortOeffnen = LocalPlaceOpener.current
            val ort = fact.place?.name?.takeIf(String::isNotBlank)
            val datumText = fact.date?.let { datumMitKalender(it) }
            if (ortOeffnen != null && ort != null) {
                // Datum und Ort als EIN Text, der Ort darin anklickbar (oeffnet die Ortsverwaltung). Zwei Texte nebeneinander
                // liessen bei langem Datum ("Monday 12 October 1845") dem Ort nur einen schmalen Streifen (Issue 26).
                val linkFarbe = MaterialTheme.colorScheme.primary
                Text(
                    buildAnnotatedString {
                        datumText?.let { append("$it · ") }
                        withLink(LinkAnnotation.Clickable("ort", TextLinkStyles(SpanStyle(color = linkFarbe))) { ortOeffnen(ort) }) { append(Ortsanzeige.text(ort)) }
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val sub = listOfNotNull(datumText, Ortsanzeige.text(fact.place?.name).takeIf(String::isNotBlank)).joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            fact.notizenOhnePaten().forEach { NotizText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // Paten und Trauzeugen (ab API-Stufe 19): verlinkte anklickbar, freie als Text
            PatenZeilen(fact, onPerson)
            // Namensteile (ab API-Stufe 45): Praefix, Spitzname, Vorsatzwort, Zusatz, Rufname
            namensteilZeilen(fact).forEach { (l, w) -> Text("$l: $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // Uebrige Angaben (ab API-Stufe 37), vom Server fertig beschriftet
            fact.angaben.forEach { Text("   ".repeat(it.level) + it.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // Je Verweis eine Zeile; der Titel oeffnet die Quelle (LocalSourceOpener), eine Adresse in der Seitenangabe den
            // Browser - frueher war die ganze Zeile ein Klick auf die Quelle, auch die Adresse (Issue 29).
            val oeffnen = LocalSourceOpener.current
            val linkFarbe = MaterialTheme.colorScheme.primary
            val (vorText, nachText) = stringResource(Res.string.fact_sources, "\u0000").split('\u0000').let { it.first() to it.getOrElse(1) { "" } }
            fact.sources.forEach { q ->
                val titel = q.title.ifBlank { q.xref }
                val seite = q.page.replace('\n', ' ').trim()
                Text(
                    buildAnnotatedString {
                        append(vorText)
                        if (oeffnen != null && !q.istText) {
                            withLink(LinkAnnotation.Clickable("quelle", TextLinkStyles(SpanStyle(color = linkFarbe))) { oeffnen(q.xref) }) { append(titel) }
                        } else mitAdressen(titel, linkFarbe)
                        if (seite.isNotEmpty()) { append(", "); mitAdressen(seite, linkFarbe) }
                        append(nachText)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FundstellenAngaben(q)
                // Scan der Fundstelle (3 OBJE am Quellenverweis) gleich unter ihr
                EreignisMedien(q.media, Modifier.padding(bottom = 4.dp))
            }
            EreignisMedien(fact.media)
        }
        if (row.editable) {
            IconButton(onClick = { onEdit(fact, row.record) }) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.action_edit), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Das Geschlecht und den einzigen Namen kann man aendern, aber nicht loeschen - ohne Namen gibt es die Person in
            // webtrees nicht. Von mehreren Namen (Geburtsname, Ehename ...) laesst sich jeder loeschen, solange einer bleibt.
            if (fact.tag != "SEX" && (fact.tag != "NAME" || mehrereNamen)) {
                IconButton(onClick = { onDelete(fact, row.record) }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(Res.string.action_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** PC-Fassung von [TimelineItem]: derselbe Inhalt, dicht gesetzt - Jahr schmal links, Titel, Wert, Datum und Ort in einem Text. */
@Composable
private fun DeskTimelineItem(
    row: TimelineRow, grund: Color,
    onEdit: (FactJson, String?) -> Unit, onDelete: (FactJson, String?) -> Unit, onPerson: (String) -> Unit,
    mehrereNamen: Boolean = false,
) {
    val fact = row.fact
    val child = row.child
    val klein = MaterialTheme.typography.bodySmall
    val gedaempft = MaterialTheme.colorScheme.onSurfaceVariant
    val linkFarbe = MaterialTheme.colorScheme.primary

    Row(
        Modifier.fillMaxWidth()
            .background(grund)
            .then(if (child != null && !child.isPrivate) Modifier.clickable { onPerson(child.xref) } else if (row.link != null) Modifier.clickable { onPerson(row.link) } else Modifier)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Jahr in schmaler Spalte, beim Tod das Alter darunter
        Column(Modifier.width(44.dp)) {
            Text(
                row.year?.toString().orEmpty(),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = linkFarbe, maxLines = 1,
            )
            row.age?.let { Text(it, style = klein, color = gedaempft) }
        }
        Column(Modifier.weight(1f)) {
            val wert = when (fact.tag) {
                "NAME" -> de.bgghome.webtrees.nativ.data.GedcomName.aus(fact.value).anzeige()
                "SEX" -> sexText(fact.value)
                // In der knappen Zeile eine Notiz ohne Markdown-Zeichen
                "NOTE" -> if (de.bgghome.webtrees.nativ.data.NotizFormat.markdown) de.bgghome.webtrees.nativ.data.Markdown.klartext(fact.value) else fact.value
                else -> fact.value
            }
            val ortOeffnen = LocalPlaceOpener.current
            val ort = fact.place?.name?.takeIf(String::isNotBlank)
            val datumText = fact.date?.let { datumMitKalender(it) }
            val ortText = Ortsanzeige.text(fact.place?.name).takeIf(String::isNotBlank)
            // Titel, Wert, Datum und Ort als EIN Text, der bei Bedarf umbricht; der Ort oeffnet die Ortsverwaltung.
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(row.label) }
                    if (wert.isNotEmpty()) { append("  "); append(wert) }
                    if (datumText != null || ortText != null) {
                        append("   ")
                        withStyle(SpanStyle(color = gedaempft)) {
                            datumText?.let { append(it) }
                            if (ortText != null) {
                                if (datumText != null) append(" · ")
                                if (ortOeffnen != null && ort != null) {
                                    withLink(LinkAnnotation.Clickable("ort", TextLinkStyles(SpanStyle(color = linkFarbe))) { ortOeffnen(ort) }) { append(ortText) }
                                } else append(ortText)
                            }
                        }
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
            )

            fact.notizenOhnePaten().forEach { NotizText(it, style = klein, color = gedaempft) }
            // Paten und Trauzeugen: verlinkte anklickbar, freie als Text
            PatenZeilen(fact, onPerson)
            namensteilZeilen(fact).forEach { (l, w) -> Text("$l: $w", style = klein, color = gedaempft) }
            fact.angaben.forEach { Text("   ".repeat(it.level) + it.text, style = klein, color = gedaempft) }
            // Je Verweis eine Zeile; der Titel oeffnet die Quelle, eine Adresse in der Seitenangabe den Browser.
            val oeffnen = LocalSourceOpener.current
            val (vorText, nachText) = stringResource(Res.string.fact_sources, "\u0000").split('\u0000').let { it.first() to it.getOrElse(1) { "" } }
            fact.sources.forEach { q ->
                val titel = q.title.ifBlank { q.xref }
                val seite = q.page.replace('\n', ' ').trim()
                Text(
                    buildAnnotatedString {
                        append(vorText)
                        if (oeffnen != null && !q.istText) {
                            withLink(LinkAnnotation.Clickable("quelle", TextLinkStyles(SpanStyle(color = linkFarbe))) { oeffnen(q.xref) }) { append(titel) }
                        } else mitAdressen(titel, linkFarbe)
                        if (seite.isNotEmpty()) { append(", "); mitAdressen(seite, linkFarbe) }
                        append(nachText)
                    },
                    style = klein, color = gedaempft,
                )
                EreignisMedien(q.media, Modifier.padding(bottom = 4.dp))
            }
            EreignisMedien(fact.media)
        }
        if (row.editable) {
            DeskZeilenAktion(Icons.Default.Edit, stringResource(Res.string.action_edit)) { onEdit(fact, row.record) }
            // Das Geschlecht und den einzigen Namen kann man aendern, aber nicht loeschen - ohne Namen gibt es die Person in
            // webtrees nicht. Von mehreren Namen (Geburtsname, Ehename ...) laesst sich jeder loeschen, solange einer bleibt.
            if (fact.tag != "SEX" && (fact.tag != "NAME" || mehrereNamen)) {
                DeskZeilenAktion(Icons.Default.Delete, stringResource(Res.string.action_delete)) { onDelete(fact, row.record) }
            }
        }
    }
}

/** Kleines Symbol als Schaltflaeche einer PC-Zeile (ohne das grosse Tippfeld des Handys). */
@Composable
private fun DeskZeilenAktion(bild: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(start = 2.dp).size(24.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(bild, contentDescription = text, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

private val ADRESSE = Regex("""(?:https?://|www\.)[^\s<>"]+""")

/** Haengt den Text an und macht Web-Adressen darin zu Links, die der Browser oeffnet (Satzzeichen am Ende gehoeren nicht dazu). */
internal fun AnnotatedString.Builder.mitAdressen(text: String, farbe: Color) {
    var pos = 0
    ADRESSE.findAll(text).forEach { m ->
        val adresse = m.value.trimEnd('.', ',', ';', ':', ')', ']', '!', '?')
        append(text.substring(pos, m.range.first))
        val ziel = if (adresse.startsWith("www.")) "https://$adresse" else adresse
        withLink(LinkAnnotation.Url(ziel, TextLinkStyles(SpanStyle(color = farbe, textDecoration = TextDecoration.Underline)))) { append(adresse) }
        pos = m.range.first + adresse.length
    }
    append(text.substring(pos))
}

/** Der Geschlechtscode (M, F, U) in Worten; X und anderes, wie der Server es liefert. */
@Composable
internal fun sexText(code: String): String = when (code.trim().uppercase()) {
    "M" -> stringResource(Res.string.sex_male)
    "F" -> stringResource(Res.string.sex_female)
    "U", "" -> stringResource(Res.string.sex_unknown)
    else -> code
}
