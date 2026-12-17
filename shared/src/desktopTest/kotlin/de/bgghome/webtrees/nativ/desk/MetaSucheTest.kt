package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FamilyJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.PlaceJson
import kotlin.test.Test
import kotlin.test.assertEquals

/** CompGen-Meta-Suche: welcher Name und welcher Ort an meta.genealogy.net gehen. */
class MetaSucheTest {
    @Test
    fun nameOhneZusatz() {
        assertEquals("Bülow", metaNachname("von Bülow"))
        assertEquals("Berg", metaNachname("van der Berg"))
        assertEquals("Medici", metaNachname("de' Medici"))
        assertEquals("Mohwinkel", metaNachname(" Mohwinkel "))
        // nur ein Zusatz: dann der ganze Name
        assertEquals("Von", metaNachname("Von"))
    }

    @Test
    fun adresseMitUmlautenUndOrt() {
        assertEquals("https://meta.genealogy.net/search?lastname=M%C3%BCller", metaSucheUrl("Müller"))
        assertEquals("https://meta.genealogy.net/search?lastname=Mohwinkel&placename=Gro%C3%9F%20Eicklingen", metaSucheUrl("Mohwinkel", "Groß Eicklingen"))
        assertEquals("https://meta.genealogy.net/search?lastname=Mohwinkel", metaSucheUrl("Mohwinkel", " "))
    }

    @Test
    fun namenUndOrteDerPerson() {
        fun ort(n: String) = PlaceJson(name = n)
        val d = IndividualDetail(
            person = Person("I130", name = "Anna Mohwinkel", surname = "Mohwinkel"),
            facts = listOf(
                FactJson("n1", tag = "NAME", value = "Anna /Mohwinkel/"),
                FactJson("n2", tag = "NAME", value = "Anna /von Hinrichs/"),
                FactJson("d", tag = "DEAT", place = ort("Uelzen, Niedersachsen, Deutschland")),
                FactJson("b", tag = "BIRT", place = ort("Hof Nr. 3, Bienenbüttel, Uelzen, Niedersachsen, Deutschland")),
                FactJson("t", tag = "CHR", place = ort("Bienenbüttel, Uelzen")),
            ),
            spouseFamilies = listOf(FamilyJson("F1", facts = listOf(FactJson("m", tag = "MARR", place = ort("Celle"))))),
        )
        assertEquals(listOf("Mohwinkel", "Hinrichs"), metaNamen(d))
        // Reihenfolge Geburt, Taufe, Heirat, Tod; Hausnummer uebersprungen; jeder Ort einmal
        assertEquals(listOf("Bienenbüttel", "Celle", "Uelzen"), metaOrte(d).map { it.first })
    }

