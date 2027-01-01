package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import de.bgghome.webtrees.nativ.data.vornamen
import de.bgghome.webtrees.nativ.data.Namensfassungen
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.Person

// Bausteine, die mehrere Bereiche teilen: die Kopfzeile mit dem Baumnamen und die Personenzeile.

/** Kopfzeile: Baumname mit Wechsel-Pfeil und Personenzahl. Rechts das Drei-Punkte-Menue. */
@Composable
fun TreeTitleBar(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, trailing: @Composable () -> Unit = {}) {
    // Am Desktop uebernehmen Menueleiste, Arbeitsbereiche und Statuszeile diese Aufgaben.
    if (LocalDeskMode.current) return
    val tree = state.tree
    val trees = state.info?.trees.orEmpty()
    val canSwitch = trees.size > 1
    // Baumwechsel als Aufklappliste direkt unter dem Namen - keine eigene Seite, kein Weg, der nicht zurueckfuehrt
    var pickerOpen by remember { mutableStateOf(false) }
    val flach = LocalFlach.current

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = if (flach) 0.dp else 6.dp, bottom = if (flach) 0.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Column(if (canSwitch) Modifier.clickable { pickerOpen = true } else Modifier) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tree?.title.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        if (canSwitch) Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(Res.string.menu_switch_tree))
                        // Wenig Hoehe: die Personenzahl kleiner rechts neben dem Namen statt in einer zweiten Zeile
                        if (flach && (tree?.individuals ?: 0) > 0) Text(
                            pluralStringResource(Res.plurals.tree_people_count, tree!!.individuals, tree!!.individuals), Modifier.padding(start = 10.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
                        )
                    }
                    if (!flach && (tree?.individuals ?: 0) > 0) {
                        Text(
                            pluralStringResource(Res.plurals.tree_people_count, tree!!.individuals, tree!!.individuals),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }) {
                    trees.forEach { candidate ->
                        val current = candidate.name == tree?.name
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(candidate.title, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal)
                                    Text(roleLabel(candidate.role), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            leadingIcon = if (current) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                            onClick = { pickerOpen = false; if (!current) viewModel.chooseTree(candidate) },
                        )
                    }
                }
            }
            trailing()
            MainMenu(state, viewModel, openWeb)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * Name fuer Listen, die nach Nachnamen sortiert sind (die Personenliste des Servers ist es): "Nachname, Vorname", der
 * Nachname fett - wie registerName am PC. Ohne getrennte Namensteile (aeltere api4webtrees) aus dem Sortiernamen
 * ("…, Anna" bei unbekanntem Nachnamen), sonst der Name wie gewohnt.
 */
fun listenName(person: Person): AnnotatedString {
    val (nach, vor) = when {
        person.surname.isNotBlank() -> person.surname.trim() to person.vornamen.trim()
        person.sortName.isNotBlank() -> person.sortName.substringBefore(',').trim() to person.sortName.substringAfter(',', "").trim()
        else -> return AnnotatedString(person.name)
    }
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(nach) }
        if (vor.isNotEmpty()) append(", $vor")
    }
}

/**
 * Der Name einer Person in einer Zeile. Reicht der Platz nicht, werden die Vornamen gekuerzt - der Familienname
 * bleibt ganz sichtbar, statt hinter vielen Vornamen abgeschnitten zu werden.
 */
