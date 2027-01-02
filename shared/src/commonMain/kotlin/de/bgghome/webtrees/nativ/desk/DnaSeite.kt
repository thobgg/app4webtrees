package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.DnaAnsicht
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.setRoot
import org.jetbrains.compose.resources.stringResource

/**
 * Inhalt der DNA-Vererbungslinien ohne Fensterrahmen: die Linien der Person, die beim Oeffnen Proband war, darunter die
 * Knoepfe zum Eintragen eines Tests oder Treffers (nur wer bearbeiten darf).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DnaInhalt(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: () -> Unit) {
    val tree = state.tree?.name ?: return
    val proband = state.root ?: return
    var start by remember { mutableStateOf(proband) }
    // Eintragen: nur wer im Baum bearbeiten darf; das Modul prueft das Recht an der Person noch einmal
    var formular by remember { mutableStateOf<DnaFormular?>(null) }
    var stand by remember { mutableStateOf(0) }
    fun name(x: String) = state.detail?.takeIf { it.person.xref == x }?.person?.name ?: state.people.firstOrNull { it.xref == x }?.name ?: x
    val farben = MaterialTheme.colorScheme
    formular?.let { f -> DnaEintragenDialog(f, viewModel.client, tree, start, name(start), onClose = { gespeichert -> formular = null; if (gespeichert) stand++ }) }
    // Grund cremefarben, die Linien auf einer weissen Karte mit Schatten
    val karte = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    Surface(Modifier.fillMaxSize(), color = de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                DnaAnsicht(viewModel.client, tree, start, onPerson = { viewModel.setRoot(it) }, mitBaum = true, stand = stand, onLink = openWeb)
            }
            val knoepfe: @Composable () -> Unit = {
                if (proband != start) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.dna_from_selected, name(proband)), { start = proband }, symbol = Symbole.bild("proband"))
                if (state.tree.canEdit == true) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.dna_add_test), { formular = DnaFormular.Test }, symbol = Symbole.bild("neu"))
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.dna_add_match), { formular = DnaFormular.Treffer }, symbol = Symbole.bild("neu"))
                }
            }
            // Am Tablet brechen die Knoepfe um, wenn sie hochkant nicht nebeneinander passen; dort schliesst der Pfeil oben links
            if (LocalFinger.current) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { knoepfe() }
            else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                knoepfe()
                Spacer(Modifier.weight(1f))
                de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose)
            }
        }
    }
}

/** Seite "DNA-Vererbungslinien" der vollstaendigen Ansicht am Tablet. */
@Composable
internal fun DnaSeite(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: () -> Unit) {
    Arbeitsfenster(onCloseRequest = onClose, title = stringResource(Res.string.dna_title) + " – " + state.tree?.title.orEmpty(), name = "fenster_dna_seite", breite = 640, hoehe = 780) {
        DnaInhalt(state, viewModel, openWeb, onClose)
    }
}
