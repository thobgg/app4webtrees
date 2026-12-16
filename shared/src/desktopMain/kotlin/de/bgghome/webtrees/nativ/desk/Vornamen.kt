package de.bgghome.webtrees.nativ.desk

/*
 * Woerterbuch der Vornamen mit Geschlecht (Issue 80), damit der Vorschlag auch in einem kleinen oder neuen Stammbaum und
 * in jeder Sprache kommt. Die Daten stammen aus Wikidata (gemeinfrei, CC0): Vornamen, deren Eintraege sich im Geschlecht
 * einig sind. Wo ein Name je nach Sprache anders vergeben wird (Jean: franzoesisch ein Mann, englisch eine Frau), gilt die
 * Sprache des Programms; sonst gibt es fuer solche Namen keinen Vorschlag.
 */
object Vornamen {
    private class Eintrag(val alle: String?, val jeSprache: Map<String, String>)

    private val liste: Map<String, Eintrag> by lazy {
        val m = HashMap<String, Eintrag>(24000)
        Vornamen::class.java.getResourceAsStream("/vornamen/vornamen.tsv")?.bufferedReader(Charsets.UTF_8)?.useLines { zeilen ->
            zeilen.forEach { z ->
                if (z.isEmpty() || z[0] == '#') return@forEach
                val t = z.split('\t')
                if (t.size < 2) return@forEach
                val je = t.getOrNull(2)?.split(',')?.mapNotNull { p -> p.split('=').takeIf { it.size == 2 }?.let { it[0] to it[1] } }?.toMap().orEmpty()
                m[t[0]] = Eintrag(t[1].takeIf { it == "M" || it == "F" }, je)
            }
        }
        m
    }

    /** "M", "F" oder null fuer den klein geschriebenen Vornamen [name] in der Programmsprache [sprache] (de, en, fr, nl, es). */
    fun geschlecht(name: String, sprache: String): String? = liste[name]?.let { it.jeSprache[sprache] ?: it.alle }
}