@Composable
fun NameZeile(
    person: Person,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
) {
    val teile = Namensfassungen.teile(person)
    if (teile == null) {
        Text(person.name, modifier, style = style, fontWeight = fontWeight, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    Row(modifier) {
        Text(teile.vor, Modifier.weight(1f, fill = false), style = style, fontWeight = fontWeight, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        Text(" " + teile.nach, style = style, fontWeight = fontWeight, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Der Name ueber hoechstens [zeilen] Zeilen: passt er nicht ganz, werden die weiteren Vornamen zu Anfangsbuchstaben,
 * danach bleiben Rufname und Familienname - der Familienname faellt nie dem Kuerzen zum Opfer.
 */
@Composable
fun NameBlock(
    person: Person,
    zeilen: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
) {
    val fassungen = remember(person) { Namensfassungen.von(person) }
    val messer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val breite = constraints.maxWidth
        val stil = if (fontWeight != null) style.copy(fontWeight = fontWeight) else style
        val text = remember(fassungen, breite, stil, zeilen) {
            fassungen.firstOrNull { f ->
                !messer.measure(f, stil, maxLines = zeilen, constraints = androidx.compose.ui.unit.Constraints(maxWidth = breite)).hasVisualOverflow
            } ?: fassungen.lastOrNull() ?: person.name
        }
        Text(text, style = style, fontWeight = fontWeight, color = color, maxLines = zeilen, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Eine Person als Listenzeile: Portraet, Name, Lebensdaten und Geburtsort. Private Personen (webtrees zeigt sie
 * Besuchern nur als "Privat") sind nicht antippbar - es gaebe nichts zu sehen.
 */
@Composable
fun PersonRow(
    person: Person,
    selected: Boolean = false,
    label: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** In Namenslisten, die nach Nachnamen sortiert sind: "Nachname, Vorname", Nachname fett. */
    nachnameZuerst: Boolean = false,
) {
    val name = when {
        person.isPrivate -> AnnotatedString(stringResource(Res.string.person_private))
        person.name.isEmpty() -> AnnotatedString(stringResource(Res.string.person_no_name))
        nachnameZuerst -> listenName(person)
        else -> AnnotatedString(person.name)
    }
    val place = Ortsanzeige.kurz(person.birth?.place?.name, person.birth?.place?.short)
    // Name wie eingetragen (nicht "Nachname, Vorname"): bei Platzmangel die Vornamen kuerzen, nicht den Familiennamen
    val geteilt = !person.isPrivate && person.name.isNotEmpty() && !nachnameZuerst

    // Am PC eine dichte Zeile: Punkt in der Geschlechtsfarbe, Name, daneben Lebensjahre und Ort; Auswahl voll in Akzentfarbe
    if (LocalDeskTeile.current != null) {
        val colors = MaterialTheme.colorScheme
        val baum = treeColors
        val schrift = if (selected) colors.onPrimary else colors.onSurface
        val zweit = if (selected) colors.onPrimary.copy(alpha = 0.85f) else colors.onSurfaceVariant
        val angaben = if (person.isPrivate) "" else listOf(person.lifespan, place).filter { it.isNotBlank() }.joinToString(" · ")
        // In einer schmalen Spalte stehen Lebensjahre und Ort unter dem Namen - daneben verdraengten sie ihn ganz (Issue 110)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val schmal = maxWidth < 430.dp
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().heightIn(min = 28.dp).background(if (selected) colors.primary else Color.Transparent)
                .then(if (onClick != null && !person.isPrivate) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Box(Modifier.size(11.dp).background(baum.fillForSex(person.sex) ?: baum.forSex(person.sex), androidx.compose.foundation.shape.CircleShape)
                .border(1.dp, baum.forSex(person.sex), androidx.compose.foundation.shape.CircleShape))
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                if (label != null) Text(label, style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 1)
                if (geteilt) NameZeile(person, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = schrift)
                else Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = schrift, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (schmal && angaben.isNotEmpty()) Text(angaben, style = MaterialTheme.typography.bodySmall, color = zweit, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!schmal && angaben.isNotEmpty()) Text(angaben, Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.bodyMedium, color = zweit, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailing != null) { androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp)); trailing() }
        }
        }
        return
    }

    ListItem(
        leadingContent = { Avatar(person, 44.dp) },
        trailingContent = trailing,
        overlineContent = label?.let { { Text(it) } },
        headlineContent = { if (geteilt) NameZeile(person) else Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            // Vertrauliche Personen: keine Lebensjahre ("…–" waere nur ein leerer Rest) und kein Ort
            if (!person.isPrivate) Text(listOf(person.lifespan, place).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        ),
        modifier = if (onClick != null && !person.isPrivate) Modifier.clickable(onClick = onClick) else Modifier,
    )
}
