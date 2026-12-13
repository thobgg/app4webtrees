package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Avatar
import de.bgghome.webtrees.nativ.ui.LocalDeskTeile
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.ui.requestAddRelative
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.setTreeFullscreen
import de.bgghome.webtrees.nativ.ui.treeColors
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.bgghome.webtrees.nativ.res.*
import org.jetbrains.compose.resources.stringResource

/** Holt, was das Bild zeigt: Ahnen mit Geschwistern, alle Ehen der Eltern mit ihren Kindern, Nachkommen mit Partnern. */
internal suspend fun vbildLaden(client: WtClient, tree: String, mitte: String, wahl: VbildWahl): VbildGraph {
    val s = VbildSammler(mitte)
    val ahnen = client.pedigree(tree, mitte, wahl.ahnen + 1, siblings = wahl.geschwister && wahl.ahnen > 0)
    s.ahnen(ahnen, wahl.geschwister)
    // Der Server laesst die Familien der letzten Generation leer: eine mehr holen, damit auch die Juengsten ihre Partner zeigen
    s.nachkommen(client.descendants(tree, mitte, (wahl.nachkommen + 2).coerceAtMost(10)).tree, wahl.nachkommen)
    if (wahl.geschwister && wahl.ahnen > 0) {
        // Alle Ehen von Vater und Mutter: Geschwister und Halbgeschwister mit ihren Partnern
        ahnen.ancestors.filter { it.n == 2 || it.n == 3 }.filter { !it.person.isPrivate }.forEach { e ->
            s.nachkommen(client.descendants(tree, e.person.xref, 3).tree, 1)
        }
    }
    return s.fertig()
}

private const val VBILD_MIN = 0.08f
private const val VBILD_MAX = 2.5f

/**
 * Zoom nach Bedeutung: die Karte zeigt, was bei diesem Massstab lesbar ist. Herangezoomt kommen Taufe, Begraebnis, Beruf
 * und der volle Ortsname dazu (die Schrift wird im Bild kleiner gesetzt, am Schirm bleibt sie gleich gross);
 * herausgezoomt fallen erst die Daten, dann Portraet und Nachname weg, zuletzt bleibt ein Kasten in der Geschlechtsfarbe.
 */
internal enum class VbildStufe(val schrift: Float) { Mehr(0.68f), Voll(1f), Name(1.5f), Rufname(2.3f), Kasten(1f) }

internal fun vbildStufe(massstab: Float): VbildStufe = when {
    massstab >= 1.45f -> VbildStufe.Mehr
    massstab >= 0.75f -> VbildStufe.Voll
    massstab >= 0.45f -> VbildStufe.Name
    massstab >= 0.24f -> VbildStufe.Rufname
    else -> VbildStufe.Kasten
}

