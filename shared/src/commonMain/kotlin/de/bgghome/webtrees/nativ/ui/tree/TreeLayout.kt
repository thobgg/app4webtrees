package de.bgghome.webtrees.nativ.ui.tree

import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.Person

/**
 * Ein Geschwister einer Person im Baum, mit seinen Partnern (rechts daneben) und Kindern. Die Kinder werden nur fuer
 * die Geschwister der Eltern gezeichnet - das sind die Cousins der Mittelperson; [childSpouses] sind deren Partner
 * (Kennung des Kindes -> Partner), gezeichnet nur mit der Einstellung "Partner der Cousins zeigen" (Issue 33).
 */
data class Sibling(
    val person: Person,
    val spouses: List<Person> = emptyList(),
    val children: List<Person> = emptyList(),
    val childSpouses: Map<String, List<Person>> = emptyMap(),
)

/** Eine Karte im Baum. Koordinaten in dp, linke obere Ecke. */
data class TreeBox(
    val person: Person,
    val x: Float,
    val y: Float,
    val isFocus: Boolean = false,
    /** Kekule-Nummer (nur Ahnen): 1 = Mittelperson, 2 = Vater, 3 = Mutter ... */
    val ahnen: Int? = null,
    /** Diese Person hat Eltern, die noch nicht geladen sind -> "weiter nach oben"-Symbol ueber der Karte. */
    val canExpand: Boolean = false,
    /** Unter dieser Person gibt es Nachkommen, die noch nicht geladen sind -> "weiter nach unten"-Symbol unter der Karte. */
    val canExpandDown: Boolean = false,
    /** Von Hand aufgeklappt -> Symbol zum Zuklappen an derselben Stelle. */
    val canCollapse: Boolean = false,
) {
    val centerX get() = x + TreeLayout.BOX_W / 2
    val centerY get() = y + TreeLayout.BOX_H / 2
    val bottom get() = y + TreeLayout.BOX_H
    val right get() = x + TreeLayout.BOX_W

    fun contains(px: Float, py: Float) = px >= x && px <= right && py >= y && py <= y + TreeLayout.BOX_H
}

/** Ein Linienzug (Eckpunkte in dp). Gezeichnet wird er mit runden Ecken. spouse: die kurze Linie zwischen Partnern (Ehe-Symbol). */
data class Connector(val points: List<Pair<Float, Float>>, val spouse: Boolean = false)

/**
 * Sanduhr-Baum: Mittelperson, Ahnen nach oben (binaer, Kekule-Nummern), Partner daneben,
 * Nachkommen nach unten. Keine Geisterkarten: Verwandte legt man ueber die "+"-Lasche jeder Karte an. Dazu - wie in einer Familienansicht ueblich - die Geschwister der Mittelperson und
 * ihrer Ahnen samt Partnern, vaeterlicherseits links, muetterlicherseits rechts der jeweiligen Person.
 * Reine Rechnung ohne Android/Compose - siehe TreeLayoutTest.
 */
