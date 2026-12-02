package de.bgghome.webtrees.nativ.data

import kotlin.test.Test
import kotlin.test.assertEquals

class AltersangabeTest {
    @Test
    fun eingabenWerdenGedcom() {
        assertEquals("72y", Altersangabe.zuGedcom("72"))
        assertEquals("72y 3m", Altersangabe.zuGedcom("72 J 3 M"))
        assertEquals("72y 3m 10d", Altersangabe.zuGedcom("72 Jahre 3 Monate 10 Tage"))
        assertEquals("72y 3m", Altersangabe.zuGedcom("72y 3m"))
        assertEquals("3m", Altersangabe.zuGedcom("3 Monate"))
        assertEquals("2w", Altersangabe.zuGedcom("2 Wochen"))
        assertEquals("5d", Altersangabe.zuGedcom("5 jours"))
        assertEquals("40y", Altersangabe.zuGedcom("40 ans"))
        assertEquals("40y", Altersangabe.zuGedcom("40 jaar"))
        assertEquals("6w", Altersangabe.zuGedcom("6 semanas"))
        assertEquals(">80y", Altersangabe.zuGedcom("> 80"))
        assertEquals("<1y", Altersangabe.zuGedcom("<1 J."))
    }

    @Test
    fun woerterUndUnbekanntes() {
        assertEquals("STILLBORN", Altersangabe.zuGedcom("totgeboren"))
        assertEquals("CHILD", Altersangabe.zuGedcom("Kind"))
        assertEquals("INFANT", Altersangabe.zuGedcom("Säugling"))
        assertEquals("", Altersangabe.zuGedcom("  "))
        assertEquals("etwa siebzig", Altersangabe.zuGedcom("etwa siebzig"))
        assertEquals("72 x", Altersangabe.zuGedcom("72 x"))
    }
}
