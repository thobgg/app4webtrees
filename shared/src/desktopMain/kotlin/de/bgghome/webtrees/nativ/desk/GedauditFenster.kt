package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.meldung
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import de.bgghome.webtrees.nativ.api.IndividualDetail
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TreeExport
import de.bgghome.webtrees.nativ.data.DesktopAblage
import de.bgghome.webtrees.nativ.data.paarAus
import de.bgghome.webtrees.nativ.gedcom.GedcomBefund
import de.bgghome.webtrees.nativ.gedcom.GedcomDatei
import de.bgghome.webtrees.nativ.gedcom.GedcomLeser
import de.bgghome.webtrees.nativ.pruefung.DateiBefund
import de.bgghome.webtrees.nativ.pruefung.Abhakliste
import de.bgghome.webtrees.nativ.pruefung.PruefErgebnis
import de.bgghome.webtrees.nativ.pruefung.PruefOptionen
import de.bgghome.webtrees.nativ.pruefung.PruefTexte
import de.bgghome.webtrees.nativ.pruefung.RegelGruppe
import de.bgghome.webtrees.nativ.pruefung.Regelkatalog
import de.bgghome.webtrees.nativ.pruefung.Schwere
import de.bgghome.webtrees.nativ.pruefung.Treffer
import de.bgghome.webtrees.nativ.pruefung.Voreinstellung
import de.bgghome.webtrees.nativ.pruefung.pruefen
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.LocalAppName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/*
 * gedaudit (13.10.2026): die Plausibilitaetspruefung von wtWin als eigenes Programm fuer eine GEDCOM-Datei, ohne
 * webtrees. Derselbe Regelkatalog, dieselben Bausteine (Regelliste, Voreinstellungen, Abhakliste, Druck); statt
 * Personenblatt und Bearbeiten gibt es unter den Treffern eine Karte der Person mit ihren Ereignissen und Familien.
 * Die Datei wird nur gelesen (GedcomLeser) und in die Form des Server-Exports gebracht, nichts wird geschrieben.
 */

/** Einstellungen von gedaudit: eigene Ablage, zuletzt geoeffnete Dateien. */
object GedauditAblage {
    val prefs = DesktopAblage("gedaudit")
    fun zuletzt(): List<File> = prefs.getString("zuletzt", null)?.split('\n')?.filter { it.isNotBlank() }?.map(::File).orEmpty()
    fun merken(f: File) = prefs.putString("zuletzt", (listOf(f.absolutePath) + zuletzt().map { it.absolutePath }).distinct().take(8).joinToString("\n"))
    fun vergessen(f: File) = prefs.putString("zuletzt", zuletzt().map { it.absolutePath }.filter { it != f.absolutePath }.joinToString("\n"))
}

/** Die Person des gewaehlten Treffers, fuer Strg+C im Hauptfenster (Issue #14, wie in wtWin). */
object GedauditAuswahl {
    var detail: IndividualDetail? = null
}

/** Strg+C ausserhalb von Eingabefeldern: Personentext der gewaehlten Person in die Zwischenablage (onKeyEvent des Fensters). */
fun gedauditKopierTaste(e: KeyEvent): Boolean {
    if (e.type != KeyEventType.KeyDown || e.key != Key.C) return false
    if (!(e.isCtrlPressed || e.isMetaPressed) || e.isShiftPressed || e.isAltPressed) return false
    val d = GedauditAuswahl.detail ?: return false
    personentextKopieren(d)
    return true
}

/** Hilfe von gedaudit: das eigene Kapitel und das der Pruefung. */
fun gedauditHilfeEinrichten() { HilfeTexte.REIHENFOLGE = listOf("gedaudit", "pruefung") }

class GeladeneDatei(val datei: File, val baum: TreeExport, val befund: GedcomBefund, val gedcom: GedcomDatei, val form: DateiBefund)

/**
 * Baum, unter dem die Haken liegen (Issue #1): Programm aus "1 SOUR" und Name aus "1 FILE" im Kopf, ohne FILE
 * (GEDCOM 7, manche Programme) der Dateiname. Ordner, Endung und Zusaetze von Kopien und Sicherungen
 * ("MyTree (2).ged", "MyTree_2026-10-08.ged") zaehlen nicht, damit die Haken beim naechsten Export bleiben.
 */
