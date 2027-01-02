package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.meldung
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.ui.treeColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.API_NAME_PARTS_WRITE
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.TreeExport
import de.bgghome.webtrees.nativ.pruefung.Abhakliste
import de.bgghome.webtrees.nativ.pruefung.Einheit
import de.bgghome.webtrees.nativ.pruefung.FaktRef
import de.bgghome.webtrees.nativ.pruefung.PruefErgebnis
import de.bgghome.webtrees.nativ.pruefung.PruefOptionen
import de.bgghome.webtrees.nativ.pruefung.PruefTexte
import de.bgghome.webtrees.nativ.pruefung.Regel
import de.bgghome.webtrees.nativ.pruefung.RegelGruppe
import de.bgghome.webtrees.nativ.pruefung.Regelkatalog
import de.bgghome.webtrees.nativ.pruefung.Schwere
import de.bgghome.webtrees.nativ.pruefung.Treffer
import de.bgghome.webtrees.nativ.pruefung.Voreinstellung
import de.bgghome.webtrees.nativ.pruefung.pruefen
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.FactDialog
import de.bgghome.webtrees.nativ.ui.LocalAppName
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.placeSuggestions
import de.bgghome.webtrees.nativ.ui.reorderChildren
import de.bgghome.webtrees.nativ.ui.saveFact
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.tasksSupported
import de.bgghome.webtrees.nativ.ui.setRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.io.File

/*
 * Fenster "Plausibilitaetspruefung": links Voreinstellung, Schaetzen und die Regeln (an/aus, Trefferzahl,
 * Grenzwert, Schwere), rechts die Treffer der gewaehlten Regel oder alle. Klick zeigt die Person im Hauptfenster,
 * Doppelklick oeffnet ihr Personenblatt, der Stift das betroffene Ereignis zum Bearbeiten (danach wird neu geprueft),
 * der Haken hakt einen Treffer als geprueft ab (lokal, siehe Abhakliste). Geprueft wird der ganze Baum aus dem Export -
 * ohne weitere Anfragen, darum rechnet jede Aenderung einer Einstellung sofort neu.
 */

/** Gewaehlte Regeln, Grenzwerte, Schwere, Schaetzen und Voreinstellung in einer Ablage (wtWin: "desk", gedaudit: eigene). */
internal class PruefWahl(private val prefs: de.bgghome.webtrees.nativ.data.Ablage) {
    fun aus(): Set<String> = prefs.getString("pruef_aus2", null)?.split(',')?.filter { it.isNotBlank() && it != "-" }?.toSet() ?: Regelkatalog.standardAus
    fun aus(s: Set<String>) = prefs.putString("pruef_aus2", s.sorted().joinToString(",").ifEmpty { "-" })
    fun grenzwerte(): Map<String, Double> = Regelkatalog.alle.mapNotNull { r -> prefs.getString("pruef_g_${r.id}", null)?.toDoubleOrNull()?.let { r.id to it } }.toMap()
    fun grenzwerte(m: Map<String, Double>) = Regelkatalog.alle.forEach { prefs.putString("pruef_g_${it.id}", m[it.id]?.toString()) }
    fun schwere(): Map<String, Schwere> = Regelkatalog.alle.mapNotNull { r -> prefs.getString("pruef_s_${r.id}", null)?.let { s -> Schwere.entries.firstOrNull { it.name == s } }?.let { r.id to it } }.toMap()
    fun schwere(m: Map<String, Schwere>) = Regelkatalog.alle.forEach { prefs.putString("pruef_s_${it.id}", m[it.id]?.name) }
    var schaetzen: Boolean
        get() = prefs.getBoolean("pruef_schaetzen", true)
        set(v) = prefs.putBoolean("pruef_schaetzen", v)
    var voreinstellung: String
        get() = prefs.getString("pruef_vorein", null) ?: "standard"
        set(v) = prefs.putString("pruef_vorein", v)
    var nurTreffer: Boolean
        get() = prefs.getBoolean("pruef_nur_treffer", true)
        set(v) = prefs.putBoolean("pruef_nur_treffer", v)
}

/**
 * Die Pruefungen einer Gruppe fuer die Liste. Mit [nurTreffer] nur die mit offenen Treffern ([offen], null solange
 * noch kein Ergebnis da ist - dann alle) und die gerade gewaehlte, damit sie nicht unter der Hand verschwindet.
 */
internal fun regelnDerListe(g: RegelGruppe, nurTreffer: Boolean, gewaehlt: String?, offen: ((String) -> Int)?) =
    Regelkatalog.alle.filter { it.gruppe == g && (!nurTreffer || offen == null || it.id == gewaehlt || offen(it.id) > 0) }

