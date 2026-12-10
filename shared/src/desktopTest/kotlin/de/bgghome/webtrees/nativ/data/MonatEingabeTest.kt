package de.bgghome.webtrees.nativ.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Der getippte Monat im Datumsfeld: Zahl, GEDCOM-Kuerzel, Anfang oder Kuerzung des Namens. */
class MonatEingabeTest {

    private val de = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")
    private val nl = listOf("januari", "februari", "maart", "april", "mei", "juni", "juli", "augustus", "september", "oktober", "november", "december")

    @Test
    fun zahlKuerzelName() {
        assertEquals(3, DatePart.monatAus("3", de))
        assertEquals(3, DatePart.monatAus("03", de))
        assertEquals(12, DatePart.monatAus("12", de))
        assertNull(DatePart.monatAus("13", de))
        assertNull(DatePart.monatAus("0", de))
        assertEquals(3, DatePart.monatAus("MAR", de))
        assertEquals(5, DatePart.monatAus("may", de))
        assertEquals(10, DatePart.monatAus("Oct", de))
        assertEquals(3, DatePart.monatAus("mär", de))
        assertEquals(3, DatePart.monatAus("März", de))
        assertEquals(9, DatePart.monatAus("sept.", de))
        assertEquals(0, DatePart.monatAus("  ", de))
    }

    @Test
    fun mehrdeutigesBleibtOffen() {
        assertNull(DatePart.monatAus("ma", de))      // März oder Mai
        assertNull(DatePart.monatAus("ju", de))      // Juni oder Juli
        assertEquals(6, DatePart.monatAus("jun", de))
        assertNull(DatePart.monatAus("xyz", de))
    }

    @Test
    fun niederlaendischeKuerzung() {
        assertEquals(3, DatePart.monatAus("mrt", nl))
        assertEquals(5, DatePart.monatAus("mei", nl))
        assertEquals(3, DatePart.monatAus("maa", nl))
    }
}
