package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.compositeOver
import de.bgghome.webtrees.nativ.ui.LocalDeskMode
import de.bgghome.webtrees.nativ.ui.WtTheme

/**
 * Das Aussehen am Schreibtisch: dieselben Farben wie wtAnd, aber eckiger - kaum Rundungen, keine 48-dp-Tippflaechen. So wirkt das Fenster wie ein Arbeitsprogramm, nicht wie ein Handy.
 */
/** Hell, dunkel oder wie das System - gilt fuer alle Fenster; Voreinstellung hell wie bei Arbeitsprogrammen ueblich. */
object DeskErscheinung {
    enum class Wahl { Hell, Dunkel, System }
    private val prefs = de.bgghome.webtrees.nativ.data.DesktopAblage("desk")
    val wahl = mutableStateOf(Wahl.entries.firstOrNull { it.name == prefs.getString("erscheinung", null) } ?: Wahl.Hell)
    fun setzen(w: Wahl) { wahl.value = w; prefs.putString("erscheinung", w.name) }
    val dunkel: Boolean? get() = when (wahl.value) { Wahl.Hell -> false; Wahl.Dunkel -> true; Wahl.System -> null }
}

@Composable
fun DeskTheme(content: @Composable () -> Unit) {
    val dunkel = DeskErscheinung.dunkel ?: androidx.compose.foundation.isSystemInDarkTheme()
    val bausatz = DeskBausatz.aktiv
    val ui = androidx.compose.runtime.remember(bausatz, dunkel) { de.bgghome.webtrees.deskui.DeskUi.von(bausatz, dunkel) }
    WtTheme(dark = dunkel) {
        // Brücke: Fenster, die noch Material-Bauteile nutzen, bekommen Farben und Schrift des Bausatzes -
        // so gilt eine Stiländerung an einer Stelle für alle Fenster.
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.ausBausatz(ui),
            typography = MaterialTheme.typography.dichter(ui.schrift.text.fontFamily),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(3.dp), medium = RoundedCornerShape(4.dp),
                large = RoundedCornerShape(6.dp), extraLarge = RoundedCornerShape(8.dp),
            ),
        ) {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides 0.dp,
                LocalDeskMode provides true,
                de.bgghome.webtrees.nativ.ui.LocalDeskTeile provides BausatzTeile,
                // Rechtsklick-Menues in den Farben des Bausatzes
                androidx.compose.foundation.LocalContextMenuRepresentation provides androidx.compose.foundation.DefaultContextMenuRepresentation(
                    backgroundColor = MaterialTheme.colorScheme.surface, textColor = MaterialTheme.colorScheme.onSurface,
                    itemHoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                de.bgghome.webtrees.nativ.ui.LocalHauptKnopfRechts provides (bausatz == de.bgghome.webtrees.deskui.Bausatz.GnomeKlassisch),
                LocalScrollbarStyle provides ScrollbarStyle(
                    minimalHeight = 24.dp, thickness = 10.dp, shape = RoundedCornerShape(2.dp), hoverDurationMillis = 200,
                    unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                    hoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                ),
            ) {
                // Neue Bausteine (Modul deskui): Bausatz nach System, hell/dunkel wie oben
                de.bgghome.webtrees.deskui.DeskUiThema(bausatz, dunkel, inhalt = content)
            }
        }
    }
}

/**
 * Welcher Bausatz: unter Linux (wtTux, deb) GNOME klassisch, sonst (wtWin exe, wtMac) Windows 11.
 * Im Menue Ansicht umschaltbar; die Wahl wird gemerkt und gilt fuer alle Fenster.
 * Zum Vergleichen und fuer Bildwerkzeuge: -Dwtand.bausatz=windows11|gnome - das geht der gemerkten Wahl vor.
 */
