package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import de.bgghome.webtrees.nativ.ui.bookmarksSupported
import de.bgghome.webtrees.nativ.ui.isBookmarked
import de.bgghome.webtrees.nativ.ui.toggleBookmark
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.meldung
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Text
import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.api.hat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.Ancestor
import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.FamilyJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.halfSiblings
import de.bgghome.webtrees.nativ.data.hatPaten
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Avatar
import de.bgghome.webtrees.nativ.ui.PatenZeilen
import de.bgghome.webtrees.nativ.ui.Section
import de.bgghome.webtrees.nativ.ui.UiState
import de.bgghome.webtrees.nativ.ui.faktLabelMitArt
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.ui.requestAddRelative
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.setSection
import de.bgghome.webtrees.nativ.ui.treeColors
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.Constraints
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource as StringResourceRef
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Familienansicht in drei festen Baendern, mittig im Fenster: oben die Vorfahren beider Partner (je Seite vier Grosseltern
 * und zwei Eltern, Unbekannte als blasse Platzhalter), in der Mitte das Paar als zwei gleich grosse Karten mit dem
 * Heiratszeichen dazwischen, unten die Kinder als nummerierte Kaesten fester Breite (hoechstens vier je Reihe) mit ihren
 * Partnern und Enkeln. Die Heiraten und die Zahl der Kinder stehen im Kopfband. Hat der Proband mehrere Ehen, steht jede
 * auf einem eigenen Reiter. Ein Klick waehlt eine Person (Personentafel rechts), ein
 * Doppelklick macht sie zum Probanden - so geht man durch die Familien nach oben und unten.
 * Die Daten kommen aus der Personenabfrage des Probanden und seines Partners, den Ahnentafeln beider (Vorfahren) und
 * der Nachfahrenabfrage des Probanden (Partner und Kinder der Kinder) - nicht aus dem Baum-Export.
 */

/** Vorauswahl fuer den Dialog "Verwandte hinzufuegen", gesetzt vom leeren Feld "Vater/Mutter unbekannt". */
object Verwandtenwahl {
    var vorwahl: String? by mutableStateOf(null)
    var familie: String? by mutableStateOf(null)
    /** Geschlecht vorbelegen ("M"/"F"), von "+ Sohn" / "+ Tochter". */
    var geschlecht: String? by mutableStateOf(null)
    /** Angefragt im Personenblatt: dann erscheint der Dialog dort und nicht verdeckt im Hauptfenster. */
    var imBlatt: Boolean by mutableStateOf(false)
    fun leeren() { vorwahl = null; familie = null; geschlecht = null; imBlatt = false }
}

/** Die Familie des Probanden auf dem gewaehlten Reiter; Eltern je Partner aus dessen erster Herkunftsfamilie. */
private class PaarDaten(
    val proband: IndividualDetail, val partner: IndividualDetail?,
    /** Vorfahren je Seite (Kekule-Nummern ab 2), Schluessel = XREF der Person unten. */
    val ahnen: Map<String, List<Ancestor>>,
    /** Die Kinder mit ihren Familien (Partner, Enkel), Schluessel = XREF des Kindes. */
    val nachfahren: Map<String, DescendantNode>,
)

private fun ereignisZeile(zeichen: String, e: EventJson?): String? {
    // Im Kinderkasten genuegen die ersten beiden Teile des Ortes - der volle Name steht im Personenblatt
    val datum = e?.date?.text.orEmpty(); val ort = Ortsanzeige.text(e?.place?.name).split(",").map(String::trim).filter(String::isNotEmpty).take(2).joinToString(", ")
    return if (datum.isBlank() && ort.isBlank()) null else "$zeichen " + listOf(datum, ort).filter(String::isNotBlank).joinToString(", ")
}

@Composable
fun DeskFamilie(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, openSheet: ((String) -> Unit)? = null, onSuche: (() -> Unit)? = null) {
    val root = state.root
    val tree = state.tree?.name
    var neu by remember { mutableIntStateOf(0) }
    // Nach dem Speichern (Verwandte hinzufuegen, Ereignis) neu laden
    var warBeschaeftigt by remember { mutableStateOf(false) }
    LaunchedEffect(state.busy) { if (warBeschaeftigt && !state.busy) neu++; warBeschaeftigt = state.busy }

    val proband by produceState<Result<IndividualDetail>?>(null, root, tree, neu) {
        if (root == null || tree == null) { value = null; return@produceState }
        if (value?.getOrNull()?.person?.xref != root) value = null
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.individual(tree, root) } }
    }
    var reiter by remember(root) { mutableIntStateOf(0) }
    val p = proband?.getOrNull()
    val familien = p?.spouseFamilies.orEmpty()
    val familie = familien.getOrNull(reiter.coerceAtMost((familien.size - 1).coerceAtLeast(0)))
    val partnerXref = familie?.let { f -> listOfNotNull(f.husband, f.wife).firstOrNull { it.xref != root }?.takeIf { !it.isPrivate }?.xref }
    val partner by produceState<IndividualDetail?>(null, partnerXref, tree, neu) {
        value = if (partnerXref == null || tree == null) null
        else withContext(Dispatchers.IO) { runCatching { viewModel.client.individual(tree, partnerXref) }.getOrNull() }
    }
    // Grosseltern beider Partner (die Eltern stehen schon in der Personenabfrage)
    val ahnen by produceState<Map<String, List<Ancestor>>>(emptyMap(), root, partnerXref, tree, neu) {
        if (root == null || tree == null) { value = emptyMap(); return@produceState }
        value = withContext(Dispatchers.IO) {
            listOfNotNull(root, partnerXref).associateWith { x ->
                runCatching { viewModel.client.pedigree(tree, x, 3).ancestors.filter { it.n in 4..7 } }.getOrNull().orEmpty()
            }
        }
    }
    // Partner und Kinder der Kinder
    val nachfahren by produceState<Map<String, DescendantNode>>(emptyMap(), root, tree, neu) {
        if (root == null || tree == null) { value = emptyMap(); return@produceState }
        value = withContext(Dispatchers.IO) {
            runCatching { viewModel.client.descendants(tree, root, 3).tree.families.flatMap { it.children }.associateBy { it.person.xref } }.getOrNull().orEmpty()
        }
    }

    // Tastatur: hoch Vater (mit Umschalt Mutter), runter das erste Kind, links/rechts die Geschwister, Tab der naechste Reiter
    fun gehe(r: Richtung): Boolean { p?.let { zielPerson(it, familie, r) }?.let { viewModel.setRoot(it) }; return true }
    val tasten = Modifier.tastenBereich(root) { e ->
        if (e.type != KeyEventType.KeyDown || e.isAltPressed || e.isCtrlPressed) false else when (e.key) {
            Key.DirectionUp -> gehe(if (e.isShiftPressed) Richtung.Mutter else Richtung.Vater)
            Key.DirectionDown -> gehe(Richtung.Kind)
            Key.DirectionLeft -> gehe(Richtung.GeschwisterZurueck)
            Key.DirectionRight -> gehe(Richtung.GeschwisterVor)
            Key.Tab -> { if (familien.size > 1) reiter = (reiter + 1) % familien.size; familien.size > 1 }
            else -> false
        }
    }

    Box(Modifier.fillMaxSize().background(treeColors.canvas ?: MaterialTheme.colorScheme.background).then(tasten)) {
        val fehler = proband?.exceptionOrNull()
        when {
            root == null -> {}
            fehler != null -> Text(meldung(fehler), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error)
            p == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> Familie(state, viewModel, openWeb, openSheet, onSuche, PaarDaten(p, partner?.takeIf { it.person.xref == partnerXref }, ahnen, nachfahren),
                familien, familie, reiter, onReiter = { reiter = it })
        }
    }
}

