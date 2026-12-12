package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.RepositoryDetail
import de.bgghome.webtrees.nativ.api.RepositoryRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class ArchivAnfrageTest {
    private val alt = RepositoryDetail(xref = "R1", name = "Kreisarchiv Musterstadt", address = "Hauptstr. 1\n12345 Musterstadt", phone = "", email = "", www = "archiv.example")

    @Test
    fun nurGeaendertesGehtAnDenServer() {
        assertEquals(RepositoryRequest(name = alt.name), archivAnfrage(alt, alt.name, alt.address, "", "", alt.www, felder = true))
        assertEquals(RepositoryRequest(name = alt.name, phone = "01234 5678", www = ""), archivAnfrage(alt, alt.name, alt.address, " 01234 5678 ", "", "", felder = true))
        assertEquals(RepositoryRequest(name = "Stadtarchiv"), archivAnfrage(alt, "Stadtarchiv", alt.address, "", "", alt.www, felder = true))
    }

    @Test
    fun anlegenUndAeltererServer() {
        assertEquals(RepositoryRequest(name = "Neu", address = "Weg 2"), archivAnfrage(null, " Neu ", "Weg 2", "", "", "", felder = true))
        // aelterer Server: nur der Name, auch wenn Felder gefuellt waeren
        assertEquals(RepositoryRequest(name = "Neu"), archivAnfrage(null, "Neu", "Weg 2", "1", "a@b", "x", felder = false))
        assertEquals(RepositoryRequest(name = alt.name), archivAnfrage(alt, alt.name, "anders", "1", "", "", felder = false))
    }
}
