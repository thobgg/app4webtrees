@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import de.bgghome.webtrees.nativ.Texte
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import org.jetbrains.compose.resources.stringResource

/*
 * Die Symbolleiste des Hauptfensters; was nicht mehr hineinpasst, wandert in das Menue "Mehr".
 */

/** Ein Eintrag der Symbolleiste: Knopf (mit oder ohne Aufklappmenue) oder Trennstrich. */
private sealed interface LeistenEintrag

private object Trenner : LeistenEintrag

private class Knopf(
    val icon: ImageVector, val label: String,
    /** Farbiges Symbol aus src/bilder/symbole (ohne .png); null: das einfarbige [icon]. */
    val symbol: String? = null,
    val enabled: Boolean = true, val active: Boolean = false,
    val menu: (@Composable (close: () -> Unit) -> Unit)? = null, val onClick: () -> Unit = {},
) : LeistenEintrag

// Breiten in dp, wie ToolItem und ToolSeparator sie zeichnen - die Leiste rechnet damit vor dem Zeichnen.
private const val KNOPF_TEXT = 62f

private const val KNOPF_SYMBOL = 42f

private const val TRENNER = 9f

/** Was bei wenig Platz zuerst in "Mehr" wandert: das Seltenste vorn. Was hier nicht steht, bleibt am laengsten sichtbar. */
private val UEBERLAUF_RANG = listOf("webtrees", "aenderungen", "aufgaben", "merkliste", "verlauf", "startperson", "quellen", "orte", "pruefung", "archiv", "tafel", "liste", "vor")

/*
 * Symbolleiste, die Platzmangel vertraegt (unter Windows mit 125 % Skalierung reichte die Breite nicht): passt sie mit Texten nicht, zeigt sie nur Symbole (Name beim Ueberfahren); passt sie
 * auch so nicht, wandert der Rest in das Menue "Mehr" am rechten Ende. Die Texte lassen sich unter Ansicht
 * ganz abschalten. Generationen und Zoom stehen im Navigator selbst.
 */