internal fun abhakSchluesselDatei(kopfDatei: String?, kopfQuelle: String?, dateiname: String): String {
    val name = (kopfDatei?.takeIf { it.isNotBlank() } ?: dateiname).substringAfterLast('/').substringAfterLast('\\')
    var kern = name.trim().replace(ENDUNG, "")
    while (true) { val k = kern.replace(KOPIE, "").replace(DATUM, ""); if (k == kern || k.isBlank()) break; kern = k }
    return "gedaudit|${kopfQuelle?.trim().orEmpty()}|${kern.lowercase()}"
}
private val ENDUNG = Regex("""\.(ged|gedcom)$""", RegexOption.IGNORE_CASE)
private val KOPIE = Regex("""\s*\(\d+\)$""")
private val DATUM = Regex("""[\s_-]+\d{4}-?\d{2}-?\d{2}([\s_T-]*\d{2}[-.:h]?\d{2}([-.:]?\d{2})?)?$""")

internal fun gedcomDateiWaehlen(titel: String): File? {
    val dialog = FileDialog(null as Frame?, titel, FileDialog.LOAD).apply {
        setFilenameFilter { _, name -> name.endsWith(".ged", true) || name.endsWith(".gedcom", true) }
        isVisible = true
    }
    val name = dialog.file ?: return null
    return File(dialog.directory, name)
}

/** wtWin, Extras > GEDCOM-Datei pruefen: das Fenster von gedaudit fuer eine Datei, unabhaengig vom Stammbaum (auch GEDCOM 7). */
@Composable
fun GedcomPruefenFenster(onClose: () -> Unit) {
    Window(onCloseRequest = onClose, title = stringResource(Res.string.desk_tool_gedcom_check).removeSuffix(" …"),
        state = arbeitsfenster("fenster_gedcom_pruefen", 1240, 860), onKeyEvent = ::gedauditKopierTaste) {
        DeskTheme { GedauditFenster(this, null, onQuit = onClose, inWtWin = true) }
    }
}

