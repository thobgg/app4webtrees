package de.bgghome.webtrees.nativ.ui.tree

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.data.Namensfassungen
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.ui.unit.sp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.ui.Avatar
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.ui.LocalDeskTeile
import de.bgghome.webtrees.nativ.ui.fillForSex
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import de.bgghome.webtrees.nativ.ui.treeColors
import kotlinx.coroutines.launch

private const val MIN_SCALE = 0.2f
/** "Alles zeigen" darf weiter herausgehen als das Mausrad - ein Baum mit Geschwistern und Cousins ist oft breiter als fuenf Fenster. */
private const val FIT_MIN_SCALE = 0.03f
private const val MAX_SCALE = 2.5f

/**
 * Zoom nach Bedeutung: beim Herauszoomen wird nicht alles kleiner, sondern die Karte zeigt weniger - erst faellt
 * das Portraet weg, dann kuerzen sich Name und Lebensdaten, zuletzt bleibt ein Kasten in der Geschlechtsfarbe. Beim
 * Hineinzoomen kommen Tag und Ort von Geburt und Tod dazu. Die Schrift bleibt dabei auf dem Schirm lesbar, weil sie
 * je Stufe im Baum groesser oder kleiner gesetzt wird; was in einer Stufe in die Karte passt, waehlt [kartenText].
 */
enum class DetailLevel(
    /** Schriftfaktor gegenueber der Vollkarte - hebt auf, was der Zoom wegnimmt oder dazugibt */
    val textScale: Float,
) { Detail(0.625f), Full(1f), Compact(1.5f), Mini(2.4f), Box(1f) }

fun levelFor(scale: Float): DetailLevel = when {
    scale >= 1.6f -> DetailLevel.Detail
    scale >= 0.75f -> DetailLevel.Full
    scale >= 0.45f -> DetailLevel.Compact
    scale >= 0.28f -> DetailLevel.Mini
    else -> DetailLevel.Box
}

/** Die Stelle des Tipps und acht Punkte um sie herum, in Anteilen des Umkreises. */
private val TIPP_UMKREIS = listOf(0f to 0f, -1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f, -0.7f to -0.7f, 0.7f to -0.7f, -0.7f to 0.7f, 0.7f to 0.7f)

/**
 * Der Baum als frei verschieb- und zoombare Flaeche, Karten im Stil gaengiger Stammbaum-Apps.
 *
 * Tipps werden hier selbst ausgewertet (Bildschirmpunkt -> Baumkoordinate -> Karte) statt ueber
 * clickable() an den Karten: Compose liefert Beruehrungen nicht an Kinder, die ausserhalb der
 * Grenzen ihres Elternelements liegen - und genau das sind bei einem grossen Baum die meisten.
 *
 * @param initialScale Start-Zoom: am Handy kleiner, damit mehr Baum auf den Bildschirm passt.
 */
