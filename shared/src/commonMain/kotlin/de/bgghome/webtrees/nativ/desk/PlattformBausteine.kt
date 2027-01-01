package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import de.bgghome.webtrees.deskui.Bausatz
import de.bgghome.webtrees.nativ.data.Ablage
import java.io.File

/*
 * Was die PC-Ansichten vom Geraet brauchen. Am PC sind es Maus, Rechtsklick, Bildlaufleisten und die Zwischenablage
 * des Systems; am Tablet steht dafuer, was der Finger kennt (langes Druecken statt Rechtsklick), oder nichts, wo es
 * keine Entsprechung gibt (Tipp beim Ueberfahren, Mauszeiger).
 */

/** Ein Eintrag im Menue einer Sache: am PC im Rechtsklick-Menue, am Tablet im Menue nach langem Druecken. */
expect open class Menuepunkt(label: String, onClick: () -> Unit) {
    val label: String
    val onClick: () -> Unit
}

/** Das Menue einer Sache um [content]: am PC oeffnet es der Rechtsklick, am Tablet langes Druecken. Ohne Eintraege kein Menue. */
@Composable
expect fun Kontextmenue(items: () -> List<Menuepunkt>, enabled: Boolean = true, content: @Composable () -> Unit)

/**
 * Erklaerung beim Ueberfahren (Fachbegriffe in den Einstellungen: Kekule, Stammpaare, Ahnenschwund ...). Ohne [text] nur der
 * Inhalt. Am Tablet gibt es kein Ueberfahren - dort bleibt es beim Inhalt.
 */
@Composable
expect fun Tipp(text: String?, inhalt: @Composable () -> Unit)

/** Senkrechte Bildlaufleiste am rechten Rand einer Liste. */
@Composable
expect fun BoxScope.ListenLeiste(state: LazyListState)

/** Senkrechte Bildlaufleiste fuer einen verticalScroll-Bereich. */
@Composable
expect fun BoxScope.SenkrechteLeiste(state: ScrollState)

/** Waagerechte Bildlaufleiste fuer einen horizontalScroll-Bereich. */
@Composable
expect fun BoxScope.WaagerechteLeiste(state: ScrollState)

/** Mauszeiger ueber einem Trennstrich: Doppelpfeil links-rechts, [senkrecht] oben-unten. */
internal expect fun ziehZeiger(senkrecht: Boolean): PointerIcon

/** Strg + Mausrad (Vergroessern und Verkleinern); [onRad] bekommt die Drehung, nach unten positiv. */
internal expect fun Modifier.beiStrgRad(onRad: (Float) -> Unit): Modifier

/** Die Dateien, die aus dem Dateimanager auf eine Flaeche gezogen wurden. */
internal expect fun abgelegteDateien(event: DragAndDropEvent): List<File>

/** Einstellungen der PC-Ansichten: Fenstergroessen, Spaltenbreiten, gewaehlte Darstellung. */
internal expect val deskPrefs: Ablage

/** Der Bausatz, der zum Geraet gehoert, solange der Nutzer keinen gewaehlt hat. */
internal expect val bausatzDesSystems: Bausatz

/** Was das Thema der PC-Ansichten nur auf einem Geraet einstellt (am PC: Farben der Rechtsklick-Menues und Bildlaufleisten). */
@Composable
internal expect fun PlattformThema(content: @Composable () -> Unit)

/**
 * Ein langer Text (Biografie, Lebenslauf als Notiz) in einem eigenen Fenster. [onUebernehmen] gibt den Text an das
 * Feld zurueck, aus dem er kam - gespeichert wird dort.
 */
@Composable
internal expect fun GrossesTextfenster(titel: String, text: String, onSchliessen: () -> Unit, onUebernehmen: (String) -> Unit)

/** Farbige Symbole der PC-Oberflaeche. */
expect object Symbole {
    /** Das Symbol [name] (ohne Endung) oder null, wenn es fehlt - dann zeichnet der Aufrufer ohne Symbol. */
    fun bild(name: String): ImageBitmap?
}
