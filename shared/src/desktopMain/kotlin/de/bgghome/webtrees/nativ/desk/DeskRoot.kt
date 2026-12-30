@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.hat
import kotlinx.coroutines.launch
import de.bgghome.webtrees.nativ.ui.StartpersonDialog
import de.bgghome.webtrees.nativ.ui.startPersonSupported
import de.bgghome.webtrees.nativ.ui.tasksSupported
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.Texte
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.DropdownMenu
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
import de.bgghome.webtrees.nativ.lokal.LokalBetrieb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Aufbau "Baum im Mittelpunkt": Menueleiste, Arbeitsbereiche als Knoepfe, links die
 * Personenliste, in der Mitte der Baum, rechts die Personentafel, unten die Statuszeile. Dieselben Bausteine und
 * dasselbe ViewModel wie am Handy - nur anders angeordnet und dichter. Weitere Aufbauten (Liste und Personenblatt)
 * sollen aus denselben Bausteinen entstehen.
 */

@Composable
fun FrameWindowScope.DeskRoot(viewModel: AppViewModel, onQuit: () -> Unit) {
    // Beenden mit ungespeicherten Eingaben im Personenblatt: erst nachfragen (auch vom Fenster-X, siehe Main.kt).
    val beenden: () -> Unit = { if (Entwuerfe.abschliessen(viewModel)) Entwuerfe.beendenAnfrage = true else onQuit() }
    val state by viewModel.state.collectAsState()
    val appName = LocalAppName.current
    val openWeb: (String) -> Unit = { openBrowser(it) }
    val search = remember { FocusRequester() }
    var about by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf(DeskLayout.load()) }
    val sheetOpenF = remember { FensterZustand<Boolean>(false) }; var sheetOpen by sheetOpenF
    var goTo by remember { mutableStateOf(false) }
    val sucheF = remember { FensterZustand<Boolean>(false) }; var suche by sucheF
    var tabelleAuswahl by remember { mutableStateOf<Set<String>?>(null) }
    val listeF = remember { FensterZustand<ListenArt?>(null) }; var liste by listeF
    val merklisteF = remember { FensterZustand<Boolean>(false) }; var merkliste by merklisteF
    // Tafelfenster: null = zu, sonst die Tafelart, mit der es oeffnet
    val tafelF = remember { FensterZustand<TafelArt?>(null) }; var tafel by tafelF
    WegVorwahl.oeffnen = { tafel = TafelArt.Weg }
    val buchF = remember { FensterZustand<Boolean>(false) }; var buch by buchF
    val pruefungF = remember { FensterZustand<Boolean>(false) }; var pruefung by pruefungF
    var startperson by remember { mutableStateOf(false) }
    var ortsanzeige by remember { mutableStateOf(false) }
    val tabelleF = remember { FensterZustand<Boolean>(false) }; var tabelle by tabelleF
    // Quellenverwaltung: null = zu, "" = offen ohne Auswahl, sonst die Quelle, mit der sie oeffnet
    val quellenF = remember { FensterZustand<String?>(null) }; var quellen by quellenF
    val quellenApi = state.info.hat(de.bgghome.webtrees.nativ.api.API_SOURCES)
    val orteF = remember { FensterZustand<String?>(null) }; var orte by orteF
    // Orte bereinigen sofort oeffnen (aus der Pruefung)
    var orteBereinigen by remember { mutableStateOf(false) }
    val orteApi = state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_LIST)
    // Personen zusammenfuehren: nur Verwalter des Stammbaums, wie in webtrees selbst
    val mergeApi = state.tree?.role == "manager" && state.info.hat(de.bgghome.webtrees.nativ.api.API_MERGE)
    val zusammenF = remember { FensterZustand<String?>(null) }; var zusammen by zusammenF
    // Stufe 30: Aufgaben, Letzte Aenderungen, Aufgabe aus Pruefung/Menue
    val stufe30 = viewModel.tasksSupported
    val aufgabenF = remember { FensterZustand<Boolean>(false) }; var aufgaben by aufgabenF
    val aenderungenF = remember { FensterZustand<Boolean>(false) }; var aenderungen by aenderungenF
    val dnaF = remember { FensterZustand<Boolean>(false) }; var dna by dnaF
    var aufgabeNeu by remember { mutableStateOf<AufgabeZiel?>(null) }
    // Archiv des Moduls Sammlungen als eigenes Fenster (nur wenn das Modul laeuft und der Nutzer es sehen darf)
    val archivF = remember { FensterZustand<Boolean>(false) }; var archiv by archivF
    val archivDa = state.archiveStatus == de.bgghome.webtrees.nativ.ui.ArchiveStatus.Ready && state.archive != null
    // Stammbaum und Archiv sichern (nur Stammbaum auf diesem PC): laufende Sicherung und Meldung
    var sicherung by remember { mutableStateOf(false) }
    var bilderSuchen by remember { mutableStateOf(false) }
    var gedcomSpeichern by remember { mutableStateOf(false) }
    // Update-Pruefung (UpdatePruefung.kt): einmal am Tag beim Start, von Hand ueber Hilfe > Jetzt nach Updates suchen
    var updateErgebnis by remember { mutableStateOf<UpdatePruefung.Ergebnis?>(null) }
    val updateScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { UpdatePruefung.beimStart(updateScope, viewModel.versionName, viewModel.client.userAgent) }
    // Werkzeuge (Menue Extras)
    val datumsrechnerF = remember { FensterZustand<Boolean>(false) }; var datumsrechner by datumsrechnerF
    val kirchenjahrF = remember { FensterZustand<Boolean>(false) }; var kirchenjahr by kirchenjahrF
    val gedcomPruefenF = remember { FensterZustand<Boolean>(false) }; var gedcomPruefen by gedcomPruefenF
    var zusammenPaar by remember { mutableStateOf<de.bgghome.webtrees.nativ.data.Dublette?>(null) }
    val openSheet: (String) -> Unit = { xref -> viewModel.select(xref); sheetOpen = true }
    // Stammbaum auf diesem PC: nichts bietet eine webtrees-Seite im Browser an
    androidx.compose.runtime.SideEffect { de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich = !LokalBetrieb.istLokal(state.baseUrl) }

    // Zurueck/Vor zwischen Zentralpersonen: das ViewModel kennt nur den Rueckweg, den Vorwaertsweg haelt der Desktop.
    val vorwaerts = remember { mutableStateListOf<String>() }
    var eigenerSchritt by remember { mutableStateOf(false) }
    LaunchedEffect(state.root) { if (!eigenerSchritt) vorwaerts.clear(); eigenerSchritt = false }
    val nav = DeskNav(
        kannZurueck = state.rootHistory.isNotEmpty(), kannVor = vorwaerts.isNotEmpty(),
        zurueck = { if (state.rootHistory.isNotEmpty()) { state.root?.let { vorwaerts.add(it) }; eigenerSchritt = true; viewModel.back() } },
        vor = { vorwaerts.removeLastOrNull()?.let { eigenerSchritt = true; viewModel.setRoot(it) } },
    )

    // Farbkodierung nach Mary Hill, bezogen auf die Startperson; die Wahl bleibt gespeichert.
    var farbkodierung by remember { mutableStateOf(DeskLayout.prefs.getBoolean("farbkodierung", false)) }
    val farben by produceState(emptyMap<String, Color>(), farbkodierung, state.home, state.tree?.name) {
        val tree = state.tree?.name; val home = state.home
        value = if (!farbkodierung || tree == null || home == null) emptyMap() else runCatching {
            val ahnen = viewModel.client.pedigree(tree, home, 7).ancestors.associate { it.person.xref to MaryHill.fuer(it.n) }
            val nachkommen = mutableMapOf<String, Color>()
            fun sammeln(k: de.bgghome.webtrees.nativ.api.DescendantNode) { k.families.forEach { f -> f.children.forEach { c -> nachkommen[c.person.xref] = MaryHill.nachkommen; sammeln(c) } } }
            sammeln(viewModel.client.descendants(tree, home, 4).tree)
            nachkommen + ahnen
        }.getOrElse { emptyMap() }
    }
    val drucke = DeskDruck(state, viewModel, LocalAppName.current)
    var zoom by remember { mutableStateOf(DeskLayout.prefs.getString("zoom", null)?.toFloatOrNull() ?: 1f) }
    // Texte unter den Symbolen (Ansicht -> Symboltexte); bei Platzmangel fallen sie ohnehin weg.
    var lokaleBaeume by remember { mutableStateOf(false) }
    // Stammbaum auf diesem PC ohne Startperson: einmal je Baum danach fragen (sonst beginnt er mit der ersten Person der Datei)
    var startFrage by remember { mutableStateOf(false) }
    LaunchedEffect(state.tree?.name, state.screen, state.tree?.startXref) {
        val t = state.tree ?: return@LaunchedEffect
        val merk = "startfrage_" + t.name
        if (state.screen == Screen.Main && LokalBetrieb.istLokal(state.baseUrl) && viewModel.startPersonSupported && t.individuals > 1 &&
            t.treeDefaultXref.isEmpty() && t.defaultXref.isEmpty() && t.userXref.isEmpty() && !DeskLayout.prefs.getBoolean(merk, false)) startFrage = true
    }
    var symboltexte by remember { mutableStateOf(DeskLayout.prefs.getBoolean("symboltexte", true)) }

    DeskMenuBar(
        state, viewModel, openWeb, layout = layout, onLayout = { layout = it; DeskLayout.save(it) },
        onSearch = { goTo = true }, onSuche = { suche = true },
        onSheet = { (state.detail?.person?.xref ?: state.root)?.let(openSheet) },
        onAbout = { about = true }, onQuit = beenden,
        nav = nav, drucke = drucke, onListe = { liste = it }, onHilfe = { Hilfe.oeffnen(if (state.screen == Screen.Main) "hauptfenster" else HilfeTexte.START) },
        farbkodierung = farbkodierung, onFarbkodierung = { farbkodierung = it; DeskLayout.prefs.putBoolean("farbkodierung", it) },
        symboltexte = symboltexte, onSymboltexte = { symboltexte = it; DeskLayout.prefs.putBoolean("symboltexte", it) },
        onMerkliste = { merkliste = true }, onTafel = { tafel = it }, onBuch = { buch = true }, onPruefung = { pruefung = true },
        onTabelle = { tabelle = true },
        onQuellen = if (quellenApi) ({ quellen = "" }) else null,
        onStartperson = if (viewModel.startPersonSupported) ({ startperson = true }) else null,
        onOrtsanzeige = { ortsanzeige = true },
        onOrte = if (orteApi) ({ orte = "" }) else null,
        onZusammenfuehren = if (mergeApi) ({ zusammen = "" }) else null,
        onOrteBereinigen = if (orteApi && state.tree?.canEdit == true && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME)) ({ orteBereinigen = true; orte = "" }) else null,
        onAufgaben = if (stufe30) ({ aufgaben = true }) else null,
        onAenderungen = if (stufe30) ({ aenderungen = true }) else null,
        onDna = if (viewModel.dnaSupported) ({ dna = true }) else null,
        onAufgabeNeu = if (stufe30 && state.tree?.canEdit == true) ({ aufgabeNeu = it }) else null,
        onLokaleBaeume = if (LokalBetrieb.istLokal(state.baseUrl) && LokalBetrieb.verfuegbar) ({ lokaleBaeume = true }) else null,
        onArchiv = if (archivDa) ({ archiv = true }) else null,
        onSichern = if (LokalBetrieb.istLokal(state.baseUrl) && LokalBetrieb.verfuegbar) ({ sicherung = true }) else null,
        onGedcom = if (LokalBetrieb.istLokal(state.baseUrl) && LokalBetrieb.verfuegbar) ({ gedcomSpeichern = true }) else null,
        onBilderSuchen = if (LokalBetrieb.istLokal(state.baseUrl) && LokalBetrieb.verfuegbar) ({ bilderSuchen = true }) else null,
        onUpdate = { updateScope.launch { updateErgebnis = UpdatePruefung.jetzt(viewModel.versionName, viewModel.client.userAgent) } },
        onDatumsrechner = { datumsrechner = true }, onKirchenjahr = { kirchenjahr = true }, onGedcomPruefen = { gedcomPruefen = true },
    )

    // Beim Sprachwechsel entsteht alles darunter neu und liest die Texte frisch. Die Menueleiste oben bleibt stehen:
    // baute Compose sie neu, setzte das Abbauen der alten die Leiste des Fensters auf null (Menues tot).
    de.bgghome.webtrees.nativ.Sprache.Umgebung {
        // Noch nicht verbunden: auf den Verbinden-Link aus webtrees warten (Knopf "Mit wtWin verbinden" legt ihn in die
        // Zwischenablage). Uebernommen wird er erst nach der Rueckfrage; der Einmal-Code bleibt nicht in der Ablage liegen.
        val wartet = (state.screen == Screen.Setup || state.screen == Screen.Login) && state.pendingConnect == null
        LaunchedEffect(wartet) {
            while (wartet) {
                val link = withContext(Dispatchers.IO) { zwischenablageText() }
                if (verbindungAusText(link) != null) {
                    zwischenablageLeeren()
                    viewModel.connectLink(link!!)
                    break
                }
                delay(1000)
            }
        }

        // Vor der Anmeldung und bei der Baumwahl: die Startbildschirme der App, mittig im Fenster.
        if (state.screen != Screen.Main) {
            // Erster Start und nach dem Abmelden: daneben der Weg zum Stammbaum auf diesem PC (Stufe 4) - sonst war er nach
            // dem Abmelden von einem Server nur noch ueber "Andere Adresse" zu finden (Issue 31).
            if ((state.screen == Screen.Setup || state.screen == Screen.Login) && LokalBetrieb.verfuegbar) DeskStart(viewModel)
            else if (state.screen == Screen.Trees) DeskBaumwahl(viewModel) else AppRoot(viewModel)
            // Hilfe und "Ueber" stehen im Menue schon vor der Anmeldung
            HilfeFenster()
            datumsrechnerF.Vorn { if (datumsrechner) DatumsrechnerFenster(onClose = { datumsrechner = false }) }
            kirchenjahrF.Vorn { if (kirchenjahr) KirchenjahrFenster(onClose = { kirchenjahr = false }) }
            gedcomPruefenF.Vorn { if (gedcomPruefen) GedcomPruefenFenster(onClose = { gedcomPruefen = false }) }
            if (about) UeberDialog(state, viewModel, appName, onClose = { about = false })
            if (Entwuerfe.beendenAnfrage) UngespeichertDialog(viewModel, onWeiter = { Entwuerfe.beendenAnfrage = false; onQuit() }, onAbbrechen = { Entwuerfe.beendenAnfrage = false })
            return@Umgebung
        }

        // Verbinden-Link bei laufender Sitzung (wtwin:// aus dem Browser): wie vor der Anmeldung erst nachfragen.
        state.pendingConnect?.let { request ->
            ConfirmDialog(
                title = stringResource(Res.string.connect_confirm_title),
                text = stringResource(Res.string.connect_confirm_text, request.url, request.user.ifEmpty { "–" }, request.tree.ifEmpty { "–" }),
                confirm = stringResource(Res.string.connect_confirm_action),
                onDismiss = viewModel::cancelConnect,
                onConfirm = viewModel::confirmConnect,
            )
        }

        LaunchedEffect(Unit) { viewModel.setWide(true) }

        BackHandler(enabled = state.viewer != null || state.pdf != null || state.treeFullscreen) {
            if (state.viewer != null) viewModel.closeViewer() else if (state.pdf != null) viewModel.closePdf() else viewModel.setTreeFullscreen(false)
        }

        val snackbar = remember { SnackbarHostState() }
        // Fehler mit Einzelheiten als Dialog (MeldungDialog), alles andere kurz in der Snackbar.
        LaunchedEffect(state.message, state.messageDetails) {
            if (state.messageDetails == null) state.message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
        }
        val meldung = state.message; val meldungDetails = state.messageDetails
        if (meldung != null && meldungDetails != null) de.bgghome.webtrees.nativ.ui.MeldungDialog(meldung, meldungDetails, viewModel::messageShown)

        // Ortsnamen (Personentafel, Ortsfelder in den Dialogen) oeffnen die Ortsverwaltung, wenn der Server sie kennt
        val ortOeffnen: ((String) -> Unit)? = if (orteApi) ({ n: String -> orte = n }) else null
        CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalPlaceOpener provides ortOeffnen) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Column(Modifier.fillMaxSize()) {
                    // Eine Symbolleiste fuer alle vier Aufbauten; "Gehe zu" springt im Navigator in den Dialog, sonst ins Suchfeld.
                    // Personenblatt: die in der Personentafel gewaehlte Person, sonst der Proband - wie im Menue.
                    ClassicToolbar(state, viewModel, openWeb, onGoTo = { suche = true },
                        onSheet = { (state.detail?.person?.xref ?: state.root)?.let(openSheet) }, nav = nav, drucke = drucke,
                        symboltexte = symboltexte, onMerkliste = { merkliste = true }, onListe = { liste = it }, onTabelle = { tabelle = true }, onTafel = { tafel = it }, onPruefung = { pruefung = true },
                        onQuellen = if (quellenApi) ({ quellen = "" }) else null, onOrte = if (orteApi) ({ orte = "" }) else null,
                        layout = layout, onAufgaben = if (stufe30) ({ aufgaben = true }) else null, onAenderungen = if (stufe30) ({ aenderungen = true }) else null,
                        onArchiv = if (archivDa) ({ archiv = true }) else null)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.fillMaxWidth().height(3.dp)) {
                        if (state.busy || state.loadingDetail || state.loadingPeople) LinearProgressIndicator(Modifier.fillMaxSize())
                    }
                    if (layout == DeskLayout.Navigator) Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (state.section) {
                            Section.Home -> HomeSection(state, viewModel, openWeb)
                            Section.Photos -> PhotosSection(state, viewModel, openWeb)
                            else -> Navigator(state, viewModel, openSheet, openWeb, farben, zoom, onZoom = { zoom = it; DeskLayout.prefs.putString("zoom", it.toString()) })
                        }
                    } else Row(Modifier.weight(1f).fillMaxWidth()) {
                        // Vollbild (Knopf im Baum oder Esc zurueck): nur der Baum, ohne Personenliste und Personentafel.
                        // Fotos/Archiv brauchen die ganze Breite (wie im Aufbau Navigator) - dort ebenfalls ohne Seitenleisten.
                        val vollbild = ((layout == DeskLayout.TreeCentre || layout == DeskLayout.Kinship) && state.treeFullscreen && state.section != Section.Home && state.section != Section.Photos) ||
                            state.section == Section.Photos
                        // Breite der Seitenleisten: am Griff ziehbar, bleibt gespeichert
                        var linksBreite by remember { mutableStateOf(DeskLayout.prefs.getString("panel_links", null)?.toFloatOrNull() ?: 330f) }
                        var rechtsBreite by remember { mutableStateOf(DeskLayout.prefs.getString("panel_rechts", null)?.toFloatOrNull() ?: 400f) }
                        val dichte = LocalDensity.current.density
                        // Im OFB-Aufbau ist die Familienliste die Navigation, die Personenliste bleibt weg
                        if (!vollbild && layout != DeskLayout.Ofb) {
                            PersonIndex(state, viewModel, openWeb, search, Modifier.width(linksBreite.dp).fillMaxHeight())
                            Ziehgriff(onZiehen = { linksBreite = (linksBreite + it / dichte).coerceIn(180f, 600f) }) { DeskLayout.prefs.putString("panel_links", linksBreite.toString()) }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            when (state.section) {
                                Section.Home -> HomeSection(state, viewModel, openWeb)
                                Section.Photos -> PhotosSection(state, viewModel, openWeb)
                                else -> when (layout) {
                                    DeskLayout.Family -> DeskFamilie(state, viewModel, openWeb, openSheet, onSuche = { goTo = true })
                                    DeskLayout.Ofb -> DeskOfb(state, viewModel, openWeb, openSheet)
                                    DeskLayout.Kinship -> DeskVerwandtschaftsbild(state, viewModel, openWeb, openSheet)
                                    else -> DeskTree(state, viewModel, openWeb)
                                }
                            }
                        }
                        if (!vollbild) {
                            Ziehgriff(onZiehen = { rechtsBreite = (rechtsBreite - it / dichte).coerceIn(260f, 720f) }) { DeskLayout.prefs.putString("panel_rechts", rechtsBreite.toString()) }
                            Box(Modifier.width(rechtsBreite.dp).fillMaxHeight()) {
                                val detail = state.detail
                                if (detail != null) {
                                    CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalSourceOpener provides (if (quellenApi) ({ x: String -> quellen = x }) else null)) {
                                        ProfilePanel(state, detail, viewModel, openWeb, onClose = null)
                                    }
                                } else {
                                    Text(
                                        stringResource(Res.string.detail_choose), Modifier.align(Alignment.Center).padding(24.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StatusBar(state, viewModel.versionName, appName)
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp))

                // Betrachter liegen ueber allem, wie am Handy.
                state.pdf?.let { pdf -> PdfViewer(pdf, onClose = viewModel::closePdf, onOpenWeb = openWeb) }
                state.viewer?.let { viewer ->
                    PhotoViewer(
                        viewer, onIndex = viewModel::viewerMoved, onClose = viewModel::closeViewer, onOpenWeb = openWeb,
                        canEdit = viewModel::canEditExif, editing = state.exifEditing, suggestPersons = viewModel.personSuggestions(),
                        onEdit = viewModel::editExif, onCancelEdit = viewModel::cancelExif, onSaveExif = viewModel::writeExif,
                        kannDrehungSpeichern = viewModel::kannDrehungSpeichern, onDrehungSpeichern = viewModel::drehungSpeichern,
                    )
                }
            }
        }

        CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalPlaceOpener provides ortOeffnen) {
            // Verwandte hinzufuegen - aus der Tafel, vom Kontextmenue oder von der "+"-Lasche einer Karte.
            val detail = state.detail
            val verwandtenDialog: @Composable () -> Unit = { if (state.addRelativeFor != null && detail != null && detail.person.xref == state.addRelativeFor && !state.loadingDetail) {
                RelativeDialog(
                    target = RelativeTarget.of(detail),
                    suggestPlaces = viewModel.placeSuggestions(),
                    onDismiss = { Verwandtenwahl.leeren(); viewModel.addRelativeHandled() },
                    onSave = { Verwandtenwahl.leeren(); viewModel.addRelativeHandled(); viewModel.addRelative(it) },
                    initialRelation = Verwandtenwahl.vorwahl, initialFamily = Verwandtenwahl.familie, initialSex = Verwandtenwahl.geschlecht,
                    // Dublettenwarnung: gleichnamige Personen anzeigen und statt neu anzulegen anfuegen
                    suche = { q -> state.tree?.let { t -> runCatching { viewModel.client.individuals(t.name, q, 1).data }.getOrNull() }.orEmpty() },
                    weitereAngaben = true,
                    geschlechtVorschlag = { vn -> GeschlechtVorschlag.fuer(state.tree?.name, vn) },
                    spitzname = state.info.hat(de.bgghome.webtrees.nativ.api.API_NICKNAME_ADD),
                    onLink = { p, rel, fam ->
                        Verwandtenwahl.leeren(); viewModel.addRelativeHandled()
                        viewModel.linkRelative(de.bgghome.webtrees.nativ.api.LinkRequest(p.xref, rel, detail.person.xref, fam))
                    },
                )
            } }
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
            // Vornamen des Baums zaehlen, sobald eine Person angelegt werden soll (Geschlecht vorschlagen)
            if (state.tree?.canEdit == true && (NeuePerson.offen || state.addRelativeFor != null)) androidx.compose.runtime.LaunchedEffect(state.tree?.name) {
                state.tree?.name?.let { t -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GeschlechtVorschlag.vorbereiten(viewModel.client, t) } }
            }
            // Keine Anfrage mehr offen: Herkunft vergessen, damit die naechste aus dem Hauptfenster dort erscheint
            androidx.compose.runtime.LaunchedEffect(state.addRelativeFor) { if (state.addRelativeFor == null) Verwandtenwahl.imBlatt = false }
            // Aus dem Personenblatt angefragt: Dialog im Blatt, sonst im Hauptfenster (er laege sonst verdeckt dahinter)
            val imBlatt = sheetOpen && state.detail != null && Verwandtenwahl.imBlatt
            if (!imBlatt) verwandtenDialog()

            sheetOpenF.Vorn { if (sheetOpen && state.detail != null) PersonSheet(state, viewModel, openWeb, onClose = { sheetOpen = false }, onQuelle = if (quellenApi) ({ quellen = it }) else null,
                dialoge = { if (imBlatt) verwandtenDialog() }) }
        }
        quellenF.Vorn { quellen?.let { start -> if (state.tree != null) QuellenFenster(state, viewModel, start, openWeb, onClose = { quellen = null }, onBlatt = openSheet) } }
        orteF.Vorn { orte?.let { start -> if (state.tree != null) OrteFenster(state, viewModel, start, openWeb, onClose = { orte = null; orteBereinigen = false }, onBlatt = openSheet, bereinigen = orteBereinigen,
            onQuelle = if (quellenApi) ({ quellen = it }) else null) } }
        if (goTo) GoToDialog(state, viewModel, openWeb, onClose = { goTo = false })
        LoeschRueckfrage(viewModel)
        MetaSucheDialog(festhalten = if (state.info.hat(de.bgghome.webtrees.nativ.api.API_SOURCES)) { d, ereignis, quelle, adresse ->
            viewModel.fundstelleFesthalten(d.person.xref, ereignis?.id, quelle, adresse)
        } else null)
        GedcomAnsicht.xref?.let { x -> state.tree?.let { t -> GedcomTextFenster(viewModel, t.name, x, openWeb, onClose = { GedcomAnsicht.xref = null }) } }
        Anfuegewahl.person?.let { z -> state.tree?.let { t -> if (t.canEdit) AnfuegenDialog(z, viewModel, t.name, onClose = { Anfuegewahl.person = null }) } }
        listeF.Vorn { liste?.let { art -> ListenFenster(art, state, viewModel, onClose = { liste = null }) } }
        HilfeFenster()
        if (startperson) StartpersonDialog(state, viewModel, onClose = { startperson = false })
        if (ortsanzeige) OrtsanzeigeDialog(onDismiss = { ortsanzeige = false })
        if (startFrage) StartpersonFrage(state, viewModel, onClose = {
            startFrage = false; state.tree?.let { DeskLayout.prefs.putBoolean("startfrage_" + it.name, true) }
        })
        merklisteF.Vorn { if (merkliste) MerklisteFenster(state, viewModel, openSheet, onClose = { merkliste = false }) }
        tafelF.Vorn { tafel?.let { art -> if (state.root != null) TafelFenster(state, viewModel, art, onClose = { tafel = null }) } }
        buchF.Vorn { if (buch && state.root != null) BuchFenster(state, viewModel, onClose = { buch = false }) }
        pruefungF.Vorn { if (pruefung && state.tree != null) PruefFenster(state, viewModel, openSheet, onClose = { pruefung = false },
            onOrteBereinigen = if (orteApi && state.tree?.canEdit == true && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME)) ({ orteBereinigen = true; orte = "" }) else null,
            onZusammenfuehren = if (mergeApi) ({ zusammenPaar = it }) else null,
            onAufgabe = if (stufe30 && state.tree?.canEdit == true) ({ aufgabeNeu = it }) else null) }
        aufgabenF.Vorn { if (aufgaben && state.tree != null) AufgabenFenster(state, viewModel, openSheet, onClose = { aufgaben = false }) }
        aenderungenF.Vorn { if (aenderungen && state.tree != null) AenderungenFenster(state, viewModel, openSheet, onClose = { aenderungen = false }) }
        dnaF.Vorn { if (dna && state.tree != null && state.root != null) DnaFenster(state, viewModel, openWeb, onClose = { dna = false }) }
        archivF.Vorn { if (archiv && archivDa) ArchivFenster(state, viewModel, openWeb, onClose = { archiv = false }) }
        if (sicherung) SicherungDialog(onClose = { sicherung = false })
        if (bilderSuchen) state.tree?.name?.let { BilderSuchenDialog(it, onClose = { geaendert -> bilderSuchen = false; if (geaendert) viewModel.refresh() }) }
        if (gedcomSpeichern) state.tree?.name?.let { GedcomSpeichernDialog(viewModel, it, onClose = { gedcomSpeichern = false }) }
        datumsrechnerF.Vorn { if (datumsrechner) DatumsrechnerFenster(onClose = { datumsrechner = false }) }
        kirchenjahrF.Vorn { if (kirchenjahr) KirchenjahrFenster(onClose = { kirchenjahr = false }) }
        gedcomPruefenF.Vorn { if (gedcomPruefen) GedcomPruefenFenster(onClose = { gedcomPruefen = false }) }
        aufgabeNeu?.let { z -> state.tree?.let { t -> AufgabeDialog(z, viewModel, t.name, onClose = { ok -> aufgabeNeu = null; if (ok) viewModel.setRoot(z.xref, remember = false) }) } }
        sucheF.Vorn { if (suche && state.tree != null) SuchFenster(state, viewModel, openSheet, onTabelle = { tabelleAuswahl = it; tabelle = true }, onClose = { suche = false }) }
        tabelleF.Vorn { if (tabelle && state.tree != null) PersonenTabelle(state, viewModel, openSheet, openWeb, onClose = { tabelle = false; tabelleAuswahl = null }, vorauswahl = tabelleAuswahl,
            onZusammenfuehren = if (mergeApi) ({ zusammen = it }) else null) }
        zusammenF.Vorn { zusammen?.let { s -> if (state.tree != null) ZusammenfuehrenFenster(state, viewModel, s, openSheet, onClose = { zusammen = null }) } }
        zusammenPaar?.let { p -> state.tree?.let { t -> ZusammenfuehrenDialog(p, viewModel, t.name, onClose = { geaendert -> zusammenPaar = null; if (geaendert) viewModel.refresh() }) } }

        if (about) UeberDialog(state, viewModel, appName, onClose = { about = false })
        updateErgebnis?.let { e -> UpdateDialog(e, viewModel.versionName, onClose = { updateErgebnis = null }) }
        if (lokaleBaeume) LokaleBaeumeDialog(state, viewModel, onClose = { lokaleBaeume = false })
        if (Entwuerfe.beendenAnfrage) UngespeichertDialog(viewModel, onWeiter = { Entwuerfe.beendenAnfrage = false; onQuit() }, onAbbrechen = { Entwuerfe.beendenAnfrage = false })
    }
}

