package de.bgghome.webtrees.deskui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Die beiden Bausätze: gleiche Bausteine, eigene Werte und Formen. */
enum class Bausatz { Windows11, GnomeKlassisch }

/** Zustand eines Bedienelements; Fokus wird zusätzlich als Rand gezeichnet. */
enum class Zustand { Normal, Maus, Gedrueckt, Gesperrt }

/** Ebene 1: Farben eines Bausatzes. Fenster und Bausteine lesen nur diese Namen. */
@Immutable
class Farben(
    val fenster: Color,
    val flaeche: Color,
    val flaecheRahmen: Color,
    val text: Color,
    val textZweit: Color,
    val textGesperrt: Color,
    val trenner: Color,
    val akzent: Color,
    val aufAkzent: Color,
    /** Hintergrund einer gewählten Zeile, wenn sie nicht voll in Akzent steht (Windows). */
    val auswahlSanft: Color,
    val fehler: Color,
    val abdunkeln: Color,
    val streifen: Color,
    val feldGrund: Color,
    val feldGrundAktiv: Color,
    val feldRahmen: Color,
    val feldUnterkante: Color,
    val hakenGrund: Color,
    val hakenRahmen: Color,
    val schlichtMaus: Color,
)

/** Ebene 1: Maße eines Bausatzes. */
@Immutable
class Masse(
    val eckeKlein: Dp,
    val eckeGross: Dp,
    val knopfAbstand: Dp,
    val dialogRand: Dp,
    val hakenGroesse: Dp,
    /** Kleinste Höhe und Breite dessen, was man antippt; 0 am PC, wo die Maus trifft. */
    val ziel: Dp = 0.dp,
)

/** Ebene 1: Schriften eines Bausatzes. */
@Immutable
class Schrift(val text: TextStyle, val klein: TextStyle, val titel: TextStyle, val betont: TextStyle)

/** Fläche, Inhalt und Rahmen eines Bausteins in einem Zustand. */
@Immutable
class Anstrich(val grund: Brush, val inhalt: Color, val rahmen: Brush)

/** Maße eines Knopfs. */
@Immutable
class KnopfMasse(val ecke: Dp, val innen: PaddingValues, val mindestBreite: Dp, val mindestHoehe: Dp, val rahmen: Dp)

/** Stil eines Knopfs: Anstrich je Zustand und Maße. */
@Immutable
class KnopfStil(private val anstriche: Map<Zustand, Anstrich>, val masse: KnopfMasse, val fett: Boolean = false, private val ziel: Dp = 0.dp) {
    fun fuer(z: Zustand): Anstrich = anstriche.getValue(z)
    /** Derselbe Anstrich mit anderem Innenabstand und ohne Mindestmaße (Werkzeugleisten); für den Finger bleibt die Zielgröße. */
    fun eng(innen: PaddingValues): KnopfStil =
        KnopfStil(anstriche, KnopfMasse(masse.ecke, innen, ziel, ziel, masse.rahmen), fett, ziel)
    /** Derselbe Knopf, mindestens [ziel] hoch und breit. */
    fun mitZiel(ziel: Dp): KnopfStil =
        KnopfStil(anstriche, KnopfMasse(masse.ecke, masse.innen, maxOf(masse.mindestBreite, ziel), maxOf(masse.mindestHoehe, ziel), masse.rahmen), fett, ziel)
}

/** Alles, was ein Baustein über den aktiven Bausatz wissen muss. */
@Immutable
class DeskUi(
    val bausatz: Bausatz,
    val dunkel: Boolean,
    val farben: Farben,
    val masse: Masse,
    val schrift: Schrift,
    val knopf: KnopfStil,
    val hauptKnopf: KnopfStil,
    val schlichtKnopf: KnopfStil,
    /** Formen und Farben nach Material (Tablet); was der Bausatz dort selbst zeichnet, folgt sonst [Bausatz.Windows11]. */
    val material: Boolean = false,
) {
    /** Ob mit dem Finger bedient wird: Ziele in Fingergröße, kein Doppelklick als einziger Weg. */
    val finger: Boolean get() = masse.ziel > 0.dp

    /** Derselbe Bausatz für den Finger: alles, was man antippt, ist mindestens [FINGERZIEL] groß. */
    private fun fuerFinger(): DeskUi = DeskUi(
        bausatz, dunkel, farben,
        Masse(masse.eckeKlein, masse.eckeGross, masse.knopfAbstand, masse.dialogRand, maxOf(masse.hakenGroesse, 24.dp), FINGERZIEL),
        schrift, knopf.mitZiel(FINGERZIEL), hauptKnopf.mitZiel(FINGERZIEL), schlichtKnopf.mitZiel(FINGERZIEL), material,
    )

    companion object {
        fun von(bausatz: Bausatz, dunkel: Boolean, akzent: Color = Petrol, finger: Boolean = false, material: Boolean = false): DeskUi = when {
            material -> material(akzent, dunkel)
            bausatz == Bausatz.Windows11 -> windows11(dunkel, akzent)
            else -> gnomeKlassisch(dunkel, akzent)
        }.let { if (finger) it.fuerFinger() else it }
    }
}

