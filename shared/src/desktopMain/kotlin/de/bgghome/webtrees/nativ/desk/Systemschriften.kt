package de.bgghome.webtrees.nativ.desk

import org.apache.fontbox.ttf.FontHeaders
import org.apache.fontbox.ttf.OTFParser
import org.apache.fontbox.ttf.TTFParser
import org.apache.fontbox.util.autodetect.FontFileFinder
import org.apache.pdfbox.io.RandomAccessReadBufferedFile
import java.io.File

/**
 * Die auf diesem PC installierten Schriften, nach Familien - fuer die Schriftwahl der Tafeln. Gesucht wird wie in PDFBox
 * selbst (FontFileFinder, Kopfdaten ueber parseTableHeaders); aufgenommen werden nur TrueType-Dateien (.ttf, .otf mit
 * TrueType-Umrissen), die sich laut ihrer Lizenzangabe (OS/2 fsType) in ein PDF einbetten lassen.
 */
internal object Systemschriften {
    class Familie(val name: String, val normal: File, val fett: File?)

    @Volatile private var gefunden: List<Familie>? = null

    /** Alle Familien, nach Namen; beim ersten Aufruf werden die Schriftordner durchsucht (dauert etwa eine Sekunde). */
    fun familien(): List<Familie> = gefunden ?: synchronized(this) { gefunden ?: suchen().also { gefunden = it } }

    fun familie(name: String): Familie? = if (name.isBlank()) null else familien().firstOrNull { it.name == name }

    private class Schnitt(val familie: String, val datei: File, val fett: Boolean, val kursiv: Boolean, val gewicht: Int)

    private fun suchen(): List<Familie> {
        val schnitte = runCatching { FontFileFinder().find() }.getOrDefault(emptyList()).mapNotNull { uri ->
            val datei = runCatching { File(uri) }.getOrNull() ?: return@mapNotNull null
            val n = datei.name.lowercase()
            if (!n.endsWith(".ttf") && !n.endsWith(".otf")) return@mapNotNull null
            runCatching {
                RandomAccessReadBufferedFile(datei).use { r -> schnitt(datei, (if (n.endsWith(".otf")) OTFParser() else TTFParser()).parseTableHeaders(r)) }
            }.getOrNull()
        }
        return schnitte.groupBy { it.familie }.mapNotNull { (name, s) ->
            val aufrecht = s.filter { !it.kursiv }
            val normal = aufrecht.filter { !it.fett }.minByOrNull { kotlin.math.abs(it.gewicht - 400) }
                ?: aufrecht.minByOrNull { kotlin.math.abs(it.gewicht - 400) } ?: s.minByOrNull { kotlin.math.abs(it.gewicht - 400) } ?: return@mapNotNull null
            val fett = aufrecht.filter { it.fett }.minByOrNull { kotlin.math.abs(it.gewicht - 700) }
            Familie(name, normal.datei, fett?.datei?.takeIf { it != normal.datei })
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Ein Schnitt aus den Kopfdaten - null, wenn er unlesbar, PostScript-basiert oder nicht einbettbar ist. */
    private fun schnitt(datei: File, h: FontHeaders): Schnitt? {
        if (h.error != null || h.isOpenTypePostScript) return null
        val familie = h.fontFamily?.trim().orEmpty()
        // Mit Punkt beginnen die versteckten Systemschriften von macOS
        if (familie.isEmpty() || familie.startsWith(".")) return null
        val os2 = h.oS2Windows
        if (os2 != null) {
            val fsType = os2.fsType.toInt()
            // Wie PDFBox beim Einbetten: "restricted license" und "bitmap only" lassen sich nicht einbetten
            if ((fsType and 0x000F) == 0x0002 || (fsType and 0x0200) != 0) return null
        }
        val stil = h.headerMacStyle ?: 0
        val unter = h.fontSubFamily.orEmpty().lowercase()
        val gewicht = os2?.weightClass ?: if ((stil and 1) != 0) 700 else 400
        val fett = (stil and 1) != 0 || gewicht >= 600 || "bold" in unter
        val kursiv = (stil and 2) != 0 || "italic" in unter || "oblique" in unter
        return Schnitt(familie, datei, fett, kursiv, gewicht)
    }
}

/** Schriftfarben zur Wahl: dunkle Toene, damit die Schrift auf jedem Kasten gut lesbar bleibt. */
internal val SCHRIFT_FARBEN: List<Int> = listOf(0x000000, 0x5B3A1A, 0x1F3A6B, 0x1E5631, 0x7A1F2B, 0x555555)
