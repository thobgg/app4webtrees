@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.fillMaxHeight
import de.bgghome.webtrees.nativ.ui.AppViewModel
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.DefaultContextMenuRepresentation
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.Bausatz
import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.data.DesktopAblage
import java.io.File

/* Die PC-Fassung der Bausteine: Rechtsklick, Mausrad, Mauszeiger, Ziehen aus dem Dateimanager. */

actual typealias Menuepunkt = ContextMenuItem

@Composable
actual fun Kontextmenue(items: () -> List<Menuepunkt>, enabled: Boolean, content: @Composable () -> Unit) =
    ContextMenuArea(items, enabled = enabled, content = content)

/**
 * Mauszeiger ↔ fuer Trennstriche. Java kennt keinen Doppelpfeil (E_RESIZE ist unter Linux ein Pfeil nach rechts), also
 * selbst gezeichnet: schwarz mit weissem Rand, sichtbar auf hellem und dunklem Grund.
 */
private val doppelpfeil: PointerIcon by lazy { pfeilZeiger(senkrecht = false) }

private val doppelpfeilSenkrecht: PointerIcon by lazy { pfeilZeiger(senkrecht = true) }

private fun pfeilZeiger(senkrecht: Boolean): PointerIcon =
    runCatching {
        val tk = java.awt.Toolkit.getDefaultToolkit()
        val groesse = tk.getBestCursorSize(32, 32).let { if (it.width < 16) java.awt.Dimension(32, 32) else it }
        val w = groesse.width; val h = groesse.height
        val bild = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val g = bild.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
        // Senkrecht: derselbe Pfeil um 90 Grad gedreht
        if (senkrecht) g.rotate(Math.PI / 2, w / 2.0, h / 2.0)
        val cy = h / 2.0; val l = w * 0.12; val r = w * 0.88; val spitze = w * 0.24; val halb = h * 0.2; val schaft = h * 0.06
        val pfeil = java.awt.geom.Path2D.Double().apply {
            moveTo(l, cy); lineTo(l + spitze, cy - halb); lineTo(l + spitze, cy - schaft); lineTo(r - spitze, cy - schaft)
            lineTo(r - spitze, cy - halb); lineTo(r, cy); lineTo(r - spitze, cy + halb); lineTo(r - spitze, cy + schaft)
            lineTo(l + spitze, cy + schaft); lineTo(l + spitze, cy + halb); closePath()
        }
        g.color = java.awt.Color.WHITE; g.stroke = java.awt.BasicStroke(w / 10f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND); g.draw(pfeil)
        g.color = java.awt.Color.BLACK; g.fill(pfeil)
        g.dispose()
        PointerIcon(tk.createCustomCursor(bild, java.awt.Point(w / 2, h / 2), if (senkrecht) "doppelpfeil-senkrecht" else "doppelpfeil"))
    }.getOrElse { PointerIcon(java.awt.Cursor(if (senkrecht) java.awt.Cursor.N_RESIZE_CURSOR else java.awt.Cursor.E_RESIZE_CURSOR)) }

internal actual fun ziehZeiger(senkrecht: Boolean): PointerIcon = if (senkrecht) doppelpfeilSenkrecht else doppelpfeil

internal actual fun Modifier.beiStrgRad(onRad: (Float) -> Unit): Modifier = onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { e ->
    val c = e.changes.firstOrNull() ?: return@onPointerEvent
    if (!e.keyboardModifiers.isCtrlPressed || c.scrollDelta.y == 0f) return@onPointerEvent
    onRad(c.scrollDelta.y)
    c.consume()
}

internal actual fun abgelegteDateien(event: DragAndDropEvent): List<File> {
    val liste = event.dragData() as? DragData.FilesList ?: return emptyList()
    return liste.readFiles().mapNotNull { runCatching { File(java.net.URI(it)) }.getOrNull() }.filter { it.isFile }
}

internal actual val deskPrefs: Ablage = DesktopAblage("desk")

