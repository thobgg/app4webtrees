package de.bgghome.webtrees.nativ.api

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Medien direkt am Ereignis (2 OBJE), wie api4webtrees sie ab Stufe 67 liefert. */
class EreignisMedienTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun ereignisMitBildUndDokument() {
        val f = json.decodeFromString(FactJson.serializer(), """
            {"id":"abc","tag":"BAPM","label":"Taufe","media":[
              {"xref":"M1","title":"Taufeintrag","mime":"image/jpeg","isImage":true,"thumb":"https://x/thumb","file":"https://x/file","url":"https://x/m1",
               "path":"urkunden/taufe.jpg","type":"document","format":"jpg","notes":["Kirchenbuch, Seite 12"]},
              {"xref":"M2","title":"Abschrift","mime":"application/pdf","isImage":false,"thumb":null,"file":"https://x/f2","url":"https://x/m2",
               "path":null,"type":null,"format":"pdf","notes":[]}]}
        """.trimIndent())
        assertEquals(listOf("M1", "M2"), f.media.map { it.xref })
        assertTrue(f.media[0].isImage)
        assertEquals(listOf("Kirchenbuch, Seite 12"), f.media[0].notes)
        assertNull(f.media[1].thumb)
        assertNull(f.media[1].path)
    }

    @Test
    fun aelteresModulOhneFeld() {
        val f = json.decodeFromString(FactJson.serializer(), """{"id":"abc","tag":"BIRT"}""")
        assertTrue(f.media.isEmpty())
    }

    @Test
    fun antwortNenntNeueKennung() {
        val r = json.decodeFromString(WriteResult.serializer(), """{"ok":true,"xref":"I1","pending":false,"media":"M5","factId":"neu","alreadyLinked":false}""")
        assertEquals("neu", r.factId)
        assertEquals(false, r.alreadyLinked)
    }
}
