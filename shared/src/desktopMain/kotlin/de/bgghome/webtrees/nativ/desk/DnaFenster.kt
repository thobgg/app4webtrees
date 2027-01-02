package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.DnaAnsicht
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.setRoot
import org.jetbrains.compose.resources.stringResource

/*
 * DNA-Vererbungslinien (Erstellen > DNA-Vererbungslinien, nur mit dem Modul dna4webtrees auf dem Server): die Linien der Person, die beim Oeffnen
 * Proband war. Ein Klick auf eine Person der Liste macht sie im Hauptfenster zum Probanden; die Liste bleibt stehen,
 * bis man unten ausdruecklich von der neuen Person ausgeht - sonst waere sie nach jedem Klick weg. Wer bearbeiten darf,
 * traegt hier auch einen DNA-Test oder -Treffer fuer diese Person ein (DnaEintragen.kt).
 */
@Composable
fun DnaFenster(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: () -> Unit) {
    if (state.tree == null || state.root == null) return
    Window(
        onCloseRequest = onClose, title = stringResource(Res.string.dna_title) + " – " + state.tree?.title.orEmpty(),
        state = arbeitsfenster("fenster_dna", 640, 780),
        onPreviewKeyEvent = { e ->
            when {
                e.type == KeyEventType.KeyDown && e.key == Key.Escape -> { onClose(); true }
                e.type == KeyEventType.KeyDown && e.key == Key.F1 -> { Hilfe.oeffnen("listen"); true }
                else -> false
            }
        },
    ) {
        DnaInhalt(state, viewModel, openWeb, onClose)
    }
}
