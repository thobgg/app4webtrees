package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FactRequest
import de.bgghome.webtrees.nativ.api.FamilyJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.PlaceJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Oberster Grundsatz des Formulars: nur Geaendertes geht an den Server, nichts wird still verworfen. */
class EinfachFormularTest {
    private val geburt = FactJson("f1", "BIRT", "Geburt", date = DateJson("14. März 1985", 1985, 2446139, "14 MAR 1985"), place = PlaceJson("Hannover"))
    private val beruf = FactJson("f2", "OCCU", "Beruf", value = "Bauingenieur")
    private val beruf2 = FactJson("f3", "OCCU", "Beruf", value = "Dozent")
    private val name = FactJson("f0", "NAME", "Name", value = "Jonas /Falkenrath/ jun.")
    private val heirat = FactJson("m1", "MARR", "Heirat", date = DateJson("18. Juni 2015", 2015, 0, "18 JUN 2015"))
    private fun detail() = IndividualDetail(
        Person("I1", "Jonas Falkenrath"), facts = listOf(name, geburt, beruf, beruf2),
        spouseFamilies = listOf(FamilyJson("F1", spouse = Person("I2", "Mira Sandvoss"), facts = listOf(heirat))),
    )
    private fun formular() = EinfachFormular("I1").also { it.abgleichen(detail()) }
    private fun EinfachFormular.feld(key: String) = felder.first { it.key == key }

    @Test
    fun unberuehrtSendetNichts() {
        val f = formular()
        assertFalse(f.geaendert)
        assertTrue(f.felder.all { it.anfrage() == null })
        assertEquals(1, f.feld("OCCU").weitere)
    }

    @Test
    fun nurDasGeaenderteTeil() {
        val f = formular()
        f.feld("BIRT").ort = "Celle"
        assertEquals(FactRequest(factId = "f1", date = null, place = "Celle"), f.feld("BIRT").anfrage())
        f.feld("BIRT").datum = "15.4.1929"
        assertEquals(FactRequest(factId = "f1", date = "15 APR 1929", place = "Celle"), f.feld("BIRT").anfrage())
    }

    @Test
    fun nameBehaeltZusatz() {
        val f = formular()
        f.feld("NAME").vornamen = "Jonas Heinrich"
        assertEquals(FactRequest(factId = "f0", value = "Jonas Heinrich /Falkenrath/ jun."), f.feld("NAME").anfrage())
    }

    @Test
    fun neuesEreignisUndHeiratAnDerFamilie() {
        val f = formular()
        f.feld("DEAT").datum = "um 2080"
        assertEquals(FactRequest(tag = "DEAT", date = "ABT 2080"), f.feld("DEAT").anfrage())
        assertNull(f.feld("BURI").anfrage())
        val marr = f.feld("MARR:F1")
        assertEquals("F1", marr.record)
        marr.ort = "Hannover"
        assertEquals(FactRequest(factId = "m1", date = null, place = "Hannover"), marr.anfrage())
    }

    @Test
    fun ungueltigesDatumBlockiertBisBestaetigt() {
        val f = formular()
        f.feld("DEAT").datum = "Frühjahr 1850"
        assertFalse(f.speicherbar) // fordert zur Korrektur auf
        f.feld("DEAT").datumAlsText = true
        assertTrue(f.speicherbar) // nur auf Wunsch als Datumstext
        assertEquals(FactRequest(tag = "DEAT", date = "(Frühjahr 1850)"), f.feld("DEAT").anfrage())
        f.feld("DEAT").datum = "12.3.1850" // Korrektur hebt die Ausnahme auf
        f.feld("DEAT").datumAlsText = false
        assertTrue(f.speicherbar)
    }

    @Test
    fun unbekanntesDatumWirdDatumstext() {
        assertEquals("(Frühjahr 1850)", datumGedcom("Frühjahr 1850"))
        assertEquals("BET 1850 AND 1860", datumGedcom("zwischen 1850 und 1860"))
        assertEquals("", datumGedcom("  "))
        assertEquals("@#DFRENCH R@ 12 VEND 3", datumGedcom("12 vendémiaire an III"))
    }

