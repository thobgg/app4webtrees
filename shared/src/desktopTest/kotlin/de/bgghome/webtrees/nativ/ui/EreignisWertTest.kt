package de.bgghome.webtrees.nativ.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Der Haken "eingetreten, Naeheres unbekannt" schreibt "Y" - nur bei Ereignissen und nur ohne Datum und Ort. */
class EreignisWertTest {
    @Test fun hakenOhneDatumUndOrtSchreibtY() = assertEquals("Y", ereignisWert("DEAT", "", true, "", ""))

    @Test fun mitDatumOderOrtEntfaelltDasY() {
        assertEquals("", ereignisWert("DEAT", "", true, "13 JUL 1872", ""))
        assertEquals("", ereignisWert("MARR", "", true, null, "Musterdorf"))
    }

    @Test fun ohneHakenBleibtDieZeileLeer() = assertEquals("", ereignisWert("BIRT", "", false, "", ""))

    @Test fun alterTextBleibtBisDerHakenIhnErsetzt() {
        assertEquals("im Krieg", ereignisWert("DEAT", " im Krieg ", false, "", ""))
        assertEquals("Y", ereignisWert("DEAT", "im Krieg", true, "", ""))
        assertEquals("im Krieg", ereignisWert("DEAT", "im Krieg", false, "1916", ""))
    }

    @Test fun merkmaleBehaltenIhrenText() {
        assertEquals("Schmied", ereignisWert("OCCU", " Schmied ", false, "", ""))
        assertFalse(ereignisOhneWert("OCCU")); assertFalse(ereignisOhneWert("EVEN")); assertFalse(ereignisOhneWert(null))
        assertTrue(ereignisOhneWert("DEAT")); assertTrue(ereignisOhneWert("MARR"))
    }
}
