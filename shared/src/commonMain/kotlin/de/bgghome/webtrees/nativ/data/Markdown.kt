package de.bgghome.webtrees.nativ.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Notizen als Markdown, wie webtrees sie zeigt: webtrees 2.2 stellt jeden Stammbaum auf "markdown" (Verwaltung >
 * Stammbaum > Format von Text und Notizen) und setzt dann CommonMark mit Tabellen und Auto-Links um; ein einzelner
 * Zeilenwechsel bleibt ein Zeilenwechsel (MarkdownFactory, soft_break). Der Server meldet die Einstellung je Baum ab
 * API-Stufe 48 (formatText); bei aelteren Servern bleibt der Text, wie er ist.
 *
 * Gelesen wird, was Notizen in der Praxis tragen: Absaetze und Zeilenwechsel, Ueberschriften (#), Aufzaehlungen (-, *, +,
 * 1.), Trennlinien, Zitate (>), fett und kursiv, Code, Links [Text](Adresse) und Adressen im Text. HTML zeigt webtrees
 * als Text (html_input escape) - hier ebenso. Tabellen bleiben Zeilen mit ihren Strichen.
 */
object NotizFormat {
    /** Zeigt der aktuelle Stammbaum Notizen als Markdown? Gesetzt beim Wechsel des Stammbaums. */
    var markdown by mutableStateOf(false)
}

/**
 * Text einer allgemeinen Notiz (1 NOTE) zum Bearbeiten: value ist der von webtrees aufbereitete Text ohne Tags - bei
 * Markdown fehlen dort Sterne und Striche -, gedcomValue der Text, wie er im GEDCOM steht. Gemeinsame Notizen (@N1@)
 * bearbeitet man an der Notiz selbst, dort bleibt es bei value.
 */
val de.bgghome.webtrees.nativ.api.FactJson.notizRoh: String
    get() = if (tag == "NOTE" && noteXref == null) gedcomValue ?: value else value

/** Text einer allgemeinen Notiz zum Anzeigen: bei Markdown der Rohtext (die Anzeige setzt ihn um), sonst value. */
val de.bgghome.webtrees.nativ.api.FactJson.notizAnzeige: String
    get() = if (NotizFormat.markdown) notizRoh else value

/** Fuer Stellen ohne Formatierung (Karteikarten, Familienbuch): ohne Markdown-Zeichen. */
val de.bgghome.webtrees.nativ.api.FactJson.notizKlar: String
    get() = if (NotizFormat.markdown) Markdown.klartext(notizRoh) else value

data class MdLauf(val text: String, val fett: Boolean = false, val kursiv: Boolean = false, val code: Boolean = false, val link: String? = null)

sealed interface MdBlock {
    /** Ein Absatz; jede Zeile ist eine eigene Zeile (webtrees setzt einzelne Zeilenwechsel um). */
    data class Absatz(val zeilen: List<List<MdLauf>>) : MdBlock
    data class Ueberschrift(val stufe: Int, val laeufe: List<MdLauf>) : MdBlock
    /** Ein Punkt einer Aufzaehlung: [marke] "•" oder "1.", [tiefe] ab 0. */
    data class Punkt(val marke: String, val tiefe: Int, val zeilen: List<List<MdLauf>>) : MdBlock
    data object Trenner : MdBlock
}

object Markdown {
    private val UEBERSCHRIFT = Regex("^ {0,3}(#{1,6})\\s+(.*?)\\s*#*\\s*$")
    private val PUNKT = Regex("^(\\s*)([-*+])\\s+(.*)$")
    private val NUMMER = Regex("^(\\s*)(\\d{1,9})([.)])\\s+(.*)$")
    private val TRENNER = Regex("^ {0,3}([-*_])(\\s*\\1){2,}\\s*$")
    private val ZITAT = Regex("^ {0,3}>\\s?(.*)$")
    private val ADRESSE = Regex("(https?://|www\\.)[^\\s<>]*[^\\s<>.,;:!?)\\]\"'’”]")

    fun bloecke(text: String): List<MdBlock> {
        val aus = mutableListOf<MdBlock>()
        var absatz = mutableListOf<List<MdLauf>>()
        var punkt: MdBlock.Punkt? = null
        fun absatzEnde() { if (absatz.isNotEmpty()) { aus += MdBlock.Absatz(absatz); absatz = mutableListOf() } }
        fun punktEnde() { punkt?.let { aus += it }; punkt = null }
        for (roh in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            val zeile = roh.trimEnd()
            if (zeile.isBlank()) { absatzEnde(); punktEnde(); continue }
            val zitat = ZITAT.find(zeile)?.groupValues?.get(1)
            val z = zitat ?: zeile
            val ueberschrift = UEBERSCHRIFT.find(z)
            val punktM = PUNKT.find(z)
            val nummerM = NUMMER.find(z)
            when {
                ueberschrift != null -> { absatzEnde(); punktEnde(); aus += MdBlock.Ueberschrift(ueberschrift.groupValues[1].length, inline(ueberschrift.groupValues[2])) }
                TRENNER.matches(z) -> { absatzEnde(); punktEnde(); aus += MdBlock.Trenner }
                punktM != null -> { absatzEnde(); punktEnde(); punkt = MdBlock.Punkt("•", punktM.groupValues[1].length / 2, listOf(inline(punktM.groupValues[3]))) }
                nummerM != null -> { absatzEnde(); punktEnde(); punkt = MdBlock.Punkt(nummerM.groupValues[2] + ".", nummerM.groupValues[1].length / 2, listOf(inline(nummerM.groupValues[4]))) }
                else -> {
                    val p = punkt
                    // Eingerueckte Folgezeile gehoert zum Punkt davor, sonst beginnt ein Absatz
                    if (p != null && roh.startsWith(" ")) punkt = p.copy(zeilen = p.zeilen + listOf(inline(z.trim())))
                    else { punktEnde(); absatz += inline(z.trim()) }
                }
            }
        }
        absatzEnde(); punktEnde()
        return aus
    }