object DeskBausatz {
    enum class Wahl { System, Gnome, Windows }
    private val prefs = de.bgghome.webtrees.nativ.data.DesktopAblage("desk")
    val wahl = mutableStateOf(Wahl.entries.firstOrNull { it.name == prefs.getString("bausatz", null) } ?: Wahl.System)
    fun setzen(w: Wahl) { wahl.value = w; prefs.putString("bausatz", w.name) }
    val aktiv: de.bgghome.webtrees.deskui.Bausatz get() = when (System.getProperty("wtand.bausatz")?.lowercase()) {
        "windows11", "windows" -> de.bgghome.webtrees.deskui.Bausatz.Windows11
        "gnome" -> de.bgghome.webtrees.deskui.Bausatz.GnomeKlassisch
        else -> when (wahl.value) {
            Wahl.Gnome -> de.bgghome.webtrees.deskui.Bausatz.GnomeKlassisch
            Wahl.Windows -> de.bgghome.webtrees.deskui.Bausatz.Windows11
            Wahl.System -> if (System.getProperty("os.name").orEmpty().startsWith("Linux")) de.bgghome.webtrees.deskui.Bausatz.GnomeKlassisch
            else de.bgghome.webtrees.deskui.Bausatz.Windows11
        }
    }
}

/** Material-Farbrollen aus dem Bausatz; was der Bausatz nicht kennt (Container, Tertiär), bleibt wie bei wtAnd. */
private fun androidx.compose.material3.ColorScheme.ausBausatz(ui: de.bgghome.webtrees.deskui.DeskUi): androidx.compose.material3.ColorScheme {
    val f = ui.farben
    val fenster = f.fenster
    val flaeche = f.flaeche.compositeOver(fenster)
    fun deckend(c: androidx.compose.ui.graphics.Color) = c.compositeOver(flaeche)
    return copy(
        primary = f.akzent, onPrimary = f.aufAkzent,
        background = fenster, onBackground = deckend(f.text),
        surface = flaeche, onSurface = deckend(f.text),
        surfaceVariant = fenster, onSurfaceVariant = deckend(f.textZweit),
        surfaceContainerLowest = fenster, surfaceContainerLow = flaeche, surfaceContainer = flaeche,
        surfaceContainerHigh = flaeche, surfaceContainerHighest = fenster,
        outline = deckend(f.hakenRahmen), outlineVariant = deckend(f.flaecheRahmen.copy(alpha = maxOf(f.flaecheRahmen.alpha, 0.12f))),
        error = f.fehler,
    )
}

// Schrift wie am Handy, nicht verkleinert (Lesbarkeit geht vor Dichte), in der Schriftfamilie des Bausatzes
private fun TextStyle.kleiner(familie: FontFamily?): TextStyle = copy(fontFamily = familie ?: fontFamily)

private fun Typography.dichter(f: FontFamily?) = Typography(
    displayLarge = displayLarge.kleiner(f), displayMedium = displayMedium.kleiner(f), displaySmall = displaySmall.kleiner(f),
    headlineLarge = headlineLarge.kleiner(f), headlineMedium = headlineMedium.kleiner(f), headlineSmall = headlineSmall.kleiner(f),
    titleLarge = titleLarge.kleiner(f), titleMedium = titleMedium.kleiner(f), titleSmall = titleSmall.kleiner(f),
    bodyLarge = bodyLarge.kleiner(f), bodyMedium = bodyMedium.kleiner(f), bodySmall = bodySmall.kleiner(f),
    labelLarge = labelLarge.kleiner(f), labelMedium = labelMedium.kleiner(f), labelSmall = labelSmall.kleiner(f),
)

