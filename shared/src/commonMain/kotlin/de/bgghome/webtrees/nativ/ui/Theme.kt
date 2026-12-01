package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Festes Farbschema (Petrol) statt der Geraetefarben: Die App soll auf jedem Geraet gleich aussehen.
 * Formensprache wie in gaengigen Stammbaum-Apps: weisse Flaechen
 * auf hellgrauem Grund, Haarlinien, kaum Schatten - aber eigene Farben, kein fremdes Branding.
 */
private val Light = lightColorScheme(
    primary = Color(0xFF1F6F78), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE9EC), onPrimaryContainer = Color(0xFF05343A),
    secondary = Color(0xFF4A6366), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEBEC), onSecondaryContainer = Color(0xFF0F2C2F),
    tertiary = Color(0xFFB5562F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBCD), onTertiaryContainer = Color(0xFF3A1406),
    background = Color(0xFFFDF6E3), onBackground = Color(0xFF24302F),
    surface = Color.White, onSurface = Color(0xFF24302F),
    surfaceVariant = Color(0xFFE6EBEB), onSurfaceVariant = Color(0xFF5B6665),
    surfaceContainerLowest = Color(0xFFFDF6E3), surfaceContainerLow = Color(0xFFFEFAEF),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFEDF0F0),
    outline = Color(0xFF9AA5A4), outlineVariant = Color(0xFFE1E5E4),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD0DA), onPrimary = Color(0xFF00363C),
    primaryContainer = Color(0xFF0F4F57), onPrimaryContainer = Color(0xFFCDE9EC),
    secondary = Color(0xFFB1CBCE), onSecondary = Color(0xFF1C3437),
    secondaryContainer = Color(0xFF2C4346), onSecondaryContainer = Color(0xFFDCEBEC),
    tertiary = Color(0xFFFFB597), onTertiary = Color(0xFF571F09),
    tertiaryContainer = Color(0xFF75331B), onTertiaryContainer = Color(0xFFFFDBCD),
    background = Color(0xFF101414), onBackground = Color(0xFFDFE3E3),
    surface = Color(0xFF181D1D), onSurface = Color(0xFFDFE3E3),
    surfaceVariant = Color(0xFF2A3131), onSurfaceVariant = Color(0xFFAEB8B7),
    surfaceContainerLowest = Color(0xFF101414), surfaceContainerLow = Color(0xFF151A1A),
    surfaceContainer = Color(0xFF181D1D), surfaceContainerHigh = Color(0xFF1F2525), surfaceContainerHighest = Color(0xFF2A3131),
    outline = Color(0xFF7D8887), outlineVariant = Color(0xFF333B3B),
)

/**
 * Farben, die Material nicht kennt: Geschlecht (duenner Kartenrahmen), Verbindungslinien, Silhouetten.
 * Am PC zusaetzlich [maleFill] usw.: die Karten sind dort ganz in der Geschlechtsfarbe gefuellt und stehen auf
 * [canvas] - wie bei Stammbaum-Programmen am PC ueblich; am Handy bleiben sie null (weisse Karte, farbiger Rahmen).
 */
data class TreeColors(
    val male: Color, val female: Color, val unknown: Color, val connector: Color, val silhouetteBackground: Color, val silhouette: Color,
    val maleFill: Color? = null, val femaleFill: Color? = null, val unknownFill: Color? = null,
    val canvas: Color? = null, val onFill: Color = Color.Unspecified, val onFillSecond: Color = Color.Unspecified,
)

private val LightTree = TreeColors(Color(0xFF4FA9C4), Color(0xFFE58A86), Color(0xFFA3ACAB), Color(0xFFA0A8A7), Color(0xFFE3E8E8), Color(0xFFB4BDBC))
private val DarkTree = TreeColors(Color(0xFF5FB6CF), Color(0xFFE39892), Color(0xFF7D8887), Color(0xFF6A7473), Color(0xFF2A3131), Color(0xFF4A5453))

// PC: Farben aus der Tango-Palette (Sky Blue, Scarlet Red aufgehellt, Aluminium), Grund in warmem Creme
private val LightDeskTree = TreeColors(
    male = Color(0xFF204A87), female = Color(0xFFA40000), unknown = Color(0xFF555753), connector = Color(0xFF6B6F6A),
    silhouetteBackground = Color(0xFFFBFAF8), silhouette = Color(0xFF888A85),
    maleFill = Color(0xFF9DBDE0), femaleFill = Color(0xFFF4B8B0), unknownFill = Color(0xFFD3D7CF),
    canvas = Color(0xFFFDF6E3), onFill = Color(0xFF2E3436), onFillSecond = Color(0xFF3B4245),
)
private val DarkDeskTree = TreeColors(
    male = Color(0xFF729FCF), female = Color(0xFFEF8F8F), unknown = Color(0xFF888A85), connector = Color(0xFF9A9D98),
    silhouetteBackground = Color(0xFF2E3436), silhouette = Color(0xFF888A85),
    maleFill = Color(0xFF2F4F7A), femaleFill = Color(0xFF7A3636), unknownFill = Color(0xFF555753),
    canvas = Color(0xFF2B2A28), onFill = Color(0xFFEEEEEC), onFillSecond = Color(0xFFD3D7CF),
)

private val DarkHandyTree = DarkDeskTree.copy(canvas = null)

val treeColors: TreeColors
    @Composable @ReadOnlyComposable get() {
        val dunkel = MaterialTheme.colorScheme.background.luminance() < 0.5f
        // Handy und PC dieselben Farben; am Handy im dunklen Modus bleibt der Grund der des Systems
        return if (!dunkel) LightDeskTree else if (LocalDeskMode.current) DarkDeskTree else DarkHandyTree
    }

fun TreeColors.forSex(sex: String): Color = when (sex) {
    "M" -> male
    "F" -> female
    else -> unknown
}

/** Fuellfarbe der Karte am PC; null am Handy. */
fun TreeColors.fillForSex(sex: String): Color? = when (sex) {
    "M" -> maleFill
    "F" -> femaleFill
    else -> unknownFill
}

/** [dark] = null folgt dem System; der Desktop waehlt selbst (Ansicht -> Erscheinungsbild, Voreinstellung hell). */
@Composable
fun WtTheme(dark: Boolean? = null, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark ?: isSystemInDarkTheme()) Dark else Light, content = content)
}