@Composable
internal fun ClassicToolbar(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onGoTo: () -> Unit, onSheet: () -> Unit,
    nav: DeskNav, onDrucken: (() -> Unit)?, symboltexte: Boolean,
    onMerkliste: () -> Unit, onListe: ((ListenArt) -> Unit)?, onTabelle: () -> Unit, onTafel: ((TafelArt) -> Unit)?, onPruefung: (() -> Unit)?,
    onQuellen: (() -> Unit)? = null,
    onOrte: (() -> Unit)? = null,
    layout: DeskLayout = DeskLayout.Navigator,
    onAufgaben: (() -> Unit)? = null,
    onAenderungen: (() -> Unit)? = null,
    onArchiv: (() -> Unit)? = null,
) {
    val canEdit = state.tree?.canEdit == true
    val manager = state.tree?.role == "manager"
    val t = state.tree?.name.orEmpty()
    fun web(route: String) = runCatching { viewModel.client.url(route, emptyMap()).toString() }.getOrNull()?.let(openWeb)
    val eintraege: List<LeistenEintrag> = buildList {
        add(Knopf(Icons.Default.Search, stringResource(Res.string.desk_search_window), "suchen", onClick = onGoTo))
        add(Knopf(Icons.Default.Edit, stringResource(Res.string.desk_sheet), "blatt", enabled = state.root != null, onClick = onSheet))
        add(Knopf(Icons.Default.Add, stringResource(Res.string.desk_tb_add_relative), "verwandte", enabled = canEdit && state.root != null) { state.root?.let(viewModel::requestAddRelative) })
        if (viewModel.bookmarksSupported) add(Knopf(Icons.Default.Star, stringResource(Res.string.desk_bookmarks), "merkliste", onClick = onMerkliste))
        add(Trenner)
        add(Knopf(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.action_back), "zurueck", enabled = nav.kannZurueck, onClick = nav.zurueck))
        add(Knopf(Icons.AutoMirrored.Filled.ArrowForward, stringResource(Res.string.desk_forward), "vor", enabled = nav.kannVor, onClick = nav.vor))
        add(Knopf(Icons.Default.DateRange, stringResource(Res.string.desk_history), "verlauf", enabled = state.recent.isNotEmpty(), menu = { close ->
            state.recent.forEach { p ->
                DropdownMenuItem(text = { Text(p.name + if (p.lifespan.isNotBlank()) "  (${p.lifespan})" else "") }, onClick = { close(); viewModel.setRoot(p.xref) })
            }
        }))
        add(Knopf(Icons.Default.Person, stringResource(Res.string.home_start_person), "startperson", enabled = state.home != null) { state.home?.let(viewModel::setRoot) })
        add(Trenner)
        // Ohne die gedruckten Listen bleibt nur die Personentabelle: dann oeffnet der Knopf sie gleich, ohne Menue mit einem Eintrag
        if (onListe == null) add(Knopf(Icons.AutoMirrored.Filled.List, stringResource(Res.string.desk_list), "liste", enabled = state.root != null, onClick = onTabelle))
        else add(Knopf(Icons.AutoMirrored.Filled.List, stringResource(Res.string.desk_list), "liste", enabled = state.root != null, menu = { close ->
            DropdownMenuItem(text = { Text(stringResource(Res.string.desk_table_window)) }, onClick = { close(); onTabelle() })
            run {
                HorizontalDivider()
                DropdownMenuItem(text = { Text(stringResource(Res.string.desk_list_ancestors)) }, onClick = { close(); onListe(ListenArt.Ahnen) })
                DropdownMenuItem(text = { Text(stringResource(Res.string.desk_list_descendants)) }, onClick = { close(); onListe(ListenArt.Stamm) })
                DropdownMenuItem(text = { Text(stringResource(Res.string.desk_list_events)) }, onClick = { close(); onListe(ListenArt.Ereignisse) })
                DropdownMenuItem(text = { Text(stringResource(Res.string.desk_title_sheet, state.detail?.person?.name ?: "…")) }, onClick = { close(); onListe(ListenArt.Personenblatt) })
            }
        }))
        if (onTafel != null) add(Knopf(TreeIcon, stringResource(Res.string.desk_chart), "tafel", enabled = state.root != null, menu = { close ->
            DropdownMenuItem(text = { Text(stringResource(Res.string.desk_chart_ancestors_open)) }, onClick = { close(); onTafel(TafelArt.Ahnen) })
            DropdownMenuItem(text = { Text(stringResource(Res.string.desk_chart_open)) }, onClick = { close(); onTafel(TafelArt.Stamm) })
        }))
        if (onDrucken != null) add(Knopf(DruckerIcon, stringResource(Res.string.desk_print), "drucken", enabled = state.root != null, onClick = onDrucken))
        add(Trenner)
        add(Knopf(Icons.Default.Home, stringResource(Res.string.nav_home), "start", active = state.section == Section.Home) { viewModel.setSection(Section.Home) })
        add(Knopf(TreeIcon, stringResource(when (layout) { DeskLayout.Family -> Res.string.nav_family; DeskLayout.Ofb -> Res.string.desk_layout_ofb; DeskLayout.Kinship -> Res.string.desk_layout_kinship; DeskLayout.Navigator -> Res.string.desk_layout_navigator; else -> Res.string.nav_tree }), "baum",
            active = state.section == Section.Tree || state.section == Section.Search) { viewModel.setSection(Section.Tree) })
        add(Knopf(PhotoIcon, stringResource(Res.string.nav_photos), "fotos", active = state.section == Section.Photos) { viewModel.setSection(Section.Photos) })
        if (onArchiv != null) add(Knopf(de.bgghome.webtrees.nativ.ui.ArchiveIcon, stringResource(Res.string.desk_archive_window), "archiv", onClick = onArchiv))
        add(Trenner)
        // Die Plausibilitaetspruefung des Programms; "Stammbaum pruefen" von webtrees bleibt im Menue webtrees.
        if (onPruefung != null) add(Knopf(Icons.Default.Check, stringResource(Res.string.desk_check), "pruefung", enabled = state.tree != null, onClick = onPruefung))
        add(Knopf(Icons.Default.Place, stringResource(Res.string.desk_web_places), "orte", enabled = state.tree != null) { onOrte?.invoke() ?: web("/tree/$t/place-list") })
        add(Knopf(SourceIcon, stringResource(Res.string.desk_web_sources), "quellen", enabled = state.tree != null) { onQuellen?.invoke() ?: web("/tree/$t/source-list") })
        if (onAufgaben != null) add(Knopf(de.bgghome.webtrees.nativ.ui.TaskIcon, stringResource(Res.string.desk_tasks_window), "aufgaben", enabled = state.tree != null, onClick = onAufgaben))
        if (onAenderungen != null) add(Knopf(de.bgghome.webtrees.nativ.ui.HistoryIcon, stringResource(Res.string.desk_tb_changes), "aenderungen", enabled = state.tree != null, onClick = onAenderungen))
        if (Geraet.arbeitsfenster && WebtreesImBrowser.moeglich) add(Knopf(Icons.AutoMirrored.Filled.ExitToApp, "webtrees", "webtrees") { openWeb(state.detail?.person?.url ?: state.baseUrl) })
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            TreePicker(state, viewModel)
            ToolSeparator()
            // Jeder Knopf ist so breit wie seine Beschriftung (mindestens KNOPF_TEXT) - nichts wird abgeschnitten.
            val messer = rememberTextMeasurer()
            val schrift = MaterialTheme.typography.labelSmall
            val dichte = LocalDensity.current
            val textBreiten = remember(eintraege.map { (it as? Knopf)?.label }, schrift) {
                eintraege.filterIsInstance<Knopf>().associate { k -> k.label to maxOf(KNOPF_TEXT, with(dichte) { messer.measure(k.label, schrift, softWrap = false).size.width.toDp().value } + 12f) }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val platz = maxWidth.value
                fun breite(e: LeistenEintrag, text: Boolean) = if (e is Knopf) (if (text) textBreiten.getValue(e.label) else KNOPF_SYMBOL) else TRENNER
                // Die Leiste bleibt einzeilig. Reicht der Platz nicht, wandert das Seltenste zuerst in "Mehr" - so halten es die
                // Befehlsleisten von Windows und die Werkzeugleisten von GTK. Die Beschriftung bleibt, solange sie eingeschaltet ist.
                val mitText = symboltexte
                fun bereinigt(liste: List<LeistenEintrag>): List<LeistenEintrag> {
                    val aus = ArrayList<LeistenEintrag>()
                    for (e in liste) if (e is Knopf || (aus.isNotEmpty() && aus.last() !is Trenner)) aus.add(e)
                    return aus.dropLastWhile { it is Trenner }
                }
                fun summe(liste: List<LeistenEintrag>) = liste.sumOf { breite(it, mitText).toDouble() }
                val mehrBreite = if (mitText) KNOPF_TEXT else KNOPF_SYMBOL
                var sichtbar = bereinigt(eintraege)
                val weg = HashSet<Knopf>()
                while (summe(sichtbar) + (if (weg.isEmpty()) 0f else mehrBreite) > platz) {
                    val knoepfe = sichtbar.filterIsInstance<Knopf>()
                    if (knoepfe.size <= 2) break
                    // zuerst nach der Rangfolge der Seltenheit, danach von hinten
                    val naechster = UEBERLAUF_RANG.firstNotNullOfOrNull { name -> knoepfe.firstOrNull { it.symbol == name } } ?: knoepfe.last()
                    weg.add(naechster)
                    sichtbar = bereinigt(eintraege.filter { it !in weg })
                }
                val rest = eintraege.filterIsInstance<Knopf>().filter { it in weg }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    sichtbar.forEach { e ->
                        when (e) {
                            is Trenner -> ToolSeparator()
                            is Knopf -> LeistenKnopf(e, mitText, (textBreiten.getValue(e.label) - 8f).dp)
                        }
                    }
                    if (rest.isNotEmpty()) MehrKnopf(rest, mitText)
                }
            }
        }
    }
}

