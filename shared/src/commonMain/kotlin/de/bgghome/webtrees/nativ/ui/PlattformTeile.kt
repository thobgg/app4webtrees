package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import de.bgghome.webtrees.nativ.api.FactJson

/*
 * Was jede Plattform selbst zeichnet oder selbst holt (Aufteilung 23.09.2026). Android behaelt, was es schon
 * hatte (osmdroid, PdfRenderer, WebView, Photo Picker und Kamera); der Desktop setzt eigene Stuecke ein.
 */

/**
 * Name des Programms auf dieser Plattform: wtAnd (Android), wtWin (Windows), wtTux (Linux).
 * Das Gesamtprojekt heisst app4webtrees; die Namen folgen dem Muster, das der webtrees-Autor akzeptiert
 * (kein "webtrees" vorn, das nach offiziellem Produkt klingt).
 */
val LocalAppName = staticCompositionLocalOf { "wtAnd" }

/**
 * Text aus der Zwischenablage, falls die Plattform ihn still lesen darf - sonst null. Nur der Desktop liest:
 * Android meldet jedes Lesen mit einem Hinweis und bekommt die Adresse ohnehin per Tipp/QR-Code.
 */
expect fun zwischenablageText(): String?

/** Liest [zwischenablageText] auf dieser Plattform ueberhaupt etwas? */
expect val zwischenablageLesbar: Boolean

/** Zwischenablage leeren - nach dem Uebernehmen eines Verbinden-Links, damit der Einmal-Code dort nicht liegen bleibt. */
expect fun zwischenablageLeeren()

/** Eine Adresse im Browser des Geraets oeffnen. */
internal expect fun openBrowser(url: String)

/** Desktop-Aufbau aktiv: Handy-Bedienelemente (Titelleiste mit Drei-Punkte-Menue) bleiben weg. */
val LocalDeskMode = staticCompositionLocalOf { false }

/** Wenig Hoehe (Handy im Querformat): Leisten flach halten. */
val LocalFlach = staticCompositionLocalOf { false }

/**
 * Bedienelemente der Desktop-Oberflaeche (Bausatz Windows 11 / GNOME klassisch) fuer gemeinsamen Code: der Desktop
 * setzt sie in [LocalDeskTeile], am Handy ist dort null und es bleibt bei Material.
 */
interface DeskTeile {
    @androidx.compose.runtime.Composable
    fun Reiter(titel: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: androidx.compose.ui.Modifier, symbole: List<String> = emptyList())
    /** [symbol]: Name eines farbigen Symbols (speichern, abbrechen, loeschen ...) oder null. */
    @androidx.compose.runtime.Composable
    fun Knopf(text: String, onClick: () -> Unit, aktiv: Boolean, symbol: String? = null)
    @androidx.compose.runtime.Composable
    fun HauptKnopf(text: String, onClick: () -> Unit, aktiv: Boolean, symbol: String? = null)
    /** Knopf mit freiem Inhalt; [art]: 0 gewoehnlich, 1 bestaetigend, 2 flach. */
    @androidx.compose.runtime.Composable
    fun KnopfInhalt(art: Int, onClick: () -> Unit, modifier: androidx.compose.ui.Modifier, aktiv: Boolean,
        innen: androidx.compose.foundation.layout.PaddingValues?, inhalt: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.RowScope.() -> Unit)
    /** Eingabefeld mit den Angaben des Material-Feldes (Beschriftung klein darueber, Hinweis darunter). */
    @androidx.compose.runtime.Composable
    fun Textfeld(
        value: String, onValueChange: (String) -> Unit, modifier: androidx.compose.ui.Modifier, enabled: Boolean, readOnly: Boolean,
        label: (@androidx.compose.runtime.Composable () -> Unit)?, placeholder: (@androidx.compose.runtime.Composable () -> Unit)?,
        leadingIcon: (@androidx.compose.runtime.Composable () -> Unit)?, trailingIcon: (@androidx.compose.runtime.Composable () -> Unit)?,
        supportingText: (@androidx.compose.runtime.Composable () -> Unit)?, isError: Boolean,
        visualTransformation: androidx.compose.ui.text.input.VisualTransformation,
        keyboardOptions: androidx.compose.foundation.text.KeyboardOptions, keyboardActions: androidx.compose.foundation.text.KeyboardActions,
        singleLine: Boolean, maxLines: Int, minLines: Int,
    )
    /** Eingabefeld ohne eigene Beschriftung; [zeilen] > 1 = mehrzeilig. */
    @androidx.compose.runtime.Composable
    fun Feld(wert: String, onWert: (String) -> Unit, modifier: androidx.compose.ui.Modifier, zeilen: Int)
    /** Auswahlfeld mit Pfeil; die Liste oeffnet der Aufrufer. */
    @androidx.compose.runtime.Composable
    fun Auswahl(text: String, onClick: () -> Unit, modifier: androidx.compose.ui.Modifier)
    /** Auswahlfeld, in das man auch tippen kann; die Liste oeffnet der Aufrufer ueber [onPfeil]. */
    @androidx.compose.runtime.Composable
    fun AuswahlFeld(wert: String, onWert: (String) -> Unit, onPfeil: () -> Unit, modifier: androidx.compose.ui.Modifier, platzhalter: String)
    /** Farbiges Symbol in [groesse] dp, wenn es eines mit diesem Namen gibt. */
    @androidx.compose.runtime.Composable
    fun Symbol(name: String, groesse: Int)
    @androidx.compose.runtime.Composable
    fun SchlichtKnopf(text: String, onClick: () -> Unit, aktiv: Boolean)
    /** Ein langer Text in einem eigenen, frei vergroesserbaren Fenster; [onUebernehmen] gibt ihn an das Feld zurueck. */
    @androidx.compose.runtime.Composable
    fun TextFenster(titel: String, text: String, onSchliessen: () -> Unit, onUebernehmen: (String) -> Unit)
}

