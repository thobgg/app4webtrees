package de.bgghome.webtrees.nativ.desk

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.API_SOURCE_DATA
import de.bgghome.webtrees.nativ.api.QUELLE_EREIGNISARTEN
import de.bgghome.webtrees.nativ.api.RepositorySummary
import de.bgghome.webtrees.nativ.api.SourceDataEventRequest
import de.bgghome.webtrees.nativ.api.SourceDataType
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.api.quelleDatenAnfrage
import de.bgghome.webtrees.nativ.ui.DateInput
import de.bgghome.webtrees.nativ.ui.DateInputState
import de.bgghome.webtrees.nativ.api.SourceDetail
import de.bgghome.webtrees.nativ.api.SourceRequest
import de.bgghome.webtrees.nativ.api.SourceSummary
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Field
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Quellen und Archive pflegen (Stufe 3, API-Stufe 18): Quelle anlegen und aendern (nur geaenderte Felder gehen an
 * den Server), Archiv waehlen oder neu anlegen, Scan einer Quelle hinzufuegen, Quelle aus einer Datei anlegen.
 */

private const val NEUES_ARCHIV = "\u0000neu"

/**
 * Quelle neu anlegen ([alt] null) oder aendern. [onSaved] bekommt die Kennung der Quelle. Beim Aendern gehen nur
 * geaenderte Felder an den Server; alles Uebrige (Medien, weitere Archive, Notiz-Datensaetze) bleibt.
 */
