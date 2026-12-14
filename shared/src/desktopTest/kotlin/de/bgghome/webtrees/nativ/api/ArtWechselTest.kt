package de.bgghome.webtrees.nativ.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Issue 53: welche Ereignisarten sich ineinander umwandeln lassen (wie api4webtrees Stufe 65). */
class ArtWechselTest {
    @Test
    fun gruppen() {
        assertEquals(listOf("BIRT", "BAPM"), artWechsel("CHR"))
        assertEquals(listOf("BURI", "CREM"), artWechsel("DEAT"))
        assertEquals(listOf("MARR", "ENGA"), artWechsel("MARB"))
        assertTrue(artWechsel("OCCU").isEmpty())
        assertTrue(artWechsel("RESI").isEmpty())
    }
}
