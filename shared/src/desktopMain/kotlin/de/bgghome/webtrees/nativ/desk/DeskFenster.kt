package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.KeyEvent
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
    if (LocalOhneFenster.current) OhneFenster.content()
    else androidx.compose.ui.window.Window(onCloseRequest = onCloseRequest, state = state, title = title,
        onPreviewKeyEvent = onPreviewKeyEvent, onKeyEvent = onKeyEvent, content = content)
}

private object OhneFenster : FrameWindowScope {
    override val window: ComposeWindow get() = error("kein Fenster im Bildwerkzeug")
}
