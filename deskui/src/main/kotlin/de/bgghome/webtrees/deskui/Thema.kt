package de.bgghome.webtrees.deskui

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** Der aktive Bausatz; Fenster fragen ihn nie selbst ab, nur die Bausteine. */
val LocalDeskUi = staticCompositionLocalOf { DeskUi.von(Bausatz.Windows11, dunkel = false) }

/** Text-Vorgabe für [Schrift]-lose Stellen innerhalb eines Bausteins. */
val LocalDeskText = staticCompositionLocalOf { TextStyle.Default }

object Ui {
    val aktuell: DeskUi
        @Composable @ReadOnlyComposable get() = LocalDeskUi.current
}

/** Stellt einen Bausatz für alles darunter bereit. */
@Composable
fun DeskUiThema(bausatz: Bausatz, dunkel: Boolean, akzent: Color = Petrol, finger: Boolean = false, material: Boolean = false, inhalt: @Composable () -> Unit) {
    val ui = remember(bausatz, dunkel, akzent, finger, material) { DeskUi.von(bausatz, dunkel, akzent, finger, material) }
    CompositionLocalProvider(
        LocalDeskUi provides ui,
        LocalDeskText provides ui.schrift.text,
        LocalTextSelectionColors provides TextSelectionColors(ui.farben.akzent, ui.farben.akzent.copy(alpha = 0.35f)),
        content = inhalt,
    )
}