/**
 * [fenster] null: ohne Menueleiste, fuer Bilder ohne Bildschirm (GedauditBildErzeugen); [vorgabeTreffer] waehlt dann den ersten Treffer.
 * [inWtWin]: Fenster in wtWin (Extras > GEDCOM-Datei pruefen); Schliessen statt Beenden, Sprache, Erscheinungsbild und Ueber kommen von wtWin.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GedauditFenster(fenster: FrameWindowScope?, startDatei: File?, onQuit: () -> Unit, vorgabeTreffer: Boolean = false, inWtWin: Boolean = false) {
    // Meta-Suche aus Treffern und Personenkarte: der Dialog erscheint in diesem Fenster, nicht im Hauptfenster von wtWin
    val metaWahl = remember { MetaSucheWahl() }
    androidx.compose.runtime.CompositionLocalProvider(LocalMetaSuche provides metaWahl) {
        GedauditFensterInhalt(fenster, startDatei, onQuit, vorgabeTreffer, inWtWin)
        MetaSucheDialog(metaWahl)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GedauditFensterInhalt(fenster: FrameWindowScope?, startDatei: File?, onQuit: () -> Unit, vorgabeTreffer: Boolean, inWtWin: Boolean) {
    val appName = LocalAppName.current
    val wahl = remember { PruefWahl(GedauditAblage.prefs) }
    val ablage = remember { AbhakAblage("gedaudit") }
    var datei by remember { mutableStateOf(startDatei) }
    var neu by remember { mutableIntStateOf(0) }
    var aus by remember { mutableStateOf(wahl.aus()) }
    var grenzwerte by remember { mutableStateOf(wahl.grenzwerte()) }
    var schwere by remember { mutableStateOf(wahl.schwere()) }
    var schaetzen by remember { mutableStateOf(wahl.schaetzen) }
    var nurTreffer by remember { mutableStateOf(wahl.nurTreffer) }
    var voreinstellung by remember { mutableStateOf(wahl.voreinstellung) }
    var gewaehlt by remember { mutableStateOf<String?>(null) }
    var treffer by remember { mutableStateOf<Treffer?>(null) }
    var aufbau by remember { mutableStateOf(false) }
    /** Version, als die geprueft wird: null = wie im Kopf angegeben, sonst "5.5.1" oder "7.0". */
    var pruefenAls by remember { mutableStateOf<String?>(null) }
    var vergleich by remember { mutableStateOf(false) }
    var abhak by remember { mutableStateOf(ablage.laden()) }
    var zeigeAbgehakt by remember { mutableStateOf(false) }
    var ueber by remember { mutableStateOf(false) }
    var zuletzt by remember { mutableStateOf(GedauditAblage.zuletzt()) }
    fun schwereVon(id: String) = schwere[id] ?: Regelkatalog.nachId.getValue(id).schwere
    fun eigene() { voreinstellung = "eigene"; wahl.voreinstellung = "eigene" }
    fun oeffnen(f: File) { datei = f; treffer = null; gewaehlt = null; GedauditAblage.merken(f); zuletzt = GedauditAblage.zuletzt() }
    fun waehlen() { gedcomDateiWaehlen(Texte.t(Res.string.ga_open))?.let(::oeffnen) }

    val geladen by produceState<Result<GeladeneDatei>?>(null, datei, neu, pruefenAls) {
        value = null
        val f = datei ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d = GedcomLeser.lesen(f)
                val (baum, form) = GedcomLeser.auswerten(d, stand = f.lastModified(), dateiname = f.name, pruefenAls = pruefenAls)
                GeladeneDatei(f, baum, d.befund, d, form)
            }
        }
    }
    val baum = geladen?.getOrNull()?.baum
    val baumTitel = datei?.name.orEmpty()
    val kopf = geladen?.getOrNull()?.gedcom?.kopf
    val baumSchluessel = abhakSchluesselDatei(kopf?.wert("FILE"), kopf?.wert("SOUR"), datei?.name.orEmpty())
    val abgehakt = abhak.fuer(baumSchluessel)
    val ergebnis by produceState<PruefErgebnis?>(null, baum, aus, grenzwerte, schaetzen) {
        val b = baum ?: run { value = null; return@produceState }
        value = withContext(Dispatchers.Default) { pruefen(b, PruefOptionen(grenzwerte, aus, schaetzen, texte = PruefTexte.ausRessourcen(Sprache.aktiv), datei = geladen?.getOrNull()?.form)) }
    }
    LaunchedEffect(aus) { wahl.aus(aus) }
    LaunchedEffect(geladen) { geladen?.exceptionOrNull()?.let { datei?.let(GedauditAblage::vergessen); zuletzt = GedauditAblage.zuletzt() } }
    // Haken aus gedaudit bis 0.6 (Schluessel war der Pfad der Datei) einmal auf den neuen Schluessel umziehen
    LaunchedEffect(geladen) {
        val g = geladen?.getOrNull() ?: return@LaunchedEffect
        val neu = abhak.uebernehmen("gedaudit|" + g.datei.absolutePath, baumSchluessel)
        if (neu !== abhak) { abhak = neu; ablage.sichern(neu) }
    }

    fun abhaken(t: Treffer) { abhak = abhak.umschalten(baumSchluessel, t, java.time.LocalDate.now().toString()); ablage.sichern(abhak) }
    fun voreinstellungSetzen(v: Voreinstellung) {
        aus = v.aus; grenzwerte = v.grenzwerte; schwere = v.schwere; schaetzen = v.schaetzen; voreinstellung = v.id
        wahl.grenzwerte(v.grenzwerte); wahl.schwere(v.schwere); wahl.schaetzen = v.schaetzen; wahl.voreinstellung = v.id
    }
    val e = ergebnis
    val bereit = e != null && baum != null
    fun doc() = listenPdf(pruefZeilen(e!!, baum!!, baumTitel, grenzwerte, schwere, abgehakt), appName, baumTitel)
    val druckTitel = Texte.t(Res.string.desk_check_title, baumTitel)

    if (vorgabeTreffer && treffer == null) ergebnis?.treffer?.values?.flatten()?.firstOrNull { it.person != null }?.let { treffer = it }
    fenster?.MenuBar {
        Menu(stringResource(Res.string.desk_menu_file)) {
            Item(stringResource(Res.string.ga_open), shortcut = KeyShortcut(Key.O, ctrl = true), onClick = ::waehlen)
            if (zuletzt.isNotEmpty()) Menu(stringResource(Res.string.ga_recent)) {
                zuletzt.forEach { f -> Item(f.name + "  –  " + f.parent.orEmpty(), onClick = { oeffnen(f) }) }
            }
            Item(stringResource(Res.string.ga_reload), enabled = datei != null, shortcut = KeyShortcut(Key.F5), onClick = { neu++ })
            Item(stringResource(Res.string.ga_compare_menu), enabled = baum != null, shortcut = KeyShortcut(Key.D, ctrl = true), onClick = { vergleich = true })
            Separator()
            Item(stringResource(Res.string.desk_print), enabled = bereit, shortcut = KeyShortcut(Key.P, ctrl = true), onClick = { drucken(doc(), druckTitel) })
            Item(stringResource(Res.string.desk_save_pdf), enabled = bereit, onClick = { alsPdf(doc(), druckTitel) })
            Item(stringResource(Res.string.desk_save_csv), enabled = bereit, onClick = { alsCsv(pruefTabelle(e!!, baum!!, schwere, abgehakt), druckTitel) })
            Separator()
            if (inWtWin) Item(stringResource(Res.string.action_close), shortcut = KeyShortcut(Key.W, ctrl = true), onClick = onQuit)
            else Item(stringResource(Res.string.desk_quit), shortcut = KeyShortcut(Key.Q, ctrl = true), onClick = onQuit)
        }
        Menu(stringResource(Res.string.desk_menu_view)) {
            Item(stringResource(Res.string.ga_structure_menu), enabled = baum != null, shortcut = KeyShortcut(Key.F6), onClick = { aufbau = true })
            if (!inWtWin) Separator()
            if (!inWtWin) Menu(stringResource(Res.string.ga_menu_language)) {
                RadioButtonItem(stringResource(Res.string.ga_menu_system), selected = Sprache.wahl.value == null, onClick = { Sprache.setzen(null) })
                Sprache.ALLE.forEach { (code, name) -> RadioButtonItem(name, selected = Sprache.wahl.value == code, onClick = { Sprache.setzen(code) }) }
            }
        }
        Menu(stringResource(Res.string.desk_menu_help)) {
            Item(stringResource(Res.string.desk_help), shortcut = KeyShortcut(Key.F1), onClick = { Hilfe.oeffnen(if (inWtWin) "pruefung" else "gedaudit") })
            if (!inWtWin) Item(stringResource(Res.string.desk_about, appName), onClick = { ueber = true })
        }
    }

    // Grund cremefarben; Regeln, Treffer und Person auf weissen Karten mit Schatten
    val farben = MaterialTheme.colorScheme
    val karte = RoundedCornerShape(6.dp)
    Box(Modifier.fillMaxSize().background(treeColors.canvas ?: farben.background)) {
        when {
            datei == null -> Startseite(zuletzt, onOeffnen = ::waehlen, onDatei = ::oeffnen)
            geladen == null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(); Text(stringResource(Res.string.ga_loading), Modifier.padding(top = 8.dp))
            }
            geladen?.isFailure == true -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.ga_read_error, meldung(geladen?.exceptionOrNull())), color = MaterialTheme.colorScheme.error)
                Knopf(stringResource(Res.string.ga_open), true, onClick = ::waehlen)
            }
            else -> Row(Modifier.fillMaxSize().padding(12.dp)) {
                val b = baum!!
                // ── Einstellungen und Regeln ──
                val pruefBreite = rememberBreite("ga_liste", 470f)
                Column(Modifier.width(pruefBreite.value.dp).fillMaxHeight().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Einstellung(stringResource(Res.string.desk_check_preset), stringResource(Res.string.tipp_preset)) {
                            val namen = Voreinstellung.alle.associate { it.id to PruefTexte.nameText(it) } + ("eigene" to stringResource(Res.string.desk_check_preset_own))
                            Auswahl(namen[voreinstellung] ?: namen.getValue("eigene"), Voreinstellung.alle.map { namen.getValue(it.id) }) { w ->
                                Voreinstellung.alle.firstOrNull { namen[it.id] == w }?.let(::voreinstellungSetzen)
                            }
                        }
                        Haken(stringResource(Res.string.desk_check_estimate), schaetzen, stringResource(Res.string.tipp_estimate)) { schaetzen = it; wahl.schaetzen = it; eigene() }
                        Haken(stringResource(Res.string.desk_check_only_hits), nurTreffer, stringResource(Res.string.tipp_only_hits)) { nurTreffer = it; wahl.nurTreffer = it }
                        // GEDCOM-Version: wie im Kopf angegeben oder erzwungen (Regeln 620-624 haengen davon ab)
                        Einstellung(stringResource(Res.string.ga_check_as)) {
                            val angabe = geladen?.getOrNull()?.gedcom?.versionAngabe
                            val auto = stringResource(Res.string.ga_version_auto, angabe?.let { "GEDCOM $it" } ?: stringResource(Res.string.ga_version_none))
                            val werte = listOf(auto, "GEDCOM 5.5.1", "GEDCOM 7.0")
                            Auswahl(when (pruefenAls) { "5.5.1" -> werte[1]; "7.0" -> werte[2]; else -> auto }, werte) { w ->
                                pruefenAls = when (w) { werte[1] -> "5.5.1"; werte[2] -> "7.0"; else -> null }
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    val liste = rememberLazyListState()
                    Box(Modifier.weight(1f)) {
                        LazyColumn(Modifier.fillMaxSize().padding(vertical = 6.dp), state = liste) {
                            item {
                                val alle = e?.treffer?.values?.sumOf { l -> l.count { it.schluessel !in abgehakt } }
                                RegelZeile(null, stringResource(Res.string.desk_check_all), alle, false, gewaehlt == null, true, onHaken = null) { gewaehlt = null }
                            }
                            val offen: ((String) -> Int)? = e?.let { erg -> { id: String -> if (id in aus) 0 else erg.treffer[id]?.count { it.schluessel !in abgehakt } ?: 0 } }
                            RegelGruppe.entries.forEach { g ->
                                val regeln = regelnDerListe(g, nurTreffer, gewaehlt, offen)
                                if (regeln.isNotEmpty()) item(key = g.name) { Spacer(Modifier.height(8.dp)); de.bgghome.webtrees.deskui.Abschnitt(stringResource(gruppenName(g)), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 2.dp)) }
                                itemsIndexed(regeln, key = { _, it -> it.id }) { nummer, r ->
                                    val an = r.id !in aus
                                    val zahl = if (an) e?.treffer?.get(r.id)?.count { it.schluessel !in abgehakt } else null
                                    RegelZeile(r, PruefTexte.frageText(r), zahl, schwereVon(r.id) == Schwere.Fehler, gewaehlt == r.id, an, nummer = nummer,
                                        onHaken = { aus = if (it) aus - r.id else aus + r.id; eigene() }) { gewaehlt = r.id }
                                    if (gewaehlt == r.id) RegelEinstellung(r, grenzwerte[r.id], schwereVon(r.id),
                                        onWert = { w -> grenzwerte = if (w == null) grenzwerte - r.id else grenzwerte + (r.id to w); wahl.grenzwerte(grenzwerte); eigene() },
                                        onSchwere = { s -> schwere = if (s == r.schwere) schwere - r.id else schwere + (r.id to s); wahl.schwere(schwere); eigene() })
                                }
                            }
                        }
                        ListenLeiste(liste)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(stringResource(Res.string.ga_hint), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            Knopf(stringResource(Res.string.desk_check_ticks_export), abhak.anzahl(baumSchluessel) > 0, stringResource(Res.string.tipp_ticks_export)) {
                                dateiWaehlen(Texte.t(Res.string.desk_check_ticks_export), true, "pruefung-abgehakt.json")?.let { runCatching { it.writeText(abhak.alsJson()) } }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            Knopf(stringResource(Res.string.desk_check_ticks_import), true, stringResource(Res.string.tipp_ticks_import)) {
                                dateiWaehlen(Texte.t(Res.string.desk_check_ticks_import), false)?.let { f ->
                                    runCatching { Abhakliste.dateiAusJson(f.readText()) }.getOrNull()?.let { abhak = abhak.zusammenfuehren(it); ablage.sichern(abhak) }
                                }
                            }
                        }
                    }
                }
                Trenner(pruefBreite, "ga_liste", 300f, 900f)

                // ── Treffer und Person ──
                Column(Modifier.weight(1f).fillMaxHeight().padding(start = 5.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val r = gewaehlt?.let { Regelkatalog.nachId[it] }
                    Text(r?.let { "${it.id}  ${PruefTexte.frageText(it)}" } ?: stringResource(Res.string.desk_check_title, baumTitel),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val befund = geladen?.getOrNull()?.befund
                        val zeile = if (e != null) {
                            val offen = e.treffer.mapValues { (_, l) -> l.count { it.schluessel !in abgehakt } }
                            val fehler = offen.filterKeys { schwereVon(it) == Schwere.Fehler }.values.sum()
                            stringResource(Res.string.desk_check_summary, offen.values.sum(), fehler) + "  ·  "
                        } else ""
                        Text(zeile + stringResource(Res.string.ga_file_info, b.individuals.size, b.families.size, befund?.let { stringResource(Res.string.ga_charset, it.zeichensatz) }.orEmpty()) + (geladen?.getOrNull()?.form?.version?.let { "  ·  GEDCOM $it" } ?: ""),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val zahlAbgehakt = (e?.anzahl ?: 0) - (e?.treffer?.values?.sumOf { l -> l.count { it.schluessel !in abgehakt } } ?: 0)
                        if (zahlAbgehakt > 0) Haken(stringResource(Res.string.desk_check_show_ticked, zahlAbgehakt), zeigeAbgehakt) { zeigeAbgehakt = it }
                    }
                    val personHoehe = rememberBreite("ga_person", 260f)
                    Box(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                        when {
                            e == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            else -> {
                                val alle = if (r == null) e.treffer.values.flatten() else e.treffer[r.id].orEmpty()
                                val zeilen = if (zeigeAbgehakt) alle else alle.filter { it.schluessel !in abgehakt }
                                if (zeilen.isEmpty()) Text(stringResource(if (r != null && r.id in aus) Res.string.desk_check_off else Res.string.desk_check_none),
                                    Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else {
                                    val trefferListe = rememberLazyListState()
                                    LazyColumn(Modifier.fillMaxSize(), state = trefferListe) {
                                        itemsIndexed(zeilen) { nummer, t ->
                                            TrefferZeileDatei(t, b, r == null, schwereVon(t.regel), t.schluessel in abgehakt, aktiv = t === treffer,
                                                onClick = { treffer = t }, onAbhaken = { abhaken(t) }, nummer = nummer)
                                        }
                                    }
                                    ListenLeiste(trefferListe)
                                }
                            }
                        }
                    }
                    TrennerWaagrecht(personHoehe, "ga_person", 120f, 600f, unten = true)
                    Box(Modifier.height(personHoehe.value.dp).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte).padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                        // Die Person des Treffers und, bei Paaren (Dubletten, Eltern und Kind, Partner), die zweite daneben
                        val erste = treffer?.let { trefferPerson(it, b) }
                        val zweite = treffer?.let { t -> paarAus(t)?.geht ?: t.fakten.map { it.record }.firstOrNull { it != erste && it in b.individuals } }
                        GedauditAuswahl.detail = erste?.let { b.detail(it) }
                        if (zweite == null || erste == null) PersonKarte(b, erste)
                        else Row(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxHeight()) { PersonKarte(b, erste) }
                            VerticalDivider(Modifier.padding(horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            Box(Modifier.weight(1f).fillMaxHeight()) { PersonKarte(b, zweite) }
                        }
                    }
                    // Knoepfe in natuerlicher Breite, einzeilig; bei schmalem Fenster in die naechste Zeile
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.ga_open), ::waehlen, Modifier.align(Alignment.CenterVertically))
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.ga_reload), { neu++ }, Modifier.align(Alignment.CenterVertically))
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_print), { drucken(doc(), druckTitel) }, aktiv = bereit, symbol = Symbole.bild("drucken"))
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_pdf), { alsPdf(doc(), druckTitel) }, aktiv = bereit, symbol = Symbole.bild("speichern"))
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_csv), { alsCsv(pruefTabelle(e!!, baum!!, schwere, abgehakt), druckTitel) }, aktiv = bereit, symbol = Symbole.bild("speichern"))
                    }
                }
            }
        }
    }
    HilfeFenster()
    if (ueber) GedauditUeber(appName) { ueber = false }
    if (aufbau) geladen?.getOrNull()?.let { g -> AufbauFenster(g.gedcom, g.datei.name, g.form.version == "7.0") { aufbau = false } }
    if (vergleich) geladen?.getOrNull()?.let { g -> VergleichFenster(g) { vergleich = false } }
}

