package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.res.action_back
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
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
 * Inhalt. Am Tablet zeigt sie langes Druecken.
 */
@Composable
expect fun Tipp(text: String?, inhalt: @Composable () -> Unit)

/** Senkrechte Bildlaufleiste am rechten Rand einer Liste. */
@Composable
expect fun BoxScope.ListenLeiste(state: LazyListState)

/** Rollbalken am rechten Rand eines Rasters; am Tablet keiner (das System zeigt dort seinen eigenen nicht). */
@Composable
expect fun BoxScope.RasterLeiste(state: androidx.compose.foundation.lazy.grid.LazyGridState)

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
 * Ein Arbeitsfenster der PC-Ansichten (Quellen, Orte, Suche ...): mit der Maus ein eigenes Fenster, dessen Groesse sich
 * unter [name] merkt; mit dem Finger ([LocalFinger]) eine Seite ueber dem Hauptfenster ([ArbeitsSeite]).
 */
@Composable
fun Arbeitsfenster(
    onCloseRequest: () -> Unit, title: String, name: String, breite: Int, hoehe: Int,
    onPreviewKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { false }, content: @Composable () -> Unit,
) {
    if (LocalFinger.current) ArbeitsSeite(onCloseRequest, title, content)
    else GeraeteFenster(onCloseRequest, title, name, breite, hoehe, onPreviewKeyEvent, content)
}

/** Ein eigenes Fenster des Systems; wo es keine gibt (Tablet), die Seite. */
@Composable
expect fun GeraeteFenster(
    onCloseRequest: () -> Unit, title: String, name: String, breite: Int, hoehe: Int,
    onPreviewKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean, content: @Composable () -> Unit,
)

/**
 * Eine Seite ueber dem Hauptfenster, wie das System sie kennt: oben links der Pfeil zurueck, daneben der Titel, darunter
 * der Inhalt; auch die Zurueck-Geste schliesst.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ArbeitsSeite(onCloseRequest: () -> Unit, title: String, content: @Composable () -> Unit) {
    // Nur die Seite, die obenauf liegt, schliesst sich mit der Zurueck-Geste
    androidx.compose.ui.backhandler.BackHandler(enabled = LocalSeiteOben.current, onBack = onCloseRequest)
    DeskTheme {
        val ui = de.bgghome.webtrees.deskui.Ui.aktuell
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxSize().background(ui.farben.fenster).pointerInput(Unit) {},
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.material3.IconButton(onClick = onCloseRequest, modifier = Modifier.size(de.bgghome.webtrees.deskui.FINGERZIEL)) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                        org.jetbrains.compose.resources.stringResource(de.bgghome.webtrees.nativ.res.Res.string.action_back), tint = ui.farben.text)
                }
                de.bgghome.webtrees.deskui.UiText(title, Modifier.weight(1f).padding(start = 8.dp), stil = ui.schrift.titel, zeilen = 1)
            }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(ui.farben.flaecheRahmen))
            androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

/** Ob der Inhalt, in dem dies steht, obenauf liegt (keine andere Seite, keine Vorlage darueber) - nur dann gehoert ihm die Zurueck-Geste. */
internal val LocalSeiteOben = androidx.compose.runtime.compositionLocalOf { true }

/**
 * Die Zurueck-Geste am Tablet fuer etwas, das ueber dem Inhalt einer Seite liegt oder ihre zweite Stufe ist (Betrachter,
 * gewaehlter Eintrag im schmalen Aufbau, Mehrfachauswahl): solange [aktiv], fuehrt Zurueck nach [onZurueck] statt die Seite
 * zu schliessen. Mit der Maus ohne Wirkung - dort bleibt es bei Esc.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun ZurueckAmFinger(aktiv: Boolean, onZurueck: () -> Unit) {
    androidx.compose.ui.backhandler.BackHandler(enabled = aktiv && LocalFinger.current && LocalSeiteOben.current, onBack = onZurueck)
}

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
