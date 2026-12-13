package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.Pedigree
import de.bgghome.webtrees.nativ.api.Person
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Umfang und Linienform des Verwandtschaftsbilds; bleibt gespeichert. */
data class VbildWahl(
    val ahnen: Int = 2, val nachkommen: Int = 2, val geschwister: Boolean = true, val eckig: Boolean = false,
    /** Auch die uebrigen Ehen der aelteren Vorfahren mit ihren Kindern und die weiteren Ehen von Stiefeltern; kostet je Vorfahr eine Abfrage. */
    val weitereEhen: Boolean = false,
    /** Zeit von oben nach unten statt von links nach rechts. */
    val hochkant: Boolean = false,
    /** Die Nachkommen der Vorfahren bis zur Generation der Startperson: Onkel und Tanten mit Partnern, Cousins und Cousinen; je Vorfahr eine Abfrage. */
    val seitenlinien: Boolean = false,
) {
    fun sichern() = DeskLayout.prefs.putString("vbild_wahl", "$ahnen;$nachkommen;$geschwister;$eckig;$weitereEhen;$hochkant;$seitenlinien")

    companion object {
        const val MAX_AHNEN = 6
        const val MAX_NACHKOMMEN = 5

        fun laden(): VbildWahl = lesen(DeskLayout.prefs.getString("vbild_wahl", null))

        fun lesen(text: String?): VbildWahl {
            val t = text?.split(';') ?: return VbildWahl()
            return VbildWahl(
                ahnen = t.getOrNull(0)?.toIntOrNull()?.coerceIn(0, MAX_AHNEN) ?: 2,
                nachkommen = t.getOrNull(1)?.toIntOrNull()?.coerceIn(0, MAX_NACHKOMMEN) ?: 2,
                geschwister = t.getOrNull(2)?.toBooleanStrictOrNull() ?: true,
                eckig = t.getOrNull(3)?.toBooleanStrictOrNull() ?: false,
                weitereEhen = t.getOrNull(4)?.toBooleanStrictOrNull() ?: false,
                hochkant = t.getOrNull(5)?.toBooleanStrictOrNull() ?: false,
                seitenlinien = t.getOrNull(6)?.toBooleanStrictOrNull() ?: false,
            )
        }
    }
}

/** Eine Ehe oder Elternschaft im Bild: eigener Knoten zwischen den Partnern und ihren Kindern. */
class VbildEhe(val id: String, val xref: String?, val partner: MutableList<String>, var heirat: EventJson?, val kinder: MutableList<String>)

/** Personen und Ehen des Bilds, noch ohne Platz. */
class VbildGraph(val mitte: String, val personen: Map<String, Person>, val ehen: List<VbildEhe>) {
    /**
     * Das Bild ohne das, was nur ueber die Personen in [enden] zu erreichen ist: von den Startpersonen aus wird ueber
     * Ehen und Kinder weitergegangen, an einer solchen Person aber nicht ueber sie hinaus. Sie selbst bleibt stehen.
     */
    fun gekappt(starts: List<String>, enden: Set<String>): VbildGraph {
        if (enden.isEmpty()) return this
        val beiPerson = HashMap<String, MutableList<VbildEhe>>()
        for (e in ehen) for (x in e.partner + e.kinder) beiPerson.getOrPut(x) { ArrayList() } += e
        val gesehen = LinkedHashSet<String>(); val behalten = HashSet<VbildEhe>()
        val offen = ArrayDeque(starts.filter { it in personen })
        gesehen += offen
        while (offen.isNotEmpty()) {
            val x = offen.removeFirst()
            if (x in enden && x !in starts) continue
            for (e in beiPerson[x].orEmpty()) if (behalten.add(e)) for (y in e.partner + e.kinder) if (gesehen.add(y)) offen += y
        }
        return VbildGraph(mitte, personen.filterKeys { it in gesehen }, ehen.filter { it in behalten })
    }
}

/** Was ein Bild ausmacht: die Mittelperson, weitere Startpersonen mit demselben Umfang, und der Umfang selbst. */
data class VbildAuftrag(val mitte: String, val weitere: List<String>, val wahl: VbildWahl, val enden: Set<String> = emptySet()) {
    val starts: List<String> get() = (listOf(mitte) + weitere).distinct()
}

/**
 * Traegt aus den Antworten des Servers zusammen, wer ins Bild kommt. Dieselbe Ehe kommt aus mehreren Abfragen
 * (Ahnen, Nachkommen der Eltern, Nachkommen der Mittelperson) und wird hier zu einer.
 */
