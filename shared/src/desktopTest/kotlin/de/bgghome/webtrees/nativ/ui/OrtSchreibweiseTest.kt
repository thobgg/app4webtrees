package de.bgghome.webtrees.nativ.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ein Ort, den es in anderer Gross-/Kleinschreibung schon gibt, wird in der vorhandenen Schreibweise gespeichert. */
class OrtSchreibweiseTest {
    private val bekannte = listOf("Musterdorf, Kreis Beispiel, Land", "Kreis Beispiel, Land", "Land")

    @Test fun hoehereEbenenFolgenDemVorhandenenOrt() =
        assertEquals("Weiler, Musterdorf, Kreis Beispiel, Land", ortSchreibweise("Weiler, musterdorf, kreis beispiel, land", bekannte))

    @Test fun ganzerOrtFolgtDemVorhandenen() =
        assertEquals("Musterdorf, Kreis Beispiel, Land", ortSchreibweise("musterdorf,kreis beispiel , LAND", bekannte))

    @Test fun gleicheSchreibweiseBleibt() {
        assertNull(ortSchreibweise("Musterdorf, Kreis Beispiel, Land", bekannte))
        assertNull(ortSchreibweise("Weiler, Musterdorf, Kreis Beispiel, Land", bekannte))
    }

    @Test fun unbekannterOrtBleibt() = assertNull(ortSchreibweise("Anderswo, Fremdes Land", bekannte))

    @Test fun getippteSchreibweiseGibtEsSchon() =
        assertNull(ortSchreibweise("kreis beispiel, land", bekannte + "kreis beispiel, land"))
}
