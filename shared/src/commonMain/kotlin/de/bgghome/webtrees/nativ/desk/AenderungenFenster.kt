package de.bgghome.webtrees.nativ.desk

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.ChangeEntry
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.meldung
import de.bgghome.webtrees.nativ.ui.setRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Letzte Aenderungen (Ansicht > Letzte Aenderungen, Strg+8, ab API-Stufe 30): der Aenderungsverlauf des Baums aus
 * webtrees - wer hat wann welchen Datensatz angelegt, geaendert oder geloescht, auch noch ausstehende Aenderungen.
 * Klick macht die Person zum Probanden, Doppelklick oeffnet das Personenblatt.
 */
@Composable
fun AenderungenFenster(state: UiState, viewModel: AppViewModel, openSheet: (String) -> Unit, onClose: () -> Unit) {
    val tree = state.tree?.name ?: return
    var neu by remember { mutableIntStateOf(0) }
    val farben = MaterialTheme.colorScheme
    val liste by produceState<Result<List<ChangeEntry>>?>(null, tree, neu) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.changes(tree, 200).changes } }
    }
    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_changes_window) + " – " + state.tree.title.orEmpty(),
        name = "fenster_aenderungen", breite = 820, hoehe = 600,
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
                val finger = LocalFinger.current
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    // Hochkant am Tablet bliebe neben Zeit, Nutzer und Art kaum Platz fuer den Namen
                    val schmal = finger && maxWidth < 760.dp
                    val l = liste
                    when {
                        l == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        l.isFailure -> Text(meldung(l.exceptionOrNull()), Modifier.padding(12.dp), color = farben.error)
                        l.getOrThrow().isEmpty() -> Text(stringResource(Res.string.desk_changes_empty), Modifier.padding(16.dp), color = farben.onSurfaceVariant)
                        else -> {
                            val ls = rememberLazyListState()
                            LazyColumn(Modifier.fillMaxSize(), state = ls) {
                                itemsIndexed(l.getOrThrow()) { i, e ->
                                    val person = e.type == "INDI"
                                    // gestreift; der Proband voll in Akzentfarbe mit heller Schrift
                                    val gewaehlt = e.xref == state.root
                                    val schrift = if (gewaehlt) farben.onPrimary else farben.onSurface
                                    val zweit = if (gewaehlt) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant
                                    Row(
                                        Modifier.fillMaxWidth().fokusRahmen()
                                            .zeilenKlick(enabled = person, onDoppel = { openSheet(e.xref) }) { viewModel.setRoot(e.xref) }
                                            .background(if (gewaehlt) farben.primary else if (i % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        val art = stringResource(when (e.action) { "created" -> Res.string.desk_change_created; "deleted" -> Res.string.desk_change_deleted; else -> Res.string.desk_change_updated })
                                        val name = e.name + "  (" + e.xref + ")" + if (e.pending) "  · " + stringResource(Res.string.desk_change_pending) else ""
                                        val fett = if (e.xref == state.root) FontWeight.SemiBold else FontWeight.Normal
                                        // Im schmalen Aufbau bekommt der Name die ganze Breite; Zeit, Nutzer und Art stehen klein darunter
                                        if (schmal) Column(Modifier.weight(1f)) {
                                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = fett, color = schrift, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(listOf(isoZeit(e.time), e.user, art).filter(String::isNotBlank).joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = zweit,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        } else {
                                            Text(isoZeit(e.time), Modifier.width(130.dp), style = MaterialTheme.typography.bodySmall, color = zweit)
                                            Text(e.user, Modifier.width(120.dp), style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(art, Modifier.width(90.dp), style = MaterialTheme.typography.bodySmall, color = schrift)
                                            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = fett, color = schrift, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        ZeileOeffnen(enabled = person) { openSheet(e.xref) }
                                    }
                                }
                            }
                            ListenLeiste(ls)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_check_rerun), { neu++ })
                    Spacer(Modifier.weight(1f))
                    if (!LocalFinger.current) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose)
                }
            }
        }
    }
}

/** "2026-10-05T14:49:45+02:00" -> "05.10.2026 14:49" in der Schreibweise der Oberflaeche. */
internal fun isoZeit(iso: String): String = runCatching {
    java.time.OffsetDateTime.parse(iso).toLocalDateTime()
        .format(java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT).withLocale(java.util.Locale.getDefault()))
}.getOrDefault(iso)
