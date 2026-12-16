package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.exportTree
import de.bgghome.webtrees.nativ.ui.tree.Sibling
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
import androidx.compose.ui.use
import kotlinx.coroutines.runBlocking
import java.util.Locale
import kotlin.test.Test

/**
 * Kein Test im ueblichen Lauf, sondern eine Probe gegen einen echten Server: baut fuer jede Person des Baums die
 * Baumansicht so auf wie die App (Ahnen 4 Generationen, Nachkommen 2 Reihen, Geschwister) und meldet, wo ein Vorfahr
 * oder ein Partner der Mittelperson, den der Server liefert, im Layout fehlt, ob Karten sich ueberlappen und ob eine Ehelinie
 * eines Vorfahrenpaars durch eine fremde Karte laeuft, und ob Vater und Mutter nebeneinander stehen. WT_BAUMPROBE=1 WT_URL WT_BAUM WT_USER WT_PASS [WT_NUR=I1]
 */
class BaumProbe {
    private class Speicher : Ablage {
        private val m = mutableMapOf<String, Any?>()
        override fun getString(key: String, default: String?) = m[key] as? String ?: default
        override fun putString(key: String, value: String?) { m[key] = value }
        override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
        override fun putBoolean(key: String, value: Boolean) { m[key] = value }
        override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
        override fun leeren() = m.clear()
    }