    /** FamilySearch, MyHeritage, Geneanet: Vornamen ohne Merkzeichen, ganzer Familienname, Jahre; Adressen wie die Dienste sie nehmen. */
    @Test
    fun andereDienste() {
        assertEquals("Johannes", suchVornamen("Johannes \"1749\""))
        assertEquals("Maria Agatha", suchVornamen("Maria* Agatha „1764“"))
        val d = IndividualDetail(Person("I1", "Jean de La Tour", given = "Jean* Baptiste \"1750\"", surname = "de La Tour", isDead = true), facts = listOf(
            FactJson("b", "CHR", "Taufe", date = de.bgghome.webtrees.nativ.api.DateJson("3. Mai 1750", 1750, 0, "3 MAY 1750")),
            FactJson("d", "DEAT", "Tod", date = de.bgghome.webtrees.nativ.api.DateJson("1802", 1802, 0, "1802")),
        ))
        val a = suchAngaben(d, metaNamen(d).first())
        assertEquals("Jean Baptiste", a.vornamen); assertEquals("de La Tour", a.familienname); assertEquals(1750, a.geburt); assertEquals(1802, a.tod)
        assertEquals("Jean Baptiste de La Tour  ·  * 1750  ·  † 1802", a.anzeige)
        assertEquals("https://www.familysearch.org/search/record/results?q.givenName=Jean%20Baptiste&q.surname=de%20La%20Tour" +
            "&q.birthLikeDate.from=1750&q.birthLikeDate.to=1750&q.deathLikeDate.from=1802&q.deathLikeDate.to=1802", dienstSucheUrl(SuchDienst.FamilySearch, a))
        assertEquals("https://www.myheritage.com/research?formId=master&formMode=1&action=query&qname=Name+fn.Jean%20Baptiste+ln.de%20La%20Tour" +
            "&qevents-event1=Event+et.birth+ey.1750&qevents-any/1event_2=Event+et.death+ey.1802&qevents=List", dienstSucheUrl(SuchDienst.MyHeritage, a))
        assertEquals("https://www.geneanet.org/fonds/individus/?size=10&nom=de%20La%20Tour&prenom=Jean%20Baptiste", dienstSucheUrl(SuchDienst.Geneanet, a, "fr"))
        assertEquals("https://en.geneanet.org/fonds/individus/?size=10&nom=M%C3%BCller&prenom=", dienstSucheUrl(SuchDienst.Geneanet, SuchAngaben("", "Müller", 0, 0), "en"))
        // Ohne Jahre bleiben die Jahresangaben weg
        assertEquals("https://www.familysearch.org/search/record/results?q.givenName=Anna&q.surname=Muster", dienstSucheUrl(SuchDienst.FamilySearch, SuchAngaben("Anna", "Muster", 0, 0)))
    }

    /** Person mit FamilySearch-Kennung: genau diese Person oeffnen statt suchen. */
    @Test
    fun familySearchKennung() {
        fun d(wert: String?) = IndividualDetail(Person("I1", "Johannes Muster"), facts = listOfNotNull(wert?.let { FactJson("x", "_FSFTID", "FamilySearch", value = it) }))
        assertEquals("GMY1-31F", fsKennung(d("GMY1-31F")))
        assertEquals("KZ2K-29J", fsKennung(d(" kz2k-29j ")))
        assertEquals(null, fsKennung(d(null)))
        assertEquals(null, fsKennung(d("https://example.org/?x=1")))
        assertEquals("https://www.familysearch.org/tree/person/details/GMY1-31F", fsPersonUrl("GMY1-31F"))
    }

    /** Fundstelle festhalten: der Titel der Quelle aus der Adresse, nur echte Internetadressen. */
    @Test
    fun quelleAusDerAdresse() {
        assertEquals("FamilySearch", fundQuelle("https://www.familysearch.org/ark:/61903/1:1:ABCD-123"))
        assertEquals("FamilySearch", fundQuelle(" https://ancestors.familysearch.org/en/GMY1-31F/x "))
        assertEquals("MyHeritage", fundQuelle("https://www.myheritage.de/research/record-1/x"))
        assertEquals("Geneanet", fundQuelle("https://gw.geneanet.org/abc?n=muster&p=jean"))
        assertEquals("GEDBAS", fundQuelle("https://gedbas.genealogy.net/person/show/123"))
        assertEquals("ofb.genealogy.net", fundQuelle("https://ofb.genealogy.net/famreport.php?ofb=x&ID=I1"))
        assertEquals(null, fundQuelle("Kirchenbuch Seite 3"))
        assertEquals(null, fundQuelle("https://beispiel mit leerzeichen.de/x"))
        assertEquals(null, fundQuelle("ftp://example.org/x"))
        assertEquals(null, fundQuelle(""))
    }

    @Test
    fun ereignisseFuerDieFundstelle() {
        val d = IndividualDetail(Person("I1", "Anna Muster"), facts = listOf(
            FactJson("n", "NAME", "Name", value = "Anna /Muster/"), FactJson("d", "DEAT", "Tod"), FactJson("b", "BIRT", "Geburt"), FactJson("o", "OCCU", "Beruf", value = "Magd")))
        assertEquals(listOf("b", "d"), fundEreignisse(d).map { it.id })
    }
}
