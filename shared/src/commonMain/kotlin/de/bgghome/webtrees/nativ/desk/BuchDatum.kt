package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DateJson

private val MONATE = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

private val MONATSNAMEN = listOf(
    listOf("januar", "january", "jan", "janvier", "januari", "enero", "ene"),
    listOf("februar", "february", "feb", "février", "fevrier", "fév", "februari", "febrero"),
    listOf("märz", "march", "mar", "mars", "maart", "mrt", "marzo"),
    listOf("april", "apr", "avril", "avr", "abril", "abr"),
    listOf("mai", "may", "mei", "mayo"),
    listOf("juni", "june", "jun", "juin", "junio"),
    listOf("juli", "july", "jul", "juillet", "juil", "julio"),
    listOf("august", "aug", "août", "aout", "augustus", "agosto", "ago"),
    listOf("september", "sep", "sept", "septembre", "septiembre"),
    listOf("oktober", "october", "okt", "oct", "octobre", "octubre"),
    listOf("november", "nov", "novembre", "noviembre"),
    listOf("dezember", "december", "dez", "dec", "décembre", "decembre", "déc", "diciembre", "dic"),
)

/** Angezeigtes Datum ("12. Mai 1983", "May 12, 1983") in 12.05.1983 umsetzen, wenn es eindeutig ist. */
private fun ausText(t: String): String {
    val w = t.lowercase().replace(",", " ").replace(".", " ").split(Regex("\\s+")).filter(String::isNotBlank)
    val monat = w.indexOfFirst { x -> MONATSNAMEN.any { x in it } }.takeIf { it >= 0 } ?: return t
    val m = MONATSNAMEN.indexOfFirst { w[monat] in it } + 1
    val zahlen = w.filterIndexed { i, x -> i != monat && x.all(Char::isDigit) }
    val jahr = zahlen.firstOrNull { it.length == 4 } ?: return t
    val tag = zahlen.firstOrNull { it.length <= 2 }
    return if (w.size == (if (tag != null) 3 else 2)) (if (tag != null) "%02d.%02d.%s".format(tag.toInt(), m, jahr) else "%02d.%s".format(m, jahr)) else t
}

/** Datum wie in Ortsfamilienbuechern: 02.01.1812, 01.1812, um 1850; ohne GEDCOM-Form aus dem angezeigten Text. */
fun buchDatum(d: DateJson?): String {
    if (d == null) return ""
    val g = d.gedcom.trim().uppercase()
    if (g.isEmpty()) return ausText(d.text)
    val zusatz = mapOf("ABT" to "um", "EST" to "um", "CAL" to "um", "BEF" to "vor", "AFT" to "nach")
    val teile = g.split(Regex("\\s+"))
    val vor = zusatz[teile.first()]
    val rest = if (vor != null) teile.drop(1) else teile
    val kern = when {
        rest.size == 3 && rest[1] in MONATE -> "%02d.%02d.%s".format(rest[0].toIntOrNull() ?: return d.text, MONATE.indexOf(rest[1]) + 1, rest[2])
        rest.size == 2 && rest[0] in MONATE -> "%02d.%s".format(MONATE.indexOf(rest[0]) + 1, rest[1])
        rest.size == 1 && rest[0].all(Char::isDigit) -> rest[0]
        else -> return d.text
    }
    return if (vor != null) "$vor $kern" else kern
}
