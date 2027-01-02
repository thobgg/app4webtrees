package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.meldung
import de.bgghome.webtrees.nativ.ui.details

import de.bgghome.webtrees.nativ.api.hat
import androidx.compose.foundation.layout.aspectRatio
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.PlaceDetail
import de.bgghome.webtrees.nativ.api.PlaceEvent
import de.bgghome.webtrees.nativ.api.PlaceSummaryList
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.karte.GeoPunkt
import de.bgghome.webtrees.nativ.ui.karte.KachelEbene
import de.bgghome.webtrees.nativ.ui.karte.KachelKarte
import de.bgghome.webtrees.nativ.ui.karte.KartenPin
import de.bgghome.webtrees.nativ.ui.karte.KartenZustand
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Orte (ab API-Stufe 21): links alle Orte, wie sie an den Ereignissen stehen, mit Suche und Zahl der Ereignisse;
 * rechts der gewaehlte in Reitern - Personen und Familien mit ihren Ereignissen dort, Daten (Ebenen, uebergeordneter
 * Ort, Orte darunter, Ortsdatensatz _LOC, GOV-Kennung), Notizen, Quellen, Medien und Koordinaten mit Karte.
 * Stufe 1 liest nur.
 */

@Composable
fun OrteFenster(state: UiState, viewModel: AppViewModel, start: String?, openWeb: (String) -> Unit, onClose: () -> Unit, onBlatt: ((String) -> Unit)? = null,
    bereinigen: Boolean = false,
    /** Eine Quelle in der Quellenverwaltung oeffnen (null: Server kennt keine Quellen-Routen). */
    onQuelle: ((String) -> Unit)? = null) {
    val tree = state.tree?.name
    var neu by remember { mutableStateOf(0) }
    val liste by produceState<Result<PlaceSummaryList>?>(null, tree, neu) {
        value = null
        if (tree != null) value = withContext(Dispatchers.IO) { runCatching { viewModel.client.placeList(tree) } }
    }
    var suche by remember { mutableStateOf("") }
    var gewaehlt by rememberSaveable(start) { mutableStateOf(start?.takeIf { it.isNotEmpty() }) }
    // Anderer Baum gewaehlt, waehrend das Fenster offen ist: der Ort des alten Baums gilt nicht mehr (Issue 108)
    var baumDavor by remember { mutableStateOf(tree) }
    if (baumDavor != tree) { baumDavor = tree; gewaehlt = null }
    val detail by produceState<Result<PlaceDetail>?>(null, tree, gewaehlt, neu) {
        value = null
        val n = gewaehlt
        if (tree != null && n != null) value = withContext(Dispatchers.IO) { runCatching { viewModel.client.place(tree, n) } }
    }

    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_places_window) + " – " + state.tree?.title.orEmpty(),
        name = "fenster_orte", breite = 1180, hoehe = 800,
        onPreviewKeyEvent = { e ->
            when {
                e.type == KeyEventType.KeyDown && e.key == Key.Escape -> { onClose(); true }
                e.type == KeyEventType.KeyDown && e.key == Key.F1 -> { hilfeOeffnen("hauptfenster"); true }
                else -> false
            }
        },
    ) {
        var bearbeiten by remember { mutableStateOf<PlaceDetail?>(null) }
        var umbenennen by remember { mutableStateOf<de.bgghome.webtrees.nativ.api.PlaceRenameResult?>(null) }
        var bereinigenOffen by remember(bereinigen) { mutableStateOf(bereinigen) }
        val scope = rememberCoroutineScope()
        var meldung by remember { mutableStateOf<String?>(null) }
        // Fehler (Laden, Umbenennen, Verweise, Adressen) im stehenden Dialog mit Kopieren und Details - wie ueberall in der App
        var fehlerDialog by remember { mutableStateOf<Throwable?>(null) }
        LaunchedEffect(liste, detail) { (liste?.exceptionOrNull() ?: detail?.exceptionOrNull())?.let { fehlerDialog = it } }
        var verweisFortschritt by remember { mutableStateOf<String?>(null) }
        val darf = state.tree?.canEdit == true && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_WRITE)
        val darfUmbenennen = state.tree?.canEdit == true && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME)
        // Adressen zu Haeusern (ab Stufe 33): dafuer den ganzen Baum holen, sobald "Bereinigen" offen ist
        val darfAdressen = darfUmbenennen && state.info.hat(de.bgghome.webtrees.nativ.api.API_ADDRESS)
        var adressenOffen by remember { mutableStateOf(false) }
        var adressFortschritt by remember { mutableStateOf<String?>(null) }
        val vorschlaege by produceState<List<de.bgghome.webtrees.nativ.data.HausVorschlag>?>(null, tree, neu, bereinigenOffen && darfAdressen) {
            value = null
            if (tree != null && bereinigenOffen && darfAdressen) value = withContext(Dispatchers.IO) {
                runCatching { BaumSpeicher.holen(viewModel.client, tree, Int.MAX_VALUE / 64)?.let { de.bgghome.webtrees.nativ.data.adressenZuHaeusern(it) } }.getOrNull()
            }
        }
        fun adressenUmwandeln(gewaehlt: List<de.bgghome.webtrees.nativ.data.HausVorschlag>, typ: String) {
            scope.launch {
                var orte = 0; var ereignisse = 0; var ausstehend = false
                val govTyp = govTypZu(typ)
                val oberorte = HashMap<String, String?>()
                for ((i, v) in gewaehlt.withIndex()) {
                    adressFortschritt = de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_places_addresses_running, i + 1, gewaehlt.size)
                    // Der Oberort braucht einen Ortsdatensatz, darunter haengt das Haus
                    val oben = withContext(Dispatchers.IO) { oberorte.getOrPut(v.ort) { ortsdatensatz(viewModel.client, tree.orEmpty(), v.ort) } } ?: continue
                    val ort = runCatching { withContext(Dispatchers.IO) { viewModel.client.savePlace(tree.orEmpty(), de.bgghome.webtrees.nativ.api.PlaceRequest(
                        v.name, type = typ, parentAendern = true, parent = oben, govTypeAendern = govTyp != null, govType = govTyp)) } }
                        .onFailure { fehlerDialog = it }.getOrNull() ?: continue
                    orte++; ausstehend = ausstehend || ort.pending
                    // Dann jedes Ereignis: Ort auf das Haus, Adresse weg - den Verweis "3 _LOC" setzt der Server (Stufe 32)
                    for (a in v.fakten) {
                        runCatching { withContext(Dispatchers.IO) { viewModel.client.saveFact(tree.orEmpty(), a.record,
                            de.bgghome.webtrees.nativ.api.FactRequest(factId = a.fact.id, tag = a.fact.tag, place = v.name, address = "")) } }
                            .onSuccess { ereignisse++; ausstehend = ausstehend || it.pending }.onFailure { fehlerDialog = it }
                    }
                }
                adressFortschritt = null
                adressenOffen = false
                meldung = listOfNotNull(de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_places_addresses_done, orte, ereignisse),
                    if (ausstehend) de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_rename_moderated) else null).joinToString("  ")
                // Der Baum-Zwischenspeicher erneuert sich von selbst: lastChange des Baums ist jetzt ein anderer
                neu++
            }
        }
        // Erst die Vorschau holen, dann fragen (wie viele Ereignisse, Zusammenfuehren, Abweichungen)
        fun vorschau(von: String, nach: String) {
            meldung = null
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { viewModel.client.renamePlace(tree.orEmpty(), von, nach, preview = true) } }
                    .onSuccess { umbenennen = it }.onFailure { fehlerDialog = it }
            }
        }
        val verweise = meldung
        // Erfolgsmeldungen (Gespeichert, Verweise) verschwinden nach einigen Sekunden von selbst
        LaunchedEffect(meldung) { if (meldung != null) { kotlinx.coroutines.delay(8000); meldung = null } }
        DeskTheme { androidx.compose.runtime.CompositionLocalProvider(LocalQuelleOeffnen provides onQuelle) { MitBetrachter(openWeb) {
            fehlerDialog?.let { f -> de.bgghome.webtrees.nativ.ui.MeldungDialog(meldung(f), (f as? Exception)?.let(::details), onClose = { fehlerDialog = null }) }
            OrteInhalt(liste, detail, gewaehlt, { gewaehlt = it }, suche, { suche = it }, viewModel, openWeb,
                onBearbeiten = if (darf) ({ bearbeiten = it }) else null, meldung = verweise,
                pflege = if (darf) OrtPflege(tree.orEmpty(), viewModel, state.archive) { neu++ } else null, onClose = onClose, onBlatt = onBlatt,
                onUmbenennen = if (darfUmbenennen) ({ von, nach -> vorschau(von, nach) }) else null,
                onBereinigen = if (darfUmbenennen) ({ bereinigenOffen = true }) else null)
            if (bereinigenOffen && darfUmbenennen) liste?.getOrNull()?.let { l ->
                OrteBereinigenDialog(tree.orEmpty(), l.places, onZeigen = { gewaehlt = it }, onZusammenfuehren = { von, nach -> vorschau(von, nach) },
                    onDismiss = { bereinigenOffen = false },
                    onVerweise = if (state.info.hat(de.bgghome.webtrees.nativ.api.API_LOC_LINKS)) ({ orte ->
                        // Ort fuer Ort "linkEvents" - jeder Aufruf verknuepft die Ereignisse dieses Orts mit seinem _LOC
                        scope.launch {
                            var summe = 0
                            var ausstehend = false
                            for ((i, o) in orte.withIndex()) {
                                verweisFortschritt = de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_places_links_running, i + 1, orte.size)
                                runCatching { withContext(Dispatchers.IO) { viewModel.client.savePlace(tree.orEmpty(), de.bgghome.webtrees.nativ.api.PlaceRequest(o.name, linkEvents = true)) } }
                                    .onSuccess { summe += it.linked ?: 0; ausstehend = ausstehend || it.pending }
                                    .onFailure { fehlerDialog = it }
                            }
                            verweisFortschritt = null
                            meldung = listOfNotNull(de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_linked, summe),
                                if (ausstehend) de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_rename_moderated) else null).joinToString("  ")
                            neu++
                        }
                    }) else null, fortschritt = verweisFortschritt,
                    adressen = if (darfAdressen) vorschlaege else null, onAdressen = if (darfAdressen) ({ adressenOffen = true }) else null)
                if (adressenOffen) vorschlaege?.let { AdressenDialog(it, adressFortschritt, ::adressenUmwandeln, onDismiss = { adressenOffen = false }) }
            }
            umbenennen?.let { v ->
                UmbenennenDialog(v, onDismiss = { umbenennen = null }) {
                    umbenennen = null
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { viewModel.client.renamePlace(tree.orEmpty(), v.from, v.to, preview = false) } }
                            .onSuccess { r ->
                                meldung = de.bgghome.webtrees.nativ.Texte.plural(Res.plurals.desk_place_renamed, r.events, r.events) +
                                    if (r.pending) "  " + de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_rename_moderated) else ""
                                gewaehlt = r.to
                                neu++
                            }.onFailure { fehlerDialog = it }
                    }
                }
            }
            bearbeiten?.let { o ->
                OrtDialog(tree.orEmpty(), o, viewModel.client, state.info?.user?.isAdmin == true, openWeb, onDismiss = { bearbeiten = null }, info = state.info) { r ->
                    meldung = listOfNotNull(
                        de.bgghome.webtrees.nativ.Texte.t(Res.string.msg_saved) + ".",
                        r.linked?.takeIf { it > 0 }?.let { de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_linked, it) },
                        if (r.pending) de.bgghome.webtrees.nativ.Texte.t(Res.string.msg_pending, o.name) else null,
                    ).joinToString("  ").ifEmpty { null }
                    neu++
                }
            }
        } } }
    }
}

