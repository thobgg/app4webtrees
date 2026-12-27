package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.background
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FactRequest
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person

/** Reiter des Profils, in dieser Reihenfolge: Ereignisse (Timeline.kt), Medien, Familie (Relatives.kt), Karte (LifeMap.kt). */
private val TABS = listOf(Res.string.tab_facts, Res.string.tab_media, Res.string.tab_family, Res.string.tab_map)

/** Welcher Dialog gerade offen ist - hoechstens einer zur Zeit. */
internal sealed interface ProfileDialog {
    data object DeletePerson : ProfileDialog
    /** Person an Mitforscher schicken (webtrees-Nachricht) oder ueber das Teilen-Menue weitergeben (Nachrichten.kt) */
    data object Share : ProfileDialog
    /** DNA-Vererbungslinien dieser Person (DnaLinien.kt, aus dem DNA-Modul) */
    data object Dna : ProfileDialog
    /** Geschlecht aendern - Stift an der Zeile Geschlecht in der Zeitleiste, Auswahl statt Textfeld */
    data object Sex : ProfileDialog
    /** Forschungsaufgabe fuer diese Person anlegen (Aufgaben.kt) */
    data object NewTask : ProfileDialog
    data class Unlink(val family: String, val person: Person) : ProfileDialog
    data object NewFact : ProfileDialog
    /** Weiteren Namen anlegen (Geburtsname, Ehename ...), ab API-Stufe 48 */
    data object NewName : ProfileDialog
    /** Verhältnis zu den Eltern dieser Familie wählen (leiblich, adoptiert, Pflegekind), ab API-Stufe 48 */
    data class Pedigree(val family: de.bgghome.webtrees.nativ.api.FamilyJson) : ProfileDialog
    /** Familien-XREF waehlen, an der das neue Ereignis haengen soll (bei mehreren Partnerschaften) */
    data object PickFamily : ProfileDialog
    data class NewFamilyFact(val family: String) : ProfileDialog
    /** record: Familien-XREF, wenn das Ereignis an einer Familie haengt, sonst null */
    data class EditFact(val fact: FactJson, val record: String?) : ProfileDialog
    data class DeleteFact(val fact: FactJson, val record: String?) : ProfileDialog
    /** Nach dem Speichern eines Todes mit Alter, wenn die Geburt fehlt: die errechnete Geburt anbieten (Issue 104) */
    data class GeburtAnbieten(val vorschlag: de.bgghome.webtrees.nativ.data.GeburtAusAlter.Vorschlag) : ProfileDialog
}

/**
 * Die errechnete Geburt zu einem eben gespeicherten Tod: nur wenn die Person weder Geburt noch datierte Taufe hat und
 * Sterbedatum und Alter eine Rechnung erlauben. [alt] ist das Ereignis vor dem Aendern (null = neu angelegt) - die Anfrage
 * nennt beim Aendern nur, was sich geaendert hat.
 */
internal fun geburtVorschlag(detail: IndividualDetail, alt: FactJson?, anfrage: de.bgghome.webtrees.nativ.api.FactRequest): de.bgghome.webtrees.nativ.data.GeburtAusAlter.Vorschlag? {
    if ((alt?.tag ?: anfrage.tag) != "DEAT") return null
    if (detail.facts.any { it.tag == "BIRT" || (it.tag in setOf("CHR", "BAPM") && (it.date?.year ?: 0) != 0) }) return null
    return de.bgghome.webtrees.nativ.data.GeburtAusAlter.vorschlag(anfrage.date ?: alt?.date?.gedcom, anfrage.age ?: alt?.age)
}

/**
 * Profil einer Person im Stil gaengiger Stammbaum-Apps: rundes Foto, Name, "Verwandtschaft | Jahre",
 * Reiter, runder Aktionsknopf. Am Tablet steht es dauerhaft links neben dem Baum, am Handy ist es eine eigene Seite.
 *
 * @param onClose null, wenn das Profil nicht geschlossen werden kann (Handy: dort fuehrt die Zurueck-Taste heraus)
 */