/** Zielgröße für den Finger: Android, „Touch targets are at least 48dp“ (Adaptive app quality, Tier 2). */
val FINGERZIEL = 48.dp

/** Die einzige Akzentfarbe. */
val Petrol = Color(0xFF1F6F78)

/** Petrol für dunkle Flächen, mit schwarzer Schrift darauf (Kontrast über 7:1). */
val PetrolHell = Color(0xFF6FB7BF)

private fun ein(c: Color) = Brush.verticalGradient(listOf(c, c))

// ── Windows 11 ────────────────────────────────────────────────────────────────────────────────────
// Werte aus dem WinUI-Quellcode (github.com/microsoft/microsoft-ui-xaml, controls/dev/CommonStyles,
// MIT): Common_themeresources_any.xaml (Light/Default), Button_themeresources.xaml, ContentDialog_….
// Ecken: Microsoft Learn „Corner radius“ (Bedienelement 4, Overlay 8). Schrift: „Typography“ 14/20.

private fun windows11(dunkel: Boolean, akzentHell: Color): DeskUi {
    val akzent = if (dunkel) PetrolHell else akzentHell
    val f = if (!dunkel) Farben(
        fenster = Color(0xFFF3F3F3),             // SolidBackgroundFillColorBase
        flaeche = Color(0xB3FFFFFF),             // CardBackgroundFillColorDefault
        flaecheRahmen = Color(0x0F000000),       // CardStrokeColorDefault
        text = Color(0xE4000000),                // TextFillColorPrimary
        textZweit = Color(0xC4000000),           // dunkler als TextFillColorSecondary (0x9E): Lesbarkeit für Ältere
        textGesperrt = Color(0x5C000000),        // TextFillColorDisabled
        trenner = Color(0x0F000000),             // DividerStrokeColorDefault
        akzent = akzent,
        aufAkzent = Color.White,                 // TextOnAccentFillColorPrimary
        auswahlSanft = Color(0x09000000),        // SubtleFillColorSecondary
        fehler = Color(0xFFC42B1C),              // SystemFillColorCritical
        abdunkeln = Color(0x4D000000),           // SmokeFillColorDefault
        streifen = Color(0x06000000),            // SubtleFillColorTertiary
        feldGrund = Color(0xB3FFFFFF),           // ControlFillColorDefault
        feldGrundAktiv = Color.White,            // ControlFillColorInputActive
        feldRahmen = Color(0x80000000),          // viel kraeftiger als ControlStrokeColorDefault (0F): Felder muessen auf Weiss und Creme erkennbar sein
        feldUnterkante = Color(0x72000000),      // ControlStrongStrokeColorDefault
        hakenGrund = Color(0x06000000),          // ControlAltFillColorSecondary
        hakenRahmen = Color(0x72000000),         // ControlStrongStrokeColorDefault
        schlichtMaus = Color(0x09000000),        // SubtleFillColorSecondary
    ) else Farben(
        fenster = Color(0xFF202020),
        flaeche = Color(0x0DFFFFFF),
        flaecheRahmen = Color(0x19000000),
        text = Color.White,
        textZweit = Color(0xE0FFFFFF),
        textGesperrt = Color(0x5DFFFFFF),
        trenner = Color(0x15FFFFFF),
        akzent = akzent,
        aufAkzent = Color.Black,
        auswahlSanft = Color(0x0FFFFFFF),
        fehler = Color(0xFFFF99A4),
        abdunkeln = Color(0x4D000000),
        streifen = Color(0x0AFFFFFF),
        feldGrund = Color(0x0FFFFFFF),
        feldGrundAktiv = Color(0xB31E1E1E),
        feldRahmen = Color(0x12FFFFFF),
        feldUnterkante = Color(0x8BFFFFFF),
        hakenGrund = Color(0x19000000),
        hakenRahmen = Color(0x8BFFFFFF),
        schlichtMaus = Color(0x0FFFFFFF),
    )
    // ControlFillColorDefault / Secondary / Tertiary / Disabled für normal / Maus / gedrückt / gesperrt
    // Hell: deckend weiss statt halb durchsichtig, damit der Knopf auch auf cremefarbenem Grund als Flaeche steht
    val knopfGrund = if (!dunkel) listOf(Color(0xFFFFFFFF), Color(0xFFF3F6F6), Color(0xFFE9EEEE), Color(0x4DF9F9F9))
    else listOf(Color(0x0FFFFFFF), Color(0x15FFFFFF), Color(0x08FFFFFF), Color(0x0BFFFFFF))
    // ControlElevationBorderBrush: unten etwas kräftiger (angenähert als Verlauf)
    // Hell deutlich kraeftiger als die Vorgabe (0F/29): ein Knopf muss als Knopf zu erkennen sein
    val rahmenOben = if (!dunkel) Color(0x80000000) else Color(0x18FFFFFF)
    val rahmenUnten = if (!dunkel) Color(0xA6000000) else Color(0x12FFFFFF)
    val erhaben = Brush.verticalGradient(0f to rahmenOben, 0.9f to rahmenOben, 1f to rahmenUnten)
    val masse = KnopfMasse(4.dp, PaddingValues(11.dp, 5.dp, 11.dp, 6.dp), 96.dp, 32.dp, 1.dp) // ButtonPadding 11,5,11,6
    val knopf = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(knopfGrund[0]), f.text, erhaben),
            Zustand.Maus to Anstrich(ein(knopfGrund[1]), f.text, erhaben),
            Zustand.Gedrueckt to Anstrich(ein(knopfGrund[2]), f.textZweit, ein(f.feldRahmen)),
            Zustand.Gesperrt to Anstrich(ein(knopfGrund[3]), f.textGesperrt, ein(f.feldRahmen)),
        ), masse,
    )
    // AccentFillColorDefault / Secondary (90 %) / Tertiary (80 %)
    val haupt = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(akzent), f.aufAkzent, ein(akzent)),
            Zustand.Maus to Anstrich(ein(akzent.copy(alpha = 0.9f)), f.aufAkzent, ein(akzent.copy(alpha = 0.9f))),
            Zustand.Gedrueckt to Anstrich(ein(akzent.copy(alpha = 0.8f)), f.aufAkzent.copy(alpha = 0.78f), ein(akzent.copy(alpha = 0.8f))),
            Zustand.Gesperrt to Anstrich(ein(f.textGesperrt.copy(alpha = 0.22f)), f.textGesperrt, ein(Color.Transparent)),
        ), masse,
    )
    val schlicht = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(Color.Transparent), f.text, ein(Color.Transparent)),
            Zustand.Maus to Anstrich(ein(f.schlichtMaus), f.text, ein(Color.Transparent)),
            Zustand.Gedrueckt to Anstrich(ein(f.streifen), f.textZweit, ein(Color.Transparent)),
            Zustand.Gesperrt to Anstrich(ein(Color.Transparent), f.textGesperrt, ein(Color.Transparent)),
        ), KnopfMasse(4.dp, PaddingValues(11.dp, 5.dp, 11.dp, 6.dp), 0.dp, 32.dp, 0.dp),
    )
    val familie = Systemschrift.windows
    val text = TextStyle(fontFamily = familie, fontSize = 14.sp, lineHeight = 20.sp, color = f.text)
    val schrift = Schrift(
        text = text,
        klein = text.copy(fontSize = 12.sp, lineHeight = 16.sp),
        titel = text.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        betont = text.copy(fontWeight = FontWeight.SemiBold),
    )
    return DeskUi(Bausatz.Windows11, dunkel, f, Masse(4.dp, 8.dp, 8.dp, 24.dp, 20.dp), schrift, knopf, haupt, schlicht)
}

