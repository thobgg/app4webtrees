package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.api.DateJson
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FactRequest
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.data.GedcomDate
import de.bgghome.webtrees.nativ.api.API_NAME_PARTS_WRITE
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.data.GedcomName
import de.bgghome.webtrees.nativ.data.Namensteile
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Field
import de.bgghome.webtrees.nativ.ui.PlaceField
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.placeSuggestions
import de.bgghome.webtrees.nativ.ui.saveFacts
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Einfacher Eingabemodus des Personenblatts: ein festes Formular mit den Angaben, die fast jeder erfasst - Name, Geburt,
 * Taufe, Religion, Beruf, Heirat je Partnerschaft, Tod, Bestattung. Oberster Grundsatz: nichts geht verloren.
 * - Gesendet wird nur, was jemand in einem Feld geaendert hat; unberuehrte Felder gehen nie an den Server, auch wenn
 *   ihr Datum anders geschrieben ist, als die Eingabe es erzeugen wuerde.
 * - Der Server aendert gezielt nur Datum, Ort bzw. Wert; Quellen, Notizen und weitere Unterangaben bleiben.
 * - Gibt es ein Ereignis mehrfach, bearbeitet das Formular das erste; die weiteren bleiben und sind vermerkt.
 * - Gespeichert wird sofort beim Verlassen eines Feldes (Tab, Klick woanders), wie ueberall sonst im Programm - kein
 *   Speichern-Knopf. Ein ungueltiges Datum bleibt rot stehen und geht nicht an den Server, bis es korrigiert oder
 *   ausdruecklich als Text uebernommen ist; nur dafuer fragt das Programm beim Schliessen und Beenden nach.
 */

/** Wie ein Feld aussieht: Name (Vornamen, Familienname), Ereignis (Datum, Ort) oder Angabe (ein Text). */
enum class FeldArt { Name, Ereignis, Angabe }

class EinfachFeld(val key: String, val tag: String, val record: String?, val art: FeldArt, val partner: String?) {
    var fact by mutableStateOf<FactJson?>(null)
    var weitere by mutableStateOf(0)
    var datum by mutableStateOf(""); private var datumAlt = ""
    var ort by mutableStateOf(""); private var ortAlt = ""
    var wert by mutableStateOf(""); private var wertAlt = ""
    var vornamen by mutableStateOf(""); private var vornamenAlt = ""
    var familienname by mutableStateOf(""); private var familiennameAlt = ""
    private var zusatz = ""
    /** Ein Datum, das das Programm nicht deuten kann, soll zur Korrektur auffordern; nur auf Wunsch geht es als Text durch. */
    var datumAlsText by mutableStateOf(false)
    val datumOk: Boolean get() = datumErkannt(datum) || datumAlsText

    val geaendert: Boolean
        get() = datum != datumAlt || ort != ortAlt || wert != wertAlt || vornamen != vornamenAlt || familienname != familiennameAlt

    /** Die Eingabe, so wie sie zuletzt vergeblich gesendet wurde; bis sie sich aendert, wird sie nicht still erneut gesendet. */
    var fehlgeschlagen by mutableStateOf<String?>(null)
    val eingabe: String get() = listOf(datum, ort, wert, vornamen, familienname).joinToString("\u0000")

    /** Stand vom Server uebernehmen; eigene, ungespeicherte Eingaben bleiben stehen. */
    fun uebernehmen(f: FactJson?, anzahl: Int, wertVorgabe: String? = null) {
        val warGeaendert = geaendert
        fact = f; weitere = (anzahl - 1).coerceAtLeast(0)
        val n = GedcomName.aus(f?.value.orEmpty())
        datumAlt = datumVorbelegen(f?.date); ortAlt = f?.place?.name.orEmpty()
        wertAlt = wertVorgabe ?: if (art == FeldArt.Angabe) f?.value.orEmpty() else ""
        vornamenAlt = n.vornamen; familiennameAlt = n.familienname; zusatz = n.zusatz
        if (!warGeaendert) verwerfen()
    }