@Composable
fun ProfilePanel(state: UiState, detail: IndividualDetail, viewModel: AppViewModel, openWeb: (String) -> Unit, onClose: (() -> Unit)?) {
    var dialog by remember { mutableStateOf<ProfileDialog?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var startperson by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }

    val canEdit = detail.canEdit
    val canUpload = canEdit && state.tree?.canUpload == true
    val person = detail.person
    val photos = rememberPhotoSources { photo -> viewModel.uploadPhoto(photo, person.name) }
    val desk = LocalDeskMode.current

    // Was sich hinzufuegen laesst: Ereignis, Verwandte, Familienereignis, Foto - am Handy im runden Knopf, am Desktop im Kopf.
    val addMenuItems: @Composable () -> Unit = {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.action_add_event)) },
            onClick = { addMenu = false; dialog = ProfileDialog.NewFact },
        )
        if (state.info.hat(de.bgghome.webtrees.nativ.api.API_NAMES_EVENTS)) DropdownMenuItem(
            text = { Text(stringResource(Res.string.name_add)) },
            onClick = { addMenu = false; dialog = ProfileDialog.NewName },
        )
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.action_add_relative)) },
            onClick = { addMenu = false; viewModel.requestAddRelative(person.xref) },
        )
        if (viewModel.tasksSupported) DropdownMenuItem(
            text = { Text(stringResource(Res.string.desk_task_add_menu)) },
            onClick = { addMenu = false; dialog = ProfileDialog.NewTask },
        )
        if (detail.spouseFamilies.isNotEmpty()) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.action_add_family_event)) },
                onClick = {
                    addMenu = false
                    val only = detail.spouseFamilies.singleOrNull()
                    dialog = if (only != null) ProfileDialog.NewFamilyFact(only.xref) else ProfileDialog.PickFamily
                },
            )
        }
        if (canUpload) {
            if (photos.canTake) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.action_take_photo)) }, onClick = { addMenu = false; photos.take() })
            }
            DropdownMenuItem(text = { Text(stringResource(Res.string.action_pick_photo)) }, onClick = { addMenu = false; photos.pick() })
        }
    }

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.BoxWithConstraints {
            // Wenig Hoehe (Handy quer): flacher Kopf, damit die Ereignisse nicht erst am unteren Rand beginnen
            val flach = maxHeight < 480.dp
            Column(Modifier.fillMaxSize()) {
                if (state.loadingDetail || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

                // Tipp aufs Bild zeigt es gross (Issue 37); nur ohne Bild bleibt der Tipp die Fotoauswahl.
                val hauptbild = person.thumb?.let { t ->
                    detail.media.firstOrNull { it.isImage && it.thumb == t }
                        ?: detail.media.firstOrNull { it.isImage && it.highlighted }
                        ?: detail.media.firstOrNull { it.isImage }
                }
                val onShowPhoto: (() -> Unit)? = hauptbild?.let { b -> { viewModel.openMediaViewer(ViewerSource.Profile, detail.media, b, owner = person.name) } }
                if (desk) {
                    DeskProfileHeader(
                        detail, isRoot = state.root == person.xref, canEdit = canEdit, canUpload = canUpload,
                        onMakeRoot = { viewModel.setRoot(person.xref) }, onOpenWeb = person.url.takeIf { it.isNotBlank() && WebtreesImBrowser.moeglich }?.let { u -> { openWeb(u) } }, onPickPhoto = photos.pick, onShowPhoto = onShowPhoto,
                        addMenu = addMenu, onAddMenu = { addMenu = it }, addMenuItems = addMenuItems,
                        onDelete = { dialog = ProfileDialog.DeletePerson },
                    )
                } else Box(Modifier.fillMaxWidth()) {
                    ProfileHeader(
                        detail, isRoot = state.root == person.xref, canUpload = canUpload,
                        onMakeRoot = { viewModel.setRoot(person.xref) }, onOpenWeb = person.url.takeIf { it.isNotBlank() && WebtreesImBrowser.moeglich }?.let { u -> { openWeb(u) } }, onPickPhoto = photos.pick, onShowPhoto = onShowPhoto,
                        onStartperson = if (viewModel.startPersonSupported && !person.isPrivate) ({ startperson = true }) else null,
                        flach = flach,
                    )
                    if (startperson) StartpersonDialog(state, viewModel, onClose = { startperson = false }, xref = person.xref)

                    if (onClose != null) {
                        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.action_close))
                        }
                    }
                    // Teilen als eigenes Symbol (Alltag); Seltenes und Endgueltiges steckt im Drei-Punkte-Menue, Loeschen dort rot
                    val teilbar = !person.isPrivate && person.url.isNotBlank() && (viewModel.messagesSupported || rememberTeilen() != null)
                    // Selten gebraucht, darum im Menue statt als Reiter
                    val dna = viewModel.dnaSupported && !person.isPrivate
                    if (canEdit || teilbar || dna) {
                        Row(Modifier.align(Alignment.TopStart)) {
                            if (canEdit || dna) Box {
                                IconButton(onClick = { moreMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.action_menu))
                                }
                                DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                    if (dna) DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.dna_title)) },
                                        onClick = { moreMenu = false; dialog = ProfileDialog.Dna },
                                    )
                                    if (canEdit) DropdownMenuItem(
                                        text = { Text(stringResource(Res.string.action_delete_person), color = MaterialTheme.colorScheme.error) },
                                        onClick = { moreMenu = false; dialog = ProfileDialog.DeletePerson },
                                    )
                                }
                            }
                            if (teilbar) IconButton(onClick = { dialog = ProfileDialog.Share }) {
                                Icon(Icons.Default.Share, contentDescription = stringResource(Res.string.action_share))
                            }
                        }
                    }
                }

                val tab = state.detailTab.coerceIn(0, TABS.lastIndex)

                val teile = LocalDeskTeile.current
                // Am PC Karteireiter des Bausatzes
                if (desk && teile != null) {
                    val titel = TABS.mapIndexed { index, title ->
                        val label = stringResource(title)
                        if (index == 1 && detail.media.isNotEmpty()) stringResource(Res.string.tab_with_count, label, detail.media.size) else label
                    }
                    teile.Reiter(titel, tab, { viewModel.setDetailTab(it) }, Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp), listOf("daten", "fotos", "startperson", "orte"))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                } else
                // Verschiebbar: vier Reiter passen in das schmale Tablet-Panel sonst nur mit Zeilenumbruch.
                ScrollableTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface, edgePadding = 4.dp) {
                    TABS.forEachIndexed { index, title ->
                        val label = stringResource(title).let { if (desk) it else it.uppercase() }
                        val withCount = index == 1 && detail.media.isNotEmpty()
                        Tab(
                            selected = tab == index, onClick = { viewModel.setDetailTab(index) },
                            text = {
                                Text(
                                    if (withCount) stringResource(Res.string.tab_with_count, label, detail.media.size) else label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                        )
                    }
                }

                when (tab) {
                    // Medien am Ereignis: Bilder im Betrachter (blaettern durch die Bilder dieses Ereignisses), PDF im eigenen Betrachter
                    0 -> androidx.compose.runtime.CompositionLocalProvider(LocalEreignisMedienOeffnen provides { alle: List<de.bgghome.webtrees.nativ.api.MediaJson>, item: de.bgghome.webtrees.nativ.api.MediaJson ->
                        when {
                            item.isImage -> viewModel.openMediaViewer(ViewerSource.Profile, alle.filter { it.isImage }, item, owner = detail.person.name)
                            item.mime == "application/pdf" -> viewModel.openPdf(item.file, item.title, item.url)
                            item.url.isNotBlank() -> openWeb(item.url)
                        }
                    }) { Timeline(
                        detail, canEdit,
                        onEdit = { fact, record -> dialog = if (fact.tag == "SEX") ProfileDialog.Sex else ProfileDialog.EditFact(fact, record) },
                        onDelete = { fact, record -> dialog = ProfileDialog.DeleteFact(fact, record) },
                        onPerson = viewModel::select,
                    ) }
                    1 -> Column(Modifier.fillMaxSize()) {
                        // Gruppenbilder aus dem Archiv, auf denen die Person markiert ist (Sammlungen ab Stufe 5)
                        state.archive?.takeIf { it.api >= 5 && it.personenFilter }?.let {
                            state.tree?.name?.let { t -> AufGruppenbildernLeiste(detail.person.xref, t, viewModel) }
                        }
                        Box(Modifier.weight(1f)) {
                            MediaGrid(detail.media, onOpen = { item ->
                                when {
                                    item.isImage -> viewModel.openMediaViewer(ViewerSource.Profile, detail.media, item, owner = detail.person.name)
                                    item.mime == "application/pdf" -> viewModel.openPdf(item.file, item.title, item.url)
                                    item.url.isNotBlank() -> openWeb(item.url)
                                }
                            })
                        }
                    }
                    2 -> Relatives(
                        detail, canEdit, onSelect = viewModel::select,
                        onUnlink = { family, who -> dialog = ProfileDialog.Unlink(family, who) },
                        pedigrees = state.pedigrees, onPedigree = { family -> dialog = ProfileDialog.Pedigree(family) },
                    )
                    3 -> LifeMap(mapFacts(detail))
                }
            }

            // Runder Aktionsknopf: Ereignis, Verwandte, Familienereignis, Foto (am Desktop steckt das im Kopf)
            if (canEdit && !desk) {
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                    // Klein gehalten: er liegt ueber der Liste und soll moeglichst wenig verdecken.
                    SmallFloatingActionButton(
                        onClick = { addMenu = true },
                        containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.action_add))
                    }
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) { addMenuItems() }
                }
            }
        }
    }

    ProfileDialogs(dialog, state, detail, viewModel, onDismiss = { dialog = null }, onFolge = { dialog = it }, onPickFamily = { dialog = ProfileDialog.NewFamilyFact(it) }, openWeb = openWeb)
}