/** Der Inhalt des Fensters, ohne Fenster (testbar ohne Bildschirm). */
@Composable
internal fun OrteInhalt(
    liste: Result<PlaceSummaryList>?, detail: Result<PlaceDetail>?, gewaehlt: String?, onWahl: (String) -> Unit,
    suche: String, onSuche: (String) -> Unit, viewModel: AppViewModel?, openWeb: (String) -> Unit, reiterStart: Int = 0,
    onBearbeiten: ((PlaceDetail) -> Unit)? = null, meldung: String? = null, onUmbenennen: ((String, String) -> Unit)? = null,
    karteStart: Boolean = false, pflege: OrtPflege? = null, onClose: (() -> Unit)? = null, onBlatt: ((String) -> Unit)? = null,
    onBereinigen: (() -> Unit)? = null,
) {
    val finger = LocalFinger.current
    // Rechts entweder der gewaehlte Ort oder die Karte aller Orte
    var karte by rememberSaveable { mutableStateOf(karteStart) }
    // Breite der Liste: am Trennstrich ziehen, gemerkt wie die Seitenleisten im Hauptfenster
    var listeBreite by remember { mutableStateOf(DeskLayout.prefs.getString("orte_liste", null)?.toFloatOrNull() ?: 380f) }
    val dichte = androidx.compose.ui.platform.LocalDensity.current.density
    // Grund cremefarben; Liste und Inhalt des Orts auf weissen Karten mit Schatten
    val farben = MaterialTheme.colorScheme
    val kartenform = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
    // Schmal (Tablet hochkant) stehen Liste und Ort nacheinander statt nebeneinander: ob der Ort (oder die Karte) vorn steht.
    // Auch ein Ort, der von aussen gewaehlt wird (Startort, Orte bereinigen, Umbenennen), kommt nach vorn.
    var ortVorn by rememberSaveable { mutableStateOf(gewaehlt != null || karteStart) }
    var wahlDavor by remember { mutableStateOf(gewaehlt) }
    if (wahlDavor != gewaehlt) { wahlDavor = gewaehlt; if (gewaehlt != null) ortVorn = true }
    // Mit dem Finger behaelt die Liste ihren Rollstand, auch waehrend sie dem Ort weicht
    val listenStand = if (finger) rememberLazyListState() else null
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val schmal = finger && maxWidth < 900.dp
        val rechtsVorn = schmal && ortVorn && (karte || gewaehlt != null)
        ZurueckAmFinger(aktiv = rechtsVorn) { ortVorn = false }
        Row(Modifier.fillMaxSize().background(de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background).padding(12.dp)) {
        // ── Liste ── (schmal nur, solange nicht der Ort vorn steht)
        if (!rechtsVorn) Column((if (schmal) Modifier.weight(1f) else Modifier.width(listeBreite.dp)).fillMaxHeight().shadow(3.dp, kartenform).background(farben.surface, kartenform)
            .border(1.dp, farben.primary.copy(alpha = 0.45f), kartenform).clip(kartenform)) {
            Box(Modifier.fillMaxWidth().padding(10.dp)) {
                BasicTextField(suche, onSuche, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small).padding(8.dp))
                if (suche.isEmpty()) Text(stringResource(Res.string.desk_places_search), Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            }
            // "Hof Nr. 2" vor "Hof Nr. 12": Zahlen im Namen als Zahlen (die Liste vom Server ist alphabetisch)
            val alle = remember(liste) { liste?.getOrNull()?.places.orEmpty().sortedWith(compareBy(de.bgghome.webtrees.nativ.data.Ortsnamen.NATUERLICH) { it.name }) }
            val treffer = if (suche.isBlank()) alle else alle.filter { it.name.contains(suche.trim(), ignoreCase = true) || it.gov?.contains(suche.trim(), ignoreCase = true) == true }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.desk_places_count, treffer.size, alle.size), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                onBereinigen?.let { b ->
                    Text(stringResource(Res.string.desk_places_cleanup), Modifier.clickable(onClick = b).padding(horizontal = if (LocalFinger.current) 12.dp else 6.dp, vertical = if (LocalFinger.current) 14.dp else 3.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                // Umschalter Ort | Karte
                listOf(false to Res.string.desk_places_details, true to Res.string.desk_places_map).forEach { (k, text) ->
                    val an = karte == k
                    Text(stringResource(text), Modifier.padding(start = 4.dp)
                        .background(if (an) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                        .clickable { karte = k; if (k || gewaehlt != null) ortVorn = true }.padding(horizontal = if (LocalFinger.current) 16.dp else 10.dp, vertical = if (LocalFinger.current) 14.dp else 3.dp),
                        style = MaterialTheme.typography.labelMedium, fontWeight = if (an) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.weight(1f)) {
                val fehler = liste?.exceptionOrNull()
                when {
                    fehler != null -> Text(meldung(fehler), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
                    liste == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else -> {
                        val ls = listenStand ?: rememberLazyListState()
                        LazyColumn(Modifier.fillMaxSize(), state = ls) {
                            itemsIndexed(treffer, key = { _, it -> it.name }) { nummer, o ->
                                val aktiv = o.name.equals(gewaehlt, ignoreCase = true)
                                // gestreift, der gewaehlte Ort voll in Akzentfarbe mit heller Schrift
                                Row(Modifier.fillMaxWidth().background(if (aktiv) farben.primary else if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
                                    .fokusRahmen().zielHoehe().clickable { onWahl(o.name); ortVorn = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(o.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (aktiv) farben.onPrimary else farben.onSurface,
                                        fontWeight = if (aktiv) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    // Ein Punkt fuer "hat Koordinaten", wie das Symbol im Reiter
                                    if (o.lat != null) Text("◉ ", style = MaterialTheme.typography.labelSmall, color = if (aktiv) farben.onPrimary else farben.primary)
                                    Text("${o.events}", style = MaterialTheme.typography.labelMedium, color = if (aktiv) farben.onPrimary.copy(alpha = 0.85f) else farben.onSurfaceVariant)
                                }
                            }
                        }
                        ListenLeiste(ls)
                    }
                }
            }
        }
        if (!schmal) Ziehgriff(onZiehen = { listeBreite = (listeBreite + it / dichte).coerceIn(220f, 720f) }) { DeskLayout.prefs.putString("orte_liste", listeBreite.toString()) }

        // ── Der gewaehlte Ort oder die Karte ── (schmal erst nach der Wahl, mit dem Rueckweg zur Liste darueber)
        if (!schmal || rechtsVorn) Column(Modifier.weight(1f).fillMaxHeight()) {
        if (schmal) ZurueckZeile { ortVorn = false }
        Box(Modifier.weight(1f).fillMaxWidth().then(if ((karte && liste?.getOrNull()?.places != null) || gewaehlt == null)
            Modifier.shadow(3.dp, kartenform).background(farben.surface, kartenform).border(1.dp, farben.primary.copy(alpha = 0.45f), kartenform).clip(kartenform) else Modifier)) {
            val alleOrte = liste?.getOrNull()?.places
            when {
                karte && alleOrte != null -> {
                    val treffer = if (suche.isBlank()) alleOrte else alleOrte.filter { it.name.contains(suche.trim(), ignoreCase = true) || it.gov?.contains(suche.trim(), ignoreCase = true) == true }
                    OrtsKarte(treffer, gewaehlt, onWahl, onAnzeigen = { onWahl(it); karte = false })
                }
                gewaehlt == null -> Text(stringResource(Res.string.desk_places_choose), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                detail == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                // Rechts bleibt Platz fuer den Knopf "Schliessen", den es mit dem Finger nicht gibt
                detail.exceptionOrNull() != null -> Text(meldung(detail.exceptionOrNull()), Modifier.padding(start = 24.dp, top = 24.dp, end = if (finger) 24.dp else 260.dp, bottom = 24.dp), color = MaterialTheme.colorScheme.error)
                else -> OrtDetail(detail.getOrThrow(), viewModel, onWahl, openWeb, reiterStart, onBearbeiten, onUmbenennen, pflege, onBlatt, onClose)
            }
            // Schliessen oben rechts - beim Ort steht der Knopf in seiner Kopfzeile neben "In webtrees oeffnen"
            val mitKopf = !karte && gewaehlt != null && detail?.isSuccess == true
            if (onClose != null && !mitKopf && !LocalFinger.current) OutlinedButton(onClick = onClose, shape = MaterialTheme.shapes.small,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp)) { Text(stringResource(Res.string.action_close)) }
            meldung?.let { OrtsMeldung(it) }
        }
        }
        }
        // Steht schmal die Liste vorn, liegt die Meldung ueber ihr
        if (schmal && !rechtsVorn) meldung?.let { OrtsMeldung(it) }
    }
}

/** Erfolgsmeldung unten in der Mitte, ueber dem Inhalt. */
@Composable
private fun BoxScope.OrtsMeldung(text: String) {
    androidx.compose.material3.Surface(Modifier.align(Alignment.BottomCenter).padding(16.dp), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp) {
        Text(text, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.inverseOnSurface)
    }
}

internal enum class OrtReiter(val titel: StringResource) {
    Daten(Res.string.desk_place_tab_data), Personen(Res.string.desk_place_tab_people), Geschichte(Res.string.desk_place_tab_history),
    Notizen(Res.string.desk_tab_notes), Quellen(Res.string.desk_sources_window), Medien(Res.string.tab_media), Koordinaten(Res.string.desk_place_tab_coords),
}

@Composable
private fun OrtDetail(o: PlaceDetail, viewModel: AppViewModel?, onWahl: (String) -> Unit, openWeb: (String) -> Unit, reiterStart: Int,
                      onBearbeiten: ((PlaceDetail) -> Unit)?, onUmbenennen: ((String, String) -> Unit)? = null, pflege: OrtPflege? = null, onBlatt: ((String) -> Unit)? = null,
                      onClose: (() -> Unit)? = null) {
    var reiterNr by rememberSaveable(o.name) { mutableStateOf(reiterStart) }
    val reiter = OrtReiter.entries[reiterNr]
    val loc = o.location
    // Wie viel in einem Reiter steht - 0 = leer (der Reiter bleibt, steht aber blasser)
    fun anzahl(r: OrtReiter): Int = when (r) {
        OrtReiter.Personen -> o.individuals.size + o.families.size + o.moreIndividuals + o.moreFamilies
        OrtReiter.Geschichte -> geschichte(o).size
        OrtReiter.Daten -> 1
        OrtReiter.Notizen -> loc?.notes?.size ?: 0
        OrtReiter.Quellen -> loc?.sources?.size ?: 0
        OrtReiter.Medien -> loc?.media?.size ?: 0
        OrtReiter.Koordinaten -> if (o.lat != null && o.lng != null) 1 else 0
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (onUmbenennen != null && o.canEdit) {
                // Wie ein Eingabefeld: aendern und mit dem Haken (oder Enter) bestaetigen - gibt es den Namen schon,
                // wird daraus ein Zusammenfuehren
                var neuerName by remember(o.name) { mutableStateOf(o.name) }
                val geaendert = neuerName.trim().isNotEmpty() && neuerName.trim() != o.name
                OutlinedTextField(neuerName, { neuerName = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f).onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && e.key == Key.Enter && geaendert) { onUmbenennen(o.name, neuerName.trim()); true } else false
                    },
                    trailingIcon = {
                        Tipp(stringResource(Res.string.desk_place_rename_tip)) {
                            IconButton(onClick = { onUmbenennen(o.name, neuerName.trim()) }, enabled = geaendert) {
                                Icon(Icons.Default.CheckCircle, stringResource(Res.string.desk_place_rename_tip),
                                    tint = if (geaendert) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    })
            } else {
                SelectionContainer(Modifier.weight(1f)) { Text(o.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
            }
            if (onBearbeiten != null && o.canEdit && loc?.canEdit != false)
                de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_edit), { onBearbeiten(o) }, symbol = Symbole.bild("blatt"))
            if (!LocalFinger.current) onClose?.let { OutlinedButton(onClick = it, shape = MaterialTheme.shapes.small) { Text(stringResource(Res.string.action_close)) } }
        }
        // Karteireiter mit Symbol; passen sie nicht in die Breite, laesst sich die Leiste waagrecht rollen
        val farben = MaterialTheme.colorScheme
        val kartenform = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
        Row(Modifier.fillMaxWidth().padding(start = 8.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Bottom) {
            OrtReiter.entries.forEach { r ->
                val n = anzahl(r)
                val text = stringResource(r.titel) + if (n > 0 && r != OrtReiter.Daten && r != OrtReiter.Koordinaten) " ($n)" else ""
                val bild = Symbole.bild(when (r) {
                    OrtReiter.Daten -> "daten"
                    OrtReiter.Personen -> "verwandte"
                    OrtReiter.Geschichte -> "uhr"
                    OrtReiter.Notizen -> "notiz"
                    OrtReiter.Quellen -> "quellen"
                    OrtReiter.Medien -> "fotos"
                    OrtReiter.Koordinaten -> "orte"
                })
                Tab(selected = r == reiter, onClick = { reiterNr = r.ordinal }, text = {
                    if (bild != null) androidx.compose.foundation.Image(bild, null, Modifier.size(18.dp))
                    Text(text, maxLines = 1, color = if (n == 0 && pflege == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
                })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().shadow(3.dp, kartenform).background(farben.surface, kartenform)
            .border(1.dp, farben.primary.copy(alpha = 0.45f), kartenform).clip(kartenform)) {
            when (reiter) {
                OrtReiter.Personen -> Rollbar(0.dp) { Personen(o, viewModel, onBlatt) }
                OrtReiter.Geschichte -> Rollbar(0.dp) { Geschichte(o, viewModel, onBlatt) }
                OrtReiter.Daten -> Rollbar { Daten(o, onWahl, openWeb, viewModel?.client?.userAgent, pflege) }
                OrtReiter.Notizen -> Rollbar { OrtNotizen(o, pflege) }
                OrtReiter.Quellen -> Rollbar(0.dp) { OrtQuellen(o, pflege, openWeb) }
                OrtReiter.Medien -> Rollbar { OrtMedien(o, pflege, openWeb) }
                OrtReiter.Koordinaten -> Koordinaten(o, openWeb)
            }
        }
    }
}

@Composable
private fun Rollbar(abstand: androidx.compose.ui.unit.Dp = 6.dp, inhalt: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        // gestreifte Listen stehen ohne Abstand zwischen den Zeilen
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp), verticalArrangement = Arrangement.spacedBy(abstand)) { inhalt() }
        SenkrechteLeiste(scroll)
    }
}

@Composable
private fun Leer() = Text(stringResource(Res.string.desk_place_nothing), color = MaterialTheme.colorScheme.onSurfaceVariant)

/** "Geburt 1800, Taufe 1800" */
private fun ereignisse(f: List<PlaceEvent>) = f.joinToString(", ") { e -> listOfNotNull(e.label, e.date?.year?.takeIf { it > 0 }?.toString()).joinToString(" ") }

/**
 * Ein Eintrag der Ortsgeschichte: ein Ereignis am Ort selbst (EVEN am _LOC: Brand, Umbau ...) oder ein Ereignis einer
 * Person oder Familie hier (Geburt, Wohnort, Heirat ...). Sortiert nach dem Datum; ohne Datum ans Ende.
 */
internal data class GeschichtsEintrag(val jd: Int, val datum: String, val was: String, val wer: String?, val xref: String?, val amOrt: Boolean, val notizen: List<String> = emptyList())

internal fun geschichte(o: PlaceDetail): List<GeschichtsEintrag> {
    val eintraege = mutableListOf<GeschichtsEintrag>()
    o.location?.events?.forEach { e ->
        eintraege += GeschichtsEintrag(e.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, e.date?.text.orEmpty(),
            listOfNotNull(e.type ?: e.label.takeIf(String::isNotBlank), e.value).joinToString(": "), null, null, true, e.notes)
    }
    o.individuals.forEach { p -> p.facts.forEach { f ->
        eintraege += GeschichtsEintrag(f.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, f.date?.text.orEmpty(), f.label, p.name, p.xref, false)
    } }
    o.families.forEach { fam -> fam.facts.forEach { f ->
        eintraege += GeschichtsEintrag(f.date?.jd?.takeIf { it > 0 } ?: Int.MAX_VALUE, f.date?.text.orEmpty(), f.label, fam.name, fam.husband ?: fam.wife, false)
    } }
    return eintraege.sortedWith(compareBy({ it.jd }, { !it.amOrt }, { it.wer.orEmpty() }))
}

/** Reiter Geschichte: Ereignisse am Ort und aller Personen und Familien hier, chronologisch - die Chronik eines Hauses. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Geschichte(o: PlaceDetail, viewModel: AppViewModel?, onBlatt: ((String) -> Unit)? = null) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    val eintraege = geschichte(o)
    if (eintraege.isEmpty()) { Leer(); return }
    Text(stringResource(Res.string.desk_place_history_hint), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
    eintraege.forEachIndexed { nummer, e ->
        Row(Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).fokusRahmen()
            .then(if (e.xref != null && viewModel != null) Modifier.zeilenKlick(onDoppel = { if (onBlatt != null) onBlatt(e.xref) else viewModel.setRoot(e.xref) }) { if (onBlatt != null) viewModel.setRoot(e.xref) else viewModel.select(e.xref) } else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = if (finger) Alignment.CenterVertically else Alignment.Top) {
            // Mit dem Finger teilen sich Datum und Ereignis die Breite - neben dem Knopf am Zeilenende liesse das feste Datum
            // dem Ereignis in einer schmalen Spalte keinen Platz
            Text(e.datum, if (finger) Modifier.weight(0.3f).padding(end = 8.dp) else Modifier.width(150.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant,
                maxLines = if (finger) 2 else 1, overflow = TextOverflow.Ellipsis)
            Column(Modifier.weight(if (finger) 0.7f else 1f)) {
                if (e.amOrt) {
                    // Ereignis des Orts selbst: hervorgehoben, mit Hinweis - so hebt es sich von den Personenereignissen ab
                    Text(e.was, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = farben.primary)
                    Text(stringResource(Res.string.desk_place_event_here), style = MaterialTheme.typography.labelSmall, color = farben.outline)
                    e.notizen.forEach { n -> de.bgghome.webtrees.nativ.ui.NotizText(n, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant) }
                } else {
                    Text(e.was, style = MaterialTheme.typography.bodyMedium)
                    e.wer?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
            if (e.xref != null && onBlatt != null) ZeileOeffnen { onBlatt(e.xref) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Personen(o: PlaceDetail, viewModel: AppViewModel?, onBlatt: ((String) -> Unit)? = null) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    if (o.individuals.isEmpty() && o.families.isEmpty()) Leer()
    val bedienung = if (finger) "" else stringResource(if (onBlatt != null) Res.string.desk_place_person_hint_sheet else Res.string.desk_place_person_hint)
    val bf = de.bgghome.webtrees.nativ.ui.treeColors
    o.individuals.forEachIndexed { nummer, p ->
        val name = registerName(p.person(), stringResource(Res.string.person_private), stringResource(Res.string.person_no_name))
        // Beim Darueberfahren: Name, Lebensdaten, die Ereignisse hier und wie man die Person oeffnet
        val tipp = listOf(p.name.ifBlank { name }, p.lifespan, ereignisse(p.facts), bedienung).filter(String::isNotBlank).joinToString("\n")
        Tipp(tipp) {
            Row(Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).fokusRahmen()
                .zeilenKlick(enabled = !p.isPrivate && viewModel != null,
                    onDoppel = { if (onBlatt != null) onBlatt(p.xref) else viewModel?.setRoot(p.xref) }) { if (onBlatt != null) viewModel?.setRoot(p.xref) else viewModel?.select(p.xref) }
                .padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(11.dp).background(bf.fillForSex(p.sex) ?: bf.forSex(p.sex), androidx.compose.foundation.shape.CircleShape)
                    .border(1.dp, bf.forSex(p.sex), androidx.compose.foundation.shape.CircleShape))
                val nameJahre = name + jahre(p.person()).let { if (it.isNotEmpty()) "  $it" else "" }
                // Mit dem Finger stehen die Ereignisse unter dem Namen - so behaelt der Knopf am Zeilenende auch in einer schmalen Spalte seinen Platz
                if (finger) Column(Modifier.weight(1f)) {
                    Text(nameJahre, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ereignisse(p.facts).takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant) }
                } else {
                    Text(nameJahre, Modifier.width(340.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ereignisse(p.facts), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                }
                if (onBlatt != null) ZeileOeffnen(enabled = !p.isPrivate) { onBlatt(p.xref) }
            }
        }
    }
    if (o.moreIndividuals > 0) Text(stringResource(Res.string.desk_source_more, o.moreIndividuals), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
    if (o.families.isNotEmpty()) {
        de.bgghome.webtrees.deskui.Abschnitt(stringResource(Res.string.desk_place_families), Modifier.padding(top = 10.dp, bottom = 4.dp))
    }
    o.families.forEachIndexed { nummer, f ->
        // Klick waehlt den Ehemann (sonst die Ehefrau) - die Familie selbst hat keine eigene Ansicht
        val wer = f.husband ?: f.wife
        Row(Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface).fokusRahmen()
            .zielHoehe().clickable(enabled = wer != null && viewModel != null) { wer?.let { viewModel?.select(it) } }.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = if (finger) Alignment.CenterVertically else Alignment.Top) {
            if (finger) Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ereignisse(f.facts).takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant) }
            } else {
                Text(f.name, Modifier.width(340.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ereignisse(f.facts), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            }
        }
    }
    if (o.moreFamilies > 0) Text(stringResource(Res.string.desk_source_more, o.moreFamilies), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
}

@Composable
private fun Daten(o: PlaceDetail, onWahl: (String) -> Unit, openWeb: (String) -> Unit, userAgent: String? = null, pflege: OrtPflege? = null) {
    val farben = MaterialTheme.colorScheme
    val loc = o.location
    // Von aussen (GOV, Wikimedia, GenWiki) - im Hintergrund, 7 Tage zwischengespeichert
    val aussen by produceState<OrtAussen?>(null, o.name, loc?.gov, o.lat, o.lng) {
        value = withContext(Dispatchers.IO) { runCatching { ortAussen(o, userAgent) }.getOrNull() ?: OrtAussen() }
    }
    val finger = LocalFinger.current
    // [mitVerweis]: die Zeile beginnt mit einem Verweis - mit dem Finger steht die Beschriftung dann auf dessen Hoehe
    @Composable
    fun Zeile(label: StringResource, mitVerweis: Boolean = false, inhalt: @Composable () -> Unit) {
        Row(Modifier.padding(vertical = 2.dp)) {
            Text(stringResource(label), Modifier.width(160.dp).then(if (mitVerweis && finger) Modifier.zielHoehe().wrapContentHeight() else Modifier),
                style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
            Column { inhalt() }
        }
    }
    // Mit dem Finger in Zielhoehe, der Text senkrecht in der Mitte
    @Composable
    fun Verweis(text: String, onClick: () -> Unit) =
        Text(text, Modifier.zielHoehe().clickable(onClick = onClick).then(if (finger) Modifier.wrapContentHeight() else Modifier),
            style = MaterialTheme.typography.bodyMedium, color = farben.primary)

    OrtKopf(o, aussen, openWeb, pflege) {
        Zeile(Res.string.desk_place_levels) { Text(o.levels.joinToString(" › "), style = MaterialTheme.typography.bodyMedium) }
        // Art aus dem Ortsdatensatz (Hof, Haus, Gemeinde ...) - macht aus einem Unterort ein Gebaeude
        // Art als Text und, wenn vorhanden, die GOV-Typnummer (GEDCOM-L 2 _GOVTYPE) mit GOV-Namen - sie entscheidet im Haeuserteil
        val govTyp = loc?.govType?.takeIf(String::isNotBlank)?.let { nr ->
            de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_gov_type, nr) +
                (de.bgghome.webtrees.nativ.data.GovTypen.name(nr, de.bgghome.webtrees.nativ.Sprache.aktiv)?.let { " ($it)" } ?: "")
        }
        listOfNotNull(loc?.type?.takeIf(String::isNotBlank), govTyp).takeIf { it.isNotEmpty() }
            ?.let { Zeile(Res.string.desk_place_type) { Text(it.joinToString(" · "), style = MaterialTheme.typography.bodyMedium) } }
        o.parent?.let { p -> Zeile(Res.string.desk_place_parent, mitVerweis = true) { Verweis(p) { onWahl(p) } } }
        // Uebergeordnete Orte aus der _LOC-Hierarchie (GEDCOM-L), wenn sie vom Ortsnamen abweichen oder datiert sind
        loc?.parents?.takeIf { ps -> ps.any { it.fullName != o.parent || it.date != null } }?.let { ps ->
            Zeile(Res.string.desk_place_loc_parents, mitVerweis = true) {
                ps.forEach { p ->
                    val zusatz = listOfNotNull(p.type, p.date?.text?.takeIf(String::isNotBlank)).joinToString(", ").let { if (it.isEmpty()) "" else "  ($it)" }
                    Verweis(p.fullName.ifBlank { p.name } + zusatz) { onWahl(p.fullName.ifBlank { p.name }) }
                }
            }
        }
        if (o.children.isNotEmpty()) Zeile(Res.string.desk_place_children, mitVerweis = true) {
            o.children.sortedWith(compareBy(de.bgghome.webtrees.nativ.data.Ortsnamen.NATUERLICH) { it.name }).forEach { c ->
                val zusatz = listOfNotNull(c.type, (c.eventsBelow ?: c.events).takeIf { it > 0 }?.toString()).joinToString(", ").let { if (it.isEmpty()) "" else "  ($it)" }
                Verweis(de.bgghome.webtrees.nativ.data.Ortsnamen.blatt(c.name) + zusatz) { onWahl(c.name) }
            }
        }
        // Mit Orten darunter: neben der Zahl des Orts selbst die Summe ueber alle Ebenen
        val darunter = o.eventsBelow?.takeIf { it > o.events }
        Zeile(Res.string.desk_place_events) { Text(if (darunter != null) stringResource(Res.string.desk_place_events_below, o.events, darunter) else "${o.events}", style = MaterialTheme.typography.bodyMedium) }
        Zeile(Res.string.desk_place_record) {
            if (loc == null) Text(stringResource(Res.string.desk_place_no_record), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
            else Text(listOf(loc.name, loc.xref).filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        }
        // Kurzname, Postleitzahl, Region, Land - so wie andere Programme sie am Ortsdatensatz ablegen
        // Mehrere datierte Postleitzahlen (GEDCOM-L, ab API-Stufe 34) stehen weiter unten als Verlauf
        val plzVerlauf = (loc?.postalCodes?.size ?: 0) > 1
        listOf(Res.string.desk_place_short to loc?.shortName, Res.string.desk_place_postal to loc?.postalCode?.takeUnless { plzVerlauf },
            Res.string.desk_place_region to loc?.region, Res.string.desk_place_country to loc?.country)
            .forEach { (label, wert) -> if (!wert.isNullOrBlank()) Zeile(label) { SelectionContainer { Text(wert, style = MaterialTheme.typography.bodyMedium) } } }
        loc?.gov?.let { gov ->
            Zeile(Res.string.desk_place_gov, mitVerweis = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SelectionContainer { Text(gov, style = MaterialTheme.typography.bodyMedium) }
                    Verweis(stringResource(Res.string.desk_place_gov_show)) { openWeb("https://gov.genealogy.net/item/show/$gov") }
                }
            }
        }
        // Weitere Angaben des Ortsdatensatzes nach GEDCOM-L (ab API-Stufe 34): Verlaeufe mit Datum, Kennungen, Zahlen
        if (loc != null) {
            @Composable
            fun Liste(label: StringResource, zeilen: List<String>) {
                if (zeilen.isNotEmpty()) Zeile(label) { SelectionContainer { Text(zeilen.joinToString("\n"), style = MaterialTheme.typography.bodyMedium) } }
            }
            if (loc.names.size > 1) Liste(Res.string.desk_place_names, loc.names.map { gedcomLWert(it.value, it.date, listOf(it.abbr, it.lang)) })
            if (loc.types.size > 1) Liste(Res.string.desk_place_types, loc.types.map { w ->
                gedcomLWert(w.value, w.date, listOf(w.govType?.let { nr -> de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_gov_type, nr) +
                    (de.bgghome.webtrees.nativ.data.GovTypen.name(nr, de.bgghome.webtrees.nativ.Sprache.aktiv)?.let { " ($it)" } ?: "") }))
            })
            if (plzVerlauf) Liste(Res.string.desk_place_postal, loc.postalCodes.map { gedcomLWert(it.value, it.date) })
            Liste(Res.string.desk_place_admin_id, loc.adminIds.map { gedcomLWert(it.value, it.date, listOf(it.type)) })
            Liste(Res.string.desk_place_population, loc.demographics.map { gedcomLWert(it.value, it.date, listOf(it.type)) })
            Liste(Res.string.desk_gl_maidenhead, listOfNotNull(loc.maidenhead))
            Liste(Res.string.desk_place_religion, listOfNotNull(loc.religion))
            Liste(Res.string.desk_gl_uid, loc.uids)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Koordinaten(o: PlaceDetail, openWeb: (String) -> Unit) {
    val lat = o.lat; val lng = o.lng
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    if (lat == null || lng == null) {
        Text(stringResource(Res.string.desk_place_no_coords), Modifier.padding(20.dp), color = farben.onSurfaceVariant)
        return
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Res.string.desk_place_decimal to dezimal(lat, lng), Res.string.desk_place_dms to (gms(lat, true) + "   " + gms(lng, false))).forEach { (label, wert) ->
                // Mit dem Finger steht die Beschriftung ueber dem Wert - neben ihr bliebe in einer schmalen Spalte kein Platz fuer die Koordinaten
                if (finger) Column {
                    Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                    SelectionContainer { Text(wert, style = MaterialTheme.typography.bodyMedium) }
                } else Row { Text(stringResource(label), Modifier.width(200.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                    SelectionContainer { Text(wert, style = MaterialTheme.typography.bodyMedium) } }
            }
            // Mit dem Finger brechen Herkunft und Kartendienste um, wenn sie nicht in eine Zeile passen
            ZeileOderUmbruch(abstand = 12.dp) {
                val mitte = Modifier.align(Alignment.CenterVertically)
                when (o.coordSource) {
                    "location" -> Res.string.desk_place_coords_location
                    "mapData" -> Res.string.desk_place_coords_mapdata
                    "event" -> Res.string.desk_place_coords_event
                    else -> null
                }?.let { Text(stringResource(it), (if (finger) Modifier.fillMaxWidth() else Modifier.width(200.dp)).then(mitte), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant) }
                OutlinedButton(onClick = { openWeb("https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=13/$lat/$lng") }, modifier = mitte, shape = MaterialTheme.shapes.small) {
                    Text("OpenStreetMap")
                }
                OutlinedButton(onClick = { openWeb("https://www.bing.com/maps?cp=$lat~$lng&lvl=13&sp=point.${lat}_${lng}") }, modifier = mitte, shape = MaterialTheme.shapes.small) {
                    Text("Bing Maps")
                }
                OutlinedButton(onClick = { openWeb("https://www.google.com/maps/search/?api=1&query=$lat,$lng") }, modifier = mitte, shape = MaterialTheme.shapes.small) {
                    Text("Google Maps")
                }
            }
        }
        HorizontalDivider(color = farben.outlineVariant)
        val zustand = remember(o.name) { KartenZustand() }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val w = constraints.maxWidth; val h = constraints.maxHeight
            LaunchedEffect(o.name, w, h) { zustand.passeEin(listOf(GeoPunkt(lat, lng)), w, h, einzelZoom = 12, maxZoom = 15) }
            KachelKarte(zustand, KachelEbene.STANDARD, Modifier.fillMaxSize(), pins = listOf(KartenPin(lat, lng, farbe = farben.primary, radiusDp = 9f)))
            // Nach Verschieben und Zoomen: den Ort wieder in die Mitte
            TextButton(onClick = { zustand.setze(lat, lng, 12) },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(farben.surface.copy(alpha = 0.9f), MaterialTheme.shapes.small)) {
                Text(stringResource(Res.string.desk_place_center), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

internal fun dezimal(lat: Double, lng: Double) = "%.6f, %.6f".format(java.util.Locale.ROOT, lat, lng)

/** 53,778417 -> 53° 46′ 42,3″ N */
internal fun gms(wert: Double, breite: Boolean): String {
    val a = abs(wert)
    var grad = a.toInt()
    var min = ((a - grad) * 60).toInt()
    var sek = ((a - grad - min / 60.0) * 3600 * 10).roundToInt() / 10.0
    if (sek >= 60) { sek -= 60; min++ }
    if (min >= 60) { min -= 60; grad++ }
    val seite = if (breite) (if (wert < 0) "S" else "N") else (if (wert < 0) "W" else "E")
    return "$grad° $min′ ${"%.1f".format(java.util.Locale.ROOT, sek)}″ $seite"
}

/** Rueckfrage vor dem Umbenennen/Zusammenfuehren mit den Zahlen aus der Vorschau. */
@Composable
private fun UmbenennenDialog(v: de.bgghome.webtrees.nativ.api.PlaceRenameResult, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val text = buildList {
        add(stringResource(Res.string.desk_place_rename_text, v.from, v.to, v.events, v.records))
        if (v.subPlaces > 0) add(pluralStringResource(Res.plurals.desk_place_rename_sub, v.subPlaces, v.subPlaces))
        if (v.merge) add(stringResource(Res.string.desk_place_merge_text, v.to))
        if ("gov" in v.location.conflicts) add(stringResource(Res.string.desk_place_conflict_gov, v.to))
        if ("coordinates" in v.location.conflicts) add(stringResource(Res.string.desk_place_conflict_coords, v.to))
        if (v.skipped > 0) add(pluralStringResource(Res.plurals.desk_place_rename_skipped, v.skipped, v.skipped))
    }.joinToString("\n\n")
    de.bgghome.webtrees.nativ.ui.ConfirmDialog(
        title = stringResource(if (v.merge) Res.string.desk_place_merge_title else Res.string.desk_place_rename_title),
        text = text,
        confirm = stringResource(if (v.merge) Res.string.desk_place_merge_do else Res.string.desk_place_rename_do),
        onDismiss = onDismiss, onConfirm = onConfirm,
    )
}

private val farbeWenig = androidx.compose.ui.graphics.Color(0xFF6FA8AE)
private val farbeMittel = androidx.compose.ui.graphics.Color(0xFF1F6F78)
private val farbeViel = androidx.compose.ui.graphics.Color(0xFF0B3D44)
private val farbeGruppe = androidx.compose.ui.graphics.Color(0xFF6B7276)
private val farbeGewaehlt = androidx.compose.ui.graphics.Color(0xFFC0582A)

/** Farbe nach Zahl der Ereignisse wie im Ortsregister: wenige hell, viele dunkel. */
private fun ortFarbe(ereignisse: Int) = when { ereignisse >= 100 -> farbeViel; ereignisse >= 20 -> farbeMittel; else -> farbeWenig }

/** Durchmesser 18-32 px nach Wurzel der Ereignisse (wie im Ortsregister) - hier als Radius in dp. */
private fun ortRadius(ereignisse: Int) = (kotlin.math.sqrt(ereignisse.toDouble()) * 6).coerceIn(18.0, 32.0).toFloat() / 2

/**
 * Orte, die auf der Karte naeher als etwa 50 Pixel beieinander liegen, als eine Gruppe - je Zoomstufe neu, wie
 * MarkerCluster im Ortsregister.
 */
internal fun ortsGruppen(orte: List<de.bgghome.webtrees.nativ.api.PlaceSummary>, zoom: Int, zelle: Double = 50.0): List<List<de.bgghome.webtrees.nativ.api.PlaceSummary>> =
    orte.filter { it.lat != null && it.lng != null }.groupBy { o ->
        val x = de.bgghome.webtrees.nativ.ui.karte.WebMercator.xTile(o.lng!!, zoom) * 256 / zelle
        val y = de.bgghome.webtrees.nativ.ui.karte.WebMercator.yTile(o.lat!!, zoom) * 256 / zelle
        kotlin.math.floor(x).toLong() to kotlin.math.floor(y).toLong()
    }.values.toList()

/** Karte aller Orte mit Koordinaten: Groesse und Farbe nach Ereignissen, Gruppen je Zoomstufe, Klick waehlt. */
@Composable
private fun OrtsKarte(orte: List<de.bgghome.webtrees.nativ.api.PlaceSummary>, gewaehlt: String?, onWahl: (String) -> Unit, onAnzeigen: (String) -> Unit) {
    val mit = remember(orte) { orte.filter { it.lat != null && it.lng != null } }
    val farben = MaterialTheme.colorScheme
    if (mit.isEmpty()) {
        Text(stringResource(Res.string.desk_places_none_on_map), Modifier.padding(24.dp), color = farben.onSurfaceVariant)
        return
    }
    val zustand = remember { KartenZustand() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth; val h = constraints.maxHeight
        // Alle (gefundenen) Orte ins Bild - neu, wenn die Suche die Auswahl aendert
        LaunchedEffect(mit, w, h) { zustand.passeEin(mit.map { GeoPunkt(it.lat!!, it.lng!!) }, w, h, randPx = 40, einzelZoom = 10, maxZoom = 16) }
        // Erst spaeter in der Liste gewaehlt: in die Mitte holen (beim Oeffnen bleiben alle Orte im Bild)
        var vorher by remember { mutableStateOf(gewaehlt) }
        LaunchedEffect(gewaehlt) {
            if (gewaehlt != vorher) mit.firstOrNull { it.name.equals(gewaehlt, ignoreCase = true) }?.let { zustand.setze(it.lat!!, it.lng!!, maxOf(zustand.zoom, 9)) }
            vorher = gewaehlt
        }
        // Der gewaehlte Ort steht immer einzeln, die uebrigen werden gruppiert
        val gruppen = remember(mit, zustand.zoom, gewaehlt) {
            val (ich, rest) = mit.partition { it.name.equals(gewaehlt, ignoreCase = true) }
            ortsGruppen(rest, zustand.zoom) + ich.map { listOf(it) }
        }
        val pins = gruppen.map { g ->
            val ereignisse = g.sumOf { it.events }
            val drin = g.any { it.name.equals(gewaehlt, ignoreCase = true) }
            // Nah heran (ab Zoom 14) steht der Name am Punkt - so sieht man, welcher Hof welcher ist
            if (g.size == 1) KartenPin(g[0].lat!!, g[0].lng!!, text = "$ereignisse", farbe = if (drin) farbeGewaehlt else ortFarbe(ereignisse), radiusDp = ortRadius(ereignisse), tag = g[0],
                beschriftung = if (zustand.zoom >= 14) de.bgghome.webtrees.nativ.data.Ortsnamen.blatt(g[0].name) else null)
            else KartenPin(g.map { it.lat!! }.average(), g.map { it.lng!! }.average(), text = "${g.size}",
                farbe = if (drin) farbeGewaehlt else farbeGruppe, radiusDp = ortRadius(ereignisse), tag = g)
        }
        KachelKarte(zustand, KachelEbene.STANDARD, Modifier.fillMaxSize(), pins = pins, onPinTap = { p ->
            when (val t = p.tag) {
                is de.bgghome.webtrees.nativ.api.PlaceSummary -> onWahl(t.name)
                // Gruppe: hineinzoomen, bis sie zerfaellt
                is List<*> -> zustand.setze(p.lat, p.lon, (zustand.zoom + 2).coerceAtMost(KachelEbene.STANDARD.maxZoom))
            }
        })
        // Oben: wie viele Orte fehlen
        val ohne = orte.size - mit.size
        if (ohne > 0) Text(stringResource(Res.string.desk_places_without_coords, ohne, orte.size),
            Modifier.align(Alignment.TopStart).padding(8.dp).background(farben.surface.copy(alpha = 0.92f), MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
        // Unten rechts: Legende
        Column(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(farben.surface.copy(alpha = 0.92f), MaterialTheme.shapes.small).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(Res.string.desk_places_legend), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            listOf(farbeWenig to "1–19", farbeMittel to "20–99", farbeViel to "100+").forEach { (f, t) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(f, androidx.compose.foundation.shape.CircleShape))
                    Text(t, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(farbeGruppe, androidx.compose.foundation.shape.CircleShape))
                Text(stringResource(Res.string.desk_places_legend_cluster), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
        // Unten links: der gewaehlte Ort mit Knopf zur Ansicht
        mit.firstOrNull { it.name.equals(gewaehlt, ignoreCase = true) }?.let { o ->
            Row(Modifier.align(Alignment.BottomStart).padding(8.dp).background(farben.surface, MaterialTheme.shapes.small)
                .border(1.dp, farben.outlineVariant, MaterialTheme.shapes.small).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.widthIn(max = 360.dp)) {
                    Text(o.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${o.events} " + stringResource(Res.string.desk_place_events) + " · ${o.individuals} " + stringResource(Res.string.desk_col_persons),
                        style = MaterialTheme.typography.labelSmall, color = farben.onSurfaceVariant)
                }
                TextButton(onClick = { onAnzeigen(o.name) }) { Text(stringResource(Res.string.desk_places_show)) }
            }
        }
    }
}

/** Was die Ortsseite von aussen holt; leer, solange es nichts gibt. */
internal data class OrtAussen(
    val heute: List<GovStufe> = emptyList(), val frueher: List<GovStufe> = emptyList(),
    val wiki: OrtWikimedia = OrtWikimedia(null, null, null), val genWiki: String? = null, val extern: List<Pair<String, String>> = emptyList(),
)

/**
 * Bilder aus Wikimedia Commons, die nicht zum Ort passen (gleichnamiger Ort anderswo, Issue 88): je Ort ausgeblendet,
 * nur auf diesem PC - im Stammbaum steht von diesen Bildern ohnehin nichts.
 */
internal object OrtBilderWeg {
    private const val KEY = "ortbilder_weg"
    var stand by mutableStateOf(0); private set
    private fun alle(): Set<String> = DeskLayout.prefs.getString(KEY, null).orEmpty().split('\n').filter(String::isNotBlank).toSet()
    private fun eintrag(ort: String, seite: String) = ort.lowercase() + "\t" + seite
    fun ist(ort: String, seite: String): Boolean { stand; return eintrag(ort, seite) in alle() }
    fun weg(ort: String, seite: String) { DeskLayout.prefs.putString(KEY, (alle() + eintrag(ort, seite)).joinToString("\n")); stand++ }
    fun hat(ort: String): Boolean { stand; return alle().any { it.startsWith(ort.lowercase() + "\t") } }
    fun zurueck(ort: String) { DeskLayout.prefs.putString(KEY, alle().filterNot { it.startsWith(ort.lowercase() + "\t") }.joinToString("\n")); stand++ }
}

internal fun ortAussen(o: PlaceDetail, userAgent: String?): OrtAussen {
    userAgent?.let { OrtExtern.userAgent = it }
    val gov = o.location?.gov
    val obj = gov?.let { OrtExtern.govObjekt(it) }
    val (heute, frueher) = gov?.let { OrtExtern.govKetten(it) } ?: (emptyList<GovStufe>() to emptyList())
    val qid = obj?.extern?.firstOrNull { it.startsWith("wikidata:", ignoreCase = true) }?.substringAfter(':')
    val wiki = OrtExtern.wikimedia(o.levels.firstOrNull() ?: o.name, o.lat, o.lng, qid, suche = o.levels.take(2).joinToString(" ").ifBlank { o.name })
    val extern = OrtExtern.externeLinks(obj?.extern.orEmpty()) +
        (if (qid == null && wiki.qid != null) listOf("Wikidata" to "https://www.wikidata.org/wiki/${wiki.qid}") else emptyList())
    return OrtAussen(heute, frueher, wiki, gov?.let { OrtExtern.genWiki(it) }, extern)
}

/** Kopf der Ortsseite wie im Ortsregister: Titelbild, Kacheln, GOV-Hierarchie, Nachschlagen. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OrtKopf(o: PlaceDetail, aussen: OrtAussen?, openWeb: (String) -> Unit, pflege: OrtPflege? = null, angaben: @Composable () -> Unit) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    val leaf = o.levels.firstOrNull() ?: o.name
    // Titelbild: ein eigenes Foto am Ortsdatensatz geht vor, sonst der Vorschlag aus Wikimedia Commons
    val eigenes = o.location?.media?.firstOrNull { it.isImage && it.thumb != null }
    // Ausgeblendete Bilder (passen nicht zu diesem Ort) fallen weg
    val vorschlag = aussen?.wiki?.bild?.takeIf { !OrtBilderWeg.ist(o.name, it.seite) }
    val galerieAlle = aussen?.wiki?.galerie.orEmpty().filter { !OrtBilderWeg.ist(o.name, it.seite) }
    // Bilder aus Wikimedia Commons zum Grossansehen: der Vorschlag (wenn er oben steht) und die Galerie darunter
    val commons = listOfNotNull(vorschlag.takeIf { eigenes == null }) + galerieAlle
    val wegMenue: (OrtBild) -> List<Menuepunkt> = { b ->
        listOfNotNull(
            Menuepunkt(de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_image_hide)) { OrtBilderWeg.weg(o.name, b.seite) },
            if (OrtBilderWeg.hat(o.name)) Menuepunkt(de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_place_images_unhide)) { OrtBilderWeg.zurueck(o.name) } else null,
        )
    }
    var gross by remember(o.name) { mutableStateOf<Int?>(null) }
    // Wer bearbeiten darf, haengt ein Commons-Bild als Medienobjekt an den Ortsdatensatz - mit Urheber, Lizenz und Quelle
    // in der Notiz, wie die Lizenzen es verlangen. Danach steht es oben als eigenes Bild.
    val uebernehmen: (suspend (OrtBild) -> Unit)? = pflege?.let { pf ->
        { b ->
            val bytes = withContext(Dispatchers.IO) { OrtExtern.bildLaden(b.bild) } ?: throw java.io.IOException(b.bild)
            val datei = b.seite.substringAfterLast("File:").substringAfterLast('/').let { java.net.URLDecoder.decode(it, "UTF-8") }.ifBlank { "commons.jpg" }
            val mime = if (datei.lowercase().endsWith(".png")) "image/png" else "image/jpeg"
            val notiz = listOfNotNull(b.urheber?.let { "© $it" }, b.lizenz, "Wikimedia Commons: " + b.seite).joinToString("\n")
            val xref = pf.locXref(o)
            withContext(Dispatchers.IO) { pf.viewModel.client.uploadMedia(pf.tree, xref, bytes, datei, mime, o.levels.firstOrNull() ?: o.name, type = "photo", note = notiz) }
            pf.onGeaendert()
        }
    }
    gross?.let { i -> CommonsBetrachter(commons, i, openWeb, uebernehmen, verbergen = { b -> OrtBilderWeg.weg(o.name, b.seite) }) { gross = null } }
    val bild: @Composable () -> Unit = { if (eigenes != null || vorschlag != null) {
        Kontextmenue(items = { if (eigenes == null && vorschlag != null) wegMenue(vorschlag) else emptyList() }) {
        Box(Modifier.fillMaxWidth().height(200.dp).border(1.dp, farben.outlineVariant)
            .then(if (eigenes == null && vorschlag != null) Modifier.clickable { gross = 0 } else Modifier)) {
            coil3.compose.AsyncImage(model = eigenes?.thumb ?: vorschlag?.bild, contentDescription = o.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (eigenes == null && vorschlag != null) {
                val nachweis = listOfNotNull(vorschlag.urheber?.let { "© $it" }, vorschlag.lizenz, stringResource(Res.string.desk_place_image_hint)).joinToString(" · ")
                Text(nachweis, Modifier.align(Alignment.BottomEnd).background(farben.surface.copy(alpha = 0.85f)).clickable { openWeb(vorschlag.seite) }
                    .padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Was das vorgeschlagene Bild zeigt, in den Worten von Wikimedia Commons - es kann der Hauptort statt des Teilorts sein
        if (eigenes == null) vorschlag?.beschreibung?.let { Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    } else if (OrtBilderWeg.hat(o.name)) {
        // Alle Vorschlaege ausgeblendet: der Weg zurueck bleibt sichtbar
        Text(stringResource(Res.string.desk_place_images_unhide), Modifier.clickable { OrtBilderWeg.zurueck(o.name) }.padding(vertical = if (finger) 14.dp else 4.dp),
            style = MaterialTheme.typography.labelMedium, color = farben.primary)
    }
    // Galerie: weitere Bilder aus Wikimedia Commons, nur angezeigt (nichts davon steht im Stammbaum)
    val galerie = galerieAlle
    if (galerie.isNotEmpty()) {
        Text(stringResource(Res.string.desk_place_gallery), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Sechs gleich breite Quadrate, die sich nach der Spalte richten
            (0 until 6).forEach { i ->
                val b = galerie.getOrNull(i)
                Box(Modifier.weight(1f).aspectRatio(1f)) {
                    if (b != null) Kontextmenue(items = { wegMenue(b) }) {
                        Tipp(listOfNotNull(b.urheber?.let { "© $it" }, b.lizenz).joinToString(" · ").ifBlank { null }) {
                            coil3.compose.AsyncImage(model = b.bild, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().border(1.dp, farben.outlineVariant).clickable { gross = commons.indexOf(b).coerceAtLeast(i) })
                        }
                    }
                }
            }
        }
    }
    }
    // Kacheln: Ereignisse nach Art
    val kacheln: @Composable (Int) -> Unit = { jeZeile -> o.eventCounts?.let { z ->
        val u = o.eventCountsBelow
        listOf(Triple(z.birth, u?.birth, Res.string.desk_place_births), Triple(z.marriage, u?.marriage, Res.string.desk_place_marriages),
            Triple(z.death, u?.death, Res.string.desk_place_deaths), Triple(z.other, u?.other, Res.string.desk_place_other_events)).chunked(jeZeile).forEach { reihe ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            reihe.forEach { (n, mit, t) ->
                Column(Modifier.weight(1f).border(1.dp, farben.outlineVariant, MaterialTheme.shapes.small).padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", style = MaterialTheme.typography.headlineSmall, color = if (n > 0) farben.primary else farben.outline)
                    Text(stringResource(t), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
                    if (mit != null && mit > n) Text(stringResource(Res.string.desk_place_with_below, mit), style = MaterialTheme.typography.labelMedium, color = farben.onSurface)
                }
            }
        }
        }
    } }
    // GOV-Hierarchie (von oben nach unten), sonst die Ebenen des Ortsnamens
    val hierarchie: @Composable () -> Unit = {
    if (aussen == null && o.location?.gov != null) Text(stringResource(Res.string.desk_place_loading), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
    aussen?.heute?.takeIf { it.size > 1 }?.let { heute ->
        Text(stringResource(Res.string.desk_place_hierarchy), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        @Composable
        fun Kette(label: String, k: List<GovStufe>) = Row {
            Text(label, Modifier.width(130.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            SelectionContainer {
                // Stadt und gleichnamiger Kreis (GOV: zwei Objekte) nur einmal
                val namen = k.reversed().map { it.name }.fold(listOf<String>()) { acc, n -> if (acc.lastOrNull() == n) acc else acc + n }
                Text(namen.joinToString(" › "), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Kette(stringResource(Res.string.desk_place_today), heute)
        aussen.frueher.takeIf { it.size > 1 }?.let { f ->
            val zeit = f.getOrNull(1)?.let { st -> listOfNotNull(st.von, st.bis).joinToString("–") }.orEmpty()
            Kette(stringResource(Res.string.desk_place_earlier) + if (zeit.isNotEmpty()) " ($zeit)" else "", f)
        }
    }
    }
    // Nachschlagen: GOV, GenWiki, Wikipedia, Archivportale, externe Kennungen aus GOV
    val gov = o.location?.gov
    val links = buildList {
        add("GOV" to (gov?.let { "https://gov.genealogy.net/item/show/$it" } ?: ("https://gov.genealogy.net/search/name?name=" + java.net.URLEncoder.encode(leaf, "UTF-8"))))
        aussen?.genWiki?.let { add("GenWiki" to it) }
        // Geovis (CompGen-Karte): auf den Ort zentriert, wenn Koordinaten da sind
        if (o.lat != null && o.lng != null) {
            // Ein Haus nah heran (wie die Hoefeliste des Online-OFB), ein Ort weiter weg
            val haus = de.bgghome.webtrees.nativ.data.Haustypen.klasse(o.location?.type, o.location?.govType, leaf, o.children.isNotEmpty()) == de.bgghome.webtrees.nativ.data.OrtsKlasse.HAUS
            add("Geovis" to "https://geovis.genealogy.net/?center=${if (haus) 17 else 14}/%.5f/%.5f/!".format(java.util.Locale.ROOT, o.lat, o.lng))
        }
        add("Wikipedia" to (aussen?.wiki?.wikipedia ?: ("https://${java.util.Locale.getDefault().language}.wikipedia.org/w/index.php?search=" + java.net.URLEncoder.encode(leaf, "UTF-8"))))
        addAll(OrtExtern.suchLinks(leaf))
        addAll(aussen?.extern.orEmpty())
    }
    val linkleiste: @Composable () -> Unit = {
    Text(stringResource(Res.string.desk_place_links), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        links.forEach { (name, url) ->
            Text("$name ↗", Modifier.border(1.dp, farben.outlineVariant, MaterialTheme.shapes.small).clickable { openWeb(url) }.padding(horizontal = if (finger) 12.dp else 8.dp, vertical = if (finger) 14.dp else 3.dp),
                style = MaterialTheme.typography.labelMedium, color = farben.primary)
        }
    }
    Text(stringResource(Res.string.desk_place_external_note), style = MaterialTheme.typography.labelSmall, color = farben.outline)
    }
    // Breit: links Bild und Angaben, rechts Kacheln, Hierarchie und Nachschlagen - so passt meist alles ohne Rollen
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 640.dp) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { bild(); angaben() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { kacheln(2); hierarchie(); linkleiste() }
        } else Column {
            bild(); kacheln(4); hierarchie(); linkleiste()
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = farben.outlineVariant)
            angaben()
        }
    }
}

/** Was die Reiter zum Schreiben brauchen - nur mit Bearbeitungsrecht und Server ab API-Stufe 22. */
class OrtPflege(val tree: String, val viewModel: AppViewModel, val archive: de.bgghome.webtrees.nativ.api.ArchiveOverview?, val onGeaendert: () -> Unit) {
    /** Der _LOC des Orts - fehlt er, wird er angelegt (leer, nur mit dem Namen). */
    suspend fun locXref(o: PlaceDetail): String = o.location?.xref
        ?: withContext(Dispatchers.IO) { viewModel.client.savePlace(tree, de.bgghome.webtrees.nativ.api.PlaceRequest(o.name)).xref }
}

/** Notiz am Ortsdatensatz direkt schreiben; weitere Notizen (z. B. Notiz-Datensaetze) darunter nur lesend. */
@Composable
private fun OrtNotizen(o: PlaceDetail, pflege: OrtPflege?) {
    val notizen = o.location?.notes.orEmpty()
    if (pflege == null) {
        if (notizen.isEmpty()) Leer() else notizen.forEach { SelectionContainer { de.bgghome.webtrees.nativ.ui.NotizText(it, style = MaterialTheme.typography.bodyMedium) } }
        return
    }
    val alt = notizen.firstOrNull().orEmpty()
    var text by remember(o.name, alt) { mutableStateOf(alt) }
    var speichert by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 8,
        label = { Text(stringResource(Res.string.fact_note)) })
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_save), {
            speichert = true; fehler = null
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { pflege.viewModel.client.savePlace(pflege.tree, de.bgghome.webtrees.nativ.api.PlaceRequest(o.name, note = text.trim())) } }
                    .onSuccess { pflege.onGeaendert() }.onFailure { fehler = meldung(it) }
                speichert = false
            }
        }, aktiv = text.trim() != alt.trim() && !speichert, symbol = Symbole.bild("speichern"))
        fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
    notizen.drop(1).forEach { SelectionContainer { de.bgghome.webtrees.nativ.ui.NotizText(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium) } }
}

/** Quellen am Ortsdatensatz; mit Bearbeitungsrecht "Quelle zitieren" (allgemeiner Verweis am _LOC). */
@Composable
private fun OrtQuellen(o: PlaceDetail, pflege: OrtPflege?, openWeb: ((String) -> Unit)? = null) {
    val q = o.location?.sources.orEmpty()
    if (q.isEmpty() && pflege == null) Leer()
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    val quelleOeffnen = LocalQuelleOeffnen.current
    q.forEachIndexed { nummer, s ->
        val titel = s.title ?: s.xref.orEmpty()
        // Eine Quelle als reiner Text kann eine Internetadresse sein (so schreiben es andere Programme) - dann anklickbar
        val adresse = titel.trim().takeIf { s.xref == null && (it.startsWith("http://") || it.startsWith("https://")) }
        // Der Titel oeffnet die Quelle in der Quellenverwaltung
        val kennung = s.xref?.takeIf { quelleOeffnen != null && it.isNotBlank() }
        val klick = when {
            adresse != null && openWeb != null -> Modifier.clickable { openWeb(adresse) }
            kennung != null -> Modifier.clickable { quelleOeffnen?.invoke(kennung) }
            else -> Modifier
        }
        val titelFarbe = if (adresse != null || kennung != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        val streifen = Modifier.fillMaxWidth().background(if (nummer % 2 == 1) farben.primary.copy(alpha = 0.06f) else farben.surface)
        // Mit dem Finger oeffnet die ganze Zeile in Zielhoehe, die Seitenangabe steht unter dem Titel
        if (finger) Row(streifen.zielHoehe().then(klick).padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = titelFarbe)
                s.page?.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        } else Row(streifen.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(titel, Modifier.width(360.dp).then(klick),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = titelFarbe)
            Text(s.page.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (pflege == null) return
    var ziel by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    de.bgghome.webtrees.deskui.Knopf("+ " + stringResource(Res.string.desk_cite_add), { scope.launch { runCatching { pflege.locXref(o) }.onSuccess { ziel = it } } },
        Modifier.padding(top = 8.dp), symbol = Symbole.bild("quellen"))
    ziel?.let { x -> ZitatDialog(ZitatZiel(x, null, null, null), pflege.tree, pflege.viewModel, onDismiss = { ziel = null; pflege.onGeaendert() }) }
}

/** Fotos und Dokumente am Ortsdatensatz: Datei hochladen, vorhandenes Medium (auch aus dem Archiv) verknuepfen, loesen. */
@Composable
private fun OrtMedien(o: PlaceDetail, pflege: OrtPflege?, openWeb: (String) -> Unit) {
    val m = o.location?.media.orEmpty()
    if (m.isEmpty() && pflege == null) { Leer(); return }
    val scope = rememberCoroutineScope()
    var fehler by remember { mutableStateOf<String?>(null) }
    var waehlen by remember { mutableStateOf<String?>(null) }
    var bearbeiten by remember { mutableStateOf<de.bgghome.webtrees.nativ.api.MediaJson?>(null) }
    var ziehtDarueber by remember { mutableStateOf(false) }
    fun medienSetzen(neu: List<String>) {
        if (pflege == null) return
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { pflege.viewModel.client.savePlace(pflege.tree, de.bgghome.webtrees.nativ.api.PlaceRequest(o.name, media = neu.distinct())) } }
                .onSuccess { pflege.onGeaendert() }.onFailure { fehler = meldung(it) }
        }
    }
    fun hochladen(dateien: List<java.io.File>) {
        if (pflege == null || dateien.isEmpty()) return
        scope.launch {
            runCatching {
                val x = pflege.locXref(o)
                dateien.forEach { datei ->
                    val bytes = withContext(Dispatchers.IO) { datei.readBytes() }
                    withContext(Dispatchers.IO) { pflege.viewModel.client.uploadMedia(pflege.tree, x, bytes, datei.name, mimeVon(datei), titelAusDatei(datei)) }
                }
            }.onSuccess { pflege.onGeaendert() }.onFailure { fehler = meldung(it) }
        }
    }
    // Mit dem Finger kommen die Dateien aus der Dateiwahl des Systems
    val finger = LocalFinger.current
    val dateiWahl = dateiwahlMehrere { hochladen(it) }
    // Dateien aus dem Dateimanager hineinziehen; waehrend des Ziehens ist der Bereich umrandet
    val ablage = remember(pflege, o.name) {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = true }
            override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = false }
            override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = false }
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                ziehtDarueber = false
                val dateien = abgelegteDateien(event)
                hochladen(dateien)
                return dateien.isNotEmpty()
            }
        }
    }
    Column(
        (if (pflege != null) Modifier.dragAndDropTarget(shouldStartDragAndDrop = { true }, target = ablage) else Modifier)
            .fillMaxWidth().border(if (ziehtDarueber) 2.dp else 0.dp, if (ziehtDarueber) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, MaterialTheme.shapes.small)
            .padding(if (ziehtDarueber) 6.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (m.isNotEmpty()) MedienReihe(m, openWeb,
            onLoesen = if (pflege != null) ({ x -> medienSetzen(m.map { it.xref }.filter { it != x.xref }) }) else null,
            onBearbeiten = if (pflege != null) ({ x -> bearbeiten = x }) else null)
        if (pflege != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_source_add_file),
                    { if (finger) dateiWahl() else dateiOeffnen(scanDialogTitel())?.let { hochladen(listOf(it)) } }, symbol = Symbole.bild("neu"))
                de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_media_existing),
                    { scope.launch { runCatching { pflege.locXref(o) }.onSuccess { waehlen = it }.onFailure { fehler = meldung(it) } } }, symbol = Symbole.bild("fotos"))
            }
            if (!finger) Text(stringResource(Res.string.desk_media_drop_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
    if (pflege != null) waehlen?.let { x ->
        MedienWahlDialog(pflege.tree, pflege.viewModel.client, m.map { it.xref }.toSet(), onDismiss = { waehlen = null },
            archive = pflege.archive, rechteXref = x) { neu -> waehlen = null; medienSetzen(m.map { it.xref } + neu.xref) }
    }
    if (pflege != null) bearbeiten?.let { medium ->
        MediumDialog(medium, onDismiss = { bearbeiten = null }) { titel, art ->
            bearbeiten = null
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { pflege.viewModel.client.mediaObject(pflege.tree, medium.xref, titel, art) } }
                    .onSuccess { pflege.onGeaendert() }.onFailure { fehler = meldung(it) }
            }
        }
    }
}