    fun verwerfen() { datum = datumAlt; ort = ortAlt; wert = wertAlt; vornamen = vornamenAlt; familienname = familiennameAlt; datumAlsText = false; fehlgeschlagen = null }

    /** Die Eingabe eines Feldes zu einem Zeitpunkt - das, was eine Anfrage tatsaechlich mitnimmt. */
    class Stand(val datum: String, val ort: String, val wert: String, val vornamen: String, val familienname: String)
    fun stand() = Stand(datum, ort, wert, vornamen, familienname)

    /**
     * Nach erfolgreichem Speichern: was gesendet wurde ([s]), ist jetzt der Stand - nicht, was inzwischen im Feld steht.
     * Wer waehrend des Speicherns des Datums schon den Ort tippte, verlor ihn sonst: er galt als gespeichert (Issue 79).
     */
    fun gespeichert(s: Stand = stand()) {
        datumAlt = s.datum; ortAlt = s.ort; wertAlt = s.wert; vornamenAlt = s.vornamen; familiennameAlt = s.familienname; fehlgeschlagen = null
    }

    /**
     * Die Anfrage an den Server - nur mit den geaenderten Teilen; null, wenn nichts zu senden ist. [namensteile]: der Server
     * schreibt die Namensteile (ab Stufe 46) - dann gehen GIVN/SURN/NSFX mit, soweit sie den Feldern folgen, und
     * abweichende gespeicherte Teile bleiben erhalten.
     */
    fun anfrage(namensteile: Boolean = false): FactRequest? {
        if (!geaendert) return null
        val f = fact
        return when (art) {
            FeldArt.Name -> {
                val alt = GedcomName(vornamenAlt, familiennameAlt, zusatz)
                val neuName = GedcomName(vornamen, familienname, zusatz)
                val neu = neuName.gedcom()
                if (f == null) FactRequest(tag = "NAME", value = neu)
                else FactRequest(
                    factId = f.id, value = neu,
                    nameParts = if (namensteile) Namensteile.zumSenden(Namensteile.folgen(Namensteile.felder(f.nameParts), alt, neuName), f.nameParts, true) else null,
                )
            }
            FeldArt.Angabe -> if (f == null) wert.trim().takeIf { it.isNotEmpty() }?.let { FactRequest(tag = tag, value = it) }
                else FactRequest(factId = f.id, value = wert.trim())
            FeldArt.Ereignis -> {
                val d = if (datum != datumAlt) datumGedcom(datum) else null
                val o = if (ort != ortAlt) ort.trim() else null
                if (f == null) {
                    if (d.isNullOrEmpty() && o.isNullOrEmpty()) null
                    else FactRequest(tag = tag, date = d?.ifEmpty { null }, place = o?.ifEmpty { null })
                } else FactRequest(factId = f.id, date = d, place = o)
            }
        }
    }
}

/** Eingabe als GEDCOM-Datum; was sich nicht deuten laesst, wird als Datumstext "(…)" gespeichert statt verfaelscht. */
fun datumGedcom(eingabe: String): String {
    if (eingabe.isBlank()) return ""
    val g = GedcomDate.fromInput(eingabe)
    return if (GedcomDate.istGedcom(g)) g else "(" + eingabe.trim().replace("(", "").replace(")", "") + ")"
}

fun datumErkannt(eingabe: String): Boolean = eingabe.isBlank() || GedcomDate.istGedcom(GedcomDate.fromInput(eingabe))

/**
 * Was im Datumsfeld vorbelegt wird: die Anzeige des Servers ("um 1850"), wenn sie beim Speichern wieder genau dasselbe
 * GEDCOM-Datum ergibt; sonst das GEDCOM-Datum selbst ("INT 1865 (Ostern)", "@#DJULIAN@ 1 JAN 1690"), damit das
 * Aendern einer Kleinigkeit nichts anderes am Datum verliert.
 */
fun datumVorbelegen(d: DateJson?): String {
    val text = d?.text.orEmpty()
    val gedcom = d?.gedcom.orEmpty().trim()
    return if (gedcom.isNotEmpty() && datumGedcom(text) != gedcom) gedcom else text
}

