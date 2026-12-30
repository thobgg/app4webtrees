@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.rechtsseiten
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.ui.toggleTreeBookmark
import de.bgghome.webtrees.nativ.ui.isTreeBookmarked
import de.bgghome.webtrees.nativ.Sprache
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.key.key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Die Menueleiste des Hauptfensters: Datei, Bearbeiten, Person, Ansicht, Werkzeuge, webtrees, Hilfe.
 */

@Composable
internal fun FrameWindowScope.DeskMenuBar(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit,
    layout: DeskLayout, onLayout: (DeskLayout) -> Unit,
    onSearch: () -> Unit, onSuche: () -> Unit, onSheet: () -> Unit, onAbout: () -> Unit, onQuit: () -> Unit,
    nav: DeskNav, drucke: DeskDruck, onListe: (ListenArt) -> Unit, onHilfe: () -> Unit,
    farbkodierung: Boolean, onFarbkodierung: (Boolean) -> Unit,
    symboltexte: Boolean, onSymboltexte: (Boolean) -> Unit,
    onMerkliste: () -> Unit, onTafel: (TafelArt) -> Unit, onBuch: () -> Unit, onPruefung: () -> Unit, onTabelle: () -> Unit,
    onQuellen: (() -> Unit)? = null,
    onOrte: (() -> Unit)? = null,
    onZusammenfuehren: (() -> Unit)? = null,
    onOrteBereinigen: (() -> Unit)? = null,
    onAufgaben: (() -> Unit)? = null,
    onAenderungen: (() -> Unit)? = null,
    onDna: (() -> Unit)? = null,
    onAufgabeNeu: ((AufgabeZiel) -> Unit)? = null,
    onStartperson: (() -> Unit)? = null,
    onOrtsanzeige: () -> Unit = {},
    onLokaleBaeume: (() -> Unit)? = null,
    onArchiv: (() -> Unit)? = null,
    onSichern: (() -> Unit)? = null,
    onGedcom: (() -> Unit)? = null,
    onBilderSuchen: (() -> Unit)? = null,
    onUpdate: () -> Unit = {},
    onDatumsrechner: () -> Unit = {},
    onKirchenjahr: () -> Unit = {},
    onGedcomPruefen: () -> Unit = {},
) {
    val main = state.screen == Screen.Main
    val loggedIn = state.info?.user?.loggedIn == true
    val selected = state.detail
    MenuBar {
        key(de.bgghome.webtrees.nativ.Sprache.aktiv) {
            Menu(stringResource(Res.string.desk_menu_file)) {
                if (main && (state.info?.trees?.size ?: 0) > 1) Item(stringResource(Res.string.menu_switch_tree), onClick = viewModel::showTreePicker)
                if (main && onLokaleBaeume != null) Item(stringResource(Res.string.lokal_trees_menu), onClick = onLokaleBaeume)
                if (main && onSichern != null) Item(stringResource(Res.string.desk_archive_backup), onClick = onSichern)
                if (main && onGedcom != null) Item(stringResource(Res.string.desk_file_gedcom), onClick = onGedcom)
                if (main && onBilderSuchen != null) Item(stringResource(Res.string.desk_file_find_media), onClick = onBilderSuchen)
                Item(stringResource(Res.string.action_reload), enabled = main, shortcut = KeyShortcut(Key.F5), onClick = viewModel::refresh)
                if (de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich) Item(stringResource(Res.string.desk_open_browser), enabled = state.baseUrl.isNotEmpty(), onClick = { openWeb(state.detail?.person?.url ?: state.baseUrl) })
                Separator()
                Item(stringResource(Res.string.desk_print_sheet), enabled = main && state.root != null, shortcut = KeyShortcut(Key.P, ctrl = true), onClick = drucke::personenblatt)
                Item(stringResource(Res.string.desk_pdf_sheet), enabled = main && state.root != null, onClick = drucke::personenblattPdf)
                Separator()
                if (loggedIn) {
                    Item(stringResource(Res.string.menu_sign_out_user, state.info.user.userName.orEmpty()), onClick = viewModel::logout)
                } else if (main) {
                    Item(stringResource(Res.string.action_sign_in), onClick = viewModel::showLogin)
                }
                Item(stringResource(Res.string.desk_quit), shortcut = KeyShortcut(Key.Q, ctrl = true), onClick = onQuit)
            }
            Menu(stringResource(Res.string.desk_menu_person), enabled = main) {
                // Finden und Springen
                Item(stringResource(Res.string.desk_search_menu), shortcut = KeyShortcut(Key.F, ctrl = true), onClick = onSuche)
                Item(stringResource(Res.string.desk_goto), shortcut = KeyShortcut(Key.G, ctrl = true), onClick = onSearch)
                state.home?.let { home -> Item(stringResource(Res.string.home_start_person), shortcut = KeyShortcut(Key.MoveHome, alt = true), onClick = { viewModel.setRoot(home) }) }
                onStartperson?.let { Item(stringResource(Res.string.desk_set_start_person), enabled = state.root != null, onClick = it) }
                Item(stringResource(Res.string.action_make_root), enabled = selected != null && selected.person.xref != state.root,
                    shortcut = KeyShortcut(Key.Enter, ctrl = true), onClick = { selected?.let { viewModel.setRoot(it.person.xref) } })
                Item(stringResource(Res.string.action_back), enabled = nav.kannZurueck, shortcut = KeyShortcut(Key.DirectionLeft, alt = true), onClick = nav.zurueck)
                Item(stringResource(Res.string.desk_forward), enabled = nav.kannVor, shortcut = KeyShortcut(Key.DirectionRight, alt = true), onClick = nav.vor)
                if (viewModel.bookmarksSupported) {
                    val root = state.root
                    Item(stringResource(if (root != null && viewModel.isBookmarked(root)) Res.string.desk_bookmark_remove else Res.string.desk_bookmark_add),
                        enabled = root != null, shortcut = KeyShortcut(Key.D, ctrl = true), onClick = { root?.let(viewModel::toggleBookmark) })
                    if (onAufgaben != null && state.tree?.role == "manager") {
                        Item(stringResource(if (root != null && viewModel.isTreeBookmarked(root)) Res.string.desk_bookmark_tree_remove else Res.string.desk_bookmark_tree_add),
                            enabled = root != null, onClick = { root?.let(viewModel::toggleTreeBookmark) })
                    }
                    Item(stringResource(Res.string.desk_bookmarks), shortcut = KeyShortcut(Key.B, ctrl = true), onClick = onMerkliste)
                    if (state.bookmarks.isNotEmpty()) Menu(stringResource(Res.string.desk_bookmarks_mine)) {
                        state.bookmarks.take(25).forEach { p -> Item(p.name + if (p.lifespan.isNotBlank()) "  (${p.lifespan})" else "", onClick = { viewModel.setRoot(p.xref) }) }
                    }
                    if (state.treeBookmarks.isNotEmpty()) Menu(stringResource(Res.string.desk_bookmarks_tree)) {
                        state.treeBookmarks.take(25).forEach { p -> Item(p.name + if (p.lifespan.isNotBlank()) "  (${p.lifespan})" else "", onClick = { viewModel.setRoot(p.xref) }) }
                    }
                }
                Separator()
                // Bearbeiten
                Item(stringResource(Res.string.desk_sheet), enabled = state.root != null, shortcut = KeyShortcut(Key.E, ctrl = true), onClick = onSheet)
                Item(stringResource(Res.string.action_add_relative), enabled = selected?.canEdit == true,
                    shortcut = KeyShortcut(Key.N, ctrl = true), onClick = { selected?.let { viewModel.requestAddRelative(it.person.xref) } })
                Item(stringResource(Res.string.desk_link_existing), enabled = selected?.canEdit == true, onClick = { selected?.let { Anfuegewahl.person = it.person } })
                Item(stringResource(Res.string.desk_new_unlinked), enabled = state.tree?.canEdit == true, onClick = { NeuePerson.offen = true })
                onAufgabeNeu?.let { f -> Item(stringResource(Res.string.desk_task_add_menu), enabled = selected != null, onClick = { selected?.let { f(AufgabeZiel(it.person.xref, it.person.name)) } }) }
                Item(stringResource(Res.string.action_delete_person), enabled = selected?.canEdit == true,
                    onClick = { selected?.let { Loeschwahl.person = it.person.xref to it.person.name } })
                Separator()
                // Sonstiges
                if (de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich) Item(stringResource(Res.string.chip_open_web), enabled = selected?.person?.url?.isNotBlank() == true, onClick = { selected?.let { openWeb(it.person.url) } })
                Item(stringResource(Res.string.desk_copy_text), enabled = state.detail != null, shortcut = KeyShortcut(Key.C, ctrl = true, shift = true), onClick = { state.detail?.let(::personentextKopieren) })
                if (GedcomAnsicht.erlaubt(state)) Item(stringResource(Res.string.desk_gedcom_show), enabled = selected != null, onClick = { selected?.let { GedcomAnsicht.xref = it.person.xref } })
                Item(stringResource(Res.string.desk_meta_menu), enabled = state.detail != null && state.detail.person.isPrivate == false, onClick = { state.detail?.let(MetaSuche::fuer) })
            }
            Menu(stringResource(Res.string.desk_menu_create), enabled = main) {
                Item(stringResource(Res.string.desk_list_ancestors), enabled = state.root != null, onClick = { onListe(ListenArt.Ahnen) })
                Item(stringResource(Res.string.desk_list_descendants), enabled = state.root != null, onClick = { onListe(ListenArt.Stamm) })
                Item(stringResource(Res.string.desk_list_events), onClick = { onListe(ListenArt.Ereignisse) })
                Separator()
                Item(stringResource(Res.string.desk_title_sheet, state.detail?.person?.name ?: "…"), enabled = state.root != null, onClick = { onListe(ListenArt.Personenblatt) })
                Separator()
                Item(stringResource(Res.string.desk_chart_ancestors_open), enabled = state.root != null, shortcut = KeyShortcut(Key.T, ctrl = true, shift = true), onClick = { onTafel(TafelArt.Ahnen) })
                Item(stringResource(Res.string.desk_chart_open), enabled = state.root != null, shortcut = KeyShortcut(Key.T, ctrl = true), onClick = { onTafel(TafelArt.Stamm) })
                Separator()
                Item(stringResource(Res.string.desk_book_window) + " …", enabled = state.root != null, onClick = onBuch)
                // Fuer wenige Nutzer: nur diese eine Zeile, kein Knopf in der Leiste, kein Rechtsklick
                if (onDna != null) {
                    Separator()
                    Item(stringResource(Res.string.dna_menu), enabled = state.root != null, onClick = onDna)
                }
            }
            // Beim Stammbaum auf diesem PC gibt es keinen Browser-Zugang: das Menue entfaellt
            if (de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich) Menu(stringResource(Res.string.desk_menu_webtrees), enabled = main && state.tree != null) {
                val t = state.tree?.name.orEmpty()
                val manager = state.tree?.role == "manager"
                fun web(route: String) = runCatching { viewModel.client.url(route, emptyMap()).toString() }.getOrNull()?.let(openWeb)
                // Nur, was das Programm selbst nicht kann: Orte, Quellen und doppelte Personen haben eigene Fenster
                // (Fenster und Extras), beim Stammbaum auf diesem PC auch GEDCOM speichern und uebernehmen.
                Item(stringResource(Res.string.desk_web_duplicates), enabled = manager, onClick = { web("/tree/$t/duplicates") })
                Item(stringResource(Res.string.desk_web_merge), enabled = manager, onClick = { web("/tree/$t/merge-step1") })
                Item(stringResource(Res.string.desk_web_check), enabled = manager, onClick = { web("/tree/$t/check") })
                Item(stringResource(Res.string.desk_web_datafix), enabled = manager, onClick = { web("/tree/$t/data-fix") })
                if (onGedcom == null) {
                    Separator()
                    Item(stringResource(Res.string.desk_web_export), enabled = manager, onClick = { web("/tree/$t/export") })
                    Item(stringResource(Res.string.desk_web_import), enabled = manager, onClick = { web("/tree/$t/import") })
                }
            }
            Menu(stringResource(Res.string.desk_menu_view), enabled = main) {
                Menu(stringResource(Res.string.desk_menu_controls)) {
                    val b = DeskBausatz.wahl.value
                    RadioButtonItem(stringResource(Res.string.desk_controls_system), selected = b == DeskBausatz.Wahl.System, onClick = { DeskBausatz.setzen(DeskBausatz.Wahl.System) })
                    RadioButtonItem(stringResource(Res.string.desk_controls_gnome), selected = b == DeskBausatz.Wahl.Gnome, onClick = { DeskBausatz.setzen(DeskBausatz.Wahl.Gnome) })
                    RadioButtonItem(stringResource(Res.string.desk_controls_windows), selected = b == DeskBausatz.Wahl.Windows, onClick = { DeskBausatz.setzen(DeskBausatz.Wahl.Windows) })
                }
                Menu(stringResource(Res.string.menu_language)) {
                    // Wirkt sofort; Beschriftungen vom Server (Ereignisarten, Orte) kommen mit dem Neuladen nach.
                    val gewaehlt = Sprache.wahl.value
                    RadioButtonItem(stringResource(Res.string.language_system), selected = gewaehlt == null, onClick = { Sprache.setzen(null); viewModel.refresh() })
                    Sprache.ALLE.forEach { (code, name) ->
                        RadioButtonItem(name, selected = gewaehlt == code, onClick = { Sprache.setzen(code); viewModel.refresh() })
                    }
                }
                Item(stringResource(Res.string.desk_place_display), onClick = onOrtsanzeige)
                Menu(stringResource(Res.string.desk_layout)) {
                    RadioButtonItem(stringResource(Res.string.desk_layout_navigator), selected = layout == DeskLayout.Navigator, onClick = { onLayout(DeskLayout.Navigator) })
                    RadioButtonItem(stringResource(Res.string.desk_layout_tree), selected = layout == DeskLayout.TreeCentre, onClick = { onLayout(DeskLayout.TreeCentre) })
                    RadioButtonItem(stringResource(Res.string.desk_layout_family), selected = layout == DeskLayout.Family, onClick = { onLayout(DeskLayout.Family) })
                    RadioButtonItem(stringResource(Res.string.desk_layout_ofb), selected = layout == DeskLayout.Ofb, onClick = { onLayout(DeskLayout.Ofb) })
                    if (VbildGraphviz.programm != null) RadioButtonItem(stringResource(Res.string.desk_layout_kinship), selected = layout == DeskLayout.Kinship, onClick = { onLayout(DeskLayout.Kinship) })
                }
                CheckboxItem(stringResource(Res.string.desk_toolbar_labels), checked = symboltexte, enabled = layout == DeskLayout.Navigator, onCheckedChange = onSymboltexte)
                Separator()
                Item(stringResource(Res.string.nav_home), shortcut = KeyShortcut(Key.One, ctrl = true), onClick = { viewModel.setSection(Section.Home) })
                Item(stringResource(Res.string.nav_tree), shortcut = KeyShortcut(Key.Two, ctrl = true), onClick = { viewModel.setSection(Section.Tree) })
                Item(stringResource(Res.string.nav_photos), shortcut = KeyShortcut(Key.Three, ctrl = true), onClick = { viewModel.setSection(Section.Photos) })
                Item(stringResource(Res.string.desk_table_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Four, ctrl = true), onClick = onTabelle)
                if (onQuellen != null) Item(stringResource(Res.string.desk_sources_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Five, ctrl = true), onClick = onQuellen)
                if (onOrte != null) Item(stringResource(Res.string.desk_places_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Six, ctrl = true), onClick = onOrte)
                if (onAufgaben != null) Item(stringResource(Res.string.desk_tasks_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Seven, ctrl = true), onClick = onAufgaben)
                if (onAenderungen != null) Item(stringResource(Res.string.desk_changes_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Eight, ctrl = true), onClick = onAenderungen)
                if (onArchiv != null) Item(stringResource(Res.string.desk_archive_window), enabled = state.tree != null, shortcut = KeyShortcut(Key.Nine, ctrl = true), onClick = onArchiv)
                Separator()
                // Die vier Einstellungen wirken nur in bestimmten Aufbauten; anderswo sind sie grau (die Familienansicht hat eigene Generationen)
                Menu(pluralStringResource(Res.plurals.tree_generations_n, state.ancestorGenerations, state.ancestorGenerations), enabled = layout == DeskLayout.Navigator || layout == DeskLayout.TreeCentre) {
                    (2..7).forEach { n ->
                        CheckboxItem(pluralStringResource(Res.plurals.tree_generations_n, n, n), checked = state.ancestorGenerations == n, onCheckedChange = { viewModel.setAncestorGenerations(n) })
                    }
                }
                Menu(stringResource(Res.string.tree_descendants_head), enabled = layout == DeskLayout.TreeCentre) {
                    (0..4).forEach { n ->
                        CheckboxItem(if (n == 0) stringResource(Res.string.tree_descendants_none) else pluralStringResource(Res.plurals.tree_generations_n, n, n),
                            checked = state.descendantRows == n, onCheckedChange = { viewModel.setDescendantRows(n) })
                    }
                }
                CheckboxItem(stringResource(Res.string.desk_color_coding), checked = farbkodierung, enabled = state.home != null && layout == DeskLayout.Navigator, onCheckedChange = onFarbkodierung)
                CheckboxItem(stringResource(Res.string.tree_show_siblings), checked = state.showSiblings, enabled = layout == DeskLayout.TreeCentre, onCheckedChange = viewModel::setShowSiblings)
                CheckboxItem(stringResource(Res.string.tree_show_cousins), checked = state.showCousins && state.showSiblings, enabled = state.showSiblings && layout == DeskLayout.TreeCentre, onCheckedChange = viewModel::setShowCousins)
                CheckboxItem(stringResource(Res.string.tree_show_cousin_spouses), checked = state.showCousinSpouses && state.showCousins && state.showSiblings, enabled = state.showSiblings && state.showCousins && layout == DeskLayout.TreeCentre, onCheckedChange = viewModel::setShowCousinSpouses)
                CheckboxItem(stringResource(Res.string.desk_tree_anniversaries), checked = BaumFesteWahl.an.value, enabled = layout == DeskLayout.TreeCentre, onCheckedChange = BaumFesteWahl::setzen)
            }
            // Werkzeuge fuer den ganzen Stammbaum, dazu reine Rechnung auf diesem PC (auch ohne Stammbaum nutzbar)
            Menu(stringResource(Res.string.desk_menu_extras)) {
                if (main) {
                    Item(stringResource(Res.string.desk_check_window) + " …", enabled = state.tree != null, shortcut = KeyShortcut(Key.P, ctrl = true, shift = true), onClick = onPruefung)
                    onZusammenfuehren?.let { Item(stringResource(Res.string.desk_merge_menu), enabled = state.tree != null, onClick = it) }
                    onOrteBereinigen?.let { Item(stringResource(Res.string.pruef_places_cleanup), enabled = state.tree != null, onClick = it) }
                    Separator()
                }
                Item(stringResource(Res.string.desk_tool_date), onClick = onDatumsrechner)
                Item(stringResource(Res.string.desk_tool_church), onClick = onKirchenjahr)
                Item(stringResource(Res.string.desk_tool_gedcom_check), onClick = onGedcomPruefen)
            }
            Menu(stringResource(Res.string.desk_menu_help)) {
                Item(stringResource(Res.string.desk_help), shortcut = KeyShortcut(Key.F1), onClick = onHilfe)
                Separator()
                // Impressum, Datenschutzerklaerung des Betreibers (ab Stufe 70); beim Stammbaum auf diesem PC gibt es keinen Betreiber
                val rechtsseiten = if (de.bgghome.webtrees.nativ.lokal.LokalBetrieb.istLokal(viewModel.client.baseUrl)) emptyList() else state.info.rechtsseiten()
                if (rechtsseiten.isNotEmpty()) {
                    rechtsseiten.forEach { seite -> Item(stringResource(Res.string.legal_operator_item, seite.title), onClick = { openBrowser(seite.url) }) }
                    Separator()
                }
                CheckboxItem(stringResource(Res.string.desk_update_check), checked = UpdatePruefung.aktiv.value, onCheckedChange = { UpdatePruefung.setzen(it) })
                Item(stringResource(Res.string.desk_update_now), onClick = onUpdate)
                Separator()
                Item(stringResource(Res.string.desk_about, LocalAppName.current), onClick = onAbout)
            }
        }
    }
}

/** Senkrechter Trennstrich, an dem sich die Breite der Seitenleiste ziehen laesst; [onEnde] speichert die Wahl. */
