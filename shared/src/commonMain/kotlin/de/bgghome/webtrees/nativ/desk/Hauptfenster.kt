package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.produceState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import de.bgghome.webtrees.nativ.ui.tasksSupported
import de.bgghome.webtrees.nativ.ui.toggleTreeBookmark
import de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Bausteine des Hauptfensters, die PC und Tablet teilen: die waehlbaren Aufbauten, Zurueck und Vor, der Baum im Mittelpunkt.
 */

/** Die waehlbaren Aufbauten des Hauptfensters; die Wahl bleibt in den Desktop-Einstellungen. */
enum class DeskLayout {
    Navigator, TreeCentre, Family, Ofb, Kinship;

    companion object {
        val prefs get() = deskPrefs
        // Was das Geraet nicht zeigen kann (Verwandtschaftsbild ohne Anordnungsprogramm), weicht dem Navigator
        fun load(): DeskLayout = entries.firstOrNull { it.name == prefs.getString("layout", null) }?.takeIf { Geraet.kann(it) } ?: Navigator
        fun save(layout: DeskLayout) = prefs.putString("layout", layout.name)
    }
}

// ── Klassische Symbolleiste (Aufbau Navigator) ───────────────────────

/** Zurueck und Vor zwischen Zentralpersonen. */
class DeskNav(val kannZurueck: Boolean, val kannVor: Boolean, val zurueck: () -> Unit, val vor: () -> Unit)

@Composable
internal fun DeskTree(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, vollbildKnopf: Boolean = true) {
    val pedigree = state.pedigree
    val descendants = state.descendants
    val canEdit = state.tree?.canEdit == true

    LaunchedEffect(state.root, pedigree == null || descendants == null) {
        if (state.root != null && (pedigree == null || descendants == null)) viewModel.loadChart()
    }
    val siblings = if (state.showSiblings) state.siblings.orEmpty() else emptyMap()
    val cousins = state.showSiblings && state.showCousins
    val cousinSpouses = cousins && state.showCousinSpouses
    val layout = remember(pedigree, descendants, canEdit, siblings, cousins, cousinSpouses) {
        if (pedigree != null && descendants != null) TreeLayout.build(pedigree, descendants.tree, canEdit, siblings, cousins, cousinSpouses) else null
    }

    // Kontextmenue einer Karte: Person und Stelle des Rechtsklicks (mit dem Finger: des langen Drueckens)
    var menu by remember { mutableStateOf<Pair<Person, Offset>?>(null) }
    val density = LocalDensity.current
    val finger = LocalFinger.current

    Box(Modifier.fillMaxSize()) {
        FamilyTreeView(
            layout = layout,
            selected = state.selected,
            fullscreen = state.treeFullscreen,
            initialScale = 1f,
            compact = false,
            onToggleFullscreen = { viewModel.setTreeFullscreen(!state.treeFullscreen) },
            onPerson = { viewModel.select(it.xref) },
            onPlus = { viewModel.requestAddRelative(it.xref) },
            onExpand = viewModel::expandAncestors,
            onExpandDown = viewModel::expandDescendants,
            onCollapse = viewModel::collapseDescendants,
            onSecondary = { person, at -> viewModel.select(person.xref); menu = person to at },
            // Mit dem Finger kein Doppeltipp zum Probanden: das Menue nach langem Druecken bietet es als ersten Punkt
            onOpen = if (finger) null else ({ person: Person -> viewModel.setRoot(person.xref) }),
            showFullscreen = vollbildKnopf,
            feste = if (BaumFesteWahl.an.value) remember(state.anniversaries) { de.bgghome.webtrees.nativ.ui.tree.BaumFeste.aus(state.anniversaries) } else de.bgghome.webtrees.nativ.ui.tree.BaumFeste.KEINE,
            finger = finger,
        )
        menu?.let { (person, at) ->
            val offset = with(density) { DpOffset(at.x.toDp(), at.y.toDp()) }
            Box(Modifier.offset(offset.x, offset.y)) {
                DropdownMenu(expanded = true, onDismissRequest = { menu = null }) {
                    DropdownMenuItem(text = { Text(stringResource(Res.string.action_make_root)) }, onClick = { menu = null; viewModel.setRoot(person.xref) })
                    if (canEdit) {
                        DropdownMenuItem(text = { Text(stringResource(Res.string.action_add_relative)) }, onClick = { menu = null; viewModel.requestAddRelative(person.xref) })
                    }
                    // Merken wie im Navigator (Issue 84)
                    if (viewModel.bookmarksSupported && !person.isPrivate)
                        DropdownMenuItem(text = { Text(stringResource(if (viewModel.isBookmarked(person.xref)) Res.string.desk_bookmark_remove else Res.string.desk_bookmark_add)) }, onClick = { menu = null; viewModel.toggleBookmark(person.xref) })
                }
            }
        }
    }
}