@Composable
private fun Startseite(zuletzt: List<File>, onOeffnen: () -> Unit, onDatei: (File) -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Markenkopf(mitClaim = false, groesse = 36)
        Text(stringResource(Res.string.ga_welcome, LocalAppName.current), Modifier.padding(top = 20.dp).widthIn(max = 560.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.padding(top = 20.dp).width(280.dp)) { Knopf(stringResource(Res.string.ga_open), true, onClick = onOeffnen) }
        if (zuletzt.isNotEmpty()) {
            Text(stringResource(Res.string.ga_recent), Modifier.padding(top = 28.dp, bottom = 6.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            zuletzt.forEach { f ->
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().fokusRahmen().clickable { onDatei(f) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(f.parent.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun TrefferZeileDatei(t: Treffer, b: TreeExport, mitRegel: Boolean, schwere: Schwere, abgehakt: Boolean, aktiv: Boolean, onClick: () -> Unit, onAbhaken: () -> Unit, nummer: Int = 0) {
    val xref = trefferPerson(t, b)
    val p = b.person(xref)
    val blass = if (abgehakt) 0.45f else 1f
    val kopierText = stringResource(Res.string.desk_copy_text)
    val metaText = stringResource(Res.string.desk_meta_menu)
    val meta = LocalMetaSuche.current
    // gestreift, der gewaehlte Treffer voll in Akzentfarbe mit heller Schrift
    val farben = MaterialTheme.colorScheme
    val schrift = (if (aktiv) farben.onPrimary else farben.onSurface).copy(alpha = blass)
    val zweit = (if (aktiv) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant).copy(alpha = blass)
    ContextMenuArea(items = { listOfNotNull(xref?.let { x -> ContextMenuItem(kopierText) { b.detail(x)?.let(::personentextKopieren) } },
        xref?.let { x -> ContextMenuItem(metaText) { b.detail(x)?.let(meta::fuer) } }) }) {
    Row(
        Modifier.fillMaxWidth().background(if (aktiv) farben.primary else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
            .fokusRahmen().clickable(onClick = onClick).padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Punkt in der Geschlechtsfarbe; ohne Person (Familie) bleibt der Platz frei
        val bf = treeColors
        if (p != null) Box(Modifier.size(11.dp).background(bf.fillForSex(p.sex) ?: bf.forSex(p.sex), CircleShape).border(1.dp, bf.forSex(p.sex), CircleShape))
        else Spacer(Modifier.width(11.dp))
        Spacer(Modifier.width(8.dp))
        if (mitRegel) Text(t.regel, Modifier.width(40.dp), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            color = if (aktiv) schrift else (if (schwere == Schwere.Fehler) MaterialTheme.colorScheme.error else WARN_FARBE).copy(alpha = blass))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p?.let(::registerName) ?: t.familie.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                    color = schrift, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                p?.lifespan?.takeIf(String::isNotBlank)?.let { Text("  ($it)", style = MaterialTheme.typography.bodySmall, color = zweit) }
                Text("  " + listOfNotNull(xref, t.familie).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = zweit)
            }
            Text(t.text, style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onAbhaken, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Check, stringResource(if (abgehakt) Res.string.desk_check_untick else Res.string.desk_check_tick), Modifier.size(18.dp),
                tint = if (aktiv) farben.onPrimary.copy(alpha = if (abgehakt) 1f else 0.6f) else if (abgehakt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
    }
    }
}

/** Die Person zum gewaehlten Treffer: Ereignisse, Eltern, Partner und Kinder - aus der Datei, ohne Server. */
@Composable
internal fun PersonKarte(b: TreeExport, xref: String?) {
    val d = xref?.let { b.detail(it) }
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(Res.string.ga_no_person), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        return
    }
    val rollen = rememberScrollState()
    val zeileKopieren = stringResource(Res.string.desk_copy_row); val textKopieren = stringResource(Res.string.desk_copy_text)
    val metaText = stringResource(Res.string.desk_meta_menu)
    val meta = LocalMetaSuche.current
    val godparentText = stringResource(Res.string.desk_gl_godparents); val witnessText = stringResource(Res.string.desk_gl_witnesses)
    val adresseText = stringResource(Res.string.desk_detail_address)
    Box(Modifier.fillMaxSize()) {
        SelectionContainer { Column(Modifier.fillMaxSize().verticalScroll(rollen).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d.person.name.ifBlank { "?" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                d.person.lifespan.takeIf(String::isNotBlank)?.let { Text("  ($it)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("  ${d.person.xref}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Ueberschrift(stringResource(Res.string.ga_person_facts))
            d.facts.filter { it.tag != "NAME" }.forEach { f ->
                val zeile = listOfNotNull(f.label.ifBlank { f.tag }, f.date?.text?.takeIf(String::isNotBlank), f.place?.name?.takeIf(String::isNotBlank), f.value.takeIf(String::isNotBlank)).joinToString("  ")
                ContextMenuArea(items = { listOf(ContextMenuItem(zeileKopieren) { inZwischenablage(zeile) }, ContextMenuItem(textKopieren) { personentextKopieren(d) }, ContextMenuItem(metaText) { meta.fuer(d) }) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.label.ifBlank { f.tag }, Modifier.width(110.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.date?.text.orEmpty(), Modifier.width(150.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(f.place?.name?.takeIf(String::isNotBlank), f.value.takeIf(String::isNotBlank)).joinToString(" · "), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (f.sources.isNotEmpty()) Text(if (f.sources.size == 1) stringResource(Res.string.ga_person_source_one) else stringResource(Res.string.ga_person_sources, f.sources.size), Modifier.width(84.dp).padding(start = 6.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
                }
                // Darunter eingerueckt: Paten und Zeugen, Adresse und die GEDCOM-L-Angaben am Ort und an der Adresse
                val beteiligte = f.associates.map { a -> (a.label.ifBlank { a.rela }.takeIf(String::isNotBlank)?.let { "$it: " } ?: "") + (a.name ?: a.xref) } +
                    f.freeAssociates.map { a -> (if (a.role == "witness") witnessText else godparentText) + ": " + a.text }
                val zusatz = beteiligte + listOfNotNull(f.address?.takeIf(String::isNotBlank)?.let { adresseText + ": " + it.replace('\n', ' ') }) +
                    f.extras.map { z -> gedcomLLabel(z.tag) + ": " + gedcomLWert(z.value, z.date) }
                zusatz.forEach { Text(it, Modifier.padding(start = 110.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            if (d.parentFamilies.isNotEmpty()) {
                Ueberschrift(stringResource(Res.string.ga_person_parents))
                d.parentFamilies.forEach { fam -> Text(listOfNotNull(fam.husband, fam.wife).joinToString(" ⚭ ") { personText(it) } + "  (${fam.xref})", style = MaterialTheme.typography.bodySmall) }
            }
            if (d.spouseFamilies.isNotEmpty()) {
                Ueberschrift(stringResource(Res.string.ga_person_families))
                d.spouseFamilies.forEach { fam ->
                    Text("⚭ " + (fam.spouse?.let(::personText) ?: "?") + (fam.marriage?.date?.text?.takeIf(String::isNotBlank)?.let { "  $it" } ?: "") + "  (${fam.xref})",
                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    fam.children.forEach { k -> Text("     " + personText(k), style = MaterialTheme.typography.bodySmall) }
                }
            }
        } }
        SenkrechteLeiste(rollen)
    }
}

internal fun personText(p: Person) = p.name.ifBlank { "?" } + p.lifespan.takeIf(String::isNotBlank)?.let { " ($it)" }.orEmpty() + "  ${p.xref}"

@Composable
private fun Ueberschrift(text: String) = de.bgghome.webtrees.deskui.Abschnitt(text, Modifier.padding(top = 6.dp, bottom = 2.dp))

@Composable
private fun GedauditUeber(appName: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Markenkopf(appName, mitClaim = false, groesse = 26) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val version = (System.getProperty("gedaudit.versionName") ?: "dev") + (System.getProperty("gedaudit.build")?.let { ".$it" } ?: "")
                Text(stringResource(Res.string.ga_about_text, appName, version))
                Text(stringResource(Res.string.app_author), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(Res.string.ga_about_unofficial), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close), haupt = true) },
    )
}
