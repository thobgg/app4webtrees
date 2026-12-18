package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState

/** Bildwerkzeuge ohne Bildschirm: der Inhalt eines Fensters wird direkt gezeichnet, ohne ein Fenster zu oeffnen. */
val LocalOhneFenster = staticCompositionLocalOf { false }

/**
 * Das Fenster der PC-Ansichten (Titel, gemerkte Groesse, Tasten). Gleicher Aufruf wie das Fenster von Compose; mit
 * [LocalOhneFenster] zeichnet es nur seinen Inhalt - so lassen sich alle Fenster ohne Bildschirm als Bild pruefen.
 */
@Composable
fun Window(
    onCloseRequest: () -> Unit, title: String = "", state: WindowState = rememberWindowState(),
    onPreviewKeyEvent: (KeyEvent) -> Boolean = { false }, onKeyEvent: (KeyEvent) -> Boolean = { false },
    content: @Composable FrameWindowScope.() -> Unit,
) {
    if (LocalOhneFenster.current) { OhneFenster.content(); return }
    val wunsch = LocalFensterWunsch.current
    val beimOeffnen = remember { wunsch }
    // Esc schliesst erst den offenen Dialog; das Fenster sieht die Taste so lange nicht
    val dialoge = remember { de.bgghome.webtrees.nativ.ui.OffeneDialoge() }
    androidx.compose.ui.window.Window(onCloseRequest = onCloseRequest, state = state, title = title,
        onPreviewKeyEvent = { e -> if (e.key == androidx.compose.ui.input.key.Key.Escape && dialoge.zahl > 0) false else onPreviewKeyEvent(e) }, onKeyEvent = onKeyEvent) {
        // Erneut angefordert, waehrend es schon offen ist: nach vorn holen, auch aus der Taskleiste
        LaunchedEffect(wunsch) { if (wunsch != beimOeffnen) { if (window.isMinimized) window.isMinimized = false; window.toFront() } }
        CompositionLocalProvider(LocalFensterWunsch provides 0, de.bgghome.webtrees.nativ.ui.LocalOffeneDialoge provides dialoge) { content() }
    }
}

/** Wie oft das umgebende Fenster angefordert wurde; Fenster darin (Dialoge) zaehlen wieder ab 0. */
val LocalFensterWunsch = compositionLocalOf { 0 }

/**
 * Zustand "Fenster offen" im Hauptfenster (true bzw. der Startwert des Fensters). Jedes Setzen auf "offen" zaehlt, auch
 * wenn das Fenster schon offen ist - in [Vorn] aufgerufen, kommt es dann nach vorn.
 */
class FensterZustand<T>(start: T) {
    private var wert by mutableStateOf(start)
    private var wunsch by mutableStateOf(0)
    operator fun getValue(a: Any?, p: kotlin.reflect.KProperty<*>): T = wert
    operator fun setValue(a: Any?, p: kotlin.reflect.KProperty<*>, v: T) { wert = v; if (v != null && v != false) wunsch++ }
    @Composable
    fun Vorn(inhalt: @Composable () -> Unit) = CompositionLocalProvider(LocalFensterWunsch provides wunsch, content = inhalt)
}

private object OhneFenster : FrameWindowScope {
    override val window: ComposeWindow get() = error("kein Fenster im Bildwerkzeug")
}