// ── Statuszeile ──────────────────────────────────────────────────────

/**
 * Ballons (Geburtstag) und Herz (Hochzeitstag) im Baum: am PC nur auf Wunsch (Ansicht), von Haus aus bleibt der Baum
 * nuechtern. Gemerkt ueber die Sitzung hinaus.
 */
internal object BaumFesteWahl {
    val an = mutableStateOf(DeskLayout.prefs.getBoolean("baum_feste", false))
    fun setzen(wert: Boolean) { an.value = wert; DeskLayout.prefs.putBoolean("baum_feste", wert) }
}

/** Zurueck und Vor zwischen Zentralpersonen: das ViewModel kennt nur den Rueckweg, den Vorwaertsweg haelt die Ansicht. */
@Composable
internal fun rememberDeskNav(state: UiState, viewModel: AppViewModel): DeskNav {
    val vorwaerts = remember { mutableStateListOf<String>() }
    var eigenerSchritt by remember { mutableStateOf(false) }
    LaunchedEffect(state.root) { if (!eigenerSchritt) vorwaerts.clear(); eigenerSchritt = false }
    return DeskNav(
        kannZurueck = state.rootHistory.isNotEmpty(), kannVor = vorwaerts.isNotEmpty(),
        zurueck = { if (state.rootHistory.isNotEmpty()) { state.root?.let { vorwaerts.add(it) }; eigenerSchritt = true; viewModel.back() } },
        vor = { vorwaerts.removeLastOrNull()?.let { eigenerSchritt = true; viewModel.setRoot(it) } },
    )
}

/**
 * Der Arbeitsbereich des Hauptfensters zwischen Symbolleiste und Statuszeile: im Aufbau Navigator die Tafel ueber die
 * ganze Breite, sonst links die Personenliste, in der Mitte der gewaehlte Aufbau, rechts die Personentafel.
 * [nurPc] zeichnet die Aufbauten, die es nur am PC gibt (siehe [Geraet.kann]).
 */
@Composable
internal fun ColumnScope.DeskHauptbereich(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, layout: DeskLayout, search: FocusRequester,
    openSheet: (String) -> Unit, onSuche: () -> Unit, farben: Map<String, Color>, zoom: Float, onZoom: (Float) -> Unit,
    quelleOeffnen: ((String) -> Unit)?, nurPc: @Composable (DeskLayout) -> Unit = {},
) {
    if (layout == DeskLayout.Navigator) Box(Modifier.weight(1f).fillMaxWidth()) {
        when (state.section) {
            Section.Home -> HomeSection(state, viewModel, openWeb)
            Section.Photos -> PhotosSection(state, viewModel, openWeb)
            else -> Navigator(state, viewModel, openSheet, openWeb, farben, zoom, onZoom = onZoom)
        }
    } else if (LocalFinger.current) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        // Tablet hochkant: die festen Seitenleisten liessen der Mitte keinen Platz - dann steht sie allein. Die Personenliste
        // bleibt ueber „Gehe zu“ erreichbar, das Personenblatt ueber die Kopfleiste.
        val schmal = maxWidth < SCHMAL_UNTER
        Row(Modifier.fillMaxSize()) { Seitenaufbau(state, viewModel, openWeb, layout, search, openSheet, onSuche, quelleOeffnen, nurPc, schmal) }
    } else Row(Modifier.weight(1f).fillMaxWidth()) {
        Seitenaufbau(state, viewModel, openWeb, layout, search, openSheet, onSuche, quelleOeffnen, nurPc, schmal = false)
    }
}

/** Unter dieser Breite zeigt der Arbeitsbereich mit dem Finger nur die Mitte: beide Leisten samt Griffen brauchen rund 780 dp. */
private val SCHMAL_UNTER = 1100.dp