/** Die Abhakliste liegt als Datei bei den Einstellungen des Programms (nicht im Zwischenspeicher, der darf weg). */
internal class AbhakAblage(private val programm: String = de.bgghome.webtrees.nativ.PROGRAMM_ORDNER) {
    val datei: File by lazy { einstellungsOrdner(programm).apply { mkdirs() }.resolve("pruefung-abgehakt.json") }
    fun laden(): Abhakliste = runCatching { Abhakliste.ausJson(datei.readText()) }.getOrElse { Abhakliste() }
    fun sichern(l: Abhakliste) { runCatching { datei.writeText(l.alsJson()) } }
}

internal fun einheit(e: Einheit?, wert: Double = 2.0): String = when (e) {
    Einheit.Jahre -> Texte.t(if (wert == 1.0) Res.string.desk_check_unit_year else Res.string.desk_check_unit_years)
    Einheit.Monate -> Texte.t(if (wert == 1.0) Res.string.desk_check_unit_month else Res.string.desk_check_unit_months)
    Einheit.Kilometer -> "km"
    else -> ""
}

internal fun zahl(d: Double) = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

internal fun gruppenName(g: RegelGruppe) = when (g) {
    RegelGruppe.Chronologie -> Res.string.desk_check_group_chrono
    RegelGruppe.Alter -> Res.string.desk_check_group_age
    RegelGruppe.Struktur -> Res.string.desk_check_group_structure
    RegelGruppe.Namen -> Res.string.desk_check_group_names
    RegelGruppe.Quellen -> Res.string.desk_check_group_sources
    RegelGruppe.Orte -> Res.string.desk_check_group_places
    RegelGruppe.Form -> Res.string.desk_check_group_form
}

internal val WARN_FARBE = Color(0xFFB26A00)

/** Wer zu einem Treffer gehoert: die Person, sonst der erste Partner der Familie, sonst ein Kind. */
internal fun trefferPerson(t: Treffer, b: TreeExport): String? =
    t.person ?: b.families[t.familie]?.let { f -> f.husband ?: f.wife ?: f.children.firstOrNull() }

/** Der Fakt aus dem Export (Person oder Familie). */
internal fun faktAus(b: TreeExport, record: String, id: String): FactJson? =
    (b.individuals[record]?.facts ?: b.families[record]?.facts)?.firstOrNull { it.id == id }

internal fun schwereText(s: Schwere) = Texte.t(if (s == Schwere.Fehler) Res.string.desk_check_error else Res.string.desk_check_warning)

/** Die Pruefung als Liste fuer Druck und PDF: je Regel mit offenen Treffern eine Ueberschrift, darunter eine Tabelle. */
internal fun pruefZeilen(
    e: PruefErgebnis, b: TreeExport, baum: String, grenzwerte: Map<String, Double>,
    schwere: Map<String, Schwere> = emptyMap(), abgehakt: Set<String> = emptySet(),
): List<Zeile> = buildList {
    add(Zeile(Texte.t(Res.string.desk_check_title, baum), gross = true))
    val offen = e.treffer.mapValues { (_, l) -> l.filter { it.schluessel !in abgehakt } }
    val fehler = offen.filterKeys { (schwere[it] ?: Regelkatalog.nachId[it]?.schwere) == Schwere.Fehler }.values.sumOf { it.size }
    val anzahl = offen.values.sumOf { it.size }
    add(Zeile(Texte.t(Res.string.desk_check_summary, anzahl, fehler) +
        (e.anzahl - anzahl).takeIf { it > 0 }?.let { "  ·  " + Texte.t(Res.string.desk_check_ticked_count, it) }.orEmpty()))
    val anteile = listOf(0.34f, 0.16f, 0.50f)
    offen.filterValues { it.isNotEmpty() }.forEach { (id, liste) ->
        val r = Regelkatalog.nachId.getValue(id)
        add(Zeile(""))
        val g = (grenzwerte[id] ?: r.grenzwert)?.let { "  [" + listOf(zahl(it), einheit(r.einheit, it)).filter(String::isNotBlank).joinToString(" ") + "]" }.orEmpty()
        add(Zeile("$id  ${PruefTexte.frage(r)}$g  –  ${schwereText(schwere[id] ?: r.schwere)} (${liste.size})", fett = true))
        liste.forEach { t ->
            val p = b.person(trefferPerson(t, b))
            add(Zeile("", spalten = listOf(p?.let(::registerName) ?: t.familie.orEmpty(), p?.lifespan.orEmpty(), t.text), anteile = anteile))
        }
    }
}