/** Kopf des Profils: Portraet (Tipp fuegt ein Foto hinzu), Name, "Verwandtschaft | Jahre", zwei Knoepfe. */
@Composable
private fun ProfileHeader(
    detail: IndividualDetail,
    isRoot: Boolean,
    canUpload: Boolean,
    onMakeRoot: () -> Unit,
    /** Datensatz im Browser oeffnen; null, wenn der Server keine Adresse nennt. */
    onOpenWeb: (() -> Unit)?,
    onPickPhoto: () -> Unit,
    /** Bild gross zeigen; null, wenn die Person kein Bild hat. */
    onShowPhoto: (() -> Unit)? = null,
    onStartperson: (() -> Unit)? = null,
    /** Bild klein links, Name daneben, Knoepfe in einer Zeile - fuer wenig Hoehe. */
    flach: Boolean = false,
) {
    val person = detail.person
    val relationship = detail.relationship.replaceFirstChar { it.uppercase() }
    val subtitle = when {
        relationship.isNotEmpty() && person.lifespan.isNotBlank() -> stringResource(Res.string.relation_and_years, relationship, person.lifespan)
        relationship.isNotEmpty() -> relationship
        else -> person.lifespan
    }

    // Kopf in der Farbe des Geschlechts, nach unten auslaufend - wie die Kaesten im Baum
    val kopfFarbe = treeColors.fillForSex(person.sex)
    if (flach) {
        Column(
            Modifier.fillMaxWidth()
                .then(if (kopfFarbe != null && !LocalDeskMode.current) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(kopfFarbe.copy(alpha = 0.75f), kopfFarbe.copy(alpha = 0f)))) else Modifier)
                .padding(top = 6.dp, bottom = 2.dp),
        ) {
            // links und rechts Platz fuer Menue, Teilen und Schliessen, die ueber dem Kopf liegen
            Row(Modifier.padding(start = 96.dp, end = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(person, 48.dp, avatarTipp(24.dp, canUpload, onPickPhoto, onShowPhoto))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(person.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isRoot) TextButton(onClick = onMakeRoot) { Text(stringResource(Res.string.action_make_root), maxLines = 1, softWrap = false) }
                onOpenWeb?.let { TextButton(onClick = it) { Text(stringResource(Res.string.chip_open_web), maxLines = 1, softWrap = false) } }
                onStartperson?.let { TextButton(onClick = it) { Text(stringResource(Res.string.desk_set_start_person), maxLines = 1, softWrap = false) } }
            }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth()
            .then(if (kopfFarbe != null && !LocalDeskMode.current) Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(kopfFarbe.copy(alpha = 0.75f), kopfFarbe.copy(alpha = 0f)))) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(person, 96.dp, avatarTipp(48.dp, canUpload, onPickPhoto, onShowPhoto))
        Text(
            person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp),
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

        // Fliessend: in langen Sprachen (Spanisch) brach der zweite Knopf sonst in zwei Zeilen um (Issue 34).
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            if (!isRoot) OutlinedButton(onClick = onMakeRoot) { Text(stringResource(Res.string.action_make_root), maxLines = 1, softWrap = false) }
            onOpenWeb?.let { OutlinedButton(onClick = it) { Text(stringResource(Res.string.chip_open_web), maxLines = 1, softWrap = false) } }
        }
        // Startperson festlegen (ab API-Stufe 24) - gilt auf dem Server, also auch im Browser und am PC
        onStartperson?.let { TextButton(onClick = it) { Text(stringResource(Res.string.desk_set_start_person)) } }
    }
}