/** Form aller Kaesten und Karten der Ansicht. */
private val KASTEN = RoundedCornerShape(6.dp)
/** Breite der drei Baender: hoechstens so breit, darunter mit dem Fenster schmaler, unter dem Mindestmass wird verkleinert. */
private val INHALT_MAX = 1180.dp
private val INHALT_MIN = 800.dp
private val RAND = 24.dp
private val AHN_ABSTAND = 8.dp
private val GROSS_HOEHE = 68.dp
private val ELTERN_HOEHE = 62.dp
private val KIND_BREITE = 276.dp
private val KIND_ABSTAND = 14.dp
private val KIND_HOEHE = 88.dp
/** Platz links neben dem Kinderblock fuer die Linie zu weiteren Reihen. */
private val STAMM_RAND = 14.dp

@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Familie(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, openSheet: ((String) -> Unit)?, onSuche: (() -> Unit)?, daten: PaarDaten,
    familien: List<FamilyJson>, familie: FamilyJson?, reiter: Int, onReiter: (Int) -> Unit,
) {
    val p = daten.proband.person
    val canEdit = state.tree?.canEdit == true
    // Mann links, Frau rechts; ohne Familie steht der Proband auf seiner Seite allein
    val mann = familie?.husband ?: p.takeIf { it.sex != "F" }
    val frau = familie?.wife ?: p.takeIf { it.sex == "F" }
    fun detailVon(x: Person?): IndividualDetail? = when (x?.xref) {
        null -> null
        p.xref -> daten.proband
        daten.partner?.person?.xref -> daten.partner
        else -> null
    }
    fun elternVon(x: Person?): FamilyJson? = detailVon(x)?.parentFamilies?.firstOrNull()
    // Geschwister einer Person des Paars, Halbgeschwister mit Kennzeichen
    fun geschwisterVon(x: Person): List<Pair<Person, Boolean>> {
        val d = detailVon(x) ?: return emptyList()
        val voll = d.parentFamilies.flatMap { it.children }.filter { it.xref != x.xref }.distinctBy { it.xref }
        val halb = d.halfSiblings().map { it.person }.filter { h -> voll.none { it.xref == h.xref } }
        return voll.map { it to false } + halb.map { it to true }
    }
    val karte = KartenAktionen(state, viewModel, openWeb, openSheet, canEdit)
    val scroll = rememberScrollState()
    val quer = rememberScrollState()
    val farben = MaterialTheme.colorScheme
    val kinder = familie?.children.orEmpty()
    // Fehlt in einer bestehenden Familie ein Elternteil, laesst er sich ueber ein Kind ergaenzen, dessen erste Herkunftsfamilie
    // diese Familie ist - so kommt er in dieselbe Familie und es entsteht keine zweite.
    val fehlend by androidx.compose.runtime.produceState<Pair<String, String>?>(null, familie?.xref, familie?.husband?.xref, familie?.wife?.xref, kinder.map { it.xref }, canEdit) {
        value = null
        val f = familie ?: return@produceState
        val baum = state.tree?.name ?: return@produceState
        if (!canEdit || (f.husband != null) == (f.wife != null)) return@produceState
        for (k in kinder.filter { !it.isPrivate }.take(3)) {
            val d = runCatching { viewModel.client.individual(baum, k.xref) }.getOrNull() ?: continue
            if (d.canEdit && d.parentFamilies.firstOrNull()?.xref == f.xref) { value = k.xref to (if (f.husband == null) "father" else "mother"); break }
        }
    }

    // Zoom: null = einpassen (Inhalt fuellt die Fensterhoehe, hoechstens 1,8-fach), sonst vom Benutzer per Strg+Mausrad
    var zoomWahl by remember { mutableStateOf<Float?>(null) }
    val zoomAkt = remember { mutableStateOf(1f) }
    val finger = LocalFinger.current
    Column(Modifier.fillMaxSize()) {
        // ── Kopfband: links das Paar mit Namen, rechts die Heiraten und die Kinderzahl ──
        val kinderZahl = familie?.children?.size ?: 0
        val titel = listOfNotNull(mann?.let { if (it.isPrivate) stringResource(Res.string.person_private) else klarName(it) }, frau?.let { if (it.isPrivate) stringResource(Res.string.person_private) else klarName(it) })
            .joinToString(" & ").ifBlank { klarName(p) }
        val hellTitel = if (de.bgghome.webtrees.deskui.Ui.aktuell.dunkel) Color.Black else Color.White
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.lerp(farben.primary, hellTitel, 0.82f), 1f to androidx.compose.ui.graphics.lerp(farben.primary, hellTitel, 0.62f)))
            .padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = farben.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Column(Modifier.weight(1.3f).padding(start = 16.dp), horizontalAlignment = Alignment.End) {
                val stil = MaterialTheme.typography.bodyMedium
                if (familie == null) Text(stringResource(Res.string.desk_family_no_partner), style = stil, color = farben.onSurface)
                else {
                    // Alle Heiraten der Familie (standesamtlich und kirchlich), nicht nur die erste; ohne MARR-Fakt die Kurzform
                    val heiraten = familie.facts.filter { it.tag == "MARR" }
                    if (heiraten.isEmpty()) {
                        val datum = familie.marriage?.date?.text.orEmpty(); val ort = Ortsanzeige.text(familie.marriage?.place?.name)
                        Text(if (datum.isBlank() && ort.isBlank()) stringResource(Res.string.desk_family_status_none)
                            else stringResource(Res.string.desk_family_status_married) + ": " + listOf(datum, ort).filter(String::isNotBlank).joinToString(", "),
                            style = stil, color = farben.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else heiraten.forEach { h ->
                        val datum = h.date?.text.orEmpty(); val ort = Ortsanzeige.text(h.place?.name)
                        Text(faktLabelMitArt(h) + ": " + listOf(datum, ort).filter(String::isNotBlank).joinToString(", ").ifBlank { "–" },
                            style = stil, color = farben.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (familie != null) {
                Text("  ·  ", style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                Text(pluralStringResource(Res.plurals.desk_family_children, kinderZahl, kinderZahl), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = farben.onSurface)
            }
        }
        // ── Zweite Leiste: Person hinzufuegen, Gehe zu, Zoom ──
        val zweiteLeiste: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            if (canEdit) {
                var offen by remember { mutableStateOf(false) }
                val eltern = daten.proband.parentFamilies.firstOrNull()
                Box {
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_add_person) + "  ▾", { offen = true }, symbol = Symbole.bild("verwandte"))
                    androidx.compose.material3.DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
                        @Composable fun eintrag(text: StringResourceRef, vorwahl: String, fam: String? = null) = de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { Text(stringResource(text)) },
                            onClick = { offen = false; Verwandtenwahl.vorwahl = vorwahl; Verwandtenwahl.familie = fam; viewModel.requestAddRelative(p.xref) })
                        if (eltern?.husband == null) eintrag(Res.string.rel_father, "father")
                        if (eltern?.wife == null) eintrag(Res.string.rel_mother, "mother")
                        eintrag(Res.string.rel_partner, "spouse")
                        eintrag(Res.string.rel_child, "child", familie?.xref)
                        HorizontalDivider()
                        de.bgghome.webtrees.nativ.ui.DropdownMenuItem(text = { Text(stringResource(Res.string.desk_link_existing)) }, onClick = { offen = false; Anfuegewahl.person = p })
                    }
                }
            }
            onSuche?.let { de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_goto) + " …", it, symbol = Symbole.bild("suchen")) }
            // Bilder und Urkunden, die an der Familie haengen (Hochzeitsfoto, Heiratsurkunde): ansehen, anhaengen, loesen
            if (familie != null) {
                var medienOffen by remember(familie.xref) { mutableStateOf(false) }
                de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_family_media) + " …", { medienOffen = true }, symbol = Symbole.bild("fotos"))
                if (medienOffen) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { medienOffen = false },
                    title = { Text(stringResource(Res.string.desk_family_media)) },
                    text = {
                        MitBetrachter(openWeb) {
                            Column(Modifier.width(560.dp)) {
                                val schreiben = canEdit && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME)
                                if (familie.media.isEmpty() && !schreiben) Text(stringResource(Res.string.media_none), style = MaterialTheme.typography.bodyMedium)
                                FamilienMedien(familie, state, viewModel, schreiben)
                            }
                        }
                    },
                    confirmButton = { DialogKnopf(onClick = { medienOffen = false }, text = stringResource(Res.string.action_close), haupt = true) },
                )
            }
            Spacer(Modifier.weight(1f))
            // Mit dem Finger fuehrt nach dem Zoomen ein Knopf zurueck zum Einpassen - die Zahl allein sieht nicht nach einem Knopf aus
            Text("${(zoomAkt.value * 100).roundToInt()} %", Modifier.clickable { zoomWahl = null }.padding(horizontal = if (finger) 6.dp else 0.dp, vertical = if (finger) 14.dp else 0.dp),
                style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
            if (finger) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_nav_fit), { zoomWahl = null })
            Spacer(Modifier.width(8.dp))
        }
        // Mit dem Finger bricht die Leiste um, wenn die Mitte schmal ist - Zoom und Einpassen fielen sonst hinten heraus
        if (finger) androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically) { zweiteLeiste() }
        else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { zweiteLeiste() }
        val zoomJetzt by androidx.compose.runtime.rememberUpdatedState(zoomAkt.value)
        Box(Modifier.fillMaxSize().beiStrgRad { rad -> zoomWahl = (zoomJetzt * 1.1f.pow(-rad)).coerceIn(ZOOM_MIN, ZOOM_MAX) }) {
          androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
          val fensterHoehe = maxHeight
          val fensterBreite = maxWidth
          Box(Modifier.fillMaxSize().freiVerschieben(quer, scroll).verticalScroll(scroll, enabled = !finger).horizontalScroll(quer, enabled = !finger)) {
          Eingepasst(zoomWahl, fensterHoehe, fensterBreite, INHALT_MIN + RAND * 2, INHALT_MAX + RAND * 2, onZoom = { zoomAkt.value = it }) { gesamtBreite ->
          // Die drei Baender stehen mittig; jede Seite des Paars ist gleich breit, dazwischen der Platz fuer das Heiratszeichen
          val b = (gesamtBreite - RAND * 2).coerceIn(INHALT_MIN, INHALT_MAX)
          val mitte = (b * 0.08f).coerceIn(56.dp, 96.dp)
          val seite = (b - mitte) / 2
          val linie = treeColors.connector
          val hatKinder = familie != null && kinder.isNotEmpty()
          // Die Linie vom Heiratszeichen zu den Kindern laeuft durch alles, was zwischen Paar und Kinderreihe steht
          fun Modifier.mittelLinie(): Modifier = if (!hatKinder) this else drawBehind {
              drawLine(linie, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.5.dp.toPx())
          }
          Box(Modifier.width(gesamtBreite).padding(vertical = 10.dp), contentAlignment = Alignment.TopCenter) {
          Column(Modifier.width(b)) {

            // ── Reiter: eine Ehe je Reiter ──
            if (familien.size > 1) {
                PrimaryScrollableTabRow(selectedTabIndex = reiter.coerceAtMost(familien.lastIndex), edgePadding = 0.dp, containerColor = farben.background) {
                    familien.forEachIndexed { i, f ->
                        val ander = f.spouse ?: listOfNotNull(f.husband, f.wife).firstOrNull { it.xref != p.xref }
                        val jahr = f.marriage?.date?.year?.takeIf { it > 0 }?.let { " oo $it" }.orEmpty()
                        Tab(selected = i == reiter, onClick = { onReiter(i) }, text = {
                            Text((ander?.let { if (it.isPrivate) stringResource(Res.string.person_private) else klarName(it) } ?: unbekannterPartner(p.sex)) + jahr, maxLines = 1)
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // ── Band 1, Vorfahren: je Seite oben die vier Grosseltern, darunter die Eltern, Linien bis zur Person ──
            Row(Modifier.fillMaxWidth()) {
                listOf(mann, frau).forEachIndexed { i, kind ->
                    if (i == 1) Spacer(Modifier.width(mitte))
                    Column(Modifier.width(seite)) {
                        if (kind != null && !kind.isPrivate) {
                            val eltern = elternVon(kind)
                            val gross = daten.ahnen[kind.xref].orEmpty()
                            val grossBreite = (seite - AHN_ABSTAND * 3) / 4
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AHN_ABSTAND)) {
                                for (n in 4..7) Box(Modifier.weight(1f)) {
                                    val a = gross.firstOrNull { it.n == n }
                                    if (a != null) Kasten(a.person, karte, GROSS_HOEHE, bild = if (grossBreite >= 112.dp) 24.dp else null, klein = true, dick = false)
                                    else LeereKarte(GROSS_HOEHE, stringResource(Res.string.unknown_person), karte, null, null, klein = true)
                                }
                            }
                            Verbindungen(4, AHN_ABSTAND)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AHN_ABSTAND)) {
                                val elternBreite = (seite - AHN_ABSTAND) / 2
                                Box(Modifier.weight(1f)) { PersonKarte(eltern?.husband, stringResource(Res.string.desk_unknown_father), karte, kind.xref, "father", elternBreite) }
                                Box(Modifier.weight(1f)) { PersonKarte(eltern?.wife, stringResource(Res.string.desk_unknown_mother), karte, kind.xref, "mother", elternBreite) }
                            }
                            Verbindungen(2, AHN_ABSTAND, hoehe = 22.dp)
                        }
                    }
                }
            }

            // ── Band 2, das Paar: zwei gleich grosse Karten, dazwischen das Heiratszeichen ──
            PaarReihe(seite, mitte, mann, frau, unbekannterPartner("F"), unbekannterPartner("M"), karte, if (familie == null) p.xref else null, ::geschwisterVon, fehlend) {
                if (familie != null) {
                    val rund = farben.primary; val flaeche = farben.surface
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val strich = 1.5.dp.toPx(); val r = 15.dp.toPx(); val m = Offset(size.width / 2, size.height / 2)
                        drawLine(linie, Offset(0f, m.y), Offset(size.width, m.y), strich)
                        if (hatKinder) drawLine(linie, m, Offset(m.x, size.height), strich)
                        drawCircle(flaeche, r, m)
                        drawCircle(rund, r, m, style = androidx.compose.ui.graphics.drawscope.Stroke(strich))
                    }
                    Text("⚭", Modifier.align(Alignment.Center), style = MaterialTheme.typography.titleMedium, color = farben.primary)
                }
            }

            // ── Die Heiraten unter dem Heiratszeichen: Art, Datum und Ort, darunter ihre Trauzeugen (verlinkte anklickbar) ──
            val heiraten = familie?.facts?.filter { it.tag == "MARR" }.orEmpty()
            val kurz = if (heiraten.isEmpty()) listOf(familie?.marriage?.date?.text.orEmpty(), Ortsanzeige.text(familie?.marriage?.place?.name)).filter(String::isNotBlank).joinToString(", ") else ""
            if (heiraten.isNotEmpty() || kurz.isNotBlank()) Box(Modifier.fillMaxWidth().mittelLinie(), contentAlignment = Alignment.TopCenter) {
                val grund = treeColors.canvas ?: MaterialTheme.colorScheme.background
                Column(Modifier.padding(top = 4.dp).widthIn(max = seite).background(grund).padding(horizontal = 10.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val stil = MaterialTheme.typography.bodySmall
                    if (heiraten.isEmpty()) Text(stringResource(Res.string.desk_family_status_married) + ": " + kurz, style = stil, color = farben.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    heiraten.forEach { h ->
                        Text(faktLabelMitArt(h) + ": " + listOf(h.date?.text.orEmpty(), Ortsanzeige.text(h.place?.name)).filter(String::isNotBlank).joinToString(", ").ifBlank { "–" },
                            style = stil, color = farben.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (h.hatPaten) PatenZeilen(h, onPerson = viewModel::select)
                    }
                }
            }

            // ── Band 3, Kinder: links die Zahl, rechts Kind hinzufuegen, darunter die Kaesten in Reihen zu hoechstens vier ──
            Row(Modifier.fillMaxWidth().mittelLinie().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pluralStringResource(Res.plurals.desk_family_children, kinder.size, kinder.size), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (canEdit) {
                    // + Sohn / + Tochter: Kind dieser Partnerschaft mit vorbelegtem Geschlecht
                    de.bgghome.webtrees.deskui.Knopf("+ " + stringResource(Res.string.rel_son), { Verwandtenwahl.vorwahl = "child"; Verwandtenwahl.familie = familie?.xref; Verwandtenwahl.geschlecht = "M"; viewModel.requestAddRelative(p.xref) })
                    de.bgghome.webtrees.deskui.Knopf("+ " + stringResource(Res.string.rel_daughter), { Verwandtenwahl.vorwahl = "child"; Verwandtenwahl.familie = familie?.xref; Verwandtenwahl.geschlecht = "F"; viewModel.requestAddRelative(p.xref) })
                }
            }
            if (kinder.isEmpty()) {
                Text(stringResource(Res.string.desk_family_no_children), style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                val jeReihe = ((b - STAMM_RAND * 2 + KIND_ABSTAND) / (KIND_BREITE + KIND_ABSTAND)).toInt().coerceIn(1, 4)
                val reihen = kinder.chunked(jeReihe)
                // Eine einzige Reihe steht mittig unter dem Paar, mehrere Reihen beginnen buendig am selben linken Rand
                val inErster = reihen.first().size
                val links = (b - KIND_BREITE * inErster - KIND_ABSTAND * (inErster - 1)) / 2
                val stamm = links - STAMM_RAND + 4.dp
                reihen.forEachIndexed { r, reihe ->
                    val weiter = r < reihen.lastIndex
                    Column(Modifier.fillMaxWidth().drawBehind {
                        // Linie am linken Rand hinunter zur naechsten Reihe
                        if (weiter) drawLine(linie, Offset(stamm.toPx(), 10.dp.toPx()), Offset(stamm.toPx(), size.height), 1.5.dp.toPx())
                    }) {
                        KinderLinien(reihe.size, links, erste = r == 0, stamm = stamm.takeIf { weiter || r > 0 })
                        Row(Modifier.padding(start = links), horizontalArrangement = Arrangement.spacedBy(KIND_ABSTAND), verticalAlignment = Alignment.Top) {
                            reihe.forEachIndexed { i, k -> KindFamilie(k, r * jeReihe + i + 1, daten.nachfahren[k.xref], karte, KIND_BREITE) }
                        }
                        if (weiter) Spacer(Modifier.height(8.dp))
                    }
                }
            }
          }
          }
          }
          }
          SenkrechteLeiste(scroll)
          }
        }
    }
}

private const val ZOOM_MIN = 0.6f
private const val ZOOM_MAX = 1.8f

/**
 * Misst den Inhalt in voller Breite und skaliert ihn, bis er die Fensterhoehe fuellt (hoechstens [ZOOM_MAX]), oder auf den
 * vom Benutzer gewaehlten Faktor. Der Inhalt bekommt die durch den Faktor geteilte Breite, damit er skaliert wieder die
 * ganze Breite einnimmt; Rollen passt sich der skalierten Hoehe an. Vergroessert wird beim Einpassen nur so weit, dass
 * dem Inhalt die Breite [voll] bleibt (sonst wuerden die Kaesten schmaler). Ist das Fenster schmaler als [mindest], wird beim
 * Einpassen verkleinert (bis [ZOOM_MIN]); reicht auch das nicht oder hat der Benutzer vergroessert, rollt der Inhalt waagrecht.
 */
@Composable
private fun Eingepasst(zoomWahl: Float?, fenster: Dp, fensterBreite: Dp, mindest: Dp, voll: Dp, onZoom: (Float) -> Unit, inhalt: @Composable (breite: Dp) -> Unit) {
    androidx.compose.ui.layout.SubcomposeLayout { _ ->
        val fensterHoehe = fenster.roundToPx().takeIf { it > 0 }
        val breite = fensterBreite.roundToPx()
        val minPx = mindest.roundToPx()
        // Erst messen, wie hoch der Inhalt ohne Zoom ist
        val messBreite = maxOf(breite, minPx)
        val mess = subcompose("mess") { inhalt(messBreite.toDp()) }.first().measure(Constraints.fixedWidth(messBreite))
        val auto = if (breite < minPx) (breite.toFloat() / minPx).coerceIn(ZOOM_MIN, 1f)
            else if (fensterHoehe == null || mess.height == 0) 1f
            else (fensterHoehe.toFloat() / mess.height).coerceIn(1f, (breite.toFloat() / voll.roundToPx()).coerceIn(1f, ZOOM_MAX))
        var zoom = zoomWahl ?: auto
        val innen = maxOf((breite / zoom).roundToInt(), minPx)
        var p = if (innen == messBreite) mess else subcompose("inhalt") { inhalt(innen.toDp()) }.first().measure(Constraints.fixedWidth(innen))
        // Bricht der vergroesserte Inhalt anders um und passt deshalb nicht mehr in die Hoehe, wird einmal nachgeregelt
        if (zoomWahl == null && zoom > 1f && fensterHoehe != null && p.height * zoom > fensterHoehe + 1) {
            zoom = fensterHoehe.toFloat() / p.height
            if (zoom <= 1.02f) { zoom = 1f; p = mess }
            else p = subcompose("inhalt2") { inhalt((breite / zoom).roundToInt().toDp()) }.first().measure(Constraints.fixedWidth((breite / zoom).roundToInt()))
        }
        onZoom(zoom)
        val skaliert = (p.width * zoom).roundToInt()
        layout(if (skaliert - breite <= 2) breite else skaliert, (p.height * zoom).roundToInt()) {
            p.placeWithLayer(0, 0) { scaleX = zoom; scaleY = zoom; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
        }
    }
}

/**
 * Verbindungslinien unter einer Ahnenreihe mit [n] gleich breiten Plaetzen im Abstand [abstand]: Platz 2k und 2k+1 sind ein
 * Elternpaar und laufen zur Mitte zusammen, von dort geht es zum Kind in der Reihe darunter (dessen Platz liegt genau
 * unter der Mitte, wenn die Reihe darunter denselben Abstand hat).
 */
@Composable
private fun Verbindungen(n: Int, abstand: Dp, hoehe: Dp = 18.dp) {
    val farbe = treeColors.connector
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(hoehe)) {
        val h = size.height; val strich = 1.5.dp.toPx(); val g = abstand.toPx()
        val w = (size.width - g * (n - 1)) / n
        fun x(i: Int) = i * (w + g) + w / 2
        for (k in 0 until n / 2) {
            val xa = x(2 * k); val xb = x(2 * k + 1); val xm = (xa + xb) / 2
            drawLine(farbe, Offset(xa, 0f), Offset(xa, h / 2), strich)
            drawLine(farbe, Offset(xb, 0f), Offset(xb, h / 2), strich)
            drawLine(farbe, Offset(xa, h / 2), Offset(xb, h / 2), strich)
            drawLine(farbe, Offset(xm, h / 2), Offset(xm, h), strich)
        }
    }
}

/**
 * Linien ueber einer Kinderreihe mit [n] Kaesten ab dem linken Rand [links]: in der ersten Reihe kommt die Linie aus der
 * Mitte (vom Paar), in weiteren Reihen vom [stamm] am linken Rand; je Kind ein Abzweig nach unten.
 */
@Composable
private fun KinderLinien(n: Int, links: Dp, erste: Boolean, stamm: Dp?) {
    val farbe = treeColors.connector
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val h = size.height; val strich = 1.5.dp.toPx()
        val xs = (0 until n).map { i -> (links + (KIND_BREITE + KIND_ABSTAND) * i + KIND_BREITE / 2).toPx() }
        val xm = size.width / 2
        val xt = stamm?.toPx()
        if (erste) drawLine(farbe, Offset(xm, 0f), Offset(xm, h / 2), strich)
        else if (xt != null) drawLine(farbe, Offset(xt, 0f), Offset(xt, h / 2), strich)
        val von = listOfNotNull(xs.first(), xm.takeIf { erste }, xt).min()
        val bis = listOfNotNull(xs.last(), xm.takeIf { erste }).max()
        drawLine(farbe, Offset(von, h / 2), Offset(bis, h / 2), strich)
        xs.forEach { x -> drawLine(farbe, Offset(x, h / 2), Offset(x, h), strich) }
    }
}

