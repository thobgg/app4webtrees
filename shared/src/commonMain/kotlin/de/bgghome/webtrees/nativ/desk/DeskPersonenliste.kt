@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.draw.clip
import de.bgghome.webtrees.deskui.KopfZelle
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.filled.Clear
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.ui.input.key.key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Linke Spalte des Hauptfensters: Baumwahl, Suchfeld und die Personenliste mit Kurzinfo.
 */

/** Name des Baums; mit mehreren Baeumen eine Aufklappliste zum Wechseln. */
@Composable
internal fun TreePicker(state: UiState, viewModel: AppViewModel) {
    val trees = state.info?.trees.orEmpty()
    var open by remember { mutableStateOf(false) }
    Box {
        // Baumwahl: Symbol und, wenn es mehrere Baeume gibt, ein Rahmen mit Pfeil - man sieht, dass man hier waehlen kann
        val ui = de.bgghome.webtrees.deskui.Ui.aktuell
        val form = androidx.compose.foundation.shape.RoundedCornerShape(ui.masse.eckeKlein + 1.dp)
        Row(
            Modifier.padding(horizontal = 4.dp)
                .then(if (trees.size > 1) Modifier.clip(form).background(ui.knopf.fuer(de.bgghome.webtrees.deskui.Zustand.Normal).grund, form).border(1.dp, ui.farben.hakenRahmen.copy(alpha = 0.5f), form) else Modifier)
                .zielHoehe().clickable(enabled = trees.size > 1) { open = true }.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbole.bild("baum")?.let { androidx.compose.foundation.Image(it, null, Modifier.padding(end = 8.dp).size(30.dp)) }
            Column {
                Text(state.tree?.title.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if ((state.tree?.individuals ?: 0) > 0) {
                    Text(pluralStringResource(Res.plurals.tree_people_count, state.tree!!.individuals, state.tree!!.individuals), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (trees.size > 1) Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(Res.string.menu_switch_tree))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            trees.forEach { candidate ->
                DropdownMenuItem(
                    text = {
                        val anzahl = if (candidate.individuals > 0) "  (" + pluralStringResource(Res.plurals.tree_people_count, candidate.individuals, candidate.individuals) + ")" else ""
                        Text(candidate.title + anzahl, fontWeight = if (candidate.name == state.tree?.name) FontWeight.SemiBold else FontWeight.Normal)
                    },
                    onClick = { open = false; if (candidate.name != state.tree?.name) viewModel.chooseTree(candidate) },
                )
            }
        }
    }
}

// ── Personenliste links ──────────────────────────────────────────────

@Composable
internal fun PersonIndex(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, focus: FocusRequester, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column(Modifier.fillMaxSize()) {
            SearchField(state.query, viewModel::search, focus)
            if (state.people.isEmpty() && !state.loadingPeople) {
                Text(
                    stringResource(if (state.query.isEmpty()) Res.string.list_empty else Res.string.list_nothing_found),
                    Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
            // Spaltenkoepfe wie in allen Tabellen des Bausatzes
            de.bgghome.webtrees.deskui.TabellenKopf {
                KopfZelle(stringResource(Res.string.desk_table_col_name), 1f)
                KopfZelle(stringResource(Res.string.desk_table_col_birth), breite = INDEX_JAHR + 1.dp)
                KopfZelle(stringResource(Res.string.desk_table_col_death), breite = INDEX_JAHR + 1.dp)
            }
            val list = rememberLazyListState()
            Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = list) {
                itemsIndexed(state.people, key = { _, p -> p.xref }) { index, person ->
                    if (index >= state.people.size - 10) LaunchedEffect(state.nextPage) { viewModel.loadMore() }
                    IndexRow(person, index, selected = person.xref == state.selected, root = person.xref == state.root, viewModel, openWeb)
                }
                if (state.loadingPeople) {
                    item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) } }
                }
            }
            ListenLeiste(list)
            }
        }
    }
}