class VbildSammler(private val mitte: String) {
    private val personen = LinkedHashMap<String, Person>()
    private val ehen = ArrayList<VbildEhe>()

    fun person(p: Person) {
        // Die ausfuehrlichere Fassung gewinnt (mit Geburt und Tod)
        val alt = personen[p.xref]
        if (alt == null || (alt.birth == null && alt.death == null && (p.birth != null || p.death != null))) personen[p.xref] = p
    }

    fun ehe(xref: String?, partner: List<Person>, heirat: EventJson?, kinder: List<Person>) {
        if (partner.isEmpty()) return
        partner.forEach(::person); kinder.forEach(::person)
        val ps = partner.map { it.xref }
        val ks = kinder.map { it.xref }
        val da = ehen.firstOrNull { e ->
            e.partner.toSet() == ps.toSet() && (ps.size >= 2 || (xref != null && e.xref == xref) || e.kinder.any { it in ks } || (e.kinder.isEmpty() && ks.isEmpty()))
        }
        if (da == null) { ehen += VbildEhe("e${ehen.size}", xref, ps.toMutableList(), heirat, ks.toMutableList()); return }
        if (da.heirat == null) da.heirat = heirat
        ks.forEach { if (it !in da.kinder) da.kinder += it }
    }

    /** Die Ahnen mit den Ehen ihrer Eltern; [geschwister] nimmt die Geschwister jedes Ahns dazu. */
    fun ahnen(p: Pedigree, geschwister: Boolean) {
        val nachNummer = p.ancestors.associateBy { it.n }
        for (a in p.ancestors) {
            person(a.person)
            val eltern = listOfNotNull(nachNummer[a.n * 2]?.person, nachNummer[a.n * 2 + 1]?.person)
            if (eltern.isNotEmpty()) ehe(null, eltern, a.parentsMarriage, listOf(a.person) + (if (geschwister) a.siblings.orEmpty() else emptyList()))
        }
    }

    /**
     * Die Ehen einer Person mit ihren Partnern; die Kinder und deren Ehen bis [tiefe] Generationen darunter.
     * Ohne [ehenDerJuengsten] stehen die Kinder der letzten Generation allein, ohne ihre eigenen Ehen.
     */
    fun nachkommen(k: DescendantNode, tiefe: Int, ehenDerJuengsten: Boolean = true) {
        person(k.person)
        if (tiefe == 0 && !ehenDerJuengsten) return
        for (f in k.families) {
            val kinder = if (tiefe > 0) f.children else emptyList()
            ehe(f.xref, listOfNotNull(k.person, f.spouse), f.marriage, kinder.map { it.person })
            kinder.forEach { nachkommen(it, tiefe - 1, ehenDerJuengsten) }
        }
    }

    fun fertig(): VbildGraph {
        // Kinder nach Geburt, wenn alle ein Datum haben; sonst in der Reihenfolge des Servers
        for (e in ehen) {
            val tage = e.kinder.map { personen[it]?.birth?.date?.jd ?: 0 }
            if (tage.all { it > 0 }) { val sortiert = e.kinder.zip(tage).sortedBy { it.second }.map { it.first }; e.kinder.clear(); e.kinder += sortiert }
            // Mann vor Frau, wie in den uebrigen Ansichten
            if (e.partner.size == 2 && personen[e.partner[0]]?.sex == "F" && personen[e.partner[1]]?.sex == "M") e.partner.reverse()
        }
        return VbildGraph(mitte, personen, ehen)
    }
}

/** Ein Punkt des Bilds in dp, Ursprung oben links. */
data class VbildPunkt(val x: Float, val y: Float)

class VbildKarte(val person: Person, val x: Float, val y: Float, val w: Float, val h: Float) {
    val mitteX get() = x + w / 2
    val mitteY get() = y + h / 2
}

class VbildEheFeld(val ehe: VbildEhe, val x: Float, val y: Float, val w: Float, val h: Float)

/** Das angeordnete Bild: Karten, Ehefelder und Linien (je Linie ein Startpunkt und Dreiergruppen von Bezier-Punkten). */
class VbildPlan(val breite: Float, val hoehe: Float, val karten: List<VbildKarte>, val ehen: List<VbildEheFeld>, val linien: List<List<VbildPunkt>>, val mitte: VbildKarte?) {
    fun karteBei(x: Float, y: Float): VbildKarte? = karten.firstOrNull { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h }
}

