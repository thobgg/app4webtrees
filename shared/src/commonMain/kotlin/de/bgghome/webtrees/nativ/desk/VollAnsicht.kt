package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.addUnlinked
import de.bgghome.webtrees.nativ.ui.placeSuggestions
import de.bgghome.webtrees.nativ.ui.startPersonSupported
import de.bgghome.webtrees.nativ.ui.RelativeTarget
import de.bgghome.webtrees.nativ.ui.RelativeDialog
import androidx.compose.foundation.layout.BoxWithConstraints
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.requestAddRelative
import androidx.compose.material.icons.filled.MoreVert
import de.bgghome.webtrees.nativ.ui.tasksSupported
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import de.bgghome.webtrees.nativ.ui.LocalAppName
import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import de.bgghome.webtrees.deskui.Umschalter
import de.bgghome.webtrees.deskui.Flaeche
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.Knopf
import de.bgghome.webtrees.deskui.Ui
import de.bgghome.webtrees.deskui.UiText
import de.bgghome.webtrees.nativ.api.API_SOURCES
import de.bgghome.webtrees.nativ.api.MediaJson
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import de.bgghome.webtrees.nativ.ui.HauptBetrachter
import de.bgghome.webtrees.nativ.ui.PdfViewer
import de.bgghome.webtrees.nativ.ui.closePdf
import de.bgghome.webtrees.nativ.ui.closeViewer
import de.bgghome.webtrees.nativ.ui.openMediaViewer
import de.bgghome.webtrees.nativ.ui.openPdf
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.ViewerSource
import de.bgghome.webtrees.nativ.ui.fundstelleFesthalten
import de.bgghome.webtrees.nativ.ui.select
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Die vollstaendige Ansicht am grossen Tablet: das Hauptfenster der PC-Oberflaeche mit seinen Aufbauten und das
 * Personenblatt. Ein Scan oder Foto aus dem Blatt erscheint daneben statt darueber - so bleibt die Vorlage beim Abschreiben sichtbar.
 */

/** Was ueber dem Hauptfenster offen ist - am PC eigene Fenster, am Tablet Seiten in der Reihenfolge des Oeffnens. */
private sealed interface Seite {
    data object Blatt : Seite
    data class Quellen(val start: String) : Seite
    data class Orte(val start: String) : Seite
    data object Suche : Seite
    data class Tabelle(val auswahl: Set<String>?) : Seite
    data object Aufgaben : Seite
    data object Aenderungen : Seite
    data object Merkliste : Seite
    data object Pruefung : Seite
    data class Zusammen(val start: String) : Seite
    data object Datumsrechner : Seite
    data object Kirchenjahr : Seite
    data class Listen(val art: ListenArt) : Seite
    data object Dna : Seite
    data object Archiv : Seite
}

// Die offenen Seiten ueberstehen das Drehen des Tablets als kurze Texte: Art und, wo noetig, der Start
private fun Seite.alsText(): String? = when (this) {
    Seite.Blatt -> "Blatt"
    is Seite.Quellen -> "Quellen|$start"
    is Seite.Orte -> "Orte|$start"
    Seite.Suche -> "Suche"
    // eine sehr lange Vorauswahl gehoert nicht in den gesicherten Zustand - die Tabelle bleibt dann zu
    is Seite.Tabelle -> if (auswahl == null) "Tabelle" else if (auswahl.size <= 400) "Tabelle|" + auswahl.joinToString(",") else null
    Seite.Aufgaben -> "Aufgaben"
    Seite.Aenderungen -> "Aenderungen"
    Seite.Merkliste -> "Merkliste"
    Seite.Pruefung -> "Pruefung"
    is Seite.Zusammen -> "Zusammen|$start"
    Seite.Datumsrechner -> "Datumsrechner"
    Seite.Kirchenjahr -> "Kirchenjahr"
    is Seite.Listen -> "Listen|${art.name}"
    Seite.Dna -> "Dna"
    Seite.Archiv -> "Archiv"
}

