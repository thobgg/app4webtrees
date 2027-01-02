package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.meldung

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.MediaJson
import de.bgghome.webtrees.nativ.api.SourceDetail
import de.bgghome.webtrees.nativ.api.SourceList
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Quellen (ab API-Stufe 18): links alle Quellen des Baums mit Suche, rechts die gewaehlte mit Autor, Publikation,
 * Archiv und Signatur, Text, Notizen, Medien und wer sie zitiert - Personen und Familien mit den Ereignissen.
 * Stufe 1 liest nur; anlegen und aendern geht vorerst in webtrees ("In webtrees oeffnen").
 */

@Composable
fun QuellenFenster(state: UiState, viewModel: AppViewModel, start: String?, openWeb: (String) -> Unit, onClose: () -> Unit, onBlatt: ((String) -> Unit)? = null) {
    val tree = state.tree?.name
    var neu by remember { mutableStateOf(0) }
    val liste by produceState<Result<SourceList>?>(null, tree, neu) {
        value = null
        if (tree != null) value = withContext(Dispatchers.IO) { runCatching { viewModel.client.sources(tree) } }
    }
    var suche by rememberSaveable { mutableStateOf("") }
    var gewaehlt by rememberSaveable(start) { mutableStateOf(start?.takeIf { it.isNotEmpty() }) }
    // Anderer Baum gewaehlt, waehrend das Fenster offen ist: die Quelle des alten Baums gilt nicht mehr
    var baumDavor by remember { mutableStateOf(tree) }
    if (baumDavor != tree) { baumDavor = tree; gewaehlt = null }
    val canEdit = state.tree?.canEdit == true
    var dialog by remember { mutableStateOf<QuellenDialog?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun neuLaden() { neu++ }
    val detail by produceState<Result<SourceDetail>?>(null, tree, gewaehlt, neu) {
        value = null
        val x = gewaehlt
        if (tree != null && x != null) value = withContext(Dispatchers.IO) { runCatching { viewModel.client.source(tree, x) } }
    }
    val finger = LocalFinger.current
    // Am Tablet kommt der Scan aus der Dateiwahl des Systems; sie antwortet spaeter, darum ist die Quelle gemerkt
    var scanZiel by rememberSaveable { mutableStateOf<String?>(null) }
    val dateiWahl = dateiwahlMehrere { dateien ->
        val x = scanZiel
        scanZiel = null
        if (x != null) scope.launch {
            runCatching { dateien.forEach { scanHochladen(viewModel.client, tree.orEmpty(), x, it) } }.onFailure { fehler = meldung(it) }
            neuLaden()
        }
    }
    // Rollstand der Liste: bleibt, wenn im schmalen Aufbau die Quelle an ihrer Stelle steht
    val listenStand = rememberLazyListState()

    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_sources_window) + " – " + state.tree?.title.orEmpty(),
        name = "fenster_quellen", breite = 1180, hoehe = 800,
        onPreviewKeyEvent = { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onClose(); true } else false },
    ) {
        DeskTheme { MitBetrachter(openWeb) {
            // Breite der Liste: am Trennstrich ziehen, gemerkt
            var listeBreite by remember { mutableStateOf(DeskLayout.prefs.getString("quellen_liste", null)?.toFloatOrNull() ?: 380f) }
            val dichte = androidx.compose.ui.platform.LocalDensity.current.density
            val farben = MaterialTheme.colorScheme
            val karte = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
            BoxWithConstraints(Modifier.fillMaxSize()) {
            // Hochkant am Tablet reicht die Breite nicht fuer beides: erst die Liste, nach der Wahl die Quelle an ihrer Stelle
            val schmal = finger && maxWidth < 900.dp
            ZurueckAmFinger(aktiv = schmal && gewaehlt != null) { gewaehlt = null }
            // Am Tablet laesst die Liste der Quelle daneben mindestens 320 dp, auch wenn sie im Querformat breiter gezogen wurde
            val listeDp = if (finger) listeBreite.coerceAtMost(maxWidth.value - 370f) else listeBreite
            // cremefarbener Grund, Liste und Quelle je auf einer weissen Karte mit Schatten
            Row(Modifier.fillMaxSize().background(de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background).padding(12.dp)) {
                // ── Liste ──
                if (!schmal || gewaehlt == null) Column((if (schmal) Modifier.weight(1f) else Modifier.width(listeDp.dp)).fillMaxHeight().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    Box(Modifier.fillMaxWidth().padding(10.dp)) {
                        BasicTextField(suche, { suche = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small).padding(8.dp))
                        if (suche.isEmpty()) Text(stringResource(Res.string.desk_sources_search), Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                    }
                    val alle = liste?.getOrNull()?.sources.orEmpty()
                    val treffer = if (suche.isBlank()) alle else alle.filter { q ->
                        listOf(q.title, q.author, q.publication, q.abbreviation, q.repository, q.callNumber).any { it.contains(suche.trim(), ignoreCase = true) }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.desk_sources_count, treffer.size, alle.size), Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (canEdit && alle.any { it.uses == 0 }) TextButton(onClick = { dialog = QuellenDialog.Unbenutzte }) { Text(stringResource(Res.string.desk_sources_unused), style = MaterialTheme.typography.labelMedium) }
                    }
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (canEdit) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_source_new), { dialog = QuellenDialog.Neu }, symbol = Symbole.bild("neu"))
                        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_repos_button), { dialog = QuellenDialog.Archive() })
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f)) {
                        val fehler = liste?.exceptionOrNull()
                        when {
                            fehler != null -> Text(meldung(fehler), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
                            liste == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                            else -> QuellenListe(treffer, gewaehlt, if (finger) listenStand else rememberLazyListState()) { gewaehlt = it }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (!finger) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_close), onClose, Modifier.align(Alignment.End).padding(6.dp), symbol = Symbole.bild("abbrechen"))
                }
                if (!schmal) Ziehgriff(onZiehen = { listeBreite = (listeBreite + it / dichte).coerceIn(220f, 720f) }) { DeskLayout.prefs.putString("quellen_liste", listeBreite.toString()) }

                // ── Die gewaehlte Quelle ──
                if (!schmal || gewaehlt != null) Box(Modifier.weight(1f).fillMaxHeight().shadow(3.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                    val d = detail
                    Column(Modifier.fillMaxSize()) {
                    if (schmal) {
                        ZurueckZeile { gewaehlt = null }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        gewaehlt == null -> Text(stringResource(Res.string.desk_sources_choose), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        d == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        d.exceptionOrNull() != null -> Text(meldung(d.exceptionOrNull()), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error)
                        else -> QuelleDetail(d.getOrThrow(), onPerson = { if (onBlatt != null) viewModel.setRoot(it) else viewModel.select(it) }, onMitte = { if (onBlatt != null) onBlatt(it) else viewModel.setRoot(it) }, hinweis = onBlatt != null, openWeb = openWeb, canEdit = canEdit,
                            onBearbeiten = { dialog = QuellenDialog.Bearbeiten(it) },
                            onArchiv = { dialog = QuellenDialog.Archive(it) },
                            onVorhanden = { dialog = QuellenDialog.Medium(it) },
                            onMediumLoesen = { q, m ->
                                scope.launch { runCatching { viewModel.client.saveSource(tree.orEmpty(), q.xref, de.bgghome.webtrees.nativ.api.SourceRequest(media = q.media.map { it.xref }.filter { it != m.xref }.distinct())) }.onSuccess { neuLaden() }.onFailure { fehler = meldung(it) } }
                            },
                            onLoeschen = { dialog = QuellenDialog.Loeschen(it) },
                            onDatei = { q ->
                                if (finger) { scanZiel = q.xref; dateiWahl() }
                                else dateiOeffnen(scanDialogTitel())?.let { datei ->
                                    scope.launch { runCatching { scanHochladen(viewModel.client, tree.orEmpty(), q.xref, datei) }.onSuccess { neuLaden() }.onFailure { fehler = meldung(it) } }
                                }
                            })
                    }
                    }
                    }
                    fehler?.let { Text(it, Modifier.align(Alignment.BottomStart).padding(12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
            }
            val t = tree.orEmpty()
            when (val dlg = dialog) {
                null -> {}
                QuellenDialog.Neu -> QuelleDialog(t, null, viewModel, onDismiss = { dialog = null }, onSaved = { gewaehlt = it; neuLaden() })
                is QuellenDialog.Bearbeiten -> QuelleDialog(t, dlg.quelle, viewModel, onDismiss = { dialog = null }, onSaved = { neuLaden() })
                is QuellenDialog.Loeschen -> {
                    val q = dlg.quelle; val n = q.individuals.size + q.families.size + q.moreIndividuals + q.moreFamilies
                    de.bgghome.webtrees.nativ.ui.ConfirmDialog(
                        title = stringResource(Res.string.desk_source_delete),
                        text = if (n > 0) pluralStringResource(Res.plurals.desk_source_delete_text, n, q.title, n) else stringResource(Res.string.desk_source_delete_unused_text, q.title),
                        confirm = stringResource(Res.string.desk_source_delete), onDismiss = { dialog = null },
                        onConfirm = { dialog = null; scope.launch { runCatching { viewModel.client.deleteRecord(t, q.xref) }.onSuccess { gewaehlt = null; neuLaden() }.onFailure { fehler = meldung(it) } } },
                    )
                }
                is QuellenDialog.Medium -> MedienWahlDialog(t, viewModel.client, dlg.quelle.media.map { it.xref }.toSet(), onDismiss = { dialog = null },
                    archive = state.archive, rechteXref = dlg.quelle.xref) { m ->
                    scope.launch { runCatching { viewModel.client.saveSource(t, dlg.quelle.xref, de.bgghome.webtrees.nativ.api.SourceRequest(media = (dlg.quelle.media.map { it.xref } + m.xref).distinct())) }.onSuccess { neuLaden() }.onFailure { fehler = meldung(it) } }
                }
                is QuellenDialog.Archive -> ArchiveDialog(t, viewModel, canEdit, openWeb, onQuelle = { gewaehlt = it }, onDismiss = { dialog = null }, vorwahl = dlg.vorwahl)
                QuellenDialog.Unbenutzte -> UnbenutzteDialog(t, liste?.getOrNull()?.sources.orEmpty(), viewModel, onDismiss = { dialog = null }, onFertig = { gewaehlt = null; neuLaden() })
            }
        } }
    }
}

