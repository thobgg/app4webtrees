@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.FINGERZIEL
import de.bgghome.webtrees.deskui.KnopfArt
import de.bgghome.webtrees.deskui.SystemBausteine

/**
 * Knopf, Haken und Umschalter am Tablet: die Bausteine von Material selbst, nicht nachgezeichnet - Form, Farben,
 * Druckwelle und Zustaende kommen damit vom System und aendern sich mit ihm.
 */
internal object MaterialBausteine : SystemBausteine {
    @Composable
    override fun Knopf(art: KnopfArt, onClick: () -> Unit, modifier: Modifier, aktiv: Boolean, inhalt: @Composable (Color) -> Unit) {
        val innen: @Composable RowScope.() -> Unit = { inhalt(LocalContentColor.current) }
        when (art) {
            KnopfArt.Haupt -> Button(onClick, modifier, enabled = aktiv, content = innen)
            KnopfArt.Schlicht -> TextButton(onClick, modifier, enabled = aktiv, content = innen)
            KnopfArt.Normal -> OutlinedButton(onClick, modifier, enabled = aktiv, content = innen)
        }
    }

    /** Die ganze Zeile schaltet, das Kaestchen selbst nimmt keinen eigenen Tipp - so sieht es Material fuer Haken mit Text vor. */
    @Composable
    override fun Haken(gewaehlt: Boolean, onWahl: (Boolean) -> Unit, text: String, modifier: Modifier, aktiv: Boolean) {
        Row(
            modifier.heightIn(min = FINGERZIEL).toggleable(value = gewaehlt, enabled = aktiv, role = Role.Checkbox, onValueChange = onWahl),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = gewaehlt, onCheckedChange = null, enabled = aktiv)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (aktiv) 1f else 0.38f))
        }
    }

    @Composable
    override fun Umschalter(optionen: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: Modifier) {
        // Die Breite nach dem laengsten Namen: von sich aus nimmt die Reihe nur das laengste Wort und kuerzt den Rest
        SingleChoiceSegmentedButtonRow(modifier.width(IntrinsicSize.Max)) {
            optionen.forEachIndexed { i, t ->
                SegmentedButton(selected = i == gewaehlt, onClick = { onWahl(i) }, shape = SegmentedButtonDefaults.itemShape(i, optionen.size)) {
                    Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
