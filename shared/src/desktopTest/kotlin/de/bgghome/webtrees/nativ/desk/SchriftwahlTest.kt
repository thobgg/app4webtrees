package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.Person
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.rendering.PDFRenderer
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SchriftwahlTest {
    private fun p(x: String, sex: String = "M") = Person(xref = x, name = "Johann Friedrich $x", sex = sex, isDead = true)
    private val baum = TafelPerson(p("I1"), listOf(TafelPerson(p("I2", "F"), emptyList()), TafelPerson(p("I3"), emptyList())))

    private fun schriftenIm(doc: PDDocument): Set<String> =
        (0 until doc.numberOfPages).flatMap { i -> doc.getPage(i).resources.fontNames.map { doc.getPage(i).resources.getFont(it).name.substringAfter('+') } }.toSet()

    @Test
    fun farbenUeberschreibenNurDieSchrift() {
        val stil = farben(TafelStil.Pergament)
        val f = farben(TafelOptionen(farbeTitel = 0x7A1F2B, farbeKasten = 0x1F3A6B))
        assertEquals(Color(0x7A1F2B), f.titelText)
        assertEquals(Color(0x1F3A6B), f.text)
        assertEquals(stil.titel, f.titel, "der Schmuckrahmen behaelt die Farbe des Stils")
        assertEquals(stil.titel, farben(TafelOptionen()).titelText)
    }

    @Test
    fun gefundeneSchriftenLassenSichEinbetten() {
        val familien = Systemschriften.familien()
        PDDocument().use { doc ->
            familien.take(25).forEach { fam -> PDType0Font.load(doc, fam.normal) }
        }
    }

    @Test
    fun gewaehlteSchriftStehtImPdfFehlendeFaelltZurueck() {
        val fam = Systemschriften.familien().firstOrNull { it.fett != null } ?: return
        val (doc, _) = tafelPdf(TafelInhalt(nachfahren = baum), TafelOptionen(titel = "Familie Falkenrath", schriftTitel = fam.name, schriftKasten = fam.name,
            farbeTitel = 0x7A1F2B), { null }, "privat", "fuss")
        val bytes = ByteArrayOutputStream().also { doc.save(it); doc.close() }.toByteArray()
        Loader.loadPDF(bytes).use { d ->
            val namen = schriftenIm(d)
            val erwartet = PDDocument().use { PDType0Font.load(it, fam.normal).name.substringAfter('+') }
            assertTrue(erwartet in namen, "$erwartet fehlt in $namen")
            System.getenv("WT_SCHRIFTBILD")?.let { ImageIO.write(PDFRenderer(d).renderImage(0, 1.5f), "png", File(it)) }
        }
        // Eine Vorlage von einem anderen PC: unbekannte Schrift -> die des Stils, kein Fehler
        val (ersatz, _) = tafelPdf(TafelInhalt(nachfahren = baum), TafelOptionen(titel = "T", schriftTitel = "Gibt es nicht", schriftKasten = "Auch nicht"), { null }, "privat", "fuss")
        ersatz.close()
    }
}
