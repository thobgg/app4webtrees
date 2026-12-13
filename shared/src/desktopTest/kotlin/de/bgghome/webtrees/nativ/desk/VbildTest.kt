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
    fun zoomstufenUndKurzerOrt() {
        assertEquals(listOf(VbildStufe.Mehr, VbildStufe.Voll, VbildStufe.Voll, VbildStufe.Name, VbildStufe.Rufname, VbildStufe.Kasten),
            listOf(1.6f, 1f, 0.75f, 0.6f, 0.3f, 0.1f).map(::vbildStufe))
        val form = de.bgghome.webtrees.nativ.data.Ortsanzeige.form.value; val heimat = de.bgghome.webtrees.nativ.data.Ortsanzeige.heimat.value
        try {
            de.bgghome.webtrees.nativ.data.Ortsanzeige.form.value = de.bgghome.webtrees.nativ.data.Ortsanzeige.Form.Voll; de.bgghome.webtrees.nativ.data.Ortsanzeige.heimat.value = ""
            assertEquals("Celle", vbildOrtKurz("Celle, Niedersachsen, Deutschland"))
            assertEquals("", vbildOrtKurz(null))
            de.bgghome.webtrees.nativ.data.Ortsanzeige.form.value = de.bgghome.webtrees.nativ.data.Ortsanzeige.Form.OrtLand
            assertEquals("Celle, Deutschland", vbildOrtKurz("Celle, Niedersachsen, Deutschland"))
        } finally { de.bgghome.webtrees.nativ.data.Ortsanzeige.form.value = form; de.bgghome.webtrees.nativ.data.Ortsanzeige.heimat.value = heimat }
    }

    @Test
    fun wahlUebernimmtNurGueltigeWerte() {
        assertEquals(VbildWahl(3, 1, false, true), VbildWahl.lesen("3;1;false;true"))
        assertEquals(VbildWahl(), VbildWahl.lesen(null))
        assertEquals(VbildWahl(ahnen = VbildWahl.MAX_AHNEN), VbildWahl.lesen("99;x"))
        // Aeltere gespeicherte Wahl ohne die beiden neuen Schalter bleibt gueltig
        assertEquals(VbildWahl(2, 2, true, false, weitereEhen = true, hochkant = true), VbildWahl.lesen("2;2;true;false;true;true"))
        assertEquals(listOf("A", "B"), VbildAuftrag("A", listOf("B", "A"), VbildWahl()).starts)
    }

    @Test
    fun hierNichtWeiterSchneidetNurAbWasDahinterLiegt() {
        val g = graph()
        // An der Schwester G enden: ihr Mann X faellt weg, sie selbst bleibt
        val ohne = g.gekappt(listOf("K"), setOf("G"))
        assertEquals(g.personen.keys - "X", ohne.personen.keys)
        assertEquals(3, ohne.ehen.size)
        // Am Vater V enden: seine zweite Frau S und deren Kind H fallen weg, die Ehe der Eltern bleibt ueber die Mittelperson
        val ohneVater = g.gekappt(listOf("K"), setOf("V"))
        assertEquals(g.personen.keys - setOf("S", "H"), ohneVater.personen.keys)
        // Eine Startperson ist nie ein Ende
        assertEquals(g.personen.keys, g.gekappt(listOf("K"), setOf("K")).personen.keys)
        assertEquals(VbildWahl(seitenlinien = true), VbildWahl.lesen("2;2;true;false;false;false;true"))
    }

    @Test
    fun weitereEhenAeltererVorfahrenOhneEhenDerKinder() {
        val s = VbildSammler("K")
        // Grossvater O mit zweiter Frau Z und Kind T, T selbst verheiratet mit U
        s.nachkommen(DescendantNode(p("O"), listOf(DescendantFamily("F7", p("Z", "F"), null,
            listOf(DescendantNode(p("T", tag = 5), listOf(DescendantFamily("F8", p("U", "F"), null))))))), 1, ehenDerJuengsten = false)
        val g = s.fertig()
        assertEquals(setOf("O", "Z", "T"), g.personen.keys)
        assertEquals(listOf("T"), g.ehen.single().kinder)
    }

    /** Von oben nach unten: Eltern ueber der Mittelperson, das Kind darunter. Nur mit Anordnungsprogramm. */
    @Test
    fun hochkantStehtDieZeitVonObenNachUnten() {
        val g = graph()
        assertTrue("rankdir=TB" in VbildAnordnung.dot(g, eckig = false, hochkant = true))
        if (VbildGraphviz.programm == null) return
        val plan = VbildAnordnung.lesen(VbildGraphviz.anordnen(VbildAnordnung.dot(g, eckig = false, hochkant = true)), g)
        fun y(xref: String) = plan.karten.single { it.person.xref == xref }.y
        assertTrue(y("V") < y("K") && y("K") < y("E"))
        for (a in plan.karten) for (b in plan.karten) if (a !== b) assertTrue(a.x + a.w <= b.x || b.x + b.w <= a.x || a.y + a.h <= b.y || b.y + b.h <= a.y)
    }

    /** Die Ausgabe zeigt das ganze Bild: PNG im Seitenverhaeltnis des Plans, PDF mit einer Seite in dessen Groesse. Nur mit Anordnungsprogramm. */
    @Test
    fun ausgabeAlsBildUndPdf() {
        if (VbildGraphviz.programm == null) return
        val g = graph()
        val plan = VbildAnordnung.lesen(VbildGraphviz.anordnen(VbildAnordnung.dot(g, eckig = false)), g)
        val png = vbildPng(plan, listOf("K"))
        val bild = javax.imageio.ImageIO.read(png.inputStream())
        assertEquals((plan.breite * 2.5f).toInt(), bild.width)
        assertEquals((plan.hoehe * 2.5f).toInt(), bild.height)
        // Nicht leer: die Karte der Mittelperson hebt sich vom Grund ab
        val k = plan.mitte!!
        assertTrue(bild.getRGB((k.mitteX * 2.5f).toInt(), (k.y * 2.5f).toInt() + 3) != bild.getRGB(2, 2))
        vbildPdf(png, plan).use { doc ->
            assertEquals(1, doc.numberOfPages)
            assertEquals(plan.breite, doc.getPage(0).mediaBox.width, 0.01f)
            System.getenv("WT_VBILD_AUSGABE")?.let { java.io.File(it).apply { mkdirs() } }?.let { o -> java.io.File(o, "bild.png").writeBytes(png); doc.save(java.io.File(o, "bild.pdf")) }
        }
    }

    /** Im Paket fehlt dem Programm das Ausfuehrungsrecht: es wird in den Datenordner kopiert und laeuft von dort. Nur mit mitgelieferter Fassung (WTAND_DOT). */
    @Test
    fun mitgeliefertesProgrammOhneAusfuehrungsrechtLaeuftAusDemDatenordner() {
        val quelle = VbildGraphviz.programm?.parentFile?.takeIf { java.io.File(it, "config8").isFile } ?: return
        val tmp = kotlin.io.path.createTempDirectory("vbild").toFile()
        try {
            val paket = java.io.File(tmp, "res/graphviz").apply { mkdirs() }
            quelle.listFiles().orEmpty().filter { it.isFile }.forEach { it.copyTo(java.io.File(paket, it.name)).setExecutable(false, false) }
            val daten = java.io.File(tmp, "daten")
            val prog = assertNotNull(VbildGraphviz.finden(vorgabe = null, ressourcen = java.io.File(tmp, "res").path, daten = daten, suchpfad = ""))
            // Unter Windows gibt es kein Ausfuehrungsrecht: dort laeuft das Programm gleich aus dem Paket
            val ort = if (java.io.File(paket, prog.name).canExecute()) paket else java.io.File(daten, "graphviz")
            assertEquals(ort.canonicalPath, prog.parentFile.canonicalPath)
            assertTrue(prog.canExecute())
            assertTrue("\"objects\"" in VbildGraphviz.anordnen("digraph { a -> b }", prog = prog))
            // Ohne Programm im Paket und im Suchpfad: keins
            assertEquals(null, VbildGraphviz.finden(vorgabe = null, ressourcen = java.io.File(tmp, "leer").path, daten = daten, suchpfad = ""))
        } finally { tmp.deleteRecursively() }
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
