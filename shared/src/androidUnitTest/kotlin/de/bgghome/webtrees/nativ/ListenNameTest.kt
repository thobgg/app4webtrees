package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.ui.listenName
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class ListenNameTest {
    @Test
    fun surnameFirstAndBold() {
        val n = listenName(Person("I1", name = "Anna Maria Falkenrath", given = "Anna Maria", surname = "Falkenrath"))
        assertEquals("Falkenrath, Anna Maria", n.text)
        val fett = n.spanStyles.single()
        assertEquals(FontWeight.SemiBold, fett.item.fontWeight)
        assertEquals(0 to "Falkenrath".length, fett.start to fett.end)
    }

    @Test
    fun prefixStaysWithTheSurname() {
        assertEquals("de' Medici, Lorenzo", listenName(Person("I2", name = "Lorenzo de' Medici", given = "Lorenzo", surname = "de' Medici")).text)
    }

    @Test
    fun withoutSurnameTheSortNameOrTheNameIsUsed() {
        // Unbekannter Nachname: der Server liefert surname leer und sortName "…,Anna"
        assertEquals("…, Anna", listenName(Person("I3", name = "Anna …", sortName = "…,Anna", given = "Anna")).text)
        // Nur ein Nachname
        assertEquals("Falkenrath", listenName(Person("I4", name = "Falkenrath", surname = "Falkenrath")).text)
        // Aeltere Server ohne Namensteile
        assertEquals("Anna Falkenrath", listenName(Person("I5", name = "Anna Falkenrath")).text)
    }
}
