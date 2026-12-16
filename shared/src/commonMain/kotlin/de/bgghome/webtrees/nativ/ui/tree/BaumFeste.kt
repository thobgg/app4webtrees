package de.bgghome.webtrees.nativ.ui.tree

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.bgghome.webtrees.nativ.api.Anniversary
import de.bgghome.webtrees.nativ.ui.vonLebenden

/**
 * Was am Baum gefeiert wird: Geburtstage lebender Personen (Ballons ueber der Karte) und Hochzeitstage von Paaren, bei denen
 * beide leben (Herz zwischen den Karten) - heute und in den naechsten [TAGE] Tagen.
 */
class BaumFeste private constructor(val geburtstage: Map<String, Anniversary>, private val hochzeitstage: Map<Set<String>, Anniversary>) {
    fun hochzeitstag(paar: Pair<String, String>?): Anniversary? = paar?.let { hochzeitstage[setOf(it.first, it.second)] }

    val leer: Boolean get() = geburtstage.isEmpty() && hochzeitstage.isEmpty()

    /** Der Jahrestag, auf dessen Zeichen der Punkt (Baumkoordinaten) liegt - fuer den Hinweis am Mauszeiger. */
    fun at(layout: TreeLayout, x: Float, y: Float): Anniversary? {
        if (leer) return null
        layout.connectors.forEach { c ->
            val tag = if (c.spouse) hochzeitstag(c.paar) else null
            if (tag != null && c.ringMitte.let { (rx, ry) -> kotlin.math.abs(x - rx) <= HERZ / 2 && kotlin.math.abs(y - ry) <= HERZ / 2 }) return tag
        }
        return layout.boxes.firstOrNull { b -> b.person.xref in geburtstage && x >= b.right - BALLONS_B + BALLONS_DX && x <= b.right + BALLONS_DX && y >= b.y - BALLONS_H && y <= b.y }
            ?.let { geburtstage[it.person.xref] }
    }

    companion object {
        const val TAGE = 7
        /** Flaeche der Ballons: Breite, Hoehe und Ueberstand nach rechts ueber die Karte; ihr Fuss steht auf der Oberkante. */
        const val BALLONS_B = 56f
        const val BALLONS_H = 46f
        const val BALLONS_DX = 14f
        const val HERZ = 32f

        val KEINE = BaumFeste(emptyMap(), emptyMap())

        fun aus(jahrestage: List<Anniversary>): BaumFeste {
            val nah = jahrestage.filter { it.inDays in 0..TAGE && it.vonLebenden() }.sortedBy { it.inDays }
            val geburt = LinkedHashMap<String, Anniversary>()
            val heirat = LinkedHashMap<Set<String>, Anniversary>()
            nah.forEach { tag ->
                when (tag.tag) {
                    "BIRT" -> (tag.person?.xref ?: tag.xref).takeIf { it.isNotBlank() }?.let { geburt.getOrPut(it) { tag } }
                    "MARR" -> if (tag.couple.size == 2) heirat.getOrPut(tag.couple.map { it.xref }.toSet()) { tag }
                }
            }
            return if (geburt.isEmpty() && heirat.isEmpty()) KEINE else BaumFeste(geburt, heirat)
        }
    }
}

private val FEST_ROT = Color(0xFFC62828)
private val FEST_GELB = Color(0xFFF2A900)
private val FEST_BLAU = Color(0xFF1E88A8)
private val SCHNUR = Color(0xFF555555)

/** Drei Ballons an Schnueren, die unten zusammenlaufen; die Flaeche ist [BaumFeste.BALLONS_B] x [BaumFeste.BALLONS_H]. */
internal fun DrawScope.ballons() {
    val fuss = Offset(size.width * 0.45f, size.height)
    val rx = size.width * 0.17f
    val ry = size.height * 0.25f
    listOf(Triple(0.20f, 0.40f, FEST_GELB), Triple(0.78f, 0.44f, FEST_BLAU), Triple(0.50f, 0.27f, FEST_ROT)).forEach { (fx, fy, farbe) ->
        val c = Offset(size.width * fx, size.height * fy)
        val knoten = size.height * 0.08f
        drawLine(SCHNUR, Offset(c.x, c.y + ry), fuss, strokeWidth = size.width * 0.02f)
        drawOval(farbe, Offset(c.x - rx, c.y - ry), Size(rx * 2, ry * 2))
        drawOval(Color.White.copy(alpha = 0.55f), Offset(c.x - rx * 0.55f, c.y - ry * 0.65f), Size(rx * 0.45f, ry * 0.55f))
        drawPath(Path().apply { moveTo(c.x, c.y + ry - 1f); lineTo(c.x - knoten * 0.7f, c.y + ry + knoten); lineTo(c.x + knoten * 0.7f, c.y + ry + knoten); close() }, farbe)
    }
}

/** Ein rotes Herz mit weissem Rand, [breite] breit, um [m]. */
internal fun DrawScope.herz(m: Offset, breite: Float) {
    fun form(b: Float) = Path().apply {
        val h = b / 2
        moveTo(m.x, m.y + h * 0.80f)
        cubicTo(m.x - h * 1.45f, m.y - h * 0.10f, m.x - h * 0.75f, m.y - h * 1.05f, m.x, m.y - h * 0.35f)
        cubicTo(m.x + h * 0.75f, m.y - h * 1.05f, m.x + h * 1.45f, m.y - h * 0.10f, m.x, m.y + h * 0.80f)
        close()
    }
    drawPath(form(breite * 1.25f), Color.White)
    drawPath(form(breite), FEST_ROT)
}