/**
 * Die offenen Treffer als Tabelle (CSV mit Strichpunkt, wie es Tabellenprogramme hierzulande oeffnen): je Treffer eine
 * Zeile mit Regel, Frage, Schwere, Kennung, Name, Lebensdaten und Hinweis - zum Sortieren und Abarbeiten ausserhalb.
 */
internal fun pruefTabelle(e: PruefErgebnis, b: TreeExport, schwere: Map<String, Schwere> = emptyMap(), abgehakt: Set<String> = emptySet()): String {
    fun feld(s: String) = if (s.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    val zeilen = mutableListOf(Texte.t(Res.string.desk_check_csv_head))
    e.treffer.forEach { (id, liste) ->
        val r = Regelkatalog.nachId[id] ?: return@forEach
        liste.filter { it.schluessel !in abgehakt }.forEach { t ->
            val p = b.person(trefferPerson(t, b))
            zeilen += listOf(id, PruefTexte.frage(r), schwereText(schwere[id] ?: r.schwere), p?.xref ?: t.familie.orEmpty(),
                p?.let(::registerName).orEmpty(), p?.lifespan.orEmpty(), t.text).joinToString(";") { feld(it) }
        }
    }
    return zeilen.joinToString("\r\n") + "\r\n"
}

/** Speichert die Tabelle unter einem gewaehlten Namen (UTF-8 mit Kennung, damit Umlaute im Tabellenprogramm stimmen) und oeffnet sie. */
internal fun alsCsv(inhalt: String, vorschlag: String) {
    val ziel = dateiSpeichern(Texte.t(Res.string.desk_save_csv), vorschlag.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".csv", ".csv") ?: return
    ziel.writeText("\uFEFF" + inhalt, Charsets.UTF_8)
    dateiAnzeigen(ziel)
}

internal fun dateiWaehlen(titel: String, speichern: Boolean, vorschlag: String = ""): File? {
    return if (speichern) dateiSpeichern(titel, vorschlag, ".json") else dateiOeffnen(titel, vorschlag.ifEmpty { null })
}

/** Ein Ereignis, das gerade bearbeitet wird: der Fakt, sein Datensatz und die Person, zu der er gehoert. */
private class Bearbeitung(val fakt: FactJson, val record: String, val person: String, val familie: Boolean)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PruefFenster(state: UiState, viewModel: AppViewModel, openSheet: (String) -> Unit, onClose: () -> Unit, onOrteBereinigen: (() -> Unit)? = null,
    onZusammenfuehren: ((de.bgghome.webtrees.nativ.data.Dublette) -> Unit)? = null, onAufgabe: ((AufgabeZiel) -> Unit)? = null) {
    val appName = LocalAppName.current
    val baumTitel = state.tree?.title.orEmpty()
    val PruefWahl = remember { PruefWahl(DeskLayout.prefs) }
    val AbhakAblage = remember { AbhakAblage() }
    var aus by remember { mutableStateOf(PruefWahl.aus()) }
    var grenzwerte by remember { mutableStateOf(PruefWahl.grenzwerte()) }
    var schwere by remember { mutableStateOf(PruefWahl.schwere()) }
    var schaetzen by remember { mutableStateOf(PruefWahl.schaetzen) }
    var nurTreffer by remember { mutableStateOf(PruefWahl.nurTreffer) }
    var voreinstellung by remember { mutableStateOf(PruefWahl.voreinstellung) }
    var gewaehlt by rememberSaveable { mutableStateOf<String?>(null) }
    // Im schmalen Aufbau am Tablet: ob statt der Regeln die Treffer stehen
    var trefferZeigen by rememberSaveable { mutableStateOf(false) }
    var neu by remember { mutableIntStateOf(0) }
    var fortschritt by remember { mutableStateOf(0 to 0) }
    var abhak by remember { mutableStateOf(AbhakAblage.laden()) }
    var zeigeAbgehakt by rememberSaveable { mutableStateOf(false) }
    var bearbeiten by remember { mutableStateOf<Bearbeitung?>(null) }
    var nachSpeichern by remember { mutableStateOf(false) }
    val baumSchluessel = abhak.schluesselBaum(viewModel.client.baseUrl, state.tree?.name.orEmpty())
    val abgehakt = abhak.fuer(baumSchluessel)
    fun schwereVon(id: String) = schwere[id] ?: Regelkatalog.nachId.getValue(id).schwere
    fun eigene() { voreinstellung = "eigene"; PruefWahl.voreinstellung = "eigene" }

    // Der ganze Baum: aus dem Zwischenspeicher, solange sich auf dem Server nichts geaendert hat
    val baum by produceState<Result<TreeExport>?>(null, state.tree?.name, neu) {
        value = null
        val tree = state.tree ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                BaumSpeicher.ganz(viewModel.client, tree.name) { a, b -> fortschritt = a to b }
            }
        }
    }
    // GOV-Kennungen aus der Ortsliste: aehnlich geschriebene Orte mit verschiedener Kennung sind keine Schreibvarianten
    val ortsKennung by produceState<Map<String, String>?>(null, baum) {
        value = null
        val name = state.tree?.name
        if (baum?.getOrNull() == null || name == null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { viewModel.client.placeList(name).places.mapNotNull { o -> o.gov?.takeIf(String::isNotBlank)?.let { o.name to it } }.toMap() }.getOrDefault(emptyMap())
        }
    }
    val ergebnis by produceState<PruefErgebnis?>(null, baum, aus, grenzwerte, schaetzen, ortsKennung) {
        val b = baum?.getOrNull() ?: run { value = null; return@produceState }
        val kennung = ortsKennung ?: return@produceState
        value = withContext(Dispatchers.Default) { pruefen(b, PruefOptionen(grenzwerte, aus, schaetzen, texte = PruefTexte.ausRessourcen(Sprache.aktiv), ortsKennung = kennung)) }
    }
    LaunchedEffect(aus) { PruefWahl.aus(aus) }
    // Nach dem Speichern eines Ereignisses: warten, bis das Programm fertig geschrieben hat, dann neu pruefen
    LaunchedEffect(state.busy, nachSpeichern) { if (nachSpeichern && !state.busy) { nachSpeichern = false; neu++ } }

    fun abhaken(t: Treffer) {
        abhak = abhak.umschalten(baumSchluessel, t, java.time.LocalDate.now().toString())
        AbhakAblage.sichern(abhak)
    }

    fun voreinstellungSetzen(v: Voreinstellung) {
        aus = v.aus; grenzwerte = v.grenzwerte; schwere = v.schwere; schaetzen = v.schaetzen; voreinstellung = v.id
        PruefWahl.grenzwerte(v.grenzwerte); PruefWahl.schwere(v.schwere); PruefWahl.schaetzen = v.schaetzen; PruefWahl.voreinstellung = v.id
    }

    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_check_window),
        name = "fenster_pruefung", breite = 1240, hoehe = 860,
        onPreviewKeyEvent = { e -> when { e.key == Key.Escape && bearbeiten == null -> { onClose(); true }; e.key == Key.F1 && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown -> { hilfeOeffnen("pruefung"); true }; else -> false } },
    ) {
        DeskTheme {
            // Grund cremefarben; Regeln und Treffer auf weissen Karten mit Schatten
            val farben = MaterialTheme.colorScheme
            val karte = RoundedCornerShape(6.dp)
            val finger = LocalFinger.current
            val liste = rememberLazyListState()
            // Hochkant am Tablet reicht die Breite nicht fuer Regeln und Treffer nebeneinander: erst die Regeln, nach der Wahl die Treffer
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val schmal = finger && maxWidth < 900.dp
            ZurueckAmFinger(aktiv = schmal && trefferZeigen) { trefferZeigen = false }
            Row(Modifier.fillMaxSize().background(treeColors.canvas ?: farben.background).padding(12.dp)) {
                // ── Einstellungen und Regeln ──
                val pruefBreite = rememberBreite("pruef_liste", 470f)
                if (!schmal || !trefferZeigen) Column((if (schmal) Modifier.weight(1f) else Modifier.width(pruefBreite.value.dp)).fillMaxHeight().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    // Fortschritt und Fehler stehen sonst bei den Treffern - die sind hier noch nicht zu sehen
                    if (schmal) {
                        val fehlerText = baum?.exceptionOrNull()
                        if (fehlerText != null) Text(meldung(fehlerText), Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), color = MaterialTheme.colorScheme.error)
                        else if (ergebnis == null) {
                            val (x, n) = fortschritt
                            if (n > 0) LinearProgressIndicator(progress = { x.toFloat() / n }, modifier = Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(if (n > 0) stringResource(Res.string.desk_check_loading, x, n) else stringResource(Res.string.desk_chart_loading_any),
                                Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Einstellung(stringResource(Res.string.desk_check_preset), stringResource(Res.string.tipp_preset)) {
                            val namen = Voreinstellung.alle.associate { it.id to PruefTexte.nameText(it) } + ("eigene" to stringResource(Res.string.desk_check_preset_own))
                            Auswahl(namen[voreinstellung] ?: namen.getValue("eigene"), Voreinstellung.alle.map { namen.getValue(it.id) }) { w ->
                                Voreinstellung.alle.firstOrNull { namen[it.id] == w }?.let(::voreinstellungSetzen)
                            }
                        }
                        Haken(stringResource(Res.string.desk_check_estimate), schaetzen, stringResource(Res.string.tipp_estimate)) { schaetzen = it; PruefWahl.schaetzen = it; eigene() }
                        Haken(stringResource(Res.string.desk_check_only_hits), nurTreffer, stringResource(Res.string.tipp_only_hits)) { nurTreffer = it; PruefWahl.nurTreffer = it }
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f)) {
                        LazyColumn(Modifier.fillMaxSize().padding(vertical = 6.dp), state = liste) {
                            item {
                                val alle = ergebnis?.treffer?.values?.sumOf { l -> l.count { it.schluessel !in abgehakt } }
                                RegelZeile(null, stringResource(Res.string.desk_check_all), alle, false, gewaehlt == null, true, onHaken = null) { gewaehlt = null; trefferZeigen = true }
                            }
                            val offen: ((String) -> Int)? = ergebnis?.let { erg -> { id: String -> if (id in aus) 0 else erg.treffer[id]?.count { it.schluessel !in abgehakt } ?: 0 } }
                            RegelGruppe.entries.forEach { g ->
                                val regeln = regelnDerListe(g, nurTreffer, gewaehlt, offen)
                                if (regeln.isNotEmpty()) item(key = g.name) { Spacer(Modifier.height(8.dp)); de.bgghome.webtrees.deskui.Abschnitt(stringResource(gruppenName(g)), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 2.dp)) }
                                itemsIndexed(regeln, key = { _, it -> it.id }) { nummer, r ->
                                    val an = r.id !in aus
                                    val zahl = if (an) ergebnis?.treffer?.get(r.id)?.count { it.schluessel !in abgehakt } else null
                                    RegelZeile(r, PruefTexte.frageText(r), zahl, schwereVon(r.id) == Schwere.Fehler, gewaehlt == r.id, an, nummer = nummer,
                                        onHaken = { aus = if (it) aus - r.id else aus + r.id; eigene() }) { gewaehlt = r.id; trefferZeigen = true }
                                    if (gewaehlt == r.id) RegelEinstellung(r, grenzwerte[r.id], schwereVon(r.id),
                                        onWert = { w ->
                                            grenzwerte = if (w == null) grenzwerte - r.id else grenzwerte + (r.id to w)
                                            PruefWahl.grenzwerte(grenzwerte); eigene()
                                        },
                                        onSchwere = { s ->
                                            schwere = if (s == r.schwere) schwere - r.id else schwere + (r.id to s)
                                            PruefWahl.schwere(schwere); eigene()
                                        })
                                }
                            }
                        }
                        ListenLeiste(liste)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(stringResource(if (LocalFinger.current) Res.string.desk_check_hint_touch else Res.string.desk_check_hint), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (Geraet.dateiwahl) Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            Knopf(stringResource(Res.string.desk_check_ticks_export), abhak.anzahl(baumSchluessel) > 0, stringResource(Res.string.tipp_ticks_export)) {
                                dateiWaehlen(Texte.t(Res.string.desk_check_ticks_export), true, "pruefung-abgehakt.json")?.let { runCatching { it.writeText(abhak.alsJson()) } }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            Knopf(stringResource(Res.string.desk_check_ticks_import), true, stringResource(Res.string.tipp_ticks_import)) {
                                dateiWaehlen(Texte.t(Res.string.desk_check_ticks_import), false)?.let { f ->
                                    runCatching { Abhakliste.dateiAusJson(f.readText()) }.getOrNull()?.let { abhak = abhak.zusammenfuehren(it); AbhakAblage.sichern(abhak) }
                                }
                            }
                        }
                    }
                    // „Neu pruefen“ steht sonst unter den Treffern
                    if (schmal) Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_check_rerun), { neu++ }, aktiv = baum != null, symbol = Symbole.bild("pruefung"))
                    }
                }
                if (!schmal) Trenner(pruefBreite, "pruef_liste", 300f, 900f)

                // ── Treffer ──
                if (!schmal || trefferZeigen) Column(Modifier.weight(1f).fillMaxHeight().padding(start = if (schmal) 0.dp else 5.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (schmal) ZurueckZeile { trefferZeigen = false }
                    val r = gewaehlt?.let { Regelkatalog.nachId[it] }
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(r?.let { "${it.id}  ${PruefTexte.frageText(it)}" } ?: stringResource(Res.string.desk_check_title, baumTitel),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    // Im schmalen Aufbau steht die Regelliste nicht daneben: Grenzwert und Schwere der Regel stehen dann hier
                    if (schmal && r != null) RegelEinstellung(r, grenzwerte[r.id], schwereVon(r.id),
                        onWert = { w ->
                            grenzwerte = if (w == null) grenzwerte - r.id else grenzwerte + (r.id to w)
                            PruefWahl.grenzwerte(grenzwerte); eigene()
                        },
                        onSchwere = { s ->
                            schwere = if (s == r.schwere) schwere - r.id else schwere + (r.id to s)
                            PruefWahl.schwere(schwere); eigene()
                        })
                    val e = ergebnis
                    val b = baum?.getOrNull()
                    if (e != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        val offen = e.treffer.mapValues { (_, l) -> l.count { it.schluessel !in abgehakt } }
                        val fehler = offen.filterKeys { schwereVon(it) == Schwere.Fehler }.values.sum()
                        val zahlAbgehakt = e.anzahl - offen.values.sum()
                        Text(stringResource(Res.string.desk_check_summary, offen.values.sum(), fehler) +
                            (b?.let { "  ·  " + stringResource(Res.string.desk_check_checked, it.individuals.count { (_, i) -> !i.person.isPrivate }, it.families.size) }.orEmpty()),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (zahlAbgehakt > 0) Haken(stringResource(Res.string.desk_check_show_ticked, zahlAbgehakt), zeigeAbgehakt) { zeigeAbgehakt = it }
                        // Schreibvarianten von Orten gleich im Ortsfenster zusammenfuehren
                        if (r?.id == "510" && onOrteBereinigen != null) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.pruef_places_cleanup), onOrteBereinigen, symbol = Symbole.bild("orte"))
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                        val fehlerText = baum?.exceptionOrNull()
                        when {
                            fehlerText != null -> Text(meldung(fehlerText), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
                            e == null || b == null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                val (x, n) = fortschritt
                                if (n > 0) LinearProgressIndicator(progress = { x.toFloat() / n }, modifier = Modifier.width(280.dp)) else CircularProgressIndicator()
                                Text(if (n > 0) stringResource(Res.string.desk_check_loading, x, n) else stringResource(Res.string.desk_chart_loading_any), Modifier.padding(top = 8.dp))
                            }
                            else -> {
                                val alle = if (r == null) e.treffer.values.flatten() else e.treffer[r.id].orEmpty()
                                val zeilen = if (zeigeAbgehakt) alle else alle.filter { it.schluessel !in abgehakt }
                                if (zeilen.isEmpty()) Text(stringResource(if (r != null && r.id in aus) Res.string.desk_check_off else Res.string.desk_check_none),
                                    Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else {
                                    val trefferListe = rememberLazyListState()
                                    LazyColumn(Modifier.fillMaxSize(), state = trefferListe) {
                                        itemsIndexed(zeilen) { nummer, t ->
                                            TrefferZeile(t, b, r == null, schwereVon(t.regel), t.schluessel in abgehakt, state.root, state.tree?.canEdit == true,
                                                viewModel, openSheet, onAbhaken = { abhaken(t) }, onBearbeiten = { bearbeiten = it }, onZusammenfuehren = onZusammenfuehren, onAufgabe = onAufgabe, nummer = nummer,
                                                onKinderOrdnen = { fam, order -> viewModel.reorderChildren(fam, order) { neu++ } })
                                        }
                                    }
                                    ListenLeiste(trefferListe)
                                }
                            }
                        }
                    }
                    // Knoepfe in natuerlicher Breite, einzeilig; bei schmalem Fenster in die naechste Zeile
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val bereit = e != null && b != null
                        fun zeilen() = pruefZeilen(e!!, b!!, baumTitel, grenzwerte, schwere, abgehakt)
                        val titel = stringResource(Res.string.desk_check_title, baumTitel)
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_check_rerun), { neu++ }, aktiv = baum != null, symbol = Symbole.bild("pruefung"))
                        if (Geraet.druck) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_print), { ZeilenDruck.drucken(zeilen(), appName, baumTitel, titel) }, aktiv = bereit, symbol = Symbole.bild("drucken"))
                        if (Geraet.druck) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_pdf), { ZeilenDruck.alsPdf(zeilen(), appName, baumTitel, titel) }, aktiv = bereit, symbol = Symbole.bild("speichern"))
                        if (Geraet.dateiwahl) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_csv), { alsCsv(pruefTabelle(e!!, b!!, schwere, abgehakt), titel) }, aktiv = bereit, symbol = Symbole.bild("speichern"))
                        if (!LocalFinger.current) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose, Modifier.align(Alignment.CenterVertically))
                    }
                }
            }
            }
            // Ereignis bearbeiten: derselbe Dialog wie im Personenblatt; danach neu pruefen
            bearbeiten?.let { bb ->
                FactDialog(
                    fact = bb.fakt, tags = if (bb.familie) state.familyTags else state.tags, suggestPlaces = viewModel.placeSuggestions(), familie = bb.familie,
                    onDismiss = { bearbeiten = null },
                    namensteileSchreibbar = state.info.hat(API_NAME_PARTS_WRITE),
                    onSave = { req ->
                        bearbeiten = null
                        viewModel.select(bb.person)
                        viewModel.saveFact(req, bb.record)
                        nachSpeichern = true
                    },
                )
            }
        }
    }
}

