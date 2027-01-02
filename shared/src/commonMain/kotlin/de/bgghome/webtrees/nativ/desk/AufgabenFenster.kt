package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.saveable.rememberSaveable
import de.bgghome.webtrees.nativ.ui.meldung

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.TaskJson
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.setRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Forschungsaufgaben (Ansicht > Aufgaben, Strg+7, ab API-Stufe 30): alle Aufgaben des Baums als Liste - Datum,
 * Person oder Familie, Text, Bearbeiter. Es sind die Forschungsaufgaben von webtrees (Feld _TODO), also dieselben,
 * die im Browser der Block "Forschungsaufgaben" zeigt. Neue Aufgabe fuer den Probanden, Bearbeiten, Erledigt (=
 * loeschen). Haken "nur faellige" laesst Wiedervorlagen mit Datum in der Zukunft weg.
 */

/**
 * Auswahl ueber der Liste (Issue 105): Art, Status, Kategorie, Prioritaet, Bearbeiter - leer heisst "alle".
 * Gefiltert wird, was geladen ist; zur Wahl steht je Feld nur, was in den Aufgaben des Baums vorkommt.
 */
data class AufgabenFilter(val art: String = "", val status: String = "", val kategorie: String = "", val prioritaet: String = "", val bearbeiter: String = "") {
    val aktiv get() = this != AufgabenFilter()

    fun passt(t: TaskJson): Boolean =
        trifft(art, t.taskType) && trifft(status, t.status) && trifft(kategorie, t.category) && trifft(prioritaet, t.priority) && trifft(bearbeiter, t.user)

    private fun trifft(wahl: String, wert: String?) = wahl.isEmpty() || wahl.equals(wert?.trim(), ignoreCase = true)
}

/** Die Werte eines Felds, die in den Aufgaben vorkommen - ohne leere, ohne Doppelte (Gross/klein gleich), sortiert. */
internal fun aufgabenWerte(aufgaben: List<TaskJson>, feld: (TaskJson) -> String?): List<String> =
    aufgaben.mapNotNull { feld(it)?.trim()?.takeIf(String::isNotEmpty) }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