/** Aufbau „Verwandtschaftsbild“: die Verwandten der Mittelperson als Geflecht, jede Ehe mit eigenem Feld, die Zeit von links nach rechts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeskVerwandtschaftsbild(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, openSheet: ((String) -> Unit)? = null, startMassstab: Float = 1f, startWahl: VbildWahl? = null) {
    val tree = state.tree?.name
    val mitte = state.root
    var wahl by remember { mutableStateOf(startWahl ?: VbildWahl.laden()) }
    fun waehle(w: VbildWahl) { wahl = w; w.sichern() }
    // Nach dem Speichern (Verwandte hinzufuegen, Ereignis) neu laden
    var neu by remember { mutableIntStateOf(0) }
    var warBeschaeftigt by remember { mutableStateOf(false) }
    LaunchedEffect(state.busy) { if (warBeschaeftigt && !state.busy) neu++; warBeschaeftigt = state.busy }

    var plan by remember(tree) { mutableStateOf<VbildPlan?>(null) }
    var fehler by remember { mutableStateOf<String?>(null) }
    var laedt by remember { mutableStateOf(false) }
    LaunchedEffect(tree, mitte, wahl, neu) {
        if (tree == null || mitte == null) { plan = null; return@LaunchedEffect }
        laedt = true
        val ergebnis = withContext(Dispatchers.IO) {
            runCatching {
                val g = vbildLaden(viewModel.client, tree, mitte, wahl)
                VbildAnordnung.lesen(VbildGraphviz.anordnen(VbildAnordnung.dot(g, wahl.eckig)), g)
            }
        }
        laedt = false
        ergebnis.onSuccess { plan = it; fehler = null }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; fehler = it.message ?: it.toString() }
    }

    val farben = treeColors
    val dichte = LocalDensity.current.density
    var menu by remember { mutableStateOf<Pair<Person, Offset>?>(null) }

    var massstab by remember { mutableStateOf(startMassstab) }
    var versatz by remember { mutableStateOf(Offset.Zero) }
    // Groesse der Zeichenflaeche unter der Leiste
    var sicht by remember { mutableStateOf(IntSize.Zero) }
    val p = plan
    // Nur ein Stufenwechsel setzt die Karten neu zusammen, nicht jeder Zoom-Schritt
    val stufe by remember { derivedStateOf { vbildStufe(massstab) } }
    Column(Modifier.fillMaxSize().background(farben.canvas ?: MaterialTheme.colorScheme.background)) {
        val sichtB = sicht.width.toFloat()
        val sichtH = sicht.height.toFloat()

        fun zurMitte(pl: VbildPlan) {
            val k = pl.mitte
            versatz = if (k != null) Offset(sichtB / 2 - k.mitteX * dichte * massstab, sichtH / 2 - k.mitteY * dichte * massstab)
            else Offset((sichtB - pl.breite * dichte * massstab) / 2, (sichtH - pl.hoehe * dichte * massstab) / 2)
        }
        fun zoom(faktor: Float, um: Offset) {
            val neuM = (massstab * faktor).coerceIn(VBILD_MIN, VBILD_MAX)
            versatz = (versatz - um) * (neuM / massstab) + um
            massstab = neuM
        }
        fun allesZeigen(pl: VbildPlan) {
            massstab = minOf(sichtB / (pl.breite * dichte), sichtH / (pl.hoehe * dichte)).coerceIn(VBILD_MIN, 1f)
            versatz = Offset((sichtB - pl.breite * dichte * massstab) / 2, (sichtH - pl.hoehe * dichte * massstab) / 2)
        }
        // Neues Bild (andere Mittelperson, anderer Umfang): die Mittelperson in die Mitte, der Zoom bleibt
        LaunchedEffect(p, sicht == IntSize.Zero) { if (p != null && sicht != IntSize.Zero) zurMitte(p) }

        fun karteAm(ort: Offset): VbildKarte? = p?.karteBei((ort.x - versatz.x) / (massstab * dichte), (ort.y - versatz.y) / (massstab * dichte))

        // Leiste ueber dem Bild: links der Umfang, rechts die Ansicht; bei wenig Breite bricht sie um
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VbildZahl(stringResource(Res.string.vbild_ancestors, wahl.ahnen), 0..VbildWahl.MAX_AHNEN, wahl.ahnen) { waehle(wahl.copy(ahnen = it)) }
            VbildZahl(stringResource(Res.string.vbild_descendants, wahl.nachkommen), 0..VbildWahl.MAX_NACHKOMMEN, wahl.nachkommen) { waehle(wahl.copy(nachkommen = it)) }
            Box(Modifier.align(Alignment.CenterVertically)) {
                de.bgghome.webtrees.deskui.Haken(wahl.geschwister, { waehle(wahl.copy(geschwister = it)) }, stringResource(Res.string.vbild_siblings), aktiv = wahl.ahnen > 0)
            }
            de.bgghome.webtrees.deskui.Umschalter(listOf(stringResource(Res.string.vbild_lines_curved), stringResource(Res.string.vbild_lines_square)),
                if (wahl.eckig) 1 else 0, { waehle(wahl.copy(eckig = it == 1)) }, Modifier.align(Alignment.CenterVertically))
            if (laedt && p != null) CircularProgressIndicator(Modifier.size(20.dp).align(Alignment.CenterVertically), strokeWidth = 2.dp)
            Box(Modifier.weight(1f))
            val mitteOrt = Offset(sichtB / 2, sichtH / 2)
            VbildKnopf("−", stringResource(Res.string.tree_zoom_out), false) { zoom(1 / 1.4f, mitteOrt) }
            // Der Massstab in Prozent zwischen den beiden Knoepfen; ein Klick stellt 100 % her
            Text("${(massstab * 100).roundToInt()} %", Modifier.align(Alignment.CenterVertically).width(52.dp).clickable { zoom(1f / massstab, mitteOrt) },
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
            VbildKnopf("+", stringResource(Res.string.tree_zoom_in), false) { zoom(1.4f, mitteOrt) }
            VbildKnopf("", stringResource(Res.string.tree_fit), true) { p?.let(::allesZeigen) }
            VbildKnopf("", stringResource(Res.string.tree_center), true) { p?.let(::zurMitte) }
            VbildKnopf("", stringResource(Res.string.tree_fullscreen), true) { viewModel.setTreeFullscreen(!state.treeFullscreen) }
        }

        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { sicht = it }) {
        if (p != null) Box(
            Modifier.fillMaxSize()
                .pointerInput(p) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull() ?: continue
                            if (e.type == PointerEventType.Scroll) {
                                val dy = c.scrollDelta.y
                                if (dy != 0f) zoom(if (dy < 0) 1.12f else 1 / 1.12f, c.position)
                                c.consume()
                            } else if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                karteAm(c.position)?.takeIf { !it.person.isPrivate }?.let { viewModel.select(it.person.xref); menu = it.person to c.position }
                                c.consume()
                            }
                        }
                    }
                }
                .pointerInput(p) { detectTransformGestures { mittelpunkt, schub, z, _ -> zoom(z, mittelpunkt); versatz += schub } }
                .pointerInput(p) {
                    detectTapGestures(
                        onDoubleTap = { ort -> karteAm(ort)?.takeIf { !it.person.isPrivate }?.let { viewModel.setRoot(it.person.xref) } ?: zoom(1.6f, ort) },
                        onTap = { ort -> karteAm(ort)?.takeIf { !it.person.isPrivate }?.let { viewModel.select(it.person.xref) } },
                    )
                },
        ) {
            Box(
                Modifier.graphicsLayer { scaleX = massstab; scaleY = massstab; translationX = versatz.x; translationY = versatz.y; transformOrigin = TransformOrigin(0f, 0f) }
                    .wrapContentSize(align = Alignment.TopStart, unbounded = true).requiredSize(p.breite.dp, p.hoehe.dp),
            ) {
                val linie = farben.connector
                Canvas(Modifier.fillMaxSize()) {
                    // Beim Herauszoomen bleiben die Linien sichtbar
                    val strich = Stroke(width = (1.3f * density / massstab).coerceIn(1.3f * density, 6f * density), cap = StrokeCap.Round)
                    for (l in p.linien) {
                        val weg = Path()
                        weg.moveTo(l[0].x * density, l[0].y * density)
                        var i = 1
                        while (i + 2 < l.size) {
                            weg.cubicTo(l[i].x * density, l[i].y * density, l[i + 1].x * density, l[i + 1].y * density, l[i + 2].x * density, l[i + 2].y * density)
                            i += 3
                        }
                        drawPath(weg, linie, style = strich)
                    }
                }
                p.ehen.forEach { VbildEheKarte(it, stufe) }
                p.karten.forEach { VbildPersonKarte(it, stufe, istMitte = it.person.xref == mitte, gewaehlt = it.person.xref == state.selected) }
            }
        }

        if (p == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val f = fehler
            if (f != null && !laedt) Text(stringResource(Res.string.vbild_failed, f), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
            else if (tree != null && mitte != null) CircularProgressIndicator()
        }

        menu?.let { (person, ort) ->
            val wo = with(LocalDensity.current) { DpOffset(ort.x.toDp(), ort.y.toDp()) }
            Box(Modifier.offset(wo.x, wo.y)) {
                DropdownMenu(expanded = true, onDismissRequest = { menu = null }) {
                    DropdownMenuItem(text = { Text(stringResource(Res.string.action_make_root)) }, onClick = { menu = null; viewModel.setRoot(person.xref) })
                    if (state.tree?.canEdit == true) DropdownMenuItem(text = { Text(stringResource(Res.string.action_add_relative)) }, onClick = { menu = null; viewModel.requestAddRelative(person.xref) })
                    if (openSheet != null) DropdownMenuItem(text = { Text(stringResource(Res.string.desk_sheet)) }, onClick = { menu = null; openSheet(person.xref) })
                    if (person.url.isNotBlank()) DropdownMenuItem(text = { Text(stringResource(Res.string.chip_open_web)) }, onClick = { menu = null; openWeb(person.url) })
                }
            }
        }
        }
    }
}

@Composable
private fun VbildKnopf(zeichen: String, text: String, mitText: Boolean, onClick: () -> Unit) {
    val teile = LocalDeskTeile.current ?: return
    teile.KnopfInhalt(0, onClick, Modifier, true, PaddingValues(horizontal = if (mitText) 10.dp else 4.dp, vertical = 3.dp)) {
        Text(if (mitText) text else zeichen, style = if (mitText) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
    }
}

/** Auswahlfeld fuer eine Zahl von Generationen. */
@Composable
private fun VbildZahl(text: String, bereich: IntRange, wert: Int, onWahl: (Int) -> Unit) {
    val teile = LocalDeskTeile.current ?: return
    var offen by remember { mutableStateOf(false) }
    Box {
        teile.Auswahl(text, { offen = true }, Modifier.width(176.dp))
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
            bereich.forEach { n ->
                DropdownMenuItem(text = { Text(n.toString(), fontWeight = if (n == wert) FontWeight.Bold else FontWeight.Normal) }, onClick = { offen = false; onWahl(n) })
            }
        }
    }
}

