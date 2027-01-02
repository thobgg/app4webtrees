package de.bgghome.webtrees.deskui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Ebene 2: jedes Bedienelement genau einmal. Bausteine lesen nur Ui.aktuell; Fenster geben nur Inhalte.
// Parameter `zeige…` erzwingen einen Zustand für die Musterseite und Bildtests.

/** Text in der Schrift des Bausatzes. */
@Composable
fun UiText(text: String, modifier: Modifier = Modifier, stil: TextStyle = Ui.aktuell.schrift.text, farbe: Color = Color.Unspecified, zeilen: Int = Int.MAX_VALUE) {
    val s = if (farbe != Color.Unspecified) stil.copy(color = farbe) else stil
    BasicText(text, modifier, style = s, maxLines = zeilen, overflow = TextOverflow.Ellipsis)
}

/** Fokusrand außerhalb des Bausteins (Windows: 2 px in Textfarbe; GNOME: 1 px Akzent). */
private fun Modifier.fokusRand(an: Boolean, farbe: Color, breite: Float, ecke: Float): Modifier =
    if (!an) this else drawWithContent {
        drawContent()
        val aussen = 3f
        drawRoundRect(
            farbe, topLeft = Offset(-aussen, -aussen), size = Size(size.width + 2 * aussen, size.height + 2 * aussen),
            cornerRadius = CornerRadius(ecke + aussen), style = Stroke(breite),
        )
    }

@Composable
private fun KnopfGrund(
    stil: KnopfStil, onClick: () -> Unit, modifier: Modifier, aktiv: Boolean, zeigeZustand: Zustand?, zeigeFokus: Boolean,
    /** Welcher Knopf des Systems an seine Stelle tritt, wo das System die Bausteine zeichnet; null: immer der eigene. */
    art: KnopfArt? = null,
    inhalt: @Composable (Color) -> Unit,
) {
    val system = if (art != null && zeigeZustand == null) LocalSystemBausteine.current else null
    if (system != null && art != null) { system.Knopf(art, onClick, modifier, aktiv, inhalt); return }
    val ui = Ui.aktuell
    val quelle = remember { MutableInteractionSource() }
    val maus by quelle.collectIsHoveredAsState()
    val gedrueckt by quelle.collectIsPressedAsState()
    val fokus by quelle.collectIsFocusedAsState()
    val z = zeigeZustand ?: when {
        !aktiv -> Zustand.Gesperrt
        gedrueckt -> Zustand.Gedrueckt
        maus -> Zustand.Maus
        else -> Zustand.Normal
    }
    val a = stil.fuer(z)
    val m = stil.masse
    val form = RoundedCornerShape(m.ecke)
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    Box(
        modifier
            .fokusRand(fokus || zeigeFokus, if (gnome) ui.farben.akzent else ui.farben.text, if (gnome) 1f else 2f, m.ecke.value)
            .defaultMinSize(m.mindestBreite, m.mindestHoehe)
            .clip(form)
            .background(a.grund, form)
            .then(if (m.rahmen > 0.dp) Modifier.border(m.rahmen, a.rahmen, form) else Modifier)
            .hoverable(quelle, enabled = aktiv)
            .clickable(quelle, indication = null, enabled = aktiv, role = Role.Button, onClick = onClick)
            .padding(m.innen),
        contentAlignment = Alignment.Center,
    ) { inhalt(a.inhalt) }
}

/** Art eines Knopfs für [KnopfMitInhalt]. */
enum class KnopfArt { Normal, Haupt, Schlicht }

/**
 * Bausteine, die das System selbst zeichnet: Wo die Oberfläche mit dem Finger bedient wird (Tablet), kommen Knopf,
 * Haken und Umschalter vom System statt aus dem Bausatz – sie sehen aus und verhalten sich dort wie in jeder anderen App.
 */
