package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.AppViewModel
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

/** Text in die Zwischenablage des Systems. */
expect fun inZwischenablage(text: String)

/** Datei zum Oeffnen waehlen (Systemdialog); null = abgebrochen oder auf diesem Geraet nicht vorhanden ([Geraet.dateiwahl]). */
expect fun dateiOeffnen(titel: String, muster: String? = null): File?

/** Eine Datei zum Speichern waehlen; [vorschlag] steht als Name im Dialog, [endung] wird angefuegt, wenn sie fehlt. */
expect fun dateiSpeichern(titel: String, vorschlag: String, endung: String): File?

/** Ordner fuer Dateien, die bleiben sollen (Abhakliste der Pruefung) - nicht der Zwischenspeicher. */
internal expect fun einstellungsOrdner(programm: String): File

/** Eine eben gespeicherte Datei mit dem Programm des Systems oeffnen - wo das geht. */
internal expect fun dateiAnzeigen(datei: File)

/** Ordner fuer Zwischengespeichertes (der ganze Baum fuer Listen und Vorschlaege). */
internal expect val deskCacheOrdner: File

/**
 * Ein Arbeitsfenster der PC-Ansichten (Quellen, Orte, Suche ...): am PC ein eigenes Fenster, dessen Groesse sich unter
 * [name] merkt; am Tablet eine Seite ueber dem Hauptfenster mit Titelzeile und "Schliessen".
 */
@Composable
expect fun Arbeitsfenster(
    onCloseRequest: () -> Unit, title: String, name: String, breite: Int, hoehe: Int,
    onPreviewKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { false }, content: @Composable () -> Unit,
)

/** Die Hilfe zu einem Thema oeffnen (F1) - wo es das Hilfefenster gibt. */
expect fun hilfeOeffnen(thema: String)

/** Beim Ueberfahren mit der Maus ein eigener Inhalt (Bild und Lebensdaten); am Tablet nur der Inhalt. */
@Composable
expect fun TippMitInhalt(tipp: @Composable () -> Unit, verzug: Int = 600, inhalt: @Composable () -> Unit)

/** Was ein Geraet (noch) nicht kann; die Ansichten lassen die zugehoerigen Knoepfe dann weg. */
internal expect object Geraet {
    /** Eine Datei ueber den Dialog des Systems waehlen ([dateiOeffnen]). */
    val dateiwahl: Boolean
    /** Drucken und PDF ([ZeilenDruck]). */
    val druck: Boolean
    /** Eigene Fenster fuer den GEDCOM-Text eines Datensatzes und fuer die Tafeln (Verwandtschaftsweg). */
    val arbeitsfenster: Boolean
    /** Ob das Geraet diesen Aufbau des Hauptfensters zeigen kann. */
    fun kann(aufbau: DeskLayout): Boolean
    /** Das Personenblatt der gewaehlten Person drucken - nur, wo [druck] gilt. */
    fun personenblattDrucken(viewModel: AppViewModel, appName: String)
}

/** Ein Blatt aus Textzeilen drucken oder als PDF speichern - nur, wo [Geraet.druck] gilt. */
internal expect object ZeilenDruck {
    fun drucken(zeilen: List<Zeile>, appName: String, baum: String, titel: String)
    fun alsPdf(zeilen: List<Zeile>, appName: String, baum: String, titel: String)
}

/**
 * Ein Gruppenbild mit seinen markierten Personen in einem eigenen Fenster; mit [bearbeiten] lassen sich die Bereiche
 * aendern. Am Tablet gibt es dieses Fenster noch nicht.
 */
@Composable
expect fun GesichterFenster(
    eintrag: de.bgghome.webtrees.nativ.api.ArchiveEntry, tree: String, viewModel: de.bgghome.webtrees.nativ.ui.AppViewModel, bearbeiten: Boolean,
    onGespeichert: (de.bgghome.webtrees.nativ.api.ArchiveEntry) -> Unit, onClose: () -> Unit,
)

/** Farbige Symbole der PC-Oberflaeche. */
expect object Symbole {
    /** Das Symbol [name] (ohne Endung) oder null, wenn es fehlt - dann zeichnet der Aufrufer ohne Symbol. */
    fun bild(name: String): ImageBitmap?
}
