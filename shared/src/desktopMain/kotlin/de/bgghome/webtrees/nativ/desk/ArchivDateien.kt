package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.meldung
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.debounce
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import coil3.compose.AsyncImage
import de.bgghome.webtrees.nativ.api.ArchiveCollection
import de.bgghome.webtrees.nativ.api.ArchiveEntry
import de.bgghome.webtrees.nativ.api.ArchiveOverview
import de.bgghome.webtrees.nativ.api.ArchiveUploadRequest
import de.bgghome.webtrees.nativ.api.CollectionPage
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.ExifEditDialog
import de.bgghome.webtrees.nativ.ui.LinkBadge
import de.bgghome.webtrees.nativ.ui.PdfTarget
import de.bgghome.webtrees.nativ.ui.PdfViewer
import de.bgghome.webtrees.nativ.ui.PhotoViewer
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.ViewerSource
import de.bgghome.webtrees.nativ.ui.ViewerState
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.canEditExif
import de.bgghome.webtrees.nativ.ui.personSuggestions
import de.bgghome.webtrees.nativ.ui.probeArchive
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.viewerItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
internal actual fun dateiwahlMehrere(einzeln: Boolean, onDateien: (List<File>) -> Unit): () -> Unit = { dateienWaehlen()?.let { onDateien(if (einzeln) it.take(1) else it) } }

@Composable
internal actual fun ordnerwahl(onOrdner: (Zielordner) -> Unit): () -> Unit = { ordnerWaehlen()?.let { onOrdner(PlattenOrdner(it)) } }

/** Mehrere Dateien waehlen (Systemdialog); null = abgebrochen. */
private fun dateienWaehlen(): List<File>? {
    val dialog = FileDialog(null as Frame?, de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_archive_add), FileDialog.LOAD).apply { isMultipleMode = true; isVisible = true }
    return dialog.files?.toList()?.filter { it.isFile }?.takeIf { it.isNotEmpty() }
}

/** Zielordner waehlen (Systemdialog); null = abgebrochen. */
private fun ordnerWaehlen(): File? {
    val wahl = javax.swing.JFileChooser().apply {
        fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        dialogTitle = de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_archive_download)
    }
    return if (wahl.showSaveDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) wahl.selectedFile else null
}

/**
 * Datei › Stammbaum und Archiv sichern (nur Stammbaum auf diesem PC): Ziel waehlen, dann Datenbank und Medienordner als
 * ZIP ([LokalBetrieb.sichern]) - mit den freien Bestaenden und den Sammlungen des Moduls, die eine GEDZIP-Datei nicht kennt.
 */
