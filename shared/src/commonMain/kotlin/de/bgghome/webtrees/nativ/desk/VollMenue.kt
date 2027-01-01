package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.deskui.Ui
import de.bgghome.webtrees.deskui.UiText
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.api.rechtsseiten
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Die Menueleiste der vollstaendigen Ansicht am Tablet: die Menues des Hauptfensters, soweit das Geraet sie
 * ausfuehren kann (ohne Druck, Dateien und Browser). Ein Untermenue oeffnet an derselben Stelle - ein Fingertipp
 * statt einer Mausbewegung - und fuehrt mit seiner Kopfzeile zurueck. Die Eintraege haben die Hoehe, die ein Finger
 * braucht (48 Punkte), nicht die engere der Maus-Menues.
 */

/** Ein Eintrag eines Menues. */
internal sealed interface Menuezeile {
    /** Befehl; mit [haken] ein Schalter oder eine Wahl, deren Zustand vor dem Text steht. */
    class Punkt(val text: String, val aktiv: Boolean = true, val haken: Boolean? = null, val onClick: () -> Unit) : Menuezeile
    class Unter(val text: String, val aktiv: Boolean = true, val punkte: List<Menuezeile>) : Menuezeile
    data object Strich : Menuezeile
}

/** Ein Titel der Menueleiste mit seinem Menue. */
@Composable
internal fun MenueTitel(text: String, punkte: List<Menuezeile>, aktiv: Boolean = true) {
    var offen by remember { mutableStateOf(false) }
    // Das offene Untermenue am Namen gemerkt: die Liste entsteht bei jedem Zeichnen neu
    var unter by remember { mutableStateOf<String?>(null) }
    Box {
        UiText(text, Modifier.alpha(if (aktiv) 1f else 0.45f).clickable(enabled = aktiv) { unter = null; offen = true }
            .heightIn(min = 44.dp).wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 14.dp), zeilen = 1)
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
            val gewaehlt = punkte.filterIsInstance<Menuezeile.Unter>().firstOrNull { it.text == unter }
            if (gewaehlt != null) {
                DropdownMenuItem(text = { Text(gewaehlt.text, fontWeight = FontWeight.SemiBold) }, onClick = { unter = null },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) })
                HorizontalDivider()
            }
            val hatHaken = (gewaehlt?.punkte ?: punkte).any { it is Menuezeile.Punkt && it.haken != null }
            (gewaehlt?.punkte ?: punkte).forEach { z ->
                when (z) {
                    is Menuezeile.Strich -> HorizontalDivider()
                    is Menuezeile.Unter -> DropdownMenuItem(text = { Text(z.text) }, onClick = { unter = z.text }, enabled = z.aktiv,
                        leadingIcon = if (hatHaken) ({ Spacer(Modifier.size(24.dp)) }) else null,
                        trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) })
                    is Menuezeile.Punkt -> DropdownMenuItem(text = { Text(z.text) }, onClick = { offen = false; z.onClick() }, enabled = z.aktiv,
                        leadingIcon = if (hatHaken) ({ if (z.haken == true) Icon(Icons.Default.Check, null) else Spacer(Modifier.size(24.dp)) }) else null)
                }
            }
        }
    }
}