@Composable
internal fun RegelZeile(r: Regel?, text: String, zahl: Int?, fehler: Boolean, aktiv: Boolean, an: Boolean, nummer: Int = 0, onHaken: ((Boolean) -> Unit)?, onClick: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    Row(
        // gestreift, die gewaehlte Regel voll in Akzentfarbe
        Modifier.fillMaxWidth().background(if (aktiv) farben.primary else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
            .fokusRahmen().zielHoehe().clickable(onClick = onClick).padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onHaken != null) Checkbox(checked = an, onCheckedChange = onHaken, modifier = Modifier.zielGroesse(32.dp)) else Spacer(Modifier.zielGroesse(32.dp))
        Text(r?.id.orEmpty(), Modifier.width(34.dp), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            color = if (aktiv) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            fontWeight = if (aktiv) FontWeight.SemiBold else FontWeight.Normal,
            color = if (aktiv) farben.onPrimary else if (an) farben.onSurface else farben.onSurfaceVariant)
        val farbe = when {
            aktiv -> farben.onPrimary
            zahl == null || zahl == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
            fehler -> MaterialTheme.colorScheme.error
            else -> WARN_FARBE
        }
        Text(zahl?.toString() ?: "–", Modifier.width(44.dp).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = farbe,
            fontWeight = if ((zahl ?: 0) > 0) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.End)
    }
}