// ── Menueleiste ──────────────────────────────────────────────────────

/** Ob der Dialog "Neue Person ohne Verbindung" offen ist. */
internal object NeuePerson {
    var offen by mutableStateOf(false)
}

/** Die waehlbaren Aufbauten des Hauptfensters; die Wahl bleibt in den Desktop-Einstellungen. */
enum class DeskLayout {
    Navigator, TreeCentre, Family, Ofb, Kinship;

    companion object {
        val prefs = de.bgghome.webtrees.nativ.data.DesktopAblage("desk")
        // Das Verwandtschaftsbild braucht das Anordnungsprogramm; fehlt es, gilt der Navigator
        fun load(): DeskLayout = entries.firstOrNull { it.name == prefs.getString("layout", null) }?.takeIf { it != Kinship || VbildGraphviz.programm != null } ?: Navigator
        fun save(layout: DeskLayout) = prefs.putString("layout", layout.name)
    }
}

// ── Klassische Symbolleiste (Aufbau Navigator) ───────────────────────

/** Zurueck und Vor zwischen Zentralpersonen. */
class DeskNav(val kannZurueck: Boolean, val kannVor: Boolean, val zurueck: () -> Unit, val vor: () -> Unit)

/** Druck und PDF fuer die Zentralperson: Personenblatt und Ahnentafel. */
class DeskDruck(private val state: UiState, private val viewModel: AppViewModel, private val appName: String) {
    private val baum get() = state.tree?.title.orEmpty()
    private fun blatt(pdf: Boolean) {
        val d = state.detail?.takeIf { it.person.xref == state.root } ?: state.detail ?: return
        val titel = Texte.t(Res.string.desk_title_sheet, d.person.name)
        // Dieselbe Sichtbarkeit wie zuletzt unter Listen › Personenblatt gewaehlt (nur, wenn der Server sie meldet)
        val sicht = if (state.info.hat(de.bgghome.webtrees.nativ.api.API_ACCESS)) ListenWahl.laden(ListenArt.Personenblatt).sicht else Sichtbarkeit.Alle
        val doc = listenPdf(personenblattZeilen(personenblattFuer(d, sicht)), appName, baum + sichtZusatz(sicht))
        if (pdf) alsPdf(doc, titel) else drucken(doc, titel)
    }
    fun personenblatt() = blatt(false)
    fun personenblattPdf() = blatt(true)
}