/** Grossansicht der Bilder aus Wikimedia Commons: blaettern mit Knoepfen oder Pfeiltasten, Bildnachweis, Link zur Quelle. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CommonsBetrachter(bilder: List<OrtBild>, start: Int, openWeb: (String) -> Unit, uebernehmen: (suspend (OrtBild) -> Unit)? = null,
                              verbergen: ((OrtBild) -> Unit)? = null, onClose: () -> Unit) {
    if (bilder.isEmpty()) return
    val finger = LocalFinger.current
    var i by remember { mutableStateOf(start.coerceIn(0, bilder.lastIndex)) }
    val b = bilder[i]
    val fokus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fokus.requestFocus() } }
    fun weiter(d: Int) { i = (i + d + bilder.size) % bilder.size }
    var laeuft by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    WtAlertDialog(
        onDismissRequest = onClose,
        title = { Text("${i + 1} / ${bilder.size}") },
        text = {
            Column(Modifier.width(960.dp).focusRequester(fokus).focusable().onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                    Key.DirectionLeft -> { weiter(-1); true }
                    Key.DirectionRight -> { weiter(1); true }
                    else -> false
                }
            }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Bildhoehe nach dem Fenster: bei kleinem Fenster wurden Unterschrift und Bildnachweis abgeschnitten (Issue 108)
                val fensterHoehe = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() }
                coil3.compose.AsyncImage(model = b.bild, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height((fensterHoehe - 330.dp).coerceIn(220.dp, 600.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                b.beschreibung?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(listOfNotNull(b.urheber?.let { "© $it" }, b.lizenz).joinToString(" · "), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(Res.string.desk_place_gallery_source) + " ↗", Modifier.clickable { openWeb(b.seite) }.padding(horizontal = if (finger) 12.dp else 4.dp, vertical = if (finger) 14.dp else 4.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        breite = 1000.dp,
        confirmButton = {
            // Mit dem Finger brechen die Knoepfe um, wenn sie nicht in eine Zeile passen
            ZeileOderUmbruch(senkrecht = Alignment.Top) {
                DialogKnopf(onClick = { weiter(-1) }, enabled = bilder.size > 1, text = "‹")
                DialogKnopf(onClick = { weiter(1) }, enabled = bilder.size > 1, text = "›")
                if (uebernehmen != null) DialogKnopf(enabled = !laeuft, onClick = {
                    laeuft = true; fehler = null
                    scope.launch { runCatching { uebernehmen(b) }.onSuccess { onClose() }.onFailure { fehler = meldung(it) }; laeuft = false }
                }, text = stringResource(Res.string.desk_place_image_take))
                if (verbergen != null) DialogKnopf(onClick = { verbergen(b); onClose() }, text = stringResource(Res.string.desk_place_image_hide))
                DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close), haupt = true)
            }
        },
    )
}
