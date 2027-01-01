package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*

@Composable
fun PersonSheet(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: () -> Unit, onQuelle: ((String) -> Unit)? = null,
    /** Dialoge, die zu diesem Fenster gehoeren (Verwandte hinzufuegen aus dem Blatt) - so liegen sie vor ihm. */
    dialoge: @Composable () -> Unit = {},
) {
    val detail = state.detail
    val people = state.people.filter { !it.isPrivate }
    val index = people.indexOfFirst { it.xref == state.selected }
    fun step(delta: Int) {
        if (index >= 0) people.getOrNull(index + delta)?.let { viewModel.select(it.xref) }
    }
    val gesamt = state.tree?.individuals ?: people.size
    val title = (detail?.person?.let { registerName(it, "", "") }.orEmpty()) + if (index >= 0 && state.query.isEmpty()) "  [${index + 1} von $gesamt]" else ""
    // Einfacher Eingabemodus (Formular) oder vollstaendig (Tabelle); die Wahl bleibt gespeichert.
    var einfach by remember { mutableStateOf(DeskLayout.prefs.getBoolean("blatt_einfach", false)) }
    // Schliessen mit ungespeicherten Eingaben (auch bei anderen Personen): erst nachfragen.
    var schliessenFragen by remember { mutableStateOf(false) }
    // Beim Schliessen: Gueltiges wird still gespeichert; nur ein ungueltiges Datum haelt auf
    val schliessen: () -> Unit = { if (Entwuerfe.abschliessen(viewModel)) schliessenFragen = true else onClose() }

    Window(
        onCloseRequest = schliessen,
        title = title,
        state = arbeitsfenster("fenster_personenblatt", 1100, 820),
        onPreviewKeyEvent = { e ->
            if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                Key.Escape -> { schliessen(); true }
                Key.F1 -> { Hilfe.oeffnen("person"); true }
                Key.PageUp -> { step(-1); true }
                Key.PageDown -> { step(1); true }
                Key.MoveHome -> { if (e.isCtrlPressed) { step(-index); true } else false }
                Key.MoveEnd -> { if (e.isCtrlPressed) { step(people.lastIndex - index); true } else false }
                else -> false
            }
        },
        onKeyEvent = { e -> personKopierTaste(e, viewModel) },
    ) {
        DeskTheme {
            MitBetrachter(openWeb) {
                PersonSheetInhalt(
                    state, viewModel, openWeb, onQuelle, einfach, onEinfach = { einfach = it; DeskLayout.prefs.putBoolean("blatt_einfach", it) },
                    canPrev = index > 0, canNext = index >= 0 && index < people.lastIndex, onStep = ::step,
                    onFirst = { step(-index) }, onLast = { step(people.lastIndex - index) }, onClose = schliessen,
                )
            }
            dialoge()
            if (schliessenFragen) UngespeichertDialog(viewModel, onWeiter = { schliessenFragen = false; onClose() }, onAbbrechen = { schliessenFragen = false })
        }
    }
}
