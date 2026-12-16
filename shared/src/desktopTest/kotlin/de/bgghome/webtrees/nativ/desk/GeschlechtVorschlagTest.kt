package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.ExportIndividual
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TreeExport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Geschlecht nach dem Vornamen: Zahlen des eigenen Baums vor der festen Liste, nur bei klarer Mehrheit. */
class GeschlechtVorschlagTest {
    private fun p(x: String, given: String, sex: String, privat: Boolean = false) =
        x to ExportIndividual(Person(x, "$given X", given = given, sex = sex, isPrivate = privat))

    private val baum = TreeExport(0, mapOf(
        p("I1", "Aurélien Jean", "M"), p("I2", "Aurélien", "M"),
        p("I3", "Camille", "F"), p("I4", "Camille", "M"),
        p("I5", "Anne-Sophie", "F"), p("I6", "Maria", "M"), p("I7", "Maria", "M"), p("I8", "Maria", "M"),
        p("I9", "*Margot*", "F"), p("I10", "Zoé", "F", privat = true),
    ), emptyMap())
    private val z = GeschlechtVorschlag.zaehlen(baum)

    @Test
    fun ausDemBaum() {
        assertEquals("M", GeschlechtVorschlag.aus(z, "Aurélien"))
        assertEquals("M", GeschlechtVorschlag.aus(z, "aurélien Pierre"))
        assertEquals("F", GeschlechtVorschlag.aus(z, "Anne Marie"))
        assertEquals("F", GeschlechtVorschlag.aus(z, "Margot"))
        // Der eigene Baum geht vor der festen Liste (dort ist Maria weiblich)
        assertEquals("M", GeschlechtVorschlag.aus(z, "Maria"))
    }

    @Test
    fun keineKlareMehrheitKeinVorschlag() {
        assertNull(GeschlechtVorschlag.aus(z, "Camille"))
        assertNull(GeschlechtVorschlag.aus(z, ""))
        assertNull(GeschlechtVorschlag.aus(z, "A"))
        // Geschuetzte Personen zaehlen nicht
        assertNull(z["zoé"])
    }

    @Test
    fun festeListeAlsRueckfall() {
        assertEquals("M", GeschlechtVorschlag.aus(null, "Johann Georg"))
        assertEquals("F", GeschlechtVorschlag.aus(emptyMap(), "katharina"))
        assertNull(GeschlechtVorschlag.aus(null, "Kim"))
    }

    /** Issue 80: ein kleiner Baum kennt die Namen nicht - das Woerterbuch schlaegt in jeder Sprache vor. */
    @Test
    fun woerterbuchInJederSprache() {
        fun v(name: String, sprache: String) = GeschlechtVorschlag.aus(emptyMap(), name, sprache)
        assertEquals("M", v("François", "fr")); assertEquals("M", v("Jean Baptiste", "fr")); assertEquals("F", v("Jeanne", "fr"))
        assertEquals("M", v("Cornelis", "nl")); assertEquals("F", v("Neeltje", "nl"))
        assertEquals("M", v("John", "en")); assertEquals("F", v("Elizabeth", "en"))
        assertEquals("M", v("José", "es")); assertEquals("F", v("María", "es"))
        // Je nach Sprache verschieden: es gilt die Sprache des Programms, sonst kein Vorschlag
        assertEquals("F", v("Jean", "en")); assertNull(v("Jean", "de"))
        // In beiden Geschlechtern gebraeuchlich: kein Vorschlag
        assertNull(v("Dominique", "fr")); assertNull(v("Camille", "fr"))
        // Der eigene Baum geht vor dem Woerterbuch
        assertEquals("M", GeschlechtVorschlag.aus(z, "Maria", "es"))
    }
}