/** Ort fuer die enge Karte: nur der Ort selbst, solange unter Ansicht › Ortsanzeige nichts anderes gewaehlt ist, sonst nach dieser Wahl. */
internal fun vbildOrtKurz(name: String?): String =
    if (Ortsanzeige.form.value == Ortsanzeige.Form.Voll && Ortsanzeige.heimat.value.isEmpty()) de.bgghome.webtrees.nativ.data.Ortsnamen.blatt(name.orEmpty()) else Ortsanzeige.text(name)

/** Zeichen, Datum und Ort eines Ereignisses; [voll] nimmt den Ortsnamen, wie die Ortsanzeige ihn sonst zeigt, sonst die Kurzform fuer Kaesten. */
private fun ereignisText(zeichen: String, e: EventJson?, voll: Boolean): String {
    val ort = if (voll) Ortsanzeige.text(e?.place?.name) else vbildOrtKurz(e?.place?.name)
    val teile = listOf(e?.date?.text.orEmpty(), ort).filter(String::isNotBlank)
    return if (teile.isEmpty()) "" else zeichen + " " + teile.joinToString(" ")
}

/** Karte einer Person; was sie zeigt, richtet sich nach der Zoomstufe. */
@Composable
private fun VbildPersonKarte(k: VbildKarte, stufe: VbildStufe, istMitte: Boolean, gewaehlt: Boolean) {
    val farben = treeColors
    val person = k.person
    val fuellung = farben.fillForSex(person.sex) ?: MaterialTheme.colorScheme.surface
    val form = RoundedCornerShape(6.dp)
    val hervor = istMitte || gewaehlt
    val rand = if (hervor) MaterialTheme.colorScheme.primary else farben.forSex(person.sex)
    // Rahmen wachsen beim Herauszoomen mit, damit sie am Schirm sichtbar bleiben
    val randBreite = (if (hervor) 2.5f else 1.5f) * (if (stufe == VbildStufe.Mehr) 1f else stufe.schrift)
    val name = if (person.isPrivate) stringResource(Res.string.person_private) else person.name
    val klein = MaterialTheme.typography.labelSmall
    val mittel = MaterialTheme.typography.labelMedium
    val grund = Modifier.offset(k.x.dp, k.y.dp).size(k.w.dp, k.h.dp)
        .then(if (stufe == VbildStufe.Kasten) Modifier else Modifier.shadow(if (istMitte) 10.dp else 3.dp, form))
        .then(if (stufe == VbildStufe.Kasten) Modifier.background(if (hervor) rand else farben.forSex(person.sex), form)
            else Modifier.background(Brush.verticalGradient(0f to lerp(fuellung, Color.White, 0.75f), 0.08f to lerp(fuellung, Color.White, 0.5f), 1f to fuellung), form))
        .border(randBreite.dp, rand, form).clip(form)
    when (stufe) {
        VbildStufe.Kasten -> Box(grund)
        // Nur der Rufname, gross
        VbildStufe.Rufname -> Box(grund.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text(if (person.isPrivate) "" else person.call.ifBlank { de.bgghome.webtrees.nativ.ui.tree.givenName(person.name) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontSize = mittel.fontSize * stufe.schrift, fontWeight = FontWeight.SemiBold, color = farben.onFill)
        }
        // Name in zwei Zeilen, darunter passt nichts mehr
        VbildStufe.Name -> Box(grund.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontSize = mittel.fontSize * stufe.schrift,
                lineHeight = mittel.fontSize * stufe.schrift * 1.15f, fontWeight = FontWeight.SemiBold, color = farben.onFill)
        }
        else -> Row(grund.padding(start = 8.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val mehr = stufe == VbildStufe.Mehr
            Avatar(person, 42.dp)
            Column {
                @Composable fun zeile(text: String) {
                    if (text.isNotEmpty()) Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = klein.fontSize * stufe.schrift,
                        lineHeight = klein.lineHeight * stufe.schrift, color = farben.onFillSecond)
                }
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = mittel.fontSize * stufe.schrift, lineHeight = mittel.lineHeight * stufe.schrift,
                    fontWeight = FontWeight.SemiBold, color = farben.onFill)
                if (!person.isPrivate) {
                    val geburt = ereignisText("*", person.birth, mehr)
                    val tod = ereignisText("†", person.death, mehr)
                    if (geburt.isEmpty() && tod.isEmpty() && !mehr) zeile(person.lifespan)
                    zeile(geburt)
                    if (mehr) zeile(ereignisText("~", person.chr, true))
                    zeile(tod)
                    if (mehr) { zeile(ereignisText("▭", person.buri, true)); zeile(person.occupation.orEmpty()) }
                }
            }
        }
    }
}

