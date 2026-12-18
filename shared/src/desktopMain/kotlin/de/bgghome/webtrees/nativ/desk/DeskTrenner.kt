@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*

/*
 * Ziehbare Trenner zwischen den Bereichen des Hauptfensters; die Breite bleibt je Bereich gemerkt.
 */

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

/** Breite einer Seitenleiste in dp, in den Desktop-Einstellungen unter [name] gemerkt. */
@Composable
internal fun rememberBreite(name: String, vorgabe: Float): MutableState<Float> =
    remember { mutableStateOf(DeskLayout.prefs.getString(name, null)?.toFloatOrNull() ?: vorgabe) }

/** Waagrechter Trennstrich zwischen zwei uebereinanderliegenden Bereichen; [onZiehen] bekommt die Verschiebung nach unten. */
@Composable
internal fun ZiehgriffWaagrecht(onZiehen: (Float) -> Unit, onEnde: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(7.dp)
            .pointerHoverIcon(doppelpfeilSenkrecht)
            .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = onEnde, onDragCancel = onEnde) { _, dy -> onZiehen(dy) } },
        contentAlignment = Alignment.Center,
    ) { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
}

/** Ziehbarer waagrechter Trennstrich fuer [hoehe]; [unten]: der Bereich liegt unter dem Strich (Ziehen nach oben macht ihn hoeher). */
@Composable
internal fun TrennerWaagrecht(hoehe: MutableState<Float>, name: String, min: Float, max: Float, unten: Boolean = false) {
    val dichte = LocalDensity.current.density
    ZiehgriffWaagrecht(onZiehen = { hoehe.value = (hoehe.value + (if (unten) -it else it) / dichte).coerceIn(min, max) }) {
        DeskLayout.prefs.putString(name, hoehe.value.toString())
    }
}

/** Ziehbarer Trennstrich fuer [breite]; [rechts]: die Leiste liegt rechts vom Strich (Ziehen nach links macht sie breiter). */
@Composable
internal fun Trenner(breite: MutableState<Float>, name: String, min: Float, max: Float, rechts: Boolean = false) {
    val dichte = LocalDensity.current.density
    Ziehgriff(onZiehen = { breite.value = (breite.value + (if (rechts) -it else it) / dichte).coerceIn(min, max) }) {
        DeskLayout.prefs.putString(name, breite.value.toString())
    }
}

@Composable
internal fun Ziehgriff(onZiehen: (Float) -> Unit, onEnde: () -> Unit) {
    Box(
        Modifier.fillMaxHeight().width(7.dp)
            // Doppelpfeil links-rechts - hier wird verschoben, nicht geklickt
            .pointerHoverIcon(doppelpfeil)
            .pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = onEnde, onDragCancel = onEnde) { _, dx -> onZiehen(dx) } },
        contentAlignment = Alignment.Center,
    ) { VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
}

// ── Aufbau ───────────────────────────────────────────────────────────