val LocalDeskTeile = staticCompositionLocalOf<DeskTeile?> { null }

/** Am PC: Beschriftung eines Feldes links daneben (Dialoge) oder klein darueber (enge Formulare). */
val LocalFeldBeschriftungOben = staticCompositionLocalOf { false }

/** Breite der Beschriftungsspalte in den Dialogen am PC. */
val DESK_FELD_BESCHRIFTUNG = 132

/**
 * Ein Foto, das hochgeladen werden soll - unabhaengig davon, woher es kommt (Android: content://-Adresse aus
 * Galerie oder Kamera, Desktop: Datei). [preview] ist das Modell fuer die Vorschau (Coil kennt beide Arten).
 */
class PhotoFile(
    val name: String,
    val mime: String,
    val preview: Any,
    /** Verkleinert, gedreht und als JPEG, hoechstens [maxBytes] gross - oder null, wenn es sich nicht als Bild lesen laesst. */
    val prepareJpeg: suspend (maxBytes: Long) -> ByteArray?,
    /** Die Datei unveraendert. */
    val readBytes: suspend () -> ByteArray,
)

/** Die Wege zu einem Foto: aus der Galerie (oder vom Datentraeger) waehlen, mit der Kamera aufnehmen. */
class PhotoSources(val pick: () -> Unit, val take: () -> Unit, val canTake: Boolean = true)

@Composable
expect fun rememberPhotoSources(onPhoto: (PhotoFile) -> Unit): PhotoSources

/** Liefert eine Funktion, die - wo noetig - die Erlaubnis fuer Benachrichtigungen erfragt und dann [onGranted] ruft. */
@Composable
expect fun rememberNotificationPermission(onGranted: () -> Unit): () -> Unit

/** Text ueber das Teilen-Menue des Systems weitergeben (Android); null, wo es das nicht gibt (Desktop). */
@Composable
expect fun rememberTeilen(): ((String) -> Unit)?

/**
 * Eine Datei (PDF, Bild) an die App des Geraets uebergeben, die sie oeffnet - am Tablet im geteilten Bildschirm daneben,
 * damit die Vorlage beim Abschreiben sichtbar bleibt. Nur auf ausdruecklichen Tipp. Null, wo es das nicht gibt (Handy, PC).
 * Aufruf: Adresse der Datei auf dem Server, Anzeigename, Medientyp (gilt, wenn der Server keinen nennt), und was nach
 * der Uebergabe geschehen soll (die eigene Ansicht schliessen).
 */
@Composable
expect fun rememberDanebenOeffnen(): ((String, String, String, () -> Unit) -> Unit)?

/**
 * QR-Code der Seite "App" mit der Kamera lesen (Android): liefert eine Funktion, die den Scanner oeffnet; [onText] bekommt
 * den gelesenen Verbinden-Link. null, wo es keine Kamera gibt (Desktop, Geraete ohne Kamera).
 */
@Composable
expect fun rememberQrScan(onText: (String) -> Unit): (() -> Unit)?

/** Lebensstationen auf der Karte. */
@Composable
expect fun LifeMap(facts: List<FactJson>)

/** PDF-Betrachter fuer Urkunden und Briefe aus dem Archiv. */
@Composable
expect fun PdfViewer(target: PdfTarget, onClose: () -> Unit, onOpenWeb: (String) -> Unit)

/** Vorschau der ersten Seite eines PDFs fuer Listen; null, solange (oder wenn) sie nicht da ist. */
@Composable
expect fun PdfThumbnail(url: String, modifier: Modifier = Modifier, content: @Composable BoxScope.(ImageBitmap?) -> Unit)

/** Rueckfall fuer alles, was (noch) nicht nativ ist: die webtrees-Seite selbst, in derselben Sitzung. */
@Composable
expect fun WebFallbackScreen(url: String, onClose: () -> Unit)

/**
 * Dialogeigenschaften fuer Formulare mit Tastatur: am Handy soll das Dialogfenster Platz fuer die Tastatur lassen,
 * statt nur hochgeschoben zu werden - sonst liegen untere Felder und Knoepfe hinter der Tastatur (Issue 34).
 * Android setzt dafuer decorFitsSystemWindows=false; der Inhalt bekommt dann imePadding. Desktop: Vorgabe.
 */
expect fun tastaturDialog(): androidx.compose.ui.window.DialogProperties