    @Test
    fun vorbelegungVerliertNichts() {
        // Anzeige, die genau zurueckgerechnet wird, bleibt; sonst steht das GEDCOM-Datum im Feld
        assertEquals("um 1850", datumVorbelegen(DateJson(text = "um 1850", gedcom = "ABT 1850")))
        assertEquals("geschätzt 1918", datumVorbelegen(DateJson(text = "geschätzt 1918", gedcom = "EST 1918")))
        assertEquals("von 1915 bis 1918", datumVorbelegen(DateJson(text = "von 1915 bis 1918", gedcom = "FROM 1915 TO 1918")))
        assertEquals("INT 1865 (Ostern)", datumVorbelegen(DateJson(text = "interpretiert 1865 (Ostern)", gedcom = "INT 1865 (Ostern)")))
        assertEquals("@#DJULIAN@ 1 JAN 1690", datumVorbelegen(DateJson(text = "1. Januar 1690", gedcom = "@#DJULIAN@ 1 JAN 1690")))
        assertEquals("12. März 1890", datumVorbelegen(DateJson(text = "12. März 1890")))            // Server ohne gedcom
        assertEquals("", datumVorbelegen(null))
    }

    @Test
    fun eingabenUeberlebenNeuladen() {
        val f = formular()
        f.feld("OCCU").wert = "Architekt"
        f.feld("BIRT").gespeichert()
        f.abgleichen(detail()) // Server liefert den alten Stand erneut (z. B. nach Teilfehler)
        assertEquals("Architekt", f.feld("OCCU").wert)
        assertTrue(f.geaendert)
        f.feld("OCCU").gespeichert()
        assertFalse(f.geaendert)
    }

    @Test
    fun weitereOrtsnamen() {
        assertEquals("FROM 1816 TO 1945", datumGedcom(zeitraumVorbelegen("FROM 1816 TO 1945")))
        assertEquals("@#DJULIAN@ 1690", datumGedcom(zeitraumVorbelegen("@#DJULIAN@ 1690")))
        val alt = de.bgghome.webtrees.nativ.api.LocWert(value = "Posen", date = "TO 1919", lang = "de")
        val auftrag = ortsNamenAuftrag(listOf(OrtsName("Posen ", "bis 1919", alt), OrtsName(" ", "1900", null), OrtsName("Poznań", "", null)))
        assertEquals(listOf(de.bgghome.webtrees.nativ.api.LocWert(value = "Posen", date = "TO 1919", lang = "de"), de.bgghome.webtrees.nativ.api.LocWert(value = "Poznań", date = "")), auftrag)
    }

    /** Issue 66: dieselbe gescheiterte Eingabe geht nicht bei jedem Klick still erneut hinaus; eine neue Eingabe schon. */
    @Test
    fun gescheiterteEingabeMerken() {
        val f = formular().feld("BIRT")
        f.datum = "17 FEB 1887"
        f.fehlgeschlagen = f.eingabe
        assertEquals(f.eingabe, f.fehlgeschlagen)
        f.datum = "17. Februar 1887"
        assertTrue(f.fehlgeschlagen != f.eingabe)
        f.gespeichert()
        assertNull(f.fehlgeschlagen)
        f.datum = "1887"; f.fehlgeschlagen = f.eingabe
        f.verwerfen()
        assertNull(f.fehlgeschlagen)
    }

    /** Ein Server zum Anfassen: nimmt Anfragen an und antwortet erst auf Zuruf - wie ein langsamer Rechner. */
    private class Leitung : EinfachFormular.Schreiber {
        val anfragen = mutableListOf<FactRequest>()
        private var antwort: ((Boolean) -> Unit)? = null
        override fun schreiben(items: List<Pair<String?, FactRequest>>, onGespeichert: (Int) -> Unit, onFertig: (fehler: Boolean) -> Unit) {
            anfragen += items.map { it.second }
            antwort = { fehler -> if (!fehler) items.indices.forEach(onGespeichert); onFertig(fehler) }
        }
        fun antworten(fehler: Boolean = false) { val a = antwort; antwort = null; a?.invoke(fehler) }
    }

