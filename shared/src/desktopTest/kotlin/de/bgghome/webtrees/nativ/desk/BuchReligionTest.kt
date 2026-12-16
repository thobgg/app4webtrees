package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Issue 89 (erfundene Daten): bei juedischer Religion kein Kreuz; Platzhalter-Berufe stehen nicht im Buch, "ohne" schon. */
class BuchReligionTest {
    private fun text(reli: String?, beruf: String): String {
        val d = IndividualDetail(
            person = Person("I1", name = "Sara Muster", surname = "Muster", isDead = true),
            facts = listOfNotNull(
                FactJson("n", tag = "NAME", label = "Name", value = "Sara /Muster/"),
                reli?.let { FactJson("r", tag = "RELI", label = "Religion", value = it) },
                FactJson("o", tag = "OCCU", label = "Beruf", value = beruf),
                FactJson("d", tag = "DEAT", label = "Tod", date = DateJson("1942", 1942)),
            ),
        )
        return personText(d.person, d, BuchOptionen(inZeilen = false), 1, BuchRegister()).laeufe.joinToString("") { it.text }
    }

    @Test
    fun keinKreuzBeiJuedischerReligion() {
        for (r in listOf("israelitisch", "jüdisch", "mos.", "Jewish", "juive")) assertFalse("†" in text(r, "Händler"), r)
        assertTrue("†" in text("evangelisch", "Händler"))
        assertTrue("†" in text(null, "Händler"))
    }

    @Test
    fun platzhalterBerufFaelltWeg() {
        assertFalse(", -" in text(null, "-"), text(null, "-"))
        assertTrue(", ohne" in text(null, "ohne"))
        assertTrue(", Kind" in text(null, "Kind"))
    }
}

/** Issue 89: mit "Angaben in Zeilen" Geburt und Tod in der ersten Zeile, Religion, Beruf, Wohnort in der zweiten, der Rest in der dritten. */
class BuchZeilenTest {
    @Test
    fun angabenInZeilen() {
        val d = IndividualDetail(
            person = Person("I1", name = "Hans Muster", surname = "Muster", given = "Hans", isDead = true),
            facts = listOf(
                FactJson("r", tag = "RELI", label = "Religion", value = "evangelisch"),
                FactJson("o", tag = "OCCU", label = "Beruf", value = "Bauer"),
                FactJson("b", tag = "BIRT", label = "Geburt", date = DateJson("1850", 1850)),
                FactJson("w", tag = "RESI", label = "Wohnort", place = de.bgghome.webtrees.nativ.api.PlaceJson(name = "Testdorf")),
                FactJson("m", tag = "EVEN", label = "Ereignis", value = "Feldzug", date = DateJson("1870", 1870)),
                FactJson("f", tag = "FACT", label = "Anstalt", value = "Heilanstalt Testdorf", date = DateJson("1929", 1929)),
                FactJson("d", tag = "DEAT", label = "Tod", date = DateJson("1920", 1920)),
            ),
        )
        val t = personText(d.person, d, BuchOptionen(), 1, BuchRegister())
        val erste = t.laeufe.joinToString("") { it.text }
        assertTrue("1850" in erste && "1920" in erste && "Bauer" !in erste, erste)
        val zeilen = t.zeilen.map { z -> z.joinToString("") { it.text } }
        kotlin.test.assertEquals(3, zeilen.size, zeilen.toString())
        assertTrue(zeilen[0].startsWith("evangelisch, Bauer") && "Testdorf" in zeilen[0], zeilen[0])
        assertTrue("Feldzug" in zeilen[1] && "Heilanstalt" !in zeilen[1], zeilen[1])
        assertTrue("Heilanstalt" in zeilen[2], zeilen[2])
        // ohne Haken alles in einem Absatz wie bisher
        val fort = personText(d.person, d, BuchOptionen(inZeilen = false), 1, BuchRegister())
        assertTrue(fort.zeilen.isEmpty())
        assertTrue(fort.laeufe.joinToString("") { it.text }.contains(", evangelisch, Bauer, "))
    }
}

/** Issue 89: Ö steht im Verzeichnis bei O, nicht hinter Z; Gruppe O. */
class RegisterOrdnungTest {
    @Test
    fun umlauteBeiDenGrundbuchstaben() {
        val alt = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMAN)
            val l = listOf("Zeller", "Öttinger", "Ott", "Oberle", "ott").sortedWith(registerOrdnung())
            kotlin.test.assertEquals(listOf("Oberle", "Ott", "ott", "Öttinger", "Zeller"), l)
            kotlin.test.assertEquals("O", registerBuchstabe("Öttinger"))
            kotlin.test.assertEquals("E", registerBuchstabe("Émile"))
        } finally { java.util.Locale.setDefault(alt) }
    }
}