interface SystemBausteine {
    @Composable fun Knopf(art: KnopfArt, onClick: () -> Unit, modifier: Modifier, aktiv: Boolean, inhalt: @Composable (Color) -> Unit)
    @Composable fun Haken(gewaehlt: Boolean, onWahl: (Boolean) -> Unit, text: String, modifier: Modifier, aktiv: Boolean)
    @Composable fun Umschalter(optionen: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: Modifier)
}

/** Gesetzt, wo das System die Bausteine zeichnet; sonst null (PC). */
val LocalSystemBausteine = androidx.compose.runtime.staticCompositionLocalOf<SystemBausteine?> { null }

/** Knopf des Bausatzes mit freiem Inhalt (Symbol und Text in eigener Anordnung); [innen] ersetzt den Innenabstand. */
@Composable
fun KnopfMitInhalt(
    art: KnopfArt, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true,
    innen: androidx.compose.foundation.layout.PaddingValues? = null, inhalt: @Composable (Color) -> Unit,
) {
    val ui = Ui.aktuell
    val stil = when (art) { KnopfArt.Normal -> ui.knopf; KnopfArt.Haupt -> ui.hauptKnopf; KnopfArt.Schlicht -> ui.schlichtKnopf }
    KnopfGrund(if (innen != null) stil.eng(innen) else stil, onClick, modifier, aktiv, null, false, if (innen == null) art else null, inhalt)
}

/** Gewöhnlicher Knopf. */
@Composable
fun Knopf(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true,
    zeigeZustand: Zustand? = null, zeigeFokus: Boolean = false,
    /** Farbiges Symbol vor dem Text. */
    symbol: androidx.compose.ui.graphics.ImageBitmap? = null,
) = KnopfGrund(Ui.aktuell.knopf.let { if (symbol != null && !Ui.aktuell.material) it.eng(androidx.compose.foundation.layout.PaddingValues(start = 8.dp, top = 4.dp, end = 12.dp, bottom = 4.dp)) else it },
    onClick, modifier, aktiv, zeigeZustand, zeigeFokus, KnopfArt.Normal) { farbe ->
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Knoepfe, die das System zeichnet, tragen kein farbiges Symbol
        if (symbol != null && !Ui.aktuell.material) Image(symbol, null, Modifier.size(22.dp), alpha = if (aktiv) 1f else 0.4f)
        UiText(text, farbe = farbe, zeilen = 1)
    }
}

/** Der eine Hauptknopf eines Fensters (Windows: Akzentfläche; GNOME: Standardknopf mit Akzentrahmen). */
@Composable
fun HauptKnopf(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true,
    zeigeZustand: Zustand? = null, zeigeFokus: Boolean = false,
) = KnopfGrund(Ui.aktuell.hauptKnopf, onClick, modifier, aktiv, zeigeZustand, zeigeFokus, KnopfArt.Haupt) { farbe ->
    UiText(text, farbe = farbe, zeilen = 1)
}

/** Knopf ohne Rahmen für Nebenaktionen (Werkzeugleisten, Fußleiste links). */
@Composable
fun SchlichtKnopf(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true,
    zeigeZustand: Zustand? = null,
) = KnopfGrund(Ui.aktuell.schlichtKnopf, onClick, modifier, aktiv, zeigeZustand, false, KnopfArt.Schlicht) { farbe ->
    UiText(text, farbe = farbe, zeilen = 1)
}