@Composable
fun FamilyTreeView(
    layout: TreeLayout?,
    selected: String?,
    fullscreen: Boolean,
    initialScale: Float,
    /** Handy: nur die zwei Knoepfe, die keine Geste ersetzt (zur Mittelperson, alles zeigen). */
    compact: Boolean,
    onToggleFullscreen: () -> Unit,
    onPerson: (Person) -> Unit,
    onPlus: (Person) -> Unit,
    onExpand: (n: Int, xref: String) -> Unit,
    /** Handy: langer Druck auf eine Karte haengt den Baum um - sie wird Mittelperson. Ohne diesen Weg tut der lange Druck nichts. */
    onMakeRoot: ((Person) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** Desktop: Rechtsklick auf eine Karte, mit der Stelle im Baumfenster (fuer das Kontextmenue). */
    onSecondary: ((Person, Offset) -> Unit)? = null,
    /** Desktop: Doppelklick auf eine Karte; ohne diesen Weg zoomt der Doppeltipp wie bisher. */
    onOpen: ((Person) -> Unit)? = null,
    /** Desktop: kein Vollbild-Knopf, das Fenster selbst laesst sich maximieren. */
    showFullscreen: Boolean = true,
    /** Tipp auf "weiter nach unten" unter einer Karte der untersten Reihe: ihre Nachkommen nachladen. */
    onExpandDown: (xref: String) -> Unit = {},
    /** Tipp auf "zuklappen" unter einer aufgeklappten Karte. */
    onCollapse: (xref: String) -> Unit = {},
    /**
     * Zoom und Versatz von aussen gemerkt: am Handy ersetzt die Profilseite den Baum, und ohne diesen Halter
     * stuende er beim Zurueck wieder bei der Mittelperson statt dort, wo man war (Issue 35).
     */
    ansicht: BaumAnsicht? = null,
    /** Geburtstage und Hochzeitstage Lebender in den naechsten Tagen: Ballons ueber der Karte, Herz zwischen dem Paar. */
    feste: BaumFeste = BaumFeste.KEINE,
    /**
     * Handy und Tablet: ein Tipp auf eine Karte verschiebt den Baum nicht, und er bleibt auf dem Schirm stehen, wenn
     * daneben das Profil auf- oder zugeht. Am PC holt der Klick die Karte wie bisher in die Mitte.
     */
    stehenbleiben: Boolean = LocalDeskTeile.current == null,
    /**
     * Tablet in der vollstaendigen Ansicht: was dort sonst die Maus tut, tut der Finger - langes Druecken oeffnet das Menue
     * der Karte ([onSecondary]), ein Tipp auf Ringe, Ballons oder Herz zeigt deren Hinweis.
     */
    finger: Boolean = false,
) {
    if (layout == null) {
        Box(modifier.fillMaxSize().background(treeColors.canvas ?: MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val density = LocalDensity.current.density
    val lineColor = treeColors.connector
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val halter = ansicht ?: remember { BaumAnsicht() }
    val messer = rememberTextMeasurer()
    val schriftgrad = LocalDensity.current.fontScale
    // Was jede Karte je Stufe zeigt, einmal ausgemessen und gemerkt - Hin- und Herzoomen misst nicht neu
    val kartenTexte = remember(layout, density, schriftgrad) { mutableMapOf<String, KartenText>() }

    // Rueckt die Flaeche auf dem Schirm (das Profil daneben geht auf oder zu), den Baum um denselben Weg zurueckschieben:
    // jede Karte bleibt, wo sie war. Laege die gewaehlte Karte danach ausserhalb, nur so weit ruecken, dass sie zu sehen ist.
    val stehen = Modifier.onGloballyPositioned { flaeche ->
        val neu = flaeche.positionInRoot()
        val alt = halter.ursprung
        val vorher = halter.flaeche
        halter.ursprung = neu
        halter.flaeche = flaeche.size
        if (!stehenbleiben || alt == null || alt == neu) return@onGloballyPositioned
        val weg = neu - alt
        val versatz = halter.offsetState.value - weg
        halter.offsetState.value = versatz
        val box = layout.boxes.firstOrNull { it.person.xref == selected } ?: return@onGloballyPositioned
        val s = halter.scaleState.value * density
        val links = box.x * s + versatz.x
        val oben = box.y * s + versatz.y
        val rechts = links + TreeLayout.BOX_W * s
        val unten = oben + TreeLayout.BOX_H * s
        val warZuSehen = (links + rechts) / 2 + weg.x in 0f..vorher.width.toFloat() && (oben + unten) / 2 + weg.y in 0f..vorher.height.toFloat()
        if (!warZuSehen) return@onGloballyPositioned
        val rand = 16f * density
        val dx = if (links < rand) rand - links else if (rechts > flaeche.size.width - rand) maxOf(flaeche.size.width - rand - rechts, rand - links) else 0f
        val dy = if (oben < rand) rand - oben else if (unten > flaeche.size.height - rand) maxOf(flaeche.size.height - rand - unten, rand - oben) else 0f
        if (dx != 0f || dy != 0f) scope.launch {
            Animatable(versatz, Offset.VectorConverter).animateTo(versatz + Offset(dx, dy)) { halter.offsetState.value = value }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().then(stehen).clipToBounds().background(treeColors.canvas ?: MaterialTheme.colorScheme.background)) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()

        // Neue Mittelperson -> in die Mitte ruecken, Zoom behalten.
        val focusKey = layout.focus.person.xref
        var scale by halter.scaleState
        // Nach "Alles zeigen" unter MIN_SCALE: das Rad darf von dort aus weiterzoomen, ohne auf MIN_SCALE zu springen.
        var minScale by halter.minScaleState
        // Nur ein Stufenwechsel setzt die Karten neu zusammen, nicht jeder Zoom-Schritt.
        val level by remember { derivedStateOf { levelFor(scale) } }
        if (halter.scaleState.value.isNaN()) scale = initialScale
        if (halter.focusKey != focusKey) {
            halter.focusKey = focusKey
            halter.offsetState.value = Offset(viewW / 2 - layout.focus.centerX * density * scale, viewH / 2 - layout.focus.centerY * density * scale)
            halter.anchorState.value = Offset(layout.focus.centerX, layout.focus.centerY)
            // Der Versatz gilt fuer die Flaeche, wie sie jetzt liegt - nicht gegen eine fruehere Lage verrechnen
            halter.ursprung = null
        }
        var offset by halter.offsetState

        // Gleiche Mittelperson, aber neuer Baum (jemand wurde hinzugefuegt): die Koordinaten verschieben sich,
        // weil der Baum breiter wird - so nachfuehren, dass die Mittelperson an ihrer Bildschirmstelle bleibt.
        var anchor by halter.anchorState
        val current = Offset(layout.focus.centerX, layout.focus.centerY)
        if (anchor != current) {
            offset += (anchor - current) * (density * scale)
            anchor = current
        }

        fun zoomBy(factor: Float, around: Offset) {
            val newScale = (scale * factor).coerceIn(minScale, MAX_SCALE)
            val applied = newScale / scale
            offset = (offset - around) * applied + around
            scale = newScale
        }

        fun fitAll() {
            val fit = minOf(viewW / (layout.width * density), viewH / (layout.height * density)).coerceIn(FIT_MIN_SCALE, 1f)
            minScale = minOf(MIN_SCALE, fit)
            scale = fit
            offset = Offset((viewW - layout.width * density * fit) / 2, (viewH - layout.height * density * fit) / 2)
        }

        /** Karte nach einem Tipp sanft in die Bildmitte holen. */
        fun centerOn(box: TreeBox) {
            val target = Offset(viewW / 2 - box.centerX * density * scale, viewH / 2 - box.centerY * density * scale)
            scope.launch {
                Animatable(offset, Offset.VectorConverter).animateTo(target) { offset = value }
            }
        }

        // Zeiger auf den Ringen eines Paars: Hinweis mit Datum und Ort der Heirat (mit Maus; am Tablet der Tipp, siehe [finger])
        var ringHinweis by remember(layout) { mutableStateOf<Pair<Connector, Offset>?>(null) }
        // Zeiger auf Ballons oder Herz: welcher Jahrestag es ist und wann
        // Der Tipp-Erkenner haengt nur am Aufbau; die Jahrestage liest er in ihrem jeweiligen Stand
        val festeJetzt by androidx.compose.runtime.rememberUpdatedState(feste)
        var festHinweis by remember(layout, feste) { mutableStateOf<Pair<de.bgghome.webtrees.nativ.api.Anniversary, Offset>?>(null) }

        fun boxAtScreen(p: Offset): TreeBox? =
            layout.boxAt((p.x - offset.x) / (scale * density), (p.y - offset.y) / (scale * density))?.takeIf { !it.person.isPrivate }

        Box(
            Modifier
                .fillMaxSize()
                // Maus: das Rad zoomt um den Zeiger, die rechte Taste oeffnet das Kontextmenue einer Karte.
                // Am Handy kommen diese Ereignisse nicht vor (nur mit angeschlossener Maus).
                .pointerInput(layout) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            when {
                                event.type == PointerEventType.Scroll -> {
                                    val dy = change.scrollDelta.y
                                    if (dy != 0f) zoomBy(if (dy < 0) 1.12f else 1 / 1.12f, change.position)
                                    change.consume()
                                }
                                event.type == PointerEventType.Move || event.type == PointerEventType.Enter -> {
                                    val p = change.position
                                    val c = layout.heiratAt((p.x - offset.x) / (scale * density), (p.y - offset.y) / (scale * density))
                                    if (c != ringHinweis?.first) ringHinweis = c?.let { it to p }
                                    val f = if (level == DetailLevel.Box) null else feste.at(layout, (p.x - offset.x) / (scale * density), (p.y - offset.y) / (scale * density))
                                    if (f != festHinweis?.first) festHinweis = f?.let { it to p }
                                }
                                event.type == PointerEventType.Exit -> { ringHinweis = null; festHinweis = null }
                                event.type == PointerEventType.Press && event.buttons.isSecondaryPressed && onSecondary != null -> {
                                    boxAtScreen(change.position)?.let { onSecondary(it.person, change.position) }
                                    change.consume()
                                }
                            }
                        }
                    }
                }
                .pointerInput(layout) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        zoomBy(zoom, centroid)
                        offset += pan
                    }
                }
                .pointerInput(layout) {
                    detectTapGestures(
                        // Nur setzen, wenn der Aufrufer ihn will - sonst bliebe ein langsamer Klick ohne onTap.
                        onLongPress = onMakeRoot?.let { makeRoot ->
                            fun(tap: Offset) {
                                boxAtScreen(tap)?.takeIf { !it.isFocus }?.let { box ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    makeRoot(box.person)
                                }
                            }
                        } ?: onSecondary?.takeIf { finger }?.let { menue ->
                            fun(tap: Offset) {
                                boxAtScreen(tap)?.let { box ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menue(box.person, tap)
                                }
                            }
                        },
                        onDoubleTap = { tap ->
                            val box = if (onOpen != null) boxAtScreen(tap) else null
                            if (box != null) onOpen?.invoke(box.person) else zoomBy(1.6f, tap)
                        },
                        onTap = { tap ->
                            val x = (tap.x - offset.x) / (scale * density)
                            val y = (tap.y - offset.y) / (scale * density)

                            val expand = layout.expandAt(x, y)
                            val expandDown = layout.expandDownAt(x, y)
                            val collapse = layout.collapseAt(x, y)
                            val plus = layout.plusAt(x, y)
                            val box = layout.boxAt(x, y)
                            // Mit dem Finger gibt es kein Ueberfahren: der Tipp auf Ballons, Herz oder Ringe zeigt den Hinweis, der naechste nimmt ihn weg
                            // Herz und Ringe sind kleiner als eine Fingerkuppe: neben der Stelle selbst zaehlt ihr Umkreis (16 dp am Bildschirm)
                            fun <T> imUmkreis(suche: (Float, Float) -> T?): T? {
                                val r = 16f / scale
                                return TIPP_UMKREIS.firstNotNullOfOrNull { (dx, dy) -> suche(x + dx * r, y + dy * r) }
                            }
                            val fest = if (finger && level != DetailLevel.Box) imUmkreis { px, py -> festeJetzt.at(layout, px, py) } else null
                            val ring = if (finger) imUmkreis { px, py -> layout.heiratAt(px, py) } else null
                            if (finger) { festHinweis = null; ringHinweis = null }
                            when {
                                expand != null && expand.ahnen != null -> onExpand(expand.ahnen, expand.person.xref)
                                expandDown != null -> onExpandDown(expandDown.person.xref)
                                collapse != null -> onCollapse(collapse.person.xref)
                                plus != null -> onPlus(plus.person)
                                box != null && !box.person.isPrivate -> {
                                    if (!stehenbleiben) centerOn(box)
                                    onPerson(box.person)
                                }
                                fest != null -> { festHinweis = fest to tap }
                                ring != null -> { ringHinweis = ring to tap }
                            }
                        },
                    )
                },
        ) {
            Box(
                Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                    .requiredSize(layout.width.dp, layout.height.dp),
            ) {
                val bandColor = MaterialTheme.colorScheme.outlineVariant
                val ringColor = MaterialTheme.colorScheme.onSurfaceVariant
                val ringFill = treeColors.canvas ?: MaterialTheme.colorScheme.background

                Canvas(Modifier.fillMaxSize()) {
                    // Linien werden beim Herauszoomen nicht duenner als ein Pixel - sonst verschwindet der Baum vor den Karten.
                    val lineWidth = (1.3f * density / scale).coerceIn(1.3f * density, maxOf(4f * density, 1f / scale))
                    val stroke = Stroke(width = lineWidth, cap = StrokeCap.Round, pathEffect = PathEffect.cornerPathEffect(10f * density))

                    // Generationsbaender: eine feine Linie zwischen je zwei Reihen, ueber die ganze Breite
                    layout.rows.zipWithNext { above, below ->
                        val y = (above + TreeLayout.BOX_H + (below - above - TreeLayout.BOX_H) / 2) * density
                        drawLine(bandColor, Offset(0f, y), Offset(size.width, y), strokeWidth = lineWidth * 0.8f)
                    }

                    layout.connectors.forEach { line ->
                        val path = Path()
                        line.points.forEachIndexed { index, (x, y) ->
                            if (index == 0) path.moveTo(x * density, y * density) else path.lineTo(x * density, y * density)
                        }
                        drawPath(path, lineColor, style = stroke)

                        // Ehe-Symbol: zwei Ringe auf der Linie zwischen Partnern - nicht mehr, wenn die Karten nur noch Kaesten sind
                        if (line.spouse && level != DetailLevel.Box && feste.hochzeitstag(line.paar) == null) {
                            val (rx, ry) = line.ringMitte
                            val cx = rx * density; val cy = ry * density
                            val r = 4.5f * density * level.textScale.coerceAtMost(1.5f)
                            val ring = Stroke(width = 1.2f * density)
                            drawCircle(ringFill, r * 1.9f, Offset(cx, cy))
                            drawCircle(ringColor, r, Offset(cx - r * 0.6f, cy), style = ring)
                            drawCircle(ringColor, r, Offset(cx + r * 0.6f, cy), style = ring)
                        }
                    }
                }

                layout.boxes.forEach { box ->
                    TreeCard(box, level, isSelected = box.person.xref == selected, showPlus = layout.hasPlus(box), expandDownDx = layout.expandDownDx(box), geburtstag = box.person.xref in feste.geburtstage,
                        messer = messer, kartenTexte = kartenTexte)
                }

                // Hochzeitstag: ein Herz statt der Ringe, ueber den Karten, weil es breiter ist als die Luecke zwischen ihnen
                if (!feste.leer && level != DetailLevel.Box) Canvas(Modifier.fillMaxSize()) {
                    layout.connectors.forEach { line ->
                        if (line.spouse && feste.hochzeitstag(line.paar) != null) line.ringMitte.let { (rx, ry) -> herz(Offset(rx * density, ry * density), BaumFeste.HERZ * density) }
                    }
                }
            }
        }

        festHinweis?.let { (tag, wo) ->
            val wann = when (tag.inDays) {
                0 -> stringResource(Res.string.anniv_today)
                1 -> stringResource(Res.string.anniv_tomorrow)
                else -> pluralStringResource(Res.plurals.anniv_in_days, tag.inDays, tag.inDays)
            }
            Text(
                wann + ": " + (if (tag.years > 0) pluralStringResource(Res.plurals.anniv_line, tag.years, tag.label, tag.years) else tag.label),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1,
                modifier = Modifier.graphicsLayer { translationX = wo.x + 14f * density; translationY = wo.y + 16f * density }
                    .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        if (festHinweis == null) ringHinweis?.let { (c, wo) ->
            val h = c.heirat ?: return@let
            val text = listOf(h.date?.text.orEmpty(), de.bgghome.webtrees.nativ.data.Ortsanzeige.text(h.place?.name)).filter(String::isNotBlank).joinToString(", ")
            if (text.isNotBlank()) Text(
                stringResource(Res.string.desk_family_status_married) + ": " + text,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1,
                modifier = Modifier.graphicsLayer { translationX = wo.x + 14f * density; translationY = wo.y + 16f * density }
                    .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Am PC eine Reglerleiste oben rechts mit beschrifteten Knoepfen, am Handy die schwebenden Knoepfe unten rechts
        if (LocalDeskTeile.current != null) Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolButton("−", stringResource(Res.string.tree_zoom_out)) { zoomBy(1 / 1.4f, Offset(viewW / 2, viewH / 2)) }
            ToolButton("+", stringResource(Res.string.tree_zoom_in)) { zoomBy(1.4f, Offset(viewW / 2, viewH / 2)) }
            ToolButton("▣", stringResource(Res.string.tree_fit), mitText = true) { fitAll() }
            ToolButton("◎", stringResource(Res.string.tree_center), mitText = true) { centerOn(layout.focus) }
            if (showFullscreen) ToolButton(if (fullscreen) "⤡" else "⤢", stringResource(Res.string.tree_fullscreen), mitText = true, onClick = onToggleFullscreen)
        } else
        Column(Modifier.align(Alignment.BottomEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Auch am Handy anbieten: dort bringt das Vollbild den meisten Platz.
            if (showFullscreen) ToolButton(if (fullscreen) "⤡" else "⤢", stringResource(Res.string.tree_fullscreen), onClick = onToggleFullscreen)
            ToolButton("◎", stringResource(Res.string.tree_center)) { centerOn(layout.focus) }
            ToolButton("▣", stringResource(Res.string.tree_fit)) { fitAll() }
            if (!compact) {
                ToolButton("+", stringResource(Res.string.tree_zoom_in)) { zoomBy(1.4f, Offset(viewW / 2, viewH / 2)) }
                ToolButton("−", stringResource(Res.string.tree_zoom_out)) { zoomBy(1 / 1.4f, Offset(viewW / 2, viewH / 2)) }
            }
        }
    }
}

@Composable
private fun ToolButton(glyph: String, description: String, mitText: Boolean = false, onClick: () -> Unit) {
    // Am PC ein Knopf des Bausatzes; Einpassen, Zentrieren und Vollbild mit ihrem Wort statt eines Zeichens
    val teile = LocalDeskTeile.current
    if (teile != null) {
        teile.KnopfInhalt(0, onClick, Modifier.semantics { contentDescription = description }, true,
            androidx.compose.foundation.layout.PaddingValues(horizontal = if (mitText) 10.dp else 4.dp, vertical = 3.dp)) {
            Text(if (mitText) description else glyph, style = if (mitText) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        }
        return
    }
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Text(glyph, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun TreeCard(
    box: TreeBox, level: DetailLevel, isSelected: Boolean, showPlus: Boolean, expandDownDx: Float = 0f, geburtstag: Boolean = false,
    messer: TextMeasurer, kartenTexte: MutableMap<String, KartenText>,
) {
    val farben = treeColors
    val person = box.person
    // Schrift je Stufe: im Baum groesser oder kleiner gesetzt, auf dem Schirm etwa gleich
    val schriften = MaterialTheme.typography
    val nameStil = schriften.labelMedium.copy(
        fontWeight = FontWeight.SemiBold, fontSize = schriften.labelMedium.fontSize * level.textScale,
        lineHeight = if (level == DetailLevel.Full) schriften.labelSmall.lineHeight else schriften.labelMedium.fontSize * level.textScale * 1.15f,
    )
    val datenStil = if (level == DetailLevel.Full) schriften.labelSmall
        else schriften.labelSmall.copy(fontSize = schriften.labelSmall.fontSize * level.textScale, lineHeight = schriften.labelSmall.fontSize * level.textScale * 1.2f)
    val mitPortraet = level == DetailLevel.Detail || level == DetailLevel.Full
    val dichte = LocalDensity.current
    val inhalt = if (level == DetailLevel.Box || person.isPrivate) null else kartenTexte.getOrPut(person.xref + "|" + level.name) {
        val breite = with(dichte) { (if (mitPortraet) TreeLayout.BOX_W - 65f else if (level == DetailLevel.Compact) TreeLayout.BOX_W - 17f else TreeLayout.BOX_W - 13f).dp.roundToPx() }
        val hoehe = with(dichte) { (TreeLayout.BOX_H - 6f).dp.roundToPx() }
        kartenText(
            person, messer, nameStil, datenStil, breite, hoehe,
            nameZeilen = if (level == DetailLevel.Mini) 1 else 2,
            daten = if (level == DetailLevel.Mini) emptyList() else lebensdaten(person, ausfuehrlich = level == DetailLevel.Detail),
            // In der einen grossen Zeile entweder Rufname mit Familienname oder der Rufname - nicht dazwischen "J. Falkenrath"
            initialen = level != DetailLevel.Mini,
        )
    }
    // Am PC: Karte ganz in der Geschlechtsfarbe, eckiger, mit leichtem Verlauf
    val fuellung = farben.fillForSex(person.sex)
    val shape = RoundedCornerShape(if (fuellung != null) 6.dp else 8.dp)
    val base = Modifier.offset(box.x.dp, box.y.dp).size(TreeLayout.BOX_W.dp, TreeLayout.BOX_H.dp)
    val gender = farben.forSex(person.sex)
    // Im dunklen Erscheinungsbild keinen hellen Glanz auf die Karte legen
    val aufhellen = if ((farben.canvas ?: Color.White).luminance() < 0.5f) 0.15f else 1f
    val schrift = if (fuellung != null) farben.onFill else Color.Unspecified
    val schriftZweit = if (fuellung != null) farben.onFillSecond else MaterialTheme.colorScheme.onSurfaceVariant
    // Rahmen und Schrift wachsen mit der Stufe, damit sie auf dem Schirm gleich bleiben
    val borderWidth = (if (isSelected) 2.5f else 1.5f) * level.textScale
    // Am PC traegt auch die Mittelperson den Rahmen in Akzentfarbe, wie im Navigator
    val borderColor = if (isSelected || (fuellung != null && box.isFocus)) MaterialTheme.colorScheme.primary else gender

    Box(base) {
        Box(
            Modifier
                .fillMaxSize()
                // Mittelperson: hebt sich mit Schatten ab. Gewaehlte Karte (Profil-Panel): kraeftiger Rahmen.
                .then(if (box.isFocus && level != DetailLevel.Box) Modifier.shadow(10.dp, shape) else if (fuellung != null && level != DetailLevel.Box) Modifier.shadow(3.dp, shape) else Modifier)
                // Stufe Kasten: ganz in der Geschlechtsfarbe, sonst verschwindet der duenne Rahmen beim Ueberblick
                .then(
                    if (fuellung != null) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to lerp(fuellung, Color.White, 0.75f * aufhellen), 0.08f to lerp(fuellung, Color.White, 0.5f * aufhellen), 1f to fuellung), shape)
                    else Modifier.background(if (level == DetailLevel.Box) gender else MaterialTheme.colorScheme.surface, shape),
                )
                .border(borderWidth.dp, borderColor, shape)
                .clip(shape),
        ) {
            val name = inhalt?.name ?: if (level == DetailLevel.Mini) "" else stringResource(Res.string.person_private)
            when (level) {
                // Mit Portraet: Name und Lebensjahre; ganz nah auch Tag und Ort von Geburt und Tod
                DetailLevel.Detail, DetailLevel.Full -> Row(
                    Modifier.fillMaxSize().padding(start = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Avatar(person, 42.dp)
                    Column {
                        Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = nameStil, color = schrift)
                        inhalt?.daten?.forEach { Text(it, maxLines = 1, softWrap = false, style = datenStil, color = schriftZweit) }
                    }
                }
                // Ohne Portraet: Name und Lebensjahre in grosser Schrift
                DetailLevel.Compact -> Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = nameStil, color = schrift)
                    inhalt?.daten?.forEach { Text(it, maxLines = 1, softWrap = false, style = datenStil, color = schriftZweit) }
                }
                // Eine Zeile: der Name, so weit er passt - meist nur der Rufname
                DetailLevel.Mini -> Box(Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(name, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = nameStil, color = schrift)
                }
                DetailLevel.Box -> Unit
            }
        }

        // Geburtstag in den naechsten Tagen: Ballons, die an der rechten oberen Ecke der Karte haengen
        if (geburtstag && level != DetailLevel.Box) {
            Canvas(Modifier.align(Alignment.TopEnd).offset(x = BaumFeste.BALLONS_DX.dp, y = (-BaumFeste.BALLONS_H).dp).size(BaumFeste.BALLONS_B.dp, BaumFeste.BALLONS_H.dp)) { ballons() }
        }

        // Zweig-Symbol: diese Person hat Eltern, die noch nicht geladen sind - Tipp klappt den Baum nach oben auf
        val readable = level == DetailLevel.Detail || level == DetailLevel.Full || level == DetailLevel.Compact
        if (box.canExpand && readable) {
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-TreeLayout.EXPAND_OFFSET - 11f).dp)) { ExpandBadge() }
        }

        // "+"-Lasche: haengt mittig unter der Karte, wie ein Reiter - nur, solange die Karte lesbar ist (nicht bei Rufname und Kasten)
        if (showPlus && readable) {
            Box(Modifier.align(Alignment.BottomCenter).offset(y = (TreeLayout.PLUS_RADIUS + 4f).dp)) { PlusTab() }
        }

        // Kinder-Symbol: unter dieser Person gibt es weitere Nachkommen - Tipp klappt den Baum nach unten auf
        if ((box.canExpandDown || box.canCollapse) && readable) {
            Box(Modifier.align(Alignment.BottomCenter).offset(x = expandDownDx.dp, y = (TreeLayout.EXPAND_OFFSET + 5f).dp)) { ExpandDownBadge(zu = box.canCollapse) }
        }
    }
}

