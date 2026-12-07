package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.ExtractRequest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TafelGedcomTest {
    @Test
    fun stufenWieImSammelbehaelter() {
        assertEquals(listOf("visitor", "member"), auszugStufen(false, "member"))
        assertEquals(listOf("visitor", "member"), auszugStufen(false, "editor"))
        assertEquals(listOf("visitor", "member", "manager"), auszugStufen(false, "manager"))
        assertEquals(listOf("visitor", "member", "manager", "none"), auszugStufen(true, "member"))
    }

    @Test
    fun anfrageAlsJson() {
        val text = Json.encodeToString(ExtractRequest.serializer(), ExtractRequest(listOf("I1", "I2"), "member", true, "Zweig"))
        assertTrue("\"xrefs\":[\"I1\",\"I2\"]" in text && "\"media\":true" in text && "\"privacy\":\"member\"" in text, text)
    }
}