/** Eingabefeld: Beschriftung darüber, Hilfetext darunter. */
@Composable
fun Feld(
    wert: String, onWert: (String) -> Unit, modifier: Modifier = Modifier, beschriftung: String? = null,
    hilfe: String? = null, aktiv: Boolean = true, zeigeFokus: Boolean = false,
    /** Mehr als 1: mehrzeiliges Feld mit dieser Mindesthöhe in Zeilen. */
    zeilen: Int = 1,
) {
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val quelle = remember { MutableInteractionSource() }
    val fokus by quelle.collectIsFocusedAsState()
    val an = fokus || zeigeFokus
    val form = RoundedCornerShape(ui.masse.eckeKlein)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (gnome) 4.dp else 6.dp)) {
        if (beschriftung != null) UiText(beschriftung, farbe = if (aktiv) f.text else f.textGesperrt)
        BasicTextField(
            value = wert, onValueChange = onWert, enabled = aktiv, singleLine = zeilen <= 1, minLines = zeilen,
            textStyle = ui.schrift.text.copy(color = if (aktiv) f.text else f.textGesperrt),
            cursorBrush = SolidColor(f.text), interactionSource = quelle,
            decorationBox = { feld ->
                Box(
                    Modifier.fillMaxWidth()
                        .clip(form)
                        .background(if (an) f.feldGrundAktiv else f.feldGrund, form)
                        .border(if (ui.material && an) 2.dp else 1.dp, if ((gnome || ui.material) && an) f.akzent else f.feldRahmen, form)
                        .drawWithContent {
                            drawContent()
                            if (!gnome && !ui.material) {
                                val dicke = if (an) 2.dp.toPx() else 1.dp.toPx()
                                drawRect(if (an) f.akzent else f.feldUnterkante, Offset(0f, size.height - dicke), Size(size.width, dicke))
                            }
                        }
                        .heightIn(min = if (zeilen <= 1) ui.masse.ziel else 0.dp)
                        .padding(horizontal = if (gnome) 6.dp else 11.dp, vertical = if (gnome) 4.dp else 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { feld() }
            },
        )
        if (hilfe != null) UiText(hilfe, stil = ui.schrift.klein, farbe = f.textZweit)
    }
}

/** Auswahlfeld: zeigt den gewählten Wert, rechts der Pfeilknopf; [onClick] öffnet die Liste des Aufrufers. */
@Composable
fun Auswahl(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true) {
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val form = RoundedCornerShape(ui.masse.eckeKlein)
    Row(
        modifier.height(maxOf(if (gnome) 29.dp else 32.dp, ui.masse.ziel)).clip(form).background(f.feldGrund, form).border(1.dp, f.feldRahmen.copy(alpha = maxOf(f.feldRahmen.alpha, 0.3f)), form)
            .clickable(enabled = aktiv, role = Role.DropdownList, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UiText(text, Modifier.weight(1f).padding(horizontal = if (gnome) 6.dp else 11.dp), farbe = if (aktiv) f.text else f.textGesperrt, zeilen = 1)
        Box(Modifier.width(maxOf(26.dp, ui.masse.ziel)).fillMaxHeight().background(ui.knopf.fuer(if (aktiv) Zustand.Normal else Zustand.Gesperrt).grund)
            .drawWithContent { drawContent(); drawRect(f.feldRahmen.copy(alpha = maxOf(f.feldRahmen.alpha, 0.3f)), Offset(0f, 0f), Size(1f, size.height)) },
            contentAlignment = Alignment.Center) { UiText("▾", farbe = if (aktiv) f.text else f.textGesperrt) }
    }
}

/** Auswahlfeld zum Hineintippen: links der Text, rechts der Pfeilknopf; [onPfeil] öffnet die Liste des Aufrufers. */
@Composable
fun AuswahlFeld(wert: String, onWert: (String) -> Unit, onPfeil: () -> Unit, modifier: Modifier = Modifier, platzhalter: String = "") {
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val form = RoundedCornerShape(ui.masse.eckeKlein)
    val quelle = remember { MutableInteractionSource() }
    val fokus by quelle.collectIsFocusedAsState()
    val rahmen = f.feldRahmen.copy(alpha = maxOf(f.feldRahmen.alpha, 0.3f))
    Row(
        modifier.height(maxOf(if (gnome) 29.dp else 32.dp, ui.masse.ziel)).clip(form).background(if (fokus) f.feldGrundAktiv else f.feldGrund, form)
            .border(1.dp, if (fokus) f.akzent else rahmen, form),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = wert, onValueChange = onWert, singleLine = true, textStyle = ui.schrift.text.copy(color = f.text),
            cursorBrush = SolidColor(f.text), interactionSource = quelle,
            modifier = Modifier.weight(1f).padding(horizontal = if (gnome) 6.dp else 11.dp),
            decorationBox = { feld -> Box { if (wert.isEmpty() && platzhalter.isNotEmpty()) UiText(platzhalter, farbe = f.textZweit, zeilen = 1); feld() } },
        )
        Box(Modifier.width(maxOf(26.dp, ui.masse.ziel)).fillMaxHeight().background(ui.knopf.fuer(Zustand.Normal).grund)
            .drawWithContent { drawContent(); drawRect(rahmen, Offset(0f, 0f), Size(1f, size.height)) }
            .focusProperties { canFocus = false }.clickable(role = Role.DropdownList, onClick = onPfeil),
            contentAlignment = Alignment.Center) { UiText("▾", farbe = f.text) }
    }
}

/** Kontrollkästchen mit Text. */
@Composable
fun Haken(gewaehlt: Boolean, onWahl: (Boolean) -> Unit, text: String, modifier: Modifier = Modifier, aktiv: Boolean = true) {
    LocalSystemBausteine.current?.let { it.Haken(gewaehlt, onWahl, text, modifier, aktiv); return }
    val ui = Ui.aktuell
    val f = ui.farben
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    val g = ui.masse.hakenGroesse
    Row(
        modifier.heightIn(min = ui.masse.ziel).clickable(enabled = aktiv, role = Role.Checkbox) { onWahl(!gewaehlt) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val voll = gewaehlt && !gnome
        val form = RoundedCornerShape(if (gnome) 2.dp else 4.dp)
        Box(
            Modifier.size(g).clip(form)
                .background(if (voll) f.akzent else f.hakenGrund, form)
                .then(if (voll) Modifier else Modifier.border(1.dp, f.hakenRahmen, form)),
            contentAlignment = Alignment.Center,
        ) {
            if (gewaehlt) Canvas(Modifier.size(g * 0.6f)) {
                val p = Path().apply {
                    moveTo(size.width * 0.05f, size.height * 0.55f)
                    lineTo(size.width * 0.4f, size.height * 0.88f)
                    lineTo(size.width * 0.95f, size.height * 0.15f)
                }
                drawPath(p, if (gnome) f.text else f.aufAkzent, style = Stroke(width = 1.6.dp.toPx()))
            }
        }
        UiText(text, farbe = if (aktiv) f.text else f.textGesperrt)
    }
}

/**
 * Reiterleiste als Karteireiter in beiden Bausätzen – deutlich erkennbar für wenig IT-geübte Nutzer
 * (auch unter Windows statt der zurückhaltenden Auswahlleiste).
 * Gewählter Reiter hell mit Akzentstrich oben und kräftiger Schrift, übrige abgesetzt; [symbole] optional je Reiter.
 */
@Composable
fun Reiter(
    titel: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: Modifier = Modifier,
    symbole: List<ImageVector?> = emptyList(),
    /** Farbige Symbole je Reiter; haben Vorrang vor [symbole]. */
    bilder: List<androidx.compose.ui.graphics.ImageBitmap?> = emptyList(),
) {
    val ui = Ui.aktuell
    val f = ui.farben
    val windows = ui.bausatz == Bausatz.Windows11
    val ecke = if (windows) 4.dp else 3.dp
    val hell = if (windows) f.feldGrundAktiv else f.flaeche
    val abgesetzt = if (windows) f.fenster.schattiert(if (ui.dunkel) 1.25f else 0.93f) else f.fenster.schattiert(0.9f)
    if (ui.material) {
        // Material: flache Reiter, der gewählte in Akzentfarbe mit Strich darunter
        Row(modifier, verticalAlignment = Alignment.Bottom) {
            titel.forEachIndexed { i, t ->
                val an = i == gewaehlt
                Row(
                    Modifier.height(maxOf(48.dp, ui.masse.ziel)).clickable(role = Role.Tab) { onWahl(i) }
                        .drawWithContent {
                            drawContent()
                            if (an) drawRect(f.akzent, Offset(12.dp.toPx(), size.height - 3.dp.toPx()), Size(size.width - 24.dp.toPx(), 3.dp.toPx()))
                        }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UiText(t, stil = ui.schrift.betont, farbe = if (an) f.akzent else f.textZweit, zeilen = 1)
                }
            }
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        titel.forEachIndexed { i, t ->
            val quelle = remember { MutableInteractionSource() }
            val maus by quelle.collectIsHoveredAsState()
            val an = i == gewaehlt
            val form = RoundedCornerShape(topStart = ecke, topEnd = ecke)
            Row(
                Modifier.height(if (ui.finger) ui.masse.ziel - (if (an) 0.dp else 3.dp) else if (an) 32.dp else 29.dp)
                    .clip(form)
                    // gewaehlt: hell; die uebrigen plastisch wie Knoepfe (Verlauf), beim Ueberfahren heller
                    .background(
                        if (an) SolidColor(hell) else androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to mischen(abgesetzt, hell, if (maus) 0.85f else 0.6f), 1f to mischen(abgesetzt, hell, if (maus) 0.4f else 0f)), form)
                    .border(1.dp, f.flaecheRahmen.copy(alpha = maxOf(f.flaecheRahmen.alpha, 0.25f)), form)
                    .drawWithContent {
                        drawContent()
                        if (an) drawRect(f.akzent, Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), 3.dp.toPx()))
                    }
                    .hoverable(quelle)
                    .clickable(quelle, indication = null, role = Role.Tab) { onWahl(i) }
                    .padding(horizontal = if (ui.finger) 12.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val bild = bilder.getOrNull(i)
                if (bild != null) Image(bild, null, Modifier.size(18.dp))
                else symbole.getOrNull(i)?.let { s ->
                    Image(rememberVectorPainter(s), null, Modifier.size(15.dp), colorFilter = ColorFilter.tint(if (an) f.akzent else f.text))
                }
                UiText(t, stil = if (an) ui.schrift.betont else ui.schrift.text, farbe = f.text, zeilen = 1)
            }
        }
    }
}

/** Ein einzelner Karteireiter mit freiem Inhalt - für Leisten, die ihre Reiter selbst aufbauen; Aussehen wie [Reiter]. */
@Composable
fun EinzelReiter(gewaehlt: Boolean, onWahl: () -> Unit, modifier: Modifier = Modifier, inhalt: @Composable () -> Unit) {
    val ui = Ui.aktuell
    val f = ui.farben
    val windows = ui.bausatz == Bausatz.Windows11
    val ecke = if (windows) 4.dp else 3.dp
    val hell = if (windows) f.feldGrundAktiv else f.flaeche
    val abgesetzt = if (windows) f.fenster.schattiert(if (ui.dunkel) 1.25f else 0.93f) else f.fenster.schattiert(0.9f)
    val quelle = remember { MutableInteractionSource() }
    val maus by quelle.collectIsHoveredAsState()
    val form = RoundedCornerShape(topStart = ecke, topEnd = ecke)
    Row(
        modifier.height(if (ui.finger) ui.masse.ziel - (if (gewaehlt) 0.dp else 3.dp) else if (gewaehlt) 32.dp else 29.dp).clip(form)
            .background(
                if (gewaehlt) SolidColor(hell) else androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to mischen(abgesetzt, hell, if (maus) 0.85f else 0.6f), 1f to mischen(abgesetzt, hell, if (maus) 0.4f else 0f)), form)
            .border(1.dp, f.flaecheRahmen.copy(alpha = maxOf(f.flaecheRahmen.alpha, 0.25f)), form)
            .drawWithContent {
                drawContent()
                if (gewaehlt) drawRect(f.akzent, Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), 3.dp.toPx()))
            }
            .hoverable(quelle).clickable(quelle, indication = null, role = Role.Tab, onClick = onWahl)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) { inhalt() }
}