/** Was eine Karte in ihrer Stufe zeigt: der Name in der ausfuehrlichsten Fassung, die passt, darunter die Lebensdaten, soweit Platz bleibt. */
internal class KartenText(val name: String, val daten: List<String>)

/** Der Text, wenn er in [breite] und [zeilen] passt, ohne dass ein Wort mitten durchgerissen wird; sonst null. */
private fun passt(messer: TextMeasurer, text: String, stil: TextStyle, breite: Int, zeilen: Int): TextLayoutResult? {
    val gesetzt = messer.measure(text, stil, maxLines = zeilen, softWrap = zeilen > 1, constraints = Constraints(maxWidth = breite))
    if (gesetzt.hasVisualOverflow) return null
    for (zeile in 0 until gesetzt.lineCount - 1) {
        val ende = gesetzt.getLineEnd(zeile)
        if (ende in 1 until text.length && !text[ende - 1].isWhitespace() && text[ende - 1] != '-') return null
    }
    return gesetzt
}

/**
 * Waehlt fuer eine Karte die ausfuehrlichste Namensfassung ([Namensfassungen]), die in [breite] passt, und von den
 * Lebensdaten ([daten], ausfuehrlichster Satz zuerst) den ersten Satz, der darunter noch in [hoehe] passt. Weitere
 * Vornamen werden lieber gekuerzt, als dass die Lebensdaten entfallen; Rufname und Familienname aber bleiben
 * ausgeschrieben, auch wenn dann fuer die Lebensdaten kein Platz ist.
 */