@Composable
fun AufgabenFenster(state: UiState, viewModel: AppViewModel, openSheet: (String) -> Unit, onClose: () -> Unit) {
    val tree = state.tree?.name ?: return
    var neu by remember { mutableIntStateOf(0) }
    var nurOffene by rememberSaveable { mutableStateOf(true) }
    var dialog by remember { mutableStateOf<AufgabeZiel?>(null) }
    var meldung by remember { mutableStateOf<String?>(null) }
    var filter by remember(tree) { mutableStateOf(AufgabenFilter()) }
    val scope = rememberCoroutineScope()
    val farben = MaterialTheme.colorScheme

    val alle by produceState<Result<List<TaskJson>>?>(null, tree, neu, nurOffene) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.tasks(tree, nurOffene).tasks } }
    }
    val liste = alle?.map { l -> l.filter(filter::passt) }

    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_tasks_window) + " – " + state.tree.title.orEmpty(),
        name = "fenster_aufgaben", breite = 900, hoehe = 600,
        onPreviewKeyEvent = { e ->
            when {
                e.type == KeyEventType.KeyDown && e.key == Key.Escape -> { onClose(); true }
                e.type == KeyEventType.KeyDown && e.key == Key.F1 -> { hilfeOeffnen("hauptfenster"); true }
                else -> false
            }
        },
    ) {
        // Grund cremefarben, die Liste auf einer weissen Karte mit Schatten
        val karte = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
        Surface(Modifier.fillMaxSize(), color = de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = nurOffene, onCheckedChange = { nurOffene = it })
                    Text(stringResource(Res.string.desk_tasks_open_only), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.weight(1f))
                    liste?.getOrNull()?.let { Text(pluralStringResource(Res.plurals.desk_tasks_count, it.size, it.size), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant) }
                }
                // Auswahl nach Art, Status, Kategorie, Prioritaet, Bearbeiter - je Feld nur, wenn es in den Aufgaben vorkommt
                alle?.getOrNull()?.let { a ->
                    val arten = aufgabenWerte(a) { it.taskType }; val stati = aufgabenWerte(a) { it.status }
                    val kategorien = aufgabenWerte(a) { it.category }; val prios = aufgabenWerte(a) { it.priority }; val leute = aufgabenWerte(a) { it.user }
                    val alleText = stringResource(Res.string.desk_search_all)
                    if (filter.aktiv || listOf(arten, stati, kategorien, prios).any { it.isNotEmpty() } || leute.size > 1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                            if (arten.isNotEmpty() || filter.art.isNotEmpty()) Wahl(stringResource(Res.string.desk_task_type), filter.art, listOf("") + arten, { aufgabenArt(it) ?: it.ifBlank { alleText } }) { filter = filter.copy(art = it) }
                            if (stati.isNotEmpty() || filter.status.isNotEmpty()) Wahl(stringResource(Res.string.desk_task_status), filter.status, listOf("") + stati, { aufgabenStatus(it) ?: it.ifBlank { alleText } }) { filter = filter.copy(status = it) }
                            if (kategorien.isNotEmpty() || filter.kategorie.isNotEmpty()) Wahl(stringResource(Res.string.desk_task_category), filter.kategorie, listOf("") + kategorien, { it.ifBlank { alleText } }) { filter = filter.copy(kategorie = it) }
                            if (prios.isNotEmpty() || filter.prioritaet.isNotEmpty()) Wahl(stringResource(Res.string.desk_task_priority), filter.prioritaet, listOf("") + prios, { it.ifBlank { alleText } }) { filter = filter.copy(prioritaet = it) }
                            if (leute.isNotEmpty() || filter.bearbeiter.isNotEmpty()) Wahl(stringResource(Res.string.desk_task_user), filter.bearbeiter, listOf("") + leute, { it.ifBlank { alleText } }) { filter = filter.copy(bearbeiter = it) }
                        }
                    }
                }
                meldung?.let { Text(it, color = farben.error, style = MaterialTheme.typography.bodySmall) }
                val finger = LocalFinger.current
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    // Hochkant am Tablet bliebe neben Datum und Knoepfen kaum Platz fuer den Text der Aufgabe
                    val schmal = finger && maxWidth < 760.dp
                    val l = liste
                    when {
                        l == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        l.isFailure -> Text(meldung(l.exceptionOrNull()), Modifier.padding(12.dp), color = farben.error)
                        l.getOrThrow().isEmpty() -> Text(stringResource(if (filter.aktiv) Res.string.desk_search_none_found else Res.string.desk_tasks_empty), Modifier.padding(16.dp), color = farben.onSurfaceVariant)
                        else -> {
                            val ls = rememberLazyListState()
                            LazyColumn(Modifier.fillMaxSize(), state = ls) {
                                itemsIndexed(l.getOrThrow(), key = { _, it -> it.record + "|" + it.factId }) { nummer, t ->
                                    AufgabeZeile(t, state.root, nummer, schmal,
                                        onKlick = { viewModel.setRoot(t.record) }, onDoppel = { openSheet(t.record) },
                                        onBearbeiten = { dialog = AufgabeZiel(t.record, t.name, t) },
                                        onErledigt = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { runCatching { viewModel.client.deleteFact(tree, t.record, t.factId) } }
                                                    .onSuccess { neu++ }.onFailure { meldung = meldung(it) }
                                            }
                                        })
                                }
                            }
                            ListenLeiste(ls)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val root = state.root
                    val name = state.detail?.person?.takeIf { it.xref == root }?.name ?: root.orEmpty()
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_task_new), { dialog = AufgabeZiel(root!!, name) }, aktiv = root != null && state.tree.canEdit == true, symbol = Symbole.bild("neu"))
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_check_rerun), { neu++ })
                    Spacer(Modifier.weight(1f))
                    if (!LocalFinger.current) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose)
                }
            }
        }
        dialog?.let { z -> AufgabeDialog(z, viewModel, tree, onClose = { gespeichert -> dialog = null; if (gespeichert) { neu++; viewModel.setRoot(z.xref, remember = false) } }) }
    }
}