/** Abschnittsüberschrift, kräftig hinterlegt. */
@Composable
fun Abschnitt(text: String, modifier: Modifier = Modifier) {
    val ui = Ui.aktuell
    if (ui.material) {
        // Material: Überschrift in Akzentfarbe, ohne Balken
        UiText(text, modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), stil = ui.schrift.betont, farbe = ui.farben.akzent)
        return
    }
    Box(
        // leichter Verlauf statt einer flachen dunklen Fläche - passt zu den plastischen Kästen
        modifier.fillMaxWidth().clip(RoundedCornerShape(ui.masse.eckeKlein + 2.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to mischen(ui.farben.akzent, if (ui.dunkel) Color.Black else Color.White, 0.28f), 1f to ui.farben.akzent))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) { UiText(text, stil = ui.schrift.betont, farbe = ui.farben.aufAkzent) }
}

/** Fläche für Inhalte (Karte, Liste, Tabelle). */
@Composable
fun Flaeche(modifier: Modifier = Modifier, inhalt: @Composable () -> Unit) {
    val ui = Ui.aktuell
    val form = RoundedCornerShape(ui.masse.eckeGross)
    Box(modifier.clip(form).background(ui.farben.flaeche, form).border(1.dp, ui.farben.flaecheRahmen, form)) { inhalt() }
}