    /**
     * Issue 79: Geburt neu eintragen - Datum, weiter zum Ort, waehrend das Datum noch gespeichert wird. Der Ort geht nicht
     * verloren und nicht mit der alten (oder gar keiner) Kennung hinaus, sondern danach an das eben angelegte Ereignis.
     */
    @Test
    fun ortWaehrendDasDatumSpeichert() {
        val person = IndividualDetail(Person("I1", "Alexandre Dupont"), facts = listOf(name))
        val f = EinfachFormular("I1").also { it.abgleichen(person) }
        val leitung = Leitung()
        var stand = person
        val geburt = f.feld("BIRT")
        geburt.datum = "22.11.1867"
        f.feldSpeichern(geburt, false, leitung) { stand }
        assertEquals(listOf(FactRequest(tag = "BIRT", date = "22 NOV 1867")), leitung.anfragen)
        // Das Speichern laeuft noch: Ort eintippen und das Feld verlassen
        geburt.ort = "Fillièvres, Pas-de-Calais, France"
        f.feldSpeichern(geburt, false, leitung) { stand }
        assertEquals(1, leitung.anfragen.size, "waehrend des Speicherns geht nichts Zweites hinaus")
        // Der Server hat das Ereignis angelegt; seine Kennung kommt mit dem frischen Stand
        stand = IndividualDetail(Person("I1", "Alexandre Dupont"), facts = listOf(name,
            FactJson("neu1", "BIRT", "Geburt", date = DateJson("22. November 1867", 1867, 0, "22 NOV 1867"))))
        leitung.antworten()
        assertEquals(2, leitung.anfragen.size, "der Ort folgt von selbst")
        assertEquals("neu1", leitung.anfragen[1].factId, "an das neue Ereignis, kein zweites")
        assertEquals("Fillièvres, Pas-de-Calais, France", leitung.anfragen[1].place)
        stand = IndividualDetail(Person("I1", "Alexandre Dupont"), facts = listOf(name,
            FactJson("neu2", "BIRT", "Geburt", date = DateJson("22. November 1867", 1867, 0, "22 NOV 1867"), place = PlaceJson("Fillièvres, Pas-de-Calais, France"))))
        leitung.antworten()
        assertFalse(f.geaendert); assertFalse(f.fehler); assertFalse(f.speichert)
        assertEquals(2, leitung.anfragen.size)
    }

    /** Nach jedem Speichern gilt die neue Kennung des Ereignisses, bevor das Formular wieder speichern laesst. */
    @Test
    fun neueKennungNachDemSpeichern() {
        val f = formular()
        val leitung = Leitung()
        var stand = detail()
        f.feld("BIRT").datum = "15.4.1929"
        f.feldSpeichern(f.feld("BIRT"), false, leitung) { stand }
        assertTrue(f.speichert)
        stand = detail().copy(facts = listOf(name, geburt.copy(id = "f1b", date = DateJson("15. April 1929", 1929, 0, "15 APR 1929")), beruf, beruf2))
        leitung.antworten()
        assertFalse(f.speichert)
        f.feld("BIRT").ort = "Celle"
        assertEquals(FactRequest(factId = "f1b", date = null, place = "Celle"), f.feld("BIRT").anfrage())
    }

    /** Scheitert das Speichern, bleibt die Eingabe stehen und nichts Wartendes geht hinterher. */
    @Test
    fun fehlerHaeltWartendesZurueck() {
        val f = formular()
        val leitung = Leitung()
        f.feld("BIRT").datum = "15.4.1929"
        f.feldSpeichern(f.feld("BIRT"), false, leitung) { detail() }
        f.feld("OCCU").wert = "Statiker"
        f.feldSpeichern(f.feld("OCCU"), false, leitung) { detail() }
        leitung.antworten(fehler = true)
        assertEquals(1, leitung.anfragen.size)
        assertTrue(f.fehler); assertTrue(f.geaendert)
        assertEquals("15.4.1929", f.feld("BIRT").datum); assertEquals("Statiker", f.feld("OCCU").wert)
    }
}
