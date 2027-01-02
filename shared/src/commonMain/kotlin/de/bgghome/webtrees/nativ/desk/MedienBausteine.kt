package de.bgghome.webtrees.nativ.desk

import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.bgghome.webtrees.nativ.api.MediaJson
import de.bgghome.webtrees.nativ.api.SourceRef
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Medien in den PC-Ansichten: Reihe der Vorschaubilder, Quellenverweis mit seinen Medien, Titel und Art eines Mediums aendern.
 */

/** Vorschaubilder von Scans und Fotos; ein Klick oeffnet die Datei. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedienReihe(media: List<MediaJson>, openWeb: (String) -> Unit, onLoesen: ((MediaJson) -> Unit)? = null, onBearbeiten: ((MediaJson) -> Unit)? = null,
                onOeffnen: ((MediaJson) -> Unit)? = null, onHauptbild: ((MediaJson) -> Unit)? = null) {
    val imFenster = LocalMedienOeffnen.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        media.forEach { m ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Beim Darueberfahren: Titel, Dateiname, Format und Art, bei Orten auch Groesse und Bildmasse
                val hervor = if (m.highlighted) stringResource(Res.string.desk_gl_highlighted) else ""
                val tipp = (listOf(m.title, m.path?.substringAfterLast('/').orEmpty(), listOfNotNull(m.format?.uppercase(), m.type).joinToString(" · ")) + m.info + hervor)
                    .filter(String::isNotBlank).distinct().joinToString("\n")
                Tipp(tipp) {
                    Box(Modifier.size(96.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant).clickable {
                        if (onOeffnen != null) onOeffnen(m) else if (imFenster != null) imFenster(media, m) else openWeb(m.file.ifBlank { m.url })
                    },
                        contentAlignment = Alignment.Center) {
                        if (m.thumb != null) AsyncImage(model = m.thumb, contentDescription = m.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text(m.title, Modifier.padding(6.dp), style = MaterialTheme.typography.labelSmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        // GEDCOM-L "_PRIM Y": das Bild, das andere Programme als Hauptbild zeigen
                        if (m.highlighted) Text("★", Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(horizontal = 3.dp),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                // Mit dem Finger stehen die Befehle hinter drei Punkten in Zielgroesse - die kleinen Woerter trifft man nicht einzeln
                val hauptbild = onHauptbild != null && m.isImage && !m.highlighted
                if (LocalFinger.current) {
                    if (onBearbeiten != null || onLoesen != null || hauptbild) Ueberlaufmenue(listOfNotNull(
                        onBearbeiten?.let { f -> Menuezeile.Punkt(stringResource(Res.string.desk_media_edit)) { f(m) } },
                        if (hauptbild) onHauptbild?.let { f -> Menuezeile.Punkt(stringResource(Res.string.desk_media_make_primary)) { f(m) } } else null,
                        onLoesen?.let { f -> Menuezeile.Punkt(stringResource(Res.string.desk_media_unlink)) { f(m) } },
                    )) { oeffnen ->
                        androidx.compose.material3.IconButton(onClick = oeffnen, modifier = Modifier.size(de.bgghome.webtrees.deskui.FINGERZIEL)) {
                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.MoreVert, stringResource(Res.string.desk_more))
                        }
                    }
                }
                // Nur die Verknuepfung loesen - Medium und Datei bleiben, wie beim Loesen in webtrees
                else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onBearbeiten != null) Text(stringResource(Res.string.desk_media_edit), Modifier.clickable { onBearbeiten(m) }.padding(2.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (onLoesen != null) Text(stringResource(Res.string.desk_media_unlink), Modifier.clickable { onLoesen(m) }.padding(2.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (onHauptbild != null && m.isImage && !m.highlighted) Text(stringResource(Res.string.desk_media_make_primary), Modifier.clickable { onHauptbild(m) }.padding(2.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Ein Quellenverweis im Detailbereich eines Ereignisses: Quelle (Klick oeffnet sie in der Quellenverwaltung), Seite,
 * Qualitaet, Datum, Zitat, Notizen und Medien. Eine Text-Quelle ohne Datensatz steht kursiv.
 */
@Composable
fun VerweisAnzeige(q: SourceRef, onQuelle: ((String) -> Unit)?, openWeb: (String) -> Unit) {
    val farben = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val titel = q.title.ifBlank { q.xref }
        if (q.istText) Text(titel, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        else Text(titel, Modifier.then(if (onQuelle != null) Modifier.clickable { onQuelle(q.xref) } else Modifier),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (onQuelle != null) farben.primary else farben.onSurface)
        @Composable
        fun Zeile(label: StringResource, wert: String) {
            if (wert.isBlank()) return
            Row { Text(stringResource(label), Modifier.width(110.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                Text(wert, style = MaterialTheme.typography.bodySmall) }
        }
        Zeile(Res.string.desk_citation_page, q.page)
        qualitaet(q.quality)?.let { Zeile(Res.string.desk_citation_quality, stringResource(it)) }
        Zeile(Res.string.desk_citation_date, q.date?.text.orEmpty())
        Zeile(Res.string.desk_citation_text, q.text)
        q.notes.forEach { Zeile(Res.string.desk_tab_notes, it) }
        if (q.media.isNotEmpty()) MedienReihe(q.media, openWeb)
    }
}

/** Titel und Art eines Mediums; gesendet wird nur, was sich geaendert hat. */
@Composable
internal fun MediumDialog(m: de.bgghome.webtrees.nativ.api.MediaJson, onDismiss: () -> Unit, onSave: (String?, String?) -> Unit) {
    var titel by remember { mutableStateOf(m.title) }
    var art by remember { mutableStateOf(m.type.orEmpty()) }
    val arten = listOf("" to stringResource(Res.string.desk_media_type_none), "photo" to stringResource(Res.string.desk_media_type_photo),
        "document" to stringResource(Res.string.desk_media_type_document), "card" to stringResource(Res.string.desk_media_type_card),
        "map" to stringResource(Res.string.desk_media_type_map), "certificate" to stringResource(Res.string.desk_media_type_certificate),
        "other" to stringResource(Res.string.desk_media_type_other))
    de.bgghome.webtrees.nativ.ui.WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.desk_media_edit_title)) },
        text = {
            Column(Modifier.width(460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(titel, { titel = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(Res.string.desk_media_title)) })
                Einstellung(stringResource(Res.string.desk_media_type)) {
                    Auswahl(arten.firstOrNull { it.first == art }?.second ?: art, arten.map { it.second }) { w -> art = arten.first { it.second == w }.first }
                }
            }
        },
        confirmButton = {
            DialogKnopf(enabled = titel.trim() != m.title || art != m.type.orEmpty(), onClick = {
                onSave(titel.trim().takeIf { it != m.title }, art.takeIf { it != m.type.orEmpty() })
            }, text = stringResource(Res.string.action_save), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}