internal fun kartenText(
    person: Person, messer: TextMeasurer, nameStil: TextStyle, datenStil: TextStyle, breite: Int, hoehe: Int,
    nameZeilen: Int, daten: List<List<String>>, initialen: Boolean = true,
): KartenText {
    fun satzFuer(rest: Int): List<String>? = daten.firstOrNull { satz ->
        satz.isNotEmpty() && satz.sumOf { zeile -> passt(messer, zeile, datenStil, breite, 1)?.size?.height ?: (rest + 1) } <= rest
    }
    val fassungen = Namensfassungen.fassungen(person, initialen)
    val passend = fassungen.mapNotNull { fassung -> passt(messer, fassung.text, nameStil, breite, nameZeilen)?.let { fassung to it.size.height } }
    val (name, nameHoehe) = (passend.firstOrNull { it.first.mitRufname && satzFuer(hoehe - it.second) != null } ?: passend.firstOrNull())
        ?.let { it.first.text to it.second }
        ?: fassungen.last().text.let { it to messer.measure(it, nameStil, maxLines = 1, softWrap = false).size.height }
    return KartenText(name, satzFuer(hoehe - nameHoehe).orEmpty())
}

/**
 * Lebensdaten einer Karte von ausfuehrlich nach knapp: Tag und Ort von Geburt und Tod je in einer Zeile, der Ort in
 * eigener Zeile darunter (jeweils erst wie ueberall angezeigt, dann nur sein erster Teil), nur der Tag, die
 * Lebensjahre, nur das Geburtsjahr.
 */