/** Tabellenkopf, grau; Zellen mit [KopfZelle]. */
@Composable
fun TabellenKopf(modifier: Modifier = Modifier, inhalt: @Composable RowScope.() -> Unit) {
    val ui = Ui.aktuell
    if (ui.bausatz == Bausatz.Windows11)
        Row(modifier.fillMaxWidth().height(maxOf(32.dp, ui.masse.ziel)).background(ui.farben.auswahlSanft).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, content = inhalt)
    else Row(modifier.fillMaxWidth().height(maxOf(24.dp, ui.masse.ziel)), verticalAlignment = Alignment.CenterVertically, content = inhalt)
}

private fun RowScope.spalte(gewicht: Float?, breite: Dp?): Modifier = when {
    gewicht != null -> Modifier.weight(gewicht)
    breite != null -> Modifier.width(breite)
    else -> Modifier
}

/** Spaltenkopf: Breite über [gewicht] oder feste [breite]; mit [onClick] sortierbar; [inhalt] ersetzt den Text (Symbol). */
@Composable
fun RowScope.KopfZelle(
    text: String, gewicht: Float? = null, breite: Dp? = null, onClick: (() -> Unit)? = null,
    inhalt: (@Composable () -> Unit)? = null,
) {
    val ui = Ui.aktuell
    val f = ui.farben
    val klick = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    if (ui.bausatz == Bausatz.Windows11) {
        Box(spalte(gewicht, breite).fillMaxHeight().then(klick).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
            inhalt?.invoke() ?: UiText(text, stil = ui.schrift.klein.copy(fontWeight = ui.schrift.betont.fontWeight), farbe = f.textZweit, zeilen = 1)
        }
    } else {
        // Spaltenköpfe als Schaltflächen im Gummy-Verlauf, eckig
        Box(
            spalte(gewicht, breite).fillMaxHeight().background(ui.knopf.fuer(Zustand.Normal).grund)
                .drawWithContent {
                    drawContent()
                    drawRect(f.flaecheRahmen, Offset(size.width - 1f, 0f), Size(1f, size.height))
                    drawRect(f.flaecheRahmen, Offset(0f, size.height - 1f), Size(size.width, 1f))
                }.then(klick).padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) { inhalt?.invoke() ?: UiText(text, zeilen = 1) }
    }
}