// ── Material (Tablet) ─────────────────────────────────────────────────────────────────────────────
// Für das, was der Bausatz am Tablet selbst zeichnet (Felder, Reiter, Tabellen); Knopf, Haken und Umschalter zeichnet
// dort das System (SystemBausteine). Farben: das helle Schema der einfachen Ansicht von wtAnd. Formen und Maße nach
// den Werten von Material 3: Textfeld mit Ecke 4 und Rahmen 1, Karte 12, Reiter 48 hoch mit Strich 3;
// Schrift Body medium 14/20, Title large 22/28.

private fun material(akzentHell: Color, dunkel: Boolean): DeskUi {
    // Dunkel: die Werte des dunklen Farbschemas der App (Grund, Fläche, Schrift, Umriss), Akzent aufgehellt
    val akzent = if (dunkel) Color(0xFF7FD0DA) else akzentHell
    val umriss = if (dunkel) Color(0xFF7D8887) else Color(0xFF7A8584)
    val grund = if (dunkel) Color(0xFF181D1D) else Color.White
    val f = if (dunkel) Farben(
        fenster = Color(0xFF101414), flaeche = grund, flaecheRahmen = Color(0xFF333B3B),
        text = Color(0xFFDFE3E3), textZweit = Color(0xFFAEB8B7), textGesperrt = Color(0x61DFE3E3),
        trenner = Color(0xFF333B3B), akzent = akzent, aufAkzent = Color(0xFF00363C),
        auswahlSanft = Color(0xFF2C4346), fehler = Color(0xFFF2B8B5), abdunkeln = Color(0x99000000),
        streifen = akzent.copy(alpha = 0.05f), feldGrund = grund, feldGrundAktiv = grund,
        feldRahmen = umriss, feldUnterkante = umriss, hakenGrund = Color.Transparent, hakenRahmen = Color(0xFFAEB8B7),
        schlichtMaus = akzent.copy(alpha = 0.08f),
    ) else Farben(
        fenster = Color(0xFFFDF6E3), flaeche = Color.White, flaecheRahmen = Color(0xFFE1E5E4),
        text = Color(0xFF24302F), textZweit = Color(0xFF4B5655), textGesperrt = Color(0x6124302F),
        trenner = Color(0xFFE1E5E4), akzent = akzent, aufAkzent = Color.White,
        auswahlSanft = Color(0xFFDCEBEC), fehler = Color(0xFFB3261E), abdunkeln = Color(0x52000000),
        streifen = akzent.copy(alpha = 0.04f), feldGrund = Color.White, feldGrundAktiv = Color.White,
        feldRahmen = umriss, feldUnterkante = umriss, hakenGrund = Color.Transparent, hakenRahmen = Color(0xFF5B6665),
        schlichtMaus = akzent.copy(alpha = 0.08f),
    )
    val klar = ein(Color.Transparent)
    val masse = KnopfMasse(24.dp, PaddingValues(24.dp, 10.dp, 24.dp, 10.dp), 64.dp, 40.dp, 1.dp)
    val knopf = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(grund), akzent, ein(umriss)),
            Zustand.Maus to Anstrich(ein(mischen(grund, akzent, 0.08f)), akzent, ein(umriss)),
            Zustand.Gedrueckt to Anstrich(ein(mischen(grund, akzent, 0.14f)), akzent, ein(umriss)),
            Zustand.Gesperrt to Anstrich(klar, f.textGesperrt, ein(f.text.copy(alpha = 0.12f))),
        ), masse,
    )
    val haupt = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(akzent), f.aufAkzent, ein(akzent)),
            Zustand.Maus to Anstrich(ein(mischen(akzent, if (dunkel) Color.Black else Color.White, 0.08f)), f.aufAkzent, ein(akzent)),
            Zustand.Gedrueckt to Anstrich(ein(mischen(akzent, if (dunkel) Color.Black else Color.White, 0.14f)), f.aufAkzent, ein(akzent)),
            Zustand.Gesperrt to Anstrich(ein(f.text.copy(alpha = 0.12f)), f.textGesperrt, klar),
        ), masse,
    )
    val schlicht = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(klar, akzent, klar),
            Zustand.Maus to Anstrich(ein(f.schlichtMaus), akzent, klar),
            Zustand.Gedrueckt to Anstrich(ein(akzent.copy(alpha = 0.14f)), akzent, klar),
            Zustand.Gesperrt to Anstrich(klar, f.textGesperrt, klar),
        ), KnopfMasse(24.dp, PaddingValues(12.dp, 10.dp, 12.dp, 10.dp), 0.dp, 40.dp, 0.dp),
    )
    val text = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp, lineHeight = 20.sp, color = f.text)
    val schrift = Schrift(
        text = text,
        klein = text.copy(fontSize = 12.sp, lineHeight = 16.sp),
        titel = text.copy(fontSize = 22.sp, lineHeight = 28.sp),
        betont = text.copy(fontWeight = FontWeight.Medium),
    )
    return DeskUi(Bausatz.Windows11, dunkel, f, Masse(4.dp, 12.dp, 8.dp, 24.dp, 18.dp), schrift, knopf, haupt, schlicht, material = true)
}

