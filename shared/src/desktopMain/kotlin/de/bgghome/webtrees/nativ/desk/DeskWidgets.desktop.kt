package de.bgghome.webtrees.nativ.desk

import kotlinx.coroutines.flow.debounce
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/*
 * Kleinteile, die ein Windows-Nutzer erwartet: sichtbare Bildlaufleisten und ein Rahmen um das, was gerade den
 * Tastaturfokus hat (Tab-Taste). Compose zeichnet beides nicht von selbst.
 */

/** Senkrechte Bildlaufleiste am rechten Rand einer Liste. */
@Composable
actual fun BoxScope.ListenLeiste(state: LazyListState) {
    // matchParentSize: die Leiste richtet sich nach dem Inhalt und blaeht den Bereich nicht bis zur Hoechstgrenze auf
    Box(Modifier.matchParentSize()) { VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight()) }
}

/** Senkrechte Bildlaufleiste fuer einen verticalScroll-Bereich. */
@Composable
actual fun BoxScope.SenkrechteLeiste(state: ScrollState) {
    VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
}

/** Waagerechte Bildlaufleiste fuer einen horizontalScroll-Bereich. */
@Composable
actual fun BoxScope.WaagerechteLeiste(state: ScrollState) {
    Box(Modifier.matchParentSize()) { HorizontalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.BottomCenter).fillMaxWidth()) }
}

/**
 * Erklaerung beim Ueberfahren (Fachbegriffe in den Einstellungen: Kekule, Stammpaare, Ahnenschwund ...). Ohne [text] nur der
 * Inhalt. Kurz verzoegert, damit die Blase nicht bei jeder Mausbewegung aufgeht; hoechstens 340 dp breit, mehrzeilig.
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
actual fun Tipp(text: String?, inhalt: @Composable () -> Unit) {
    if (text == null) { inhalt(); return }
    TooltipArea(
        tooltip = {
            Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = MaterialTheme.shapes.extraSmall, shadowElevation = 2.dp) {
                Text(text, Modifier.widthIn(max = 340.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.inverseOnSurface)
            }
        },
        delayMillis = 500,
        content = inhalt,
    )
}

/**
 * Zustand eines Arbeitsfensters (Quellen, Orte, Tafeln, Archiv …): ein normales Fenster mit Minimieren, Maximieren und
 * freier Groesse statt eines Dialogfensters. Groesse und Maximiert bleiben je [name] in den Desktop-Einstellungen.
 * Rueckfragen und Eingabedialoge bleiben Dialoge - sie verlangen eine Antwort, bevor es weitergeht.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
fun arbeitsfenster(name: String, breite: Int, hoehe: Int): androidx.compose.ui.window.WindowState {
    val prefs = DeskLayout.prefs
    val fenster = androidx.compose.ui.window.rememberWindowState(
        placement = if (prefs.getString(name + "_max", null) == "1") androidx.compose.ui.window.WindowPlacement.Maximized
        else androidx.compose.ui.window.WindowPlacement.Floating,
        width = (prefs.getString(name + "_breite", null)?.toFloatOrNull() ?: breite.toFloat()).dp,
        height = (prefs.getString(name + "_hoehe", null)?.toFloatOrNull() ?: hoehe.toFloat()).dp,
    )
    androidx.compose.runtime.LaunchedEffect(fenster) {
        androidx.compose.runtime.snapshotFlow { Triple(fenster.placement, fenster.size.width.value, fenster.size.height.value) }
            .debounce(500)
            .collect { (art, b, h) ->
                prefs.putString(name + "_max", if (art == androidx.compose.ui.window.WindowPlacement.Maximized) "1" else "0")
                if (art == androidx.compose.ui.window.WindowPlacement.Floating) prefs.putStrings(mapOf(name + "_breite" to b.toString(), name + "_hoehe" to h.toString()))
            }
    }
    return fenster
}
