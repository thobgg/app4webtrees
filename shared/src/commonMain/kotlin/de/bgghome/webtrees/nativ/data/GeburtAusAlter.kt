package de.bgghome.webtrees.nativ.data

/**
 * Steht am Tod ein Alter und fehlt die Geburt, laesst sie sich errechnen (Issue 104): aus vollem Sterbedatum und
 * "62y" das Jahr, aus "62y 3m 10d" der Tag, aus einem blossen Sterbejahr und ganzen Jahren das Jahr. Das Ergebnis ist
 * ein errechnetes Datum (CAL). Angeboten wird es nur - eingetragen wird nichts von selbst.
 */
object GeburtAusAlter {
    /** [gedcom] zum Speichern ("CAL 1768"), [anzeige] fuer die Frage ("1768", "12.03.1768"). */
    class Vorschlag(val gedcom: String, val anzeige: String)

    private val ALTER = Regex("""\d+[ymwd]( \d+[ymwd])*""")
    private val TEIL = Regex("""(\d+)([ymwd])""")
    private val NUR_JAHR = Regex("""(?:(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC) )?(\d{3,4})""")

    /** [alter] in GEDCOM-Form; Woerter (CHILD, STILLBORN) und "<"/">" ergeben keinen Vorschlag, ebenso ungefaehre Sterbedaten. */
    fun vorschlag(todGedcom: String?, alter: String?): Vorschlag? {
        val a = alter?.trim()?.lowercase().orEmpty()
        if (!ALTER.matches(a)) return null
        val t = TEIL.findAll(a).associate { it.groupValues[2] to it.groupValues[1].toInt() }
        val jahre = t["y"] ?: 0; val monate = t["m"] ?: 0; val wochen = t["w"] ?: 0; val tage = t["d"] ?: 0
        val nurJahre = monate == 0 && wochen == 0 && tage == 0
        val datum = todGedcom?.trim().orEmpty()
        val voll = Kalender.lesen(datum)
        if (voll != null) {
            val kalender = if (voll.julianisch) "@#DJULIAN@ " else ""
            if (nurJahre) {
                val jahr = Kalender.geburtSpanne(voll, jahre).second.jahr
                return Vorschlag("CAL $kalender$jahr", jahr.toString())
            }
            val g = Kalender.geburt(voll, jahre, monate, wochen, tage)
            return Vorschlag("CAL " + g.gedcom(), g.toString())
        }
        val jahr = NUR_JAHR.matchEntire(datum)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        return if (nurJahre) (jahr - jahre).let { Vorschlag("CAL $it", it.toString()) } else null
    }
}