@Composable
internal fun SicherungDialog(onClose: () -> Unit) {
    var ziel by remember { mutableStateOf<File?>(null) }
    var stand by remember { mutableStateOf("") }
    var ergebnis by remember { mutableStateOf<Result<File>?>(null) }
    LaunchedEffect(Unit) {
        val dialog = FileDialog(null as Frame?, de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_archive_backup), FileDialog.SAVE).apply {
            file = "wtwin-sicherung-" + java.time.LocalDate.now() + ".zip"
            isVisible = true
        }
        val name = dialog.file ?: run { onClose(); return@LaunchedEffect }
        val f = File(dialog.directory, if (name.endsWith(".zip", ignoreCase = true)) name else "$name.zip")
        ziel = f
        ergebnis = withContext(Dispatchers.IO) { runCatching { de.bgghome.webtrees.nativ.lokal.LokalBetrieb.sichern(f) { stand = it }; f } }
    }
    if (ziel == null) return
    WtAlertDialog(
        onDismissRequest = { if (ergebnis != null) onClose() },
        title = { Text(stringResource(Res.string.desk_archive_backup).removeSuffix(" …")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val e = ergebnis
                when {
                    e == null -> {
                        Text(stringResource(Res.string.desk_archive_backup_running))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(stand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    e.isSuccess -> Text(stringResource(Res.string.desk_archive_backup_done, e.getOrThrow().absolutePath))
                    else -> Text(meldung(e.exceptionOrNull()), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { if (ergebnis != null) DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close), haupt = true) },
    )
}

/**
 * Datei > Bilder suchen (nur Stammbaum auf diesem PC, Issue 87): nach einem GEDCOM aus einem anderen Programm fehlen die
 * Bilddateien. Der Benutzer zeigt den Ordner, in dem sie liegen; was dem Baum fehlt, wird in den Medienordner kopiert.
 */
@Composable
internal fun BilderSuchenDialog(tree: String, onClose: (geaendert: Boolean) -> Unit) {
    var ordner by remember { mutableStateOf<File?>(null) }
    var ergebnis by remember { mutableStateOf<Result<Pair<Int, Int>>?>(null) }
    LaunchedEffect(Unit) {
        val wahl = javax.swing.JFileChooser().apply {
            fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
            dialogTitle = de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_file_find_media_title)
        }
        val o = if (wahl.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) wahl.selectedFile else null
        if (o == null) { onClose(false); return@LaunchedEffect }
        ordner = o
        ergebnis = withContext(Dispatchers.IO) { runCatching { de.bgghome.webtrees.nativ.lokal.LokalBetrieb.bilderSuchen(tree, o) } }
    }
    if (ordner == null) return
    val fertig = { onClose((ergebnis?.getOrNull()?.first ?: 0) > 0) }
    WtAlertDialog(
        onDismissRequest = { if (ergebnis != null) fertig() },
        title = { Text(stringResource(Res.string.desk_file_find_media).removeSuffix(" …")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val e = ergebnis
                when {
                    e == null -> {
                        Text(stringResource(Res.string.desk_file_find_media_running))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(ordner?.absolutePath.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    e.isSuccess -> {
                        val (da, fehlt) = e.getOrThrow()
                        Text(stringResource(Res.string.desk_file_find_media_done, da))
                        if (fehlt > 0) Text(stringResource(Res.string.desk_file_find_media_missing, fehlt))
                    }
                    else -> Text(meldung(e.exceptionOrNull()), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { if (ergebnis != null) DialogKnopf(onClick = fertig, text = stringResource(Res.string.action_close), haupt = true) },
    )
}

/**
 * Datei > Als GEDCOM speichern (nur Stammbaum auf diesem PC): webtrees' Export ueber die angemeldete Verwalter-Sitzung,
 * ohne Browser. Endet der Dateiname auf .gdz, entsteht ein GEDZIP mit den Bildern.
 */
@Composable
internal fun GedcomSpeichernDialog(viewModel: de.bgghome.webtrees.nativ.ui.AppViewModel, tree: String, onClose: () -> Unit) {
    var ziel by remember { mutableStateOf<File?>(null) }
    var ergebnis by remember { mutableStateOf<Result<File>?>(null) }
    LaunchedEffect(Unit) {
        val dialog = FileDialog(null as Frame?, de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_file_gedcom), FileDialog.SAVE).apply {
            file = "$tree.ged"
            isVisible = true
        }
        val name = dialog.file ?: run { onClose(); return@LaunchedEffect }
        val gedzip = name.endsWith(".gdz", ignoreCase = true)
        val f = File(dialog.directory, if (gedzip || name.endsWith(".ged", ignoreCase = true)) name else "$name.ged")
        ziel = f
        ergebnis = withContext(Dispatchers.IO) {
            runCatching {
                if (de.bgghome.webtrees.nativ.lokal.LokalBetrieb.istLokal(viewModel.client.baseUrl)) de.bgghome.webtrees.nativ.lokal.LokalBetrieb.gedcomExport(tree, gedzip, f)
                else f.writeBytes(viewModel.client.exportGedcom(tree, gedzip))
                f
            }
        }
    }
    if (ziel == null) return
    WtAlertDialog(
        onDismissRequest = { if (ergebnis != null) onClose() },
        title = { Text(stringResource(Res.string.desk_file_gedcom).removeSuffix(" …")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val e = ergebnis
                when {
                    e == null -> { Text(stringResource(Res.string.desk_file_gedcom_running)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    e.isSuccess -> Text(stringResource(Res.string.desk_file_gedcom_done, e.getOrThrow().absolutePath))
                    else -> Text(meldung(e.exceptionOrNull()!!), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { if (ergebnis != null) DialogKnopf(onClick = onClose, text = stringResource(Res.string.action_close), haupt = true) },
    )
}
