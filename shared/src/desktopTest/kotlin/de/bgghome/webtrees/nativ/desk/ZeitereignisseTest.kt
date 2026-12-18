package de.bgghome.webtrees.nativ.desk

import kotlin.test.Test
import kotlin.test.assertEquals

/** Die eigene Liste der Zeitereignisse: "von;bis;Text" oder "Jahr;Text" je Zeile, alles andere faellt weg. */
class ZeitereignisseTest {
    @Test fun liestSpannenUndEinzelneJahre() = assertEquals(
        listOf(Triple(1845, 1847, "Kirchenneubau"), Triple(1811, 1811, "Dorfbrand"), Triple(1700, 1720, "Pest; zweite Welle")),
        zeitereignisseLesen("\uFEFFvon;bis;Ereignis\n# Ortsgeschichte\n1845;1847;Kirchenneubau\n\n1811;Dorfbrand\n1720\t1700\t\"Pest\"\tzweite Welle\n1900;\nohne Jahr"),
    )

    @Test fun fehlendeDateiIstLeer() = assertEquals(emptyList(), eigeneZeitereignisse("/gibt/es/nicht.txt"))
}