/** Ein Knopf der Symbolleiste, bei Bedarf mit Aufklappmenue; ohne Text zeigt er seinen Namen beim Ueberfahren. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LeistenKnopf(k: Knopf, mitText: Boolean, breite: Dp) {
    var open by remember { mutableStateOf(false) }
    val knopf = @Composable {
        Box {
            ToolItem(k.icon, k.label, enabled = k.enabled, active = k.active, mitText = mitText, breite = breite, symbol = k.symbol) { if (k.menu != null) open = true else k.onClick() }
            k.menu?.let { inhalt -> DropdownMenu(expanded = open, onDismissRequest = { open = false }) { inhalt { open = false } } }
        }
    }
    if (mitText) knopf() else TippMitInhalt(tipp = { Hinweis(k.label) }, verzug = 400) { knopf() }
}

/** "Mehr" am rechten Ende: was nicht in die Leiste passt. Knoepfe mit eigenem Menue zeigen es an derselben Stelle. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MehrKnopf(rest: List<Knopf>, mitText: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    var unter by remember { mutableStateOf<Knopf?>(null) }
    val schliessen = { open = false; unter = null }
    val label = stringResource(Res.string.desk_more)
    TippMitInhalt(tipp = { Hinweis(label) }, verzug = 400) {
        Box {
            // mit Wort, nicht nur mit drei Punkten: so ist erkennbar, dass dahinter weitere Befehle stehen
            ToolItem(Icons.Default.MoreVert, if (mitText) "$label ▾" else label, mitText = mitText, breite = (KNOPF_TEXT - 8f).dp) { open = true }
            DropdownMenu(expanded = open, onDismissRequest = schliessen) {
                val u = unter
                if (u?.menu != null) u.menu.invoke(schliessen)
                else rest.forEach { k ->
                    DropdownMenuItem(
                        text = { Text(if (k.menu != null) "${k.label}  ▸" else k.label) },
                        leadingIcon = { k.symbol?.let { Symbole.bild(it) }?.let { androidx.compose.foundation.Image(it, null, Modifier.size(20.dp)) } ?: Icon(k.icon, contentDescription = null, Modifier.size(18.dp)) },
                        enabled = k.enabled,
                        onClick = { if (k.menu != null) unter = k else { schliessen(); k.onClick() } },
                    )
                }
            }
        }
    }
}

@Composable
private fun Hinweis(text: String) {
    Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = MaterialTheme.shapes.extraSmall, shadowElevation = 2.dp) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.inverseOnSurface)
    }
}

@Composable
private fun ToolItem(icon: ImageVector, label: String, enabled: Boolean = true, active: Boolean = false, mitText: Boolean = true, breite: Dp = 54.dp, symbol: String? = null, onClick: () -> Unit) {
    // Knopf der Werkzeugleiste aus dem Bausatz: flach, beim Ueberfahren erhaben (GNOME) bzw. hinterlegt (Windows);
    // der aktive Bereich (Startseite, Baum, Fotos) bleibt sichtbar hinterlegt
    val ui = de.bgghome.webtrees.deskui.Ui.aktuell
    val form = androidx.compose.foundation.shape.RoundedCornerShape(ui.masse.eckeKlein)
    de.bgghome.webtrees.deskui.SymbolKnopf(
        label, onClick,
        Modifier.fokusRahmen().then(if (active) Modifier.background(ui.farben.akzent.copy(alpha = 0.16f), form) else Modifier),
        aktiv = enabled, innen = androidx.compose.foundation.layout.PaddingValues(4.dp),
    ) { farbe ->
        val tint = if (active && enabled) ui.farben.akzent else farbe
        Column(Modifier.width(if (mitText) breite else 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val bild = symbol?.let { Symbole.bild(it) }
            if (bild != null) androidx.compose.foundation.Image(bild, contentDescription = null, Modifier.size(32.dp), alpha = if (enabled) 1f else 0.35f,
                colorFilter = if (enabled) null else androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }))
            else Icon(icon, contentDescription = null, Modifier.size(22.dp), tint = tint)
            if (mitText) Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ToolSeparator() {
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(36.dp).background(de.bgghome.webtrees.deskui.Ui.aktuell.farben.flaecheRahmen.copy(alpha = 0.6f)))
}
