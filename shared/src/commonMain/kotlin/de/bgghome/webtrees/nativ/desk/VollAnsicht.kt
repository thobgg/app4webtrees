package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import de.bgghome.webtrees.deskui.Umschalter
import de.bgghome.webtrees.deskui.Flaeche
import de.bgghome.webtrees.nativ.ui.Section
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
import de.bgghome.webtrees.nativ.ui.setSection
import de.bgghome.webtrees.nativ.ui.AppViewModel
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

/** [onEinfach] fuehrt zurueck zur einfachen Ansicht (Start, Baum, Suche, Fotos). */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun VollAnsicht(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onEinfach: () -> Unit) {
    DeskTheme {
        val ui = Ui.aktuell
        var blatt by remember { mutableStateOf(false) }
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
        val blattSchliessen: () -> Unit = { if (Entwuerfe.abschliessen(viewModel)) schliessenFragen = true else blatt = false }
        BackHandler(enabled = vorlage || blatt) {
            if (state.viewer != null) viewModel.closeViewer() else if (state.pdf != null) viewModel.closePdf() else blattSchliessen()
        }

        val detail = state.detail
        val people = state.people.filter { !it.isPrivate }
        val index = people.indexOfFirst { it.xref == state.selected }
        fun step(delta: Int) {
            if (index >= 0) people.getOrNull(index + delta)?.let { viewModel.select(it.xref) }
        }

        // Das Hauptfenster der PC-Oberflaeche: derselbe Arbeitsbereich, dieselben Aufbauten (soweit das Geraet sie kann)
        var layout by remember { mutableStateOf(DeskLayout.load()) }
        val aufbauten = remember { DeskLayout.entries.filter { Geraet.kann(it) } }
        val nav = rememberDeskNav(state, viewModel)
        var zoom by remember { mutableStateOf(deskPrefs.getString("zoom", null)?.toFloatOrNull() ?: 1f) }
        val suchfeld = remember { FocusRequester() }
        var geheZu by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { if (state.section != Section.Tree) viewModel.setSection(Section.Tree) }

        Column(Modifier.fillMaxSize().background(ui.farben.fenster).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Knopf(stringResource(Res.string.view_simple), onEinfach)
                Knopf(stringResource(Res.string.action_back), nav.zurueck, aktiv = nav.kannZurueck, symbol = Symbole.bild("zurueck"))
                Knopf(stringResource(Res.string.desk_forward), nav.vor, aktiv = nav.kannVor, symbol = Symbole.bild("vor"))
                UiText(state.tree?.title.orEmpty(), Modifier.weight(1f).padding(horizontal = 4.dp), stil = ui.schrift.betont, zeilen = 1)
                Knopf(stringResource(Res.string.desk_goto) + " …", { geheZu = true }, symbol = Symbole.bild("suchen"))
                Umschalter(aufbauten.map { stringResource(it.titel()) }, aufbauten.indexOf(layout), { i ->
                    layout = aufbauten[i]; DeskLayout.save(layout)
                    if (blatt) blattSchliessen()
                })
            }
            CompositionLocalProvider(LocalMedienOeffnen provides oeffnen) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // Der Arbeitsbereich bleibt unter Blatt und Vorlage stehen - beim Zurueckkehren steht alles, wo es war
                    Column(Modifier.fillMaxSize()) {
                        DeskHauptbereich(state, viewModel, openWeb, layout, suchfeld, openSheet = { xref -> viewModel.select(xref); blatt = true },
                            onSuche = { geheZu = true }, farben = emptyMap(), zoom = zoom, onZoom = { zoom = it; deskPrefs.putString("zoom", it.toString()) },
                            quelleOeffnen = null)
                    }
                    if (blatt && detail != null) Row(Modifier.fillMaxSize().background(ui.farben.fenster).pointerInput(Unit) {}) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            PersonSheetInhalt(
                                state, viewModel, openWeb, onQuelle = null, einfach = einfach, onEinfach = { einfach = it; deskPrefs.putBoolean("blatt_einfach", it) },
                                canPrev = index > 0, canNext = index >= 0 && index < people.lastIndex, onStep = ::step,
                                onFirst = { step(-index) }, onLast = { step(people.lastIndex - index) }, onClose = blattSchliessen,
                                verwandte = !vorlage,
                            )
                        }
                        if (vorlage) {
                            Box(Modifier.fillMaxHeight().width(1.dp).background(ui.farben.flaecheRahmen))
                            Box(Modifier.weight(1f).fillMaxHeight()) { Vorlage(state, viewModel, openWeb) }
                        }
                    } else if (vorlage) Box(Modifier.fillMaxSize().pointerInput(Unit) {}) { Vorlage(state, viewModel, openWeb) }
                }
            }
        }

        // "Gehe zu": die Personenliste mit Suchfeld; eine Wahl macht die Person zur Zentralperson
        if (geheZu) androidx.compose.ui.window.Dialog(onDismissRequest = { geheZu = false }) {
            val start = remember { state.root }
            LaunchedEffect(state.root) { if (state.root != start) geheZu = false }
            Flaeche(Modifier.size(420.dp, 600.dp)) { PersonIndex(state, viewModel, openWeb, remember { FocusRequester() }, Modifier.fillMaxSize()) }
        }

        // Vornamen des Baums zaehlen, sobald eine Person angelegt werden soll (Geschlecht vorschlagen)
        if (state.tree?.canEdit == true && state.addRelativeFor != null) LaunchedEffect(state.tree?.name) {
            state.tree?.name?.let { t -> withContext(Dispatchers.IO) { GeschlechtVorschlag.vorbereiten(viewModel.client, t) } }
        }
        VerwandtenDialog(state, viewModel)
        LoeschRueckfrage(viewModel)
        MetaSucheDialog(festhalten = if (state.info.hat(API_SOURCES)) { d, ereignis, quelle, adresse ->
            viewModel.fundstelleFesthalten(d.person.xref, ereignis?.id, quelle, adresse)
        } else null)
        Anfuegewahl.person?.let { z -> state.tree?.let { t -> if (t.canEdit) AnfuegenDialog(z, viewModel, t.name, onClose = { Anfuegewahl.person = null }) } }
        if (schliessenFragen) UngespeichertDialog(viewModel, onWeiter = { schliessenFragen = false; blatt = false }, onAbbrechen = { schliessenFragen = false })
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
