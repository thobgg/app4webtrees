package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.data.Markdown
import de.bgghome.webtrees.nativ.data.MdBlock
import de.bgghome.webtrees.nativ.data.MdLauf
import de.bgghome.webtrees.nativ.data.NotizFormat
import de.bgghome.webtrees.nativ.data.notizAnzeige
import de.bgghome.webtrees.nativ.data.notizKlar
import de.bgghome.webtrees.nativ.data.notizRoh
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.desk.Zeile
import de.bgghome.webtrees.nativ.desk.notizZeilen
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Notizen als Markdown, wie webtrees sie zeigt (Voreinstellung FORMAT_TEXT = markdown). */
class MarkdownTest {
    private val notiz = """
        **Lebenslauf**

        Eltern: Anton Muster, Gastwirt, und Maria geb. Beispiel.
        Die Familie zog 1904 nach *Neustadt*.

        **Quellen**
        - Stadtarchiv, Familienregister Band 1
        - Zeitung, online: <https://www.example.org/zeitung>
        1. erste Nummer
        2. zweite Nummer

        Siehe [Gedenkbuch](https://example.org/buch#muster) und www.example.org/a_b.
    """.trimIndent()

    @AfterTest fun zuruecksetzen() { NotizFormat.markdown = false }

    @Test
    fun bloecke() {
        val b = Markdown.bloecke(notiz)
        assertEquals(MdBlock.Absatz(listOf(listOf(MdLauf("Lebenslauf", fett = true)))), b[0])
        val absatz = b[1] as MdBlock.Absatz
        assertEquals(2, absatz.zeilen.size)
        assertTrue(absatz.zeilen[1].any { it.kursiv && it.text == "Neustadt" })
        val punkte = b.filterIsInstance<MdBlock.Punkt>()
        assertEquals(listOf("•", "•", "1.", "2."), punkte.map { it.marke })
        assertEquals("https://www.example.org/zeitung", punkte[1].zeilen[0].first { it.link != null }.link)
        val letzte = (b.last() as MdBlock.Absatz).zeilen[0]
        assertEquals("https://example.org/buch#muster", letzte.first { it.text == "Gedenkbuch" }.link)
        assertEquals("https://www.example.org/a_b", letzte.first { it.text.startsWith("www.") }.link)
    }

    @Test
    fun keinMarkdownWoKeinesIst() {
        // Ein Stern ohne Gegenstueck, Unterstriche im Wort und Formeln bleiben Text
        assertEquals("5 * 3 = 15", Markdown.text(Markdown.inline("5 * 3 = 15")))
        assertEquals("snake_case_name", Markdown.text(Markdown.inline("snake_case_name")))
        assertEquals("* geb. 1901", Markdown.klartext("\\* geb. 1901"))
        assertEquals("**", Markdown.text(Markdown.inline("**")))
    }

    @Test
    fun klartextOhneZeichen() {
        val k = Markdown.klartext(notiz)
        assertFalse("**" in k || "](" in k, k)
        assertTrue("• Stadtarchiv, Familienregister Band 1\n• Zeitung" in k, k)
        assertTrue("Gedenkbuch (https://example.org/buch#muster)" in k, k)
    }

    @Test
    fun personenblattZeilen() {
        val z: List<Zeile> = notizZeilen(notiz, 2)
        assertEquals(Zeile("Lebenslauf", 2, fett = true), z[0])
        assertTrue(z.any { it.text == "Die Familie zog 1904 nach Neustadt." }, z.toString())
        assertTrue(z.any { it.text == "• Stadtarchiv, Familienregister Band 1" && it.einzug == 3 }, z.toString())
        assertFalse(z.any { "**" in it.text }, z.toString())
    }

    @Test
    fun allgemeineNotizAusDemGedcom() {
        // value: von webtrees umgesetzt und ohne Tags (Sterne und Striche fehlen), gedcomValue: wie gespeichert
        val f = FactJson("n", tag = "NOTE", value = "Lebenslauf\nPunkt eins", gedcomValue = "**Lebenslauf**\n- Punkt eins")
        assertEquals("**Lebenslauf**\n- Punkt eins", f.notizRoh)
        assertEquals("Lebenslauf\nPunkt eins", f.notizAnzeige)
        NotizFormat.markdown = true
        assertEquals("**Lebenslauf**\n- Punkt eins", f.notizAnzeige)
        assertEquals("Lebenslauf\n• Punkt eins", f.notizKlar)
        // Gemeinsame Notiz: bearbeitet wird an der Notiz selbst
        val g = FactJson("g", tag = "NOTE", value = "Text", gedcomValue = "@N1@", noteXref = "N1")
        assertEquals("Text", g.notizRoh)
    }
}
