package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.LocalAppName
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.meldung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.reflect.KProperty

/*
 * Listen in der vollstaendigen Ansicht des Tablets: links die Listenarten, daneben die Einstellungen, rechts die Liste
 * selbst zum Lesen; hochkant stehen Listenart und Einstellungen ueber der Liste. Gedruckt wird ueber den Druckdienst des
 * Geraets; die Einstellungen teilt die Seite mit dem Fenster am PC.
 */

/** Die Listenarten in ihren Gruppen (Vorfahren, Nachfahren, ganzer Stammbaum). */
internal val listenGruppen = listOf(
    Res.string.desk_chart_group_ancestors to listOf(ListenArt.Ahnen, ListenArt.Spitzenahnen, ListenArt.Stammlinie, ListenArt.Mutterstamm, ListenArt.Ahnenwertung),
    Res.string.desk_chart_group_descendants to listOf(ListenArt.Stamm, ListenArt.Nachfahrenzahl),
    Res.string.desk_list_group_tree to listOf(ListenArt.Ereignisse, ListenArt.Namen, ListenArt.Orte, ListenArt.Familien, ListenArt.Fakten, ListenArt.Taufpaten, ListenArt.Vollstaendigkeit, ListenArt.Personenblatt),
)

/** Liest den Wert und gibt jede Aenderung weiter - so schreiben sich die Einstellungen wie mit einer eigenen Variablen. */
private class Weitergabe(val wert: ListenOptionen, val setzen: (ListenOptionen) -> Unit) {
    operator fun getValue(a: Any?, p: KProperty<*>): ListenOptionen = wert
    operator fun setValue(a: Any?, p: KProperty<*>, v: ListenOptionen) = setzen(v)
}

