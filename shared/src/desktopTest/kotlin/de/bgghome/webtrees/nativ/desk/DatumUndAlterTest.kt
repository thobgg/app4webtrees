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
}