internal fun lebensdaten(person: Person, ausfuehrlich: Boolean): List<List<String>> {
    val jahre = person.lifespan.trim()
    val geboren = jahre.substringBefore('–', "").trim().takeIf { it.any(Char::isDigit) }?.let { "* $it" }
    val jahresangaben = listOfNotNull(jahre.takeIf(String::isNotEmpty)?.let(::listOf), geboren?.let(::listOf))
    if (!ausfuehrlich) return jahresangaben
    /** Ein Ereignis als Zeilen: Tag und Ort zusammen, untereinander ([umbruch]) oder ohne Ort; [knapp]: vom Ort nur der erste Teil. */
    fun zeilen(zeichen: String, ereignis: EventJson?, mitOrt: Boolean, umbruch: Boolean, knapp: Boolean): List<String> {
        val tag = ereignis?.date?.text.orEmpty().trim()
        val ort = if (mitOrt) Ortsanzeige.kurz(ereignis?.place?.name, ereignis?.place?.short).let { if (knapp) it.substringBefore(',') else it }.trim() else ""
        return when {
            tag.isEmpty() && ort.isEmpty() -> emptyList()
            tag.isEmpty() -> listOf("$zeichen $ort")
            ort.isEmpty() -> listOf("$zeichen $tag")
            umbruch -> listOf("$zeichen $tag", ort)
            else -> listOf("$zeichen $tag $ort")
        }
    }
    fun satz(mitOrt: Boolean, umbruch: Boolean = false, knapp: Boolean = false) =
        zeilen("*", person.birth, mitOrt, umbruch, knapp) + zeilen("+", person.death, mitOrt, umbruch, knapp)
    val saetze = listOf(satz(true), satz(true, knapp = true), satz(true, umbruch = true), satz(true, umbruch = true, knapp = true), satz(false))
    return (saetze.filter { it.isNotEmpty() } + jahresangaben).distinct()
}

