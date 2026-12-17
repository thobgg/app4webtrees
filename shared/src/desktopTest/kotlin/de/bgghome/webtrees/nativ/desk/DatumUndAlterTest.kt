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
            n.merken(" Ehedispens "); n.merken("Erbteilung"); n.merken("ehedispens"); n.merken("  ")
            assertEquals(listOf("ehedispens", "Erbteilung"), n.liste())
        } finally { de.bgghome.webtrees.nativ.data.EreignisNamen.ablage = null }
    }
}