// ── GNOME klassisch ───────────────────────────────────────────────────────────────────────────────
// Werte aus Clearlooks (Debian gtk2-engines 1:2.20.2-5): gtkrc (Farbschema, radius 3.0, style GUMMY,
// bg[PRELIGHT] = 1.02, bg[ACTIVE] = 0.9), clearlooks_style.c (Schattenstufen, contrast 1.0),
// clearlooks_draw_gummy.c (Knopfverlauf und Rahmen). Abstände: GNOME-HIG 2.x 3.4.3 (Rand 12, Knöpfe 6).
// Die dunkle Fassung gab es bei Clearlooks nicht (nur hell) und ist aus denselben Regeln abgeleitet.

/** Schattenstufen von Clearlooks (clearlooks_style.c), Index 0 bis 8. */
private val SCHATTEN = floatArrayOf(1.15f, 0.95f, 0.896f, 0.82f, 0.7f, 0.665f, 0.475f, 0.45f, 0.4f)

private fun gnomeKlassisch(dunkel: Boolean, akzentHell: Color): DeskUi {
    val akzent = if (dunkel) PetrolHell else akzentHell
    val bg = if (!dunkel) Color(0xFFEDECEB) else Color(0xFF3C3B39)       // bg_color
    val base = if (!dunkel) Color.White else Color(0xFF2B2A28)           // base_color
    val text = if (!dunkel) Color(0xFF1A1A1A) else Color(0xFFEEEEEC)     // text_color
    val schatten = SCHATTEN.map { bg.schattiert(it) }
    val f = Farben(
        fenster = bg,
        flaeche = base,
        flaecheRahmen = schatten[5],
        text = text,
        textZweit = text.copy(alpha = 0.8f),          // kräftiger als üblich: Lesbarkeit für Ältere
        textGesperrt = if (!dunkel) bg.schattiert(0.6f) else bg.schattiert(1.8f),
        trenner = schatten[3],
        akzent = akzent,
        aufAkzent = if (!dunkel) Color.White else Color.Black,
        auswahlSanft = akzent,
        fehler = if (!dunkel) Color(0xFFCC0000) else Color(0xFFFF8080),
        abdunkeln = Color(0x4D000000),
        streifen = base.schattiert(0.95f),
        feldGrund = base,
        feldGrundAktiv = base,
        feldRahmen = schatten[5],
        feldUnterkante = schatten[5],
        hakenGrund = base,
        hakenRahmen = schatten[6],
        schlichtMaus = bg.schattiert(1.02f),
    )
    fun gummy(farbe: Color, gesperrt: Boolean): Brush = Brush.verticalGradient(
        0f to farbe.schattiert(if (gesperrt) 1.04f else 1.08f),
        0.5f to farbe.schattiert(if (gesperrt) 1.01f else 1.02f),
        0.5f to farbe.schattiert(if (gesperrt) 0.99f else 1.0f),
        1f to farbe.schattiert(if (gesperrt) 0.96f else 0.94f),
    )
    // Rahmen: shade[6], mit 20 % der Füllung gemischt; gesperrt shade[4]
    fun rahmen(fuellung: Color) = ein(mischen(schatten[6], fuellung, 0.2f))
    val masse = KnopfMasse(3.dp, PaddingValues(10.dp, 4.dp, 10.dp, 4.dp), 85.dp, 28.dp, 1.dp)
    val knopf = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(gummy(bg, false), text, rahmen(bg)),
            Zustand.Maus to Anstrich(gummy(bg.schattiert(1.02f), false), text, rahmen(bg.schattiert(1.02f))),
            Zustand.Gedrueckt to Anstrich(gummy(bg.schattiert(0.9f), false), text, rahmen(bg.schattiert(0.9f))),
            Zustand.Gesperrt to Anstrich(gummy(bg, true), f.textGesperrt, ein(schatten[4])),
        ), masse,
    )
    // Standardknopf: Rahmen spot[2] = Auswahlfarbe × 0,65 (clearlooks_draw_gummy.c, is_default)
    val spot2 = akzent.schattiert(0.65f)
    val haupt = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(gummy(bg, false), text, ein(spot2)),
            Zustand.Maus to Anstrich(gummy(bg.schattiert(1.02f), false), text, ein(spot2)),
            Zustand.Gedrueckt to Anstrich(gummy(bg.schattiert(0.9f), false), text, ein(spot2)),
            Zustand.Gesperrt to Anstrich(gummy(bg, true), f.textGesperrt, ein(schatten[4])),
        ), masse,
    )
    val schlicht = KnopfStil(
        mapOf(
            Zustand.Normal to Anstrich(ein(Color.Transparent), text, ein(Color.Transparent)),
            Zustand.Maus to Anstrich(gummy(bg.schattiert(1.02f), false), text, rahmen(bg)),
            Zustand.Gedrueckt to Anstrich(gummy(bg.schattiert(0.9f), false), text, rahmen(bg)),
            Zustand.Gesperrt to Anstrich(ein(Color.Transparent), f.textGesperrt, ein(Color.Transparent)),
        ), KnopfMasse(3.dp, PaddingValues(10.dp, 4.dp, 10.dp, 4.dp), 0.dp, 28.dp, 1.dp),
    )
    // „Sans“ 11 pt = 14,67 px bei 96 dpi
    val grund = TextStyle(fontFamily = Systemschrift.gnome, fontSize = 14.67.sp, lineHeight = 19.sp, color = text)
    val schrift = Schrift(
        text = grund,
        klein = grund.copy(fontSize = 13.33.sp, lineHeight = 17.sp),
        titel = grund.copy(fontSize = 17.6.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold), // HIG: bold, larger
        betont = grund.copy(fontWeight = FontWeight.Bold),
    )
    return DeskUi(Bausatz.GnomeKlassisch, dunkel, f, Masse(3.dp, 3.dp, 6.dp, 12.dp, 14.dp), schrift, knopf, haupt, schlicht)
}

