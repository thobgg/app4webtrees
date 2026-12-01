package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.KnopfArt
import de.bgghome.webtrees.deskui.KnopfMitInhalt

/*
 * Die Knoepfe der PC-Fenster: gleiche Namen und Aufrufe wie bei Material, gezeichnet vom Bausatz (Windows 11 /
 * GNOME klassisch). Fenster in diesem Paket bekommen sie ohne Import - so aendert eine Stelle alle Fenster.
 * Button = der bestaetigende Knopf, OutlinedButton = gewoehnlicher Knopf, TextButton = flacher Knopf fuer Nebenaktionen.
 * [shape] wird nicht gebraucht (die Form kommt vom Bausatz); mit [colors] bleibt es beim Material-Knopf (Sonderfaelle).
 */

@Composable
private fun BausatzKnopf(art: KnopfArt, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, contentPadding: PaddingValues?, content: @Composable RowScope.() -> Unit) {
    KnopfMitInhalt(art, onClick, modifier, enabled, contentPadding) { farbe ->
        CompositionLocalProvider(LocalContentColor provides farbe) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = farbe)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), content = content)
            }
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape? = null, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    if (colors != null) androidx.compose.material3.Button(onClick, modifier, enabled, colors = colors, content = content)
    else BausatzKnopf(KnopfArt.Haupt, onClick, modifier, enabled, contentPadding, content)
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape? = null, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    if (colors != null) androidx.compose.material3.OutlinedButton(onClick, modifier, enabled, colors = colors, content = content)
    else BausatzKnopf(KnopfArt.Normal, onClick, modifier, enabled, contentPadding, content)
}

@Composable
fun TextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape? = null, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    if (colors != null) androidx.compose.material3.TextButton(onClick, modifier, enabled, colors = colors, content = content)
    else BausatzKnopf(KnopfArt.Schlicht, onClick, modifier, enabled, contentPadding, content)
}