/** Beschreibt den Graphen fuer das Anordnungsprogramm und liest dessen Antwort. Die Groessen gibt wtWin vor, gezeichnet wird hier. */
object VbildAnordnung {
    const val KARTE_W = 250f
    const val KARTE_H = 62f
    const val EHE_W = 164f
    const val EHE_H = 38f
    /** Ehe ohne Datum und Ort: nur die Ringe. */
    const val EHE_KLEIN = 30f
    const val RAND = 24f

    fun eheGross(e: VbildEhe): Boolean = e.heirat?.date?.text?.isNotBlank() == true || e.heirat?.place?.name?.isNotBlank() == true

    /** Die Beschreibung in der Sprache DOT: Zeit von links nach rechts ([hochkant]: von oben nach unten), Kinder in der gegebenen Reihenfolge. */
    fun dot(g: VbildGraph, eckig: Boolean, hochkant: Boolean = false): String = buildString {
        fun zoll(punkte: Float) = "%.4f".format(java.util.Locale.ROOT, punkte / 72f)
        append("digraph G {\nrankdir=").append(if (hochkant) "TB" else "LR").append("; ranksep=0.55; nodesep=0.14; splines=").append(if (eckig) "ortho" else "spline").append("; ordering=out;\n")
        append("node [shape=box, fixedsize=true, label=\"\"]; edge [dir=none];\n")
        val nummer = g.personen.keys.withIndex().associate { (i, x) -> x to "p$i" }
        nummer.values.forEach { append(it).append(" [width=").append(zoll(KARTE_W)).append(", height=").append(zoll(KARTE_H)).append("];\n") }
        for (e in g.ehen) {
            val gross = eheGross(e)
            append(e.id).append(" [width=").append(zoll(if (gross) EHE_W else EHE_KLEIN)).append(", height=").append(zoll(if (gross) EHE_H else EHE_KLEIN)).append("];\n")
            e.partner.forEach { p -> nummer[p]?.let { append(it).append(" -> ").append(e.id).append(";\n") } }
            e.kinder.forEach { k -> nummer[k]?.let { append(e.id).append(" -> ").append(it).append(";\n") } }
        }
        append("}\n")
    }

    /** Die Antwort im Format json0: Knoten mit Mittelpunkt (y nach oben), Kanten als Bezier-Punkte. */
    fun lesen(json: String, g: VbildGraph): VbildPlan {
        val wurzel = Json.parseToJsonElement(json).jsonObject
        val bb = wurzel.getValue("bb").jsonPrimitive.content.split(',').map { it.toFloat() }
        val hoehe = bb[3]
        val xrefs = g.personen.keys.toList()
        val ehen = g.ehen.associateBy { it.id }
        val karten = ArrayList<VbildKarte>(); val felder = ArrayList<VbildEheFeld>()
        for (o in wurzel["objects"]?.jsonArray.orEmpty()) {
            val name = o.jsonObject.getValue("name").jsonPrimitive.content
            val (mx, my) = o.jsonObject.getValue("pos").jsonPrimitive.content.split(',').map { it.toFloat() }
            if (name.startsWith("p")) {
                val p = g.personen[xrefs[name.drop(1).toInt()]] ?: continue
                karten += VbildKarte(p, mx - KARTE_W / 2 + RAND, hoehe - my - KARTE_H / 2 + RAND, KARTE_W, KARTE_H)
            } else {
                val e = ehen[name] ?: continue
                val w = if (eheGross(e)) EHE_W else EHE_KLEIN; val h = if (eheGross(e)) EHE_H else EHE_KLEIN
                felder += VbildEheFeld(e, mx - w / 2 + RAND, hoehe - my - h / 2 + RAND, w, h)
            }
        }
        val linien = wurzel["edges"]?.jsonArray.orEmpty().mapNotNull { k ->
            k.jsonObject["pos"]?.jsonPrimitive?.content?.split(' ')?.filter { it.isNotEmpty() && it[0] != 'e' && it[0] != 's' }
                ?.map { p -> p.split(',').let { VbildPunkt(it[0].toFloat() + RAND, hoehe - it[1].toFloat() + RAND) } }?.takeIf { it.size >= 4 }
        }
        return VbildPlan(bb[2] + 2 * RAND, hoehe + 2 * RAND, karten, felder, linien, karten.firstOrNull { it.person.xref == g.mitte })
    }
}
