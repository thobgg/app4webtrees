package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import de.bgghome.webtrees.nativ.res.Res
import de.bgghome.webtrees.nativ.res.action_cancel
import de.bgghome.webtrees.nativ.res.note_apply
import org.jetbrains.compose.resources.stringResource

/**
 * Ein langer Text (Biografie, Lebenslauf als Notiz) in einem eigenen Fenster, das sich frei vergroessern laesst und
 * seine Groesse behaelt. [onUebernehmen] gibt den Text an das Feld zurueck, aus dem er kam - gespeichert wird dort.
 */
@Composable
internal actual fun GrossesTextfenster(titel: String, text: String, onSchliessen: () -> Unit, onUebernehmen: (String) -> Unit) {
    val prefs = DeskLayout.prefs
    val zustand = rememberDialogState(width = (prefs.getString("textfenster_b", null)?.toFloatOrNull() ?: 900f).dp, height = (prefs.getString("textfenster_h", null)?.toFloatOrNull() ?: 700f).dp)
    LaunchedEffect(zustand) {
        snapshotFlow { zustand.size }.collect { g -> prefs.putString("textfenster_b", g.width.value.toString()); prefs.putString("textfenster_h", g.height.value.toString()) }
    }
    var wert by remember { mutableStateOf(text) }
    val fokus = remember { FocusRequester() }
    DialogWindow(
        onCloseRequest = onSchliessen, title = titel, state = zustand, resizable = true,
        onPreviewKeyEvent = { e -> if (e.key == Key.Escape) { onSchliessen(); true } else false },
    ) {
        DeskTheme {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(wert, { wert = it }, Modifier.weight(1f).fillMaxWidth().focusRequester(fokus))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_cancel), onSchliessen, symbol = Symbole.bild("abbrechen"))
                    de.bgghome.webtrees.deskui.HauptKnopf(stringResource(Res.string.note_apply), { onUebernehmen(wert) }, aktiv = wert != text)
                }
            }
            LaunchedEffect(Unit) { runCatching { fokus.requestFocus() } }
        }
    }
}
