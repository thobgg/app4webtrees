package de.bgghome.webtrees.nativ.desk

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
import de.bgghome.webtrees.nativ.res.Res
import de.bgghome.webtrees.nativ.res.desk_layout_family
import de.bgghome.webtrees.nativ.res.view_simple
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
 * Die vollstaendige Ansicht am grossen Tablet: Familienansicht und Personenblatt der PC-Oberflaeche. Ein Scan oder
 * Foto aus einer Medienreihe erscheint neben dem Blatt statt darueber - so bleibt die Vorlage beim Abschreiben sichtbar.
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

        Column(Modifier.fillMaxSize().background(ui.farben.fenster).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Knopf(stringResource(Res.string.view_simple), onEinfach)
                UiText(state.tree?.title.orEmpty(), Modifier.weight(1f), stil = ui.schrift.betont, zeilen = 1)
                if (blatt && detail != null) Knopf(stringResource(Res.string.desk_layout_family), blattSchliessen)
            }
            CompositionLocalProvider(LocalMedienOeffnen provides oeffnen) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (blatt && detail != null) PersonSheetInhalt(
                            state, viewModel, openWeb, onQuelle = null, einfach = einfach, onEinfach = { einfach = it; deskPrefs.putBoolean("blatt_einfach", it) },
                            canPrev = index > 0, canNext = index >= 0 && index < people.lastIndex, onStep = ::step,
                            onFirst = { step(-index) }, onLast = { step(people.lastIndex - index) }, onClose = blattSchliessen,
                            verwandte = !vorlage,
                        ) else DeskFamilie(state, viewModel, openWeb, openSheet = { xref -> viewModel.select(xref); blatt = true })
                    }
                    if (vorlage) {
                        Box(Modifier.fillMaxHeight().width(1.dp).background(ui.farben.flaecheRahmen))
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            state.pdf?.let { PdfViewer(it, onClose = viewModel::closePdf, onOpenWeb = openWeb) }
                                ?: state.viewer?.let { HauptBetrachter(state, viewModel, it) }
                        }
                    }
                }
            }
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