/** Die Liste der Quellen: Titel, Zahl der Verweise, darunter Autor und Archiv mit Signatur; ein Klick waehlt. */
@Composable
internal fun QuellenListe(treffer: List<de.bgghome.webtrees.nativ.api.SourceSummary>, gewaehlt: String?, ls: LazyListState = rememberLazyListState(), onWahl: (String) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        val farben = MaterialTheme.colorScheme
        LazyColumn(Modifier.fillMaxSize(), state = ls) {
            itemsIndexed(treffer, key = { _, it -> it.xref }) { nummer, q ->
                val aktiv = q.xref == gewaehlt
                val schrift = if (aktiv) farben.onPrimary else farben.onSurface
                val zweit = if (aktiv) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant
                // gestreift, die gewaehlte Zeile voll in Akzentfarbe
                Column(Modifier.fillMaxWidth().background(if (aktiv) farben.primary else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
                    .fokusRahmen().zielHoehe().clickable { onWahl(q.xref) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(q.title.ifBlank { q.xref }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (aktiv) FontWeight.SemiBold else FontWeight.Normal, color = schrift, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${q.uses}", style = MaterialTheme.typography.labelMedium, color = zweit)
                    }
                    val unter = listOf(q.author, listOf(q.repository, q.callNumber).filter(String::isNotBlank).joinToString(", ")).filter(String::isNotBlank).joinToString(" · ")
                    if (unter.isNotBlank()) Text(unter, style = MaterialTheme.typography.bodySmall, color = zweit,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        ListenLeiste(ls)
    }
}

private sealed interface QuellenDialog {
    data object Neu : QuellenDialog
    data class Bearbeiten(val quelle: SourceDetail) : QuellenDialog
    data class Loeschen(val quelle: SourceDetail) : QuellenDialog
    data object Unbenutzte : QuellenDialog
    /** vorwahl: dieser Aufbewahrungsort ist beim Oeffnen gewaehlt (Klick auf seinen Namen an einer Quelle). */
    data class Archive(val vorwahl: String? = null) : QuellenDialog
    data class Medium(val quelle: SourceDetail) : QuellenDialog
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuelleDetail(
    q: SourceDetail, onPerson: (String) -> Unit, onMitte: (String) -> Unit, openWeb: (String) -> Unit, canEdit: Boolean = false,
    /** Unter "Zitiert von" sagen, was Klick und Doppelklick tun: Proband im Hauptfenster, Personenblatt. */
    hinweis: Boolean = false,
    onBearbeiten: (SourceDetail) -> Unit = {}, onLoeschen: (SourceDetail) -> Unit = {}, onDatei: (SourceDetail) -> Unit = {},
    onVorhanden: (SourceDetail) -> Unit = {}, onMediumLoesen: (SourceDetail, MediaJson) -> Unit = { _, _ -> },
    /** Klick auf den Aufbewahrungsort oeffnet dessen Eintrag (Adresse, Quellen dort); ohne diesen Weg bleibt er Text. */
    onArchiv: ((String) -> Unit)? = null,
) {
    val scroll = rememberScrollState()
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Titel in eigener Zeile: neben den Knoepfen bliebe ihm bei schmalem Fenster kaum Platz
            Text(q.title.ifBlank { q.xref }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canEdit && q.canEdit) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_edit), { onBearbeiten(q) }, symbol = Symbole.bild("blatt"))
                    Tipp(stringResource(Res.string.tipp_source_from_file)) { de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_source_add_file), { onDatei(q) }, symbol = Symbole.bild("neu")) }
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_source_delete), { onLoeschen(q) }, symbol = Symbole.bild("loeschen"))
                }
            }
            @Composable
            fun Zeile(label: StringResource, wert: String) {
                if (wert.isBlank()) return
                Row { Text(stringResource(label), Modifier.width(140.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                    Text(wert, style = MaterialTheme.typography.bodyMedium) }
            }
            Zeile(Res.string.desk_source_author, q.author)
            Zeile(Res.string.desk_source_publication, q.publication)
            Zeile(Res.string.desk_source_abbreviation, q.abbreviation)
            q.repositories.forEach { r ->
                val wert = r.name
                if (onArchiv == null || r.xref.isBlank() || wert.isBlank()) Zeile(Res.string.desk_source_repository, wert)
                else Row(verticalAlignment = if (finger) Alignment.CenterVertically else Alignment.Top) { Text(stringResource(Res.string.desk_source_repository), Modifier.width(140.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                    Text(wert, Modifier.zielHoehe().clickable { onArchiv(r.xref) }.then(if (finger) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier), style = MaterialTheme.typography.bodyMedium, color = farben.primary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline) }
                Zeile(Res.string.desk_source_call_number, r.callNumber)
            }
            Zeile(Res.string.desk_source_id, q.xref)
            if (!q.data.leer) {
                Abschnitt(Res.string.source_data)
                q.data.events.forEach { e -> Text(e.zeile(), style = MaterialTheme.typography.bodyMedium) }
                Zeile(Res.string.source_data_agency, q.data.agency)
                q.data.notes.forEach { de.bgghome.webtrees.nativ.ui.NotizText(it, style = MaterialTheme.typography.bodyMedium) }
            }
            if (q.text.isNotBlank()) { Abschnitt(Res.string.desk_source_text); Text(q.text, style = MaterialTheme.typography.bodyMedium) }
            if (q.notes.isNotEmpty()) { Abschnitt(Res.string.desk_tab_notes); q.notes.forEach { de.bgghome.webtrees.nativ.ui.NotizText(it, style = MaterialTheme.typography.bodyMedium) } }
            if (q.media.isNotEmpty() || (canEdit && q.canEdit)) {
                Abschnitt(Res.string.tab_media)
                if (q.media.isNotEmpty()) MedienReihe(q.media, openWeb, onLoesen = if (canEdit && q.canEdit) ({ m -> onMediumLoesen(q, m) }) else null)
                if (canEdit && q.canEdit) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_media_existing), { onVorhanden(q) }, symbol = Symbole.bild("fotos"))
            }

            Abschnitt(Res.string.desk_source_cited_by)
            if (q.individuals.isEmpty() && q.families.isEmpty()) Text(stringResource(Res.string.desk_source_unused), color = farben.onSurfaceVariant)
            else if (hinweis && q.individuals.isNotEmpty()) Text(stringResource(if (finger) Res.string.desk_place_person_hint_sheet_touch else Res.string.desk_place_person_hint_sheet), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            // gestreifte Zeilen ohne Zwischenabstand, vorn der Punkt in der Geschlechtsfarbe
            val bf = de.bgghome.webtrees.nativ.ui.treeColors
            if (q.individuals.isNotEmpty()) Column(Modifier.fillMaxWidth()) { q.individuals.forEachIndexed { nummer, p ->
                Row(Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
                    .fokusRahmen().zeilenKlick(enabled = !p.isPrivate, onDoppel = { onMitte(p.xref) }) { onPerson(p.xref) }
                    .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(11.dp).background(bf.fillForSex(p.sex) ?: bf.forSex(p.sex), androidx.compose.foundation.shape.CircleShape).border(1.dp, bf.forSex(p.sex), androidx.compose.foundation.shape.CircleShape))
                    Text(registerName(p.person(), stringResource(Res.string.person_private), stringResource(Res.string.person_no_name)) + jahre(p.person()).let { if (it.isNotEmpty()) "  $it" else "" },
                        Modifier.weight(3f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.facts.joinToString(", "), Modifier.weight(2f), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (hinweis) ZeileOeffnen(enabled = !p.isPrivate) { onMitte(p.xref) }
                }
            } }
            if (q.moreIndividuals > 0) Text(stringResource(Res.string.desk_source_more, q.moreIndividuals), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            if (q.families.isNotEmpty()) Column(Modifier.fillMaxWidth()) { q.families.forEachIndexed { nummer, f ->
                // Mit dem Finger teilen sich Name und Ereignisse die Breite wie bei den Personen; die feste Spalte waere hochkant zu breit
                Row(Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = if (finger) Arrangement.spacedBy(8.dp) else Arrangement.Start) {
                    Text(f.name, if (finger) Modifier.weight(3f) else Modifier.width(320.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.facts.joinToString(", "), if (finger) Modifier.weight(2f) else Modifier, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                }
            } }
            if (q.moreFamilies > 0) Text(stringResource(Res.string.desk_source_more, q.moreFamilies), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
        }
        SenkrechteLeiste(scroll)
    }
}

@Composable
private fun Abschnitt(titel: StringResource) {
    de.bgghome.webtrees.deskui.Abschnitt(stringResource(titel), Modifier.padding(top = 10.dp))
}
