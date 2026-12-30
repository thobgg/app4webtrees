package de.bgghome.webtrees.nativ

import de.bgghome.webtrees.nativ.api.Info
import de.bgghome.webtrees.nativ.api.MediaRotateResult
import de.bgghome.webtrees.nativ.api.aufDiesemServer
import de.bgghome.webtrees.nativ.api.rechtsseiten
import org.junit.Assert.assertFalse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Info.legalLinks (Stufe 70) und die Antwort von MediaRotate (Stufe 69). */
class RechtsseitenTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun aelterServerOhneFeldZeigtNichts() {
        val info = json.decodeFromString(Info.serializer(), """{"api":68,"module":"1.49.0"}""")
        assertTrue(info.rechtsseiten().isEmpty())
        assertTrue((null as Info?).rechtsseiten().isEmpty())
    }

    @Test
    fun nurEintraegeMitTitelUndHttpAdresse() {
        val info = json.decodeFromString(Info.serializer(), """{"api":70,"module":"1.49.0","legalLinks":[
            {"types":["imprint","privacy"],"title":"Impressum und Datenschutz","url":"https://example.org/impressum"},
            {"types":["sonstiges"],"title":"Hausordnung","url":"http://example.org/haus"},
            {"types":["terms"],"title":"","url":"https://example.org/agb"},
            {"types":["privacy"],"title":"Skript","url":"javascript:alert(1)"},
            {"types":["privacy"],"title":"Datei","url":"file:///etc/passwd"}]}""")
        assertEquals(listOf("Impressum und Datenschutz", "Hausordnung"), info.rechtsseiten().map { it.title })
        assertEquals(listOf("imprint", "privacy"), info.rechtsseiten().first().types)
    }

    @Test
    fun eigeneSeitenErkennen() {
        val basis = "https://baum.example.org/webtrees/"
        assertTrue(aufDiesemServer("https://BAUM.example.org/webtrees/index.php?route=%2Fmodule%2Fprivacy-policy%2FPage%2Ft", basis))
        assertTrue(aufDiesemServer("http://192.168.1.5:8095/index.php?route=x", "http://192.168.1.5:8095"))
        assertFalse(aufDiesemServer("https://example.org/impressum/", basis))
        assertFalse(aufDiesemServer("http://192.168.1.5:8096/x", "http://192.168.1.5:8095"))
        assertFalse(aufDiesemServer("kein", basis) || aufDiesemServer("https://baum.example.org/", ""))
    }

    @Test
    fun antwortDerDrehung() {
        val r = json.decodeFromString(MediaRotateResult.serializer(), """{"ok":true,"xref":"M45","pending":false,"file":"fotos/a-turned.jpg","turnedCrops":2}""")
        assertEquals("fotos/a-turned.jpg", r.file)
        assertEquals(2, r.turnedCrops)
    }
}