/** Ob die umgebende Tabellenzeile gewählt ist – Zellen färben sich danach. */
val LocalZeileGewaehlt = compositionLocalOf { false }

/**
 * Tabellenzeile in beiden Bausätzen gleich deutlich: jede zweite Zeile gestreift,
 * gewählte Zeile voll in Akzentfarbe mit heller Schrift, feine senkrechte Spaltenlinien (in [Zelle]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabellenZeile(
    gewaehlt: Boolean, nummer: Int, modifier: Modifier = Modifier, onClick: () -> Unit = {}, onDoppel: (() -> Unit)? = null,
    inhalt: @Composable RowScope.() -> Unit,
) {
    val ui = Ui.aktuell
    val f = ui.farben
    val quelle = remember { MutableInteractionSource() }
    val maus by quelle.collectIsHoveredAsState()
    // Mit dem Finger wirkt der Tipp sofort: ein Doppeltipp hielte jeden Tipp um die Wartezeit auf; was er täte, bietet der Aufrufer sichtbar an
    val klick = Modifier.hoverable(quelle).combinedClickable(quelle, indication = null, onClick = onClick, onDoubleClick = if (ui.finger) null else onDoppel)
    val windows = ui.bausatz == Bausatz.Windows11
    // Windows kennt keine Streifenfarbe; leicht in Akzent getönt, GNOME wie Clearlooks (base × 0,95)
    val streifen = if (windows) f.akzent.copy(alpha = 0.07f) else f.streifen
    CompositionLocalProvider(LocalZeileGewaehlt provides gewaehlt) {
        Row(
            // Intrinsische Höhe, damit die Spaltenlinien der Zellen über die ganze Zeile reichen
            modifier.fillMaxWidth().heightIn(min = maxOf(if (windows) 26.dp else 24.dp, ui.masse.ziel)).height(IntrinsicSize.Min)
                .background(when {
                    gewaehlt -> f.akzent
                    maus -> f.akzent.copy(alpha = 0.14f)
                    nummer % 2 == 1 -> streifen
                    else -> Color.Transparent
                })
                .then(klick).padding(horizontal = if (windows) 6.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically, content = inhalt,
        )
    }
}

/** Farbe der senkrechten Spaltenlinien. */
@Composable
private fun spaltenLinie(): Color {
    val f = Ui.aktuell.farben
    return if (LocalZeileGewaehlt.current) f.aufAkzent.copy(alpha = 0.3f) else f.text.copy(alpha = 0.12f)
}