/** Unter der gewaehlten Regel: Grenzwert (wenn es einen gibt) und Schwere. */
@Composable
internal fun RegelEinstellung(r: Regel, wert: Double?, schwere: Schwere, onWert: (Double?) -> Unit, onSchwere: (Schwere) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(start = 70.dp, end = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val vorgabe = r.grenzwert
        if (vorgabe != null) {
            var text by remember(r.id) { mutableStateOf(zahl(wert ?: vorgabe)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tipp(stringResource(Res.string.tipp_limit)) { Text(stringResource(Res.string.desk_check_limit), Modifier.width(70.dp), style = MaterialTheme.typography.bodyMedium) }
                OutlinedTextField(text, { neu ->
                    text = neu
                    val d = neu.replace(',', '.').toDoubleOrNull()
                    if (d != null && d >= 0) onWert(if (d == vorgabe) null else d)
                }, singleLine = true, modifier = Modifier.width(100.dp), textStyle = MaterialTheme.typography.bodyMedium)
                Text(einheit(r.einheit, wert ?: vorgabe), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text(stringResource(Res.string.desk_check_default, zahl(vorgabe)), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tipp(stringResource(Res.string.tipp_severity)) { Text(stringResource(Res.string.desk_check_severity), Modifier.width(70.dp), style = MaterialTheme.typography.bodyMedium) }
            Box(Modifier.width(160.dp)) {
                Auswahl(schwereText(schwere), Schwere.entries.map(::schwereText)) { w -> Schwere.entries.firstOrNull { schwereText(it) == w }?.let(onSchwere) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrefferZeile(
    t: Treffer, b: TreeExport, mitRegel: Boolean, schwere: Schwere, abgehakt: Boolean, root: String?, darfBearbeiten: Boolean,
    viewModel: AppViewModel, openSheet: (String) -> Unit, onAbhaken: () -> Unit, onBearbeiten: (Bearbeitung) -> Unit,
    onZusammenfuehren: ((de.bgghome.webtrees.nativ.data.Dublette) -> Unit)? = null,
    onAufgabe: ((AufgabeZiel) -> Unit)? = null,
    nummer: Int = 0,
    onKinderOrdnen: ((String, List<String>) -> Unit)? = null,
) {
    val xref = trefferPerson(t, b)
    val p = b.person(xref)
    val blass = if (abgehakt) 0.45f else 1f
    val farben = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).fokusRahmen()
            .zeilenKlick(enabled = xref != null, onDoppel = { xref?.let(openSheet) }) { xref?.let { viewModel.setRoot(it) } }
            .padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Punkt in der Geschlechtsfarbe; ohne Person (Familie) bleibt der Platz frei
        val bf = treeColors
        if (p != null) Box(Modifier.size(11.dp).background(bf.fillForSex(p.sex) ?: bf.forSex(p.sex), CircleShape).border(1.dp, bf.forSex(p.sex), CircleShape))
        else Spacer(Modifier.width(11.dp))
        Spacer(Modifier.width(8.dp))
        if (mitRegel) Text(t.regel, Modifier.width(40.dp), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            color = (if (schwere == Schwere.Fehler) MaterialTheme.colorScheme.error else WARN_FARBE).copy(alpha = blass))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p?.let(::registerName) ?: t.familie.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = blass),
                    fontWeight = if (xref == root) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                p?.lifespan?.takeIf(String::isNotBlank)?.let { Text("  ($it)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = blass)) }
                Text("  " + listOfNotNull(xref, t.familie).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = blass))
            }
            Text(t.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = blass), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        ZeileOeffnen(enabled = xref != null) { xref?.let(openSheet) }
        // Kinder in falscher Folge (023): mit einem Klick nach der Geburt ordnen, statt ein Datum zu aendern (ab API-Stufe 30)
        val ordnung = if (t.regel == "023" && darfBearbeiten && onKinderOrdnen != null && viewModel.tasksSupported) t.familie?.let { f -> de.bgghome.webtrees.nativ.pruefung.kinderNachGeburt(b, f)?.let { f to it } } else null
        if (ordnung != null) androidx.compose.material3.TextButton(onClick = { onKinderOrdnen!!(ordnung.first, ordnung.second) }) {
            Text(stringResource(Res.string.desk_check_sort_children), style = MaterialTheme.typography.labelMedium)
        }
        // Stift: das betroffene Ereignis bearbeiten (bei mehreren eine Auswahl)
        val fakten = t.fakten.mapNotNull { ref -> faktAus(b, ref.record, ref.fakt)?.let { ref to it } }
        if (darfBearbeiten && fakten.isNotEmpty()) {
            var offen by remember { mutableStateOf(false) }
            fun oeffnen(ref: FaktRef, f: FactJson) {
                val familie = ref.record in b.families
                onBearbeiten(Bearbeitung(f, ref.record, if (familie) xref ?: ref.record else ref.record, familie))
            }
            Box {
                IconButton(onClick = { if (fakten.size == 1) fakten.single().let { (r, f) -> oeffnen(r, f) } else offen = true }, modifier = Modifier.zielGroesse(32.dp)) {
                    Icon(Icons.Default.Edit, stringResource(Res.string.desk_check_edit), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
                    fakten.forEach { (ref, f) ->
                        val wer = b.person(ref.record)?.name ?: b.families[ref.record]?.let { fam -> listOfNotNull(b.person(fam.husband)?.name, b.person(fam.wife)?.name).joinToString(" ⚭ ") }.orEmpty()
                        DropdownMenuItem(text = { Text("${f.label.ifBlank { f.tag }}  ${f.date?.text.orEmpty()}  ·  $wer") }, onClick = { offen = false; oeffnen(ref, f) })
                    }
                }
            }
        } else Spacer(Modifier.zielGroesse(32.dp))
        // Zwei Pfeile: die beiden Personen eines Dubletten-Treffers zusammenfuehren (nur Verwalter, ab API-Stufe 29)
        val paar = if (onZusammenfuehren != null && t.regel in de.bgghome.webtrees.nativ.data.DUBLETTEN_REGELN) de.bgghome.webtrees.nativ.data.paarAus(t) else null
        if (paar != null) Tipp(stringResource(Res.string.desk_merge_do)) {
            IconButton(onClick = { onZusammenfuehren!!(paar) }, modifier = Modifier.zielGroesse(32.dp)) {
                Icon(de.bgghome.webtrees.nativ.ui.MergeIcon, stringResource(Res.string.desk_merge_do), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (onZusammenfuehren != null) Spacer(Modifier.zielGroesse(32.dp))
        // Aufgabe: den Treffer als Forschungsaufgabe an die Person haengen (ab API-Stufe 30, mit Bearbeitungsrecht)
        if (onAufgabe != null && xref != null) Tipp(stringResource(Res.string.desk_task_tip)) {
            IconButton(onClick = { onAufgabe(AufgabeZiel(xref, p?.name ?: xref, vorgabe = Texte.t(Res.string.desk_task_from_check, t.regel, t.text))) }, modifier = Modifier.zielGroesse(32.dp)) {
                Icon(de.bgghome.webtrees.nativ.ui.TaskIcon, stringResource(Res.string.desk_task_tip), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Haken: als geprueft abhaken (oder wieder oeffnen)
        IconButton(onClick = onAbhaken, modifier = Modifier.zielGroesse(32.dp)) {
            Icon(Icons.Default.Check, stringResource(if (abgehakt) Res.string.desk_check_untick else Res.string.desk_check_tick), Modifier.size(18.dp),
                tint = if (abgehakt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
    }
}
