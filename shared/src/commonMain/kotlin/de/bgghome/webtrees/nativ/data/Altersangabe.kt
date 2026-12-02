package de.bgghome.webtrees.nativ.data

/**
 * Alter bei einem Ereignis (2 AGE): GEDCOM schreibt "72y 3m 10d", dazu die Wörter CHILD, INFANT und STILLBORN und davor
 * "<" oder ">". Eingegeben wird, wie man es schreibt: "72", "72 J 3 M", "3 Monate", "totgeboren".
 */
object Altersangabe {
    private val WORTE = mapOf(
        "child" to "CHILD", "kind" to "CHILD", "enfant" to "CHILD", "niño" to "CHILD", "nino" to "CHILD",
        "infant" to "INFANT", "säugling" to "INFANT", "saeugling" to "INFANT", "nourrisson" to "INFANT", "zuigeling" to "INFANT", "lactante" to "INFANT",
        "stillborn" to "STILLBORN", "totgeboren" to "STILLBORN", "totgeburt" to "STILLBORN", "mort-né" to "STILLBORN", "doodgeboren" to "STILLBORN", "mortinato" to "STILLBORN",
    )
    private val TEIL = Regex("""(\d+)\s*([\p{L}]+)\.?""")

    /** Einheit aus dem Wortanfang: Jahre/years/jaar/ans/años, Monate, Wochen/semaines, Tage/days/jours/dagen/días. */
    private fun einheit(wort: String): String? {
        val w = wort.lowercase()
        return when {
            w.startsWith("jo") -> "d"
            w.startsWith("j") || w.startsWith("y") || w.startsWith("a") -> "y"
            w.startsWith("m") -> "m"
            w.startsWith("w") || w.startsWith("s") -> "w"
            w.startsWith("t") || w.startsWith("d") -> "d"
            else -> null
        }
    }

    /** Die Eingabe in GEDCOM-Form; was sich nicht deuten lässt, bleibt, wie es eingegeben wurde. Leer bleibt leer. */
    fun zuGedcom(eingabe: String): String {
        val text = eingabe.trim()
        if (text.isEmpty()) return ""
        WORTE[text.lowercase()]?.let { return it }
        val vor = text.takeWhile { it == '<' || it == '>' }
        val rest = text.drop(vor.length).trim()
        if (rest.isNotEmpty() && rest.all(Char::isDigit)) return vor + rest + "y"
        val treffer = TEIL.findAll(rest).toList()
        if (treffer.isEmpty() || TEIL.replace(rest, "").isNotBlank()) return text
        val teile = treffer.map { m -> einheit(m.groupValues[2])?.let { m.groupValues[1] + it } ?: return text }
        return vor + teile.joinToString(" ")
    }
}