/** Die Einstellungen einer Listenart - am PC im Fenster "Liste erstellen", am Tablet auf der Seite. */
@Composable
internal fun ColumnScope.ListenEinstellungen(art: ListenArt, state: UiState, wert: ListenOptionen, setzen: (ListenOptionen) -> Unit) {
    var o by Weitergabe(wert, setzen)
    if (art != ListenArt.Ereignisse) {
        val wer = state.detail?.takeIf { it.person.xref == state.root }?.person?.name ?: state.people.firstOrNull { it.xref == state.root }?.name.orEmpty()
        Einstellung(stringResource(Res.string.desk_chart_person)) { Text(wer, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
    }
    if (art in vorfahrenArten || art in nachfahrenArten) Einstellung(stringResource(Res.string.desk_chart_generations)) {
        Auswahl(o.generationen.toString(), (2..listenMaxGen(art)).map { it.toString() }) { o = o.copy(generationen = it.toInt()) }
    }
    if (art == ListenArt.Stamm) {
        Einstellung(stringResource(Res.string.desk_list_numbering), stringResource(Res.string.tipp_list_numbering)) {
            val namen = Nummerierung.entries.associateWith { nummerierungNamen[it] ?: stringResource(Res.string.desk_list_numbering_serial) }
            Auswahl(namen.getValue(o.nummerierung), namen.values.toList()) { w -> o = o.copy(nummerierung = namen.entries.first { it.value == w }.key) }
        }
        Haken(stringResource(Res.string.desk_chart_spouses), o.partner) { o = o.copy(partner = it) }
        Haken(stringResource(Res.string.desk_chart_name_bearers), o.namenstraeger, stringResource(Res.string.tipp_name_bearers)) { o = o.copy(namenstraeger = it) }
    }
    if (art == ListenArt.Ereignisse) {
        listOf("BIRT" to Res.string.desk_ev_birth, "CHR" to Res.string.desk_ev_baptism, "MARR" to Res.string.desk_ev_marriage,
            "DEAT" to Res.string.desk_ev_death, "BURI" to Res.string.desk_ev_burial).forEach { (tag, name) ->
            Haken(stringResource(name), tag in o.ereignisse) { an -> o = o.copy(ereignisse = if (an) o.ereignisse + tag else o.ereignisse - tag) }
        }
        Haken(stringResource(Res.string.desk_list_calendar), o.kalender, stringResource(Res.string.tipp_calendar)) { o = o.copy(kalender = it) }
    }
    if (art == ListenArt.Orte) {
        val arten = listOf(OrtslistenArt.NurOrte to stringResource(Res.string.desk_list_places_only),
            OrtslistenArt.Familiennamen to stringResource(Res.string.desk_list_places_surnames),
            OrtslistenArt.Personen to stringResource(Res.string.desk_list_places_persons))
        Einstellung(stringResource(Res.string.desk_list_places_kind)) {
            Auswahl(arten.first { it.first == o.ortsArt }.second, arten.map { it.second }) { w -> o = o.copy(ortsArt = arten.first { it.second == w }.first) }
        }
        Haken(stringResource(Res.string.desk_list_places_details), o.ortsDetails, stringResource(Res.string.tipp_place_details)) { o = o.copy(ortsDetails = it) }
        Haken(stringResource(Res.string.desk_list_places_notes), o.ortsNotizen) { o = o.copy(ortsNotizen = it) }
        Haken(stringResource(Res.string.desk_list_places_sources), o.ortsQuellen) { o = o.copy(ortsQuellen = it) }
    }
    if (art == ListenArt.Familien) Haken(stringResource(Res.string.desk_book_sort_chrono), o.chronologisch) { o = o.copy(chronologisch = it) }
    // Personenblatt zum Weitergeben: nur, was Mitglieder bzw. Besucher sehen duerften (ab API-Stufe 36)
    if (art == ListenArt.Personenblatt && state.info.hat(de.bgghome.webtrees.nativ.api.API_ACCESS)) {
        Einstellung(stringResource(Res.string.desk_book_public), stringResource(Res.string.tipp_sheet_public)) {
            val werte = listOf(stringResource(Res.string.desk_book_public_all), stringResource(Res.string.desk_book_public_members), stringResource(Res.string.desk_book_public_visitors))
            Auswahl(werte[o.sicht.ordinal], werte) { w -> o = o.copy(sicht = Sichtbarkeit.entries[werte.indexOf(w)]) }
        }
    }
    if (art == ListenArt.Fakten) Einstellung(stringResource(Res.string.desk_list_fact)) {
        val werte = listOf("OCCU" to stringResource(Res.string.desk_list_fact_occupation), "RELI" to stringResource(Res.string.desk_list_fact_religion))
        Auswahl(werte.first { it.first == o.fakt }.second, werte.map { it.second }) { w -> o = o.copy(fakt = werte.first { it.second == w }.first) }
    }
    if (art in setOf(ListenArt.Ereignisse, ListenArt.Orte, ListenArt.Familien, ListenArt.Taufpaten)) {
        OutlinedTextField(o.ortFilter, { o = o.copy(ortFilter = it) }, label = { Text(stringResource(Res.string.desk_list_place_filter)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
    }
    if (art !in setOf(ListenArt.Ahnenwertung, ListenArt.Nachfahrenzahl, ListenArt.Ereignisse, ListenArt.Personenblatt, ListenArt.Namen, ListenArt.Orte,
            ListenArt.Familien, ListenArt.Fakten, ListenArt.Taufpaten, ListenArt.Vollstaendigkeit)) {
        Haken(stringResource(Res.string.desk_chart_places), o.orte) { o = o.copy(orte = it) }
        Haken(stringResource(Res.string.desk_chart_full_dates), o.volleDaten, stringResource(Res.string.tipp_full_dates)) { o = o.copy(volleDaten = it) }
    }
}

/** Eine Liste am Bildschirm: Ueberschriften, eingerueckte Zeilen und Tabellenzeilen wie auf dem Blatt. */
@Composable
internal fun ZeilenAnsicht(zeilen: List<Zeile>, modifier: Modifier = Modifier) {
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 16.dp)) {
        items(zeilen) { z ->
            when {
                z.spalten.isNotEmpty() -> Row(Modifier.fillMaxWidth().padding(start = (z.einzug * 16).dp, top = 2.dp, bottom = 2.dp)) {
                    val anteile = z.anteile.takeIf { it.size == z.spalten.size } ?: List(z.spalten.size) { 1f / z.spalten.size }
                    z.spalten.forEachIndexed { i, t ->
                        Text(t, Modifier.weight(anteile[i].coerceAtLeast(0.01f)).padding(end = 6.dp), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (z.fett) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                z.text.isBlank() -> Spacer(Modifier.height(10.dp))
                z.gross -> Text(z.text, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge)
                else -> Text(z.text, Modifier.padding(start = (z.einzug * 16).dp, top = 2.dp, bottom = 2.dp), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (z.fett) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ArtZeile(text: String, gewaehlt: Boolean, onClick: () -> Unit) {
    val farben = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(if (gewaehlt) farben.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (gewaehlt) farben.onSecondaryContainer else farben.onSurfaceVariant)
    }
}

/** Seite "Liste erstellen" der vollstaendigen Ansicht. */
@Composable
internal fun ListenSeite(start: ListenArt, state: UiState, viewModel: AppViewModel, onClose: () -> Unit) {
    Arbeitsfenster(onCloseRequest = onClose, title = stringResource(Res.string.desk_list_window), name = "fenster_listen_seite", breite = 1180, hoehe = 860) {
        val appName = LocalAppName.current
        val baum = state.tree?.title.orEmpty()
        // Die gewaehlte Listenart uebersteht das Drehen des Tablets
        var artName by rememberSaveable(start) { mutableStateOf(start.name) }
        val art = ListenArt.valueOf(artName)
        var o by remember(art) { mutableStateOf(ListenWahl.laden(art)) }
        LaunchedEffect(art, o) { ListenWahl.sichern(art, o) }
        val zeilen by produceState<Result<List<Zeile>>?>(null, art, o, state.root, state.tree?.name) {
            value = null
            delay(150)
            val tree = state.tree; val root = state.root
            value = if (tree == null || root == null) null else withContext(Dispatchers.IO) {
                runCatching { listenZeilen(art, viewModel.client, tree.name, tree.title, root, o) }
            }
        }
        val titel = zeilen?.getOrNull()?.firstOrNull()?.text ?: stringResource(listenTexte.getValue(art).first)
        // Personenblatt fuer Mitglieder bzw. Besucher: in der Fusszeile vermerkt
        val fussBaum = if (art == ListenArt.Personenblatt && state.info.hat(de.bgghome.webtrees.nativ.api.API_ACCESS)) baum + sichtZusatz(o.sicht) else baum
        val farben = MaterialTheme.colorScheme
        val finger = LocalFinger.current
        // Beschreibung, Einstellungen und Druckknoepfe der gewaehlten Listenart - im breiten wie im schmalen Aufbau dieselben
        val druckKnoepfe: @Composable (Modifier) -> Unit = { platz ->
            val z = zeilen?.getOrNull()
            de.bgghome.webtrees.deskui.HauptKnopf(stringResource(Res.string.desk_print), { z?.let { ZeilenDruck.drucken(it, appName, fussBaum, titel) } }, platz, aktiv = !z.isNullOrEmpty())
            de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_pdf), { z?.let { ZeilenDruck.alsPdf(it, appName, fussBaum, titel) } }, platz, aktiv = !z.isNullOrEmpty())
        }
        val einstellungen: @Composable ColumnScope.(Boolean) -> Unit = { mitKnoepfen ->
            Text(stringResource(listenTexte.getValue(art).second), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            HorizontalDivider(color = farben.outlineVariant)
            ListenEinstellungen(art, state, o) { o = it }
            if (Geraet.druck && mitKnoepfen) {
                HorizontalDivider(color = farben.outlineVariant)
                druckKnoepfe(Modifier.fillMaxWidth())
            }
        }
        val liste: @Composable (Modifier) -> Unit = { ort ->
            Box(ort.background(farben.surface), contentAlignment = Alignment.TopCenter) {
                val fehler = zeilen?.exceptionOrNull()
                val z = zeilen?.getOrNull()
                when {
                    fehler != null -> Text(meldung(fehler), Modifier.padding(24.dp), color = farben.error)
                    z == null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text(stringResource(Res.string.desk_chart_loading_any), Modifier.padding(top = 8.dp), color = farben.onSurfaceVariant)
                    }
                    else -> ZeilenAnsicht(z, Modifier.fillMaxHeight().widthIn(max = 760.dp).fillMaxWidth())
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Hochkant reicht die Breite nicht fuer drei Spalten (250 + 330 dp liessen der Liste kaum Platz): die Listenart steht
            // dann als Auswahl ueber den Einstellungen, beides rollt in hoechstens zwei Fuenfteln der Hoehe, darunter die Liste in voller Breite
            val schmal = finger && maxWidth < 920.dp
            val oben = maxHeight * 0.4f
            if (schmal) Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().heightIn(max = oben).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val arten = listenGruppen.flatMap { it.second }
                    val namen = arten.map { stringResource(listenTexte.getValue(it).first) }
                    Auswahl(namen[arten.indexOf(art).coerceAtLeast(0)], namen) { w -> arten.getOrNull(namen.indexOf(w))?.let { artName = it.name } }
                    einstellungen(false)
                }
                // Drucken und PDF stehen fest unter den Einstellungen - im Rollbereich laegen sie ausser Sicht
                if (Geraet.druck) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    druckKnoepfe(Modifier.weight(1f))
                }
                HorizontalDivider(color = farben.outlineVariant)
                liste(Modifier.weight(1f).fillMaxWidth())
            } else Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(250.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    listenGruppen.forEach { (gruppe, arten) ->
                        Text(stringResource(gruppe), Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = farben.primary)
                        arten.forEach { a -> ArtZeile(stringResource(listenTexte.getValue(a).first), art == a) { artName = a.name } }
                    }
                }
                VerticalDivider(color = farben.outlineVariant)
                Column(Modifier.width(330.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(listenTexte.getValue(art).first), style = MaterialTheme.typography.titleLarge)
                    einstellungen(true)
                }
                VerticalDivider(color = farben.outlineVariant)
                liste(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}
