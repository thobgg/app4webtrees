package de.bgghome.webtrees.nativ.data

/**
 * Namen frei benannter Ereignisse ("Ehedispens"), die an diesem Geraet schon eingegeben wurden - der Dialog bietet sie
 * wieder an, damit dasselbe Ereignis immer gleich heisst. Zuletzt benutzte zuerst.
 */
object EreignisNamen {
    private const val SCHLUESSEL = "ereignis_namen"
    private const val HOECHSTENS = 20

    /** Setzt die Plattform beim Start; ohne Ablage gibt es keine Vorschlaege. */
    var ablage: Ablage? = null

    fun liste(): List<String> = ablage?.getString(SCHLUESSEL, null).orEmpty().split('\n').filter { it.isNotBlank() }

    fun merken(name: String) {
        val a = ablage ?: return
        val n = name.trim().replace('\n', ' ')
        if (n.isEmpty()) return
        a.putString(SCHLUESSEL, (listOf(n) + liste().filterNot { it.equals(n, ignoreCase = true) }).take(HOECHSTENS).joinToString("\n"))
    }
}
