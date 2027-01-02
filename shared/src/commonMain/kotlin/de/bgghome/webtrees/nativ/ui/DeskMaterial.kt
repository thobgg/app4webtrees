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
    // Am Handy und mit dem Finger (Tablet) der Chip von Material
    if (LocalDeskTeile.current == null || de.bgghome.webtrees.nativ.desk.LocalFinger.current) { androidx.compose.material3.FilterChip(selected, onClick, label, modifier, enabled); return }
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

/** Eingabefeld: am PC eckig mit der Beschriftung klein darueber, am Handy das Feld von Material. */
@Composable
fun OutlinedTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    shape: androidx.compose.ui.graphics.Shape? = null,
) {
    val teile = LocalDeskTeile.current
    if (teile != null) teile.Textfeld(value, onValueChange, modifier, enabled, readOnly, label, placeholder, leadingIcon, trailingIcon, supportingText, isError,
        visualTransformation, keyboardOptions, keyboardActions, singleLine, maxLines, minLines)
    else androidx.compose.material3.OutlinedTextField(value, onValueChange, modifier, enabled, readOnly, label = label, placeholder = placeholder,
        leadingIcon = leadingIcon, trailingIcon = trailingIcon, supportingText = supportingText, isError = isError, visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines, minLines = minLines,
        shape = shape ?: androidx.compose.material3.OutlinedTextFieldDefaults.shape)
}