/** Bausteine des Bausatzes fuer gemeinsamen Code (Personentafel, Dialoge). */
private object BausatzTeile : de.bgghome.webtrees.nativ.ui.DeskTeile {
    @Composable
    override fun Reiter(titel: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: androidx.compose.ui.Modifier, symbole: List<String>) =
        de.bgghome.webtrees.deskui.Reiter(titel, gewaehlt, onWahl, modifier, bilder = symbole.map(Symbole::bild))
    @Composable
    override fun Knopf(text: String, onClick: () -> Unit, aktiv: Boolean, symbol: String?) =
        de.bgghome.webtrees.deskui.Knopf(text, onClick, aktiv = aktiv, symbol = symbol?.let(Symbole::bild))
    // Der bestaetigende Knopf: mit Symbol wie ein gewoehnlicher Knopf mit Akzentrahmen (GNOME-Art), sonst der Hauptknopf des Bausatzes
    @Composable
    override fun HauptKnopf(text: String, onClick: () -> Unit, aktiv: Boolean, symbol: String?) {
        val bild = symbol?.let(Symbole::bild)
        if (bild != null && de.bgghome.webtrees.deskui.Ui.aktuell.bausatz == de.bgghome.webtrees.deskui.Bausatz.GnomeKlassisch) {
            val ui = de.bgghome.webtrees.deskui.Ui.aktuell
            de.bgghome.webtrees.deskui.Knopf(text, onClick, androidx.compose.ui.Modifier.border(2.dp, ui.farben.akzent.copy(alpha = if (aktiv) 1f else 0.3f), RoundedCornerShape(ui.masse.eckeKlein + 1.dp)).padding(1.dp), aktiv = aktiv, symbol = bild)
        } else de.bgghome.webtrees.deskui.HauptKnopf(text, onClick, aktiv = aktiv)
    }
    @Composable
    override fun KnopfInhalt(art: Int, onClick: () -> Unit, modifier: androidx.compose.ui.Modifier, aktiv: Boolean,
        innen: androidx.compose.foundation.layout.PaddingValues?, inhalt: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = when (art) {
        1 -> Button(onClick, modifier, aktiv, contentPadding = innen, content = inhalt)
        2 -> TextButton(onClick, modifier, aktiv, contentPadding = innen, content = inhalt)
        else -> OutlinedButton(onClick, modifier, aktiv, contentPadding = innen, content = inhalt)
    }
    @Composable
    override fun Textfeld(
        value: String, onValueChange: (String) -> Unit, modifier: androidx.compose.ui.Modifier, enabled: Boolean, readOnly: Boolean,
        label: (@Composable () -> Unit)?, placeholder: (@Composable () -> Unit)?, leadingIcon: (@Composable () -> Unit)?, trailingIcon: (@Composable () -> Unit)?,
        supportingText: (@Composable () -> Unit)?, isError: Boolean, visualTransformation: androidx.compose.ui.text.input.VisualTransformation,
        keyboardOptions: androidx.compose.foundation.text.KeyboardOptions, keyboardActions: androidx.compose.foundation.text.KeyboardActions,
        singleLine: Boolean, maxLines: Int, minLines: Int,
    ) = OutlinedTextField(value, onValueChange, modifier, enabled, readOnly, label = label, placeholder = placeholder, leadingIcon = leadingIcon,
        trailingIcon = trailingIcon, supportingText = supportingText, isError = isError, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        singleLine = singleLine, maxLines = maxLines, minLines = minLines, visualTransformation = visualTransformation)
    @Composable
    override fun Feld(wert: String, onWert: (String) -> Unit, modifier: androidx.compose.ui.Modifier, zeilen: Int) =
        de.bgghome.webtrees.deskui.Feld(wert, onWert, modifier, zeilen = zeilen)
    @Composable
    override fun Auswahl(text: String, onClick: () -> Unit, modifier: androidx.compose.ui.Modifier) = de.bgghome.webtrees.deskui.Auswahl(text, onClick, modifier)
    @Composable
    override fun Symbol(name: String, groesse: Int) {
        Symbole.bild(name)?.let { androidx.compose.foundation.Image(it, null, androidx.compose.ui.Modifier.size(groesse.dp)) }
    }
    @Composable
    override fun SchlichtKnopf(text: String, onClick: () -> Unit, aktiv: Boolean) = de.bgghome.webtrees.deskui.SchlichtKnopf(text, onClick, aktiv = aktiv)
}