    /** Zeichnet den Baum einer Person wie die App ohne Bildschirm: WT_BAUMBILD=/pfad WT_NUR=I1 [WT_BILD=2400:1400:1.0] */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun bild() {
        val ziel = System.getenv("WT_BAUMBILD")?.let { java.io.File(it) } ?: return
        ziel.mkdirs()
        System.setProperty("java.util.prefs.userRoot", java.io.File(ziel, "prefs").absolutePath)
        val client = WtClient(Speicher(), Speicher(), "wtTux/dev (Baumbild)").apply { baseUrl = System.getenv("WT_URL")!! }
        val tree = System.getenv("WT_BAUM")!!; val x = System.getenv("WT_NUR")!!
        val layout = runBlocking {
            client.login(System.getenv("WT_USER")!!, System.getenv("WT_PASS").orEmpty())
            val p = client.pedigree(tree, x, 4)
            val d = client.descendants(tree, x, 3).tree.bisTiefe(2)
            TreeLayout.build(p, d, false, geschwister(client, tree, p), System.getenv("WT_COUSINS") != null, false)
        }
        val (bw, bh, dichte) = (System.getenv("WT_BILD") ?: "2400:1400:1.0").split(':')
        androidx.compose.ui.ImageComposeScene(width = bw.toInt(), height = bh.toInt(), density = androidx.compose.ui.unit.Density(dichte.toFloat())) {
            de.bgghome.webtrees.nativ.desk.DeskTheme {
                de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView(layout, null, false, 0.55f, false, {}, {}, {}, { _, _ -> })
            }
        }.use { scene ->
            scene.render(); (1..40).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
            java.io.File(ziel, "baum-$x.png").writeBytes(scene.render(3_000_000_000L).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        }
    }

    /** Zeichnet einen erdachten Fall ohne Server: eine Person mit vier Ehen und je zwei Kindern. WT_BAUMBILD_EHEN=/pfad */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun bildVierEhen() {
        val ziel = System.getenv("WT_BAUMBILD_EHEN")?.let { java.io.File(it) } ?: return
        ziel.mkdirs()
        System.setProperty("java.util.prefs.userRoot", java.io.File(ziel, "prefs").absolutePath)
        fun p(x: String, sex: String = "M") = Person(xref = x, name = x, sex = sex)
        val d = de.bgghome.webtrees.nativ.api.DescendantNode(p("Person"), (1..4).map { n ->
            de.bgghome.webtrees.nativ.api.DescendantFamily("F$n", spouse = p("Ehe $n", "F"), children = (1..2).map { de.bgghome.webtrees.nativ.api.DescendantNode(p("Kind $n.$it")) })
        })
        val ped = de.bgghome.webtrees.nativ.api.Pedigree(root = "Person", generations = 2, ancestors = listOf(
            de.bgghome.webtrees.nativ.api.Ancestor(1, p("Person")), de.bgghome.webtrees.nativ.api.Ancestor(2, p("Vater")), de.bgghome.webtrees.nativ.api.Ancestor(3, p("Mutter", "F"))))
        val layout = TreeLayout.build(ped, d, false, mapOf("Person" to listOf(Sibling(p("Bruder"), (1..3).map { p("Schwägerin $it", "F") }))))
        androidx.compose.ui.ImageComposeScene(width = 2000, height = 700, density = androidx.compose.ui.unit.Density(1.4f)) {
            de.bgghome.webtrees.nativ.desk.DeskTheme {
                de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView(layout, null, false, 1.0f, false, {}, {}, {}, { _, _ -> })
            }
        }.use { scene ->
            scene.render(); (1..40).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
            java.io.File(ziel, "vier-ehen.png").writeBytes(scene.render(3_000_000_000L).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        }
    }

    /** Zeichnet eine erdachte Familie mit Geburtstagen (Ballons) und einem Hochzeitstag (Herz). WT_BAUMBILD_FESTE=/pfad */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test
    fun bildFeste() {
        val ziel = System.getenv("WT_BAUMBILD_FESTE")?.let { java.io.File(it) } ?: return
        ziel.mkdirs()
        System.setProperty("java.util.prefs.userRoot", java.io.File(ziel, "prefs").absolutePath)
        fun p(x: String, name: String, sex: String, jahre: String, tot: Boolean = false) = Person(xref = x, name = name, sex = sex, isDead = tot, lifespanServer = jahre)
        val ich = p("I1", "Martin Falkenrath", "M", "1958–"); val frau = p("I2", "Ursula Falkenrath geb. Brandt", "F", "1961–")
        val mutter = p("I4", "Elfriede Falkenrath geb. Kruse", "F", "1933–"); val sohn = p("I6", "Stefan Falkenrath", "M", "1989–")
        val d = de.bgghome.webtrees.nativ.api.DescendantNode(ich, listOf(de.bgghome.webtrees.nativ.api.DescendantFamily("F1", spouse = frau, children = listOf(
            de.bgghome.webtrees.nativ.api.DescendantNode(p("I5", "Katrin Falkenrath", "F", "1986–"), listOf(de.bgghome.webtrees.nativ.api.DescendantFamily("F3", spouse = p("I8", "Jens Albers", "M", "1984–"), children = emptyList()))),
            de.bgghome.webtrees.nativ.api.DescendantNode(sohn), de.bgghome.webtrees.nativ.api.DescendantNode(p("I7", "Anne Falkenrath", "F", "1993–"))))))
        val ped = de.bgghome.webtrees.nativ.api.Pedigree(root = "I1", generations = 2, ancestors = listOf(de.bgghome.webtrees.nativ.api.Ancestor(1, ich),
            de.bgghome.webtrees.nativ.api.Ancestor(2, p("I3", "Heinrich Falkenrath", "M", "1929–2011", true)), de.bgghome.webtrees.nativ.api.Ancestor(3, mutter)))
        val layout = TreeLayout.build(ped, d, false, emptyMap())
        fun tag(art: String, inTagen: Int, vararg wer: Person) = de.bgghome.webtrees.nativ.api.Anniversary(inDays = inTagen, tag = art, person = wer.singleOrNull(), couple = if (wer.size == 2) wer.toList() else emptyList())
        val feste = de.bgghome.webtrees.nativ.ui.tree.BaumFeste.aus(listOf(tag("BIRT", 4, mutter), tag("BIRT", 1, sohn), tag("MARR", 6, ich, frau)))
        for ((name, handy) in listOf("feste-pc" to false, "feste-handy" to true)) {
            androidx.compose.ui.ImageComposeScene(width = if (handy) 1080 else 1500, height = if (handy) 1500 else 720, density = androidx.compose.ui.unit.Density(if (handy) 2.6f else 1.5f)) {
                val inhalt = @androidx.compose.runtime.Composable { de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView(layout, null, false, if (handy) 0.8f else 1.0f, handy, {}, {}, {}, { _, _ -> }, feste = feste) }
                if (handy) WtTheme(dark = false) { inhalt() } else de.bgghome.webtrees.nativ.desk.DeskTheme { inhalt() }
            }.use { scene ->
                scene.render(); (1..40).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
                java.io.File(ziel, "$name.png").writeBytes(scene.render(3_000_000_000L).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
            }
        }
    }

    private suspend fun geschwister(client: WtClient, tree: String, p: de.bgghome.webtrees.nativ.api.Pedigree): Map<String, List<Sibling>> {
        val byNumber = p.ancestors.associate { it.n to it.person }
        val siblings = HashMap<String, List<Sibling>>()
        byNumber.keys.filter { n -> (31 - Integer.numberOfLeadingZeros(n)) < 3 && (2 * n in byNumber || 2 * n + 1 in byNumber) }.forEach { n ->
            val self = byNumber.getValue(n); val father = byNumber[2 * n]; val mother = byNumber[2 * n + 1]
            val parent = father ?: mother!!
            val other = if (parent === father) mother else null
            siblings[self.xref] = siblingsAusNachkommen(client.descendants(tree, parent.xref, if (n == 2 || n == 3) 4 else 3).tree.families, self, other)
        }
        return siblings
    }

    @Test
    fun alleLayouts() {
        System.getenv("WT_BAUMPROBE") ?: return
        Locale.setDefault(Locale.GERMANY)
        val client = WtClient(Speicher(), Speicher(), "wtTux/dev (Baumprobe)").apply { baseUrl = System.getenv("WT_URL")!! }
        val tree = System.getenv("WT_BAUM")!!
        runBlocking {
            client.login(System.getenv("WT_USER")!!, System.getenv("WT_PASS").orEmpty())
            val alle = client.exportTree(tree).individuals.keys.sorted()
            var fehler = 0
            for (x in alle.filter { it == (System.getenv("WT_NUR") ?: it) }) {
                val p = runCatching { client.pedigree(tree, x, 4) }.getOrNull() ?: continue
                val d = client.descendants(tree, x, 3).tree.bisTiefe((System.getenv("WT_TIEFE") ?: "2").toInt())
                val byNumber = p.ancestors.associate { it.n to it.person }
                val siblings = HashMap<String, List<Sibling>>()
                byNumber.keys.filter { n -> (31 - Integer.numberOfLeadingZeros(n)) < 3 && (2 * n in byNumber || 2 * n + 1 in byNumber) }.forEach { n ->
                    val self = byNumber.getValue(n); val father = byNumber[2 * n]; val mother = byNumber[2 * n + 1]
                    val parent = father ?: mother!!
                    val other = if (parent === father) mother else null
                    val depth = if (n == 2 || n == 3) 4 else 3
                    siblings[self.xref] = siblingsAusNachkommen(client.descendants(tree, parent.xref, depth).tree.families, self, other)
                }
                for (mitGeschwistern in listOf(false, true)) for (cousins in listOf(false, true)) {
                    val l = TreeLayout.build(p, d, false, if (mitGeschwistern) siblings else emptyMap(), mitGeschwistern && cousins, mitGeschwistern && cousins)
                    val ahnenImBild = l.boxes.mapNotNull { b -> b.ahnen?.let { it to b.person.xref } }.toMap()
                    val fehltAhn = p.ancestors.filter { it.n > 1 && ahnenImBild[it.n] != it.person.xref }.map { "${it.n}=${it.person.xref}" }
                    val imBild = l.boxes.map { it.person.xref }.toSet()
                    val fehltPartner = d.families.mapNotNull { it.spouse?.xref }.filter { it !in imBild }
                    // Kaesten, die sich ueberlappen: der obere verdeckt den unteren
                    val ueber = l.boxes.indices.flatMap { i -> (i + 1 until l.boxes.size).map { j -> i to j } }.filter { (i, j) ->
                        val a = l.boxes[i]; val b = l.boxes[j]
                        a.x < b.right - 1 && b.x < a.right - 1 && a.y < b.bottom - 1 && b.y < a.bottom - 1
                    }.map { (i, j) -> "${l.boxes[i].person.xref}/${l.boxes[j].person.xref}" }
                    // Ehelinien, die durch eine fremde Karte laufen
                    // alle Ehelinien: keine darf durch eine fremde Karte laufen
                    val quer = l.connectors.filter { it.spouse }.flatMap { c ->
                        val (ax, ay) = c.points.first(); val (bx, _) = c.points.last()
                        l.boxes.filter { b -> ay > b.y && ay < b.bottom && b.x < maxOf(ax, bx) - 1 && b.right > minOf(ax, bx) + 1 }
                            .map { b -> "${b.person.xref}@(${b.x},${b.y}) Linie ${c.points} " + l.boxes.filter { o -> o.y == b.y }.sortedBy { it.x }.joinToString { "${it.person.xref}:${it.x}/${it.ahnen}" } }
                    }
                    if (quer.isNotEmpty()) { fehler++; println("EHELINIE DURCH KARTE bei $x (Geschwister=$mitGeschwistern, Cousins=$cousins): $quer") }
                    // Vater und Mutter eines Kindes stehen nebeneinander wie ein Paar
                    val ahnenBox = l.boxes.filter { it.ahnen != null }.associateBy { it.ahnen!! }
                    val getrennt = ahnenBox.keys.filter { it % 2 == 0 && it + 1 in ahnenBox }
                        .filter { kotlin.math.abs(ahnenBox.getValue(it + 1).x - ahnenBox.getValue(it).x - (TreeLayout.BOX_W + TreeLayout.SPOUSE_GAP)) > 0.5f }
                    if (getrennt.isNotEmpty()) { fehler++; println("PAAR GETRENNT bei $x: $getrennt") }
                    // Linien (ohne Ehelinien): kein Abschnitt darf durch eine Karte laufen, die nicht sein Anfang oder Ende ist,
                    // und senkrechte Abschnitte einer Familie duerfen keine waagerechte Schiene einer anderen Familie kreuzen.
                    val segs = l.connectors.filter { !it.spouse }.flatMap { c -> c.points.zipWithNext().map { (a, b) -> Triple(c.points.first(), a, b) } }
                    val durch = (segs + l.connectors.filter { it.spouse }.flatMap { c -> c.points.zipWithNext().map { (a, b) -> Triple(c.points.first(), a, b) } }).flatMap { (_, a, b) ->
                        val r = 2f
                        l.boxes.filter { box ->
                            if (a.first == b.first) a.first > box.x + r && a.first < box.right - r && minOf(a.second, b.second) < box.bottom - r && maxOf(a.second, b.second) > box.y + r
                            else a.second > box.y + r && a.second < box.bottom - r && minOf(a.first, b.first) < box.right - r && maxOf(a.first, b.first) > box.x + r
                        }.map { it.person.xref }
                    }.distinct()
                    if (durch.isNotEmpty()) { fehler++; println("LINIE DURCH KARTE bei $x (Geschwister=$mitGeschwistern, Cousins=$cousins): $durch") }
                    val senk = segs.filter { (_, a, b) -> a.first == b.first && a.second != b.second }
                    val waag = segs.filter { (_, a, b) -> a.second == b.second && a.first != b.first }
                    val kreuz = senk.flatMap { (fa, a, b) ->
                        waag.filter { (fb, c, d) ->
                            fa != fb && c.second > minOf(a.second, b.second) + 0.5f && c.second < maxOf(a.second, b.second) - 0.5f &&
                                a.first > minOf(c.first, d.first) + 0.5f && a.first < maxOf(c.first, d.first) - 0.5f
                        }.map { (_, c, _) -> "(${a.first.toInt()},${c.second.toInt()})" }
                    }.distinct()
                    if (kreuz.isNotEmpty()) { fehler++; println("KREUZUNG bei $x (Geschwister=$mitGeschwistern, Cousins=$cousins): $kreuz") }
                    // Nach oben: die Linie vom Kind zu einem Elternpaar beginnt in der Mitte der Ehelinie (Familienknoten)
                    val ohneMitte = ahnenBox.keys.filter { it % 2 == 0 && it + 1 in ahnenBox }.filter { v ->
                        val mitte = (ahnenBox.getValue(v).right + ahnenBox.getValue(v + 1).x) / 2
                        val kind = ahnenBox[v / 2] ?: l.focus
                        l.connectors.none { c -> !c.spouse && kotlin.math.abs(c.points.first().first - mitte) < 0.5f && c.points.any { kotlin.math.abs(it.first - kind.centerX) < 0.5f && kotlin.math.abs(it.second - kind.y) < 0.5f } }
                    }
                    if (ohneMitte.isNotEmpty()) { fehler++; println("ELTERNLINIE NICHT AUS DER EHE bei $x: $ohneMitte") }
                    if (ueber.isNotEmpty()) { fehler++; println("UEBERLAPPT bei $x (Geschwister=$mitGeschwistern, Cousins=$cousins): $ueber") }
                    if (fehltAhn.isNotEmpty() || fehltPartner.isNotEmpty()) {
                        fehler++
                        println("FEHLT bei $x (Geschwister=$mitGeschwistern): Ahnen $fehltAhn Partner $fehltPartner")
                    }
                }
            }
            println("Geprueft: ${alle.size} Personen, Abweichungen: $fehler")
        }
    }
}