private fun seiteAus(text: String): Seite? {
    val art = text.substringBefore('|')
    val rest = text.substringAfter('|', "")
    return when (art) {
        "Blatt" -> Seite.Blatt
        "Quellen" -> Seite.Quellen(rest)
        "Orte" -> Seite.Orte(rest)
        "Suche" -> Seite.Suche
        "Tabelle" -> Seite.Tabelle(if ('|' in text) rest.split(',').filter { it.isNotEmpty() }.toSet() else null)
        "Aufgaben" -> Seite.Aufgaben
        "Aenderungen" -> Seite.Aenderungen
        "Merkliste" -> Seite.Merkliste
        "Pruefung" -> Seite.Pruefung
        "Zusammen" -> Seite.Zusammen(rest)
        "Datumsrechner" -> Seite.Datumsrechner
        "Kirchenjahr" -> Seite.Kirchenjahr
        "Listen" -> ListenArt.entries.firstOrNull { it.name == rest }?.let { Seite.Listen(it) }
        "Dna" -> Seite.Dna
        "Archiv" -> Seite.Archiv
        else -> null
    }
}

private val SeitenSicherung = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Seite>, String>(
    save = { liste -> liste.mapNotNull { it.alsText() } },
    restore = { texte -> mutableStateListOf<Seite>().apply { addAll(texte.mapNotNull(::seiteAus)) } },
)

