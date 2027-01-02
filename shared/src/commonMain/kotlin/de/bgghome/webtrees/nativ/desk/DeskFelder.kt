package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.Bausatz
import de.bgghome.webtrees.deskui.EinzelReiter
import de.bgghome.webtrees.deskui.Ui

/*
 * Eingabefelder und Reiter der PC-Fenster: gleiche Namen und Aufrufe wie bei Material, gezeichnet vom Bausatz.
 * Fenster in diesem Paket bekommen sie ohne Import. Die Beschriftung ([label]) steht klein ueber dem Feld statt im
 * Rahmen, der Hinweis ([supportingText]) klein darunter; [shape] und [colors] werden nicht gebraucht.
 */

@Composable
fun OutlinedTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, readOnly: Boolean = false,
    textStyle: TextStyle? = null, label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    shape: Shape? = null, colors: TextFieldColors? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val quelle = remember { MutableInteractionSource() }
    val fokus by quelle.collectIsFocusedAsState()
    val form = RoundedCornerShape(ui.masse.eckeKlein)
    val schrift = (textStyle ?: MaterialTheme.typography.bodyMedium).copy(color = if (enabled) f.text else f.textGesperrt)
    val klein = MaterialTheme.typography.bodySmall
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (label != null) CompositionLocalProvider(LocalContentColor provides f.textZweit) { ProvideTextStyle(klein.copy(color = f.textZweit)) { label() } }
        BasicTextField(
            value = value, onValueChange = onValueChange, enabled = enabled, readOnly = readOnly, singleLine = singleLine,
            maxLines = maxLines, minLines = minLines, textStyle = schrift, cursorBrush = SolidColor(f.text), interactionSource = quelle,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, modifier = Modifier.fillMaxWidth(), visualTransformation = visualTransformation,
            decorationBox = { feld ->
                val rahmen = when { isError -> f.fehler; gnome && fokus -> f.akzent; else -> f.feldRahmen.copy(alpha = maxOf(f.feldRahmen.alpha, 0.3f)) }
                Row(
                    Modifier.fillMaxWidth().clip(form).background(if (fokus) f.feldGrundAktiv else f.feldGrund, form)
                        .border(if (isError || (gnome && fokus)) 2.dp else 1.dp, rahmen, form)
                        .drawWithContent {
                            drawContent()
                            if (!gnome) {
                                val dicke = if (fokus) 2.dp.toPx() else 1.dp.toPx()
                                drawRect(if (isError) f.fehler else if (fokus) f.akzent else f.feldUnterkante, Offset(0f, size.height - dicke), Size(size.width, dicke))
                            }
                        }
                        // mit dem Finger ist ein einzeiliges Feld so hoch, dass man es sicher trifft (mit der Maus ist das Ziel 0)
                        .heightIn(min = if (singleLine) ui.masse.ziel else 0.dp)
                        .padding(horizontal = if (gnome) 7.dp else 11.dp, vertical = if (gnome) 5.dp else 6.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CompositionLocalProvider(LocalContentColor provides f.textZweit) {
                        leadingIcon?.invoke()
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty() && placeholder != null) ProvideTextStyle(schrift.copy(color = f.textZweit)) { placeholder() }
                            feld()
                        }
                        trailingIcon?.invoke()
                    }
                }
            },
        )
        if (supportingText != null) CompositionLocalProvider(LocalContentColor provides (if (isError) f.fehler else f.textZweit)) {
            ProvideTextStyle(klein.copy(color = if (isError) f.fehler else f.textZweit)) { supportingText() }
        }
    }
}

/** Reiterleiste: Karteireiter des Bausatzes, links buendig, darunter die Trennlinie. */
@Composable
fun TabRow(selectedTabIndex: Int, modifier: Modifier = Modifier, containerColor: Color = Color.Unspecified, tabs: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        // Mit dem Finger rollt die Reiterzeile, wenn nicht alle Reiter in die Breite passen (Tablet hochkant)
        val rollen = if (LocalFinger.current) Modifier.horizontalScroll(rememberScrollState()) else Modifier
        Row(rollen.padding(start = 8.dp, top = 6.dp), verticalAlignment = Alignment.Bottom) { tabs() }
        Box(Modifier.fillMaxWidth().padding(top = 0.dp).background(Ui.aktuell.farben.flaecheRahmen.copy(alpha = maxOf(Ui.aktuell.farben.flaecheRahmen.alpha, 0.25f))).padding(top = 1.dp))
    }
}

@Composable
fun Tab(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, text: @Composable () -> Unit) {
    val f = Ui.aktuell.farben
    EinzelReiter(selected, onClick, modifier) {
        CompositionLocalProvider(LocalContentColor provides f.text) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = f.text, fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else null)) { text() }
        }
    }
}

// Tippflaeche fuer Haken und Auswahlpunkt am Tablet; gibt der Aufrufer eine feste Groesse vor, bleibt es bei ihr
private fun Modifier.fingerFlaeche(): Modifier =
    sizeIn(minWidth = de.bgghome.webtrees.deskui.FINGERZIEL, minHeight = de.bgghome.webtrees.deskui.FINGERZIEL).clip(CircleShape)

/** Kontrollkaestchen des Bausatzes: weisses Feld mit Rahmen, gesetzt mit Haken in Akzentfarbe (Windows: gefuellt). */
@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val form = RoundedCornerShape(if (gnome) 2.dp else 4.dp)
    val voll = checked && !gnome
    val blass = if (enabled) 1f else 0.4f
    // Aeussere Box nimmt die vom Aufrufer gewuenschte Groesse an, das Kaestchen selbst bleibt 16 dp
    val klick = if (onCheckedChange != null) Modifier.clickable(enabled = enabled) { onCheckedChange(!checked) } else Modifier
    // Mit dem Finger nimmt die ganze Flaeche in Zielgroesse den Tipp, mit der Maus das Kaestchen
    val finger = LocalFinger.current && onCheckedChange != null
    Box(modifier.then(if (finger) Modifier.fingerFlaeche().then(klick) else Modifier).padding(4.dp), contentAlignment = Alignment.Center) {
    Box(
        Modifier.size(16.dp).clip(form)
            .background(if (voll) f.akzent.copy(alpha = blass) else f.feldGrundAktiv, form)
            .border(1.dp, if (voll) Color.Transparent else f.hakenRahmen.copy(alpha = 0.8f * blass), form)
            .then(if (finger) Modifier else klick),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Canvas(Modifier.size(11.dp)) {
            val weg = Path().apply { moveTo(size.width * 0.05f, size.height * 0.55f); lineTo(size.width * 0.4f, size.height * 0.9f); lineTo(size.width * 0.97f, size.height * 0.12f) }
            drawPath(weg, if (voll) f.aufAkzent else f.akzent.copy(alpha = blass), style = Stroke(width = 2.2.dp.toPx()))
        }
    }
    }
}

/** Auswahlpunkt des Bausatzes. */
@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val f = Ui.aktuell.farben
    val blass = if (enabled) 1f else 0.4f
    val klick = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    val finger = LocalFinger.current && onClick != null
    Box(modifier.then(if (finger) Modifier.fingerFlaeche().then(klick) else Modifier).padding(4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(16.dp).clip(CircleShape).background(f.feldGrundAktiv, CircleShape)
                .border(1.dp, (if (selected) f.akzent else f.hakenRahmen).copy(alpha = 0.9f * blass), CircleShape)
                .then(if (finger) Modifier else klick),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(8.dp).background(f.akzent.copy(alpha = blass), CircleShape)) }
    }
}