/** Personentext in die Zwischenablage - fuer E-Mail oder Textverarbeitung. */
fun personentextKopieren(d: de.bgghome.webtrees.nativ.api.IndividualDetail) =
    inZwischenablage(personenblattZeilen(d).joinToString("\n") { "  ".repeat(it.einzug) + it.text })

/** Text in die Zwischenablage des Systems. */
fun inZwischenablage(text: String) {
    runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null) }
}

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

@Composable
internal fun DeskTree(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    val pedigree = state.pedigree
    val descendants = state.descendants
    val canEdit = state.tree?.canEdit == true

    LaunchedEffect(state.root, pedigree == null || descendants == null) {
        if (state.root != null && (pedigree == null || descendants == null)) viewModel.loadChart()
    }
    val siblings = if (state.showSiblings) state.siblings.orEmpty() else emptyMap()
    val cousins = state.showSiblings && state.showCousins
    val cousinSpouses = cousins && state.showCousinSpouses
    val layout = remember(pedigree, descendants, canEdit, siblings, cousins, cousinSpouses) {
        if (pedigree != null && descendants != null) TreeLayout.build(pedigree, descendants.tree, canEdit, siblings, cousins, cousinSpouses) else null
    }

    // Kontextmenue einer Karte: Person und Stelle des Rechtsklicks
    var menu by remember { mutableStateOf<Pair<Person, Offset>?>(null) }
    val density = LocalDensity.current

    Box(Modifier.fillMaxSize()) {
        FamilyTreeView(
            layout = layout,
            selected = state.selected,
            fullscreen = state.treeFullscreen,
            initialScale = 1f,
            compact = false,
            onToggleFullscreen = { viewModel.setTreeFullscreen(!state.treeFullscreen) },
            onPerson = { viewModel.select(it.xref) },
            onPlus = { viewModel.requestAddRelative(it.xref) },
            onExpand = viewModel::expandAncestors,
            onExpandDown = viewModel::expandDescendants,
            onCollapse = viewModel::collapseDescendants,
            onSecondary = { person, at -> viewModel.select(person.xref); menu = person to at },
            onOpen = { viewModel.setRoot(it.xref) },
            showFullscreen = true,
            feste = if (BaumFesteWahl.an.value) remember(state.anniversaries) { de.bgghome.webtrees.nativ.ui.tree.BaumFeste.aus(state.anniversaries) } else de.bgghome.webtrees.nativ.ui.tree.BaumFeste.KEINE,
        )
        menu?.let { (person, at) ->
            val offset = with(density) { DpOffset(at.x.toDp(), at.y.toDp()) }
            Box(Modifier.offset(offset.x, offset.y)) {
                DropdownMenu(expanded = true, onDismissRequest = { menu = null }) {
                    DropdownMenuItem(text = { Text(stringResource(Res.string.action_make_root)) }, onClick = { menu = null; viewModel.setRoot(person.xref) })
                    if (canEdit) {
                        DropdownMenuItem(text = { Text(stringResource(Res.string.action_add_relative)) }, onClick = { menu = null; viewModel.requestAddRelative(person.xref) })
                    }
                    // Merken wie im Navigator (Issue 84)
                    if (viewModel.bookmarksSupported && !person.isPrivate)
                        DropdownMenuItem(text = { Text(stringResource(if (viewModel.isBookmarked(person.xref)) Res.string.desk_bookmark_remove else Res.string.desk_bookmark_add)) }, onClick = { menu = null; viewModel.toggleBookmark(person.xref) })
                }
            }
        }
    }
}