/** Das Formular einer Person. */
class EinfachFormular(val xref: String) {
    val felder = mutableStateListOf<EinfachFeld>()
    var speichert by mutableStateOf(false)
    var fehler by mutableStateOf(false)
    val geaendert: Boolean get() = felder.any { it.geaendert }
    /** Erst speichern, wenn kein Datum mehr zur Korrektur ansteht. */
    val speicherbar: Boolean get() = felder.all { it.datumOk }
    /** Name der Person fuer die Rueckfrage beim Schliessen. */
    var name: String = ""

    /** Felder aus dem Stand vom Server bilden bzw. auffrischen. */
    fun abgleichen(detail: IndividualDetail) {
        name = detail.person.name
        val facts = detail.facts
        fun erstes(vararg tags: String): Pair<String, List<FactJson>> {
            val tag = tags.firstOrNull { t -> facts.any { it.tag == t } } ?: tags.first()
            return tag to facts.filter { it.tag == tag }
        }
        val soll = buildList {
            add(Triple("NAME", null as String?, erstes("NAME")) to FeldArt.Name)
            add(Triple("SEX", null, erstes("SEX")) to FeldArt.Angabe)
            add(Triple("BIRT", null, erstes("BIRT")) to FeldArt.Ereignis)
            add(Triple("CHR", null, erstes("CHR", "BAPM")) to FeldArt.Ereignis)
            add(Triple("RELI", null, erstes("RELI")) to FeldArt.Angabe)
            add(Triple("OCCU", null, erstes("OCCU")) to FeldArt.Angabe)
            detail.spouseFamilies.forEach { fam ->
                add(Triple("MARR:" + fam.xref, fam.xref, "MARR" to fam.facts.filter { it.tag == "MARR" }) to FeldArt.Ereignis)
            }
            add(Triple("DEAT", null, erstes("DEAT")) to FeldArt.Ereignis)
            add(Triple("BURI", null, erstes("BURI", "CREM")) to FeldArt.Ereignis)
        }
        val alt = felder.associateBy { it.key }
        val neu = soll.map { (t, art) ->
            val (key, record, gefunden) = t
            val (tag, liste) = gefunden
            val partner = record?.let { r -> detail.spouseFamilies.firstOrNull { it.xref == r }?.spouse?.name }
            (alt[key]?.takeIf { it.tag == tag } ?: EinfachFeld(key, tag, record, art, partner)).also {
                // Geschlecht: der Code (M, F, U) aus den Personendaten, nicht der uebersetzte Text des Ereignisses
                it.uebernehmen(liste.firstOrNull(), liste.size, if (tag == "SEX") detail.person.sex.trim().uppercase().ifEmpty { "U" } else null)
            }
        }
        // Eine Partnerschaft, die es nicht mehr gibt, aber noch Eingaben hat, bleibt stehen
        val verwaist = felder.filter { f -> f.geaendert && neu.none { it.key == f.key } }
        felder.clear(); felder.addAll(neu + verwaist)
        // Steht nach dem neuen Stand nichts mehr aus (etwa im Reiter Vollständig nachgetragen), ist auch der Fehler erledigt
        if (!geaendert) fehler = false
    }

    /** Felder, die verlassen wurden, waehrend ein Speichern lief - sie kommen gleich danach an die Reihe. */
    private val wartend = LinkedHashSet<EinfachFeld>()

    /** Schreibt die Anfragen nacheinander: Datensatz (null = die Person) und Anfrage; meldet jedes gelungene und das Ende. */
    fun interface Schreiber {
        fun schreiben(items: List<Pair<String?, FactRequest>>, onGespeichert: (Int) -> Unit, onFertig: (fehler: Boolean) -> Unit)
    }

