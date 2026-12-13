package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.Ancestor
import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.DescendantFamily
import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.Person
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class VbildTest {
    private fun p(x: String, sex: String = "M", tag: Int = 0) = Person(xref = x, name = x, sex = sex, birth = if (tag > 0) EventJson(DateJson(text = "$tag", jd = tag)) else null)
    private val heirat = EventJson(DateJson(text = "1. Mai 1850", jd = 2396879))

    /** Vater V mit zwei Frauen: M (Kinder K, G) und S (Kind H); K hat Frau F und Kind E. */
    private fun graph(): VbildGraph {
        val s = VbildSammler("K")
        s.ahnen(Pedigree(root = "K", generations = 2, ancestors = listOf(
            Ancestor(1, p("K", tag = 20), siblings = listOf(p("G", "F", 10)), parentsMarriage = heirat), Ancestor(2, p("V")), Ancestor(3, p("M", "F")),
        )), geschwister = true)
        s.nachkommen(DescendantNode(p("K", tag = 20), listOf(DescendantFamily("F9", p("F", "F"), null, listOf(DescendantNode(p("E", tag = 40)))))), 1)
        s.nachkommen(DescendantNode(p("V"), listOf(
            DescendantFamily("F1", p("M", "F"), null, listOf(DescendantNode(p("K", tag = 20)), DescendantNode(p("G", "F", 10), listOf(DescendantFamily("F5", p("X"), null))))),
            DescendantFamily("F2", p("S", "F"), null, listOf(DescendantNode(p("H", tag = 30)))),
        )), 1)
        return s.fertig()
    }

    @Test
    fun dieselbeEheAusMehrerenAbfragenWirdEine() {
        val g = graph()
        assertEquals(setOf("K", "G", "V", "M", "F", "E", "S", "H", "X"), g.personen.keys)
        // V+M (aus Ahnen und aus den Nachkommen des Vaters), V+S, K+F, X+G
        assertEquals(4, g.ehen.size)
        val eltern = g.ehen.single { it.partner.toSet() == setOf("V", "M") }
        assertEquals(listOf("V", "M"), eltern.partner, "Mann vor Frau")
        assertEquals(listOf("G", "K"), eltern.kinder, "Kinder nach Geburt")
        assertNotNull(eltern.heirat, "die Heirat aus der Ahnenabfrage bleibt")
        assertEquals(listOf("H"), g.ehen.single { it.partner.toSet() == setOf("V", "S") }.kinder)
        assertTrue(g.ehen.single { it.partner.toSet() == setOf("X", "G") }.kinder.isEmpty())
    }

    @Test
    fun tiefeNullZeigtDieEheOhneKinder() {
        val s = VbildSammler("K")
        s.nachkommen(DescendantNode(p("K"), listOf(DescendantFamily("F9", p("F", "F"), null, listOf(DescendantNode(p("E")))))), 0)
        val g = s.fertig()
        assertEquals(setOf("K", "F"), g.personen.keys)
        assertTrue(g.ehen.single().kinder.isEmpty())
    }

    @Test
    fun beschreibungNenntJedeKanteUndDieLinienform() {
        val g = graph()
        val dot = VbildAnordnung.dot(g, eckig = false)
        assertTrue("splines=spline" in dot && "rankdir=LR" in dot && "ordering=out" in dot)
        assertTrue("splines=ortho" in VbildAnordnung.dot(g, eckig = true))
        // Je Partner und je Kind eine Kante
        assertEquals(g.ehen.sumOf { it.partner.size + it.kinder.size }, Regex(" -> ").findAll(dot).count())
        // Feste Groessen mit Punkt als Dezimalzeichen, auch bei deutscher Sprache
        assertTrue("width=3.4722" in dot, dot)
    }

    @Test
    fun antwortWirdZuKartenFeldernUndLinien() {
        val g = graph()
        val erste = g.ehen.first()
        val json = """{"name":"G","bb":"0,0,600,400","objects":[
            {"_gvid":0,"name":"p0","pos":"125,369"},{"_gvid":1,"name":"${erste.id}","pos":"400,200"}],
            "edges":[{"_gvid":0,"tail":0,"head":1,"pos":"250,369 300,369 300,200 318,200"}]}"""
        val plan = VbildAnordnung.lesen(json, g)
        assertEquals(600f + 2 * VbildAnordnung.RAND, plan.breite)
        val k = plan.karten.single()
        assertEquals("K", k.person.xref)
        assertEquals(VbildAnordnung.RAND, k.x)
        assertEquals(VbildAnordnung.RAND, k.y, "y laeuft im Bild nach unten")
        assertEquals(k, plan.mitte)
        assertEquals(k, plan.karteBei(k.x + 5, k.y + 5))
        assertEquals(VbildAnordnung.EHE_W, plan.ehen.single().w, "Ehe mit Datum: grosses Feld")
        assertEquals(4, plan.linien.single().size)
    }

    @Test
    fun wahlUebernimmtNurGueltigeWerte() {
        assertEquals(VbildWahl(3, 1, false, true), VbildWahl.lesen("3;1;false;true"))
        assertEquals(VbildWahl(), VbildWahl.lesen(null))
        assertEquals(VbildWahl(ahnen = VbildWahl.MAX_AHNEN), VbildWahl.lesen("99;x"))
    }

    /** Laeuft nur, wenn das Anordnungsprogramm da ist (WTAND_DOT oder im Suchpfad). */
    @Test
    fun anordnenLiefertJedePersonUndJedeEhe() {
        if (VbildGraphviz.programm == null) return
        val g = graph()
        val plan = VbildAnordnung.lesen(VbildGraphviz.anordnen(VbildAnordnung.dot(g, eckig = false)), g)
        assertEquals(g.personen.size, plan.karten.size)
        assertEquals(g.ehen.size, plan.ehen.size)
        assertEquals(g.ehen.sumOf { it.partner.size + it.kinder.size }, plan.linien.size)
        // Zeit von links nach rechts: die Eltern stehen links von der Mittelperson, das Kind rechts
        fun x(xref: String) = plan.karten.single { it.person.xref == xref }.x
        assertTrue(x("V") < x("K") && x("K") < x("E"))
        // Karten ueberlappen nicht
        for (a in plan.karten) for (b in plan.karten) if (a !== b) assertTrue(a.x + a.w <= b.x || b.x + b.w <= a.x || a.y + a.h <= b.y || b.y + b.h <= a.y)
    }
}
