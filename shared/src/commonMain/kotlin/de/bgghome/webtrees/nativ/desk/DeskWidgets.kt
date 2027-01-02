package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Create
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*

/** Rahmen, solange das Element den Tastaturfokus hat. Vor clickable/combinedClickable setzen. */
fun Modifier.fokusRahmen(): Modifier = composed {
    var fokus by remember { mutableStateOf(false) }
    // Nur bei Tastaturbedienung sichtbar - nach einem Mausklick bliebe der Rahmen sonst stehen.
    val tastatur = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val farbe = if (fokus && tastatur) MaterialTheme.colorScheme.primary else Color.Transparent
    this.onFocusChanged { fokus = it.isFocused }.border(1.5.dp, farbe, MaterialTheme.shapes.extraSmall)
}

/** Drucker-Symbol (Material hat es nur im erweiterten Satz, der hier nicht eingebunden ist). */
val DruckerIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Drucker", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            androidx.compose.ui.graphics.vector.PathParser().parsePathString(
                "M19,8H5c-1.66,0 -3,1.34 -3,3v6h4v4h12v-4h4v-6c0,-1.66 -1.34,-3 -3,-3zM16,19H8v-5h8v5zM19,12c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1 1,0.45 1,1 -0.45,1 -1,1zM18,3H6v4h12V3z"
            ).toNodes(),
            fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
        )
    }.build()
}

/**
 * Eine Zeile, die man waehlt und oeffnet. Mit der Maus: Klick und Doppelklick. Mit dem Finger ([LocalFinger]): die Zeile ist
 * in Fingergroesse und der Tipp wirkt sofort - ein Doppeltipp hielte jeden Tipp um seine Wartezeit auf; was er taete, steht
 * als [ZeileOeffnen] sichtbar in der Zeile.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.zeilenKlick(enabled: Boolean = true, onDoppel: (() -> Unit)? = null, onKlick: () -> Unit): Modifier {
    val finger = LocalFinger.current
    return zielHoehe().combinedClickable(enabled = enabled, onClick = onKlick, onDoubleClick = if (finger) null else onDoppel)
}

/** Mit dem Finger mindestens so hoch, dass man die Zeile sicher trifft; mit der Maus unveraendert. */
@Composable
internal fun Modifier.zielHoehe(): Modifier = if (LocalFinger.current) heightIn(min = de.bgghome.webtrees.deskui.FINGERZIEL) else this

/** Groesse eines kleinen Symbolknopfs: mit der Maus [maus], mit dem Finger die Zielgroesse. */
@Composable
internal fun Modifier.zielGroesse(maus: androidx.compose.ui.unit.Dp): Modifier = size(if (LocalFinger.current) de.bgghome.webtrees.deskui.FINGERZIEL else maus)

/**
 * Der sichtbare Rueckweg im schmalen Aufbau am Tablet, wo Liste und gewaehlter Eintrag nacheinander statt nebeneinander
 * stehen: Pfeil und [text] (ohne Angabe „Zur Liste“) in einer Zeile ueber dem Eintrag.
 */
/** Eine Zeile, die mit dem Finger umbricht, wenn der Platz nicht reicht; mit der Maus bleibt sie eine Zeile. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ZeileOderUmbruch(
    modifier: Modifier = Modifier, abstand: androidx.compose.ui.unit.Dp = 0.dp, senkrecht: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    if (LocalFinger.current) androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(abstand),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp), itemVerticalAlignment = senkrecht) { content() }
    else Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(abstand), verticalAlignment = senkrecht) { content() }
}

@Composable
internal fun ZurueckZeile(text: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().zielHoehe().clickable(onClick = onClick).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.primary)
        Text(text ?: org.jetbrains.compose.resources.stringResource(Res.string.desk_back_to_list), Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** Mit dem Finger: das Personenblatt oeffnen als Knopf am Ende der Zeile - was mit der Maus der Doppelklick tut. Sonst nichts. */
@Composable
internal fun ZeileOeffnen(enabled: Boolean = true, onClick: () -> Unit) {
    if (!LocalFinger.current) return
    val text = org.jetbrains.compose.resources.stringResource(Res.string.desk_sheet)
    // dasselbe Symbol wie der Befehl „Personenblatt“ in der Kopfleiste
    androidx.compose.material3.IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(de.bgghome.webtrees.deskui.FINGERZIEL)) {
        androidx.compose.material3.Icon(Icons.Default.AccountBox, text)
    }
}

@Composable
internal fun Haken(text: String, wert: Boolean, tipp: String? = null, onWechsel: (Boolean) -> Unit) {
    Tipp(tipp) {
        Row(Modifier.zielHoehe().clickable { onWechsel(!wert) }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = wert, onCheckedChange = onWechsel, modifier = Modifier.size(32.dp))
            Text(text, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun Knopf(text: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) { Text(text) }
}

/** Knopf mit Erklaerung beim Ueberfahren; eigene Ueberladung, weil viele Aufrufe onClick als dritten Wert uebergeben. */
@Composable
internal fun Knopf(text: String, enabled: Boolean, tipp: String, onClick: () -> Unit) {
    Tipp(tipp) { Knopf(text, enabled, onClick) }
}
