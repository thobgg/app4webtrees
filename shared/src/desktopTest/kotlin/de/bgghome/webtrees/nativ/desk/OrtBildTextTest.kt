package de.bgghome.webtrees.nativ.desk

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Die Bildbeschreibung aus Wikimedia Commons wird lesbar gemacht: Zeichenfolgen aufgeloest, eine Zeile, begrenzte Laenge. */
class OrtBildTextTest {
    @Test fun loestZeichenfolgenUndZeilenwechsel() =
        assertEquals("Musterdorf & Umgebung, Luftbild", OrtExtern.klartext("Musterdorf &amp; Umgebung,\n  Luftbild "))

    @Test fun kuerztLangeTexte() {
        val t = OrtExtern.klartext("a".repeat(400))!!
        assertEquals(299, t.length); assertEquals('…', t.last())
    }

    @Test fun leerWirdNull() = assertNull(OrtExtern.klartext("  &nbsp; "))
}
