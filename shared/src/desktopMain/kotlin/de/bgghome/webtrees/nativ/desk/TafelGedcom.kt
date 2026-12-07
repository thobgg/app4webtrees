package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.ExtractRequest
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.meldung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/**
 * Welche Datenschutz-Stufen der Benutzer fuer "Personen als GEDCOM" waehlen darf - wie im Sammelbehaelter von webtrees:
 * Mitglieder fuer Besucher oder Mitglieder, Verwalter des Baums auch fuer Verwalter, Administratoren auch ohne Einschraenkung.
 */
internal fun auszugStufen(admin: Boolean, rolle: String): List<String> = when {
    admin -> listOf("visitor", "member", "manager", "none")
    rolle == "manager" -> listOf("visitor", "member", "manager")
    else -> listOf("visitor", "member")
}

private val stufenText: Map<String, StringResource> = mapOf(
    "visitor" to Res.string.desk_chart_gedcom_visitor, "member" to Res.string.desk_chart_gedcom_member,
    "manager" to Res.string.desk_chart_gedcom_manager, "none" to Res.string.desk_chart_gedcom_none,
)

/**
 * "Personen dieser Tafel als GEDCOM speichern" (Route Extract, ab API-Stufe 50): die Personen auf dem Blatt samt den
 * Familien, die sie verbinden, und ihren Quellen, Notizen, Bildern und Orten - etwa, um einem Verwandten seinen Zweig zu
 * geben. Datenschutz-Wahl wie im Sammelbehaelter, wahlweise als GEDZIP mit den Bildern.
 */
@Composable
internal fun TafelGedcomDialog(client: WtClient, baum: String, xrefs: Set<String>, titel: String, stufen: List<String>, onClose: () -> Unit) {
    var stufe by remember { mutableStateOf(stufen.first()) }
    var bilder by remember { mutableStateOf(false) }
    var laeuft by remember { mutableStateOf(false) }
    var ergebnis by remember { mutableStateOf<String?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun speichern() {
        val endung = if (bilder) ".gdz" else ".ged"
        val dialog = FileDialog(null as Frame?, Texte.t(Res.string.desk_chart_gedcom_title), FileDialog.SAVE).apply {
            file = titel.replace(Regex("[\\\\/:*?\"<>|]"), "_") + endung
            isVisible = true
        }
        val name = dialog.file ?: return
        val ziel = File(dialog.directory, if (name.endsWith(endung, true)) name else name + endung)
        laeuft = true; fehler = null; ergebnis = null
        scope.launch {
            runCatching {
                val daten = client.extract(baum, ExtractRequest(xrefs.sorted(), stufe, bilder, ziel.nameWithoutExtension))
                withContext(Dispatchers.IO) { ziel.writeBytes(daten) }
            }.onSuccess { ergebnis = ziel.absolutePath }.onFailure { fehler = meldung(it) }
            laeuft = false
        }
    }

    WtAlertDialog(
        onDismissRequest = { if (!laeuft) onClose() },
        title = { Text(stringResource(Res.string.desk_chart_gedcom_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(Res.string.desk_chart_gedcom_hint, xrefs.size), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(Res.string.desk_chart_gedcom_privacy), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                stufen.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable(enabled = !laeuft) { stufe = s }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = stufe == s, onClick = { stufe = s }, enabled = !laeuft)
                        Text(stringResource(stufenText.getValue(s)), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = bilder, onCheckedChange = { bilder = it }, enabled = !laeuft)
                    Text(stringResource(Res.string.desk_chart_gedcom_media), style = MaterialTheme.typography.bodyMedium)
                }
                when {
                    laeuft -> Text(stringResource(Res.string.desk_chart_gedcom_busy), style = MaterialTheme.typography.bodySmall)
                    fehler != null -> Text(fehler.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    ergebnis != null -> Text(stringResource(Res.string.desk_chart_gedcom_done, ergebnis.orEmpty()), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { DialogKnopf(onClick = ::speichern, text = stringResource(Res.string.desk_chart_gedcom_save), enabled = !laeuft, haupt = true) },
        dismissButton = { DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close), enabled = !laeuft) },
    )
}
