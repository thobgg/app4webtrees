package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import de.bgghome.webtrees.nativ.ui.meldung

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import de.bgghome.webtrees.nativ.ui.LocalStartKopf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.lokal.LokalBetrieb
import de.bgghome.webtrees.nativ.lokal.LokalOrte
import de.bgghome.webtrees.nativ.lokal.LokalerZugang
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppRoot
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.LocalAppName
import de.bgghome.webtrees.nativ.ui.login
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * Erster Start am PC (Stufe 4): zwei Wege nebeneinander - links mit einem webtrees verbinden (der Bildschirm der
 * App wie bisher), rechts einen neuen Stammbaum auf diesem PC anlegen. Danach sieht man keinen Server und kein Passwort.
 */
@Composable
fun DeskStart(viewModel: AppViewModel) {
    // Grund cremefarben, die beiden Wege je auf einer weissen Karte mit Schatten
    val karte = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    val farben = MaterialTheme.colorScheme
    val kartenform = Modifier.shadow(4.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)
    Surface(Modifier.fillMaxSize(), color = de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background) {
        Column(Modifier.fillMaxSize()) {
            // Marke oben ueber beiden Wegen; links ersetzt eine Ueberschrift den Programmnamen (der steht schon in der Marke)
            Box(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp), contentAlignment = Alignment.Center) { Markenkopf() }
            Row(Modifier.fillMaxWidth().weight(1f).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                CompositionLocalProvider(LocalStartKopf provides { Text(stringResource(Res.string.desk_connect_heading), style = MaterialTheme.typography.headlineMedium) }) {
                    Box(Modifier.weight(1f).fillMaxHeight().then(kartenform)) { AppRoot(viewModel) }
                }
                Box(Modifier.weight(1f).fillMaxHeight().then(kartenform)) { LokalAnlegen(viewModel) }
            }
        }
    }
}

/**
 * Stammbaum waehlen (nach der Anmeldung bei mehreren Baeumen und ueber "Stammbaum wechseln"): im selben Rahmen wie der
 * Startbildschirm - cremefarbener Grund, Marke oben, die Auswahl auf einer Karte. Vorher stand die Handy-Seite weiss im
 * ganzen Fenster (Issue 85).
 */
@Composable
fun DeskBaumwahl(viewModel: AppViewModel) {
    val karte = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    val farben = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: farben.background) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp), contentAlignment = Alignment.Center) { Markenkopf() }
            Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)
                .shadow(4.dp, karte).background(farben.surface, karte).border(1.dp, farben.primary.copy(alpha = 0.45f), karte).clip(karte)) {
                AppRoot(viewModel)
            }
        }
    }
}

@Composable
private fun LokalAnlegen(viewModel: AppViewModel) {
    val appName = LocalAppName.current
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Gibt es schon Stammbaeume auf diesem PC, oeffnet der Knopf den zuletzt benutzten - dann heisst er auch so
                // (vorher "Stammbaum anlegen", das hielt niemand fuer den Weg zurueck, Issue 31).
                val vorhanden = remember { LokalOrte.eingerichtet && LokalerZugang.laden() != null }
                Text(stringResource(if (vorhanden) Res.string.lokal_heading_existing else Res.string.lokal_heading), style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (vorhanden) stringResource(Res.string.lokal_text_existing) else stringResource(Res.string.lokal_text, appName),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LokalAnlegenFeld(viewModel, oeffnen = vorhanden)
                Text(
                    stringResource(Res.string.lokal_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Name, "Stammbaum anlegen", "Aus GEDCOM-Datei übernehmen", Fortschritt und Fehler - im Startbildschirm und im Dialog
 * "Stammbäume auf diesem PC" (dort mit [neu]: immer ein weiterer Baum, nie der vorhandene).
 */
@Composable
internal fun LokalAnlegenFeld(viewModel: AppViewModel, neu: Boolean = false, oeffnen: Boolean = false, onFertig: () -> Unit = {}) {
    val vorgabe = stringResource(Res.string.lokal_title_default)
    var titel by remember { mutableStateOf(vorgabe) }
    var schritt by remember { mutableStateOf<String?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // Anlegen, leer oder aus einer GEDCOM-Datei; blockiert (Auspacken, Import), also im Hintergrund.
    fun anlegen(gedcom: java.io.File?) {
        fehler = null
        schritt = "…"
        // Beim Uebernehmen heisst der Baum wie die Datei, solange der Name nicht von Hand geaendert wurde.
        val name = titel.trim().takeUnless { it.isEmpty() || (gedcom != null && it == vorgabe) }
            ?: gedcom?.nameWithoutExtension ?: vorgabe
        scope.launch {
            runCatching {
                val (adresse, zugang) = withContext(Dispatchers.IO) { LokalBetrieb.anlegen(name, gedcom, neu) { schritt = it } }
                viewModel.client.baseUrl = adresse
                viewModel.settings.baseUrl = viewModel.client.baseUrl
                // Gleich den eben angelegten Baum oeffnen, auch wenn schon andere da sind
                viewModel.settings.tree = zugang.baum
                viewModel.login(zugang.benutzer, zugang.passwort)
            }.onSuccess { onFertig() }.onFailure { fehler = meldung(it) }
            schritt = null
        }
    }
    val dialogTitel = stringResource(Res.string.lokal_gedcom_choose)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mit [oeffnen] kein Namensfeld: der Knopf oeffnet den vorhandenen Baum (LokaleEinrichtung.einrichten ohne GEDCOM)
        if (!oeffnen) OutlinedTextField(
            value = titel, onValueChange = { titel = it }, singleLine = true, enabled = schritt == null,
            label = { Text(stringResource(Res.string.lokal_title_label)) }, modifier = Modifier.fillMaxWidth(),
        )
        de.bgghome.webtrees.deskui.Knopf(stringResource(if (oeffnen) Res.string.lokal_trees_open else Res.string.lokal_create), { anlegen(null) },
            Modifier.fillMaxWidth(), aktiv = schritt == null && (oeffnen || titel.isNotBlank()), symbol = Symbole.bild("baum"))
        de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.lokal_gedcom), { gedcomWaehlen(dialogTitel)?.let(::anlegen) },
            Modifier.fillMaxWidth(), aktiv = schritt == null, symbol = Symbole.bild("liste"))
        Text(
            stringResource(Res.string.lokal_gedcom_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        schritt?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(2.dp).widthIn(max = 18.dp), strokeWidth = 2.dp)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
        fehler?.let {
            // Verstaendlich oben, der rohe Text klein darunter (fuer die Fehlermeldung an uns)
            Text(stringResource(Res.string.lokal_error, LokalBetrieb.protokoll), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Text(it.take(1500), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** GEDCOM-Datei aus dem bisherigen Programm waehlen (.ged, unter Windows auch .GED). */
private fun gedcomWaehlen(titel: String): java.io.File? {
    val d = java.awt.FileDialog(null as java.awt.Frame?, titel, java.awt.FileDialog.LOAD).apply {
        setFilenameFilter { _, name -> name.endsWith(".ged", ignoreCase = true) }
        file = "*.ged"
        isVisible = true
    }
    return d.file?.let { java.io.File(d.directory, it) }?.takeIf { it.isFile }
}
