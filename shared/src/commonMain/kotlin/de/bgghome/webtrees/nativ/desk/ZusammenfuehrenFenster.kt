package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.saveable.rememberSaveable
import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.meldung

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.MergeEntry
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TreeExport
import de.bgghome.webtrees.nativ.data.DUBLETTEN_REGELN
import de.bgghome.webtrees.nativ.data.Dublette
import de.bgghome.webtrees.nativ.pruefung.PruefOptionen
import de.bgghome.webtrees.nativ.pruefung.PruefTexte
import de.bgghome.webtrees.nativ.pruefung.Regelkatalog
import de.bgghome.webtrees.nativ.pruefung.pruefen
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Personen zusammenfuehren (Person > Personen zusammenfuehren ..., ab API-Stufe 29, nur Verwalter): Reiter "Moegliche
 * Doppelte" mit den Paaren aus den Pruefregeln 219 (gleicher Name, gleiches Ereignisdatum) und 228 (aehnlich), dazu
 * "Paar hinzufuegen" fuer alles, was die Regeln nicht finden; Reiter "Protokoll" mit allen Zusammenfuehrungen des
 * Baums und Rueckgaengig. Das eigentliche Zusammenfuehren laeuft im ZusammenfuehrenDialog.
 */
@Composable
fun ZusammenfuehrenFenster(state: UiState, viewModel: AppViewModel, start: String?, openSheet: (String) -> Unit, onClose: () -> Unit) {
    val tree = state.tree?.name ?: return
    var neu by remember { mutableStateOf(0) }
    var reiter by rememberSaveable { mutableStateOf(0) }
    var paar by remember { mutableStateOf<Dublette?>(null) }
    var hinzufuegen by rememberSaveable(start) { mutableStateOf(!start.isNullOrEmpty()) }
    var meldung by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val farben = MaterialTheme.colorScheme

    val baum by produceState<Result<TreeExport>?>(null, tree, neu) {
        value = null
        value = withContext(Dispatchers.IO) {
            runCatching { BaumSpeicher.ganz(viewModel.client, tree) }
        }
    }
    // Wie in der Plausibilitaetspruefung: deren Grenzwerte (Spanne der Regel 228), deren Schaetzen und deren Abhakliste
    val wahl = remember { PruefWahl(DeskLayout.prefs) }
    val ablage = remember { AbhakAblage() }
    var abhak by remember(neu) { mutableStateOf(ablage.laden()) }
    var zeigeAbgelehnte by remember { mutableStateOf(false) }
    val baumSchluessel = abhak.schluesselBaum(viewModel.client.baseUrl, tree)
    val abgehakt = abhak.fuer(baumSchluessel)
    val allePaare by produceState<List<Pair<Dublette, List<de.bgghome.webtrees.nativ.pruefung.Treffer>>>?>(null, baum) {
        val b = baum?.getOrNull() ?: run { value = null; return@produceState }
        value = withContext(Dispatchers.Default) {
            val aus = Regelkatalog.alle.map { it.id }.filter { it !in DUBLETTEN_REGELN }.toSet()
            de.bgghome.webtrees.nativ.data.dublettenMitTreffern(pruefen(b, PruefOptionen(grenzwerte = wahl.grenzwerte(), aus = aus, schaetzen = wahl.schaetzen, texte = PruefTexte.ausRessourcen(Sprache.aktiv))))
        }
    }
    val paare = allePaare?.filter { (_, t) -> t.any { it.schluessel !in abgehakt } }
    val abgelehnt = allePaare?.filter { (_, t) -> t.all { it.schluessel in abgehakt } }.orEmpty()
    // Ablehnen hakt alle Treffer des Paars ab, Zuruecknehmen loest sie wieder; vorher frisch laden, falls die Pruefung offen ist
    fun ablehnen(treffer: List<de.bgghome.webtrees.nativ.pruefung.Treffer>, zurueck: Boolean) {
        var l = ablage.laden()
        val schon = l.fuer(baumSchluessel)
        treffer.filter { (it.schluessel in schon) == zurueck }.forEach { l = l.umschalten(baumSchluessel, it, java.time.LocalDate.now().toString()) }
        abhak = l; ablage.sichern(l)
    }
    val protokoll by produceState<Result<List<MergeEntry>>?>(null, tree, neu) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.merges(tree).merges } }
    }

    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_merge_window) + " – " + state.tree.title.orEmpty(),
        name = "fenster_zusammenfuehren", breite = 980, hoehe = 680,
        onPreviewKeyEvent = { e ->
            when {
                e.type == KeyEventType.KeyDown && e.key == Key.Escape -> { onClose(); true }
                e.type == KeyEventType.KeyDown && e.key == Key.F1 -> { hilfeOeffnen("person"); true }
                else -> false
            }
        },
    ) {
        // Grund cremefarben, die Listen auf einer weissen Karte mit Schatten unter den Reitern
        val karte = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
        Surface(Modifier.fillMaxSize(), color = de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                de.bgghome.webtrees.deskui.Reiter(
                    listOf(
                        stringResource(Res.string.desk_merge_pairs) + (paare?.let { " (${it.size})" } ?: ""),
                        stringResource(Res.string.desk_merge_log) + (protokoll?.getOrNull()?.let { " (${it.size})" } ?: ""),
                    ),
                    reiter, { reiter = it }, Modifier.padding(start = 8.dp), bilder = listOf("verwandte", "verlauf").map(Symbole::bild),
                )
                Column(Modifier.weight(1f).fillMaxWidth().offset(y = (-9).dp).shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                meldung?.let { Text(it, Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp), color = farben.primary, style = MaterialTheme.typography.bodyMedium) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (reiter == 0) Paare(baum, paare, if (zeigeAbgelehnte) abgelehnt else emptyList(), openSheet, onPaar = { paar = it }, onAblehnen = ::ablehnen)
                    else Protokoll(protokoll, onRueckgaengig = { e ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { runCatching { viewModel.client.mergeUndo(tree, e.id, false) } }
                            meldung = r.fold(
                                onSuccess = { u -> if (u.ok) Texte.t(Res.string.desk_merge_undo_done, e.removedName) else Texte.t(Res.string.desk_merge_undo_blocked, u.changed.joinToString { it.name.ifBlank { it.xref } }) },
                                onFailure = { meldung(it) },
                            )
                            if (r.getOrNull()?.ok == true) { neu++; viewModel.refresh() }
                        }
                    })
                }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_merge_add), { hinzufuegen = true }, aktiv = baum?.getOrNull() != null, symbol = Symbole.bild("neu"))
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_check_rerun), { neu++ }, symbol = Symbole.bild("pruefung"))
                    if (reiter == 0 && abgelehnt.isNotEmpty()) de.bgghome.webtrees.deskui.Knopf(
                        if (zeigeAbgelehnte) stringResource(Res.string.desk_merge_rejected_hide) else stringResource(Res.string.desk_merge_rejected_show, abgelehnt.size),
                        { zeigeAbgelehnte = !zeigeAbgelehnte })
                    Spacer(Modifier.weight(1f))
                    if (!LocalFinger.current) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose)
                }
            }
        }
        paar?.let { p ->
            ZusammenfuehrenDialog(p, viewModel, tree, onClose = { geaendert -> paar = null; if (geaendert) { neu++; viewModel.refresh(); reiter = 0 } })
        }
        if (hinzufuegen) PaarWaehlen(
            erste = start?.takeIf { it.isNotEmpty() }?.let { x -> baum?.getOrNull()?.person(x) ?: Person(x, x) },
            suche = { q -> runCatching { viewModel.client.individuals(tree, q, 1).data }.getOrNull().orEmpty() },
            onDismiss = { hinzufuegen = false },
            onWahl = { a, b -> hinzufuegen = false; paar = Dublette(a.xref, b.xref, "", "${a.name} ← ${b.name}") },
        )
    }
}