@Composable
fun QuelleDialog(tree: String, alt: SourceDetail?, viewModel: AppViewModel, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    var titel by remember { mutableStateOf(alt?.title.orEmpty()) }
    var autor by remember { mutableStateOf(alt?.author.orEmpty()) }
    var publikation by remember { mutableStateOf(alt?.publication.orEmpty()) }
    var kurz by remember { mutableStateOf(alt?.abbreviation.orEmpty()) }
    var text by remember { mutableStateOf(alt?.text.orEmpty()) }
    var notiz by remember { mutableStateOf(alt?.notes?.firstOrNull().orEmpty()) }
    var archiv by remember { mutableStateOf(alt?.repositories?.firstOrNull()?.xref.orEmpty()) }
    var neuesArchiv by remember { mutableStateOf("") }
    var signatur by remember { mutableStateOf(alt?.callNumber.orEmpty()) }
    var speichert by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // Inhalt der Quelle (1 DATA): nur, wenn der Server ihn liest und schreibt
    val mitDaten = viewModel.state.value.info.hat(API_SOURCE_DATA)
    val bloecke = remember { androidx.compose.runtime.mutableStateListOf<DatenBlock>().apply { alt?.data?.events?.forEach { add(DatenBlock(it.types, it.date?.gedcom.orEmpty(), it.date?.text.orEmpty(), it.place)) } } }
    var behoerde by remember { mutableStateOf(alt?.data?.agency.orEmpty()) }
    val ssn = stringResource(Res.string.source_data_ssn)
    val orte: de.bgghome.webtrees.nativ.ui.PlaceSuggest = remember(tree) {
        { q -> try { viewModel.client.places(tree, q).data } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() } }
    }
    val arten by produceState<List<SourceDataType>>(emptyList(), tree, mitDaten) {
        if (!mitDaten) return@produceState
        val namen = withContext(Dispatchers.IO) {
            runCatching { (viewModel.client.tags(tree, "INDI", alle = true).data + viewModel.client.tags(tree, "FAM", alle = true).data).associate { it.tag to it.label } }.getOrDefault(emptyMap())
        }
        value = QUELLE_EREIGNISARTEN.map { SourceDataType(it, namen[it]?.ifBlank { null } ?: if (it == "SSN") ssn else it) }.sortedBy { it.label.lowercase() }
    }
    val archive by produceState<List<RepositorySummary>?>(null, tree) {
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.repositories(tree).repositories }.getOrDefault(emptyList()) }
    }
    val keins = stringResource(Res.string.desk_repo_none); val neu = stringResource(Res.string.desk_repo_new)
    val namen = listOf(keins) + archive.orEmpty().map { it.name.ifBlank { it.xref } } + listOf(neu)
    val gewaehltName = when (archiv) { "" -> keins; NEUES_ARCHIV -> neu; else -> archive?.firstOrNull { it.xref == archiv }?.name ?: archiv }

    fun anfrage(repoXref: String): SourceRequest {
        val altRepo = alt?.repositories?.firstOrNull()?.xref.orEmpty()
        fun f(neuW: String, altW: String?) = neuW.trim().takeIf { alt == null || it != altW.orEmpty() }?.let { if (alt == null) it.ifEmpty { null } else it }
        return SourceRequest(
            title = f(titel, alt?.title), author = f(autor, alt?.author), publication = f(publikation, alt?.publication),
            abbreviation = f(kurz, alt?.abbreviation), text = f(text, alt?.text), note = f(notiz, alt?.notes?.firstOrNull()),
            repository = repoXref.takeIf { alt == null && it.isNotEmpty() || alt != null && it != altRepo },
            callNumber = f(signatur, alt?.callNumber),
            data = if (mitDaten) quelleDatenAnfrage(alt?.data, bloecke.map { it.eintrag() }, behoerde) else null,
        )
    }

    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (alt == null) Res.string.desk_source_new else Res.string.desk_source_edit)) },
        text = {
            val finger = LocalFinger.current
            // Mit mehreren Einträgen unter "Inhalt der Quelle" wird die linke Spalte lang: sichtbare Bildlaufleiste
            val linksRollen = rememberScrollState()
            val angaben: @Composable () -> Unit = {
                Field(titel, { titel = it }, Res.string.desk_source_title, hint = Res.string.desk_source_title_hint)
                Field(autor, { autor = it }, Res.string.desk_source_author)
                Field(publikation, { publikation = it }, Res.string.desk_source_publication, hint = Res.string.desk_source_publication_hint)
                Field(kurz, { kurz = it }, Res.string.desk_source_abbreviation)
                Einstellung(stringResource(Res.string.desk_source_repository)) {
                    Auswahl(gewaehltName, namen) { w ->
                        archiv = when (w) { keins -> ""; neu -> NEUES_ARCHIV; else -> archive?.firstOrNull { (it.name.ifBlank { it.xref }) == w }?.xref.orEmpty() }
                    }
                }
                if (archiv == NEUES_ARCHIV) Field(neuesArchiv, { neuesArchiv = it }, Res.string.desk_repo_name)
                if (archiv.isNotEmpty()) Field(signatur, { signatur = it }, Res.string.desk_source_call_number, hint = Res.string.desk_source_call_number_hint)
                if (mitDaten) QuelleDatenAbschnitt(bloecke, behoerde, { behoerde = it }, arten, orte)
            }
            val textUndNotiz: @Composable () -> Unit = {
                Field(text, { text = it }, Res.string.desk_source_text, hint = Res.string.desk_source_text_hint, minLines = 8)
                Field(notiz, { notiz = it }, Res.string.fact_note, minLines = 4)
            }
            val meldungZeile: @Composable () -> Unit = {
                fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
            // Zwei Spalten: links die Angaben zur Quelle, rechts Text und Notiz mit Platz
            val zweispaltig: @Composable () -> Unit = {
                Row(Modifier.width(980.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(Modifier.weight(1f)) {
                        Column(Modifier.verticalScroll(linksRollen).padding(end = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { angaben() }
                        SenkrechteLeiste(linksRollen)
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        textUndNotiz()
                        meldungZeile()
                    }
                }
            }
            if (finger) BoxWithConstraints {
                // Hochkant am Tablet waeren zwei Spalten zu eng: alles untereinander in einem Rollbereich, die Meldung bleibt darunter stehen
                if (maxWidth < 840.dp) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f, fill = false)) {
                        Column(Modifier.fillMaxWidth().verticalScroll(linksRollen), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            angaben()
                            textUndNotiz()
                        }
                        SenkrechteLeiste(linksRollen)
                    }
                    meldungZeile()
                } else zweispaltig()
            } else zweispaltig()
        },
        breite = 1040.dp,
        confirmButton = {
            DialogKnopf(enabled = titel.isNotBlank() && !speichert && (archiv != NEUES_ARCHIV || neuesArchiv.isNotBlank()) && bloecke.all { it.speicherbar }, onClick = {
                speichert = true; fehler = null
                scope.launch {
                    runCatching {
                        val repo = if (archiv == NEUES_ARCHIV) viewModel.client.saveRepository(tree, null, neuesArchiv.trim()).xref else archiv
                        viewModel.client.saveSource(tree, alt?.xref, anfrage(repo)).xref.ifEmpty { alt?.xref.orEmpty() }
                    }.onSuccess { onSaved(it); onDismiss() }
                        .onFailure { fehler = meldung(it); speichert = false }
                }
            }, text = stringResource(Res.string.action_save), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, enabled = !speichert, text = stringResource(Res.string.action_cancel)) },
    )
}

/** Ein Eintrag "Inhalt der Quelle" im Dialog: Ereignisarten, Zeitraum, Ort (eine Zeile 2 EVEN der Quelle). */
@androidx.compose.runtime.Stable
internal class DatenBlock(arten: List<SourceDataType> = emptyList(), private val altGedcom: String = "", anzeige: String = "", ort: String = "") {
    var arten by mutableStateOf(arten)
    /** Ein neuer Eintrag beginnt als Zeitraum (von - bis), das Uebliche bei Kirchenbuechern und Registern. */
    val datum = DateInputState(altGedcom, anzeige).apply {
        if (altGedcom.isEmpty() && anzeige.isEmpty()) form = form.copy(qualifier = de.bgghome.webtrees.nativ.data.DateQualifier.FROM_TO)
    }
    var ort by mutableStateOf(ort)

