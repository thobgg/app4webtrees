package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import de.bgghome.webtrees.nativ.api.Person
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.Anniversary
import de.bgghome.webtrees.nativ.api.DateJson
import de.bgghome.webtrees.nativ.api.PendingRecord

/**
 * Bereich "Start": Begruessung, Baumkarte, eigene Person, ausstehende Aenderungen (nur Moderatoren),
 * Jahrestage der naechsten zwei Wochen und die zuletzt angesehenen Personen.
 */
@Composable
fun HomeSection(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    val user = state.info?.user
    val tree = state.tree
    var neueNachricht by remember { mutableStateOf(false) }
    // Die Nachrichtenseite liegt im Nachschlage-Stapel (nur am Handy/Tablet gesetzt)
    val oeffnen = LocalNachschlagen.current
    if (neueNachricht) NachrichtDialog(state, viewModel, NachrichtEntwurf(), onDismiss = { neueNachricht = false })

    val teile = LocalDeskTeile.current
    if (LocalDeskMode.current && teile != null) {
        DeskStart(state, viewModel, teile, onNeueNachricht = { neueNachricht = true })
        return
    }
    Column(Modifier.fillMaxSize()) {
        TreeTitleBar(state, viewModel, openWeb)

        // Am Tablet nicht ueber die ganze Breite ziehen
        // Zwei Teile: am Tablet quer nebeneinander (links Stammbaum und Nachrichten, rechts Jahrestage und Zuletzt), sonst untereinander
        val links: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            item {
                val greeting = when {
                    user?.loggedIn == true -> stringResource(Res.string.home_greeting, user.realName.ifEmpty { user.userName })
                    else -> stringResource(Res.string.home_welcome)
                }
                Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            item {
                HomeCard {
                    Text(tree?.title.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val facts = listOfNotNull(
                        tree?.individuals?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.tree_people_count, it, it) },
                        tree?.let { stringResource(Res.string.home_role, roleLabel(it.role)) },
                    )
                    Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.setSection(Section.Tree) }) { Text(stringResource(Res.string.home_open_tree)) }
                        OutlinedButton(onClick = { viewModel.setSection(Section.Search) }) { Text(stringResource(Res.string.nav_search)) }
                    }
                }
            }
            state.recent.firstOrNull { it.xref == state.home }?.let { home ->
                item {
                    HomeCard(padding = false) {
                        PersonRow(home, label = stringResource(Res.string.home_start_person), onClick = { viewModel.setRoot(home.xref) })
                    }
                }
            }
            if (state.pending.isNotEmpty()) {
                item { SectionHeading(stringResource(Res.string.home_pending, state.pending.size)) }
                item {
                    HomeCard(padding = false) {
                        state.pending.forEachIndexed { index, record ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PendingRow(record, onOpen = viewModel::setRoot, onDecide = { accept -> viewModel.moderate(record.xref, accept) })
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { viewModel.moderate(null, true) }) { Text(stringResource(Res.string.pending_accept_all)) }
                        }
                    }
                }
            }
            if (viewModel.messagesSupported) {
                // Posteingang aus webtrees' Nachrichtensystem: die drei neuesten, "Alle" oeffnet die Seite im Stapel
                val neue = viewModel.unreadMessages().size
                val gesamt = viewModel.messagesTotal
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionHeading(stringResource(Res.string.messages_title) + if (gesamt > 0) " ($gesamt)" else "") }
                        if (neue > 0) Text(stringResource(Res.string.messages_new_count, neue), Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
                item {
                    HomeCard(padding = false) {
                        if (state.messages.isEmpty()) {
                            Text(stringResource(Res.string.messages_none), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        state.messages.take(3).forEachIndexed { index, m ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            NachrichtZeile(m, neu = m.id > state.messagesSeen) { oeffnen?.invoke(Nachschlag.Nachrichten) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                            TextButton(onClick = { neueNachricht = true }) { Text(stringResource(Res.string.messages_new)) }
                            if (oeffnen != null) TextButton(onClick = { oeffnen(Nachschlag.Nachrichten) }) { Text(stringResource(Res.string.messages_all)) }
                        }
                    }
                }
            }
        }
        val rechts: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (viewModel.anniversariesSupported) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionHeading(stringResource(Res.string.home_anniversaries)) }
                        Row(Modifier.padding(top = 8.dp).clickable { viewModel.setAnniversaryLivingOnly(!state.anniversaryLivingOnly) },
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(state.anniversaryLivingOnly, { viewModel.setAnniversaryLivingOnly(it) })
                            Text(stringResource(Res.string.anniv_living_only), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                val jahrestage = if (state.anniversaryLivingOnly) state.anniversaries.filter { it.vonLebenden() } else state.anniversaries
                item {
                    HomeCard(padding = jahrestage.isEmpty()) {
                        if (jahrestage.isEmpty()) {
                            Text(stringResource(Res.string.anniv_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        jahrestage.take(8).forEachIndexed { index, anniversary ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AnniversaryRow(anniversary, onOpen = viewModel::setRoot)
                        }
                    }
                }
            }
            item { SectionHeading(stringResource(Res.string.home_recent)) }
            if (state.recent.isEmpty()) {
                item { Text(stringResource(Res.string.home_recent_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                item {
                    HomeCard(padding = false) {
                        state.recent.forEachIndexed { index, person ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PersonRow(person, onClick = { viewModel.setRoot(person.xref) })
                        }
                    }
                }
            }
        }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= 900.dp) {
                Row(Modifier.fillMaxSize().widthIn(max = 1400.dp)) {
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = links)
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = rechts)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { links(); rechts() }
            }
        }
    }
}

/** Abschnittstitel in gesperrten Grossbuchstaben. */
@Composable
fun SectionHeading(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
    )
}

/** Ein Datensatz, dessen Aenderungen auf Freigabe warten - mit Annehmen/Verwerfen. */
@Composable
private fun PendingRow(record: PendingRecord, onOpen: (String) -> Unit, onDecide: (Boolean) -> Unit) {
    val kind = stringResource(
        when (record.kind) {
            "new" -> Res.string.pending_new
            "deleted" -> Res.string.pending_deleted
            else -> Res.string.pending_changed
        }
    )

    ListItem(
        overlineContent = { Text(listOf(kind, record.users.joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · ")) },
        headlineContent = { Text(record.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        // Knoepfe unter dem Namen: am Handy bliebe neben ihnen kein Platz fuer den Namen.
        supportingContent = {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = { onDecide(false) }) { Text(stringResource(Res.string.pending_reject)) }
                Button(onClick = { onDecide(true) }) { Text(stringResource(Res.string.pending_accept)) }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        // Personen lassen sich vor der Entscheidung ansehen
        modifier = if (record.type == "INDI" && record.kind != "deleted") Modifier.clickable { onOpen(record.xref) } else Modifier,
    )
}

@Composable
private fun AnniversaryRow(anniversary: Anniversary, onOpen: (String) -> Unit) {
    val whoToOpen = anniversary.person ?: anniversary.couple.firstOrNull()
    val whenText = when (anniversary.inDays) {
        0 -> stringResource(Res.string.anniv_today)
        1 -> stringResource(Res.string.anniv_tomorrow)
        else -> pluralStringResource(Res.plurals.anniv_in_days, anniversary.inDays, anniversary.inDays)
    }
    val whenColor = if (anniversary.inDays == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    ListItem(
        leadingContent = whoToOpen?.let { { Avatar(it, 44.dp) } },
        overlineContent = { Text(whenText, color = whenColor) },
        headlineContent = { Text(anniversary.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val zeile = pluralStringResource(Res.plurals.anniv_line, anniversary.years, anniversary.label, anniversary.years)
            val kalender = anniversary.date?.let { kalenderName(it.calendar) }
            val original = anniversary.date?.text.orEmpty()
            if (kalender != null && original.isNotBlank()) {
                Column {
                    Text(zeile)
                    Text(stringResource(Res.string.calendar_date_line, original, kalender), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else Text(zeile)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (whoToOpen != null && !whoToOpen.isPrivate) Modifier.clickable { onOpen(whoToOpen.xref) } else Modifier,
    )
}

/** Weisse Karte mit Haarlinie auf dem hellgrauen Grund der Startseite. */
@Composable
private fun HomeCard(padding: Boolean = true, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Column(if (padding) Modifier.padding(16.dp) else Modifier) { content() }
    }
}

/** Name des Kalenders, wenn er vom gregorianischen abweicht; sonst null (auch bei älteren Servern ohne Angabe). */
@Composable
internal fun kalenderName(calendar: String): String? = when (calendar) {
    "julian" -> stringResource(Res.string.calendar_julian)
    "jewish" -> stringResource(Res.string.calendar_jewish)
    "french" -> stringResource(Res.string.calendar_french)
    "hijri" -> stringResource(Res.string.calendar_hijri)
    "jalali" -> stringResource(Res.string.calendar_jalali)
    "roman" -> stringResource(Res.string.calendar_roman)
    else -> null
}

/** Datumstext; liegt das Datum in einem anderen als dem gregorianischen Kalender, steht dessen Name dahinter. */
@Composable
internal fun datumMitKalender(datum: DateJson): String? {
    val text = datum.text.takeIf { it.isNotBlank() } ?: return null
    val kalender = kalenderName(datum.calendar) ?: return text
    return stringResource(Res.string.calendar_date_line, text, kalender)
}


// ─── Startseite am PC ─────────────────────────────────────────────────

/**
 * Startseite am PC: zwei Spalten mit Karten in der Art der Personenkarte - links Stammbaum, Startperson, offene
 * Aenderungen, Nachrichten und zuletzt Angesehene, rechts die Jahrestage. Dichte Zeilen statt Handy-Listen.
 */
@Composable
private fun DeskStart(state: UiState, viewModel: AppViewModel, teile: DeskTeile, onNeueNachricht: () -> Unit) {
    val user = state.info?.user
    val tree = state.tree
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(treeColors.canvas ?: colors.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (user?.loggedIn == true) stringResource(Res.string.home_greeting, user.realName.ifEmpty { user.userName }) else stringResource(Res.string.home_welcome),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                DeskKarte(tree?.title.orEmpty(), "baum", teile) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val facts = listOfNotNull(
                            tree?.individuals?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.tree_people_count, it, it) },
                            tree?.let { stringResource(Res.string.home_role, roleLabel(it.role)) },
                        )
                        Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            teile.Knopf(stringResource(Res.string.home_open_tree), { viewModel.setSection(Section.Tree) }, true, "baum")
                            teile.Knopf(stringResource(Res.string.nav_search), { viewModel.setSection(Section.Search) }, true, "suchen")
                        }
                    }
                }
                state.recent.firstOrNull { it.xref == state.home }?.let { home ->
                    DeskKarte(stringResource(Res.string.home_start_person), "startperson", teile) { DeskPersonZeile(home, 0) { viewModel.setRoot(home.xref) } }
                }
                if (state.pending.isNotEmpty()) DeskKarte(stringResource(Res.string.home_pending, state.pending.size), "aenderungen", teile) {
                    state.pending.forEachIndexed { index, record ->
                        if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                        PendingRow(record, onOpen = viewModel::setRoot, onDecide = { accept -> viewModel.moderate(record.xref, accept) })
                    }
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                        teile.Knopf(stringResource(Res.string.pending_accept_all), { viewModel.moderate(null, true) }, true, null)
                    }
                }
                if (viewModel.messagesSupported) {
                    val neue = viewModel.unreadMessages().size
                    val gesamt = viewModel.messagesTotal
                    val oeffnen = LocalNachschlagen.current
                    DeskKarte(stringResource(Res.string.messages_title) + (if (gesamt > 0) " ($gesamt)" else "") + (if (neue > 0) "  ·  " + stringResource(Res.string.messages_new_count, neue) else ""), "notiz", teile) {
                        if (state.messages.isEmpty()) Text(stringResource(Res.string.messages_none), Modifier.padding(12.dp), color = colors.onSurfaceVariant)
                        state.messages.take(3).forEachIndexed { index, m ->
                            if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                            NachrichtZeile(m, neu = m.id > state.messagesSeen) { oeffnen?.invoke(Nachschlag.Nachrichten) }
                        }
                        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            teile.Knopf(stringResource(Res.string.messages_new), onNeueNachricht, true, null)
                            if (oeffnen != null) teile.Knopf(stringResource(Res.string.messages_all), { oeffnen(Nachschlag.Nachrichten) }, true, null)
                        }
                    }
                }
                DeskKarte(stringResource(Res.string.home_recent), "uhr", teile) {
                    if (state.recent.isEmpty()) Text(stringResource(Res.string.home_recent_empty), Modifier.padding(12.dp), color = colors.onSurfaceVariant)
                    state.recent.forEachIndexed { index, person -> DeskPersonZeile(person, index) { viewModel.setRoot(person.xref) } }
                }
                // Faellige Aufgaben (ab API-Stufe 30): die naechsten zehn; ein Klick zeigt die Person
                if (viewModel.tasksSupported && tree != null) {
                    val aufgaben by androidx.compose.runtime.produceState<List<de.bgghome.webtrees.nativ.api.TaskJson>?>(null, tree.name) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { viewModel.client.tasks(tree.name, true).tasks }.getOrNull() }
                    }
                    aufgaben?.takeIf { it.isNotEmpty() }?.let { liste ->
                        DeskKarte(stringResource(Res.string.desk_tasks_window) + " (${liste.size})", "aufgaben", teile) {
                            liste.take(10).forEachIndexed { index, a ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 28.dp).background(if (index % 2 == 1) colors.primary.copy(alpha = 0.06f) else Color.Transparent)
                                        .then(if (a.recordType == "INDI") Modifier.clickable { viewModel.setRoot(a.record) } else Modifier).padding(horizontal = 10.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(a.text.ifBlank { a.description.orEmpty() }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(listOf(a.name, a.date?.text.orEmpty()).filter(String::isNotBlank).joinToString(" · "), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            if (viewModel.anniversariesSupported) Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                val jahrestage = if (state.anniversaryLivingOnly) state.anniversaries.filter { it.vonLebenden() } else state.anniversaries
                DeskKarte(stringResource(Res.string.home_anniversaries), "verlauf", teile, rechts = {
                    Row(Modifier.clickable { viewModel.setAnniversaryLivingOnly(!state.anniversaryLivingOnly) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(state.anniversaryLivingOnly, { viewModel.setAnniversaryLivingOnly(it) }, Modifier.size(28.dp))
                        Text(stringResource(Res.string.anniv_living_only), style = MaterialTheme.typography.bodyMedium)
                    }
                }) {
                    if (jahrestage.isEmpty()) Text(stringResource(Res.string.anniv_none), Modifier.padding(12.dp), color = colors.onSurfaceVariant)
                    jahrestage.take(20).forEachIndexed { index, a -> DeskJahrestagZeile(a, index, viewModel::setRoot) }
                }
            }
        }
    }
}

/** Karte der Startseite am PC: Kopf mit Symbol und Titel in hellem Akzentverlauf, darunter der Inhalt auf Weiss; gerundet, mit Schatten. */
@Composable
private fun DeskKarte(titel: String, symbol: String, teile: DeskTeile, rechts: (@Composable () -> Unit)? = null, inhalt: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val form = RoundedCornerShape(6.dp)
    val hell = if (colors.background.luminance() < 0.5f) Color.Black else Color.White
    Column(Modifier.fillMaxWidth().shadow(4.dp, form).background(colors.surface, form).border(1.dp, colors.primary.copy(alpha = 0.55f), form).clip(form)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 36.dp)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.lerp(colors.primary, hell, 0.82f), 1f to androidx.compose.ui.graphics.lerp(colors.primary, hell, 0.62f)))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            teile.Symbol(symbol, 24)
            Text(titel, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            rechts?.invoke()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.primary.copy(alpha = 0.55f)))
        inhalt()
    }
}

/** Dichte Personenzeile am PC: Punkt in der Geschlechtsfarbe, Name, rechts die Lebensjahre; gestreift. */
@Composable
private fun DeskPersonZeile(person: Person, nummer: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val baum = treeColors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp).background(if (nummer % 2 == 1) colors.primary.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(enabled = !person.isPrivate, onClick = onClick).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(baum.fillForSex(person.sex) ?: baum.forSex(person.sex), CircleShape).border(1.dp, baum.forSex(person.sex), CircleShape))
        Spacer(Modifier.width(8.dp))
        if (!person.isPrivate && person.name.isNotEmpty()) NameZeile(person, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        else Text(stringResource(if (person.isPrivate) Res.string.person_private else Res.string.person_no_name),
            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (person.lifespan.isNotBlank()) Text(person.lifespan, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

/** Dichte Jahrestagszeile am PC: wann (heute hervorgehoben), wer, was und vor wie vielen Jahren. */
@Composable
private fun DeskJahrestagZeile(a: Anniversary, nummer: Int, onOpen: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val baum = treeColors
    val wer = a.person ?: a.couple.firstOrNull()
    val wann = when (a.inDays) { 0 -> stringResource(Res.string.anniv_today); 1 -> stringResource(Res.string.anniv_tomorrow); else -> pluralStringResource(Res.plurals.anniv_in_days, a.inDays, a.inDays) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp).background(if (nummer % 2 == 1) colors.primary.copy(alpha = 0.06f) else Color.Transparent)
            .then(if (wer != null && !wer.isPrivate) Modifier.clickable { onOpen(wer.xref) } else Modifier).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(wann, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (a.inDays == 0) colors.primary else colors.onSurfaceVariant, fontWeight = if (a.inDays == 0) FontWeight.Bold else FontWeight.Normal)
        if (wer != null) Box(Modifier.size(10.dp).background(baum.fillForSex(wer.sex) ?: baum.forSex(wer.sex), CircleShape).border(1.dp, baum.forSex(wer.sex), CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(a.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(pluralStringResource(Res.plurals.anniv_line, a.years, a.label, a.years), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
}
