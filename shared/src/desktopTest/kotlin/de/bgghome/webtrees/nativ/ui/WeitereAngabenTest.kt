package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.AddIndividualRequest
import de.bgghome.webtrees.nativ.api.FactRequest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeitereAngabenTest {
    private val json = Json { explicitNulls = false }

    @Test
    fun leereAngabenFallenWeg() {
        assertNull(weitereFakten("", " ", " ", null, "", ""))
        assertNull(weitereFakten("", "", "", "BURI", "", ""))
    }

    @Test
    fun taufeBerufUndBegraebnis() {
        val f = weitereFakten("12 MAR 1850", " Aschach ", " Bauer ", "BURI", "", "Aschach")
        assertEquals(
            listOf(
                FactRequest(tag = "CHR", date = "12 MAR 1850", place = "Aschach"),
                FactRequest(tag = "OCCU", value = "Bauer"),
                FactRequest(tag = "BURI", place = "Aschach"),
            ),
            f,
        )
    }

    @Test
    fun einaescherungNurBeiVerstorbenen() {
        assertEquals(listOf(FactRequest(tag = "CREM", date = "2001")), weitereFakten("", "", "", "CREM", "2001", ""))
        assertNull(weitereFakten("", "", "", null, "2001", "Köln"))
    }

    @Test
    fun ohneWeitereAngabenKeinFeldImJson() {
        val text = json.encodeToString(AddIndividualRequest.serializer(), AddIndividualRequest(relation = "child", given = "Anna"))
        assertFalse("facts" in text)
        assertFalse("nickname" in text)
    }

    @Test
    fun spitznameGehtMit() {
        val text = json.encodeToString(AddIndividualRequest.serializer(), AddIndividualRequest(relation = "none", given = "Johannes", nickname = "Jan"))
        assertTrue("\"nickname\":\"Jan\"" in text, text)
    }
}