    /** Ein unveraenderter Zeitraum geht so zurueck, wie er gespeichert ist. */
    fun eintrag() = SourceDataEventRequest(arten.map { it.tag }, if (datum.changed) datum.result.orEmpty() else altGedcom, ort)

    /** Ein halb ausgefuellter Zeitraum laesst sich nicht speichern. */
    val speicherbar: Boolean get() = !datum.changed || datum.result != null
}

/**
 * Abschnitt "Inhalt der Quelle" des Quellendialogs: je Eintrag die Ereignisarten (aus [arten], den von webtrees
 * angebotenen), Zeitraum und Ort; darunter die Behoerde. Arten, die schon am Eintrag stehen und nicht in [arten] sind,
 * bleiben stehen.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun QuelleDatenAbschnitt(
    bloecke: MutableList<DatenBlock>, behoerde: String, onBehoerde: (String) -> Unit, arten: List<SourceDataType>,
    orte: de.bgghome.webtrees.nativ.ui.PlaceSuggest? = null,
) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    de.bgghome.webtrees.deskui.Abschnitt(stringResource(Res.string.source_data), Modifier.padding(top = 10.dp))
    Text(stringResource(Res.string.source_data_hint), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
    if (bloecke.isEmpty()) Text(stringResource(Res.string.source_data_none), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
    bloecke.toList().forEach { b ->
        androidx.compose.runtime.key(b) {
            Column(
                Modifier.fillMaxWidth().border(1.dp, farben.outlineVariant, MaterialTheme.shapes.small).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (b.arten.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.arten.forEach { a ->
                        Row(Modifier.background(farben.surfaceVariant, MaterialTheme.shapes.small).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(a.label.ifBlank { a.tag }, style = MaterialTheme.typography.bodyMedium)
                            if (finger) Box(Modifier.size(de.bgghome.webtrees.deskui.FINGERZIEL).clickable { b.arten = b.arten - a }, contentAlignment = Alignment.Center) {
                                Text("✕", style = MaterialTheme.typography.bodyMedium)
                            }
                            else Text("✕", Modifier.clickable { b.arten = b.arten - a }.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                val frei = arten.filter { a -> b.arten.none { it.tag == a.tag } }
                val hinzu = stringResource(Res.string.source_data_add_type)
                // Gleiche Beschriftungen (webtrees nennt manche Arten gleich) bekommen die Kennung dazu
                val doppelt = frei.groupingBy { it.label }.eachCount()
                val namen = frei.map { a -> if ((doppelt[a.label] ?: 0) > 1) a.label + " (" + a.tag + ")" else a.label }
                if (frei.isNotEmpty()) Auswahl(hinzu, namen) { w -> frei.getOrNull(namen.indexOf(w))?.let { b.arten = b.arten + it } }
                androidx.compose.runtime.CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalFeldBeschriftungOben provides true) {
                    DateInput(b.datum, Res.string.source_data_period)
                    de.bgghome.webtrees.nativ.ui.PlaceField(b.ort, { b.ort = it }, Res.string.source_data_place, orte)
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.source_data_remove), { bloecke.remove(b) }, symbol = Symbole.bild("loeschen"))
                }
            }
        }
    }
    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.source_data_add), { bloecke.add(DatenBlock()) }, symbol = Symbole.bild("neu"))
    Field(behoerde, onBehoerde, Res.string.source_data_agency, hint = Res.string.source_data_agency_hint)
}

/** Unbenutzte Quellen auswaehlen und loeschen; alle vorgewaehlt, jede laesst sich abhaken. */
@Composable
fun UnbenutzteDialog(tree: String, quellen: List<SourceSummary>, viewModel: AppViewModel, onDismiss: () -> Unit, onFertig: () -> Unit) {
    val unbenutzt = remember(quellen) { quellen.filter { it.uses == 0 } }
    var gewaehlt by remember { mutableStateOf(unbenutzt.map { it.xref }.toSet()) }
    var laeuft by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.desk_sources_unused_title)) },
        text = {
            Column(Modifier.width(520.dp).verticalScroll(rememberScrollState())) {
                if (unbenutzt.isEmpty()) Text(stringResource(Res.string.desk_sources_unused_none))
                else Text(pluralStringResource(Res.plurals.desk_sources_unused_text, unbenutzt.size, unbenutzt.size), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium)
                unbenutzt.forEach { q ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = q.xref in gewaehlt, onCheckedChange = { gewaehlt = if (it) gewaehlt + q.xref else gewaehlt - q.xref })
                        Text(q.title.ifBlank { q.xref }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            DialogKnopf(enabled = gewaehlt.isNotEmpty() && !laeuft, onClick = {
                laeuft = true
                scope.launch {
                    runCatching { for (x in gewaehlt) viewModel.client.deleteRecord(tree, x) }
                        .onSuccess { onFertig(); onDismiss() }
                        .onFailure { fehler = meldung(it); laeuft = false; onFertig() }
                }
            }, text = stringResource(Res.string.desk_sources_unused_delete, gewaehlt.size), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, enabled = !laeuft, text = stringResource(Res.string.action_cancel)) },
    )
}