@Composable
private fun Paare(
    baum: Result<TreeExport>?, paare: List<Pair<Dublette, List<de.bgghome.webtrees.nativ.pruefung.Treffer>>>?,
    abgelehnt: List<Pair<Dublette, List<de.bgghome.webtrees.nativ.pruefung.Treffer>>>,
    openSheet: (String) -> Unit, onPaar: (Dublette) -> Unit, onAblehnen: (List<de.bgghome.webtrees.nativ.pruefung.Treffer>, Boolean) -> Unit,
) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    val b = baum?.getOrNull()
    when {
        baum == null || (b != null && paare == null) -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        b == null -> Text(meldung(baum.exceptionOrNull()), Modifier.padding(12.dp), color = farben.error)
        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.desk_merge_hint), Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            val offen = paare.orEmpty().size
            val liste = paare.orEmpty() + abgelehnt
            if (liste.isEmpty()) Text(stringResource(Res.string.desk_merge_none), Modifier.padding(horizontal = 12.dp, vertical = 20.dp), color = farben.onSurfaceVariant)
            else BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // Hochkant am Tablet reicht die Breite nicht fuer Personen und Knoepfe nebeneinander
                val schmal = finger && maxWidth < 840.dp
                LazyColumn {
                    itemsIndexed(liste, key = { _, it -> it.first.schluessel }) { nummer, (p, treffer) ->
                        val weg = nummer >= offen
                        PaarZeile(p, b, nummer, openSheet, onPaar, weg, schmal) { onAblehnen(treffer, weg) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaarZeile(p: Dublette, b: TreeExport, nummer: Int, openSheet: (String) -> Unit, onPaar: (Dublette) -> Unit, abgelehnt: Boolean, schmal: Boolean, onAblehnen: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    var richtung by remember(p.schluessel) { mutableStateOf(p) }
    val a = b.person(richtung.bleibt); val z = b.person(richtung.geht)
    val personen: @Composable (Modifier) -> Unit = { ort ->
        Column(ort.alpha(if (abgelehnt) 0.55f else 1f)) {
            PersonText(a, richtung.bleibt, true, openSheet)
            PersonText(z, richtung.geht, false, openSheet)
            Text(p.text, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val knoepfe: @Composable () -> Unit = {
        Tipp(stringResource(Res.string.desk_merge_swap)) { TextButton(onClick = { richtung = richtung.umgedreht() }) { Text("⇅") } }
        // Nur Paare aus den Regeln lassen sich ablehnen; ein abgelehntes kommt mit demselben Knopf zurueck
        if (abgelehnt) OutlinedButton(onClick = onAblehnen, shape = MaterialTheme.shapes.small) { Text(stringResource(Res.string.desk_merge_restore)) }
        else {
            Tipp(stringResource(Res.string.desk_merge_reject_tip)) { TextButton(onClick = onAblehnen) { Text(stringResource(Res.string.desk_merge_reject)) } }
            OutlinedButton(onClick = { onPaar(richtung) }, shape = MaterialTheme.shapes.small) { Text(stringResource(Res.string.desk_merge_do)) }
        }
    }
    // gestreift wie die uebrigen Listen
    val zeile = Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).padding(horizontal = 10.dp, vertical = 6.dp)
    // Im schmalen Aufbau stehen die Knoepfe in einer eigenen Zeile unter den beiden Personen
    if (schmal) Column(zeile) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.regel, Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
            personen(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) { knoepfe() }
    } else Row(zeile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(p.regel, Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
        personen(Modifier.weight(1f))
        knoepfe()
    }
}

@Composable
private fun PersonText(p: Person?, xref: String, bleibt: Boolean, openSheet: (String) -> Unit) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (bleibt) stringResource(Res.string.desk_merge_keeps) else stringResource(Res.string.desk_merge_goes), Modifier.width(110.dp),
            style = MaterialTheme.typography.labelSmall, color = farben.onSurfaceVariant)
        // Punkt in der Geschlechtsfarbe; ohne Datensatz bleibt der Platz frei
        val bf = de.bgghome.webtrees.nativ.ui.treeColors
        if (p != null) Box(Modifier.padding(end = 8.dp).size(11.dp).background(bf.fillForSex(p.sex) ?: bf.forSex(p.sex), CircleShape).border(1.dp, bf.forSex(p.sex), CircleShape))
        else Spacer(Modifier.padding(end = 8.dp).size(11.dp))
        Text((p?.name ?: xref) + "  (" + xref + ")" + (p?.lifespan?.takeIf { it.isNotBlank() }?.let { "  $it" } ?: ""),
            // mit dem Finger in Zielhoehe, der Name darin senkrecht mittig
            Modifier.zielHoehe().clickable { openSheet(xref) }.then(if (finger) Modifier.wrapContentHeight() else Modifier), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bleibt) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Protokoll(protokoll: Result<List<MergeEntry>>?, onRueckgaengig: (MergeEntry) -> Unit) {
    val farben = MaterialTheme.colorScheme
    val liste = protokoll?.getOrNull()
    when {
        protokoll == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        liste == null -> Text(meldung(protokoll.exceptionOrNull()), Modifier.padding(12.dp), color = farben.error)
        liste.isEmpty() -> Text(stringResource(Res.string.desk_merge_log_none), Modifier.padding(horizontal = 12.dp, vertical = 20.dp), color = farben.onSurfaceVariant)
        else -> Box(Modifier.fillMaxSize()) {
            LazyColumn {
                itemsIndexed(liste, key = { _, it -> it.id }) { nummer, e ->
                    // gestreift; Zurueckgenommenes bleibt grau abgesetzt
                    Row(Modifier.fillMaxWidth().background(if (e.undone != null) farben.surfaceVariant.copy(alpha = 0.5f) else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(Res.string.desk_merge_log_entry, "${e.removedName} (${e.removed})", "${e.name} (${e.xref})"),
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(isoZeit(e.time), e.user.takeIf { it.isNotBlank() }, Texte.plural(Res.plurals.desk_merge_log_records, e.records, e.records),
                                e.undone?.let { stringResource(Res.string.desk_merge_undone) + " " + isoZeit(it) }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onRueckgaengig(e) }, enabled = e.undone == null, shape = MaterialTheme.shapes.small) { Text(stringResource(Res.string.desk_merge_undo)) }
                    }
                }
            }
        }
    }
}

/** Zwei Personen frei waehlen - fuer Doppelte, die die Regeln nicht finden (gleichnamige Kinder ohne Daten). */
@Composable
private fun PaarWaehlen(erste: Person?, suche: suspend (String) -> List<Person>, onDismiss: () -> Unit, onWahl: (Person, Person) -> Unit) {
    var a by remember { mutableStateOf(erste) }
    var b by remember { mutableStateOf<Person?>(null) }
    val farben = MaterialTheme.colorScheme
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.desk_merge_add)) },
        text = {
            Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.desk_merge_first), style = MaterialTheme.typography.labelLarge)
                PersonSuche(a, { a = it }, suche)
                Text(stringResource(Res.string.desk_merge_second), style = MaterialTheme.typography.labelLarge)
                PersonSuche(b, { b = it }) { q -> suche(q).filter { it.xref != a?.xref } }
                Text(stringResource(Res.string.desk_merge_add_hint), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            }
        },
        confirmButton = {
            DialogKnopf(enabled = a != null && b != null && a?.xref != b?.xref, onClick = { onWahl(a!!, b!!) }, text = stringResource(Res.string.desk_merge_do), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}