@Composable
private fun AufgabeZeile(t: TaskJson, root: String?, nummer: Int, schmal: Boolean, onKlick: () -> Unit, onDoppel: () -> Unit, onBearbeiten: () -> Unit, onErledigt: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    // gestreift; Aufgaben des Probanden voll in Akzentfarbe mit heller Schrift
    val gewaehlt = t.record == root
    val schrift = if (gewaehlt) farben.onPrimary else farben.onSurface
    val zweit = if (gewaehlt) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().fokusRahmen().zeilenKlick(onDoppel = onDoppel, onKlick = onKlick)
            .background(if (gewaehlt) farben.primary else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!schmal) Text(t.date?.text ?: "–", Modifier.width(110.dp), style = MaterialTheme.typography.bodySmall, color = zweit)
        Column(Modifier.weight(1f)) {
            // Im schmalen Aufbau steht das Datum ueber dem Text statt in einer eigenen Spalte
            if (schmal) t.date?.text?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = zweit) }
            Text(t.text + if (t.pending) "  (" + stringResource(Res.string.desk_change_pending) + ")" else "", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = schrift, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(t.name + " (" + t.record + ")", t.user).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // GEDCOM-L (ab API-Stufe 34): Beschreibung, Einordnung, Termine, Archiv und Loesung
            AufgabeGedcomL(t, schrift, zweit)
        }
        ZeileOeffnen(onClick = onDoppel)
        // Im schmalen Aufbau der Stift statt des beschrifteten Knopfs
        if (schmal) Tipp(stringResource(Res.string.desk_task_edit).removeSuffix(" …")) {
            IconButton(onClick = onBearbeiten, modifier = Modifier.zielGroesse(32.dp)) {
                Icon(Icons.Default.Edit, stringResource(Res.string.desk_task_edit).removeSuffix(" …"), tint = zweit)
            }
        } else de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_task_edit), onBearbeiten, symbol = Symbole.bild("blatt"))
        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_task_done), onErledigt)
    }
}

/** Die GEDCOM-L-Felder einer Aufgabe in zwei, drei kleinen Zeilen; ohne diese Felder nichts. [schrift] und [zweit] setzen die Farben in einer hervorgehobenen Zeile. */
@Composable
internal fun AufgabeGedcomL(t: TaskJson, schrift: Color = Color.Unspecified, zweit: Color = Color.Unspecified) {
    val farben = MaterialTheme.colorScheme
    val neben = if (zweit != Color.Unspecified) zweit else farben.onSurfaceVariant
    val klein = MaterialTheme.typography.bodySmall
    t.description?.takeIf { it.isNotBlank() && it != t.text }?.let { Text(it, style = klein, color = schrift, maxLines = 3, overflow = TextOverflow.Ellipsis) }
    val teile = listOfNotNull(
        t.category?.takeIf(String::isNotBlank)?.let { stringResource(Res.string.desk_task_category) + ": " + it },
        t.priority?.takeIf(String::isNotBlank)?.let { stringResource(Res.string.desk_task_priority) + ": " + it },
        aufgabenArt(t.taskType)?.let { stringResource(Res.string.desk_task_type) + ": " + it },
        aufgabenStatus(t.status)?.let { stringResource(Res.string.desk_task_status) + ": " + it },
        t.reminder?.text?.takeIf(String::isNotBlank)?.let { stringResource(Res.string.desk_task_reminder) + ": " + it },
        t.completed?.text?.takeIf(String::isNotBlank)?.let { stringResource(Res.string.desk_task_completed) + " " + it },
        t.repository?.let { r -> stringResource(Res.string.desk_task_repository) + ": " + (r.name ?: r.xref) },
    )
    if (teile.isNotEmpty()) Text(teile.joinToString(" · "), style = klein, color = neben, maxLines = 2, overflow = TextOverflow.Ellipsis)
    t.solution?.takeIf(String::isNotBlank)?.let { Text(stringResource(Res.string.desk_task_solution) + ": " + it, style = klein, color = neben, maxLines = 3, overflow = TextOverflow.Ellipsis) }
}
