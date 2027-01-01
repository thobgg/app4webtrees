package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout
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
internal fun DeskTree(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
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

    // Kontextmenue einer Karte: Person und Stelle des Rechtsklicks
    var menu by remember { mutableStateOf<Pair<Person, Offset>?>(null) }
    val density = LocalDensity.current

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
            onOpen = { viewModel.setRoot(it.xref) },
            showFullscreen = true,
            feste = if (BaumFesteWahl.an.value) remember(state.anniversaries) { de.bgghome.webtrees.nativ.ui.tree.BaumFeste.aus(state.anniversaries) } else de.bgghome.webtrees.nativ.ui.tree.BaumFeste.KEINE,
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
    } else Row(Modifier.weight(1f).fillMaxWidth()) {
        // Vollbild (Knopf im Baum oder Esc zurueck): nur der Baum, ohne Personenliste und Personentafel.
        // Fotos/Archiv brauchen die ganze Breite (wie im Aufbau Navigator) - dort ebenfalls ohne Seitenleisten.
        val vollbild = ((layout == DeskLayout.TreeCentre || layout == DeskLayout.Kinship) && state.treeFullscreen && state.section != Section.Home && state.section != Section.Photos) ||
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
                    else -> DeskTree(state, viewModel, openWeb)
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
}