// ── Statuszeile ──────────────────────────────────────────────────────

@Composable
internal fun StatusBar(state: UiState, version: String, appName: String) {
    val host = state.baseUrl.toHttpUrlOrNull()?.let { url -> url.host + (if (url.port != 80 && url.port != 443) ":${url.port}" else "") } ?: state.baseUrl
    val user = state.info?.user
    val who = if (user?.loggedIn == true) stringResource(Res.string.trees_signed_in_as, user.userName) else stringResource(Res.string.desk_guest)
    val parts = listOfNotNull(host.takeIf { it.isNotEmpty() }, state.tree?.title, state.tree?.individuals?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.desk_status_persons, it, it) },
        who, state.tree?.role?.let { roleLabel(it) },
        if (WtClient.isCleartext(state.baseUrl)) stringResource(Res.string.http_home_hint) else null)
    // Statuszeile im Fenstergrund, wie bei Programmen des Systems
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
            // Neuere Version (UpdatePruefung): eine Zeile, Klick oeffnet die Download-Seite, x ueberspringt diese Version
            UpdatePruefung.neueVersion.value?.let { v ->
                Tipp(stringResource(Res.string.desk_update_tip)) {
                    Text(stringResource(Res.string.desk_update_available, v) + " – " + stringResource(Res.string.desk_update_download),
                        Modifier.clickable { openBrowser(UpdatePruefung.seite) }.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
                Tipp(stringResource(Res.string.desk_update_skip)) {
                    Text("×", Modifier.clickable { UpdatePruefung.ueberspringen(v) }.padding(end = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("$appName $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Ballons (Geburtstag) und Herz (Hochzeitstag) im Baum: am PC nur auf Wunsch (Ansicht), von Haus aus bleibt der Baum
 * nuechtern. Gemerkt ueber die Sitzung hinaus.
 */
internal object BaumFesteWahl {
    val an = mutableStateOf(DeskLayout.prefs.getBoolean("baum_feste", false))
    fun setzen(wert: Boolean) { an.value = wert; DeskLayout.prefs.putBoolean("baum_feste", wert) }
}
