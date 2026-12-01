package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Eintrag eines Aufklappmenues. Am Handy der Eintrag von Material; am PC eine dichte Zeile wie in Programmen des
 * Systems: beim Ueberfahren ganz in der Akzentfarbe mit heller Schrift, gesperrte Eintraege blass.
 */
@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    if (!LocalDeskMode.current) {
        androidx.compose.material3.DropdownMenuItem(text, onClick, modifier, leadingIcon, trailingIcon, enabled)
        return
    }
    val colors = MaterialTheme.colorScheme
    val quelle = remember { MutableInteractionSource() }
    val maus by quelle.collectIsHoveredAsState()
    val an = maus && enabled
    val farbe = when { !enabled -> colors.onSurface.copy(alpha = 0.4f); an -> colors.onPrimary; else -> colors.onSurface }
    Row(
        modifier.fillMaxWidth().heightIn(min = 30.dp)
            .background(if (an) colors.primary else Color.Transparent)
            .hoverable(quelle, enabled)
            .clickable(quelle, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides farbe) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = farbe)) {
                if (leadingIcon != null) { leadingIcon(); Spacer(Modifier.width(8.dp)) }
                Box(Modifier.weight(1f, fill = false)) { text() }
                if (trailingIcon != null) { Spacer(Modifier.weight(1f)); Spacer(Modifier.width(12.dp)); trailingIcon() }
            }
        }
    }
}
