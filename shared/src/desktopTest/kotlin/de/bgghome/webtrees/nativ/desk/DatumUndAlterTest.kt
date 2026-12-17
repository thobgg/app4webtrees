package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.data.GedcomDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Datum mit Schraegstrich (Tag/Monat/Jahr) und die Spalte Alter: nichts nach dem Tod, nichts bei Verwaltungsangaben. */
class DatumUndAlterTest {

    @Test
    fun schraegstrichIstTagMonatJahr() {
        assertEquals("5 APR 1852", GedcomDate.fromInput("05/04/1852"))
        assertEquals("5 APR 1852", GedcomDate.fromInput("5.4.1852"))
        assertEquals("5 APR 1852", GedcomDate.fromInput("05-04-1852"))
        assertEquals("APR 1852", GedcomDate.fromInput("04/1852"))
    }

    @Test
    fun keinAlterNachDemTod() {
        val geburt = 2_383_000; val tod = geburt + 38 * 366
        fun f(tag: String, jd: Int) = FactJson(id = "x", tag = tag, label = tag, date = DateJson("…", 1850, jd = jd))
        assertEquals(32, alterBeiEreignis(geburt, f("OCCU", geburt + 32 * 366), tod))
        assertEquals(38, alterBeiEreignis(geburt, f("DEAT", tod), tod))
        assertNull(alterBeiEreignis(geburt, f("BURI", tod + 2), tod))
        assertNull(alterBeiEreignis(geburt, f("_CREA", geburt + 199 * 366), tod))
        assertNull(alterBeiEreignis(geburt, f("_CREA", geburt + 40 * 366)))       // auch ohne Sterbedatum
        assertEquals(40, alterBeiEreignis(geburt, f("RESI", geburt + 40 * 366)))  // Tod unbekannt: wie bisher
    }

    /** Issue 104: Tod mit Altersangabe, die Person hat kein Geburtsdatum - die Spalte zeigt das eingetragene Alter. */
    @Test
    fun eingetragenesAlterOhneGeburt() {
        val tod = 2_389_600
        fun f(alter: String?) = FactJson(id = "x", tag = "DEAT", label = "Tod", date = DateJson("…", 1830, jd = tod), age = alter)
        assertEquals("62", alterAnzeige(0, f("62y")))
        assertEquals("72y 3m", alterAnzeige(0, f("72y 3m")))
        assertEquals("STILLBORN", alterAnzeige(0, f("STILLBORN")))
        assertEquals("", alterAnzeige(0, f(null)))
        assertEquals("60", alterAnzeige(tod - 60 * 366, f("62y")))   // mit Geburtsdatum gilt das errechnete
    }

    @Test
    fun ereignisNamenMerken() {
        val m = mutableMapOf<String, String>()
        de.bgghome.webtrees.nativ.data.EreignisNamen.ablage = object : de.bgghome.webtrees.nativ.data.Ablage {
            override fun getString(key: String, default: String?) = m[key] ?: default
            override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
            override fun getBoolean(key: String, default: Boolean) = default
            override fun putBoolean(key: String, value: Boolean) {}
            override fun alle() = m.toMap()
            override fun leeren() = m.clear()
        }
        try {
            val n = de.bgghome.webtrees.nativ.data.EreignisNamen
            n.merken(" Ehedispens ", true); n.merken("Erbteilung", true); n.merken("ehedispens", true); n.merken("  ", true)
            assertEquals(listOf("ehedispens", "Erbteilung"), n.liste(true))
            // Paar und Person getrennt: die Ehedispens steht nicht bei den Ereignissen einer Person
            assertEquals(emptyList(), n.liste(false))
            n.merken("Musterung", false)
            assertEquals(listOf("Musterung"), n.liste(false)); assertEquals(listOf("ehedispens", "Erbteilung"), n.liste(true))
        } finally { de.bgghome.webtrees.nativ.data.EreignisNamen.ablage = null }
    }

    /** Zwei Arten mit gleichem Namen vom Server bekommen in der Auswahl ihr GEDCOM-Kuerzel dahinter. */
    @Test
    fun gleichnamigeArtenUnterscheidbar() {
        val arten = listOf(de.bgghome.webtrees.nativ.api.TagInfo("MARR", "Mariage"), de.bgghome.webtrees.nativ.api.TagInfo("MARC", "Contrat de mariage"),
            de.bgghome.webtrees.nativ.api.TagInfo("MARS", "Contrat de mariage"))
        assertEquals(listOf("Mariage", "Contrat de mariage (MARC)", "Contrat de mariage (MARS)"), arten.map { de.bgghome.webtrees.nativ.ui.artName(it, arten) })
    }