/** Feld einer Ehe: die Ringe, dazu Datum und Ort der Heirat, wenn bekannt und bei diesem Massstab lesbar. */
@Composable
private fun VbildEheKarte(f: VbildEheFeld, stufe: VbildStufe) {
    val farben = treeColors
    val form = RoundedCornerShape(50)
    val gross = VbildAnordnung.eheGross(f.ehe)
    val grund = Modifier.offset(f.x.dp, f.y.dp).size(f.w.dp, f.h.dp).background(MaterialTheme.colorScheme.surface, form)
        .border((if (stufe == VbildStufe.Mehr) 1f else stufe.schrift).dp, farben.connector, form)
    if (stufe == VbildStufe.Kasten) { Box(grund); return }
    val datum = f.ehe.heirat?.date?.text.orEmpty()
    val jahr = f.ehe.heirat?.date?.year?.takeIf { it != 0 }?.toString().orEmpty()
    val klein = MaterialTheme.typography.labelSmall
    Row(grund.padding(horizontal = if (gross) 8.dp else 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        // Herausgezoomt traegt das Feld nur noch das Jahr der Heirat, sonst die Ringe mit Datum und Ort
        if (gross && (stufe == VbildStufe.Name || stufe == VbildStufe.Rufname)) {
            Text(jahr.ifEmpty { "⚭" }, maxLines = 1, fontSize = klein.fontSize * stufe.schrift, fontWeight = FontWeight.SemiBold)
            return@Row
        }
        Canvas(Modifier.size(20.dp, 12.dp)) {
            val r = size.height / 2 - density
            val ring = Stroke(1.3f * density)
            drawCircle(farben.connector, r, Offset(size.width / 2 - r * 0.6f, size.height / 2), style = ring)
            drawCircle(farben.connector, r, Offset(size.width / 2 + r * 0.6f, size.height / 2), style = ring)
        }
        if (gross) Column {
            val ort = if (stufe == VbildStufe.Mehr) Ortsanzeige.text(f.ehe.heirat?.place?.name) else vbildOrtKurz(f.ehe.heirat?.place?.name)
            if (datum.isNotBlank()) Text(datum, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = klein.fontSize * stufe.schrift, lineHeight = klein.lineHeight * stufe.schrift, fontWeight = FontWeight.SemiBold)
            if (ort.isNotBlank()) Text(ort, maxLines = if (stufe == VbildStufe.Mehr) 2 else 1, overflow = TextOverflow.Ellipsis, fontSize = klein.fontSize * stufe.schrift,
                lineHeight = klein.lineHeight * stufe.schrift, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
