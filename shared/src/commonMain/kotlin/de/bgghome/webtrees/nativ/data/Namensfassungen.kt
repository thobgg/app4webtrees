package de.bgghome.webtrees.nativ.data

import de.bgghome.webtrees.nativ.api.Person

/**
 * Ein Name in Fassungen von ausfuehrlich nach knapp, fuer Stellen mit wenig Platz: erst alle Vornamen, dann die
 * Vornamen ausser dem Rufnamen als Anfangsbuchstaben, dann nur der Rufname, dann sein Anfangsbuchstabe - der
 * Familienname bleibt in allen diesen Fassungen ganz. Zuletzt der Rufname allein.
 */
object Namensfassungen {
    /** Der Name, wie er angezeigt wird, geteilt vor dem Familiennamen: "Johann Heinrich" und "Falkenrath jun.". */
    data class Teile(val vor: String, val nach: String)

    /** Eine Fassung des Namens; [mitRufname]: Rufname und Familienname stehen beide ausgeschrieben darin. */
    data class Fassung(val text: String, val mitRufname: Boolean)

    private val LEER = Regex("\\s+")
    private val ANFUEHRUNG = "\"„“”«»‚‘’'"

    /** null, wenn der Familienname fehlt, vorn steht oder im Namen nicht vorkommt - dann bleibt der Name ungeteilt. */
    fun teile(person: Person): Teile? {
        val name = person.name.trim()
        val familie = person.surname.trim()
        if (familie.isEmpty()) return null
        val ab = name.lastIndexOf(familie)
        if (ab <= 0) return null
        val vor = name.substring(0, ab).trim()
        return if (vor.isEmpty()) null else Teile(vor, name.substring(ab).trim())
    }

    /**
     * Die Fassungen, ausfuehrlichste zuerst, ohne Wiederholungen; mindestens der Name selbst. Ohne [initialen] nur
     * der ganze Name, Rufname mit Familienname und der Rufname - fuer Stellen, an denen "J. Falkenrath" neben
     * "Johann" stuende und beides uneinheitlich wirkte.
     */
    fun von(person: Person, initialen: Boolean = true): List<String> = fassungen(person, initialen).map { it.text }

    /** Wie [von], dazu je Fassung, ob Rufname und Familienname noch ausgeschrieben sind. */
    fun fassungen(person: Person, initialen: Boolean = true): List<Fassung> {
        val name = person.name.trim()
        val t = teile(person)
            ?: return listOf(Fassung(name, true), Fassung(name.split(LEER).first(), false)).filter { it.text.isNotEmpty() }.distinctBy { it.text }
        val woerter = t.vor.split(LEER)
        val ruf = rufIndex(woerter, person)
        val rufname = woerter[ruf]
        if (!initialen) return listOf(Fassung(name, true), Fassung("$rufname ${t.nach}", true), Fassung(rufname, false)).distinctBy { it.text }
        // Spitznamen in Anfuehrungszeichen fallen beim Kuerzen weg, Titel und schon gekuerzte Namen bleiben, wie sie sind
        val gekuerzt = woerter.mapIndexedNotNull { i, w ->
            when {
                i == ruf -> w
                w.first() in ANFUEHRUNG -> null
                else -> anfang(w)
            }
        }.joinToString(" ")
        return listOf(
            Fassung(name, true), Fassung("$gekuerzt ${t.nach}", true), Fassung("$rufname ${t.nach}", true),
            Fassung("${anfang(rufname)} ${t.nach}", false), Fassung(rufname, false),
        ).distinctBy { it.text }
    }

    private fun rufIndex(woerter: List<String>, person: Person): Int {
        fun finde(gesucht: String) = if (gesucht.isEmpty()) -1 else woerter.indexOfFirst { it.trim { c -> c in ANFUEHRUNG || c == '*' }.equals(gesucht, ignoreCase = true) }
        val eingetragen = finde(person.call.trim())
        if (eingetragen >= 0) return eingetragen
        val erster = finde(person.given.trim().split(LEER).first())
        return if (erster >= 0) erster else 0
    }

    /** "Heinrich" -> "H.", "Hans-Peter" -> "H.-P."; was schon mit Punkt endet ("Dr.", "Joh."), bleibt. */
    private fun anfang(wort: String): String =
        if (wort.endsWith('.')) wort
        else wort.split('-').filter(String::isNotEmpty).joinToString("-") { it.first().uppercase() + "." }.ifEmpty { wort }
}