    /**
     * [auswahl] speichern. Erst wenn der Server geantwortet hat UND der frische Stand der Person ([frisch]) uebernommen
     * ist, gilt das Speichern als fertig: webtrees bildet die Kennung eines Ereignisses aus seinem Inhalt, sie aendert sich
     * also mit jedem Schreiben. Vorher meldete das Formular "fertig", waehrend die Person noch neu geladen wurde - wer in
     * dieser Luecke das naechste Feld desselben Ereignisses verliess (erst Datum, dann Ort), schickte die alte Kennung und
     * bekam "fact-not-found" (Issue 79, 66). Felder, die waehrenddessen verlassen wurden, folgen im Anschluss.
     */
    internal fun senden(auswahl: List<EinfachFeld>, namensteile: Boolean, schreiber: Schreiber, frisch: () -> IndividualDetail?, onFertig: (fehler: Boolean) -> Unit = {}) {
        val auftraege = auswahl.filter { it.datumOk }.mapNotNull { f -> f.anfrage(namensteile)?.let { Triple(f, it, f.stand()) } }
        if (auftraege.isEmpty()) { onFertig(false); return }
        speichert = true; fehler = false
        val gesendet = auftraege.map { it.first.eingabe }
        schreiber.schreiben(auftraege.map { (f, r, _) -> f.record to r },
            onGespeichert = { i -> auftraege[i].first.gespeichert(auftraege[i].third) },
            onFertig = { f ->
                frisch()?.takeIf { it.person.xref == xref }?.let(::abgleichen)
                speichert = false; fehler = f
                if (f) auftraege.forEachIndexed { i, (feld, _, _) -> if (feld.geaendert && feld.eingabe == gesendet[i]) feld.fehlgeschlagen = gesendet[i] }
                val rest = wartend.filter { it in felder && it.geaendert && it.fehlgeschlagen != it.eingabe }
                wartend.clear()
                if (!f && rest.isNotEmpty()) senden(rest, namensteile, schreiber, frisch, onFertig) else onFertig(f)
            })
    }

    private fun schreiber(viewModel: AppViewModel) = Schreiber { items, onGespeichert, onFertig -> viewModel.saveFacts(xref, items, onGespeichert, onFertig) }

    /** Alle geaenderten Felder mit gueltigem Datum speichern; ungueltige bleiben als Entwurf stehen. */
    fun speichern(viewModel: AppViewModel, onFertig: (fehler: Boolean) -> Unit = {}) =
        senden(felder.toList(), viewModel.state.value.info.hat(API_NAME_PARTS_WRITE), schreiber(viewModel), { viewModel.state.value.detail }, onFertig)

    fun verwerfen() { felder.forEach { it.verwerfen() }; wartend.clear(); fehler = false }

    /**
     * Ein Feld beim Verlassen speichern, wenn es geaendert und gueltig ist. Ist genau diese Eingabe eben gescheitert, nicht
     * still noch einmal - sonst kaeme dieselbe Fehlermeldung bei jedem Klick wieder (Issue 66); erneut geht es ueber den
     * Knopf unten oder sobald die Eingabe geaendert wird. Laeuft gerade ein Speichern, merkt sich das Formular das Feld.
     */
    fun feldSpeichern(f: EinfachFeld, viewModel: AppViewModel) =
        feldSpeichern(f, viewModel.state.value.info.hat(API_NAME_PARTS_WRITE), schreiber(viewModel)) { viewModel.state.value.detail }

    internal fun feldSpeichern(f: EinfachFeld, namensteile: Boolean, schreiber: Schreiber, frisch: () -> IndividualDetail?) {
        if (!f.geaendert || !f.datumOk || f.fehlgeschlagen == f.eingabe) return
        if (speichert) { wartend += f; return }
        if (f.anfrage(namensteile) == null) { f.gespeichert(); return }
        senden(listOf(f), namensteile, schreiber, frisch)
    }
}

/** Alle Entwuerfe dieses Programmlaufs, je Person. */
object Entwuerfe {
    private val formulare = mutableStateMapOf<String, EinfachFormular>()
    /** Beenden wurde verlangt, obwohl noch etwas ungespeichert ist - das Hauptfenster fragt nach. */
    var beendenAnfrage by mutableStateOf(false)

