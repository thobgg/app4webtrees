package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.API_NAMES_EVENTS
import de.bgghome.webtrees.nativ.api.FactRequest
import de.bgghome.webtrees.nativ.api.LinkRequest
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.data.Altersangabe
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kein Test, sondern eine Probe gegen einen Server ab API-Stufe 48 (Testbaum der API-Tests, Person I4 in Familie F1):
 * weiterer Name mit Art, Ereignisarten hinter "Weitere …", Todesursache und Alter, Verhältnis zu den Eltern - und räumt ab.
 *   WT_NAMENPROBE=1 WT_URL=http://127.0.0.1:… WT_USER=admin WT_PASS=… WT_BAUM=testbaum ./gradlew :shared:desktopTest --rerun --tests '*NamenEreignisseProbe*'
 */
class NamenEreignisseProbe {
    private class Speicher : Ablage {
        private val m = mutableMapOf<String, Any?>()
        override fun getString(key: String, default: String?) = m[key] as? String ?: default
        override fun putString(key: String, value: String?) { m[key] = value }
        override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
        override fun putBoolean(key: String, value: Boolean) { m[key] = value }
        override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
        override fun leeren() = m.clear()
    }

    @Test fun namenEreignisseVerhaeltnis() {
        if (System.getenv("WT_NAMENPROBE") == null) return
        val tree = System.getenv("WT_BAUM") ?: "testbaum"
        val c = WtClient(Speicher(), Speicher(), "wtTux/dev (Namenprobe)").apply { baseUrl = System.getenv("WT_URL").orEmpty() }
        runBlocking {
            val info = c.login(System.getenv("WT_USER") ?: "admin", System.getenv("WT_PASS").orEmpty())
            assertTrue(info.api >= API_NAMES_EVENTS, "Server hat Stufe ${info.api}")

            // Liste: die bisherigen zuerst, der Rest hinter "Weitere …"; dazu die Auswahllisten
            val kurz = c.tags(tree, "INDI")
            val alle = c.tags(tree, "INDI", alle = true)
            assertEquals(kurz.data.map { it.tag }, alle.data.filter { it.common }.map { it.tag })
            assertTrue(alle.data.filter { !it.common }.map { it.tag }.containsAll(listOf("ADOP", "FCOM", "WILL", "PROP", "DSCR")))
            assertTrue(alle.nameTypes.map { it.value }.containsAll(listOf("BIRTH", "MARRIED", "AKA", "ESTATE")), alle.nameTypes.toString())
            assertTrue(alle.pedigrees.map { it.value }.containsAll(listOf("BIRTH", "ADOPTED", "FOSTER")))
            assertTrue(c.tags(tree, "FAM", alle = true).data.any { it.tag == "MARC" && !it.common })

            // Weiterer Name mit Art; Art am ersten Namen; der weitere lässt sich löschen
            fun namen() = runBlocking { c.individual(tree, "I4").facts.filter { it.tag == "NAME" } }
            val vorher = namen()
            assertEquals(1, vorher.size)
            c.saveFact(tree, "I4", FactRequest(tag = "NAME", value = "Karl /Probename/", type = "MARRIED"))
            c.saveFact(tree, "I4", FactRequest(factId = namen().first().id, type = "BIRTH"))
            val zwei = namen()
            assertEquals(listOf("BIRTH", "MARRIED"), zwei.map { it.type.uppercase() })
            assertEquals("Probename", zwei[1].nameParts?.surname)
            assertTrue(!zwei[1].typeLabel.isNullOrBlank())
            // Den weiteren Namen an die erste Stelle setzen (Hauptname) und wieder zurück
            c.reorder(tree, "I4", "names", listOf(zwei[1].id))
            assertEquals(listOf("MARRIED", "BIRTH"), namen().map { it.type.uppercase() })
            assertEquals("Probename", c.individual(tree, "I4").person.surname)
            c.reorder(tree, "I4", "names", listOf(zwei[0].id))
            assertEquals(listOf("BIRTH", "MARRIED"), namen().map { it.type.uppercase() })
            c.deleteFact(tree, "I4", zwei[1].id)
            c.saveFact(tree, "I4", FactRequest(factId = namen().first().id, type = ""))
            assertEquals(listOf(""), namen().map { it.type })

            // Ereignis aus "Weitere …", Todesursache und Alter in der Schreibweise des Dialogs
            c.saveFact(tree, "I4", FactRequest(tag = "WILL", date = "1899"))
            c.saveFact(tree, "I4", FactRequest(tag = "DEAT", date = "1902", cause = "Probefieber", age = Altersangabe.zuGedcom("72 J 3 M")))
            val fakten = c.individual(tree, "I4").facts
            val testament = fakten.first { it.tag == "WILL" }
            val tod = fakten.first { it.tag == "DEAT" && it.cause == "Probefieber" }
            assertTrue(testament.known && testament.label.isNotBlank() && testament.label != "WILL")
            assertEquals("72y 3m", tod.age)
            c.saveFact(tree, "I4", FactRequest(factId = tod.id, cause = ""))
            val tod2 = c.individual(tree, "I4").facts.first { it.tag == "DEAT" && it.date?.year == 1902 }
            assertNull(tod2.cause)
            assertEquals("72y 3m", tod2.age)
            c.deleteFact(tree, "I4", tod2.id)
            c.deleteFact(tree, "I4", testament.id)

            // Verhältnis zu den Eltern setzen, lesen (an der Person und am Kind der Familie), zurückstellen
            val eltern = c.individual(tree, "I4").parentFamilies.first()
            val alt = eltern.pedigree
            val elternteil = (eltern.husband ?: eltern.wife)!!.xref
            c.link(tree, LinkRequest("I4", "child", elternteil, eltern.xref, pedigree = "ADOPTED"))
            val danach = c.individual(tree, "I4").parentFamilies.first()
            assertEquals("ADOPTED", danach.pedigree)
            assertEquals("ADOPTED", danach.children.first { it.xref == "I4" }.pedigree)
            c.link(tree, LinkRequest("I4", "child", elternteil, eltern.xref, pedigree = alt.orEmpty()))
            assertEquals(alt, c.individual(tree, "I4").parentFamilies.first().pedigree)
        }
    }
}
