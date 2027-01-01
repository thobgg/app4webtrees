@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.key.key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.lokal.LokalBetrieb
import org.jetbrains.compose.resources.stringResource

/*
 * Kleine Fenster und Dialoge des Hauptfensters: Merkliste, Gehe zu, Update-Hinweis, Ueber.
 */

/** "Gehe zu": die Personenliste in einem kleinen Fenster; eine Wahl macht die Person zur Zentralperson. */
@Composable
internal fun GoToDialog(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val startRoot = remember { state.root }
    LaunchedEffect(state.root) { if (state.root != startRoot) onClose() }
    androidx.compose.ui.window.DialogWindow(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_goto),
        state = androidx.compose.ui.window.rememberDialogState(width = 380.dp, height = 560.dp),
        onPreviewKeyEvent = { e -> if (e.key == Key.Escape) { onClose(); true } else false },
    ) {
        DeskTheme {
            PersonIndex(state, viewModel, openWeb, focus, Modifier.fillMaxSize())
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        }
    }
}

/** Ergebnis von Hilfe > Jetzt nach Updates suchen. */
@Composable
internal fun UpdateDialog(e: UpdatePruefung.Ergebnis, eigene: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Res.string.desk_update_now).removeSuffix(" …")) },
        text = { Text(when (e) {
            is UpdatePruefung.Ergebnis.Neuer -> stringResource(Res.string.desk_update_available, e.version)
            UpdatePruefung.Ergebnis.Aktuell -> stringResource(Res.string.desk_update_latest, eigene)
            UpdatePruefung.Ergebnis.Fehler -> stringResource(Res.string.desk_update_failed)
        }) },
        confirmButton = { if (e is UpdatePruefung.Ergebnis.Neuer) DialogKnopf(onClick = { openBrowser(UpdatePruefung.seite); onClose() }, text = stringResource(Res.string.desk_update_download), haupt = true) },
        dismissButton = { DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close)) },
    )
}

@Composable
internal fun UeberDialog(state: UiState, viewModel: AppViewModel, appName: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = { onClose() },
        title = { Markenkopf(appName, groesse = 26) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Mit Build-Nummer wie im Namen der exe ("1.26.157"), damit man sieht, welches Paket laeuft
                val version = viewModel.versionName + (System.getProperty("wtand.build")?.let { ".$it" } ?: "")
                Text(stringResource(Res.string.desk_about_text, appName, version))
                Text(stringResource(Res.string.app_author), style = MaterialTheme.typography.bodySmall)
                state.info?.module?.takeIf { it.isNotEmpty() }?.let {
                    Text(stringResource(Res.string.menu_about_module, "api4webtrees $it"), style = MaterialTheme.typography.bodySmall)
                }
                state.archive?.modul?.takeIf { it.isNotEmpty() }?.let {
                    Text(stringResource(Res.string.menu_about_module, "Sammlungen $it"), style = MaterialTheme.typography.bodySmall)
                }
                // Stammbaum auf diesem PC (Stufe 4): mitgeliefertes webtrees nennen, sonst was im Paket fehlt
                val wt = LokalBetrieb.webtreesVersion()
                Text(
                    if (wt != null) stringResource(Res.string.desk_about_local, wt) else stringResource(Res.string.desk_about_local_missing, LokalBetrieb.fehlt()),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(Res.string.desk_about_unofficial, appName), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { DialogKnopf(onClick = { onClose() }, text = stringResource(Res.string.action_close), haupt = true) },
    )
}
