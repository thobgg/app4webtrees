package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FactRequest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Ein neues Ereignis Tod ergaenzt die blosse Angabe "verstorben", legt aber neben einem datierten Tod einen weiteren an. */
class TodErgaenzenTest {
    private val neu = FactRequest(tag = "DEAT", date = "13 JUL 1872", place = "Musterdorf")
    private val verstorben = FactJson(id = "a", tag = "DEAT", value = "ja", gedcomValue = "Y")

    @Test fun ergaenztVerstorben() = assertEquals("a", todErgaenzen(neu, listOf(FactJson(id = "n", tag = "NAME"), verstorben)).factId)

    @Test fun datierterTodBleibt() =
        assertEquals(null, todErgaenzen(neu, listOf(FactJson(id = "b", tag = "DEAT", date = DateJson(gedcom = "1870")))).factId)

    @Test fun zweiTodeBleiben() = assertEquals(null, todErgaenzen(neu, listOf(verstorben, verstorben.copy(id = "c"))).factId)

    @Test fun andereEreignisseUndAenderungenBleiben() {
        assertEquals(null, todErgaenzen(FactRequest(tag = "BURI", date = "1872"), listOf(verstorben)).factId)
        assertEquals("x", todErgaenzen(neu.copy(factId = "x"), listOf(verstorben)).factId)
    }

    @Test fun ohneRohwertBleibtEsBeimNeuen() = assertEquals(null, todErgaenzen(neu, listOf(verstorben.copy(gedcomValue = null))).factId)
}