/** Die Menues Datei, Person, Ansicht, Extras und Hilfe; die Aufrufe mit null entfallen, wo Server oder Recht sie nicht hergeben. */
@Composable
internal fun VollMenue(
    state: UiState, viewModel: AppViewModel, nav: DeskNav,
    layout: DeskLayout, aufbauten: List<Pair<DeskLayout, String>>, onLayout: (DeskLayout) -> Unit,
    onEinfach: () -> Unit, onSuche: () -> Unit, onGeheZu: () -> Unit, onSheet: () -> Unit, onMerkliste: () -> Unit, onTabelle: () -> Unit,
    onPruefung: () -> Unit, onOrtsanzeige: () -> Unit, onDatumsrechner: () -> Unit, onKirchenjahr: () -> Unit,
    farbkodierung: Boolean, onFarbkodierung: (Boolean) -> Unit, symboltexte: Boolean, onSymboltexte: (Boolean) -> Unit,
    onQuellen: (() -> Unit)?, onOrte: (() -> Unit)?, onAufgaben: (() -> Unit)?, onAenderungen: (() -> Unit)?,
    onZusammenfuehren: (() -> Unit)?, onOrteBereinigen: (() -> Unit)?, onAufgabeNeu: ((AufgabeZiel) -> Unit)?, onStartperson: (() -> Unit)?,
) {
    val selected = state.detail
    val root = state.root
    fun person(p: de.bgghome.webtrees.nativ.api.Person) = p.name + if (p.lifespan.isNotBlank()) "  (${p.lifespan})" else ""

    MenueTitel(stringResource(Res.string.desk_menu_file), buildList {
        if ((state.info?.trees?.size ?: 0) > 1) add(Menuezeile.Punkt(stringResource(Res.string.menu_switch_tree), onClick = viewModel::showTreePicker))
        add(Menuezeile.Punkt(stringResource(Res.string.action_reload), onClick = viewModel::refresh))
        add(Menuezeile.Strich)
        add(Menuezeile.Punkt(stringResource(Res.string.view_simple), onClick = onEinfach))
        if (state.info?.user?.loggedIn == true) {
            add(Menuezeile.Strich)
            add(Menuezeile.Punkt(stringResource(Res.string.menu_sign_out_user, state.info.user.userName.orEmpty()), onClick = viewModel::logout))
        }
    })

    MenueTitel(stringResource(Res.string.desk_menu_person), buildList {
        // Finden und Springen
        add(Menuezeile.Punkt(stringResource(Res.string.desk_search_menu), onClick = onSuche))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_goto), onClick = onGeheZu))
        state.home?.let { home -> add(Menuezeile.Punkt(stringResource(Res.string.home_start_person), onClick = { viewModel.setRoot(home) })) }
        onStartperson?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_set_start_person), aktiv = root != null, onClick = it)) }
        add(Menuezeile.Punkt(stringResource(Res.string.action_make_root), aktiv = selected != null && selected.person.xref != root,
            onClick = { selected?.let { viewModel.setRoot(it.person.xref) } }))
        add(Menuezeile.Punkt(stringResource(Res.string.action_back), aktiv = nav.kannZurueck, onClick = nav.zurueck))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_forward), aktiv = nav.kannVor, onClick = nav.vor))
        if (viewModel.bookmarksSupported) {
            add(Menuezeile.Punkt(stringResource(if (root != null && viewModel.isBookmarked(root)) Res.string.desk_bookmark_remove else Res.string.desk_bookmark_add),
                aktiv = root != null, onClick = { root?.let(viewModel::toggleBookmark) }))
            if (onAufgaben != null && state.tree?.role == "manager") {
                add(Menuezeile.Punkt(stringResource(if (root != null && viewModel.isTreeBookmarked(root)) Res.string.desk_bookmark_tree_remove else Res.string.desk_bookmark_tree_add),
                    aktiv = root != null, onClick = { root?.let(viewModel::toggleTreeBookmark) }))
            }
            add(Menuezeile.Punkt(stringResource(Res.string.desk_bookmarks), onClick = onMerkliste))
            if (state.bookmarks.isNotEmpty()) add(Menuezeile.Unter(stringResource(Res.string.desk_bookmarks_mine),
                punkte = state.bookmarks.take(25).map { p -> Menuezeile.Punkt(person(p), onClick = { viewModel.setRoot(p.xref) }) }))
            if (state.treeBookmarks.isNotEmpty()) add(Menuezeile.Unter(stringResource(Res.string.desk_bookmarks_tree),
                punkte = state.treeBookmarks.take(25).map { p -> Menuezeile.Punkt(person(p), onClick = { viewModel.setRoot(p.xref) }) }))
        }
        add(Menuezeile.Strich)
        // Bearbeiten
        add(Menuezeile.Punkt(stringResource(Res.string.desk_sheet), aktiv = root != null, onClick = onSheet))
        add(Menuezeile.Punkt(stringResource(Res.string.action_add_relative), aktiv = selected?.canEdit == true,
            onClick = { selected?.let { viewModel.requestAddRelative(it.person.xref) } }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_link_existing), aktiv = selected?.canEdit == true, onClick = { selected?.let { Anfuegewahl.person = it.person } }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_new_unlinked), aktiv = state.tree?.canEdit == true, onClick = { NeuePerson.offen = true }))
        onAufgabeNeu?.let { f ->
            add(Menuezeile.Punkt(stringResource(Res.string.desk_task_add_menu), aktiv = selected != null, onClick = { selected?.let { f(AufgabeZiel(it.person.xref, it.person.name)) } }))
        }
        add(Menuezeile.Punkt(stringResource(Res.string.action_delete_person), aktiv = selected?.canEdit == true,
            onClick = { selected?.let { Loeschwahl.person = it.person.xref to it.person.name } }))
        add(Menuezeile.Strich)
        // Sonstiges
        add(Menuezeile.Punkt(stringResource(Res.string.desk_copy_text), aktiv = selected != null, onClick = { state.detail?.let(::personentextKopieren) }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_meta_menu), aktiv = selected != null && selected.person.isPrivate == false,
            onClick = { state.detail?.let(MetaSuche::fuer) }))
    })

    MenueTitel(stringResource(Res.string.desk_menu_view), buildList {
        // Wirkt sofort; Beschriftungen vom Server (Ereignisarten, Orte) kommen mit dem Neuladen nach.
        val gewaehlt = Sprache.wahl.value
        add(Menuezeile.Unter(stringResource(Res.string.menu_language), punkte = buildList {
            add(Menuezeile.Punkt(stringResource(Res.string.language_system), haken = gewaehlt == null, onClick = { Sprache.setzen(null); viewModel.refresh() }))
            Sprache.ALLE.forEach { (code, name) -> add(Menuezeile.Punkt(name, haken = gewaehlt == code, onClick = { Sprache.setzen(code); viewModel.refresh() })) }
        }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_place_display), onClick = onOrtsanzeige))
        add(Menuezeile.Unter(stringResource(Res.string.desk_layout), punkte = aufbauten.map { (art, titel) ->
            Menuezeile.Punkt(titel, haken = layout == art, onClick = { onLayout(art) })
        }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_toolbar_labels), haken = symboltexte, onClick = { onSymboltexte(!symboltexte) }))
        add(Menuezeile.Strich)
        add(Menuezeile.Punkt(stringResource(Res.string.nav_home), onClick = { viewModel.setSection(Section.Home) }))
        add(Menuezeile.Punkt(stringResource(Res.string.nav_tree), onClick = { viewModel.setSection(Section.Tree) }))
        add(Menuezeile.Punkt(stringResource(Res.string.nav_photos), onClick = { viewModel.setSection(Section.Photos) }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_table_window), aktiv = state.tree != null, onClick = onTabelle))
        onQuellen?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_sources_window), aktiv = state.tree != null, onClick = it)) }
        onOrte?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_places_window), aktiv = state.tree != null, onClick = it)) }
        onAufgaben?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_tasks_window), aktiv = state.tree != null, onClick = it)) }
        onAenderungen?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_changes_window), aktiv = state.tree != null, onClick = it)) }
        add(Menuezeile.Strich)
        // Die Einstellungen wirken nur in bestimmten Aufbauten; anderswo sind sie grau (die Familienansicht hat eigene Generationen)
        val baum = layout == DeskLayout.TreeCentre
        add(Menuezeile.Unter(pluralStringResource(Res.plurals.tree_generations_n, state.ancestorGenerations, state.ancestorGenerations),
            aktiv = layout == DeskLayout.Navigator || baum, punkte = (2..7).map { n ->
                Menuezeile.Punkt(pluralStringResource(Res.plurals.tree_generations_n, n, n), haken = state.ancestorGenerations == n, onClick = { viewModel.setAncestorGenerations(n) })
            }))
        add(Menuezeile.Unter(stringResource(Res.string.tree_descendants_head), aktiv = baum, punkte = (0..4).map { n ->
            Menuezeile.Punkt(if (n == 0) stringResource(Res.string.tree_descendants_none) else pluralStringResource(Res.plurals.tree_generations_n, n, n),
                haken = state.descendantRows == n, onClick = { viewModel.setDescendantRows(n) })
        }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_color_coding), aktiv = state.home != null && layout == DeskLayout.Navigator,
            haken = farbkodierung, onClick = { onFarbkodierung(!farbkodierung) }))
        add(Menuezeile.Punkt(stringResource(Res.string.tree_show_siblings), aktiv = baum, haken = state.showSiblings, onClick = { viewModel.setShowSiblings(!state.showSiblings) }))
        val cousins = state.showCousins && state.showSiblings
        add(Menuezeile.Punkt(stringResource(Res.string.tree_show_cousins), aktiv = state.showSiblings && baum, haken = cousins, onClick = { viewModel.setShowCousins(!cousins) }))
        val partner = state.showCousinSpouses && cousins
        add(Menuezeile.Punkt(stringResource(Res.string.tree_show_cousin_spouses), aktiv = cousins && baum, haken = partner, onClick = { viewModel.setShowCousinSpouses(!partner) }))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_tree_anniversaries), aktiv = baum, haken = BaumFesteWahl.an.value, onClick = { BaumFesteWahl.setzen(!BaumFesteWahl.an.value) }))
    })

    // Werkzeuge fuer den ganzen Stammbaum, dazu reine Rechnung auf dem Geraet
    MenueTitel(stringResource(Res.string.desk_menu_extras), buildList {
        add(Menuezeile.Punkt(stringResource(Res.string.desk_check_window) + " …", aktiv = state.tree != null, onClick = onPruefung))
        onZusammenfuehren?.let { add(Menuezeile.Punkt(stringResource(Res.string.desk_merge_menu), aktiv = state.tree != null, onClick = it)) }
        onOrteBereinigen?.let { add(Menuezeile.Punkt(stringResource(Res.string.pruef_places_cleanup), aktiv = state.tree != null, onClick = it)) }
        add(Menuezeile.Strich)
        add(Menuezeile.Punkt(stringResource(Res.string.desk_tool_date), onClick = onDatumsrechner))
        add(Menuezeile.Punkt(stringResource(Res.string.desk_tool_church), onClick = onKirchenjahr))
    })

    // Impressum und Datenschutzerklaerung des Betreibers; ohne sie entfaellt das Menue
    val rechtsseiten = state.info.rechtsseiten()
    if (rechtsseiten.isNotEmpty()) MenueTitel(stringResource(Res.string.desk_menu_help),
        rechtsseiten.map { seite -> Menuezeile.Punkt(stringResource(Res.string.legal_operator_item, seite.title), onClick = { openBrowser(seite.url) }) })
}
