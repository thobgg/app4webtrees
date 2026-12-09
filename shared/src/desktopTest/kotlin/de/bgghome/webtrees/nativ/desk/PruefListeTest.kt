package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.pruefung.RegelGruppe
import de.bgghome.webtrees.nativ.pruefung.Regelkatalog
import kotlin.test.Test
import kotlin.test.assertEquals

class PruefListeTest {
    @Test
    fun nurPruefungenMitTreffern() {
        val g = Regelkatalog.alle.first().gruppe
        val alle = Regelkatalog.alle.filter { it.gruppe == g }
        val mit = alle.first().id
        val gewaehlt = alle.last().id
        val offen = { id: String -> if (id == mit) 3 else 0 }
        assertEquals(alle, regelnDerListe(g, false, null, offen))
        assertEquals(alle, regelnDerListe(g, true, null, null))
        assertEquals(listOf(mit), regelnDerListe(g, true, null, offen).map { it.id })
        assertEquals(listOf(mit, gewaehlt).distinct(), regelnDerListe(g, true, gewaehlt, offen).map { it.id })
        assertEquals(emptyList(), RegelGruppe.entries.filter { it != g }.flatMap { regelnDerListe(it, true, null, offen) })
    }
}