/** Der Rufname vor dem Familiennamen - "Lorenzo" aus "Lorenzo de' Medici"; bei einem einzigen Wort das Wort selbst. */
fun givenName(name: String): String = name.trim().split(' ').firstOrNull().orEmpty()

/** Zwei kleine Kaestchen (Vater blau, Mutter rosa) - das Zeichen fuer "hier geht es weiter nach oben". */
@Composable
private fun ExpandBadge() {
    val colors = treeColors
    Row(
        Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(width = 12.dp, height = 10.dp).background(colors.male, RoundedCornerShape(2.dp)))
        Box(Modifier.size(width = 12.dp, height = 10.dp).background(colors.female, RoundedCornerShape(2.dp)))
    }
}

/**
 * Drei kleine Kaestchen unter einem Strich - das Zeichen fuer "hier geht es weiter nach unten" (Kinder). Zum Zuklappen
 * stehen statt der Kaestchen ein Pfeil nach oben.
 */
@Composable
private fun ExpandDownBadge(zu: Boolean = false) {
    val outline = MaterialTheme.colorScheme.outline
    Column(
        Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp)).border(1.dp, outline, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(width = 30.dp, height = 2.dp).background(outline))
        if (zu) {
            Text("▲", color = MaterialTheme.colorScheme.primary, fontSize = 8.sp, lineHeight = 8.sp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) { Box(Modifier.size(width = 8.dp, height = 8.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(2.dp))) }
            }
        }
    }
}

@Composable
private fun PlusTab() {
    Box(
        Modifier.size(width = 30.dp, height = 20.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 2.dp, topEnd = 2.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 2.dp, topEnd = 2.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text("+", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/**
 * Zoom und Versatz der Baumansicht, ausserhalb der Ansicht gemerkt (siehe FamilyTreeView.ansicht).
 * scale NaN heisst: noch nicht gesetzt, die Ansicht nimmt ihren Anfangswert.
 */
class BaumAnsicht {
    val scaleState = mutableFloatStateOf(Float.NaN)
    val minScaleState = mutableFloatStateOf(MIN_SCALE)
    val offsetState = mutableStateOf(Offset.Zero)
    val anchorState = mutableStateOf(Offset.Zero)
    var focusKey: String? = null
    /** Lage und Groesse der Baumflaeche auf dem Schirm beim letzten Aufbau - geht daneben das Profil auf oder zu, bleibt der Baum stehen. */
    var ursprung: Offset? = null
    var flaeche: IntSize = IntSize.Zero
}