/** [onEinfach] fuehrt zurueck zur einfachen Ansicht (Start, Baum, Suche, Fotos). */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun VollAnsicht(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onEinfach: () -> Unit) {
    // Am Tablet bedient der Finger: Ziele in Fingergroesse, ein Tipp statt Doppelklick - fuer alles darunter
    DeskTheme(finger = true) {
        val ui = Ui.aktuell
        val appName = LocalAppName.current
        // Offene Seiten, die oberste zuletzt; dieselbe Seite ein zweites Mal verlangt, kommt nach oben
        val seiten = androidx.compose.runtime.saveable.rememberSaveable(saver = SeitenSicherung) { mutableStateListOf<Seite>() }
        fun oeffne(s: Seite) { seiten.removeAll { it::class == s::class }; seiten.add(s) }
        fun schliesse(s: Seite) { seiten.removeAll { it::class == s::class } }
        val blatt = seiten.any { it is Seite.Blatt }
        val openSheet: (String) -> Unit = { xref -> viewModel.select(xref); oeffne(Seite.Blatt) }
        var einfach by remember { mutableStateOf(deskPrefs.getBoolean("blatt_einfach", false)) }
        var schliessenFragen by remember { mutableStateOf(false) }
        // Die Vorlage neben der Eingabe: Bilder und PDFs oeffnet der Betrachter der App, hier aber rechts vom Blatt
        val vorlage = state.viewer != null || state.pdf != null
        val oeffnen: (List<MediaJson>, MediaJson) -> Unit = remember(openWeb) {
            { reihe, m ->
                when {
                    m.isImage -> viewModel.openMediaViewer(ViewerSource.Profile, reihe, m)
                    m.mime == "application/pdf" -> viewModel.openPdf(m.file, m.title, m.url)
                    else -> openWeb(m.file.ifBlank { m.url })
                }
            }
        }
        // Beim Schliessen des Blatts: Gueltiges wird still gespeichert; nur ein ungueltiges Datum haelt auf
        val blattSchliessen: () -> Unit = { if (Entwuerfe.abschliessen(viewModel)) schliessenFragen = true else schliesse(Seite.Blatt) }

        val detail = state.detail
        val people = state.people.filter { !it.isPrivate }
        val index = people.indexOfFirst { it.xref == state.selected }
        fun step(delta: Int) {
            if (index >= 0) people.getOrNull(index + delta)?.let { viewModel.select(it.xref) }
        }

        // Der Arbeitsbereich und die Statuszeile des PC-Hauptfensters; Menue- und Symbolleiste ersetzen Rand- und Kopfleiste
        var layout by remember { mutableStateOf(DeskLayout.load()) }
        val aufbauten = remember { DeskLayout.entries.filter { Geraet.kann(it) } }
        val nav = rememberDeskNav(state, viewModel)
        var zoom by remember { mutableStateOf(deskPrefs.getString("zoom", null)?.toFloatOrNull() ?: 1f) }
        val suchfeld = remember { FocusRequester() }
        var geheZu by remember { mutableStateOf(false) }
        val quellenApi = state.info.hat(API_SOURCES)
        val orteApi = state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_LIST)
        val stufe30 = viewModel.tasksSupported
        // Personen zusammenfuehren: nur Verwalter des Stammbaums, wie in webtrees selbst
        val mergeApi = state.tree?.role == "manager" && state.info.hat(de.bgghome.webtrees.nativ.api.API_MERGE)
        val bereinigen = orteApi && state.tree?.canEdit == true && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME)
        var orteBereinigen by remember { mutableStateOf(false) }
        var zusammenPaar by remember { mutableStateOf<de.bgghome.webtrees.nativ.data.Dublette?>(null) }
        var aufgabeNeu by remember { mutableStateOf<AufgabeZiel?>(null) }
        var startperson by remember { mutableStateOf(false) }
        var ortsanzeige by remember { mutableStateOf(false) }
        // Farbkodierung der Ahnenlinien, bezogen auf die Startperson; die Wahl bleibt gespeichert
        var farbkodierung by remember { mutableStateOf(deskPrefs.getBoolean("farbkodierung", false)) }
        val farben = farbkodierungFarben(state, viewModel, farbkodierung)
        val aufbauWaehlen: (DeskLayout) -> Unit = { l ->
            layout = l; DeskLayout.save(l)
            // Der gewaehlte Aufbau soll zu sehen sein: offene Seiten schliessen (das Blatt speichert dabei)
            if (blatt && Entwuerfe.abschliessen(viewModel)) schliessenFragen = true else seiten.clear()
        }
        val quelleOeffnen: ((String) -> Unit)? = if (quellenApi) ({ x: String -> oeffne(Seite.Quellen(x)) }) else null
        // Ortsnamen in der Personentafel und in den Dialogen oeffnen die Ortsverwaltung, wenn der Server sie kennt
        val ortOeffnen: ((String) -> Unit)? = if (orteApi) ({ n: String -> oeffne(Seite.Orte(n)) }) else null

        CompositionLocalProvider(LocalMedienOeffnen provides oeffnen, de.bgghome.webtrees.nativ.ui.LocalPlaceOpener provides ortOeffnen) {
            // Rand- und Kopfleiste liegen auf der Flaeche der App wie in der einfachen Ansicht; der Arbeitsbereich hat den Fenstergrund
            Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(WindowInsets.safeDrawing)) {
                val titel = aufbauten.map { it to stringResource(it.titel()) }
                val oben = seiten.lastOrNull()
                // Beim Wechsel der Seite gibt das bisherige Eingabefeld den Fokus ab, damit die Tastatur nicht stehen bleibt
                val fokusVerwalter = androidx.compose.ui.platform.LocalFocusManager.current
                LaunchedEffect(oben) { fokusVerwalter.clearFocus() }
                Randleiste(buildList {
                    add(RandZiel(TreeIcon, stringResource(Res.string.nav_tree), aktiv = oben == null || oben is Seite.Blatt) { viewModel.setSection(Section.Tree); aufbauWaehlen(layout) })
                    add(RandZiel(Icons.Default.Search, stringResource(Res.string.desk_search_window), aktiv = oben is Seite.Suche) { oeffne(Seite.Suche) })
                    add(RandZiel(Icons.AutoMirrored.Filled.List, stringResource(Res.string.desk_list), aktiv = oben is Seite.Tabelle) { oeffne(Seite.Tabelle(null)) })
                    if (quellenApi) add(RandZiel(SourceIcon, stringResource(Res.string.desk_web_sources), aktiv = oben is Seite.Quellen) { oeffne(Seite.Quellen("")) })
                    if (orteApi) add(RandZiel(Icons.Default.Place, stringResource(Res.string.desk_web_places), aktiv = oben is Seite.Orte) { oeffne(Seite.Orte("")) })
                    if (stufe30) add(RandZiel(TaskIcon, stringResource(Res.string.desk_tasks_window), aktiv = oben is Seite.Aufgaben) { oeffne(Seite.Aufgaben) })
                    add(RandZiel(Icons.Default.CheckCircle, stringResource(Res.string.desk_check), aktiv = oben is Seite.Pruefung) { oeffne(Seite.Pruefung) })
                })
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                val menue = vollMenue(state, viewModel, nav, layout, titel, aufbauWaehlen, onEinfach = onEinfach,
                    onSuche = { oeffne(Seite.Suche) }, onGeheZu = { geheZu = true },
                    onSheet = { (state.detail?.person?.xref ?: state.root)?.let(openSheet) },
                    onMerkliste = { oeffne(Seite.Merkliste) }, onTabelle = { oeffne(Seite.Tabelle(null)) },
                    onPruefung = { oeffne(Seite.Pruefung) }, onOrtsanzeige = { ortsanzeige = true },
                    onDatumsrechner = { oeffne(Seite.Datumsrechner) }, onKirchenjahr = { oeffne(Seite.Kirchenjahr) }, onListe = { oeffne(Seite.Listen(it)) }, onDna = if (viewModel.dnaSupported) ({ oeffne(Seite.Dna) }) else null,
                onArchiv = if (state.archiveStatus == de.bgghome.webtrees.nativ.ui.ArchiveStatus.Ready && state.archive != null) ({ oeffne(Seite.Archiv) }) else null,
                    farbkodierung = farbkodierung, onFarbkodierung = { farbkodierung = it; deskPrefs.putBoolean("farbkodierung", it) },
                    onQuellen = if (quellenApi) ({ oeffne(Seite.Quellen("")) }) else null, onOrte = if (orteApi) ({ oeffne(Seite.Orte("")) }) else null,
                    onAufgaben = if (stufe30) ({ oeffne(Seite.Aufgaben) }) else null, onAenderungen = if (stufe30) ({ oeffne(Seite.Aenderungen) }) else null,
                    onZusammenfuehren = if (mergeApi) ({ oeffne(Seite.Zusammen("")) }) else null,
                    onOrteBereinigen = if (bereinigen) ({ orteBereinigen = true; oeffne(Seite.Orte("")) }) else null,
                    onAufgabeNeu = if (stufe30 && state.tree?.canEdit == true) ({ aufgabeNeu = it }) else null,
                    onStartperson = if (viewModel.startPersonSupported) ({ startperson = true }) else null) +
                    // Was am PC die Statuszeile zeigt (Server, Stammbaum, Anmeldung, Version), steht hier am Ende des Menues
                    Menuezeile.Strich + statusAngaben(state, kurz = true).map { Menuezeile.Punkt(it, aktiv = false, onClick = {}) } +
                    Menuezeile.Punkt("$appName ${viewModel.versionName}", aktiv = false, onClick = {})
                // Das Personenblatt ist eine Seite fuer sich: es hat die ganze Hoehe, die Leiste kehrt mit dem Schliessen zurueck
                if (oben !is Seite.Blatt) BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Die Wahl des Aufbaus steht in der Leiste, wo sie neben Stammbaum und Befehlen Platz hat; sonst im Menue (Ansicht)
                    val breit = maxWidth >= 600.dp + 200.dp * aufbauten.size
                    val person = state.detail?.person?.xref ?: state.root
                    Kopfleiste(
                        titel = { TreePicker(state, viewModel) },
                        befehle = buildList {
                            add(KopfBefehl(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.action_back), nav.kannZurueck, nav.zurueck))
                            add(KopfBefehl(Icons.AutoMirrored.Filled.ArrowForward, stringResource(Res.string.desk_forward), nav.kannVor, nav.vor))
                            add(KopfBefehl(Icons.Default.Home, stringResource(Res.string.home_start_person), state.home != null) { state.home?.let { viewModel.setRoot(it) } })
                            add(KopfBefehl(Icons.Default.AccountBox, stringResource(Res.string.desk_sheet), person != null) { person?.let(openSheet) })
                            add(KopfBefehl(PersonAddIcon, stringResource(Res.string.desk_tb_add_relative), state.tree?.canEdit == true && state.root != null) { state.root?.let(viewModel::requestAddRelative) })
                            add(KopfBefehl(BookmarkIcon, stringResource(Res.string.desk_bookmarks)) { oeffne(Seite.Merkliste) })
                        },
                        davor = { if (breit) Umschalter(titel.map { it.second }, aufbauten.indexOf(layout), { i -> aufbauWaehlen(aufbauten[i]) }, Modifier.padding(end = 8.dp)) },
                        menue = {
                            Ueberlaufmenue(menue) { oeffnen ->
                                IconButton(onClick = oeffnen) { Icon(Icons.Default.MoreVert, stringResource(Res.string.desk_more)) }
                            }
                        },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(Modifier.fillMaxWidth().height(3.dp).background(ui.farben.fenster)) {
                    if (state.busy || state.loadingDetail || state.loadingPeople) LinearProgressIndicator(Modifier.fillMaxSize())
                }
                Box(Modifier.weight(1f).fillMaxWidth().background(ui.farben.fenster)) {
                    // Der Arbeitsbereich bleibt unter den Seiten stehen - beim Zurueckkehren steht alles, wo es war
                    Column(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalSeiteOben provides (seiten.isEmpty() && !vorlage)) {
                            DeskHauptbereich(state, viewModel, openWeb, layout, suchfeld, openSheet = openSheet, onSuche = { geheZu = true },
                                farben = farben, zoom = zoom, onZoom = { zoom = it; deskPrefs.putString("zoom", it.toString()) }, quelleOeffnen = quelleOeffnen)
                        }
                    }
                    seiten.toList().forEach { seite ->
                        key(seite::class) {
                            // Die Zurueck-Geste gehoert der obersten Seite - und der Vorlage, solange eine offen ist
                            CompositionLocalProvider(LocalSeiteOben provides (seite == seiten.lastOrNull() && !vorlage)) {
                            when (seite) {
                                is Seite.Blatt -> if (detail != null) BoxWithConstraints(Modifier.fillMaxSize().background(ui.farben.fenster).pointerInput(Unit) {}) {
                                    val daneben = vorlage && seiten.lastOrNull() is Seite.Blatt
                                    // Der Reiter des Blatts steht ueber beiden Aufbauten: so uebersteht er das Drehen
                                    val reiterStart = LocalBlattVorwahl.current.reiter
                                    val blattReiter = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(reiterStart) }
                                    val blattTeil: @Composable (Modifier) -> Unit = { m ->
                                        Box(m) {
                                            PersonSheetInhalt(
                                                state, viewModel, openWeb, onQuelle = quelleOeffnen, einfach = einfach, onEinfach = { einfach = it; deskPrefs.putBoolean("blatt_einfach", it) },
                                                canPrev = index > 0, canNext = index >= 0 && index < people.lastIndex, onStep = ::step,
                                                onFirst = { step(-index) }, onLast = { step(people.lastIndex - index) }, onClose = blattSchliessen,
                                                verwandte = !daneben, reiter = blattReiter,
                                            )
                                        }
                                    }
                                    // Hochkant reicht die Breite nicht fuer zwei Haelften: die Vorlage steht ueber dem Blatt
                                    if (maxWidth < 900.dp) Column(Modifier.fillMaxSize()) {
                                        if (daneben) {
                                            Box(Modifier.weight(1f).fillMaxWidth()) { Vorlage(state, viewModel, openWeb) }
                                            Box(Modifier.fillMaxWidth().height(1.dp).background(ui.farben.flaecheRahmen))
                                        }
                                        blattTeil(Modifier.weight(1f).fillMaxWidth())
                                    } else Row(Modifier.fillMaxSize()) {
                                        blattTeil(Modifier.weight(1f).fillMaxHeight())
                                        if (daneben) {
                                            Box(Modifier.fillMaxHeight().width(1.dp).background(ui.farben.flaecheRahmen))
                                            Box(Modifier.weight(1f).fillMaxHeight()) { Vorlage(state, viewModel, openWeb) }
                                        }
                                    }
                                }
                                is Seite.Quellen -> if (state.tree != null) QuellenFenster(state, viewModel, seite.start, openWeb, onClose = { schliesse(seite) }, onBlatt = openSheet)
                                is Seite.Orte -> if (state.tree != null) OrteFenster(state, viewModel, seite.start, openWeb, onClose = { schliesse(seite); orteBereinigen = false }, onBlatt = openSheet,
                                    bereinigen = orteBereinigen, onQuelle = quelleOeffnen)
                                is Seite.Suche -> if (state.tree != null) SuchFenster(state, viewModel, openSheet, onTabelle = { oeffne(Seite.Tabelle(it)) }, onClose = { schliesse(seite) })
                                is Seite.Tabelle -> if (state.tree != null) PersonenTabelle(state, viewModel, openSheet, openWeb, onClose = { schliesse(seite) }, vorauswahl = seite.auswahl,
                                    onZusammenfuehren = if (mergeApi) ({ oeffne(Seite.Zusammen(it)) }) else null)
                                is Seite.Aufgaben -> if (state.tree != null) AufgabenFenster(state, viewModel, openSheet, onClose = { schliesse(seite) })
                                is Seite.Aenderungen -> if (state.tree != null) AenderungenFenster(state, viewModel, openSheet, onClose = { schliesse(seite) })
                                is Seite.Merkliste -> MerklisteFenster(state, viewModel, openSheet, onClose = { schliesse(seite) })
                                is Seite.Pruefung -> if (state.tree != null) PruefFenster(state, viewModel, openSheet, onClose = { schliesse(seite) },
                                    onOrteBereinigen = if (bereinigen) ({ orteBereinigen = true; oeffne(Seite.Orte("")) }) else null,
                                    onZusammenfuehren = if (mergeApi) ({ zusammenPaar = it }) else null,
                                    onAufgabe = if (stufe30 && state.tree?.canEdit == true) ({ aufgabeNeu = it }) else null)
                                is Seite.Zusammen -> if (state.tree != null) ZusammenfuehrenFenster(state, viewModel, seite.start, openSheet, onClose = { schliesse(seite) })
                                is Seite.Datumsrechner -> DatumsrechnerFenster(onClose = { schliesse(seite) })
                                is Seite.Kirchenjahr -> KirchenjahrFenster(onClose = { schliesse(seite) })
                                is Seite.Archiv -> if (state.archive != null) ArchivFenster(state, viewModel, openWeb, onClose = { schliesse(seite) })
                                is Seite.Dna -> if (state.tree != null && state.root != null) DnaSeite(state, viewModel, openWeb, onClose = { schliesse(seite) })
                                is Seite.Listen -> if (state.tree != null) ListenSeite(seite.art, state, viewModel, onClose = { schliesse(seite) })
                            }
                            }
                        }
                    }
                    // Eine Vorlage, die nicht neben dem Blatt steht (aus Personentafel, Quellen, Orten), liegt obenauf
                    if (vorlage && seiten.lastOrNull() !is Seite.Blatt) Box(Modifier.fillMaxSize().pointerInput(Unit) {}) { Vorlage(state, viewModel, openWeb) }
                }
                }
            }

            // Zurueck: erst die Vorlage, dann das Blatt, wenn es obenauf liegt (die anderen Seiten schliessen sich selbst)
            BackHandler(enabled = vorlage || seiten.lastOrNull() is Seite.Blatt) {
                if (state.viewer != null) viewModel.closeViewer() else if (state.pdf != null) viewModel.closePdf() else blattSchliessen()
            }

            // "Gehe zu": die Personenliste mit Suchfeld; eine Wahl macht die Person zur Zentralperson
            if (geheZu) androidx.compose.ui.window.Dialog(onDismissRequest = { geheZu = false }) {
                val start = remember { state.root }
                LaunchedEffect(state.root) { if (state.root != start) geheZu = false }
                Flaeche(Modifier.size(420.dp, 600.dp)) { PersonIndex(state, viewModel, openWeb, remember { FocusRequester() }, Modifier.fillMaxSize()) }
            }

            // Vornamen des Baums zaehlen, sobald eine Person angelegt werden soll (Geschlecht vorschlagen)
            if (state.tree?.canEdit == true && (NeuePerson.offen || state.addRelativeFor != null)) LaunchedEffect(state.tree?.name) {
                state.tree?.name?.let { t -> withContext(Dispatchers.IO) { GeschlechtVorschlag.vorbereiten(viewModel.client, t) } }
            }
            VerwandtenDialog(state, viewModel)
            // Neue Person ohne Verbindung (Menue Person): derselbe Dialog ohne Bezugsperson
            if (NeuePerson.offen && state.tree?.canEdit == true) RelativeDialog(
                target = RelativeTarget(de.bgghome.webtrees.nativ.api.Person(xref = ""), listOf("none")),
                suggestPlaces = viewModel.placeSuggestions(),
                onDismiss = { NeuePerson.offen = false },
                onSave = { NeuePerson.offen = false; viewModel.addUnlinked(it) },
                weitereAngaben = true,
                spitzname = state.info.hat(de.bgghome.webtrees.nativ.api.API_NICKNAME_ADD),
                geschlechtVorschlag = { vn -> GeschlechtVorschlag.fuer(state.tree?.name, vn) },
            )
            if (startperson) de.bgghome.webtrees.nativ.ui.StartpersonDialog(state, viewModel, onClose = { startperson = false })
            if (ortsanzeige) OrtsanzeigeDialog(onDismiss = { ortsanzeige = false })
            LoeschRueckfrage(viewModel)
            MetaSucheDialog(festhalten = if (quellenApi) { d, ereignis, quelle, adresse ->
                viewModel.fundstelleFesthalten(d.person.xref, ereignis?.id, quelle, adresse)
            } else null)
            Anfuegewahl.person?.let { z -> state.tree?.let { t -> if (t.canEdit) AnfuegenDialog(z, viewModel, t.name, onClose = { Anfuegewahl.person = null }) } }
            zusammenPaar?.let { p -> state.tree?.let { t -> ZusammenfuehrenDialog(p, viewModel, t.name, onClose = { geaendert -> zusammenPaar = null; if (geaendert) viewModel.refresh() }) } }
            aufgabeNeu?.let { z -> state.tree?.let { t -> AufgabeDialog(z, viewModel, t.name, onClose = { ok -> aufgabeNeu = null; if (ok) viewModel.setRoot(z.xref, remember = false) }) } }
            if (schliessenFragen) UngespeichertDialog(viewModel, onWeiter = { schliessenFragen = false; seiten.clear() }, onAbbrechen = { schliessenFragen = false })
        }
    }
}

/** Scan, Foto oder PDF im Betrachter der App. */
@Composable
private fun Vorlage(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    state.pdf?.let { PdfViewer(it, onClose = viewModel::closePdf, onOpenWeb = openWeb) }
        ?: state.viewer?.let { HauptBetrachter(state, viewModel, it) }
}

private fun DeskLayout.titel() = when (this) {
    DeskLayout.Navigator -> Res.string.desk_layout_navigator
    DeskLayout.TreeCentre -> Res.string.desk_layout_tree
    DeskLayout.Family -> Res.string.desk_layout_family
    DeskLayout.Ofb -> Res.string.desk_layout_ofb
    DeskLayout.Kinship -> Res.string.desk_layout_kinship
}
