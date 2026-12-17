package de.bgghome.webtrees.nativ.data

/**
 * Namen frei benannter Ereignisse ("Ehedispens"), die an diesem Geraet schon eingegeben wurden - der Dialog bietet sie
 * wieder an, damit dasselbe Ereignis immer gleich heisst. Zuletzt benutzte zuerst. Ereignisse eines Paars (Ehedispens)
 * und einer Person stehen getrennt: was zur Ehe gehoert, wird bei einer Person nicht angeboten (Issue 100).
 */
object EreignisNamen {
    /** Die Namen der Paar-Ereignisse; unter diesem Schluessel stand anfangs alles - es war fuer die Ehedispens gedacht. */
    private const val SCHLUESSEL = "ereignis_namen"
    private const val SCHLUESSEL_PERSON = "ereignis_namen_person"
    private const val HOECHSTENS = 20

    /** Setzt die Plattform beim Start; ohne Ablage gibt es keine Vorschlaege. */
    var ablage: Ablage? = null

    private fun schluessel(familie: Boolean) = if (familie) SCHLUESSEL else SCHLUESSEL_PERSON

    fun liste(familie: Boolean): List<String> = ablage?.getString(schluessel(familie), null).orEmpty().split('\n').filter { it.isNotBlank() }

    fun merken(name: String, familie: Boolean) {
        val a = ablage ?: return
        val n = name.trim().replace('\n', ' ')
        if (n.isEmpty()) return
        a.putString(schluessel(familie), (listOf(n) + liste(familie).filterNot { it.equals(n, ignoreCase = true) }).take(HOECHSTENS).joinToString("\n"))
    }
}
