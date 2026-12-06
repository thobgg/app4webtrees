package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import org.apache.pdfbox.text.PDFTextStripper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Personenblatt: mehrzeilige Notizen im PDF und das Blatt fuer Mitglieder bzw. Besucher. */
class PersonenblattDruckTest {

    @Test
    fun zeilenwechselInNotizenWerdenZeilen() {
        val zeilen = listOf(Zeile("Biografie: Ueberschrift\n\nEltern: Sigmund und Ursula\nZweite Zeile\r\nDritte Zeile", 1))
        val text = listenPdf(zeilen, "wtTux", "Test").use { PDFTextStripper().getText(it) }
        assertFalse("?" in text.substringBefore("Erstellt"), text)
        val z = text.lines().map(String::trim)
        assertTrue("Biografie: Ueberschrift" in z, text)
        assertTrue("Eltern: Sigmund und Ursula" in z, text)
        assertTrue("Zweite Zeile" in z && "Dritte Zeile" in z, text)
    }

    private fun detail() = IndividualDetail(
        person = Person("I1", name = "Ludwig Test", isDead = true, access = "visitor"),
        facts = listOf(
            FactJson("n", tag = "NAME", label = "Name", value = "Ludwig /Test/", access = "visitor"),
            FactJson("b", tag = "EVEN", label = "Biografie", notes = listOf("Lebenslauf"), access = "visitor"),
            FactJson("d", tag = "FACT", label = "Diagnose", value = "geheim", notes = listOf("Akte"), access = "member"),
            FactJson("v", tag = "FACT", label = "Bemerkungen Datenerfasser", notes = listOf("intern"), access = "manager"),
        ),
    )

    private fun blatt(s: Sichtbarkeit) = personenblattZeilen(personenblattFuer(detail(), s)).joinToString("\n") { it.text }

    @Test
    fun blattFuerBesucherUndMitglieder() {
        val alle = blatt(Sichtbarkeit.Alle)
        assertTrue("Diagnose" in alle && "Datenerfasser" in alle && "Akte" in alle, alle)
        val mitglieder = blatt(Sichtbarkeit.Mitglieder)
        assertTrue("Diagnose" in mitglieder && "Akte" in mitglieder, mitglieder)
        assertFalse("Datenerfasser" in mitglieder || "intern" in mitglieder, mitglieder)
        val besucher = blatt(Sichtbarkeit.Besucher)
        assertFalse("Diagnose" in besucher || "Akte" in besucher || "Datenerfasser" in besucher, besucher)
        assertTrue("Lebenslauf" in besucher, besucher)
    }

    @Test
    fun fusszeileNenntDenLeser() {
        assertEquals("", sichtZusatz(Sichtbarkeit.Alle))
        assertTrue(sichtZusatz(Sichtbarkeit.Besucher).startsWith(" · "))
    }
}