/** Unter Linux (wtTux, deb) GNOME klassisch, sonst (wtWin exe, wtMac) Windows 11. */
internal actual val bausatzDesSystems: Bausatz
    get() = if (System.getProperty("os.name").orEmpty().startsWith("Linux")) Bausatz.GnomeKlassisch else Bausatz.Windows11

@Composable
internal actual fun PlattformThema(content: @Composable () -> Unit) = CompositionLocalProvider(
    // Rechtsklick-Menues in den Farben des Bausatzes
    LocalContextMenuRepresentation provides DefaultContextMenuRepresentation(
        backgroundColor = MaterialTheme.colorScheme.surface, textColor = MaterialTheme.colorScheme.onSurface,
        itemHoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    LocalScrollbarStyle provides ScrollbarStyle(
        minimalHeight = 24.dp, thickness = 10.dp, shape = RoundedCornerShape(2.dp), hoverDurationMillis = 200,
        unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
        hoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
    ),
    content = content,
)

actual fun inZwischenablage(text: String) {
    runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null) }
}

actual fun dateiOeffnen(titel: String, muster: String?): File? {
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, titel, java.awt.FileDialog.LOAD).apply { if (muster != null) file = muster; isVisible = true }
    val name = dialog.file ?: return null
    return File(dialog.directory, name)
}

actual fun dateiSpeichern(titel: String, vorschlag: String, endung: String): File? {
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, titel, java.awt.FileDialog.SAVE).apply { file = vorschlag; isVisible = true }
    val name = dialog.file ?: return null
    return File(dialog.directory, if (name.endsWith(endung, true)) name else name + endung)
}

internal actual fun einstellungsOrdner(programm: String): File {
    val basis = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let(::File)
        ?: System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(System.getProperty("user.home"), ".config")
    return File(basis, programm)
}

internal actual fun dateiAnzeigen(datei: File) { runCatching { java.awt.Desktop.getDesktop().open(datei) } }

internal actual val deskCacheOrdner: File get() = de.bgghome.webtrees.nativ.Desktop.plattform.cacheOrdner

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
actual fun TippMitInhalt(tipp: @Composable () -> Unit, verzug: Int, inhalt: @Composable () -> Unit) =
    androidx.compose.foundation.TooltipArea(tooltip = tipp, delayMillis = verzug) { inhalt() }

@Composable
actual fun GeraeteFenster(
    onCloseRequest: () -> Unit, title: String, name: String, breite: Int, hoehe: Int,
    onPreviewKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean, content: @Composable () -> Unit,
) = Window(onCloseRequest = onCloseRequest, title = title, state = arbeitsfenster(name, breite, hoehe), onPreviewKeyEvent = onPreviewKeyEvent) { content() }

actual fun hilfeOeffnen(thema: String) = Hilfe.oeffnen(thema)

internal actual object Geraet {
    actual val dateiwahl: Boolean = true
    actual val druck: Boolean = true
    actual val arbeitsfenster: Boolean = true
    // Das Verwandtschaftsbild braucht das Anordnungsprogramm
    actual fun kann(aufbau: DeskLayout): Boolean = aufbau != DeskLayout.Kinship || VbildGraphviz.programm != null
    actual fun personenblattDrucken(viewModel: AppViewModel, appName: String) = DeskDruck(viewModel.uiState.value, viewModel, appName).personenblatt()
}

internal actual object ZeilenDruck {
    actual fun drucken(zeilen: List<Zeile>, appName: String, baum: String, titel: String) = drucken(listenPdf(zeilen, appName, baum), titel)
    actual fun alsPdf(zeilen: List<Zeile>, appName: String, baum: String, titel: String) = alsPdf(listenPdf(zeilen, appName, baum), titel)
}

@Composable
actual fun androidx.compose.foundation.layout.BoxScope.RasterLeiste(state: androidx.compose.foundation.lazy.grid.LazyGridState) {
    androidx.compose.foundation.VerticalScrollbar(androidx.compose.foundation.rememberScrollbarAdapter(state), androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.CenterEnd).fillMaxHeight())
}
