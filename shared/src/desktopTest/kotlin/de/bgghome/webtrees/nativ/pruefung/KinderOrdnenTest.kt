package de.bgghome.webtrees.nativ.pruefung

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.ExportFamily
import de.bgghome.webtrees.nativ.api.ExportIndividual
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TreeExport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KinderOrdnenTest {
    private fun kind(x: String, geb: String?) = x to ExportIndividual(Person(xref = x, birth = geb?.let { EventJson(DateJson(gedcom = it)) }))
    private fun baum(vararg kinder: Pair<String, String?>) = TreeExport(1, kinder.associate { kind(it.first, it.second) },
        mapOf("F1" to ExportFamily("F1", children = kinder.map { it.first } + "Privat")))

    @Test
    fun nachGeburtUndUndatierteBleibenStehen() {
        // B (1855) steht vor A (1853); C hat kein Datum und bleibt an dritter Stelle, D (ABT 1850) rueckt nach vorn
        val b = baum("B" to "14 JUL 1855", "A" to "12 JAN 1853", "C" to null, "D" to "ABT 1850")
        assertEquals(listOf("D", "A", "C", "B", "Privat"), kinderNachGeburt(b, "F1"))
    }

    @Test
    fun schonRichtigOderUnbekannt() {
        assertNull(kinderNachGeburt(baum("A" to "1853", "C" to null, "B" to "1855"), "F1"))
        assertNull(kinderNachGeburt(baum("A" to "1853"), "F9"))
    }
}