/** Senkrechte Linie am rechten Rand einer Zelle (über die volle Zeilenhöhe). */
@Composable
fun Modifier.spaltenRand(): Modifier {
    val farbe = spaltenLinie()
    return fillMaxHeight().drawWithContent {
        drawContent()
        drawRect(farbe, Offset(size.width - 1f, 0f), Size(1f, size.height))
    }
}

/** Zelle einer [TabellenZeile]; [zweit] = zweitrangiger Text. */
@Composable
fun RowScope.Zelle(text: String, gewicht: Float? = null, breite: Dp? = null, zweit: Boolean = false, zeilen: Int = 1) {
    Box(spalte(gewicht, breite).spaltenRand().padding(horizontal = 6.dp, vertical = 3.dp), contentAlignment = Alignment.CenterStart) {
        UiText(text, farbe = zellFarbe(zweit), zeilen = zeilen)
    }
}

/** Schriftfarbe in einer Tabellenzeile (auf voller Auswahl hell). */
@Composable
fun zellFarbe(zweit: Boolean = false): Color {
    val ui = Ui.aktuell
    return when {
        LocalZeileGewaehlt.current -> ui.farben.aufAkzent
        zweit -> ui.farben.textZweit
        else -> ui.farben.text
    }
}

/** Akzentfarbe für Zeichen in Tabellenzellen (✓), auf voller Auswahl hell. */
@Composable
fun zellAkzent(): Color {
    val ui = Ui.aktuell
    return if (LocalZeileGewaehlt.current) ui.farben.aufAkzent else ui.farben.akzent
}

/** Knopf nur mit Symbol (Blättern, Werkzeuge); [beschreibung] für Bildschirmleser; [innen] für enge Werkzeugleisten. */
@Composable
fun SymbolKnopf(
    beschreibung: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true,
    innen: androidx.compose.foundation.layout.PaddingValues? = null,
    /** Mit Rahmen wie ein gewöhnlicher Knopf (kleine Regler), sonst flach. */
    rahmen: Boolean = false,
    inhalt: @Composable (Color) -> Unit,
) = KnopfGrund((if (rahmen) Ui.aktuell.knopf else Ui.aktuell.schlichtKnopf).let { if (innen != null) it.eng(innen) else it }, onClick,
    modifier.semantics { contentDescription = beschreibung }, aktiv, null, false, null, inhalt)

