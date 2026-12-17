package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.data.Kalender
import de.bgghome.webtrees.nativ.data.Kalender.Datum
import de.bgghome.webtrees.nativ.data.Kirchenjahr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KalenderTest {
    @Test
    fun tageszahlUndWochentag() {
        assertEquals(2451545, Datum(2000, 1, 1).jd())
        assertEquals(6, Kalender.wochentag(Datum(1924, 5, 17).jd()))      // Samstag
        assertEquals(5, Kalender.wochentag(Datum(1582, 10, 15).jd()))
        // Kalenderwechsel: 4.10.1582 julianisch folgt direkt 15.10.1582 gregorianisch
        assertEquals(Datum(1582, 10, 4, true).jd() + 1, Datum(1582, 10, 15).jd())
        assertEquals(Datum(1700, 2, 18, true).jd() + 1, Datum(1700, 3, 1).jd())
    }

    @Test
    fun umrechnenUndLesen() {
        assertEquals(Datum(1700, 2, 27, false), Kalender.umrechnen(Datum(1700, 2, 17, true)))
        assertEquals(Datum(1924, 5, 17), Kalender.lesen("17.05.1924"))
        assertEquals(Datum(1924, 5, 17), Kalender.lesen("17 MAY 1924"))
        assertEquals(Datum(1924, 5, 17), Kalender.lesen("1924-05-17"))
        assertEquals(Datum(1650, 3, 1, true), Kalender.lesen("@#DJULIAN@ 1 MAR 1650"))
        assertNull(Kalender.lesen("31.02.1900"))
        assertNull(Kalender.lesen("1850"))
        assertTrue(Kalender.schaltjahr(1700, true)); assertTrue(!Kalender.schaltjahr(1700, false))
    }

    @Test
    fun abstandUndGeburt() {
        val a = Kalender.abstand(Datum(1897, 3, 2), Datum(1969, 8, 15))
        assertEquals(Triple(72, 5, 13), Triple(a.jahre, a.monate, a.tage))
        assertEquals(Datum(1969, 8, 15).jd() - Datum(1897, 3, 2).jd(), a.tageGesamt)
        assertEquals(Datum(1787, 5, 8), Kalender.geburt(Datum(1850, 9, 10), 63, 4, tage = 2))
        // Monatsende: 31.03. minus 1 Monat -> 28./29.02.
        assertEquals(Datum(1900, 2, 28), Kalender.geburt(Datum(1900, 3, 31), 0, 1))
        assertEquals(Datum(1900, 2, 21), Kalender.geburt(Datum(1900, 3, 31), 0, 1, wochen = 1))
    }

    @Test
    fun ostern() {
        assertEquals(Datum(2024, 3, 31), Kirchenjahr.ostern(2024, false))
        assertEquals(Datum(1924, 4, 20), Kirchenjahr.ostern(1924, false))
        assertEquals(Datum(2000, 4, 23), Kirchenjahr.ostern(2000, false))
        // Orthodoxe Ostern 2024: 5. Mai gregorianisch = 22. April julianisch
        assertEquals(Datum(2024, 4, 22, true), Kirchenjahr.ostern(2024, true))
        assertEquals(Datum(2024, 5, 5), Kalender.umrechnen(Kirchenjahr.ostern(2024, true)))
    }

    @Test
    fun kirchenjahrSuchenUndBenennen() {
        val laetare = Kirchenjahr.suchen("Dominica Laetare", 1924, false).single()
        assertEquals(Datum(1924, 3, 30), laetare.datum)
        assertEquals(Datum(1924, 3, 23), Kirchenjahr.suchen("Oculi", 1924, false).single().datum)
        // Trinitatis 1924 = 15.06., der 3. Sonntag danach 06.07.
        assertEquals(Datum(1924, 7, 6), Kirchenjahr.suchen("3. Sonntag nach Trinitatis", 1924, false).single().datum)
        assertEquals(Datum(1924, 7, 6), Kirchenjahr.suchen("Dom. III p. Trin.", 1924, false).single().datum)
        assertTrue(Kirchenjahr.benennen(Datum(1924, 3, 30)).first().startsWith("Lätare"))
        assertEquals("Mittwoch nach Okuli", Kirchenjahr.benennen(Datum(1924, 3, 26)).single())
        // 1. Advent 1924: 30.11.
        assertEquals(Datum(1924, 11, 30), Kirchenjahr.suchen("1. Advent", 1924, false).single().datum)
        // katholisch: Sonntage nach Pfingsten
        assertEquals(Datum(1924, 7, 6), Kirchenjahr.suchen("4. Sonntag nach Pfingsten", 1924, false, katholisch = true).single().datum)
    }

    @Test
    fun revolutionskalender() {
        // bekannte Tage: Beginn der Zeitrechnung, 9. Thermidor, 18. Brumaire, letzter Tag der Geltung
        fun rep(j: Int, m: Int, t: Int) = Kalender.Republikanisch(j, m, t)
        assertEquals(Datum(1792, 9, 22), Kalender.ausJd(rep(1, 1, 1).jd(), false))
        assertEquals(Datum(1794, 7, 27), Kalender.ausJd(rep(2, 11, 9).jd(), false))
        assertEquals(Datum(1799, 11, 9), Kalender.ausJd(rep(8, 2, 18).jd(), false))
        assertEquals(Datum(1805, 12, 31), Kalender.ausJd(rep(14, 4, 10).jd(), false))
        // und zurueck, samt Schreibweise
        assertEquals(rep(8, 9, 23), Kalender.republikanisch(Datum(1800, 6, 12).jd()))
        assertEquals("23 prairial an VIII", rep(8, 9, 23).toString())
        assertEquals("1er vendémiaire an XIV", Kalender.republikanisch(Datum(1805, 9, 23).jd()).toString())
        assertEquals("@#DFRENCH R@ 23 PRAI 8", rep(8, 9, 23).gedcom())
        // Ergaenzungstage: das Jahr III hat sechs (Schaltjahr), der sechste ist der 22.09.1795, tags darauf beginnt das Jahr IV
        assertEquals("6e jour complémentaire an III", Kalender.republikanisch(Datum(1795, 9, 22).jd()).toString())
        assertEquals(rep(4, 1, 1), Kalender.republikanisch(Datum(1795, 9, 23).jd()))
        assertTrue(Kalender.gueltig(rep(3, 13, 6))); assertTrue(!Kalender.gueltig(rep(4, 13, 6))); assertTrue(!Kalender.gueltig(rep(8, 9, 31)))
        // jeder Tag der Geltung geht hin und zurueck
        for (jd in 2375840..2380687) { val r = Kalender.republikanisch(jd)!!; assertTrue(Kalender.gueltig(r), "$jd $r"); assertEquals(jd, r.jd()) }
        // ausserhalb der Geltung nichts
        assertEquals(null, Kalender.republikanisch(Datum(1792, 9, 21).jd())); assertEquals(null, Kalender.republikanisch(Datum(1806, 1, 1).jd()))
        // Eingabe wie in den Quellen und als GEDCOM
        assertEquals(rep(8, 9, 23), Kalender.republikLesen("23 prairial an VIII"))
        assertEquals(rep(8, 9, 23), Kalender.republikLesen("@#DFRENCH R@ 23 PRAI 8"))
        assertEquals(null, Kalender.republikLesen("prairial an VIII")); assertEquals(null, Kalender.republikLesen("12.02.1800"))
    }

    @Test
    fun geburtNurAusJahren() {
        // gestorben 12.02.1800 mit 25 Jahren: geboren vom 13.02.1774 bis zum 12.02.1775
        assertEquals(Datum(1774, 2, 13) to Datum(1775, 2, 12), Kalender.geburtSpanne(Datum(1800, 2, 12), 25))
        // ueber ein Jahresende und einen Schalttag hinweg
        assertEquals(Datum(1799, 3, 1) to Datum(1800, 2, 28), Kalender.geburtSpanne(Datum(1804, 2, 29), 4))
    }

    /** Der Datumsrechner nimmt in jedem Datumsfeld auch den Revolutionskalender; es gilt der gregorianische Tag. */
    @Test
    fun rechnerNimmtRevolutionskalender() {
        val d = de.bgghome.webtrees.nativ.desk.rechnerDatum("2 thermidor an 3", false)!!
        assertEquals("20.07.1795", d.toString()); assertEquals(false, d.julianisch)
        assertEquals("09.07.1795", Kalender.umrechnen(d).toString())
        // Geburt aus Sterbedatum im Revolutionskalender und Alter 25 Jahre
        val tod = de.bgghome.webtrees.nativ.desk.rechnerDatum("2 thermidor an 4", false)!!
        assertEquals("20.07.1796", tod.toString())
        assertEquals(1771, Kalender.geburtSpanne(tod, 25).second.jahr)
        assertEquals("12.03.1850", de.bgghome.webtrees.nativ.desk.rechnerDatum("12.3.1850", false).toString())
        assertEquals(null, de.bgghome.webtrees.nativ.desk.rechnerDatum("irgendwas", false))
    }
}