class TreeLayout private constructor(
    val boxes: List<TreeBox>,
    val connectors: List<Connector>,
    val width: Float,
    val height: Float,
    val canEdit: Boolean,
    /** Oberkanten der Generationsreihen, aufsteigend - fuer die Baender zwischen den Reihen. */
    val rows: List<Float>,
) {

    val focus: TreeBox get() = boxes.first { it.isFocus }

    fun boxAt(x: Float, y: Float): TreeBox? = boxes.lastOrNull { it.contains(x, y) }

    /** Das Aufklapp-Symbol sitzt mittig ueber der Karte. */
    fun expandAt(x: Float, y: Float): TreeBox? = boxes.lastOrNull { box ->
        box.canExpand && (x - box.centerX) * (x - box.centerX) + (y - (box.y - EXPAND_OFFSET)) * (y - (box.y - EXPAND_OFFSET)) <= PLUS_HIT_RADIUS * PLUS_HIT_RADIUS
    }

    /**
     * Das Symbol fuer "weiter nach unten" bzw. "zuklappen" sitzt unter der Karte, neben der "+"-Lasche. Ohne Lasche mittig -
     * ausser beim Zuklappen: dort geht mittig die Linie zu den Kindern ab.
     */
    fun expandDownDx(box: TreeBox): Float = if (hasPlus(box) || box.canCollapse) EXPAND_DOWN_DX else 0f

    private fun unterKarte(box: TreeBox, x: Float, y: Float): Boolean {
        val cx = box.centerX + expandDownDx(box)
        val cy = box.bottom + EXPAND_OFFSET - 6f
        return (x - cx) * (x - cx) + (y - cy) * (y - cy) <= PLUS_HIT_RADIUS * PLUS_HIT_RADIUS
    }

    fun expandDownAt(x: Float, y: Float): TreeBox? = boxes.lastOrNull { it.canExpandDown && unterKarte(it, x, y) }

    fun collapseAt(x: Float, y: Float): TreeBox? = boxes.lastOrNull { it.canCollapse && unterKarte(it, x, y) }

    /** Hat diese Karte eine "+"-Lasche (Verwandte hinzufuegen: Vater, Mutter, Partner, Kind)? Der eine Weg dafuer - Geisterkarten gibt es nicht. */
    fun hasPlus(box: TreeBox): Boolean = canEdit && !box.person.isPrivate

    /** Die "+"-Lasche haengt mittig an der Unterkante der Karte; sie wird vor der Karte selbst geprueft. */
    fun plusAt(x: Float, y: Float): TreeBox? = boxes.lastOrNull { box ->
        hasPlus(box) && (x - box.centerX) * (x - box.centerX) + (y - box.bottom) * (y - box.bottom) <= PLUS_HIT_RADIUS * PLUS_HIT_RADIUS
    }

    companion object {
        // Kompakte Querkarten wie in gaengigen Stammbaum-Apps auf Android: rundes Foto links, Name, Jahre.
        const val BOX_W = 172f
        const val BOX_H = 60f
        const val H_GAP = 18f
        const val SPOUSE_GAP = 22f
        const val V_GAP = 64f
        const val PADDING = 56f
        const val PLUS_RADIUS = 12f
        const val PLUS_HIT_RADIUS = 20f
        /** Abstand des Aufklapp-Symbols (Mitte) ueber der Kartenoberkante */
        const val EXPAND_OFFSET = 20f
        /** Seitlicher Abstand des Symbols "weiter nach unten" von der Kartenmitte, wenn darunter die "+"-Lasche haengt */
        const val EXPAND_DOWN_DX = 40f
        /** Luft zwischen Geschwistergruppe und Person - groesser als zum Partner, sonst liest man den Schwager als Partner. */
        const val SIBLING_GAP = 40f

        /**
         * @param siblings Geschwister je Person (XREF -> Liste); Personen ohne Eintrag bekommen keine
         * @param cousins  Kinder der Eltern-Geschwister (Cousins der Mittelperson) in deren Reihe zeichnen
         * @param cousinSpouses die Partner der Cousins rechts neben ihnen zeichnen (nur mit cousins)
         */
        fun build(
            pedigree: Pedigree,
            descendants: DescendantNode,
            canEdit: Boolean,
            siblings: Map<String, List<Sibling>> = emptyMap(),
            cousins: Boolean = false,
            cousinSpouses: Boolean = false,
        ): TreeLayout {
            val builder = Builder(pedigree, siblings, cousins, cousins && cousinSpouses)

            builder.placeDescendants(descendants, 0f, 0, isFocus = true)
            builder.placeAncestors()

            return builder.finish(canEdit)
        }
    }

    private class Builder(pedigree: Pedigree, val siblings: Map<String, List<Sibling>>, val cousins: Boolean, val cousinSpouses: Boolean) {
        val boxes = mutableListOf<TreeBox>()
        val connectors = mutableListOf<Connector>()
        val ancestors = pedigree.ancestors.associate { it.n to it.person }
        val hasParents = pedigree.ancestors.filter { it.hasParents }.map { it.n }.toSet()
        val generations = pedigree.generations
        lateinit var focusBox: TreeBox
        /** Wie weit Partner links neben der Mittelperson stehen (bei zwei und mehr Ehen) - die Geschwister ruecken so weiter nach links. */
        var focusLinks = 0f

        /**
         * Bei zwei und mehr Partnern stehen sie abwechselnd links und rechts der Person (erster links, zweiter rechts ...),
         * damit die Ehelinie zum zweiten Partner nicht durch die Karte des ersten laeuft. Mit einem Partner bleibt er rechts.
         * Liefert je Partner true fuer links.
         */
        fun partnerLinks(anzahl: Int): List<Boolean> = List(anzahl) { anzahl >= 2 && it % 2 == 0 }

        /** Karten links einer Person samt Abstaenden (Partner links). */
        fun linksBreite(anzahl: Int): Float = partnerLinks(anzahl).count { it } * (SPOUSE_GAP + BOX_W)

        // ── Nachkommen (nach unten) ──────────────────────────────────

        private fun unitWidth(node: DescendantNode): Float = BOX_W + node.families.count { it.spouse != null } * (SPOUSE_GAP + BOX_W)

        private fun childSlots(node: DescendantNode): Int = node.families.sumOf { it.children.size }

        private fun subtreeWidth(node: DescendantNode): Float {
            var children = node.families.sumOf { family -> family.children.sumOf { subtreeWidth(it).toDouble() } }.toFloat()
            val slots = childSlots(node)
            if (slots > 1) children += (slots - 1) * H_GAP

            return maxOf(unitWidth(node), children)
        }

        fun placeDescendants(node: DescendantNode, left: Float, depth: Int, isFocus: Boolean): TreeBox {
            val span = subtreeWidth(node)
            val y = depth * (BOX_H + V_GAP)
            val partner = node.families.count { it.spouse != null }
            val links = partnerLinks(partner)
            val unitLeft = left + (span - unitWidth(node)) / 2

            val personBox = TreeBox(person = node.person, x = unitLeft + linksBreite(partner), y = y, isFocus = isFocus, canExpandDown = node.weitere, canCollapse = node.aufgeklappt).also { boxes += it }
            if (isFocus) { focusBox = personBox; focusLinks = linksBreite(partner) }
            var rechtsX = personBox.x + BOX_W
            var linksX = personBox.x

            // Partner daneben (bei mehreren abwechselnd links und rechts); von jeder Verbindung gehen die gemeinsamen Kinder ab.
            val anchors = mutableListOf<Pair<Float, Float>>()
            var nr = 0
            node.families.forEach { family ->
                if (family.spouse != null) {
                    if (links[nr++]) {
                        val spouseBox = TreeBox(person = family.spouse, x = linksX - SPOUSE_GAP - BOX_W, y = y).also { boxes += it }
                        connectors += Connector(listOf(spouseBox.x + BOX_W to spouseBox.centerY, personBox.x to personBox.centerY), spouse = true)
                        anchors += (spouseBox.x + BOX_W + SPOUSE_GAP / 2) to spouseBox.centerY
                        linksX = spouseBox.x
                    } else {
                        val spouseBox = TreeBox(person = family.spouse, x = rechtsX + SPOUSE_GAP, y = y).also { boxes += it }
                        connectors += Connector(listOf(personBox.x + BOX_W to personBox.centerY, spouseBox.x to spouseBox.centerY), spouse = true)
                        anchors += (spouseBox.x - SPOUSE_GAP / 2) to spouseBox.centerY
                        rechtsX = spouseBox.x + BOX_W
                    }
                } else {
                    anchors += personBox.centerX to personBox.bottom
                }
            }

            // Kinderreihe, mittig unter der Einheit
            var childrenWidth = node.families.sumOf { family -> family.children.sumOf { subtreeWidth(it).toDouble() } }.toFloat()
            val slots = childSlots(node)
            if (slots > 1) childrenWidth += (slots - 1) * H_GAP

            var childLeft = left + (span - childrenWidth) / 2
            val railY = y + BOX_H + V_GAP / 2

            node.families.forEachIndexed { index, family ->
                val (anchorX, anchorY) = anchors[index]
                val childBoxes = family.children.map { child ->
                    placeDescendants(child, childLeft, depth + 1, false).also { childLeft += subtreeWidth(child) + H_GAP }
                }
                connectDown(anchorX, anchorY, railY, childBoxes)
            }

            return personBox
        }

        private fun connectDown(anchorX: Float, anchorY: Float, railY: Float, children: List<TreeBox>) {
            if (children.isEmpty()) return

            // Je Kind ein eigener Linienzug: Anker -> Schiene -> Kind. Auf der Schiene liegen sie uebereinander.
            children.forEach { child ->
                connectors += Connector(listOf(anchorX to anchorY, anchorX to railY, child.centerX to railY, child.centerX to child.y))
            }
        }

        // ── Ahnen (nach oben) ────────────────────────────────────────

        private fun generationOf(n: Int) = 31 - Integer.numberOfLeadingZeros(n)

        /** Die geladenen Eltern von Kekule-Platz n. */
        private fun parentsOf(n: Int): List<Int> =
            if (ancestors.containsKey(n)) listOf(2 * n, 2 * n + 1).filter(ancestors::containsKey) else emptyList()

        private fun siblingsOf(n: Int): List<Sibling> = ancestors[n]?.let { siblings[it.xref] }.orEmpty()

        /** Vater (gerade Nummer) und Mittelperson bekommen ihre Geschwister links, die Mutter rechts - so bleibt das Paar beisammen. */
        private fun siblingsOnLeft(n: Int) = n == 1 || n % 2 == 0

        /** Cousins haengen nur unter den Geschwistern der Eltern (Plaetze 2 und 3) - in der Reihe der Mittelperson. */
        private fun cousinsOf(n: Int, sibling: Sibling): List<Person> = if (cousins && (n == 2 || n == 3)) sibling.children else emptyList()

        private fun cardsWidth(sibling: Sibling): Float = BOX_W * (1 + sibling.spouses.size) + SPOUSE_GAP * sibling.spouses.size

        /** Die Partner eines Cousins, wenn sie gezeichnet werden sollen. */
        private fun cousinSpousesOf(sibling: Sibling, cousin: Person): List<Person> =
            if (cousinSpouses) sibling.childSpouses[cousin.xref].orEmpty() else emptyList()

        /** Ein Cousin mit seinen Partnern daneben, wie eine Geschwisterkarte mit Partnern. */
        private fun cousinWidth(sibling: Sibling, cousin: Person): Float =
            cousinSpousesOf(sibling, cousin).size.let { BOX_W * (1 + it) + SPOUSE_GAP * it }

        /** Die Reihe der Cousins eines Geschwisters: jeder mit seinen Partnern, dazwischen der Abstand der Reihe. */
        private fun cousinsWidth(n: Int, sibling: Sibling): Float {
            val cousins = cousinsOf(n, sibling)
            if (cousins.isEmpty()) return 0f

            return cousins.sumOf { cousinWidth(sibling, it).toDouble() }.toFloat() + (cousins.size - 1) * H_GAP
        }

        /** Eine Einheit der Gruppe: das Geschwister mit Partnern, darunter ggf. seine Kinder - so breit wie das Breitere. */
        private fun unitWidth(n: Int, sibling: Sibling): Float = maxOf(cardsWidth(sibling), cousinsWidth(n, sibling))

        private fun groupWidth(n: Int): Float {
            val group = siblingsOf(n)
            if (group.isEmpty()) return 0f

            return group.sumOf { unitWidth(n, it).toDouble() }.toFloat() + (group.size - 1) * H_GAP
        }

        private fun hasCousins(n: Int): Boolean = siblingsOf(n).any { cousinsOf(n, it).isNotEmpty() }

        /*
         * Anordnung der Ahnen als Faecher: Vater und Mutter stehen immer direkt nebeneinander ueber dem Kind, wie ein Paar.
         * Was ueber dem Vater steht (seine Ahnen samt deren Geschwistern), bleibt links von seiner Karte, was ueber der Mutter
         * steht, rechts von ihrer. Die Breite, die viele Generationen brauchen, entsteht so oben im Baum und nicht zwischen den
         * Eltern. Gerechnet wird mit der Ausdehnung je Reihe (links, rechts) statt mit der breitesten Stelle eines Teilbaums.
         */

        /** Halber Mittenabstand zweier Partnerkarten. */
        private val paar = (BOX_W + SPOUSE_GAP) / 2

        /** Wie weit Ahnen ueber einer Karte hoechstens zur Partnerseite hin ueberstehen duerfen - so bleiben zwischen den
         *  Ahnen von Vater und Mutter SIBLING_GAP Luft, und fremde Karten stehen nie so eng wie ein Paar. */
        private val rand = (SIBLING_GAP - SPOUSE_GAP) / 2

        /**
         * Abstand der Geschwistergruppe von der Karte. Bei den Eltern der Mittelperson mit Cousins so gross, dass die Cousins
         * (in der Reihe der Mittelperson) neben deren Geschwistern links und Partnern rechts bleiben - die Eltern selbst
         * bleiben dabei nebeneinander, nur ihre Geschwistergruppen ruecken nach aussen.
         */
        private fun siblingGap(n: Int): Float {
            if ((n != 2 && n != 3) || !hasCousins(n)) return SIBLING_GAP
            val elternMitte = if (parentsOf(1).size == 2) (if (n == 2) -paar else paar) else 0f
            return if (n == 2) {
                val rowLeft = BOX_W / 2 + focusLinks + groupWidth(1).let { if (it == 0f) 0f else it + SIBLING_GAP }
                maxOf(SIBLING_GAP, elternMitte - BOX_W / 2 + rowLeft + H_GAP)
            } else {
                val rowRight = boxes.filter { it.y == 0f }.maxOf { it.right } - focusBox.centerX
                maxOf(SIBLING_GAP, rowRight + H_GAP - elternMitte - BOX_W / 2)
            }
        }

        private val rowCache = HashMap<Int, Map<Int, Pair<Float, Float>>>()

        /** Ausdehnung des Blocks an Platz n (Karte, Geschwistergruppe, alle Ahnen darueber) je Generation, relativ zu seiner Kartenmitte. */
        private fun rows(n: Int): Map<Int, Pair<Float, Float>> = rowCache.getOrPut(n) {
            val result = HashMap<Int, Pair<Float, Float>>()
            fun add(g: Int, links: Float, rechts: Float) {
                val alt = result[g]
                result[g] = if (alt == null) links to rechts else minOf(alt.first, links) to maxOf(alt.second, rechts)
            }
            val seite = groupWidth(n).let { if (it == 0f) 0f else it + siblingGap(n) }
            add(generationOf(n), -BOX_W / 2 - if (siblingsOnLeft(n)) seite else 0f, BOX_W / 2 + if (siblingsOnLeft(n)) 0f else seite)
            parentsOf(n).zip(parentOffsets(n)).forEach { (parent, offset) ->
                rows(parent).forEach { (g, lr) -> add(g, lr.first + offset, lr.second + offset) }
            }
            result
        }

        /**
         * Wo die Eltern von Platz n stehen, relativ zu seiner Kartenmitte: als Paar nebeneinander (ein Elternteil allein direkt
         * darueber). Ueber der Mittelperson mittig; ueber einem Vater so weit nach links, dass nichts ueber seine Karte nach rechts
         * zur Mutter hin hinausragt, ueber einer Mutter entsprechend nach rechts.
         */
        private fun parentOffsets(n: Int): List<Float> {
            val parents = parentsOf(n)
            if (parents.isEmpty()) return emptyList()
            val lokal = if (parents.size == 2) listOf(-paar, paar) else listOf(0f)
            if (n == 1) return lokal

            var links = Float.MAX_VALUE
            var rechts = -Float.MAX_VALUE
            parents.zip(lokal).forEach { (parent, offset) ->
                rows(parent).values.forEach { (l, r) -> links = minOf(links, l + offset); rechts = maxOf(rechts, r + offset) }
            }
            val mitte = if (n % 2 == 0) minOf(0f, BOX_W / 2 - rand - rechts) else maxOf(0f, -BOX_W / 2 + rand - links)
            return lokal.map { it + mitte }
        }

        /** Legt Platz n (Kartenmitte bei centerX) und alles darueber an. Platz 1 selbst zeichnet placeDescendants. */
        private fun placeAncestor(n: Int, centerX: Float) {
            val y = -generationOf(n) * (BOX_H + V_GAP)
            val parents = parentsOf(n)

            // Eltern nebeneinander, das Paar mittig ueber dem Kind
            val parentCenters = parentOffsets(n).map { centerX + it }
            parents.forEachIndexed { index, parent -> placeAncestor(parent, parentCenters[index]) }

            if (n > 1) {
                // Eltern vorhanden, aber nicht geladen (oberste Reihe): Aufklapp-Symbol
                boxes += TreeBox(
                    person = ancestors.getValue(n), x = centerX - BOX_W / 2, y = y, ahnen = n,
                    canExpand = n in hasParents && 2 * n !in ancestors && 2 * n + 1 !in ancestors,
                )
            }

            val railY = y - V_GAP / 2
            if (parentCenters.isNotEmpty()) {
                parentCenters.forEach { connectors += Connector(listOf(centerX to y, centerX to railY, it to railY, it to y - V_GAP)) }
            }
            // Vater und Mutter als Paar: Ehelinie mit Ringen zwischen den Karten wie bei Partnern der Mittelperson
            if (parentCenters.size == 2) {
                val parentY = y - (BOX_H + V_GAP) + BOX_H / 2
                connectors += Connector(listOf(parentCenters[0] + BOX_W / 2 to parentY, parentCenters[1] - BOX_W / 2 to parentY), spouse = true)
            }

            placeSiblings(n, centerX, y, if (parentCenters.isEmpty()) null else railY)
        }

        /**
         * Geschwister mit Partnern neben der Karte an Platz n. Sie haengen an derselben Elternlinie (railY) wie die
         * Person selbst; ohne Eltern im Baum haetten sie nicht geladen werden koennen.
         */
        private fun placeSiblings(n: Int, centerX: Float, y: Float, railY: Float?) {
            val group = siblingsOf(n)
            if (group.isEmpty()) return

            val extraLinks = if (n == 1) focusLinks else 0f
            var unitLeft = if (siblingsOnLeft(n)) centerX - BOX_W / 2 - extraLinks - siblingGap(n) - groupWidth(n) else centerX + BOX_W / 2 + siblingGap(n)

            group.forEach { sibling ->
                val unit = unitWidth(n, sibling)
                val kartenLeft = unitLeft + (unit - cardsWidth(sibling)) / 2
                val links = partnerLinks(sibling.spouses.size)
                val box = TreeBox(person = sibling.person, x = kartenLeft + linksBreite(sibling.spouses.size), y = y).also { boxes += it }
                var rechtsX = box.x + BOX_W
                var linksX = box.x

                // Kinder gehen von der ersten Verbindung ab (wie bei den Nachkommen), ohne Partner von der Karte selbst.
                // Mehrere Partner abwechselnd links und rechts, damit keine Ehelinie durch eine andere Karte laeuft.
                var anchor = box.centerX to box.bottom
                sibling.spouses.forEachIndexed { index, spouse ->
                    if (links[index]) {
                        val spouseBox = TreeBox(person = spouse, x = linksX - SPOUSE_GAP - BOX_W, y = y).also { boxes += it }
                        connectors += Connector(listOf(spouseBox.x + BOX_W to spouseBox.centerY, box.x to box.centerY), spouse = true)
                        if (index == 0) anchor = (spouseBox.x + BOX_W + SPOUSE_GAP / 2) to spouseBox.centerY
                        linksX = spouseBox.x
                    } else {
                        val spouseBox = TreeBox(person = spouse, x = rechtsX + SPOUSE_GAP, y = y).also { boxes += it }
                        connectors += Connector(listOf(box.x + BOX_W to box.centerY, spouseBox.x to spouseBox.centerY), spouse = true)
                        if (index == 0) anchor = (spouseBox.x - SPOUSE_GAP / 2) to spouseBox.centerY
                        rechtsX = spouseBox.x + BOX_W
                    }
                }

                if (railY != null) connectors += Connector(listOf(box.centerX to y, box.centerX to railY, centerX to railY))

                val children = cousinsOf(n, sibling)
                if (children.isNotEmpty()) {
                    var childX = unitLeft + (unit - cousinsWidth(n, sibling)) / 2
                    val childY = y + BOX_H + V_GAP
                    val childBoxes = children.map { child ->
                        // Partner des Cousins daneben, verbunden wie beim Geschwister (Issue 33); mehrere abwechselnd links und rechts
                        val partner = cousinSpousesOf(sibling, child)
                        val links = partnerLinks(partner.size)
                        val childBox = TreeBox(person = child, x = childX + linksBreite(partner.size), y = childY).also { boxes += it }
                        var rechtsX = childBox.x + BOX_W
                        var linksX = childBox.x
                        partner.forEachIndexed { index, spouse ->
                            if (links[index]) {
                                val spouseBox = TreeBox(person = spouse, x = linksX - SPOUSE_GAP - BOX_W, y = childY).also { boxes += it }
                                connectors += Connector(listOf(spouseBox.x + BOX_W to spouseBox.centerY, childBox.x to childBox.centerY), spouse = true)
                                linksX = spouseBox.x
                            } else {
                                val spouseBox = TreeBox(person = spouse, x = rechtsX + SPOUSE_GAP, y = childY).also { boxes += it }
                                connectors += Connector(listOf(childBox.x + BOX_W to childBox.centerY, spouseBox.x to spouseBox.centerY), spouse = true)
                                rechtsX = spouseBox.x + BOX_W
                            }
                        }
                        childX += cousinWidth(sibling, child) + H_GAP
                        childBox
                    }
                    connectDown(anchor.first, anchor.second, y + BOX_H + V_GAP / 2, childBoxes)
                }

                unitLeft += unit + H_GAP
            }
        }

        fun placeAncestors() {
            // Der Ahnenbaum haengt an der Mittelperson, die placeDescendants schon gesetzt hat.
            placeAncestor(1, focusBox.centerX)
        }

        fun finish(canEdit: Boolean): TreeLayout {
            val minX = boxes.minOf { it.x } - PADDING
            val minY = boxes.minOf { it.y } - PADDING
            val maxX = boxes.maxOf { it.right } + PADDING
            val maxY = boxes.maxOf { it.y + BOX_H } + PADDING

            return TreeLayout(
                boxes.map { it.copy(x = it.x - minX, y = it.y - minY) },
                connectors.map { line -> line.copy(points = line.points.map { (x, y) -> x - minX to y - minY }) },
                maxX - minX, maxY - minY, canEdit,
                rows = boxes.map { it.y - minY }.distinct().sorted(),
            )
        }
    }
}