/** Umschalter zwischen wenigen Möglichkeiten (Windows: Segmente; GNOME: gedrückte Knöpfe). */
@Composable
fun Umschalter(optionen: List<String>, gewaehlt: Int, onWahl: (Int) -> Unit, modifier: Modifier = Modifier) {
    LocalSystemBausteine.current?.let { it.Umschalter(optionen, gewaehlt, onWahl, modifier); return }
    val ui = Ui.aktuell
    val f = ui.farben
    if (ui.bausatz == Bausatz.Windows11) {
        val form = RoundedCornerShape(4.dp)
        Row(modifier.clip(form).background(f.hakenGrund, form).border(1.dp, f.flaecheRahmen, form).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            optionen.forEachIndexed { i, t ->
                val an = i == gewaehlt
                Box(
                    Modifier.clip(form)
                        .background(if (an) ui.knopf.fuer(Zustand.Normal).grund else androidx.compose.ui.graphics.SolidColor(Color.Transparent), form)
                        .then(if (an) Modifier.border(1.dp, f.feldRahmen, form) else Modifier)
                        .clickable(role = Role.RadioButton) { onWahl(i) }
                        .heightIn(min = if (ui.finger) ui.masse.ziel - 6.dp else 0.dp)
                        .padding(horizontal = if (ui.finger) 14.dp else 10.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) { UiText(t, stil = if (an) ui.schrift.betont else ui.schrift.text, farbe = if (an) f.text else f.textZweit) }
            }
        }
    } else {
        Row(modifier) {
            optionen.forEachIndexed { i, t ->
                KnopfGrund(ui.knopf, { onWahl(i) }, Modifier, true, if (i == gewaehlt) Zustand.Gedrueckt else null, false) { farbe ->
                    UiText(t, farbe = farbe, zeilen = 1)
                }
            }
        }
    }
}

/**
 * Knopfleiste eines Dialogs. Reihenfolge je Bausatz:
 * Windows (WinUI ContentDialog): rechts Haupt – weitere – Abbrechen.
 * GNOME (HIG 2.x 3.4.2): Hilfe links; rechts weitere – Abbrechen – Haupt.
 */
@Composable
fun Dialogleiste(
    haupt: String, onHaupt: () -> Unit, abbrechen: String, onAbbrechen: () -> Unit, modifier: Modifier = Modifier,
    weitere: List<Pair<String, () -> Unit>> = emptyList(), hilfe: Pair<String, () -> Unit>? = null, hauptAktiv: Boolean = true,
    rand: Dp? = null,
    /** Nebenaktionen links (schlichte Knöpfe, Blättern). */
    links: @Composable RowScope.() -> Unit = {},
) {
    val ui = Ui.aktuell
    val m = ui.masse
    val gnome = ui.bausatz == Bausatz.GnomeKlassisch
    Row(
        modifier.fillMaxWidth()
            .then(if (gnome) Modifier else Modifier.background(ui.farben.fenster))
            .padding(rand ?: m.dialogRand),
        horizontalArrangement = Arrangement.spacedBy(m.knopfAbstand), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hilfe != null) Knopf(hilfe.first, hilfe.second)
        links()
        Spacer(Modifier.weight(1f))
        if (gnome || ui.material) {
            weitere.forEach { (t, a) -> Knopf(t, a) }
            Knopf(abbrechen, onAbbrechen)
            HauptKnopf(haupt, onHaupt, aktiv = hauptAktiv)
        } else {
            HauptKnopf(haupt, onHaupt, aktiv = hauptAktiv)
            weitere.forEach { (t, a) -> Knopf(t, a) }
            Knopf(abbrechen, onAbbrechen)
        }
    }
}

/** Waagerechter Trenner. */
@Composable
fun Trenner(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ui.aktuell.farben.trenner))
}

/** Feste Breite als Abstand. */
@Composable
fun Abstand(breite: androidx.compose.ui.unit.Dp) = Spacer(Modifier.width(breite))