/** Was eine Karte beim Klicken, Doppelklicken und im Kontextmenue tut. */
private class KartenAktionen(val state: UiState, val viewModel: AppViewModel, val openWeb: (String) -> Unit, val openSheet: ((String) -> Unit)?, val canEdit: Boolean)

@Composable
private fun Linie() {
    Box(Modifier.padding(top = 4.dp, bottom = 4.dp).width(2.dp).height(12.dp).background(treeColors.connector))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Anklickbar(person: Person, a: KartenAktionen, inhalt: @Composable (Modifier) -> Unit) {
    Kontextmenue(items = {
        personenMenue(a.viewModel, person.xref, person.name, person, person.isPrivate, oeffnen = a.openSheet, verwandteHinzufuegen = true)
    }) {
        // Mit dem Finger kein Doppeltipp (er hielte jeden Tipp auf): zum Probanden macht das Menue nach langem Druecken
        inhalt(Modifier.fokusRahmen().combinedClickable(onDoubleClick = if (LocalFinger.current) null else ({ a.viewModel.setRoot(person.xref) })) { a.viewModel.select(person.xref) })
    }
}

/** Rahmen einer Personenkarte: Geschlechtsfarbe, Proband dicker, gewaehlte Person in der Hauptfarbe. */
@Composable
private fun Modifier.kartenRahmen(person: Person, a: KartenAktionen, shape: androidx.compose.ui.graphics.Shape, dick: Boolean = true): Modifier {
    // Flaeche in heller Geschlechtsfarbe mit Verlauf und Schatten, wie die Kaesten im Navigator
    return shadow(3.dp, shape).background(geschlechtsVerlauf(person.sex, 0.78f, 0.35f), shape).kartenRand(person, a, shape, dick)
}

/** Nur die Randlinie einer Karte: gewaehlt 3 dp in der Hauptfarbe, der Proband 2 dp, sonst 1 dp in der Geschlechtsfarbe. */
@Composable
private fun Modifier.kartenRand(person: Person, a: KartenAktionen, shape: androidx.compose.ui.graphics.Shape, dick: Boolean = true): Modifier {
    val proband = person.xref == a.state.root
    val gewaehlt = person.xref == a.state.selected
    return border(if (gewaehlt) 3.dp else if (proband && dick) 2.dp else 1.dp, if (gewaehlt) MaterialTheme.colorScheme.primary else treeColors.forSex(person.sex), shape)
}

/** Verlauf von oben nach unten in der Geschlechtsfarbe, um [oben] bzw. [unten] aufgehellt (im dunklen Schema kaum). */
@Composable
private fun geschlechtsVerlauf(sex: String, oben: Float, unten: Float): androidx.compose.ui.graphics.Brush {
    val ui = de.bgghome.webtrees.deskui.Ui.aktuell
    val fuellung = treeColors.fillForSex(sex) ?: MaterialTheme.colorScheme.surface
    val hell = if (ui.dunkel) Color.Black else Color.White
    return androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.lerp(fuellung, hell, if (ui.dunkel) 0.15f else oben), 1f to androidx.compose.ui.graphics.lerp(fuellung, hell, if (ui.dunkel) 0f else unten))
}

