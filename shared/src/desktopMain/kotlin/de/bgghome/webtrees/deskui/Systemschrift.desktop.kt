package de.bgghome.webtrees.deskui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Schriften der Systeme; Segoe UI nur, wo Windows sie mitbringt (nicht mitliefern). */
internal actual object Systemschrift {
    private val istWindows = System.getProperty("os.name").orEmpty().startsWith("Windows")

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    actual val windows: FontFamily =
        if (istWindows) FontFamily(
            androidx.compose.ui.text.platform.SystemFont("Segoe UI", FontWeight.Normal),
            androidx.compose.ui.text.platform.SystemFont("Segoe UI Semibold", FontWeight.SemiBold),
            androidx.compose.ui.text.platform.SystemFont("Segoe UI", FontWeight.Bold),
        ) else FontFamily.SansSerif

    /** „Sans“: unter Linux über fontconfig meist DejaVu Sans. */
    actual val gnome: FontFamily = FontFamily.SansSerif
}
