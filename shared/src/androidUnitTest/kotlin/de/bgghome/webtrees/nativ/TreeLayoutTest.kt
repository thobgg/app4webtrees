package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.api.Ancestor
import de.bgghome.webtrees.nativ.api.DescendantFamily
import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.ui.tree.Sibling
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeLayoutTest {

    private fun p(xref: String, sex: String = "M") = Person(xref = xref, name = xref, sex = sex)

    /** Mittelperson mit zwei Ehen, Kindern, Enkeln; Ahnen lueckenhaft (Mutter fehlt, Grossvater ohne Eltern). */
    private fun sample(canEdit: Boolean, siblings: Map<String, List<Sibling>> = emptyMap(), cousins: Boolean = false, cousinSpouses: Boolean = false): TreeLayout {
        val pedigree = Pedigree(
            root = "I1", generations = 4,
            ancestors = listOf(
                Ancestor(1, p("I1")), Ancestor(2, p("I2")), Ancestor(4, p("I4")), Ancestor(5, p("I5", "F")),
                Ancestor(8, p("I8")), Ancestor(9, p("I9", "F")), Ancestor(11, p("I11", "F")),
            ),
        )
        val grandchildren = listOf(DescendantNode(p("G1")), DescendantNode(p("G2")), DescendantNode(p("G3")))
        val descendants = DescendantNode(
            p("I1"),
            listOf(
                DescendantFamily("F1", spouse = p("S1", "F"), children = listOf(
                    DescendantNode(p("C1"), listOf(DescendantFamily("F3", spouse = p("S3", "F"), children = grandchildren))),
                    DescendantNode(p("C2", "F")),
                )),
                DescendantFamily("F2", spouse = p("S2", "F"), children = listOf(DescendantNode(p("C3")))),
            ),
        )

        return TreeLayout.build(pedigree, descendants, canEdit, siblings, cousins, cousinSpouses)
    }

    private fun assertNoOverlap(layout: TreeLayout) {
        val boxes = layout.boxes
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]; val b = boxes[j]
            val apart = a.right <= b.x || b.right <= a.x ||
                a.y + TreeLayout.BOX_H <= b.y || b.y + TreeLayout.BOX_H <= a.y
            assertTrue("Ueberlappung: ${a.person.xref} / ${b.person.xref}", apart)
        }
    }

    @Test
    fun readOnlyTreeHasEveryPersonOnce() {
        val layout = sample(canEdit = false)

        assertNoOverlap(layout)
        // 7 Ahnen (inkl. Mittelperson) + 3 Partner + 3 Kinder + 3 Enkel
        assertEquals(16, layout.boxes.size)
        assertEquals(1, layout.boxes.count { it.isFocus })
        assertEquals(layout.boxes.size, layout.boxes.map { it.person.xref }.toSet().size)
    }

    @Test
    fun editableTreeHasNoGhostCardsOnlyPlusTabs() {
        val layout = sample(canEdit = true)

        assertNoOverlap(layout)
        // Bearbeiter sehen dieselben Karten wie Leser - Verwandte kommen ueber die "+"-Lasche jeder Karte
        assertEquals(sample(canEdit = false).boxes, layout.boxes)
        assertTrue(layout.boxes.all { layout.hasPlus(it) })
        assertTrue(sample(canEdit = false).boxes.none { sample(canEdit = false).hasPlus(it) })
        // Die Lasche haengt an der Unterkante und ist dort treffbar
        val focus = layout.focus
        assertEquals("I1", layout.plusAt(focus.centerX, focus.bottom)?.person?.xref)
    }

    @Test
    fun generationsAreRowsAndFocusSitsBetweenParentsAndChildren() {
        val layout = sample(canEdit = false)
        val y = layout.boxes.associate { it.person.xref to it.y }

        assertTrue(y.getValue("I8") < y.getValue("I4"))
        assertTrue(y.getValue("I4") < y.getValue("I2"))
        assertTrue(y.getValue("I2") < y.getValue("I1"))
        assertEquals(y.getValue("I1"), y.getValue("S1"), 0.01f)
        assertTrue(y.getValue("I1") < y.getValue("C1"))
        assertTrue(y.getValue("C1") < y.getValue("G1"))
        assertEquals(y.getValue("I8"), y.getValue("I11"), 0.01f)
    }

    @Test
    fun siblingsSitBesideTheirPersonOnTheSameRow() {
        // Zwei Geschwister der Mittelperson (eines verheiratet), ein Bruder des Vaters, eine Schwester der Grossmutter I5
        val layout = sample(
            canEdit = true,
            siblings = mapOf(
                "I1" to listOf(Sibling(p("B1")), Sibling(p("B2", "F"), listOf(p("B2S")))),
                "I2" to listOf(Sibling(p("U1"))),
                "I5" to listOf(Sibling(p("A1", "F"), listOf(p("A1S")))),
            ),
        )
        assertNoOverlap(layout)

        val box = layout.boxes.filter { it.person != null }.associateBy { it.person.xref }
        // Mittelperson und Vater: Geschwister links; Mutter-Seite (I5): rechts
        assertEquals(box.getValue("I1").y, box.getValue("B1").y, 0.01f)
        assertTrue(box.getValue("B2").x < box.getValue("B1").x || box.getValue("B1").x < box.getValue("I1").x)
        assertTrue(box.getValue("B2S").x > box.getValue("B2").x && box.getValue("B2S").x < box.getValue("I1").x)
        assertTrue(box.getValue("U1").x < box.getValue("I2").x && box.getValue("U1").y == box.getValue("I2").y)
        assertTrue(box.getValue("A1").x > box.getValue("I5").x && box.getValue("A1S").x > box.getValue("A1").x)
        // Ohne Mutter im Baum steht der Vater mittig ueber der Mittelperson - kein Platzhalter schiebt ihn zur Seite
        assertEquals(box.getValue("I1").centerX, box.getValue("I2").centerX, 0.01f)
        assertTrue(layout.boxes.all { it.x >= 0 && it.right <= layout.width })
    }

    @Test
    fun cousinsHangBelowTheirParentsWithoutTouchingTheFocusRow() {
        // Onkel U1 mit drei Kindern (breiter als seine Karte), Tante A1 (Schwester der fehlenden Mutter gibt es nicht ->
        // Cousins nur vaeterlicherseits); die Mittelperson hat selbst zwei Geschwister in derselben Reihe.
        val siblings = mapOf(
            "I1" to listOf(Sibling(p("B1")), Sibling(p("B2", "F"), listOf(p("B2S")))),
            "I2" to listOf(Sibling(p("U1"), listOf(p("U1S", "F")), listOf(p("K1"), p("K2"), p("K3")))),
        )
        val without = sample(canEdit = true, siblings = siblings, cousins = false)
        val with = sample(canEdit = true, siblings = siblings, cousins = true)
        assertNoOverlap(without)
        assertNoOverlap(with)

        assertNull(without.boxes.firstOrNull { it.person.xref == "K1" })

        val box = with.boxes.filter { it.person != null }.associateBy { it.person.xref }
        // Cousins in der Reihe der Mittelperson, unter dem Onkel, links von deren Geschwistern
        listOf("K1", "K2", "K3").forEach { assertEquals(box.getValue("I1").y, box.getValue(it).y, 0.01f) }
        assertTrue(box.getValue("K3").x + TreeLayout.BOX_W <= box.getValue("B1").x)
        assertTrue(box.getValue("K1").x < box.getValue("K2").x && box.getValue("K2").x < box.getValue("K3").x)
        assertTrue(box.getValue("K1").y > box.getValue("U1").y)
        assertTrue(with.boxes.all { it.x >= 0 && it.right <= with.width })
    }

    @Test
    fun cousinSpousesSitBesideTheCousinsOnlyWhenWanted() {
        // Onkel U1 mit zwei Kindern; K1 ist zweimal verheiratet, K2 ledig (Issue 33)
        val siblings = mapOf(
            "I2" to listOf(Sibling(p("U1"), listOf(p("U1S", "F")), listOf(p("K1"), p("K2")), mapOf("K1" to listOf(p("K1S", "F"), p("K1T", "F"))))),
        )
        val without = sample(canEdit = true, siblings = siblings, cousins = true)
        val with = sample(canEdit = true, siblings = siblings, cousins = true, cousinSpouses = true)
        val offWithoutCousins = sample(canEdit = true, siblings = siblings, cousins = false, cousinSpouses = true)
        assertNoOverlap(without)
        assertNoOverlap(with)

        // Ohne die Einstellung keine Partnerkarten, auch nicht ohne Cousins
        assertNull(without.boxes.firstOrNull { it.person?.xref == "K1S" })
        assertNull(offWithoutCousins.boxes.firstOrNull { it.person?.xref == "K1" || it.person?.xref == "K1S" })

        val box = with.boxes.filter { it.person != null }.associateBy { it.person.xref }
        // Partner in der Reihe des Cousins; bei zwei Ehen der erste links, der zweite rechts daneben, dann erst der naechste Cousin
        listOf("K1S", "K1T").forEach { assertEquals(box.getValue("K1").y, box.getValue(it).y, 0.01f) }
        assertEquals(box.getValue("K1S").x + TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP, box.getValue("K1").x, 0.01f)
        assertEquals(box.getValue("K1").x + TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP, box.getValue("K1T").x, 0.01f)
        assertTrue(box.getValue("K1T").x + TreeLayout.BOX_W <= box.getValue("K2").x)
        // Die Verbindungen Cousin-Partner sind Partnerlinien
        assertTrue(with.connectors.any { it.spouse && it.points.first().first == box.getValue("K1").x + TreeLayout.BOX_W })
        assertTrue(with.connectors.any { it.spouse && it.points.last().first == box.getValue("K1").x })
        assertTrue(with.boxes.all { it.x >= 0 && it.right <= with.width })
    }

    @Test
    fun childrenAndSpousesKeepTheirOrder() {
        val layout = sample(canEdit = false)
        val box = layout.boxes.associateBy { it.person.xref }

        // Zwei Partner: der erste links, der zweite rechts der Person - jede Ehelinie kurz, keine durch eine fremde Karte.
        // Die Kinder der ersten Verbindung stehen links von denen der zweiten.
        assertTrue(box.getValue("S1").x < box.getValue("I1").x && box.getValue("I1").x < box.getValue("S2").x)
        assertEquals(TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP, box.getValue("I1").x - box.getValue("S1").x, 0.01f)
        assertEquals(TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP, box.getValue("S2").x - box.getValue("I1").x, 0.01f)
        assertTrue(box.getValue("C1").x < box.getValue("C2").x && box.getValue("C2").x < box.getValue("C3").x)
        assertTrue(box.getValue("G1").x < box.getValue("G2").x && box.getValue("G2").x < box.getValue("G3").x)
        // Vater links von der Mutter, in jeder Reihe
        assertTrue(box.getValue("I4").x < box.getValue("I5").x)
        assertTrue(box.getValue("I8").x < box.getValue("I9").x && box.getValue("I9").x < box.getValue("I11").x)
        // Der Enkel-Block steht unter seinem Vater C1, nicht unter der Mittelperson
        val enkelMitte = (box.getValue("G1").centerX + box.getValue("G3").centerX) / 2
        assertEquals(box.getValue("C1").centerX, enkelMitte, TreeLayout.BOX_W)
    }

    @Test
    fun layoutIsDeterministic() {
        val a = sample(canEdit = true)
        val b = sample(canEdit = true)

        assertEquals(a.boxes, b.boxes)
        assertEquals(a.connectors, b.connectors)
        assertEquals(a.width, b.width, 0f)
        // Eine leere Geschwister-Tabelle aendert nichts
        assertEquals(a.boxes, sample(canEdit = true, siblings = emptyMap()).boxes)
    }

    @Test
    fun topRowOffersExpandingWhenParentsExistButAreNotLoaded() {
        val pedigree = Pedigree(
            root = "I1", generations = 2,
            ancestors = listOf(
                Ancestor(1, p("I1")),
                Ancestor(2, p("I2"), hasParents = true),
                Ancestor(3, p("I3", "F"), hasParents = false),
            ),
        )
        val layout = TreeLayout.build(pedigree, DescendantNode(p("I1")), canEdit = true)
        assertNoOverlap(layout)

        val father = layout.boxes.first { it.person.xref == "I2" }
        val mother = layout.boxes.first { it.person.xref == "I3" }
        assertTrue(father.canExpand)
        assertEquals(2, father.ahnen)
        // Die Mutter hat keine Eltern: kein Symbol
        assertTrue(!mother.canExpand)
        // Das Symbol sitzt mittig ueber der Karte und ist dort treffbar - daneben nicht
        assertEquals("I2", layout.expandAt(father.centerX, father.y - TreeLayout.EXPAND_OFFSET)?.person?.xref)
        assertNull(layout.expandAt(father.centerX + 60, father.y - TreeLayout.EXPAND_OFFSET))
    }

    @Test
    fun expandingAddsARowAboveAndRemovesTheSymbol() {
        // So baut das View-Model den Baum nach "nach oben aufklappen": die Ahnen von Platz 2 kommen als 4 und 5 dazu.
        val before = Pedigree(root = "I1", generations = 2, ancestors = listOf(Ancestor(1, p("I1")), Ancestor(2, p("I2"), hasParents = true)))
        val after = before.copy(ancestors = before.ancestors + listOf(Ancestor(4, p("I4"), hasParents = true), Ancestor(5, p("I5", "F"))))

        val expanded = TreeLayout.build(after, DescendantNode(p("I1")), canEdit = false)
        assertNoOverlap(expanded)

        val box = expanded.boxes.associateBy { it.person.xref }
        assertTrue(!box.getValue("I2").canExpand)
        assertTrue(box.getValue("I4").canExpand)
        assertTrue(box.getValue("I4").y < box.getValue("I2").y && box.getValue("I2").y < box.getValue("I1").y)
        assertEquals(box.getValue("I4").y, box.getValue("I5").y, 0.01f)
        // Die Eltern von I2 stehen als Paar nebeneinander; da I2 ein Vater ist, ragen sie nicht ueber seine Karte nach
        // rechts zur Mutter hin hinaus (die Ahnen der Mutter haben dort ihren Platz)
        assertEquals(TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP, box.getValue("I5").x - box.getValue("I4").x, 0.01f)
        assertTrue(box.getValue("I5").right <= box.getValue("I2").right)
    }

    @Test
    fun privatePeopleGetNoPlus() {
        val pedigree = Pedigree(
            root = "I1", generations = 2,
            ancestors = listOf(Ancestor(1, p("I1")), Ancestor(2, Person(xref = "I2", name = "Privat", isPrivate = true))),
        )
        val layout = TreeLayout.build(pedigree, DescendantNode(p("I1")), canEdit = true)

        val father = layout.boxes.first { it.person.xref == "I2" }
        assertTrue(!layout.hasPlus(father))
        assertNull(layout.plusAt(father.centerX, father.bottom))

        val focus = layout.focus
        assertTrue(layout.hasPlus(focus))
        assertEquals("I1", layout.plusAt(focus.centerX, focus.bottom)?.person?.xref)
    }

    @Test
    fun siblingsOfTheTopRowAreDrawnWithoutAParentLine() {
        // Geschwister gibt es nur, wenn die Eltern geladen wurden - kommt trotzdem eine Gruppe fuer die oberste
        // Reihe, wird sie gezeichnet, aber nicht an eine Linie gehaengt.
        val pedigree = Pedigree(root = "I1", generations = 1, ancestors = listOf(Ancestor(1, p("I1"))))
        val layout = TreeLayout.build(pedigree, DescendantNode(p("I1")), canEdit = false, siblings = mapOf("I1" to listOf(Sibling(p("B1")))))
        assertNoOverlap(layout)

        val box = layout.boxes.associateBy { it.person.xref }
        assertEquals(box.getValue("I1").y, box.getValue("B1").y, 0.01f)
        assertTrue(box.getValue("B1").x + TreeLayout.BOX_W + TreeLayout.SIBLING_GAP <= box.getValue("I1").x + 0.01f)
        assertTrue(layout.connectors.isEmpty())
    }

    @Test
    fun tapHitsTheRightBox() {
        val layout = sample(canEdit = false)
        val box = layout.boxes.first { it.person.xref == "C3" }

        assertEquals("C3", layout.boxAt(box.centerX, box.centerY)?.person?.xref)
        assertNull(layout.boxAt(-5f, -5f))
        assertTrue(layout.width > 0 && layout.height > 0)
        assertTrue(layout.boxes.all { it.x >= 0 && it.y >= 0 && it.right <= layout.width })
    }

    /** Abschnitte aller Linien ohne Ehelinien, mit ihrem Anfangspunkt (= Familienknoten). */
    private fun abschnitte(l: TreeLayout) = l.connectors.filter { !it.spouse }.flatMap { c -> c.points.zipWithNext().map { (a, b) -> Triple(c.points.first(), a, b) } }

    @Test
    fun childLinesStartAtTheFamilyNodeUpAndDown() {
        val siblings = mapOf("I4" to listOf(Sibling(p("U4"))))
        val layout = sample(canEdit = false, siblings = siblings)
        val box = layout.boxes.associateBy { it.person.xref }
        // Nach oben: I4 und sein Bruder U4 haengen an der Mitte der Ehelinie von I8 und I9
        val mitte = (box.getValue("I8").right + box.getValue("I9").x) / 2
        listOf("I4", "U4").forEach { k ->
            val kind = box.getValue(k)
            assertNotNull(k, layout.connectors.firstOrNull { c -> !c.spouse && c.points.first().first == mitte && c.points.last() == (kind.centerX to kind.y) })
        }
        // Nach unten: die Kinder von I1 und S1 haengen an der Mitte zwischen S1 und I1
        val unten = (box.getValue("S1").right + box.getValue("I1").x) / 2
        listOf("C1", "C2").forEach { k ->
            val kind = box.getValue(k)
            assertNotNull(k, layout.connectors.firstOrNull { c -> !c.spouse && c.points.first().first == unten && c.points.last() == (kind.centerX to kind.y) })
        }
        // Ein Elternteil allein: die Linie beginnt an seiner Unterkante (I2 ohne Mutter ueber I1)
        val i2 = box.getValue("I2")
        assertNotNull(layout.connectors.firstOrNull { c -> !c.spouse && c.points.first() == (i2.centerX to i2.bottom) })
    }

    @Test
    fun threeMarriagesKeepChildrenUnderTheirParentsWithoutCrossingLines() {
        // Drei Ehen mit je drei Kindern: Partner abwechselnd links und rechts, die Kinder jeder Ehe unter ihrem Knoten,
        // in derselben Reihenfolge von links nach rechts wie die Knoten, und keine Linie kreuzt die Schiene einer anderen Ehe.
        fun kinder(vor: String) = (1..3).map { DescendantNode(p("$vor$it")) }
        val descendants = DescendantNode(p("I1"), listOf(
            DescendantFamily("F1", spouse = p("S1", "F"), children = kinder("A")),
            DescendantFamily("F2", spouse = p("S2", "F"), children = kinder("B")),
            DescendantFamily("F3", spouse = p("S3", "F"), children = kinder("C")),
        ))
        val layout = TreeLayout.build(Pedigree(root = "I1", generations = 1, ancestors = listOf(Ancestor(1, p("I1")))), descendants, canEdit = false)
        assertNoOverlap(layout)
        val box = layout.boxes.associateBy { it.person.xref }
        // S3 (dritte Ehe) steht links aussen, S1 links innen, S2 rechts: also Kinder C, dann A, dann B
        assertTrue(box.getValue("S3").x < box.getValue("S1").x && box.getValue("S1").x < box.getValue("I1").x && box.getValue("I1").x < box.getValue("S2").x)
        assertTrue(box.getValue("C3").right <= box.getValue("A1").x && box.getValue("A3").right <= box.getValue("B1").x)
        val segs = abschnitte(layout)
        val kreuz = segs.filter { (_, a, b) -> a.first == b.first }.flatMap { (fa, a, b) ->
            segs.filter { (fb, c, d) -> fa != fb && c.second == d.second && c.second > minOf(a.second, b.second) && c.second < maxOf(a.second, b.second) &&
                a.first > minOf(c.first, d.first) && a.first < maxOf(c.first, d.first) }
        }
        assertTrue("Kreuzungen: $kreuz", kreuz.isEmpty())
    }

    @Test
    fun descendantsUseTheRowContourNotTheWidestRow() {
        // C1 hat viele Enkel, C2 keine: C2 darf in seiner Reihe dicht neben C1 stehen, auch wenn darunter die Enkel breiter sind
        val enkel = (1..6).map { DescendantNode(p("G$it")) }
        val descendants = DescendantNode(p("I1"), listOf(DescendantFamily("F1", children = listOf(
            DescendantNode(p("C1"), listOf(DescendantFamily("F2", children = enkel))),
            DescendantNode(p("C2")),
        ))))
        val layout = TreeLayout.build(Pedigree(root = "I1", generations = 1, ancestors = listOf(Ancestor(1, p("I1")))), descendants, canEdit = false)
        assertNoOverlap(layout)
        val box = layout.boxes.associateBy { it.person.xref }
        assertEquals(TreeLayout.H_GAP, box.getValue("C2").x - box.getValue("C1").right, 0.01f)
    }

    @Test
    fun outerMarriagesBowOverTheInnerCardInsteadOfCrossingIt() {
        // Vier Ehen: die dritte und vierte Partnerin stehen aussen. Ihre Ehelinien laufen als Bogen ueber die inneren Karten,
        // keine Linie durch eine Karte; die Ringe und der Abgang zu den Kindern sitzen in der Luecke vor der Partnerin.
        val descendants = DescendantNode(p("I1"), (1..4).map { n ->
            DescendantFamily("F$n", spouse = p("S$n", "F"), children = listOf(DescendantNode(p("K$n"))))
        })
        val layout = TreeLayout.build(Pedigree(root = "I1", generations = 1, ancestors = listOf(Ancestor(1, p("I1")))), descendants, canEdit = false)
        assertNoOverlap(layout)
        val box = layout.boxes.associateBy { it.person.xref }
        val alle = layout.connectors.flatMap { c -> c.points.zipWithNext() }
        val durch = alle.flatMap { (a, b) ->
            layout.boxes.filter { bx ->
                val r = 1f
                if (a.first == b.first) a.first > bx.x + r && a.first < bx.right - r && minOf(a.second, b.second) < bx.bottom - r && maxOf(a.second, b.second) > bx.y + r
                else a.second > bx.y + r && a.second < bx.bottom - r && minOf(a.first, b.first) < bx.right - r && maxOf(a.first, b.first) > bx.x + r
            }.map { it.person.xref }
        }
        assertTrue("Linie durch Karte: $durch", durch.isEmpty())
        // S3 links aussen: Ringe in der Luecke zwischen S3 und S1, dort beginnt auch die Linie zu K3
        val s3 = box.getValue("S3")
        val ring = layout.connectors.single { it.spouse && it.points.last().first == s3.right }.ringMitte
        assertEquals(s3.right + TreeLayout.SPOUSE_GAP / 2, ring.first, 0.01f)
        val k3 = box.getValue("K3")
        assertNotNull(layout.connectors.firstOrNull { !it.spouse && it.points.first() == ring && it.points.last() == (k3.centerX to k3.y) })
        // Die beiden Boegen (links zu S3, rechts zu S4) beruehren sich nicht
        val boegen = layout.connectors.filter { it.spouse && it.points.size > 2 }
        assertEquals(2, boegen.size)
    }
}