// ── Hilfen ────────────────────────────────────────────────────────────────────────────────────────

/** Mischung a·(1−k) + b·k. */
internal fun mischen(a: Color, b: Color, k: Float) = Color(
    red = a.red * (1 - k) + b.red * k, green = a.green * (1 - k) + b.green * k,
    blue = a.blue * (1 - k) + b.blue * k, alpha = a.alpha * (1 - k) + b.alpha * k,
)

/**
 * Schattierung wie ge_shade_color (gtk2-engines, cairo-support.c): im HLS-Modell Helligkeit und Sättigung
 * mit [k] malnehmen und auf 0…1 begrenzen.
 */
fun Color.schattiert(k: Float): Color {
    if (k == 1f) return this
    val r = red; val g = green; val b = blue
    val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
    var l = (mx + mn) / 2f
    var s: Float; var h: Float
    if (abs(mx - mn) < 0.0001f) { h = 0f; s = 0f } else {
        s = if (l <= 0.5f) (mx - mn) / (mx + mn) else (mx - mn) / (2f - mx - mn)
        val d = mx - mn
        h = when (mx) { r -> (g - b) / d; g -> 2f + (b - r) / d; else -> 4f + (r - g) / d } * 60f
        if (h < 0f) h += 360f
    }
    l = (l * k).coerceIn(0f, 1f)
    s = (s * k).coerceIn(0f, 1f)
    if (s == 0f) return Color(l, l, l, alpha)
    val m2 = if (l <= 0.5f) l * (1f + s) else l + s - l * s
    val m1 = 2f * l - m2
    fun wert(hue: Float): Float {
        var x = hue % 360f; if (x < 0f) x += 360f
        return when {
            x < 60f -> m1 + (m2 - m1) * x / 60f
            x < 180f -> m2
            x < 240f -> m1 + (m2 - m1) * (240f - x) / 60f
            else -> m1
        }
    }
    return Color(wert(h + 120f).coerceIn(0f, 1f), wert(h).coerceIn(0f, 1f), wert(h - 120f).coerceIn(0f, 1f), alpha)
}
