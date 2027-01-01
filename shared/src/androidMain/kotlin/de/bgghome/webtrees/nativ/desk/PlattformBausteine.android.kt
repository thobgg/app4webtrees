package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.AppViewModel
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bgghome.webtrees.deskui.Bausatz
import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.res.Res
import de.bgghome.webtrees.nativ.res.action_cancel
import de.bgghome.webtrees.nativ.res.action_close
import de.bgghome.webtrees.nativ.res.note_apply
import java.io.File
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/* Die Tablet-Fassung der Bausteine: langes Druecken statt Rechtsklick; Maus, Ueberfahren und Bildlaufleisten gibt es nicht. */

actual open class Menuepunkt actual constructor(label: String, onClick: () -> Unit) {
    actual val label: String = label
    actual val onClick: () -> Unit = onClick
}

/**
 * Langes Druecken oeffnet das Menue an der Stelle des Fingers. Die Geste wird vor dem Inhalt gelesen, damit auch
 * anklickbare Flaechen ein Menue haben; nach dem Oeffnen zaehlt das Loslassen nicht mehr als Tipp.
 */
@Composable
actual fun Kontextmenue(items: () -> List<Menuepunkt>, enabled: Boolean, content: @Composable () -> Unit) {
    var offen by remember { mutableStateOf<List<Menuepunkt>?>(null) }
    var ort by remember { mutableStateOf(Offset.Zero) }
    val punkte by rememberUpdatedState(items)
    val haptik = LocalHapticFeedback.current
    Box(Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val unten = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Endet vor der Frist, wenn der Finger hochgeht oder wegzieht - dann ist es ein Tipp oder ein Rollen
            val vorher = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == unten.id } ?: break
                    if (!c.pressed || (c.position - unten.position).getDistance() > viewConfiguration.touchSlop) break
                }
            }
            if (vorher != null) return@awaitEachGesture
            val liste = punkte()
            if (liste.isEmpty()) return@awaitEachGesture
            haptik.performHapticFeedback(HapticFeedbackType.LongPress)
            ort = unten.position
            offen = liste
            // Den Rest der Geste verbrauchen
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.forEach { it.consume() }
                if (e.changes.none { it.pressed }) break
            }
        }
    }) {
        content()
        Box(Modifier.offset { IntOffset(ort.x.roundToInt(), ort.y.roundToInt()) }.size(1.dp)) {
            DropdownMenu(expanded = offen != null, onDismissRequest = { offen = null }) {
                offen.orEmpty().forEach { p -> DropdownMenuItem(text = { Text(p.label) }, onClick = { offen = null; p.onClick() }) }
            }
        }
    }
}

@Composable
actual fun Tipp(text: String?, inhalt: @Composable () -> Unit) = inhalt()

@Composable
actual fun BoxScope.ListenLeiste(state: LazyListState) {}

@Composable
actual fun BoxScope.SenkrechteLeiste(state: ScrollState) {}

@Composable
actual fun BoxScope.WaagerechteLeiste(state: ScrollState) {}

internal actual fun ziehZeiger(senkrecht: Boolean): PointerIcon = PointerIcon.Default

internal actual fun Modifier.beiStrgRad(onRad: (Float) -> Unit): Modifier = this

internal actual fun abgelegteDateien(event: DragAndDropEvent): List<File> = emptyList()

/** Von [de.bgghome.webtrees.nativ.AndroidPlattform] beim Start gesetzt. */
internal lateinit var deskAblage: Ablage

/** Die App, fuer Zwischenablage und Cache-Ordner; von [de.bgghome.webtrees.nativ.AndroidPlattform] beim Start gesetzt. */
internal lateinit var deskApp: android.app.Application

internal actual val deskPrefs: Ablage get() = deskAblage

internal actual val bausatzDesSystems: Bausatz get() = Bausatz.Windows11

@Composable
internal actual fun PlattformThema(content: @Composable () -> Unit) = content()