/** Links die Personenliste, in der Mitte der gewaehlte Aufbau, rechts die Personentafel; [schmal] und im Vollbild nur die Mitte. */
@Composable
private fun RowScope.Seitenaufbau(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, layout: DeskLayout, search: FocusRequester,
    openSheet: (String) -> Unit, onSuche: () -> Unit, quelleOeffnen: ((String) -> Unit)?, nurPc: @Composable (DeskLayout) -> Unit, schmal: Boolean,
) {
    // Vollbild (Knopf im Baum oder Esc zurueck): nur der Baum, ohne Personenliste und Personentafel.
    // Fotos/Archiv brauchen die ganze Breite (wie im Aufbau Navigator) - dort ebenfalls ohne Seitenleisten.
    val vollbild = schmal || ((layout == DeskLayout.TreeCentre || layout == DeskLayout.Kinship) && state.treeFullscreen && state.section != Section.Home && state.section != Section.Photos) ||
        state.section == Section.Photos
    // Breite der Seitenleisten: am Griff ziehbar, bleibt gespeichert
    var linksBreite by remember { mutableStateOf(DeskLayout.prefs.getString("panel_links", null)?.toFloatOrNull() ?: 330f) }
    var rechtsBreite by remember { mutableStateOf(DeskLayout.prefs.getString("panel_rechts", null)?.toFloatOrNull() ?: 400f) }
    val dichte = LocalDensity.current.density
    // Im OFB-Aufbau ist die Familienliste die Navigation, die Personenliste bleibt weg
    if (!vollbild && layout != DeskLayout.Ofb) {
        PersonIndex(state, viewModel, openWeb, search, Modifier.width(linksBreite.dp).fillMaxHeight())
        Ziehgriff(onZiehen = { linksBreite = (linksBreite + it / dichte).coerceIn(180f, 600f) }) { DeskLayout.prefs.putString("panel_links", linksBreite.toString()) }
    }
    Box(Modifier.weight(1f).fillMaxHeight()) {
        when (state.section) {
            Section.Home -> HomeSection(state, viewModel, openWeb)
            Section.Photos -> PhotosSection(state, viewModel, openWeb)
            else -> when (layout) {
                DeskLayout.Family -> DeskFamilie(state, viewModel, openWeb, openSheet, onSuche = onSuche)
                DeskLayout.Ofb, DeskLayout.Kinship -> nurPc(layout)
                // Schmal steht der Baum schon allein - der Knopf fuer das Vollbild haette nichts zu tun
                else -> DeskTree(state, viewModel, openWeb, vollbildKnopf = !schmal)
            }
        }
    }
    if (!vollbild) {
        Ziehgriff(onZiehen = { rechtsBreite = (rechtsBreite - it / dichte).coerceIn(260f, 720f) }) { DeskLayout.prefs.putString("panel_rechts", rechtsBreite.toString()) }
        Box(Modifier.width(rechtsBreite.dp).fillMaxHeight()) {
            val detail = state.detail
            if (detail != null) {
                CompositionLocalProvider(de.bgghome.webtrees.nativ.ui.LocalSourceOpener provides quelleOeffnen) {
                    ProfilePanel(state, detail, viewModel, openWeb, onClose = null)
                }
            } else {
                Text(
                    stringResource(Res.string.detail_choose), Modifier.align(Alignment.Center).padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun statusAngaben(state: UiState, kurz: Boolean = false): List<String> {
    val host = state.baseUrl.toHttpUrlOrNull()?.let { url -> url.host + (if (url.port != 80 && url.port != 443) ":${url.port}" else "") } ?: state.baseUrl
    val user = state.info?.user
    val who = if (user?.loggedIn == true) stringResource(Res.string.trees_signed_in_as, user.userName) else stringResource(Res.string.desk_guest)
    // kurz: ohne Stammbaum und Personenzahl (stehen am Tablet in der oberen Leiste), Anmeldung und Rolle in einer Zeile
    if (kurz) return listOfNotNull(host.takeIf { it.isNotEmpty() }, listOfNotNull(who, state.tree?.role?.let { roleLabel(it) }).joinToString("  ·  "),
        if (WtClient.isCleartext(state.baseUrl)) stringResource(Res.string.http_home_hint) else null)
    return listOfNotNull(host.takeIf { it.isNotEmpty() }, state.tree?.title, state.tree?.individuals?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.desk_status_persons, it, it) },
        who, state.tree?.role?.let { roleLabel(it) },
        if (WtClient.isCleartext(state.baseUrl)) stringResource(Res.string.http_home_hint) else null)
}

@Composable
internal fun StatusBar(state: UiState, version: String, appName: String, zusatz: @Composable () -> Unit = {}) {
    val parts = statusAngaben(state)
    // Statuszeile im Fenstergrund, wie bei Programmen des Systems
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
            zusatz()
            Text("$appName $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Merkliste: die gemerkten Personen; Klick macht zur Zentralperson, Doppelklick oeffnet den Eingabedialog. */
@Composable
internal fun MerklisteFenster(state: UiState, viewModel: AppViewModel, openSheet: (String) -> Unit, onClose: () -> Unit) {
    Arbeitsfenster(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_bookmarks),
        name = "fenster_merkliste", breite = 420, hoehe = 560,
        onPreviewKeyEvent = { e -> if (e.key == Key.Escape) { onClose(); true } else false },
    ) {
        DeskTheme {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                val manager = state.tree?.role == "manager"
                val stufe30 = viewModel.tasksSupported
                if (state.bookmarks.isEmpty() && state.treeBookmarks.isEmpty()) {
                    Text(stringResource(if (LocalFinger.current) Res.string.desk_bookmarks_empty_touch else Res.string.desk_bookmarks_empty), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val list = rememberLazyListState()
                    @Composable
                    fun zeile(p: Person, entfernen: (() -> Unit)?) {
                        Row(
                            Modifier.fillMaxWidth().fokusRahmen()
                                .zeilenKlick(onDoppel = { openSheet(p.xref) }) { viewModel.setRoot(p.xref) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Portrait(p, Modifier.size(32.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(registerName(p, stringResource(Res.string.person_private), stringResource(Res.string.person_no_name)), style = MaterialTheme.typography.bodyMedium, fontWeight = if (p.xref == state.root) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (p.lifespan.isNotBlank()) Text(p.lifespan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            ZeileOeffnen { openSheet(p.xref) }
                            if (entfernen != null) TextButton(onClick = entfernen) { Text(stringResource(Res.string.desk_remove)) }
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.fillMaxSize(), state = list) {
                            // Ab Stufe 30 zwei Gruppen: meine Merkliste und die Favoriten des Stammbaums (webtrees "Meine Seite")
                            if (stufe30 && state.treeBookmarks.isNotEmpty()) item { Text(stringResource(Res.string.desk_bookmarks_mine), Modifier.padding(10.dp, 8.dp, 10.dp, 2.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            items(state.bookmarks, key = { "m" + it.xref }) { p -> zeile(p) { viewModel.toggleBookmark(p.xref) } }
                            if (stufe30 && state.treeBookmarks.isNotEmpty()) {
                                item { Text(stringResource(Res.string.desk_bookmarks_tree), Modifier.padding(10.dp, 12.dp, 10.dp, 2.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                items(state.treeBookmarks, key = { "t" + it.xref }) { p -> zeile(p, if (manager) ({ viewModel.toggleTreeBookmark(p.xref) }) else null) }
                            }
                        }
                        ListenLeiste(list)
                    }
                }
            }
        }
    }
}

/** Farben der Ahnenlinien und der Nachkommen, bezogen auf die Startperson; leer, solange die Farbkodierung aus ist. */
@Composable
internal fun farbkodierungFarben(state: UiState, viewModel: AppViewModel, an: Boolean): Map<String, Color> {
    val farben by produceState(emptyMap<String, Color>(), an, state.home, state.tree?.name) {
        val tree = state.tree?.name; val home = state.home
        value = if (!an || tree == null || home == null) emptyMap() else runCatching {
            val ahnen = viewModel.client.pedigree(tree, home, 7).ancestors.associate { it.person.xref to MaryHill.fuer(it.n) }
            val nachkommen = mutableMapOf<String, Color>()
            fun sammeln(k: de.bgghome.webtrees.nativ.api.DescendantNode) { k.families.forEach { f -> f.children.forEach { c -> nachkommen[c.person.xref] = MaryHill.nachkommen; sammeln(c) } } }
            sammeln(viewModel.client.descendants(tree, home, 4).tree)
            nachkommen + ahnen
        }.getOrElse { emptyMap() }
    }
    return farben
}
