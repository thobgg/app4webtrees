package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.data.GedcomDate
import de.bgghome.webtrees.nativ.ui.datumUnmoeglich
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hinweis im Datumsfeld: Tage, die es im Kalender nicht gibt. */
class DatumUnmoeglichTest {
    @Test fun keinSchaltjahr() {
        assertTrue(datumUnmoeglich("29 FEB 1897"))
        assertTrue(datumUnmoeglich(GedcomDate.fromInput("29.2.1897")))
        assertTrue(datumUnmoeglich("29 FEB 1900"))
        assertFalse(datumUnmoeglich("29 FEB 1896"))
        assertFalse(datumUnmoeglich("29 FEB 2000"))
    }

    @Test fun monatslaenge() {
        assertTrue(datumUnmoeglich("31 APR 1850"))
        assertTrue(datumUnmoeglich("BET 1 JAN 1850 AND 31 JUN 1851"))
        assertFalse(datumUnmoeglich("30 APR 1850"))
    }

    @Test fun ohneTagOderAndererKalender() {
        assertFalse(datumUnmoeglich("FEB 1897"))
        assertFalse(datumUnmoeglich("1897"))
        assertFalse(datumUnmoeglich(""))
        assertFalse(datumUnmoeglich(null))
        assertFalse(datumUnmoeglich("@#DJULIAN@ 29 FEB 1700"))
    }
}