    /** Aufgabenfenster: Auswahl nach Art, Status, Kategorie, Prioritaet, Bearbeiter; zur Wahl steht, was vorkommt. */
    @Test
    fun aufgabenFiltern() {
        fun a(text: String, art: String? = null, status: String? = null, kat: String? = null, prio: String? = null, user: String = "") =
            de.bgghome.webtrees.nativ.api.TaskJson(record = "I1", text = text, taskType = art, status = status, category = kat, priority = prio, user = user)
        val l = listOf(a("Taufe suchen", "0", "open", "Kirchenbuch", "2", "anna"), a("Brief ans Archiv", "1", "open", "kirchenbuch ", "5", "bert"), a("ohne alles"))
        assertEquals(listOf("0", "1"), aufgabenWerte(l) { it.taskType })
        assertEquals(listOf("Kirchenbuch"), aufgabenWerte(l) { it.category })
        assertEquals(false, AufgabenFilter().aktiv); assertEquals(3, l.count(AufgabenFilter()::passt))
        assertEquals(listOf("Brief ans Archiv"), l.filter(AufgabenFilter(art = "1")::passt).map { it.text })
        assertEquals(2, l.count(AufgabenFilter(kategorie = "Kirchenbuch", status = "open")::passt))
        assertEquals(listOf("Taufe suchen"), l.filter(AufgabenFilter(prioritaet = "2", bearbeiter = "anna")::passt).map { it.text })
        assertEquals(0, l.count(AufgabenFilter(art = "2")::passt))
    }

    /** Geburt aus Tod und Alter: Jahr, Tag oder nichts - und nur, wenn die Geburt fehlt. */
    @Test
    fun geburtAusTodUndAlter() {
        val g = de.bgghome.webtrees.nativ.data.GeburtAusAlter
        assertEquals("CAL 1768", g.vorschlag("24 MAY 1830", "62y")!!.gedcom)
        assertEquals("CAL 14 FEB 1768", g.vorschlag("24 MAY 1830", "62y 3m 10d")!!.gedcom)
        assertEquals("14.02.1768", g.vorschlag("24 MAY 1830", "62y 3m 10d")!!.anzeige)
        assertEquals("CAL 1768", g.vorschlag("1830", "62y")!!.gedcom)
        assertEquals("CAL 1768", g.vorschlag("MAY 1830", "62y")!!.gedcom)
        assertEquals(null, g.vorschlag("1830", "62y 3m")); assertEquals(null, g.vorschlag("ABT 1830", "62y"))
        assertEquals(null, g.vorschlag("24 MAY 1830", "STILLBORN")); assertEquals(null, g.vorschlag("24 MAY 1830", ">60y"))
        assertEquals(null, g.vorschlag("24 MAY 1830", null)); assertEquals(null, g.vorschlag(null, "62y"))
        fun f(tag: String, jahr: Int = 0, alter: String? = null, gedcom: String = "") =
            de.bgghome.webtrees.nativ.api.FactJson(id = tag, tag = tag, date = de.bgghome.webtrees.nativ.api.DateJson(year = jahr, gedcom = gedcom), age = alter)
        fun d(vararg facts: de.bgghome.webtrees.nativ.api.FactJson) =
            de.bgghome.webtrees.nativ.api.IndividualDetail(person = de.bgghome.webtrees.nativ.api.Person(xref = "I1"), facts = facts.toList())
        val neu = de.bgghome.webtrees.nativ.api.FactRequest(tag = "DEAT", date = "24 MAY 1830", age = "62y")
        assertEquals("CAL 1768", de.bgghome.webtrees.nativ.ui.geburtVorschlag(d(), null, neu)!!.gedcom)
        assertEquals(null, de.bgghome.webtrees.nativ.ui.geburtVorschlag(d(f("BIRT")), null, neu))
        assertEquals(null, de.bgghome.webtrees.nativ.ui.geburtVorschlag(d(f("CHR", 1768)), null, neu))
        assertEquals(null, de.bgghome.webtrees.nativ.ui.geburtVorschlag(d(), null, neu.copy(tag = "BURI")))
        // Aendern: nur das Alter kommt neu, das Datum steht am alten Ereignis
        val alt = f("DEAT", 1830, gedcom = "24 MAY 1830")
        assertEquals("CAL 1768", de.bgghome.webtrees.nativ.ui.geburtVorschlag(d(alt), alt, de.bgghome.webtrees.nativ.api.FactRequest(factId = "DEAT", age = "62y"))!!.gedcom)
    }
}