/** Was ein Tipp auf das Bild tut: vorhandenes Bild gross zeigen, sonst (mit Recht) ein Foto waehlen, sonst nichts. */
private fun avatarTipp(radius: androidx.compose.ui.unit.Dp, canUpload: Boolean, onPickPhoto: () -> Unit, onShowPhoto: (() -> Unit)?): Modifier = when {
    onShowPhoto != null -> Modifier.clip(RoundedCornerShape(radius)).clickable(onClick = onShowPhoto)
    canUpload -> Modifier.clip(RoundedCornerShape(radius)).clickable(onClick = onPickPhoto)
    else -> Modifier
}

/** Kopf der Personentafel am Desktop: Bild links, Name und Lebensdaten daneben, darunter schlichte Knoepfe. */
@Composable
private fun DeskProfileHeader(
    detail: IndividualDetail,
    isRoot: Boolean,
    canEdit: Boolean,
    canUpload: Boolean,
    onMakeRoot: () -> Unit,
    /** Datensatz im Browser oeffnen; null, wenn der Server keine Adresse nennt. */
    onOpenWeb: (() -> Unit)?,
    onPickPhoto: () -> Unit,
    onShowPhoto: (() -> Unit)? = null,
    addMenu: Boolean,
    onAddMenu: (Boolean) -> Unit,
    addMenuItems: @Composable () -> Unit,
    onDelete: () -> Unit,
) {
    val person = detail.person
    val relationship = detail.relationship.replaceFirstChar { it.uppercase() }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(person, 64.dp, avatarTipp(32.dp, canUpload, onPickPhoto, onShowPhoto))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (person.lifespan.isNotBlank()) Text(person.lifespan, style = MaterialTheme.typography.bodyMedium)
                // Verwandtschaft und Kennung des Datensatzes (Issue 13), die Kennung markierbar zum Kopieren
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(listOf(relationship, person.xref).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val teile = LocalDeskTeile.current
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (canEdit) {
                Box {
                    if (teile != null) teile.Knopf("+ " + stringResource(Res.string.action_add) + "  ▾", { onAddMenu(true) }, true)
                    else TextButton(onClick = { onAddMenu(true) }) {
                        Icon(Icons.Default.Add, contentDescription = null, Modifier.padding(end = 4.dp))
                        Text(stringResource(Res.string.action_add))
                    }
                    DropdownMenu(expanded = addMenu, onDismissRequest = { onAddMenu(false) }) { addMenuItems() }
                }
            }
            if (!isRoot) { if (teile != null) teile.Knopf(stringResource(Res.string.action_make_root), onMakeRoot, true) else TextButton(onClick = onMakeRoot) { Text(stringResource(Res.string.action_make_root)) } }
            // Mit Bausatz: der Browser nur noch im Menue - was das Programm kann, steht im Programm
            if (teile == null) onOpenWeb?.let { TextButton(onClick = it) { Text(stringResource(Res.string.chip_open_web)) } }
            if (canEdit || (teile != null && onOpenWeb != null)) {
                var more by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.action_menu)) }
                    DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                        if (teile != null) onOpenWeb?.let { web -> DropdownMenuItem(text = { Text(stringResource(Res.string.chip_open_web)) }, onClick = { more = false; web() }) }
                        if (canEdit) DropdownMenuItem(text = { Text(stringResource(Res.string.action_delete_person)) }, onClick = { more = false; onDelete() })
                    }
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Die Dialoge des Profils - je nach dem, was gerade in `dialog` steht. */
@Composable
internal fun ProfileDialogs(
    dialog: ProfileDialog?,
    state: UiState,
    detail: IndividualDetail,
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
    onPickFamily: (String) -> Unit,
    openWeb: (String) -> Unit = {},
    /** Ein Dialog, der auf den eben geschlossenen folgt (Angebot der errechneten Geburt). */
    onFolge: (ProfileDialog) -> Unit = {},
) {
    val person = detail.person
    val places = viewModel.placeSuggestions()
    val stufe48 = state.info.hat(de.bgghome.webtrees.nativ.api.API_NAMES_EVENTS)
    // Quelle gleich im Ereignis-Dialog erfassen (Issue 39) - nur mit Bearbeitungsrecht und Server ab API-Stufe 18.
    val baum = state.tree?.name
    val quellen: (suspend () -> List<de.bgghome.webtrees.nativ.api.SourceSummary>)? =
        if (baum != null && detail.canEdit && viewModel.quellenNachschlagbar) ({ viewModel.client.sources(baum).sources }) else null

    // Titelleiste am PC: Symbol nach der Art des Dialogs und der Name der Person, zu der eingegeben wird.
    val titelSymbol: String? = when (dialog) {
        ProfileDialog.NewFact, ProfileDialog.NewName, is ProfileDialog.NewFamilyFact, is ProfileDialog.EditFact -> "ereignis"
        ProfileDialog.DeletePerson, is ProfileDialog.DeleteFact -> "loeschen"
        ProfileDialog.NewTask -> "aufgaben"
        else -> null
    }
    // Kein Name bei privater Person und dort, wo der Titel ihn schon nennt (Person loeschen, Aufgabe).
    val titelPerson: String? = person.name.takeIf {
        it.isNotBlank() && !person.isPrivate && dialog != ProfileDialog.DeletePerson && dialog != ProfileDialog.NewTask
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalDialogPerson provides titelPerson, LocalDialogSymbol provides titelSymbol) {
    when (dialog) {
        null -> Unit

        ProfileDialog.Dna -> state.tree?.let { t -> DnaLinienDialog(viewModel.client, t.name, person.xref, person.name, onPerson = viewModel::select, onDismiss = onDismiss, onLink = openWeb) }
        ProfileDialog.Share -> NachrichtDialog(state, viewModel, teilenEntwurf(person), onDismiss = onDismiss)
        ProfileDialog.NewTask -> state.tree?.let { t -> AufgabeDialogHandy(AufgabeFuer(person.xref, person.name), viewModel, t.name, onClose = { onDismiss() }) }
                ProfileDialog.Sex -> ChoiceDialog(
            title = stringResource(Res.string.desk_chart_field_sex),
            options = listOf("M" to stringResource(Res.string.sex_male), "F" to stringResource(Res.string.sex_female), "U" to stringResource(Res.string.sex_unknown)),
            onDismiss = onDismiss,
            onChoose = { wert ->
                onDismiss()
                // Vorhandene SEX-Zeile aendern, sonst eine anlegen; der Server ersetzt nur den Wert
                val vorhanden = detail.facts.firstOrNull { it.tag == "SEX" }
                if (wert != person.sex) viewModel.saveFact(FactRequest(factId = vorhanden?.id, tag = "SEX", value = wert))
            },
        )
                ProfileDialog.DeletePerson -> ConfirmDialog(
            title = stringResource(Res.string.delete_person_title, person.name),
            text = stringResource(Res.string.delete_person_text),
            confirm = stringResource(Res.string.action_delete),
            onDismiss = onDismiss,
            onConfirm = { onDismiss(); viewModel.deletePerson(person.xref) },
        )

        is ProfileDialog.Unlink -> ConfirmDialog(
            title = stringResource(Res.string.unlink_title),
            text = stringResource(Res.string.unlink_text, dialog.person.name),
            confirm = stringResource(Res.string.action_unlink),
            onDismiss = onDismiss,
            onConfirm = { onDismiss(); viewModel.unlink(dialog.family, dialog.person.xref) },
        )

        ProfileDialog.NewFact -> FactDialog(
            fact = null, tags = state.tags, suggestPlaces = places, onDismiss = onDismiss,
            onSave = { onDismiss(); viewModel.saveFact(it); geburtVorschlag(detail, null, it)?.let { v -> onFolge(ProfileDialog.GeburtAnbieten(v)) } },
            quellen = quellen,
            onSaveMitZitat = { r, z -> onDismiss(); viewModel.saveFactMitZitat(r, null, z); geburtVorschlag(detail, null, r)?.let { v -> onFolge(ProfileDialog.GeburtAnbieten(v)) } },
            ursacheAlter = stufe48, typErlaubt = state.info.hat(de.bgghome.webtrees.nativ.api.API_ASSOCIATES_WRITE),
        )

        ProfileDialog.NewName -> FactDialog(
            fact = null, tags = emptyList(), suggestPlaces = null, onDismiss = onDismiss, onSave = { onDismiss(); viewModel.saveFact(it) },
            neuerName = true, namensarten = state.nameTypes,
            onSaveAlsHauptname = { onDismiss(); viewModel.saveNameAlsHauptname(it) },
        )

        is ProfileDialog.Pedigree -> {
            // Die üblichen drei; was sonst gespeichert ist (Siegelung ...), bleibt als eigener Eintrag wählbar
            val jetzt = dialog.family.pedigree.orEmpty()
            val werte = state.pedigrees.filter { it.value in setOf("BIRTH", "ADOPTED", "FOSTER") || it.value == jetzt }
            val elternteil = (dialog.family.husband ?: dialog.family.wife)?.xref
            ChoiceDialog(
                title = stringResource(Res.string.pedigree_title),
                options = werte.map { it.value to it.label } + ("" to stringResource(Res.string.marr_none)),
                onDismiss = onDismiss,
                onChoose = { wert -> onDismiss(); if (wert != jetzt && elternteil != null) viewModel.setPedigree(dialog.family.xref, elternteil, wert) },
            )
        }

        is ProfileDialog.NewFamilyFact -> FactDialog(
            fact = null, tags = state.familyTags, suggestPlaces = places, onDismiss = onDismiss,
            onSave = { onDismiss(); viewModel.saveFact(it, record = dialog.family) },
            typErlaubt = state.info.hat(de.bgghome.webtrees.nativ.api.API_ASSOCIATES_WRITE), familie = true,
            quellen = quellen, onSaveMitZitat = { r, z -> onDismiss(); viewModel.saveFactMitZitat(r, dialog.family, z) },
        )

        ProfileDialog.PickFamily -> ChoiceDialog(
            title = stringResource(Res.string.family_pick_title),
            options = detail.spouseFamilies.map { it.xref to (it.spouse?.name ?: stringResource(Res.string.unknown_person)) },
            onDismiss = onDismiss,
            onChoose = onPickFamily,
        )

        is ProfileDialog.EditFact -> FactDialog(
            fact = dialog.fact, tags = state.tags, suggestPlaces = places, onDismiss = onDismiss,
            onSave = {
                onDismiss(); viewModel.saveFact(it, dialog.record)
                if (dialog.record == null) geburtVorschlag(detail, dialog.fact, it)?.let { v -> onFolge(ProfileDialog.GeburtAnbieten(v)) }
            },
            typErlaubt = state.info.hat(de.bgghome.webtrees.nativ.api.API_ASSOCIATES_WRITE), familie = dialog.record != null,
            namensteileSchreibbar = state.info.hat(de.bgghome.webtrees.nativ.api.API_NAME_PARTS_WRITE),
            namensarten = state.nameTypes, ursacheAlter = stufe48 && dialog.record == null,
            // Ein Name, der nicht an erster Stelle steht, lässt sich zum Hauptnamen machen (Umsortieren ab API-Stufe 30)
            onHauptname = if (dialog.fact.tag == "NAME" && dialog.record == null && viewModel.tasksSupported && detail.facts.firstOrNull { it.tag == "NAME" }?.id != dialog.fact.id)
                ({ onDismiss(); viewModel.hauptname(dialog.fact.id) }) else null,
            quellen = quellen, onSaveMitZitat = { r, z -> onDismiss(); viewModel.saveFactMitZitat(r, dialog.record, z) },
        )

        is ProfileDialog.GeburtAnbieten -> ConfirmDialog(
            title = stringResource(Res.string.birth_offer_title),
            text = stringResource(Res.string.birth_offer_text, dialog.vorschlag.anzeige),
            confirm = stringResource(Res.string.birth_offer_confirm),
            onDismiss = onDismiss,
            onConfirm = { onDismiss(); viewModel.saveFact(de.bgghome.webtrees.nativ.api.FactRequest(tag = "BIRT", date = dialog.vorschlag.gedcom)) },
        )

        is ProfileDialog.DeleteFact -> ConfirmDialog(
            title = stringResource(Res.string.fact_delete_title, dialog.fact.label),
            text = listOfNotNull(dialog.fact.value.takeIf { it.isNotEmpty() }, dialog.fact.date?.text, Ortsanzeige.text(dialog.fact.place?.name).takeIf(String::isNotBlank)).joinToString(" · "),
            confirm = stringResource(Res.string.action_delete),
            onDismiss = onDismiss,
            onConfirm = { onDismiss(); viewModel.deleteFact(dialog.fact.id, dialog.record) },
        )
    }
    }
}

/** Ereignisse mit Ort, zeitlich geordnet: die eigenen plus Heirat & Co. aus den Partnerschaften - fuer die Karte. */
internal fun mapFacts(detail: IndividualDetail): List<FactJson> =
    (detail.facts + detail.spouseFamilies.flatMap { it.facts })
        .filter { it.place != null }
        .sortedBy { it.date?.jd?.takeIf { jd -> jd > 0 } ?: Int.MAX_VALUE }
