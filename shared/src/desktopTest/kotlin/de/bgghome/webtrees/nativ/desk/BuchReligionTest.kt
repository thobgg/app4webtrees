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
        return personText(d.person, d, BuchOptionen(), 1, BuchRegister()).laeufe.joinToString("") { it.text }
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
