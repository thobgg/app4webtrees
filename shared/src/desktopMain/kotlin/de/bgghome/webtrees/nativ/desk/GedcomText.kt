package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberWindowState
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.api.API_GEDCOM
import de.bgghome.webtrees.nativ.api.GedcomRecord
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.res.Res
import de.bgghome.webtrees.nativ.res.action_close
import de.bgghome.webtrees.nativ.res.action_copy
import de.bgghome.webtrees.nativ.res.desk_gedcom_edit_web
import de.bgghome.webtrees.nativ.res.desk_gedcom_hint
import de.bgghome.webtrees.nativ.res.desk_gedcom_title
import de.bgghome.webtrees.nativ.res.desk_gedcom_loading
import de.bgghome.webtrees.nativ.res.msg_copied
import de.bgghome.webtrees.nativ.ui.meldung
import org.jetbrains.compose.resources.stringResource

/** Der Datensatz, dessen GEDCOM-Text gezeigt werden soll (aus Menue und Rechtsklick); null = Fenster zu. */
object GedcomAnsicht {
    var xref: String? by mutableStateOf(null)

    /** Ob der Server den Text diesem Benutzer fuer diesen Baum gibt - sonst erscheint der Menuepunkt nicht. */
    fun erlaubt(st: UiState) = st.info.hat(API_GEDCOM) && st.tree?.showGedcom == true
    fun erlaubt(viewModel: AppViewModel) = erlaubt(viewModel.uiState.value)
}

/**
 * GEDCOM-Text eines Datensatzes zum Ansehen: markierbar, mit Kopieren - geaendert wird hier nichts. Wer den Datensatz
 * bearbeiten darf, kommt ueber [openWeb] zur Rohtext-Seite von webtrees im Browser (nicht beim Stammbaum auf diesem PC).
 */
@Composable
fun GedcomTextFenster(viewModel: AppViewModel, tree: String, xref: String, openWeb: (String) -> Unit, onClose: () -> Unit) {
    val prefs = DeskLayout.prefs
    val zustand = rememberWindowState(width = (prefs.getString("gedcomtext_b", null)?.toFloatOrNull() ?: 760f).dp, height = (prefs.getString("gedcomtext_h", null)?.toFloatOrNull() ?: 720f).dp)
    LaunchedEffect(zustand) {
        snapshotFlow { zustand.size }.collect { g -> prefs.putString("gedcomtext_b", g.width.value.toString()); prefs.putString("gedcomtext_h", g.height.value.toString()) }
    }
    val ergebnis by produceState<Result<GedcomRecord>?>(null, tree, xref) { value = null; value = runCatching { viewModel.client.gedcomText(tree, xref) } }
    val satz = ergebnis?.getOrNull()
    val inWebtrees: (() -> Unit)? = if (satz?.canEdit == true && !de.bgghome.webtrees.nativ.lokal.LokalBetrieb.istLokal(viewModel.client.baseUrl))
        ({ runCatching { viewModel.client.url("/tree/$tree/edit-raw/$xref", emptyMap()).toString() }.getOrNull()?.let(openWeb); Unit }) else null
    Window(
        onCloseRequest = onClose, state = zustand,
        title = stringResource(Res.string.desk_gedcom_title) + " – " + (satz?.name?.takeIf(String::isNotBlank)?.let { "$it ($xref)" } ?: xref),
        onPreviewKeyEvent = { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onClose(); true } else false },
    ) {
        DeskTheme { GedcomTextInhalt(satz, ergebnis?.exceptionOrNull()?.let(::meldung), onClose, inWebtrees) }
    }
}

/** Inhalt des Fensters; [satz] und [fehler] beide null = es wird noch geladen. [inWebtrees] null = kein Knopf zum Bearbeiten. */
@Composable
internal fun GedcomTextInhalt(satz: GedcomRecord?, fehler: String?, onClose: () -> Unit, inWebtrees: (() -> Unit)? = null) {
    var kopiert by remember(satz) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.desk_gedcom_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small).padding(10.dp)) {
            when {
                satz != null -> SelectionContainer {
                    Text(satz.gedcom, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), softWrap = false,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()))
                }
                fehler != null -> Text(fehler, color = MaterialTheme.colorScheme.error)
                else -> Text(stringResource(Res.string.desk_gedcom_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (inWebtrees != null) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_gedcom_edit_web), inWebtrees, symbol = Symbole.bild("webtrees"))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            if (kopiert) Text(stringResource(Res.string.msg_copied), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_copy), { satz?.let { inZwischenablage(it.gedcom); kopiert = true } }, aktiv = satz != null)
            de.bgghome.webtrees.deskui.HauptKnopf(stringResource(Res.string.action_close), onClose)
        }
    }
}