    fun fuer(xref: String): EinfachFormular = formulare.getOrPut(xref) { EinfachFormular(xref) }
    fun offene(): List<EinfachFormular> = formulare.values.filter { it.geaendert }
    fun offen(): Boolean = offene().isNotEmpty()
    /** Beim Schliessen/Beenden: alles Gueltige still speichern; true, wenn danach noch ungueltige Eingaben offen sind. */
    fun abschliessen(viewModel: AppViewModel): Boolean {
        offene().forEach { it.speichern(viewModel) }
        return formulare.values.any { f -> f.felder.any { it.geaendert && !it.datumOk } }
    }

    /** Alle offenen Entwuerfe nacheinander speichern; [onFertig] mit true, wenn etwas schiefging. */
    fun alleSpeichern(viewModel: AppViewModel, onFertig: (fehler: Boolean) -> Unit) {
        val liste = offene()
        fun weiter(i: Int) {
            if (i >= liste.size) { onFertig(false); return }
            liste[i].speichern(viewModel) { f -> if (f) onFertig(true) else weiter(i + 1) }
        }
        weiter(0)
    }

    fun alleVerwerfen() = formulare.values.forEach { it.verwerfen() }
}

/** Rueckfrage bei ungespeicherten Eingaben: speichern, verwerfen oder abbrechen. [onWeiter] erst, wenn nichts mehr offen ist. */
@Composable
fun UngespeichertDialog(viewModel: AppViewModel, onWeiter: () -> Unit, onAbbrechen: () -> Unit) {
    var speichert by remember { mutableStateOf(false) }
    val offene = Entwuerfe.offene()
    WtAlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(stringResource(Res.string.desk_unsaved_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.desk_unsaved_intro))
                // Wo genau: je Person die Felder mit ungueltigem Datum (alles Gueltige ist schon gespeichert)
                offene.forEach { f ->
                    Text("• " + f.name.ifBlank { f.xref } + ": " + f.felder.filter { it.geaendert && !it.datumOk }.map { stringResource(titel(it.tag)) + (it.partner?.let { p -> " ($p)" } ?: "") }.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium)
                }
                Text(stringResource(Res.string.desk_unsaved_date_block), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            DialogKnopf(onClick = { Entwuerfe.alleVerwerfen(); onWeiter() }, enabled = !speichert, text = stringResource(Res.string.desk_unsaved_discard), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onAbbrechen, enabled = !speichert, text = stringResource(Res.string.action_cancel)) },
    )
}

private fun titel(tag: String): StringResource = when (tag) {
    "NAME" -> Res.string.desk_ev_name
    "SEX" -> Res.string.desk_chart_field_sex
    "BIRT" -> Res.string.desk_ev_birth
    "CHR", "BAPM" -> Res.string.desk_ev_baptism
    "RELI" -> Res.string.desk_ev_religion
    "OCCU" -> Res.string.desk_ev_occupation
    "MARR" -> Res.string.desk_ev_marriage
    "DEAT" -> Res.string.desk_ev_death
    "CREM" -> Res.string.desk_ev_cremation
    else -> Res.string.desk_ev_burial
}