/** Suchfeld in Zeilenhoehe, wie in Arbeitsprogrammen - kein 56-dp-Feld vom Handy. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, focus: FocusRequester) {
    val colors = MaterialTheme.colorScheme
    // Eigener Textzustand: kaeme der Text verzoegert aus dem ViewModel zurueck, spraenge der Cursor an den Anfang.
    // Nur wenn der Zustand von aussen einen anderen Text bringt (Leeren), folgen wir ihm.
    var feld by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(query)) }
    LaunchedEffect(query) { if (query != feld.text) feld = androidx.compose.ui.text.input.TextFieldValue(query, androidx.compose.ui.text.TextRange(query.length)) }
    Row(
        Modifier.fillMaxWidth().padding(8.dp)
            .border(1.dp, colors.outline, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, contentDescription = null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(Res.string.tree_find), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            BasicTextField(
                value = feld, onValueChange = { feld = it; onChange(it.text) }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            Icon(Icons.Default.Clear, contentDescription = stringResource(Res.string.search_clear), Modifier.clickable { onChange("") }.padding(if (LocalFinger.current) 12.dp else 0.dp).size(if (LocalFinger.current) 20.dp else 16.dp), tint = colors.onSurfaceVariant)
        }
    }
}

private val INDEX_ZEILE = 26.dp

private val INDEX_JAHR = 66.dp

@Composable
private fun IndexRow(person: Person, nummer: Int, selected: Boolean, root: Boolean, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    // Die Liste ist nach Nachnamen sortiert: "Nachname, Vorname", Nachname fett
    val name = when {
        person.isPrivate -> androidx.compose.ui.text.AnnotatedString(stringResource(Res.string.person_private))
        person.name.isEmpty() -> androidx.compose.ui.text.AnnotatedString(stringResource(Res.string.person_no_name))
        else -> de.bgghome.webtrees.nativ.ui.listenName(person)
    }
    Kontextmenue(items = {
        personenMenue(viewModel, person.xref, person.name, person, person.isPrivate, oeffnen = viewModel::select,
            oeffnenText = Res.string.action_profile, loeschen = false)
    }) {
      // Beim Darueberfahren: Bild und Lebensdaten
      TippMitInhalt(tipp = { if (!person.isPrivate) PersonKurzinfo(person) }) {
        // Tabellenzeile: Punkt in Geschlechtsfarbe, Name, Geburts- und Sterbejahr; gestreift, Auswahl voll in Akzentfarbe
        val ui = de.bgghome.webtrees.deskui.Ui.aktuell
        val schrift = if (selected) ui.farben.aufAkzent else MaterialTheme.colorScheme.onSurface
        val baum = de.bgghome.webtrees.nativ.ui.treeColors
        val (geb, gest) = person.lifespan.split('–', '-', limit = 2).let { it.getOrElse(0) { "" }.trim() to it.getOrElse(1) { "" }.trim() }
        val linie = if (selected) ui.farben.aufAkzent.copy(alpha = 0.3f) else ui.farben.text.copy(alpha = 0.12f)
        Row(
            Modifier
                .fillMaxWidth().height(if (LocalFinger.current) de.bgghome.webtrees.deskui.FINGERZIEL else INDEX_ZEILE)
                .background(if (selected) ui.farben.akzent else if (nummer % 2 == 1) ui.farben.akzent.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface)
                .fokusRahmen()
                .clickable(enabled = !person.isPrivate) { viewModel.setRoot(person.xref) }
                .padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).background(baum.fillForSex(person.sex) ?: baum.forSex(person.sex), androidx.compose.foundation.shape.CircleShape)
                .border(1.dp, baum.forSex(person.sex), androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = schrift, fontWeight = if (root) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            listOf(geb, gest).forEach { jahr ->
                Box(Modifier.width(1.dp).fillMaxHeight().background(linie))
                Text(jahr, Modifier.width(INDEX_JAHR).padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyMedium, color = schrift, maxLines = 1, softWrap = false)
            }
        }
    }
      }
}

/** Kleine Karte fuer Tooltips: Bild, Name, Geburt, Tod, Beruf. */
@Composable
internal fun PersonKurzinfo(person: Person) {
    fun zeile(z: String, e: de.bgghome.webtrees.nativ.api.EventJson?): String? {
        val d = e?.date?.text.orEmpty(); val o = Ortsanzeige.text(e?.place?.name)
        return if (d.isBlank() && o.isBlank()) null else "$z " + listOf(d, o).filter(String::isNotBlank).joinToString(", ")
    }
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp, shape = MaterialTheme.shapes.small, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(10.dp).widthIn(max = 420.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(person, 56.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(person.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                listOfNotNull(zeile("*", person.birth ?: person.chr), zeile("†", person.death ?: person.buri), person.occupation?.takeIf { it.isNotBlank() })
                    .forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

// ── Baum in der Mitte ────────────────────────────────────────────────
