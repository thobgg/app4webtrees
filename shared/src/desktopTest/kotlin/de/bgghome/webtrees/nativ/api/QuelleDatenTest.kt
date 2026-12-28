package de.bgghome.webtrees.nativ.api

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Abschnitt DATA der Quelle (Stufe 68): Antwort lesen, Anzeigezeile, und was beim Speichern an den Server geht. */
class QuelleDatenTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private val antwort = """{"xref":"S1","title":"Kirchenbuch","data":{"events":[
        {"types":[{"tag":"BAPM","label":"Taufe"},{"tag":"MARR","label":"Heirat"}],
         "date":{"text":"von 1700 bis 1750","year":1725,"jd":2341973,"calendar":"gregorian","gedcom":"FROM 1700 TO 1750"},"place":"Winterbach"},
        {"types":[{"tag":"_MILI","label":"_MILI"}],"date":null,"place":""}],
        "agency":"Pfarramt Winterbach","notes":["nur lesbar"]}}"""

    @Test
    fun antwortLesenUndZeile() {
        val q = json.decodeFromString(SourceDetail.serializer(), antwort)
        assertEquals(2, q.data.events.size)
        assertEquals("Taufe, Heirat · von 1700 bis 1750 · Winterbach", q.data.events[0].zeile())
        assertEquals("_MILI", q.data.events[1].zeile())
        assertEquals("Pfarramt Winterbach", q.data.agency)
        assertTrue(!q.data.leer)
        // Aelterer Server ohne das Feld: leer, kein Fehler
        assertTrue(json.decodeFromString(SourceDetail.serializer(), """{"xref":"S1"}""").data.leer)
    }

    @Test
    fun nurGeaendertesGehtAnDenServer() {
        val alt = json.decodeFromString(SourceDetail.serializer(), antwort).data
        val unveraendert = alt.events.map { SourceDataEventRequest(it.types.map { t -> t.tag }, it.date?.gedcom.orEmpty(), it.place) }
        assertNull(quelleDatenAnfrage(alt, unveraendert, "Pfarramt Winterbach"))
        // nur die Behoerde
        val b = quelleDatenAnfrage(alt, unveraendert, " Dekanat ")!!
        assertNull(b.events); assertEquals("Dekanat", b.agency)
        // Zeitraum geaendert: die ganze Liste geht mit, die fremde Kennung bleibt darin, die Behoerde nicht
        val e = quelleDatenAnfrage(alt, listOf(unveraendert[0].copy(date = "FROM 1700 TO 1760"), unveraendert[1]), "Pfarramt Winterbach")!!
        assertEquals(listOf("FROM 1700 TO 1760", ""), e.events!!.map { it.date }); assertEquals(listOf("_MILI"), e.events!![1].types); assertNull(e.agency)
        // alles entfernt
        val leer = quelleDatenAnfrage(alt, emptyList(), "")!!
        assertEquals(emptyList(), leer.events); assertEquals("", leer.agency)
    }

    @Test
    fun neueQuelleUndLeereEintraege() {
        assertNull(quelleDatenAnfrage(null, listOf(SourceDataEventRequest()), "  "))
        val n = quelleDatenAnfrage(null, listOf(SourceDataEventRequest(listOf(" bapm "), " FROM 1700 TO 1750 ", " Winterbach "), SourceDataEventRequest()), "")!!
        assertEquals(listOf(SourceDataEventRequest(listOf("BAPM"), "FROM 1700 TO 1750", "Winterbach")), n.events); assertNull(n.agency)
        // So steht es im Rumpf: nicht gesendete Teile fehlen ganz
        val rumpf = json.encodeToString(SourceRequest.serializer(), SourceRequest(data = n))
        assertEquals("""{"data":{"events":[{"types":["BAPM"],"date":"FROM 1700 TO 1750","place":"Winterbach"}]}}""", rumpf)
    }

    @Test
    fun auswahlHatDieArtenVonWebtrees() {
        assertEquals(44, QUELLE_EREIGNISARTEN.size); assertEquals(44, QUELLE_EREIGNISARTEN.toSet().size)
    }
}