@Composable
fun EinfachDaten(formular: EinfachFormular, canEdit: Boolean, viewModel: AppViewModel) {
    val scroll = rememberScrollState()
    val vorschlaege = viewModel.placeSuggestions()
    // Enges Formular: die Beschriftung der Felder steht klein darueber, nicht links
    androidx.compose.runtime.CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalFeldBeschriftungOben provides true) {
    Column(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Am Tablet neben der Vorlage bleibt dem Ort neben Beschriftung und Datum zu wenig Platz: die Beschriftung
            // steht dann ueber den Feldern statt links davon (gemessen ohne die Raender der Spalte)
            val schmal = LocalFinger.current && maxWidth - 24.dp < 560.dp
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                formular.felder.forEach { f ->
                    val name = stringResource(titel(f.tag)) + (f.partner?.let { " – $it" } ?: "")
                    @Composable fun ZeilenTitel(nameBreite: Modifier) {
                        Text(name, nameBreite, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        if (f.weitere > 0) Tipp(stringResource(Res.string.tipp_simple_more)) {
                            Text(stringResource(Res.string.desk_simple_more, f.weitere), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (f.geaendert) Text("●", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    @Composable fun ZeilenFelder(m: Modifier) {
                        if (!canEdit) {
                            Text(listOf(f.vornamen, f.familienname, f.datum, f.ort, if (f.tag == "SEX") de.bgghome.webtrees.nativ.ui.sexText(f.wert) else f.wert).filter(String::isNotBlank).joinToString("  ·  ").ifEmpty { "–" },
                                if (schmal) Modifier else Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium)
                        } else when (f.art) {
                            FeldArt.Name -> Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) { Field(f.familienname, { f.familienname = it }, Res.string.field_family_name) }
                                Box(Modifier.weight(1f)) { Field(f.vornamen, { f.vornamen = it }, Res.string.field_given) }
                            }
                            // Geschlecht als Auswahl; gespeichert wird gleich beim Klick
                            FeldArt.Angabe -> if (f.tag == "SEX") Box(m.padding(top = 10.dp)) {
                                val codes = listOf("M", "F", "U")
                                de.bgghome.webtrees.deskui.Umschalter(codes.map { de.bgghome.webtrees.nativ.ui.sexText(it) }, codes.indexOf(f.wert),
                                    { i -> f.wert = codes[i]; formular.feldSpeichern(f, viewModel) })
                            } else Box(m) { Field(f.wert, { f.wert = it }, titel(f.tag)) }
                            FeldArt.Ereignis -> Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.width(230.dp)) {
                                    Field(f.datum, { f.datum = it; f.datumAlsText = false }, Res.string.fact_date)
                                    if (!datumErkannt(f.datum)) {
                                        if (f.datumAlsText) Text(stringResource(Res.string.desk_simple_date_text), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        else {
                                            Text(stringResource(Res.string.desk_date_invalid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            TextButton(onClick = { f.datumAlsText = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                                Text(stringResource(Res.string.desk_date_as_text), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    } else if (de.bgghome.webtrees.nativ.ui.datumUnmoeglich(datumGedcom(f.datum)))
                                        Text(stringResource(Res.string.date_impossible), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                }
                                Box(Modifier.weight(1f)) { PlaceField(f.ort, { f.ort = it }, Res.string.fact_place, vorschlaege) }
                            }
                        }
                    }
                    val beimVerlassen = Modifier.onFocusChanged { st -> if (!st.hasFocus) formular.feldSpeichern(f, viewModel) }
                    if (schmal) Column(beimVerlassen.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { ZeilenTitel(Modifier.weight(1f, fill = false)) }
                        ZeilenFelder(Modifier.fillMaxWidth())
                    } else Row(beimVerlassen, verticalAlignment = Alignment.Top) {
                        Column(Modifier.width(150.dp).padding(top = 16.dp)) { ZeilenTitel(Modifier) }
                        ZeilenFelder(Modifier.weight(1f))
                    }
                }
            }
            SenkrechteLeiste(scroll)
        }
        if (canEdit) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Kein Speichern-Knopf: gespeichert wird beim Verlassen des Feldes. Hier nur der Stand.
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.desk_simple_autosave), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    formular.speichert -> Text(stringResource(Res.string.desk_simple_saving), style = MaterialTheme.typography.bodySmall)
                    !formular.speicherbar -> Text(stringResource(Res.string.desk_date_check), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    formular.fehler -> {
                        Text(stringResource(Res.string.desk_simple_error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        // Weiter ohne Sackgasse: noch einmal senden oder zum Stand des Servers zurueck
                        TextButton(onClick = { formular.speichern(viewModel) }) { Text(stringResource(Res.string.desk_unsaved_save), style = MaterialTheme.typography.bodySmall) }
                        TextButton(onClick = { formular.verwerfen() }) { Text(stringResource(Res.string.desk_unsaved_discard), style = MaterialTheme.typography.bodySmall) }
                    }
                    formular.geaendert -> Text(stringResource(Res.string.desk_simple_unsaved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    else -> Text(stringResource(Res.string.msg_saved), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    }
}
