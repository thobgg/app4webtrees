package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.Ancestor
import de.bgghome.webtrees.nativ.api.Anniversary
import de.bgghome.webtrees.nativ.api.DescendantFamily
import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.ui.tree.BaumFeste
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ballons und Herz am Baum: nur Lebende, nur die naechsten Tage, und das Herz findet sein Paar an der Ehelinie. */
class BaumFesteTest {
    private fun p(x: String, tot: Boolean = false) = Person(xref = x, name = x, isDead = tot)
    private fun geburt(wer: Person, inTagen: Int) = Anniversary(inDays = inTagen, tag = "BIRT", xref = wer.xref, person = wer)
    private fun heirat(a: Person, b: Person, inTagen: Int) = Anniversary(inDays = inTagen, tag = "MARR", xref = "F1", couple = listOf(a, b))

    @Test
    fun nurLebendeUndNurDieNaechstenTage() {
        val feste = BaumFeste.aus(listOf(
            geburt(p("I1"), 0), geburt(p("I2"), BaumFeste.TAGE), geburt(p("I3"), BaumFeste.TAGE + 1), geburt(p("I4", tot = true), 2),
            Anniversary(inDays = 1, tag = "DEAT", xref = "I5", person = p("I5", tot = true)),
            heirat(p("I6"), p("I7"), 3), heirat(p("I8"), p("I9", tot = true), 3),
        ))
        assertEquals(setOf("I1", "I2"), feste.geburtstage.keys)
        assertNotNull(feste.hochzeitstag("I7" to "I6"), "Reihenfolge der Partner ist gleich")
        assertNull(feste.hochzeitstag("I8" to "I9"), "ein Partner ist tot")
        assertNull(feste.hochzeitstag(null))
        assertTrue(BaumFeste.aus(emptyList()).leer)
    }

    @Test
    fun ehelinienKennenIhrPaarUndDasZeichenWirdGetroffen() {
        val ich = p("I1"); val frau = p("I2"); val vater = p("I3"); val mutter = p("I4")
        val layout = TreeLayout.build(
            Pedigree(root = "I1", generations = 2, ancestors = listOf(Ancestor(1, ich), Ancestor(2, vater), Ancestor(3, mutter))),
            DescendantNode(ich, listOf(DescendantFamily("F1", spouse = frau, children = listOf(DescendantNode(p("I5")))))), false, emptyMap(),
        )
        val paare = layout.connectors.filter { it.spouse }.map { c -> c.paar!!.let { setOf(it.first, it.second) } }.toSet()
        assertEquals(setOf(setOf("I1", "I2"), setOf("I3", "I4")), paare)

        val feste = BaumFeste.aus(listOf(heirat(ich, frau, 2), geburt(mutter, 5)))
        val ehe = layout.connectors.first { it.spouse && it.paar == ("I1" to "I2") }
        assertEquals("MARR", feste.at(layout, ehe.ringMitte.first, ehe.ringMitte.second)?.tag)
        val karte = layout.boxes.first { it.person.xref == "I4" }
        assertEquals("BIRT", feste.at(layout, karte.right - 10f, karte.y - 20f)?.tag)
        assertNull(feste.at(layout, karte.centerX, karte.centerY), "auf der Karte selbst kein Hinweis")
    }
}
