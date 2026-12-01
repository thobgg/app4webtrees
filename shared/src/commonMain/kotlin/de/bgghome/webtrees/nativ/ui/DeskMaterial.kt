package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/*
 * Knoepfe und Auswahl-Chips des gemeinsamen Codes: gleiche Namen und Aufrufe wie bei Material. Am Handy sind es die
 * Bauteile von Material; am PC (LocalDeskTeile gesetzt) zeichnet sie der Bausatz. Dateien in diesem Paket bekommen
 * sie ohne Import. Mit [colors] bleibt es auch am PC beim Material-Knopf (Sonderfaelle).
 */

@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    val teile = LocalDeskTeile.current
    if (teile != null && colors == null) teile.KnopfInhalt(1, onClick, modifier, enabled, contentPadding, content)
    else androidx.compose.material3.Button(onClick, modifier, enabled, colors = colors ?: androidx.compose.material3.ButtonDefaults.buttonColors(),
        contentPadding = contentPadding ?: androidx.compose.material3.ButtonDefaults.ContentPadding, content = content)
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    val teile = LocalDeskTeile.current
    if (teile != null && colors == null) teile.KnopfInhalt(0, onClick, modifier, enabled, contentPadding, content)
    else androidx.compose.material3.OutlinedButton(onClick, modifier, enabled, colors = colors ?: androidx.compose.material3.ButtonDefaults.outlinedButtonColors(),
        contentPadding = contentPadding ?: androidx.compose.material3.ButtonDefaults.ContentPadding, content = content)
}

@Composable
fun TextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null, content: @Composable RowScope.() -> Unit,
) {
    val teile = LocalDeskTeile.current
    if (teile != null && colors == null) teile.KnopfInhalt(2, onClick, modifier, enabled, contentPadding, content)
    else androidx.compose.material3.TextButton(onClick, modifier, enabled, colors = colors ?: androidx.compose.material3.ButtonDefaults.textButtonColors(),
        contentPadding = contentPadding ?: androidx.compose.material3.ButtonDefaults.TextButtonContentPadding, content = content)
}

/** Auswahl-Chip: am PC ein kleiner Umschaltknopf - gewaehlt voll in Akzentfarbe, sonst weiss mit Rahmen. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (LocalDeskTeile.current == null) { androidx.compose.material3.FilterChip(selected, onClick, label, modifier, enabled); return }
    val colors = MaterialTheme.colorScheme
    val form = RoundedCornerShape(4.dp)
    val farbe = when { !enabled -> colors.onSurface.copy(alpha = 0.4f); selected -> colors.onPrimary; else -> colors.onSurface }
    Box(
        modifier.padding(vertical = 2.dp).heightIn(min = 28.dp).clip(form)
            .background(if (selected) colors.primary else colors.surface, form)
            .border(1.dp, if (selected) colors.primary else colors.outline.copy(alpha = 0.7f), form)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides farbe) { ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = farbe)) { label() } } }
}
