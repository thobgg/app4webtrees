package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.PlaceJson
import de.bgghome.webtrees.nativ.api.SourceRef
import de.bgghome.webtrees.nativ.data.NotizFormat
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Gedenkbuch-Muster (erfundene Daten): Biografie als Ereignis nur mit Markdown-Notiz, eigenes Ereignis mit Zeitraum,
 * Wert und Quelle mit Text der Fundstelle. Buch und Personenblatt muessen Biografie und Quellentext zeigen.
 */
class BuchBiografieTest {

    private var vorher = false

    @BeforeTest fun markdownAn() { vorher = NotizFormat.markdown; NotizFormat.markdown = true }
    @AfterTest fun zurueck() { NotizFormat.markdown = vorher }

    private val biografie = "**Biografie**\n\nAnton Muster wurde als drittes Kind geboren.\n\nSpaeter arbeitete er als Knecht."

    private fun detail() = IndividualDetail(
        person = Person("I7", name = "Anton Muster", surname = "Muster", isDead = true),
        facts = listOf(
            FactJson("n", tag = "NAME", label = "Name", value = "Anton /Muster/"),
            FactJson("b", tag = "BIRT", label = "Geburt", date = DateJson("3. März 1890", 1890), place = PlaceJson("Musterdorf"),
                sources = listOf(SourceRef("S1", "Kirchenbuch Musterdorf", page = "Taufen 1890, Nr. 12", text = "Getauft am 5. März"))),
            FactJson("a", tag = "EVEN", label = "Anstalt bzw. Einrichtung", value = "Heilanstalt Beispielberg",
                date = DateJson("zwischen 1935 und 1940", 1935, gedcom = "BET 1935 AND 1940"),
                sources = listOf(SourceRef("S2", "Patientenakte", page = "Bl. 4", text = "Auch in F 235 III\nNr. 17"))),
            FactJson("g", tag = "EVEN", label = "Biografie", notes = listOf(biografie)),
            FactJson("d", tag = "DEAT", label = "Tod", date = DateJson("1940", 1940)),
        ),
    )

    @Test
    fun personenblattZeigtBiografieUndQuellentext() {
        val zeilen = personenblattZeilen(detail()).map { it.text.trim() }
        val text = zeilen.joinToString("\n")
        assertTrue("Anton Muster wurde als drittes Kind geboren." in zeilen, text)
        assertTrue("Spaeter arbeitete er als Knecht." in zeilen, text)
        assertTrue(zeilen.any { "Auch in F 235 III Nr. 17" in it && it.startsWith("Anstalt bzw. Einrichtung") }, text)
        assertTrue(zeilen.any { "Getauft am 5. März" in it && it.startsWith("Geburt") }, text)
        // "Biografie" nur als Zwischenzeile unter Notizen und als Ueberschrift der Notiz, nicht als leere Zeile unter Daten
        assertFalse(zeilen.any { it == "Biografie:" }, text)
        assertEquals(2, zeilen.count { it == "Biografie" }, text)
    }

    @Test
    fun quellentextAuchAmBildschirm() {
        val q = quellenVon(detail()).single { it.titel == "Patientenakte" }
        assertEquals(listOf("Anstalt bzw. Einrichtung (Bl. 4)"), q.wo)
        assertTrue(q.texte.single().endsWith(": Auch in F 235 III Nr. 17"), q.texte.toString())
    }

    private fun buch(o: BuchOptionen): Pair<String, List<String>> {
        val t = personText(detail().person, detail(), o, 1, BuchRegister())
        return t.laeufe.joinToString("") { it.text } to notizBloecke(t, o).map { b -> (b as Absatz).laeufe.joinToString("") { it.text } }
    }

    /** Einfacher Zeilenwechsel in der Notiz = neue Zeile im Buch (wie webtrees), Leerzeile = Absatz mit Abstand. */
    @Test
    fun buchBehaeltZeilenwechsel() {
        fun bloecke(text: String): List<Absatz> {
            val d = IndividualDetail(person = Person("I8", name = "Berta Muster", surname = "Muster", isDead = true),
                facts = listOf(FactJson("g", tag = "EVEN", label = "Biografie", notes = listOf(text))))
            return notizBloecke(personText(d.person, d, BuchOptionen(inZeilen = false), 1, BuchRegister()), BuchOptionen(inZeilen = false)).map { it as Absatz }
        }
        val text = "1901 Geburt in Musterdorf\n1907 Schule\n\n1925 Heirat\n- Kind eins\n  zweite Zeile"
        for (markdown in listOf(true, false)) {
            NotizFormat.markdown = markdown
            val b = bloecke(text)
            val zeilen = b.map { a -> a.laeufe.joinToString("") { it.text } }
            assertEquals(listOf("1901 Geburt in Musterdorf", "1907 Schule", "1925 Heirat"), zeilen.take(3), "markdown=$markdown")
            assertEquals(listOf(false, false, true), b.take(3).map { it.abstandVor }, "markdown=$markdown")
        }
    }

    @Test
    fun buchZeigtBiografieUndQuellentext() {
        val (text, notizen) = buch(BuchOptionen(inZeilen = false))
        assertTrue("Anton Muster wurde als drittes Kind geboren." in notizen, notizen.toString())
        assertTrue("Spaeter arbeitete er als Knecht." in notizen, notizen.toString())
        assertTrue("Kirchenbuch Musterdorf, Taufen 1890, Nr. 12, " in text && ": Getauft am 5. März" in text, text)
        assertTrue("Patientenakte, Bl. 4, " in text && ": Auch in F 235 III Nr. 17" in text, text)
        assertTrue("Heilanstalt Beispielberg" in text, text)
        // Die Biografie selbst ist keine Angabe im Fliesstext
        assertFalse("Biografie" in text, text)
    }

    @Test
    fun ohneQuellenKeinQuellentext() {
        val (text, notizen) = buch(BuchOptionen(quellen = false, inZeilen = false))
        assertFalse("Getauft" in text || "F 235" in text, text)
        assertTrue("Anton Muster wurde als drittes Kind geboren." in notizen, notizen.toString())
    }

    @Test
    fun nurBelegtesEreignisMitQuelle() {
        val d = detail().let { it.copy(facts = it.facts.map { f -> if (f.id == "g") f.copy(sources = listOf(SourceRef("S3", "Gedenkbuch"))) else f }) }
        val t = personText(d.person, d, BuchOptionen(inZeilen = false), 1, BuchRegister())
        val text = t.laeufe.joinToString("") { it.text }
        assertTrue(", Biografie (" in text && "Gedenkbuch" in text, text)
        val ohne = personText(d.person, d, BuchOptionen(quellen = false, inZeilen = false), 1, BuchRegister()).laeufe.joinToString("") { it.text }
        assertFalse("Biografie" in ohne, ohne)
    }
}
