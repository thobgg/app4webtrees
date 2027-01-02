package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Kleine Bausteine fuer Einstellungen und Dialoge: beschriftete Zeile, Auswahl aus einer Liste, Suchfeld fuer eine Person.
 */

@Composable
internal fun Einstellung(label: String, tipp: String? = null, inhalt: @Composable () -> Unit) {
    Tipp(tipp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.width(150.dp), style = MaterialTheme.typography.bodyMedium)
            Box(Modifier.weight(1f)) { inhalt() }
        }
    }
}

@Composable
internal fun Auswahl(wert: String, werte: List<String>, onWahl: (String) -> Unit) {
    var offen by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { offen = true }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
            // Mit dem Finger (Material): der gewaehlte Wert in der Textfarbe - Grau liest sich dort wie gesperrt
            val farbe = if (LocalFinger.current) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Unspecified
            Text(wert, Modifier.weight(1f), maxLines = 1, color = farbe)
            Text("▾", color = farbe)
        }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
            werte.forEach { w -> DropdownMenuItem(text = { Text(w, fontWeight = if (w == wert) FontWeight.SemiBold else FontWeight.Normal) }, onClick = { offen = false; onWahl(w) }) }
        }
    }
}

/**
 * Suchfeld fuer eine Person (Verwandtschaftsweg): tippen, nach kurzer Pause sucht der Server nach dem Namen, ein
 * Treffer aus der Liste wird die gewaehlte Person.
 */
@Composable
internal fun PersonSuche(gewaehlt: de.bgghome.webtrees.nativ.api.Person?, onWahl: (de.bgghome.webtrees.nativ.api.Person) -> Unit,
                         suche: suspend (String) -> List<de.bgghome.webtrees.nativ.api.Person>) {
    var text by remember(gewaehlt?.xref) { mutableStateOf(gewaehlt?.name.orEmpty()) }
    var treffer by remember { mutableStateOf(emptyList<de.bgghome.webtrees.nativ.api.Person>()) }
    androidx.compose.runtime.LaunchedEffect(text) {
        if (text.length < 2 || text == gewaehlt?.name) { treffer = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(350)
        treffer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { suche(text) }.take(12)
    }
    Box {
        OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text(stringResource(Res.string.desk_chart_way_search)) },
            modifier = Modifier.fillMaxWidth())
        // Nicht fokussierbar: sonst nimmt die Liste dem Feld die Eingabe weg, sobald sie aufklappt
        DropdownMenu(expanded = treffer.isNotEmpty(), onDismissRequest = { treffer = emptyList() },
            properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
            treffer.forEach { p ->
                de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { Text(p.name + p.lifespan.takeIf(String::isNotBlank)?.let { " ($it)" }.orEmpty()) },
                    onClick = { treffer = emptyList(); text = p.name; onWahl(p) })
            }
        }
    }
}
