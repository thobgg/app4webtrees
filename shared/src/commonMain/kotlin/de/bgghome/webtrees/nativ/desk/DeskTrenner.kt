@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*

/*
 * Ziehbare Trenner zwischen den Bereichen des Hauptfensters; die Breite bleibt je Bereich gemerkt.
 */

/** Breite einer Seitenleiste in dp, in den Desktop-Einstellungen unter [name] gemerkt. */
@Composable
internal fun rememberBreite(name: String, vorgabe: Float): MutableState<Float> =
    remember { mutableStateOf(deskPrefs.getString(name, null)?.toFloatOrNull() ?: vorgabe) }

/** Waagrechter Trennstrich zwischen zwei uebereinanderliegenden Bereichen; [onZiehen] bekommt die Verschiebung nach unten. */
@Composable
internal fun ZiehgriffWaagrecht(onZiehen: (Float) -> Unit, onEnde: () -> Unit) {
    val finger = LocalFinger.current
    Box(
        Modifier.fillMaxWidth().height(if (finger) GRIFF_FINGER else 7.dp)
            .pointerHoverIcon(ziehZeiger(senkrecht = true))
            .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = onEnde, onDragCancel = onEnde) { _, dy -> onZiehen(dy) } },
        contentAlignment = Alignment.Center,
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (finger) Griffstueck(Modifier.size(48.dp, 4.dp))
    }
}

// Mit dem Finger ist der Streifen breiter und zeigt in der Mitte ein Griffstueck - die Linie allein trifft man nicht
private val GRIFF_FINGER = 24.dp

@Composable
private fun Griffstueck(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape))
}

/** Ziehbarer waagrechter Trennstrich fuer [hoehe]; [unten]: der Bereich liegt unter dem Strich (Ziehen nach oben macht ihn hoeher). */
@Composable
internal fun TrennerWaagrecht(hoehe: MutableState<Float>, name: String, min: Float, max: Float, unten: Boolean = false) {
    val dichte = LocalDensity.current.density
    ZiehgriffWaagrecht(onZiehen = { hoehe.value = (hoehe.value + (if (unten) -it else it) / dichte).coerceIn(min, max) }) {
        deskPrefs.putString(name, hoehe.value.toString())
    }
}

/** Ziehbarer Trennstrich fuer [breite]; [rechts]: die Leiste liegt rechts vom Strich (Ziehen nach links macht sie breiter). */
@Composable
internal fun Trenner(breite: MutableState<Float>, name: String, min: Float, max: Float, rechts: Boolean = false) {
    val dichte = LocalDensity.current.density
    Ziehgriff(onZiehen = { breite.value = (breite.value + (if (rechts) -it else it) / dichte).coerceIn(min, max) }) {
        deskPrefs.putString(name, breite.value.toString())
    }
}

@Composable
internal fun Ziehgriff(onZiehen: (Float) -> Unit, onEnde: () -> Unit) {
    val finger = LocalFinger.current
    Box(
        Modifier.fillMaxHeight().width(if (finger) GRIFF_FINGER else 7.dp)
            // Doppelpfeil links-rechts - hier wird verschoben, nicht geklickt
            .pointerHoverIcon(ziehZeiger(senkrecht = false))
            .pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = onEnde, onDragCancel = onEnde) { _, dx -> onZiehen(dx) } },
        contentAlignment = Alignment.Center,
    ) {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (finger) Griffstueck(Modifier.size(4.dp, 48.dp))
    }
}

// ── Aufbau ───────────────────────────────────────────────────────────
