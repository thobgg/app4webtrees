package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.tree.BaumFeste
import de.bgghome.webtrees.nativ.ui.tree.FamilyTreeView
import de.bgghome.webtrees.nativ.ui.tree.TreeLayout

/**
 * Bereich "Baum", der Hauptbildschirm: Kopfzeile, Suchfeld, der Baum selbst - und je nach Breite das Profil
 * daneben (Tablet) oder, nach einem Tipp auf eine Karte, als eigene Seite (Handy).
 */
@Composable
fun TreeSection(state: UiState, viewModel: AppViewModel, wide: Boolean, openWeb: (String) -> Unit) {
    val detail = state.detail
    // Zoom und Versatz des Baums ueberleben hier die Profilseite, die ihn am Handy ersetzt (Issue 35).
    val ansicht = remember { de.bgghome.webtrees.nativ.ui.tree.BaumAnsicht() }

    // Handy: das Profil ist eine eigene Seite; bis die Daten der angetippten Person da sind, ein Ladekreis.
    if (!wide && state.profileOpen) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                    }
                    Text(stringResource(Res.string.action_profile), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (detail != null && detail.person.xref == state.selected) {
                ProfilePanel(state, detail, viewModel, openWeb, onClose = null)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        return
    }

    // Handy im Querformat: wenig Hoehe - dann keine eigene Zeile fuer "Person finden", stattdessen eine Lupe in der Kopfzeile
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val niedrig = maxHeight < 480.dp
    Column(Modifier.fillMaxSize()) {
        if (!state.treeFullscreen) {
            TreeTitleBar(state, viewModel, openWeb) {
                if (niedrig) IconButton(onClick = { viewModel.setSection(Section.Search) }) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(Res.string.tree_find))
                }
                // Issue 32: zurueck zur vorigen Mittelperson (wie die Zurueck-Taste) und zur Startperson
                if (state.rootHistory.isNotEmpty()) IconButton(onClick = { viewModel.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                }
                val home = state.home
                if (home != null && home != state.root) IconButton(onClick = { viewModel.setRoot(home) }) {
                    Icon(Icons.Default.Person, contentDescription = stringResource(Res.string.tree_home))
                }
                GenerationsChip(state, viewModel, kurz = !wide)
                TreeSettings(state, viewModel)
            }
            if (!niedrig) {
                FindPersonField { viewModel.setSection(Section.Search) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        Row(Modifier.fillMaxSize()) {
            // Tablet: Profil dauerhaft links neben dem Baum
            if (wide && !state.treeFullscreen && state.selected != null) {
                Box(Modifier.width(400.dp).fillMaxHeight()) {
                    if (detail != null) {
                        ProfilePanel(state, detail, viewModel, openWeb, onClose = viewModel::closePanel)
                    } else {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(Modifier.weight(1f).fillMaxHeight()) {
                TreeCanvas(state, viewModel, wide, ansicht, niedrig)
            }
        }
    }
    }
}

/** "Person finden ..." - sieht aus wie ein Suchfeld, fuehrt aber in den Bereich Suche. */
@Composable
private fun FindPersonField(onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.tree_find), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TreeCanvas(state: UiState, viewModel: AppViewModel, wide: Boolean, ansicht: de.bgghome.webtrees.nativ.ui.tree.BaumAnsicht, niedrig: Boolean = false) {
    val pedigree = state.pedigree
    val descendants = state.descendants
    val canEdit = state.tree?.canEdit == true

    // Nach jedem Wechsel der Mittelperson und nach jedem Schreiben sind die Daten geleert -> neu laden.
    LaunchedEffect(state.root, pedigree == null || descendants == null) {
        if (state.root != null && (pedigree == null || descendants == null)) viewModel.loadChart()
    }

    val siblings = if (state.showSiblings) state.siblings.orEmpty() else emptyMap()
    val cousins = state.showSiblings && state.showCousins
    val cousinSpouses = cousins && state.showCousinSpouses
    val layout = remember(pedigree, descendants, canEdit, siblings, cousins, cousinSpouses) {
        if (pedigree != null && descendants != null) TreeLayout.build(pedigree, descendants.tree, canEdit, siblings, cousins, cousinSpouses) else null
    }

    FamilyTreeView(
        layout = layout,
        selected = state.selected,
        fullscreen = state.treeFullscreen,
        initialScale = if (wide) 1f else 0.8f,
        // Plus/Minus nur, wo Platz ist und eher mit Maus oder Stift gearbeitet wird - am Handy quer zoomen zwei Finger
        compact = !wide || niedrig,
        onToggleFullscreen = { viewModel.setTreeFullscreen(!state.treeFullscreen) },
        onPerson = { viewModel.openPerson(it.xref, wide) },
        onPlus = { viewModel.requestAddRelative(it.xref) },
        onExpand = viewModel::expandAncestors,
        onExpandDown = viewModel::expandDescendants,
        onCollapse = viewModel::collapseDescendants,
        // Langer Druck haengt den Baum um - am Handy der kurze Weg zu den Ahnen eines Partners, ohne Umweg ueber das Profil.
        onMakeRoot = { viewModel.setRoot(it.xref) },
        ansicht = ansicht,
        feste = remember(state.anniversaries) { BaumFeste.aus(state.anniversaries) },
    )
}

/** Wie viele Ahnen-Generationen der Baum zeigt (2 bis 6). */
@Composable
internal fun GenerationsChip(state: UiState, viewModel: AppViewModel, kurz: Boolean = false) {
    var open by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { open = true }) {
            // Einzeilig: bei Platzmangel (wtWin mit 125 % Skalierung) brach der Text sonst nach jedem Buchstaben um
            // und machte die Symbolleiste ein Drittel des Fensters hoch. Am Handy nur die Zahl: mit Zurueck-Pfeil und
            // "Zu mir" in der Leiste blieb dem Baumnamen sonst nur ein schmaler Streifen.
            Text(if (kurz) state.ancestorGenerations.toString() else pluralStringResource(Res.plurals.tree_generations_n, state.ancestorGenerations, state.ancestorGenerations), maxLines = 1, softWrap = false)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(stringResource(Res.string.tree_ancestors_head), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (2..6).forEach { n ->
                DropdownMenuItem(
                    text = { Text(pluralStringResource(Res.plurals.tree_generations_n, n, n)) },
                    leadingIcon = { RadioButton(selected = state.ancestorGenerations == n, onClick = null) },
                    onClick = { open = false; viewModel.setAncestorGenerations(n) },
                )
            }
            HorizontalDivider()
            Text(stringResource(Res.string.tree_descendants_head), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (0..4).forEach { n ->
                DropdownMenuItem(
                    text = { Text(if (n == 0) stringResource(Res.string.tree_descendants_none) else pluralStringResource(Res.plurals.tree_generations_n, n, n)) },
                    leadingIcon = { RadioButton(selected = state.descendantRows == n, onClick = null) },
                    onClick = { open = false; viewModel.setDescendantRows(n) },
                )
            }
        }
    }
}

/** Zahnrad: Einstellungen der Baumansicht als kurzes Einstellungsblatt. */
@Composable
internal fun TreeSettings(state: UiState, viewModel: AppViewModel) {
    var open by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.Settings, contentDescription = stringResource(Res.string.tree_settings)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.tree_show_siblings)) },
                leadingIcon = { Checkbox(checked = state.showSiblings, onCheckedChange = null) },
                onClick = { open = false; viewModel.setShowSiblings(!state.showSiblings) },
            )
            // Cousins gibt es nur mit Geschwistern - sie haengen unter den Geschwistern der Eltern
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.tree_show_cousins)) },
                leadingIcon = { Checkbox(checked = state.showCousins && state.showSiblings, onCheckedChange = null, enabled = state.showSiblings) },
                enabled = state.showSiblings,
                onClick = { open = false; viewModel.setShowCousins(!state.showCousins) },
            )
            // Partner der Cousins nur, wenn die Cousins selbst gezeigt werden (Issue 33)
            val cousinsShown = state.showSiblings && state.showCousins
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.tree_show_cousin_spouses)) },
                leadingIcon = { Checkbox(checked = state.showCousinSpouses && cousinsShown, onCheckedChange = null, enabled = cousinsShown) },
                enabled = cousinsShown,
                onClick = { open = false; viewModel.setShowCousinSpouses(!state.showCousinSpouses) },
            )
        }
    }
}
