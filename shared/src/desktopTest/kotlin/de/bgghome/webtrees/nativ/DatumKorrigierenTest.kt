package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.desk.kannBeteiligtSein
import de.bgghome.webtrees.nativ.ui.DateInputState
import de.bgghome.webtrees.nativ.ui.RelativeTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatumKorrigierenTest {
    /** Ein Datum, das kein GEDCOM ist ("JUNI 1882"), muss sich auf dieselbe Bedeutung richtigstellen lassen. */
    @Test
    fun krummesDatumLaesstSichRichtigstellen() {
        for (eingabe in listOf("JUN 1882", "Jun 1882", "06.1882", "Juni 1882")) {
            val s = DateInputState("JUNI 1882", "Juni 1882")
            assertTrue(s.textMode)
            assertFalse(s.changed, "unberuehrt wird nichts gesendet")
            s.text = eingabe
            assertTrue(s.changed, eingabe)
            assertEquals("JUN 1882", s.result)
        }
        // Wer nur das Formular waehlt, stellt ebenfalls richtig
        val s = DateInputState("08 JULI 1940", "8. Juli 1940")
        if (s.canPick) { s.pick(); assertTrue(s.changed); assertEquals("8 JUL 1940", s.result) }
    }

    @Test
    fun sauberesDatumBleibtUnveraendert() {
        val s = DateInputState("12 MAR 1890", "12. März 1890")
        assertFalse(s.changed)
        s.type(); assertFalse(s.changed)
        s.pick(); assertFalse(s.changed)
        s.type(); s.text = "13.3.1890"; assertTrue(s.changed)
    }

    private fun mensch(geb: String? = null, tod: String? = null) =
        Person(xref = "X", birth = geb?.let { EventJson(DateJson(gedcom = it)) }, death = tod?.let { EventJson(DateJson(gedcom = it)) })

    @Test
    fun beteiligteNachLebensdaten() {
        assertFalse(kannBeteiligtSein(mensch(geb = "1855", tod = "1855"), "24 JUL 1866"))
        assertFalse(kannBeteiligtSein(mensch(geb = "3 MAR 1870"), "24 JUL 1866"))
        assertTrue(kannBeteiligtSein(mensch(geb = "1829", tod = "1871"), "24 JUL 1866"))
        assertTrue(kannBeteiligtSein(mensch(tod = "1866"), "24 JUL 1866"))
        assertTrue(kannBeteiligtSein(mensch(tod = "ABT 1860"), null))
        assertTrue(kannBeteiligtSein(mensch(), "24 JUL 1866"))
        assertTrue(kannBeteiligtSein(mensch(tod = "BEF 1900"), "24 JUL 1866"))
    }

    @Test
    fun kindHeisstWieDerVater() {
        fun p(sex: String, name: String, privat: Boolean = false) = Person(xref = name, surname = name, sex = sex, isPrivate = privat)
        assertEquals("Dupont", RelativeTarget.kindName(p("F", "Dumartin"), p("M", "Dupont")))
        assertEquals("Dupont", RelativeTarget.kindName(p("U", "Dumartin"), p("M", "Dupont")))
        assertEquals("Dupont", RelativeTarget.kindName(p("M", "Dupont"), p("F", "Dumartin")))
        assertEquals("Dupont", RelativeTarget.kindName(p("F", "Dumartin"), p("U", "Dupont")))
        assertEquals("", RelativeTarget.kindName(p("F", "Dumartin"), p("M", "", privat = true)))
        assertEquals("Dumartin", RelativeTarget.kindName(p("U", "Dumartin"), p("F", "Dupont")))
    }
}
