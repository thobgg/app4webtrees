package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.data.Namensfassungen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NamensfassungenTest {
    private fun p(name: String, given: String, surname: String, call: String = "") = Person(xref = "I1", name = name, given = given, surname = surname, call = call)

    @Test fun vieleVornamen() = assertEquals(
        listOf("Johann Heinrich Friedrich Falkenrath", "Johann H. F. Falkenrath", "Johann Falkenrath", "J. Falkenrath", "Johann"),
        Namensfassungen.von(p("Johann Heinrich Friedrich Falkenrath", "Johann Heinrich Friedrich", "Falkenrath")),
    )

    @Test fun rufnameInDerMitte() = assertEquals(
        listOf("Johann Heinrich Friedrich Falkenrath", "J. Heinrich F. Falkenrath", "Heinrich Falkenrath", "H. Falkenrath", "Heinrich"),
        Namensfassungen.von(p("Johann Heinrich Friedrich Falkenrath", "Johann Heinrich Friedrich", "Falkenrath", call = "Heinrich")),
    )

    @Test fun ohneInitialen() = assertEquals(
        listOf("Johann Heinrich Friedrich Falkenrath", "Heinrich Falkenrath", "Heinrich"),
        Namensfassungen.von(p("Johann Heinrich Friedrich Falkenrath", "Johann Heinrich Friedrich", "Falkenrath", call = "Heinrich"), initialen = false),
    )

    @Test fun einVorname() = assertEquals(
        listOf("Frieda Behnke", "F. Behnke", "Frieda"),
        Namensfassungen.von(p("Frieda Behnke", "Frieda", "Behnke")),
    )

    @Test fun doppelnameUndVorsatzwort() = assertEquals(
        listOf("Hans-Peter Karl von der Heide", "Hans-Peter K. von der Heide", "Hans-Peter von der Heide", "H.-P. von der Heide", "Hans-Peter"),
        Namensfassungen.von(p("Hans-Peter Karl von der Heide", "Hans-Peter Karl", "von der Heide")),
    )

    @Test fun titelUndSpitzname() = assertEquals(
        listOf("Dr. Johannes \"Jan\" Peter de Vries", "Dr. Johannes P. de Vries", "Johannes de Vries", "J. de Vries", "Johannes"),
        Namensfassungen.von(p("Dr. Johannes \"Jan\" Peter de Vries", "Johannes Peter", "de Vries")),
    )

    @Test fun zusatzHinterDemFamiliennamen() = assertEquals(
        Namensfassungen.Teile("Jonas Heinrich", "Falkenrath jun."),
        Namensfassungen.teile(p("Jonas Heinrich Falkenrath jun.", "Jonas Heinrich", "Falkenrath")),
    )

    @Test fun ohneFamiliennamen() {
        assertNull(Namensfassungen.teile(p("Anna", "Anna", "")))
        assertEquals(listOf("Anna Maria", "Anna"), Namensfassungen.von(p("Anna Maria", "Anna Maria", "")))
    }

    @Test fun familiennameVorn() = assertNull(Namensfassungen.teile(p("Nagy Istvan", "Istvan", "Nagy")))
}
