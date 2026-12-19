package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.FamilyJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ElternVerknuepfenTest {
    private val emmanuel = Person("I3", "Emmanuel Dupond")
    private val edouard = Person("I1", "Edouard Dupond")
    private val marie = Person("I2", "Marie Duchemin")
    private val theophile = Person("I4", "Théophile Dupond")

    // Emmanuel ist bisher nur Kind von Edouard (F2); Edouard und Marie haben schon F1 mit Théophile
    private fun kind(f2: FamilyJson = FamilyJson("F2", husband = edouard, children = listOf(emmanuel))) = IndividualDetail(emmanuel, parentFamilies = listOf(f2))
    private val marieDetail = IndividualDetail(marie, spouseFamilies = listOf(FamilyJson("F1", husband = edouard, wife = marie, spouse = edouard, children = listOf(theophile))))

    @Test
    fun kindKommtInDieGemeinsameFamilie() {
        assertEquals("F2" to "F1", zielFamilie("mother", kind(), marieDetail))
    }

    @Test
    fun sonstBleibtEsBeimUeblichen() {
        assertNull(zielFamilie("father", kind(), marieDetail), "Vater ist schon da")
        assertNull(zielFamilie("mother", kind(FamilyJson("F2", husband = edouard, children = listOf(emmanuel, theophile))), marieDetail), "Geschwister in F2")
        assertNull(zielFamilie("mother", kind(FamilyJson("F2", husband = edouard, children = listOf(emmanuel), marriage = EventJson(date = de.bgghome.webtrees.nativ.api.DateJson(text = "1790", gedcom = "1790")))), marieDetail), "F2 hat eine Heirat")
        assertNull(zielFamilie("mother", IndividualDetail(emmanuel), marieDetail), "noch keine Elternfamilie")
        assertNull(zielFamilie("mother", kind(), IndividualDetail(marie)), "keine gemeinsame Familie")
        val zwei = IndividualDetail(marie, spouseFamilies = marieDetail.spouseFamilies + FamilyJson("F5", husband = edouard, wife = marie, spouse = edouard))
        assertNull(zielFamilie("mother", kind(), zwei), "zwei gemeinsame Familien: unklar")
    }
}