/**
 * Ein Kasten wie im Navigator: rundes Portraet ([bild] = Durchmesser, null = ohne), Name halbfett, Lebensjahre darunter.
 * [klein] (Grosseltern, Enkel) setzt kleinere Schrift und erlaubt den Namen in bis zu drei Zeilen.
 */
@Composable
private fun Kasten(person: Person, a: KartenAktionen, hoehe: Dp, bild: Dp?, klein: Boolean, dick: Boolean = true, zeilen: Int = if (klein) 3 else 1) {
    Anklickbar(person, a) { klick ->
        Row(Modifier.fillMaxWidth().height(hoehe).kartenRahmen(person, a, KASTEN, dick).then(klick).padding(horizontal = if (klein) 5.dp else 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (bild != null) { Avatar(person, bild); Spacer(Modifier.width(if (klein) 5.dp else 10.dp)) }
            Column(Modifier.weight(1f)) {
                if (!person.isPrivate && !klein && zeilen == 1) de.bgghome.webtrees.nativ.ui.NameZeile(person, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                else if (!person.isPrivate && de.bgghome.webtrees.nativ.data.Namensfassungen.teile(person) != null) de.bgghome.webtrees.nativ.ui.NameBlock(person, zeilen,
                    style = if (klein) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                else Text(if (person.isPrivate) stringResource(Res.string.person_private) else if (klein) klarName(person) else person.name,
                    style = if (klein) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = zeilen, overflow = TextOverflow.Ellipsis)
                if (!person.isPrivate && jahre(person).isNotEmpty()) Text(jahre(person), style = if (klein) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/**
 * Ein Elternteil als Kasten. Fehlt er, steht dort [leer] ("Vater unbekannt") als blasser Platzhalter derselben Groesse -
 * mit Bearbeitungsrecht und [ergaenzenFuer] samt Knopf, der Verwandte hinzufuegen oeffnet.
 */
@Composable
private fun PersonKarte(person: Person?, leer: String, a: KartenAktionen, ergaenzenFuer: String?, beziehung: String?, breite: Dp) {
    if (person == null) LeereKarte(ELTERN_HOEHE, leer, a, ergaenzenFuer, beziehung)
    else Kasten(person, a, ELTERN_HOEHE, bild = if (breite >= 190.dp) 40.dp else 32.dp, klein = false, zeilen = 2)
}

/** Blasser Platzhalter fuer eine unbekannte Person; ohne [hoehe] fuellt er den Platz, den er bekommt. */
@Composable
private fun LeereKarte(hoehe: Dp?, leer: String, a: KartenAktionen, ergaenzenFuer: String?, beziehung: String?, klein: Boolean = false, knopfText: String? = null) {
    val farben = MaterialTheme.colorScheme
    val knopf: (@Composable () -> Unit)? = if (a.canEdit && ergaenzenFuer != null) ({
        de.bgghome.webtrees.deskui.Knopf(knopfText ?: stringResource(Res.string.desk_family_add), { Verwandtenwahl.vorwahl = beziehung; a.viewModel.requestAddRelative(ergaenzenFuer) }, symbol = Symbole.bild("verwandte"))
    }) else null
    Box((if (hoehe != null) Modifier.fillMaxWidth().height(hoehe) else Modifier.fillMaxSize()).background(farben.surface.copy(alpha = 0.55f), KASTEN).border(1.dp, farben.outline.copy(alpha = 0.45f), KASTEN)
        .padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(leer, style = if (klein) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant.copy(alpha = if (klein) 0.75f else 1f),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            knopf?.invoke()
        }
    }
}

/**
 * Das Paar: zwei gleich breite und gleich hohe Karten mit dem Platz [mitte] dazwischen ([zeichen], das Heiratszeichen).
 * Jede Karte liegt in Schichten uebereinander - Grund (Flaeche, Schatten, Klick und Kontextmenue der Person), Inhalt,
 * Knoepfe am unteren Rand, Randlinie -, damit die anklickbaren Geschwister nicht im Kontextmenue der Person stecken und
 * beide Karten die Hoehe der hoeheren bekommen.
 */
@Composable
private fun PaarReihe(seite: Dp, mitte: Dp, links: Person?, rechts: Person?, leerLinks: String, leerRechts: String, a: KartenAktionen, ergaenzenFuer: String?,
    geschwister: (Person) -> List<Pair<Person, Boolean>>, fehlend: Pair<String, String>?, zeichen: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val teile = listOf(links to leerLinks, rechts to leerRechts).flatMap { (person, leer) ->
        listOf<@Composable () -> Unit>(
            { Box(propagateMinConstraints = true) {
                // Ohne Partnerschaft: ein kleiner Platzhalter oben statt einer leeren Karte in voller Groesse
                if (person == null && ergaenzenFuer != null) Box(contentAlignment = Alignment.TopStart) {
                    LeereKarte(96.dp, stringResource(Res.string.desk_partner_none), a, ergaenzenFuer, "spouse", knopfText = stringResource(Res.string.desk_partner_add))
                } else if (person == null) LeereKarte(null, leer, a, fehlend?.first, fehlend?.second) else PaarGrund(person, a)
            } },
            { Box(propagateMinConstraints = true) { if (person != null) PaarInhalt(person, a, if (person.isPrivate) emptyList() else geschwister(person)) } },
            { Box(propagateMinConstraints = true) { if (person != null && !person.isPrivate) PaarKnoepfe(person, a) } },
            { Box(propagateMinConstraints = true) { if (person != null) Box(Modifier.fillMaxSize().kartenRand(person, a, KASTEN)) } },
        )
    } + listOf<@Composable () -> Unit>({ Box(Modifier.fillMaxSize()) { zeichen() } })
    androidx.compose.ui.layout.Layout(contents = teile) { m, _ ->
        val s = seite.roundToPx(); val mi = mitte.roundToPx()
        val breit = Constraints(minWidth = s, maxWidth = s)
        val inhalt = listOf(m[1][0], m[5][0]).map { it.measure(breit) }
        val knoepfe = listOf(m[2][0], m[6][0]).map { it.measure(breit) }
        val h = maxOf(inhalt[0].height + knoepfe[0].height, inhalt[1].height + knoepfe[1].height, 150.dp.roundToPx())
        val fest = Constraints.fixed(s, h)
        val grund = listOf(m[0][0], m[4][0]).map { it.measure(fest) }
        val rand = listOf(m[3][0], m[7][0]).map { it.measure(fest) }
        val z = m[8][0].measure(Constraints.fixed(mi, h))
        layout(2 * s + mi, h) {
            for (i in 0..1) {
                val x = i * (s + mi)
                grund[i].place(x, 0); inhalt[i].place(x, 0); knoepfe[i].place(x, h - knoepfe[i].height); rand[i].place(x, 0)
            }
            z.place(s, 0)
        }
    }
}

/** Unterste Schicht einer Paar-Karte: weisse Flaeche mit Schatten; nimmt Klick, Doppelklick und Kontextmenue der Person. */
@Composable
private fun PaarGrund(person: Person, a: KartenAktionen) {
    Anklickbar(person, a) { klick -> Box(Modifier.fillMaxSize().shadow(3.dp, KASTEN).background(MaterialTheme.colorScheme.surface, KASTEN).then(klick)) }
}

/**
 * Inhalt einer Paar-Karte: Kopfband in der Geschlechtsfarbe mit dem Namen, darunter links das Portraet und rechts die
 * gestreifte Tabelle Geboren / Gestorben / Beruf / Geschwister.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PaarInhalt(person: Person, a: KartenAktionen, geschwister: List<Pair<Person, Boolean>>) {
    val farben = MaterialTheme.colorScheme
    val proband = person.xref == a.state.root
    val finger = LocalFinger.current
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(geschlechtsVerlauf(person.sex, 0.6f, 0.1f)).padding(horizontal = 14.dp, vertical = 7.dp)) {
            Text(if (person.isPrivate) stringResource(Res.string.person_private) else person.name, style = MaterialTheme.typography.titleMedium,
                fontWeight = if (proband) FontWeight.Bold else FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = treeColors.onFill.takeIf { it != Color.Unspecified } ?: farben.onSurface)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(treeColors.forSex(person.sex).copy(alpha = 0.55f)))
        if (person.isPrivate) return@Column
        fun text(e: EventJson?): String? = listOf(e?.date?.text.orEmpty(), Ortsanzeige.text(e?.place?.name)).filter(String::isNotBlank).joinToString(", ").ifBlank { null }
        val zeilen = listOfNotNull(
            text(person.birth ?: person.chr)?.let { stringResource(Res.string.desk_family_born) to it },
            text(person.death ?: person.buri)?.let { stringResource(Res.string.desk_family_died) to it },
            person.occupation?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.desk_list_fact_occupation) to it },
        )
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.Top) {
            Avatar(person, 72.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                zeilen.forEachIndexed { i, (wort, wert) ->
                    TabellenZeile(i, wort) { Text(wert, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
                if (geschwister.isNotEmpty()) TabellenZeile(zeilen.size, stringResource(Res.string.desk_siblings)) {
                    // Mit dem Finger liegen die Marken weiter auseinander (und sind hoeher, siehe GeschwisterChip)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(if (finger) 8.dp else 5.dp), verticalArrangement = Arrangement.spacedBy(if (finger) 8.dp else 3.dp)) {
                        geschwister.forEach { (g, halb) -> GeschwisterChip(g, halb, a) }
                    }
                }
            }
        }
    }
}

/** Eine Zeile der kleinen Tabelle: Wort links, Wert rechts, jede zweite Zeile getoent. */
@Composable
private fun TabellenZeile(nr: Int, wort: String, wert: @Composable () -> Unit) {
    val farben = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(if (nr % 2 == 0) farben.surfaceVariant.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(2.dp)).padding(horizontal = 6.dp, vertical = 3.dp)) {
        Text(wort, Modifier.width(82.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f)) { wert() }
    }
}

/** Die Knoepfe unten in einer Paar-Karte: Personenblatt, Fotos, Verwandte hinzufuegen. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PaarKnoepfe(person: Person, a: KartenAktionen) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            a.openSheet?.let { s -> de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_sheet), { s(person.xref) }, symbol = Symbole.bild("blatt")) }
            de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.nav_photos), { a.viewModel.select(person.xref); a.viewModel.setSection(Section.Photos) }, symbol = Symbole.bild("fotos"))
            if (a.canEdit) de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.action_add_relative), { a.viewModel.requestAddRelative(person.xref) }, symbol = Symbole.bild("verwandte"))
        }
    }
}

/** Ein Geschwister als kleiner anklickbarer Name mit Jahren, Halbgeschwister mit ½. */
@Composable
private fun GeschwisterChip(g: Person, halb: Boolean, a: KartenAktionen) {
    val text = (if (g.isPrivate) stringResource(Res.string.person_private) else klarName(g)) + (if (halb) " ½" else "") + jahre(g).let { if (it.isNotEmpty()) "  $it" else "" }
    // Mit dem Finger hoeher: die Marken liegen dicht beieinander und schrumpfen mit der Ansicht
    val hoch = if (LocalFinger.current) 8.dp else 1.dp
    if (g.isPrivate) {
        Text(text, Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small).padding(horizontal = 6.dp, vertical = hoch),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Anklickbar(g, a) { klick ->
        Text(text, Modifier.background(androidx.compose.ui.graphics.lerp(treeColors.fillForSex(g.sex) ?: MaterialTheme.colorScheme.surface, if (de.bgghome.webtrees.deskui.Ui.aktuell.dunkel) Color.Black else Color.White, if (de.bgghome.webtrees.deskui.Ui.aktuell.dunkel) 0f else 0.5f), MaterialTheme.shapes.small)
            .border(1.dp, if (g.xref == a.state.selected) MaterialTheme.colorScheme.primary else treeColors.forSex(g.sex).copy(alpha = 0.6f), MaterialTheme.shapes.small)
            .then(klick).padding(horizontal = 6.dp, vertical = hoch), style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Ein Kind mit seiner Familie in fester Breite: oben der nummerierte Kasten des Kindes, darunter sein Partner (⚭ mit Jahr
 * dazwischen), weitere Partner als Zeilen und die Enkel als kleine Kaesten. Ohne Nachfahrendaten nur die Ehen aus der
 * Personenabfrage. Doppelklick auf das Kind fuehrt in seine Familie.
 */
@Composable
private fun KindFamilie(k: Person, nummer: Int, node: DescendantNode?, a: KartenAktionen, breite: Dp) {
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    val familien = node?.families.orEmpty()
    val erste = familien.firstOrNull()
    Column(Modifier.width(breite), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KindKarte(k, a, nummer)
        if (erste != null) {
            val jahr = erste.marriage?.date?.year?.takeIf { it > 0 }?.toString().orEmpty()
            Text("⚭ $jahr".trim(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant, textAlign = TextAlign.Center)
            val sp = erste.spouse
            if (sp != null && !sp.isPrivate) KindKarte(sp, a, null)
            else Box(Modifier.fillMaxWidth().height(KIND_HOEHE).background(farben.surface.copy(alpha = 0.55f), KASTEN).border(1.dp, farben.outline.copy(alpha = 0.45f), KASTEN), contentAlignment = Alignment.Center) {
                Text(if (sp?.isPrivate == true) stringResource(Res.string.person_private) else unbekannterPartner(k.sex), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
            }
        } else if (k.marriages.isNotEmpty()) {
            // Nachfahrendaten fehlen (noch): die Ehen als Text
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                k.marriages.forEach { m -> Text("⚭ " + m.spouse.ifBlank { "?" } + (m.date?.year?.takeIf { it > 0 }?.let { " ($it)" }.orEmpty()),
                    style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        // Weitere Partner als Zeilen
        familien.drop(1).forEach { f ->
            val sp = f.spouse
            val jahr = f.marriage?.date?.year?.takeIf { it > 0 }?.let { " ($it)" }.orEmpty()
            if (sp != null && !sp.isPrivate) Anklickbar(sp, a) { klick ->
                // Mit dem Finger in Fingerhoehe, der Text mittig darin
                Text("⚭ " + klarName(sp) + jahr, Modifier.zielHoehe().then(klick).padding(horizontal = 4.dp, vertical = 2.dp).let { if (finger) it.wrapContentHeight() else it },
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Text("⚭ " + (if (sp?.isPrivate == true) stringResource(Res.string.person_private) else "?") + jahr, style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
        }
        // Enkel: kleine Kaesten in zwei Spalten unter dem Paar
        val enkel = familien.flatMap { it.children }.map { it.person }.distinctBy { it.xref }
        if (enkel.isNotEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) { Linie() }
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 2) {
                enkel.forEach { e -> Box(Modifier.width((breite - 6.dp) / 2)) { Kasten(e, a, GROSS_HOEHE, bild = 24.dp, klein = true, dick = false) } }
            }
        }
    }
}

/** Ein Kind (mit [nummer] in der Reihenfolge der Familie) oder sein Partner als Kasten fester Hoehe: Bild, Name, Geburt und Tod. */
@Composable
private fun KindKarte(k: Person, a: KartenAktionen, nummer: Int?) {
    Anklickbar(k, a) { klick ->
        Column(Modifier.fillMaxWidth().height(KIND_HOEHE).kartenRahmen(k, a, KASTEN, dick = false).then(klick).padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(k, 36.dp)
                Spacer(Modifier.width(8.dp))
                if (nummer != null) Text("$nummer", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = treeColors.forSex(k.sex))
                if (k.isPrivate) Text(stringResource(Res.string.person_private), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                else de.bgghome.webtrees.nativ.ui.NameZeile(k, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (!k.isPrivate) {
                Spacer(Modifier.height(3.dp))
                val geburt = ereignisZeile("*", k.birth ?: k.chr); val tod = ereignisZeile("†", k.death ?: k.buri)
                // Ohne Sterbeangabe darf die Geburt beide Zeilen nutzen
                Text(geburt ?: " ", style = MaterialTheme.typography.bodySmall, maxLines = if (tod == null) 2 else 1, overflow = TextOverflow.Ellipsis)
                if (tod != null) Text(tod, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