@Composable
internal actual fun GrossesTextfenster(titel: String, text: String, onSchliessen: () -> Unit, onUebernehmen: (String) -> Unit) {
    var wert by remember { mutableStateOf(text) }
    Dialog(onDismissRequest = onSchliessen, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(24.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(titel, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(wert, { wert = it }, Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_cancel), onSchliessen)
                    de.bgghome.webtrees.deskui.HauptKnopf(stringResource(Res.string.note_apply), { onUebernehmen(wert) }, aktiv = wert != text)
                }
            }
        }
    }
}

actual object Symbole {
    private val geladen = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<ImageBitmap>>()

    /** Dieselben Dateien wie am PC (symbole/name.png), einmal gelesen. */
    actual fun bild(name: String): ImageBitmap? = geladen.getOrPut(name) {
        java.util.Optional.ofNullable(runCatching {
            Symbole::class.java.classLoader?.getResourceAsStream("symbole/$name.png")?.use { strom ->
                android.graphics.BitmapFactory.decodeStream(strom)?.asImageBitmap()
            }
        }.getOrNull())
    }.orElse(null)
}

actual fun inZwischenablage(text: String) {
    runCatching {
        val ablage = deskApp.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        ablage.setPrimaryClip(android.content.ClipData.newPlainText("", text))
    }
}

/** Android waehlt Dateien ueber eine eigene Ansicht mit spaeterer Antwort - diesen Aufruf gibt es hier nicht. */
actual fun dateiOeffnen(titel: String, muster: String?): File? = null

actual fun dateiSpeichern(titel: String, vorschlag: String, endung: String): File? = null

internal actual fun einstellungsOrdner(programm: String): File = File(deskApp.filesDir, programm)

internal actual fun dateiAnzeigen(datei: File) {}

internal actual val deskCacheOrdner: File get() = deskApp.cacheDir

@Composable
actual fun TippMitInhalt(tipp: @Composable () -> Unit, verzug: Int, inhalt: @Composable () -> Unit) = inhalt()

/** Am Tablet eine Seite ueber dem Hauptfenster: Titelzeile mit "Schliessen", darunter der Inhalt; Zurueck schliesst. */
@Composable
actual fun Arbeitsfenster(
    onCloseRequest: () -> Unit, title: String, name: String, breite: Int, hoehe: Int,
    onPreviewKeyEvent: (androidx.compose.ui.input.key.KeyEvent) -> Boolean, content: @Composable () -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onCloseRequest)
    DeskTheme {
        val ui = de.bgghome.webtrees.deskui.Ui.aktuell
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxSize().background(ui.farben.fenster).pointerInput(Unit) {},
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                de.bgghome.webtrees.deskui.UiText(title, Modifier.weight(1f), stil = ui.schrift.betont, zeilen = 1)
                de.bgghome.webtrees.deskui.Knopf(de.bgghome.webtrees.nativ.Texte.t(de.bgghome.webtrees.nativ.res.Res.string.action_close), onCloseRequest)
            }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(ui.farben.flaecheRahmen))
            androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

actual fun hilfeOeffnen(thema: String) {}

internal actual object Geraet {
    actual val dateiwahl: Boolean = false
    actual val druck: Boolean = false
    actual val arbeitsfenster: Boolean = false
    // Ortsfamilienbuch und Verwandtschaftsbild haengen an Bausteinen, die es am Tablet noch nicht gibt
    actual fun kann(aufbau: DeskLayout): Boolean = aufbau == DeskLayout.Navigator || aufbau == DeskLayout.TreeCentre || aufbau == DeskLayout.Family
    actual fun personenblattDrucken(viewModel: AppViewModel, appName: String) {}
}

internal actual object ZeilenDruck {
    actual fun drucken(zeilen: List<Zeile>, appName: String, baum: String, titel: String) {}
    actual fun alsPdf(zeilen: List<Zeile>, appName: String, baum: String, titel: String) {}
}

@Composable
actual fun GesichterFenster(
    eintrag: de.bgghome.webtrees.nativ.api.ArchiveEntry, tree: String, viewModel: de.bgghome.webtrees.nativ.ui.AppViewModel, bearbeiten: Boolean,
    onGespeichert: (de.bgghome.webtrees.nativ.api.ArchiveEntry) -> Unit, onClose: () -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(eintrag) { onClose() }
}