    /** Eine Zeile in Laeufe: fett, kursiv, Code, Links; Escapes mit \. */
    fun inline(zeile: String): List<MdLauf> {
        val aus = mutableListOf<MdLauf>()
        val sb = StringBuilder()
        var fett = false; var kursiv = false
        fun raus() { if (sb.isNotEmpty()) { aus += MdLauf(sb.toString(), fett, kursiv); sb.clear() } }
        var i = 0
        while (i < zeile.length) {
            val c = zeile[i]
            val rest = zeile.substring(i)
            when {
                c == '\\' && i + 1 < zeile.length && zeile[i + 1] in "\\`*_{}[]()#+-.!>|~<" -> { sb.append(zeile[i + 1]); i += 2 }
                c == '`' -> {
                    val ende = zeile.indexOf('`', i + 1)
                    if (ende > i) { raus(); aus += MdLauf(zeile.substring(i + 1, ende), fett, kursiv, code = true); i = ende + 1 } else { sb.append(c); i++ }
                }
                (rest.startsWith("**") || rest.startsWith("__")) && (fett || zeile.indexOf(rest.take(2), i + 2) > i + 2) -> {
                    raus(); fett = !fett; i += 2
                }
                (c == '*' || (c == '_' && (i == 0 || !zeile[i - 1].isLetterOrDigit() || kursiv))) &&
                    (kursiv || (i + 1 < zeile.length && zeile[i + 1] != c && !zeile[i + 1].isWhitespace() && schliesst(zeile, i + 1, c))) -> {
                    raus(); kursiv = !kursiv; i++
                }
                c == '[' -> {
                    val m = Regex("^\\[([^\\]]*)]\\(\\s*<?([^)\\s>]+)>?(?:\\s+\"[^\"]*\")?\\s*\\)").find(rest)
                    if (m != null) {
                        raus(); aus += MdLauf(m.groupValues[1].ifBlank { m.groupValues[2] }, fett, kursiv, link = m.groupValues[2]); i += m.value.length
                    } else { sb.append(c); i++ }
                }
                c == '<' -> {
                    val m = Regex("^<((?:https?|mailto):[^>\\s]+)>").find(rest)
                    if (m != null) { raus(); aus += MdLauf(m.groupValues[1], fett, kursiv, link = m.groupValues[1]); i += m.value.length } else { sb.append(c); i++ }
                }
                (c == 'h' || c == 'w') && (i == 0 || !zeile[i - 1].isLetterOrDigit()) && ADRESSE.matchesAt(zeile, i) -> {
                    val m = ADRESSE.find(zeile, i)!!
                    raus(); aus += MdLauf(m.value, fett, kursiv, link = if (m.value.startsWith("www.")) "https://" + m.value else m.value); i = m.range.last + 1
                }
                else -> { sb.append(c); i++ }
            }
        }
        raus()
        return aus
    }

    private fun schliesst(zeile: String, ab: Int, c: Char): Boolean {
        var j = ab
        while (j < zeile.length) {
            if (zeile[j] == c && zeile[j - 1] != ' ' && (j + 1 >= zeile.length || zeile[j + 1] != c || c == '_')) return true
            if (zeile[j] == c && j + 1 < zeile.length && zeile[j + 1] == c) { j += 2; continue }
            j++
        }
        return false
    }

    /** Laeufe als reiner Text; Links mit Adresse in Klammern, wenn der Text sie nicht schon zeigt. */
    fun text(laeufe: List<MdLauf>, mitAdresse: Boolean = true): String = laeufe.joinToString("") { l ->
        if (mitAdresse && l.link != null && l.text != l.link && !l.link.startsWith("https://" + l.text)) "${l.text} (${l.link})" else l.text
    }

    /** Der ganze Text ohne Markdown-Zeichen: Absaetze durch Leerzeile, Punkte mit "•" bzw. Nummer. */
    fun klartext(text: String): String = bloecke(text).joinToString("\n\n") { b ->
        when (b) {
            is MdBlock.Absatz -> b.zeilen.joinToString("\n") { text(it) }
            is MdBlock.Ueberschrift -> text(b.laeufe)
            is MdBlock.Punkt -> "  ".repeat(b.tiefe) + b.marke + " " + b.zeilen.joinToString("\n") { text(it) }
            MdBlock.Trenner -> "―――"
        }
    }.replace(Regex("\n\n(?=\\s*(•|\\d+\\.) )"), "\n")
}
