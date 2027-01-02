package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.angaben
import de.bgghome.webtrees.nativ.ui.saveFacts
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.data.notizRoh
import de.bgghome.webtrees.nativ.data.notizAnzeige
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import de.bgghome.webtrees.nativ.ui.fillForSex
import de.bgghome.webtrees.nativ.ui.forSex
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import de.bgghome.webtrees.nativ.data.artZusatz
import de.bgghome.webtrees.nativ.data.Heiratsart
import de.bgghome.webtrees.nativ.data.notizenOhnePaten
import de.bgghome.webtrees.nativ.data.ohneDoppelteAsso
import de.bgghome.webtrees.nativ.ui.PatenZeilen
import de.bgghome.webtrees.nativ.ui.faktLabelMitArt
import de.bgghome.webtrees.nativ.ui.heiratsartText
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import de.bgghome.webtrees.nativ.ui.saveFact
import de.bgghome.webtrees.nativ.ui.editMedia
import de.bgghome.webtrees.nativ.ui.unlinkMedia
import de.bgghome.webtrees.nativ.ui.linkMedia
import de.bgghome.webtrees.nativ.ui.uploadMediaFile
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import de.bgghome.webtrees.nativ.ui.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.halfSiblings
import de.bgghome.webtrees.nativ.api.SourceRef
import de.bgghome.webtrees.nativ.ui.saveCitations
import de.bgghome.webtrees.nativ.ui.ConfirmDialog
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import de.bgghome.webtrees.deskui.Abschnitt
import de.bgghome.webtrees.deskui.Dialogleiste
import de.bgghome.webtrees.deskui.Flaeche
import de.bgghome.webtrees.deskui.Knopf
import de.bgghome.webtrees.deskui.KopfZelle
import de.bgghome.webtrees.deskui.Reiter
import de.bgghome.webtrees.deskui.SchlichtKnopf
import de.bgghome.webtrees.deskui.SymbolKnopf
import de.bgghome.webtrees.deskui.TabellenKopf
import de.bgghome.webtrees.deskui.TabellenZeile
import de.bgghome.webtrees.deskui.Ui
import de.bgghome.webtrees.deskui.UiText
import de.bgghome.webtrees.deskui.Umschalter
import de.bgghome.webtrees.deskui.Zelle
import de.bgghome.webtrees.deskui.zellAkzent
import de.bgghome.webtrees.deskui.zellFarbe

/*
 * Der Eingabedialog: ein eigenes Fenster fuer eine Person - oben Bild, Name und Alter, links Reiter (Daten als
 * Tabelle, Lebenslauf, Medien, Karte), rechts die direkten Verwandten, unten Blaettern, Loeschen, Schliessen.
 * Bild-auf/Bild-ab blaettert durch die Personenliste, Esc schliesst. Die Formulare sind die der App.
 */

/** Eine Zeile der Datentabelle: das Ereignis und, bei Familienereignissen, der Datensatz der Familie. */
private data class FactRow(val fact: FactJson, val record: String?, val label: String)

/** Name einer Ereignisart fuer "Aendern in …"; Taufe gibt es zweimal (CHR, BAPM), darum dort mit dem Kuerzel. */
private fun artName(tag: String): String = when (tag) {
    "BIRT" -> Texte.t(Res.string.desk_ev_birth)
    "CHR" -> Texte.t(Res.string.desk_ev_baptism_chr)
    "BAPM" -> Texte.t(Res.string.desk_ev_baptism_bapm)
    "DEAT" -> Texte.t(Res.string.desk_ev_death)
    "BURI" -> Texte.t(Res.string.desk_ev_burial)
    "CREM" -> Texte.t(Res.string.desk_ev_cremation)
    "MARR" -> Texte.t(Res.string.desk_ev_marriage)
    "ENGA" -> Texte.t(Res.string.desk_ev_engagement)
    "MARB" -> Texte.t(Res.string.desk_ev_banns)
    else -> tag
}

/** Inhalt des Personenblatt-Fensters, ohne Fenster - auch fuer Bildwerkzeuge ohne Bildschirm. */
@Composable
internal fun PersonSheetInhalt(
    state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit, onQuelle: ((String) -> Unit)?,
    einfach: Boolean, onEinfach: (Boolean) -> Unit,
    canPrev: Boolean, canNext: Boolean, onStep: (Int) -> Unit, onFirst: () -> Unit, onLast: () -> Unit, onClose: () -> Unit,
    /** Die Spalte der Verwandten rechts; ohne sie bleibt die ganze Breite fuer die Reiter (Tablet mit der Vorlage daneben). */
    verwandte: Boolean = true,
    /** Der gewaehlte Reiter, wenn der Aufrufer ihn haelt (Tablet: er uebersteht so das Drehen); sonst merkt ihn das Blatt selbst. */
    reiter: androidx.compose.runtime.MutableState<Int>? = null,
) {
    val detail = state.detail
    androidx.compose.runtime.CompositionLocalProvider(LocalQuelleOeffnen provides onQuelle, LocalOpenWeb provides openWeb) {
        Column(Modifier.fillMaxSize().background(de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: Ui.aktuell.farben.fenster)) {
            Box(Modifier.fillMaxWidth()) { if (state.loadingDetail) LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (detail == null) return@Column
            SheetHeader(detail)
            Spacer(Modifier.height(8.dp))
            // Hochkant am Tablet reicht die Breite nicht fuer zwei Spalten: die Verwandten stehen dann nur in ihren Reitern
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val finger = LocalFinger.current
            val schmal = finger && maxWidth < 700.dp
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                // Ohne die Spalte der Verwandten bietet der Reiter Eltern/Geschwister ihren Knopf zum Hinzufuegen an
                SheetTabs(state, detail, viewModel, openWeb, Modifier.weight(1f).fillMaxHeight(), einfach, onEinfach, ohneVerwandte = finger && (!verwandte || schmal), reiter = reiter)
                if (verwandte && !schmal) {
                    val verwandteBreite = rememberBreite("blatt_verwandte", 230f)
                    Trenner(verwandteBreite, "blatt_verwandte", 200f, 520f, rechts = true)
                    // Verwandte auf eigener Flaeche, oben buendig mit dem Inhalt unter den Reitern
                    Flaeche(Modifier.width(verwandteBreite.value.dp).fillMaxHeight().padding(top = 32.dp)) {
                        RelativesColumn(detail, viewModel, Modifier.fillMaxSize())
                    }
                }
            }
            }
            SheetFooter(state, detail, viewModel, canPrev, canNext, onStep, onFirst, onLast, onClose)
        }
    }
}

@Composable
private fun SheetHeader(detail: IndividualDetail) {
    val person = detail.person
    val birthYear = person.birth?.date?.year?.takeIf { it > 0 }
    val endYear = if (person.isDead) person.death?.date?.year?.takeIf { it > 0 } else LocalDate.now().year
    val age = if (birthYear != null && endYear != null && endYear >= birthYear) endYear - birthYear else null
    val ui = Ui.aktuell
    // Kopf in der Geschlechtsfarbe, wie die Personenkarte und der Kasten im Baum
    val baum = de.bgghome.webtrees.nativ.ui.treeColors
    val fuellung = baum.fillForSex(person.sex) ?: ui.farben.fenster
    val rand = baum.forSex(person.sex)
    val hell = if (ui.dunkel) Color.Black else Color.White
    Row(
        Modifier.fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.lerp(fuellung, hell, if (ui.dunkel) 0.1f else 0.6f), 1f to fuellung))
            .drawBehind { drawRect(rand, androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Portrait(person, Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(ui.masse.eckeGross)).border(1.dp, rand, androidx.compose.foundation.shape.RoundedCornerShape(ui.masse.eckeGross)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            // Viele Vornamen kuerzen die Vornamen, der Familienname bleibt stehen
            NameZeile(person, style = ui.schrift.titel)
            // Lebensdaten in einer Zeile unter dem Namen
            val leben = listOfNotNull(
                person.birth?.let { e -> listOf("*", e.date?.text, e.place?.name?.let(Ortsanzeige::text)).filter { !it.isNullOrBlank() }.joinToString(" ").takeIf { it.length > 1 } },
                person.death?.takeIf { person.isDead }?.let { e -> listOf("†", e.date?.text, e.place?.name?.let(Ortsanzeige::text)).filter { !it.isNullOrBlank() }.joinToString(" ").takeIf { it.length > 1 } },
            ).joinToString("  ·  ")
            if (leben.isNotEmpty()) UiText(leben, stil = ui.schrift.klein, farbe = ui.farben.text, zeilen = 1)
        }
        // Kennung des Datensatzes (Issue 13): klein, markierbar zum Kopieren; die eindeutige Kennung (GEDCOM-L _UID) als Tooltip
        Tipp(detail.uids.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.desk_gl_uid) + ": " + it.joinToString(", ") }) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                UiText(person.xref, Modifier.padding(horizontal = 12.dp), stil = ui.schrift.klein, farbe = ui.farben.text)
            }
        }
        age?.let { UiText(pluralStringResource(Res.plurals.desk_age, it, it), farbe = ui.farben.text) }
    }
}

@Composable
private fun SheetTabs(
    state: UiState, detail: IndividualDetail, viewModel: AppViewModel, openWeb: (String) -> Unit, modifier: Modifier, einfach: Boolean, onEinfach: (Boolean) -> Unit,
    /** Die Spalte der Verwandten fehlt (Tablet hochkant oder mit der Vorlage daneben). */
    ohneVerwandte: Boolean = false,
    reiter: androidx.compose.runtime.MutableState<Int>? = null,
) {
    val formular = Entwuerfe.fuer(detail.person.xref)
    LaunchedEffect(detail) { formular.abgleichen(detail) }
    val vorwahl = LocalBlattVorwahl.current
    val tabZustand: androidx.compose.runtime.MutableState<Int> = reiter ?: remember { mutableStateOf(vorwahl.reiter) }
    var tab by tabZustand
    var dialog by remember { mutableStateOf<ProfileDialog?>(null) }
    val canEdit = detail.canEdit
    val labels = listOf(
        Res.string.desk_tab_data, Res.string.desk_tab_parents, Res.string.desk_tab_partners, Res.string.desk_tab_notes,
        Res.string.desk_tab_sources, Res.string.tab_media, Res.string.desk_tab_life, Res.string.tab_map,
    )

    Column(modifier) {
        // Karteireiter aus dem Bausatz mit Symbol; bei zu wenig Platz waagerecht rollbar.
        val tabScroll = androidx.compose.foundation.rememberScrollState()
        Reiter(labels.map { stringResource(it) }, tab, { tab = it }, Modifier.fillMaxWidth().horizontalScroll(tabScroll),
            symbole = listOf(Icons.AutoMirrored.Filled.List, Icons.Default.Person, Icons.Default.Favorite, Icons.Default.Create,
                Icons.Default.Info, PhotoIcon, Icons.Default.DateRange, Icons.Default.Place),
            bilder = listOf("daten", "startperson", "herz", "notiz", "quellen", "fotos", "verlauf", "orte").map(Symbole::bild))
        Flaeche(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                // Der Umschalter gehoert zum Reiter Daten - nur hier wirkt er (Formular oder Tabelle)
                0 -> Column(Modifier.fillMaxSize()) {
                    val ui = Ui.aktuell
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        UiText(stringResource(Res.string.desk_mode_label), Modifier.weight(1f), stil = ui.schrift.klein, farbe = ui.farben.textZweit)
                        Tipp(stringResource(Res.string.tipp_mode)) {
                            Umschalter(listOf(stringResource(Res.string.desk_mode_simple), stringResource(Res.string.desk_mode_full)), if (einfach) 0 else 1, { onEinfach(it == 0) })
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) { if (einfach) EinfachDaten(formular, canEdit, viewModel) else FactTable(detail, canEdit, viewModel, onEdit = { r -> dialog = if (r.fact.tag == "SEX") ProfileDialog.Sex else ProfileDialog.EditFact(r.fact, r.record) }, onDelete = { r -> dialog = ProfileDialog.DeleteFact(r.fact, r.record) }, onNew = { dialog = ProfileDialog.NewFact },
                        onNewName = if (state.info.hat(de.bgghome.webtrees.nativ.api.API_NAMES_EVENTS)) ({ dialog = ProfileDialog.NewName }) else null) }
                }
                1 -> ParentsTab(detail, viewModel, state.pedigrees, canEdit, onPedigree = { family -> dialog = ProfileDialog.Pedigree(family) }, hinzufuegen = ohneVerwandte && canEdit)
                2 -> PartnersTab(detail, viewModel, onNewFact = { family -> dialog = ProfileDialog.NewFamilyFact(family) },
                    onEdit = { r -> dialog = ProfileDialog.EditFact(r.fact, r.record) }, onDelete = { r -> dialog = ProfileDialog.DeleteFact(r.fact, r.record) })
                3 -> NotesTab(detail, openWeb, darfSchreiben = canEdit && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME),
                    viewModel = viewModel, onLoeschen = { f -> dialog = ProfileDialog.DeleteFact(f, null) })
                4 -> SourcesTab(detail, openWeb)
                // Lebenslauf, Notizen und Quellen lassen sich mit der Maus markieren und mit Strg+C kopieren (Issue 57)
                6 -> androidx.compose.foundation.text.selection.SelectionContainer { Timeline(
                    detail, canEdit,
                    onEdit = { fact, record -> dialog = if (fact.tag == "SEX") ProfileDialog.Sex else ProfileDialog.EditFact(fact, record) },
                    onDelete = { fact, record -> dialog = ProfileDialog.DeleteFact(fact, record) },
                    onPerson = viewModel::select,
                ) }
                5 -> PersonMedien(detail, viewModel, state, openWeb, darfSchreiben = canEdit && state.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME))
                else -> LifeMap(mapFacts(detail))
            }
        }
    }
    ProfileDialogs(dialog, state, detail, viewModel, onDismiss = { dialog = null }, onFolge = { dialog = it }, onPickFamily = { dialog = ProfileDialog.NewFamilyFact(it) })
}

/** Eine anklickbare Personenzeile im Stil der Verwandtenliste. */
@Composable
private fun PersonLine(p: Person, viewModel: AppViewModel, einzug: Int = 0) {
    val priv = stringResource(Res.string.person_private)
    val none = stringResource(Res.string.person_no_name)
    val ui = Ui.aktuell
    Row(
        Modifier.fillMaxWidth().fokusRahmen().zielHoehe().clickable(enabled = !p.isPrivate) { viewModel.select(p.xref) }.padding(start = (12 + einzug * 18).dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UiText(registerName(p, priv, none), Modifier.weight(1f), zeilen = 1)
        jahre(p).takeIf { it.isNotEmpty() }?.let { UiText(it, Modifier.padding(start = 8.dp), farbe = ui.farben.textZweit, zeilen = 1) }
    }
}

@Composable
private fun Heading(text: String) {
    Abschnitt(text, Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
}

/** Reiter Eltern/Geschwister: jede Herkunftsfamilie mit Vater, Mutter und den Geschwistern. */
@Composable
private fun ParentsTab(
    detail: IndividualDetail, viewModel: AppViewModel,
    pedigrees: List<de.bgghome.webtrees.nativ.api.Wahlwert> = emptyList(), canEdit: Boolean = false, onPedigree: (de.bgghome.webtrees.nativ.api.FamilyJson) -> Unit = {},
    /** Den Knopf "Verwandte hinzufuegen" unter der Liste zeigen - wenn die Spalte der Verwandten fehlt, die ihn sonst traegt. */
    hinzufuegen: Boolean = false,
) {
    val list = rememberLazyListState()
    // Die eigene Zeile ist nur Text: mit dem Finger so hoch wie die anklickbaren Zeilen der Geschwister
    val eigeneZeile = if (LocalFinger.current) Modifier.zielHoehe().wrapContentHeight(Alignment.CenterVertically) else Modifier
    Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            detail.parentFamilies.forEach { fam ->
                item { Heading(stringResource(Res.string.rel_father)) }
                item { fam.husband?.let { PersonLine(it, viewModel) } ?: Strich() }
                item { Heading(stringResource(Res.string.rel_mother)) }
                item { fam.wife?.let { PersonLine(it, viewModel) } ?: Strich() }
                // Verhältnis zu diesen Eltern (2 PEDI): gezeigt, wenn eines dasteht; Bearbeiter können es wählen (Server ab Stufe 48)
                val verhaeltnis = fam.pedigree?.let { p -> pedigrees.firstOrNull { it.value == p }?.label ?: p }
                if (pedigrees.isNotEmpty() && (verhaeltnis != null || canEdit) && (fam.husband != null || fam.wife != null)) {
                    item { Heading(stringResource(Res.string.pedigree_title)) }
                    item {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            UiText(verhaeltnis ?: stringResource(Res.string.marr_none), zeilen = 1)
                            if (canEdit) Knopf(stringResource(Res.string.action_change), { onPedigree(fam) })
                        }
                    }
                }
                item { Heading(stringResource(Res.string.desk_siblings)) }
                items(fam.children) { c -> if (c.xref == detail.person.xref) UiText(registerName(c, "", "") + "   " + c.lifespan, eigeneZeile.padding(12.dp, 5.dp), stil = Ui.aktuell.schrift.betont) else PersonLine(c, viewModel) }
            }
            if (detail.parentFamilies.isEmpty()) item { Strich() }
            detail.halfSiblings().groupBy { it.paternal }.toSortedMap(reverseOrder()).forEach { (paternal, group) ->
                item { Heading(stringResource(if (paternal) Res.string.half_siblings_paternal else Res.string.half_siblings_maternal)) }
                items(group) { PersonLine(it.person, viewModel) }
            }
        }
        ListenLeiste(list)
    }
    if (hinzufuegen) {
        Knopf(stringResource(Res.string.action_add_relative), { Verwandtenwahl.imBlatt = true; viewModel.requestAddRelative(detail.person.xref) },
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp), symbol = Symbole.bild("verwandte"))
    }
    }
}

/**
 * Reiter Partner/Kinder als Arbeitsflaeche: links die Partnerschaften, rechts die Kinder der gewaehlten, darunter ihre
 * Ereignisse (Heirat, Scheidung, Wohnort ...) zum Anlegen, Bearbeiten und Loeschen. Doppelklick auf Partner oder Kind
 * zeigt dessen Blatt.
 */
@Composable
private fun PartnersTab(
    detail: IndividualDetail, viewModel: AppViewModel,
    onNewFact: (String) -> Unit, onEdit: (FactRow) -> Unit, onDelete: (FactRow) -> Unit,
) {
    val familien = detail.spouseFamilies
    var gewaehlt by remember(detail.person.xref) { mutableStateOf(0) }
    val familie = familien.getOrNull(gewaehlt.coerceIn(0, (familien.size - 1).coerceAtLeast(0)))
    val canEdit = detail.canEdit
    val colors = MaterialTheme.colorScheme
    val finger = LocalFinger.current

    val partnerHoehe = rememberBreite("blatt_partner_hoehe", 200f)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(partnerHoehe.value.dp)) {
            // ── Partner ──
            Column(Modifier.weight(1f).fillMaxHeight()) {
                KopfMitPlus(stringResource(Res.string.rel_partner), if (canEdit) stringResource(Res.string.desk_partner_add) else null) {
                    Verwandtenwahl.vorwahl = "spouse"; Verwandtenwahl.imBlatt = true; viewModel.requestAddRelative(detail.person.xref)
                }
                val liste = rememberLazyListState()
                Box(Modifier.weight(1f)) {
                    LazyColumn(Modifier.fillMaxSize(), state = liste) {
                        itemsIndexed(familien) { i, fam ->
                            val sp = fam.spouse
                            val jahr = fam.marriage?.date?.year?.takeIf { it > 0 }?.let { "   oo $it" }.orEmpty()
                            val name = sp?.let { registerName(it, stringResource(Res.string.person_private), stringResource(Res.string.person_no_name)) + jahre(it).let { j -> if (j.isNotEmpty()) "  $j" else "" } }
                                ?: unbekannterPartner(detail.person.sex)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    AuswahlZeile(name + jahr, i == gewaehlt, i, kursiv = sp == null,
                                        onClick = { gewaehlt = i }, onDoppel = sp?.takeIf { !it.isPrivate }?.let { { viewModel.select(it.xref) } })
                                }
                                // Mit dem Finger waehlt der Tipp die Partnerschaft; das Blatt des Partners oeffnet der Knopf
                                if (sp != null) ZeileOeffnen(enabled = !sp.isPrivate) { viewModel.select(sp.xref) }
                                // Reihenfolge der Partnerschaften (ab API-Stufe 30, mit Bearbeitungsrecht)
                                if (canEdit && viewModel.tasksSupported && familien.size > 1) ReihenfolgePfeile(i, familien.size) { ziel ->
                                    val order = familien.map { it.xref }.toMutableList().also { it.add(ziel, it.removeAt(i)) }
                                    viewModel.reorder(detail.person.xref, "families", order, detail.person.xref) { gewaehlt = ziel }
                                }
                            }
                        }
                        if (familien.isEmpty()) item { Strich() }
                    }
                    ListenLeiste(liste)
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Ui.aktuell.farben.flaecheRahmen))
            // ── Kinder der gewaehlten Partnerschaft ──
            Column(Modifier.weight(1f).fillMaxHeight()) {
                KopfMitPlus(stringResource(Res.string.desk_children), if (canEdit) stringResource(Res.string.desk_child_add) else null) {
                    Verwandtenwahl.vorwahl = "child"; Verwandtenwahl.familie = familie?.xref; Verwandtenwahl.imBlatt = true; viewModel.requestAddRelative(detail.person.xref)
                }
                val liste = rememberLazyListState()
                Box(Modifier.weight(1f)) {
                    LazyColumn(Modifier.fillMaxSize(), state = liste) {
                        val kinder = familie?.children.orEmpty()
                        itemsIndexed(kinder) { i, k ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    AuswahlZeile(registerName(k, stringResource(Res.string.person_private), stringResource(Res.string.person_no_name)) + jahre(k).let { if (it.isNotEmpty()) "  $it" else "" },
                                        // Zu waehlen gibt es hier nichts: mit dem Finger oeffnet der Tipp das Kind
                                        false, i, onClick = { if (finger && !k.isPrivate) viewModel.select(k.xref) }, onDoppel = if (k.isPrivate) null else { { viewModel.select(k.xref) } })
                                }
                                // Reihenfolge der Kinder an der Familie (ab API-Stufe 30, mit Bearbeitungsrecht)
                                if (canEdit && viewModel.tasksSupported && familie != null && kinder.size > 1) ReihenfolgePfeile(i, kinder.size) { ziel ->
                                    val order = kinder.map { it.xref }.toMutableList().also { it.add(ziel, it.removeAt(i)) }
                                    viewModel.reorder(familie.xref, "children", order, detail.person.xref)
                                }
                            }
                        }
                        if (kinder.isEmpty()) item { Strich() }
                    }
                    ListenLeiste(liste)
                }
            }
        }
        TrennerWaagrecht(partnerHoehe, "blatt_partner_hoehe", 110f, 600f)
        // ── Ereignisse der Partnerschaft ──
        // Familienstand nach GEDCOM-L (1 _STAT) als Auswahl, ab API-Stufe 35 mit Bearbeitungsrecht; dann nicht noch einmal in der Tabelle
        val standWaehlbar = familie != null && canEdit && viewModel.state.value.info.hat(de.bgghome.webtrees.nativ.api.API_GEDCOML_WRITE)
        if (familie != null && standWaehlbar) Familienstand(familie, viewModel)
        if (familie != null) FamilienMedien(familie, detail, viewModel, canEdit && viewModel.state.value.info.hat(de.bgghome.webtrees.nativ.api.API_PLACE_RENAME))
        if (familie != null) {
            val rows = familie.facts.filter { it.known && !(standWaehlbar && it.tag == "_STAT") }.map { FactRow(it, familie.xref, faktLabelMitArt(it)) }
            EreignisTabelle(rows, familie.xref, canEdit, onEdit, onDelete, onNew = { onNewFact(familie.xref) }, Modifier.weight(1f).fillMaxWidth(), geburtJd(detail), detail, viewModel)
        } else {
            UiText(stringResource(Res.string.desk_partner_none), Modifier.padding(12.dp), farbe = Ui.aktuell.farben.textZweit)
        }
    }
}

/**
 * Medien der gewaehlten Partnerschaft (Heiratseintrag aus dem Kirchenbuch, Hochzeitsfoto): zeigen, eine Datei anhaengen,
 * die Verknuepfung loesen. Ohne Medien und ohne Schreibrecht bleibt die Zeile weg.
 */
@Composable
internal fun FamilienMedien(familie: de.bgghome.webtrees.nativ.api.FamilyJson, detail: Any?, viewModel: AppViewModel, darfSchreiben: Boolean) {
    // Die Familien im Personenblatt tragen ihre Medien nicht mit: eigens holen, nach jedem Speichern (neues detail) erneut
    val baum = viewModel.state.value.tree?.name
    val medien by androidx.compose.runtime.produceState(familie.media, familie.xref, detail) {
        if (baum != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { viewModel.client.family(baum, familie.xref).media }.getOrDefault(familie.media)
        }
    }
    if (medien.isEmpty() && !darfSchreiben) return
    // Am Tablet gibt es den Dateidialog des PCs nicht: dort oeffnet der Knopf die Dateiwahl des Systems - je Wahl eine Datei,
    // damit nicht mehrere Schreibvorgaenge zugleich an derselben Familie haengen
    val finger = LocalFinger.current
    val systemwahl = dateiwahlMehrere(einzeln = true) { dateien ->
        dateien.firstOrNull()?.let { datei -> viewModel.uploadFamilyMediaFile(familie.xref, datei.readBytes(), datei.name, mimeVon(datei), titelAusDatei(datei)) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UiText(stringResource(Res.string.desk_family_media), Modifier.width(130.dp).padding(top = 6.dp), farbe = Ui.aktuell.farben.textZweit)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (medien.isNotEmpty()) MedienReihe(medien, LocalOpenWeb.current,
                onLoesen = if (darfSchreiben) ({ m -> viewModel.unlinkFamilyMedia(familie.xref, m.xref) }) else null)
            if (darfSchreiben && Geraet.dateiwahl) Knopf(stringResource(Res.string.desk_source_add_file), {
                dateiOeffnen(scanDialogTitel())?.let { datei ->
                    viewModel.uploadFamilyMediaFile(familie.xref, datei.readBytes(), datei.name, mimeVon(datei), titelAusDatei(datei))
                }
            }, symbol = Symbole.bild("neu"))
            else if (darfSchreiben && finger) Knopf(stringResource(Res.string.desk_source_add_file), systemwahl, symbol = Symbole.bild("neu"))
        }
    }
}

/** Familienstand einer Partnerschaft (GEDCOM-L 1 _STAT): nicht verheiratet, nie verheiratet, unbekannt oder keine Angabe. */
@Composable
private fun Familienstand(familie: de.bgghome.webtrees.nativ.api.FamilyJson, viewModel: AppViewModel) {
    val alt = familie.facts.firstOrNull { it.tag == "_STAT" }
    val roh = (alt?.gedcomValue ?: alt?.value).orEmpty().trim().uppercase()
    val texte = mapOf("" to "–", "NOT MARRIED" to stringResource(Res.string.desk_gl_status_not_married),
        "NEVER MARRIED" to stringResource(Res.string.desk_gl_status_never_married), "UNKNOWN" to stringResource(Res.string.desk_gl_status_unknown))
    var offen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        UiText(stringResource(Res.string.desk_gl_family_status), Modifier.width(130.dp), farbe = Ui.aktuell.farben.textZweit)
        Box {
            Knopf((texte[roh] ?: roh) + "  ▾", { offen = true })
            DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
                texte.forEach { (wert, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { offen = false; if (wert != roh) viewModel.familyStatus(familie, wert) })
                }
            }
        }
    }
}

@Composable
private fun KopfMitPlus(titel: String, plus: String?, onPlus: () -> Unit) {
    TabellenKopf {
        KopfZelle(titel, 1f)
        if (plus != null) Tipp(plus) {
            SymbolKnopf(plus, onPlus) { farbe -> Icon(Icons.Default.Add, contentDescription = null, Modifier.size(16.dp), tint = farbe) }
        }
    }
}

/** Zeile einer Auswahlliste: Klick waehlt, Doppelklick oeffnet (ohne [onDoppel] nicht). */
@OptIn(ExperimentalFoundationApi::class)
/** Zwei kleine Pfeile: Zeile [i] von [n] nach oben oder unten schieben; [onZiel] bekommt die neue Stelle. */
@Composable
private fun ReihenfolgePfeile(i: Int, n: Int, onZiel: (Int) -> Unit) {
    Row {
        val hoch = stringResource(Res.string.desk_reorder_up); val runter = stringResource(Res.string.desk_reorder_down)
        Tipp(hoch) { SymbolKnopf(hoch, { onZiel(i - 1) }, aktiv = i > 0) { farbe -> UiText("▲", stil = Ui.aktuell.schrift.klein, farbe = farbe) } }
        Tipp(runter) { SymbolKnopf(runter, { onZiel(i + 1) }, aktiv = i < n - 1) { farbe -> UiText("▼", stil = Ui.aktuell.schrift.klein, farbe = farbe) } }
    }
}

@Composable
private fun AuswahlZeile(text: String, aktiv: Boolean, nummer: Int, kursiv: Boolean = false, onClick: () -> Unit, onDoppel: (() -> Unit)?) {
    TabellenZeile(aktiv, nummer, Modifier.fokusRahmen(), onClick = onClick, onDoppel = onDoppel) {
        UiText(text, Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 3.dp),
            stil = Ui.aktuell.schrift.text.copy(fontStyle = if (kursiv) androidx.compose.ui.text.font.FontStyle.Italic else null),
            farbe = zellFarbe(zweit = kursiv), zeilen = 1)
    }
}

/** Platzhalter, wenn eine Liste leer ist. */
@Composable
private fun Strich() = UiText("–", Modifier.padding(horizontal = 12.dp, vertical = 5.dp), farbe = Ui.aktuell.farben.textZweit)

/** Reiter Notizen: eigene Notizen und die an Ereignissen. Bearbeitet wird vorerst in webtrees. */
@Composable
private fun NotesTab(detail: IndividualDetail, openWeb: (String) -> Unit, darfSchreiben: Boolean = false, viewModel: AppViewModel? = null,
                     onLoeschen: (de.bgghome.webtrees.nativ.api.FactJson) -> Unit = {}) {
    // Allgemeine Notizen der Person (1 NOTE) lassen sich schreiben; Notizen an Ereignissen und Verweise auf
    // Notiz-Datensaetze (1 NOTE @N1@) bleiben hier zum Lesen
    val eigene = detail.facts.filter { it.tag == "NOTE" }
    val anEreignissen = notizenVon(detail).filter { it.first.isNotBlank() }
    var bearbeiten by remember { mutableStateOf<de.bgghome.webtrees.nativ.api.FactJson?>(null) }
    var neu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        val list = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.foundation.text.selection.SelectionContainer { LazyColumn(Modifier.fillMaxSize(), state = list) {
                if (eigene.isEmpty() && anEreignissen.isEmpty()) item { UiText(stringResource(Res.string.desk_notes_none), Modifier.padding(12.dp), farbe = Ui.aktuell.farben.textZweit) }
                items(eigene, key = { it.id }) { f ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        de.bgghome.webtrees.nativ.ui.NotizText(f.notizAnzeige, style = Ui.aktuell.schrift.text)
                        if (darfSchreiben) androidx.compose.foundation.text.selection.DisableSelection { Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(Ui.aktuell.masse.knopfAbstand), verticalAlignment = Alignment.CenterVertically) {
                            if (f.noteXref == null) Knopf(stringResource(Res.string.desk_media_edit), { bearbeiten = f })
                            else UiText(stringResource(Res.string.desk_note_shared), stil = Ui.aktuell.schrift.klein, farbe = Ui.aktuell.farben.textZweit)
                            Knopf(stringResource(Res.string.action_delete), { onLoeschen(f) })
                        } }
                    }
                    de.bgghome.webtrees.deskui.Trenner()
                }
                items(anEreignissen) { (wo, text) ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        UiText(wo, stil = Ui.aktuell.schrift.betont, farbe = Ui.aktuell.farben.textZweit)
                        de.bgghome.webtrees.nativ.ui.NotizText(text, style = Ui.aktuell.schrift.text)
                    }
                    de.bgghome.webtrees.deskui.Trenner()
                }
            } }
            ListenLeiste(list)
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(Ui.aktuell.masse.knopfAbstand)) {
            if (darfSchreiben) Knopf(stringResource(Res.string.desk_note_new), { neu = true }, symbol = Symbole.bild("notiz"))
            if (detail.person.url.isNotBlank() && de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich) Knopf(stringResource(Res.string.desk_edit_in_web), { openWeb(detail.person.url) }, symbol = Symbole.bild("webtrees"))
        }
    }
    if (viewModel != null && (neu || bearbeiten != null)) {
        val alt = bearbeiten
        NotizDialog(alt?.let { it.notizRoh }.orEmpty(), onDismiss = { neu = false; bearbeiten = null }) { text ->
            neu = false; bearbeiten = null
            if (alt == null) viewModel.saveFact(de.bgghome.webtrees.nativ.api.FactRequest(tag = "NOTE", value = text))
            else viewModel.saveFact(de.bgghome.webtrees.nativ.api.FactRequest(factId = alt.id, value = text))
        }
    }
}

/** Eine Notiz schreiben oder aendern (mehrzeilig). */
@Composable
private fun NotizDialog(alt: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(alt) }
    de.bgghome.webtrees.nativ.ui.WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (alt.isEmpty()) Res.string.desk_note_new else Res.string.desk_note_edit)) },
        text = {
            Column {
                OutlinedTextField(text, { text = it }, Modifier.width(560.dp), minLines = 8, label = { Text(stringResource(Res.string.fact_note)) })
                de.bgghome.webtrees.nativ.ui.GrossesFensterKnopf(stringResource(Res.string.fact_note), text) { text = it }
            }
        },
        confirmButton = { DialogKnopf(enabled = text.isNotBlank() && text.trim() != alt.trim(), onClick = { onSave(text.trim()) }, text = stringResource(Res.string.action_save), haupt = true) },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}

/**
 * Fotos und Dokumente der Person: Klick oeffnet sie wie bisher; mit Bearbeitungsrecht hochladen (auch per Ziehen aus
 * dem Dateimanager), vorhandenes Medium oder eines aus dem Archiv verknuepfen, Titel und Art aendern, loesen.
 */
@Composable
private fun PersonMedien(detail: IndividualDetail, viewModel: AppViewModel, state: UiState, openWeb: (String) -> Unit, darfSchreiben: Boolean) {
    val m = detail.media
    var waehlen by remember { mutableStateOf(false) }
    var bearbeiten by remember { mutableStateOf<de.bgghome.webtrees.nativ.api.MediaJson?>(null) }
    var ziehtDarueber by remember { mutableStateOf(false) }
    fun hochladen(dateien: List<java.io.File>) = dateien.forEach { datei ->
        viewModel.uploadMediaFile(datei.readBytes(), datei.name, mimeVon(datei), titelAusDatei(datei))
    }
    // Am Tablet gibt es weder den Dateidialog des PCs noch das Ziehen: dort oeffnet der Knopf die Dateiwahl des Systems
    val finger = LocalFinger.current
    val systemwahl = dateiwahlMehrere(einzeln = true) { hochladen(it) }
    val ablage = remember(detail.person.xref) {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = true }
            override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = false }
            override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { ziehtDarueber = false }
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                ziehtDarueber = false
                val dateien = abgelegteDateien(event)
                hochladen(dateien)
                return dateien.isNotEmpty()
            }
        }
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(
            (if (darfSchreiben) Modifier.dragAndDropTarget(shouldStartDragAndDrop = { true }, target = ablage) else Modifier)
                .fillMaxSize().verticalScroll(scroll).padding(12.dp)
                .border(if (ziehtDarueber) 2.dp else 0.dp, if (ziehtDarueber) Ui.aktuell.farben.akzent else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(Ui.aktuell.masse.eckeKlein)),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (m.isEmpty()) UiText(stringResource(Res.string.desk_place_nothing), farbe = Ui.aktuell.farben.textZweit)
            else MedienReihe(m, openWeb,
                onLoesen = if (darfSchreiben) ({ x -> viewModel.unlinkMedia(x.xref) }) else null,
                // Hauptbild festlegen: an die erste Stelle, ab API-Stufe 35 auch mit GEDCOM-L "_PRIM Y"
                onHauptbild = if (darfSchreiben) ({ x -> viewModel.primaryMedia(x.xref) }) else null,
                onBearbeiten = if (darfSchreiben) ({ x -> bearbeiten = x }) else null,
                onOeffnen = { item ->
                    when {
                        item.isImage -> viewModel.openMediaViewer(ViewerSource.Profile, m, item, owner = detail.person.name)
                        item.mime == "application/pdf" -> viewModel.openPdf(item.file, item.title, item.url)
                        else -> openWeb(item.url)
                    }
                })
            if (darfSchreiben) {
                Row(horizontalArrangement = Arrangement.spacedBy(Ui.aktuell.masse.knopfAbstand)) {
                    if (Geraet.dateiwahl) Knopf(stringResource(Res.string.desk_source_add_file), { dateiOeffnen(scanDialogTitel())?.let { hochladen(listOf(it)) } }, symbol = Symbole.bild("neu"))
                    else if (finger) Knopf(stringResource(Res.string.desk_source_add_file), systemwahl, symbol = Symbole.bild("neu"))
                    Knopf(stringResource(Res.string.desk_media_existing), { waehlen = true })
                }
                if (Geraet.dateiwahl) UiText(stringResource(Res.string.desk_media_drop_hint), stil = Ui.aktuell.schrift.klein, farbe = Ui.aktuell.farben.textZweit)
            }
            // Gruppenbilder aus dem Archiv, auf denen die Person markiert ist (Sammlungen ab Stufe 5) - haengen nicht an ihr
            state.archive?.takeIf { it.api >= 5 && it.personenFilter }?.let { a ->
                state.tree?.name?.let { t -> AufGruppenbildern(detail.person.xref, t, viewModel, darfBereiche = a.darfBereiche) }
            }
        }
        SenkrechteLeiste(scroll)
    }
    if (waehlen) MedienWahlDialog(state.tree?.name.orEmpty(), viewModel.client, m.map { it.xref }.toSet(), onDismiss = { waehlen = false },
        archive = state.archive, rechteXref = detail.person.xref) { neu -> waehlen = false; viewModel.linkMedia(neu.xref) }
    bearbeiten?.let { medium ->
        MediumDialog(medium, onDismiss = { bearbeiten = null }) { titel, art -> bearbeiten = null; viewModel.editMedia(medium.xref, titel, art) }
    }
}

/** Reiter Quellen: jede Quelle mit den Ereignissen, die sie belegt. */
@Composable
private fun SourcesTab(detail: IndividualDetail, openWeb: (String) -> Unit) {
    val quellen = quellenVon(detail)
    val quelleOeffnen = LocalQuelleOeffnen.current
    Column(Modifier.fillMaxSize()) {
        val list = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.foundation.text.selection.SelectionContainer { LazyColumn(Modifier.fillMaxSize(), state = list) {
                if (quellen.isEmpty()) item { UiText(stringResource(Res.string.desk_sources_none), Modifier.padding(12.dp), farbe = Ui.aktuell.farben.textZweit) }
                items(quellen) { q ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        // Der Titel oeffnet die Quelle in der Quellenverwaltung, die Scans der Fundstellen den Betrachter
                        if (quelleOeffnen != null && q.xref != null) UiText(q.titel, Modifier.clickable { quelleOeffnen(q.xref) }, stil = Ui.aktuell.schrift.betont, farbe = Ui.aktuell.farben.akzent)
                        else UiText(q.titel, stil = Ui.aktuell.schrift.betont)
                        UiText(q.wo.joinToString(", "), farbe = Ui.aktuell.farben.textZweit)
                        q.texte.forEach { UiText(it, Modifier.padding(start = 12.dp, top = 2.dp)) }
                        if (q.medien.isNotEmpty()) Box(Modifier.padding(top = 6.dp)) { MedienReihe(q.medien, openWeb) }
                    }
                    de.bgghome.webtrees.deskui.Trenner()
                }
            } }
            ListenLeiste(list)
        }
        if (detail.person.url.isNotBlank() && de.bgghome.webtrees.nativ.ui.WebtreesImBrowser.moeglich) SchlichtKnopf(stringResource(Res.string.desk_edit_in_web), { openWeb(detail.person.url) }, Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

/** Die Daten als Tabelle: Ereignis, Datum, Ort oder Beschreibung. Doppelklick bearbeitet, Knoepfe darunter. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FactTable(
    detail: IndividualDetail, canEdit: Boolean, viewModel: AppViewModel, onEdit: (FactRow) -> Unit, onDelete: (FactRow) -> Unit, onNew: () -> Unit,
    /** Weiteren Namen anlegen (Server ab API-Stufe 48); null = kein Knopf. */
    onNewName: (() -> Unit)? = null,
) {
    val withSpouse = stringResource(Res.string.fact_with_spouse, "%s", "%s")
    // 1 ASSO an der Person steht ab API-Stufe 19 schon bei der Taufe - den eigenen Fakt dann nicht doppelt zeigen.
    val rows = detail.facts.filter { it.known }.ohneDoppelteAsso().map { FactRow(it, null, faktLabelMitArt(it)) } +
        detail.spouseFamilies.flatMap { family ->
            family.facts.filter { it.known }.map { f ->
                val label = faktLabelMitArt(f)
                FactRow(f, family.xref, family.spouse?.name?.let { withSpouse.replaceFirst("%s", label).replaceFirst("%s", it) } ?: label)
            }
        }
    Column(Modifier.fillMaxSize()) {
        EreignisTabelle(rows, detail.person.xref, canEdit, onEdit, onDelete, onNew, Modifier.weight(1f).fillMaxWidth(), geburtJd(detail), detail, viewModel, onNewName)
        // Wo die Person selbst Pate oder Trauzeuge ist (ab API-Stufe 19; bei aelteren Modulen fehlt der Abschnitt)
        Patenschaften(detail, viewModel::select)
    }
}

/** Julianischer Tag der Geburt (sonst der Taufe) - fuer die Spalte Alter; 0 = unbekannt. */
private fun geburtJd(detail: IndividualDetail): Int =
    (detail.person.birth?.date?.jd?.takeIf { it > 0 } ?: detail.person.chr?.date?.jd?.takeIf { it > 0 }) ?: 0

/**
 * Alter in vollen Jahren am Tag des Ereignisses; null ohne beide Daten, bei Geburt/Taufe selbst, vor der Geburt, nach
 * dem Tod ([todJd], 0 = unbekannt) und bei Verwaltungsangaben wie dem Anlagedatum des Datensatzes (_CREA).
 */
internal fun alterBeiEreignis(geburtJd: Int, fact: FactJson, todJd: Int = 0): Int? {
    val jd = fact.date?.jd ?: 0
    if (geburtJd <= 0 || jd <= 0 || fact.tag in setOf("BIRT", "CHR", "BAPM", "NAME", "SEX", "CHAN", "_CREA")) return null
    if (todJd in 1 until jd) return null
    return ((jd - geburtJd) / 365.2425).toInt().takeIf { it >= 0 }
}

/**
 * Was in der Spalte Alter steht: das errechnete Alter, sonst das am Ereignis eingetragene (2 AGE, Issue 104: Tod mit
 * Altersangabe bei einer Person ohne Geburtsdatum) - "62y" als 62, alles andere, wie es gespeichert ist.
 */
internal fun alterAnzeige(geburtJd: Int, fact: FactJson, todJd: Int = 0): String =
    alterBeiEreignis(geburtJd, fact, todJd)?.toString()
        ?: fact.age?.trim()?.let { a -> Regex("(\\d+)y").matchEntire(a)?.groupValues?.get(1) ?: a }.orEmpty()

/** Wonach die Ereignistabelle sortiert ist; null = Reihenfolge des Servers. */
private enum class EreignisSortierung { Art, Datum, Ort, Alter }

/** Ereignisse als Tabelle mit Neu/Bearbeiten/Loeschen; [schluessel] setzt die Auswahl zurueck (andere Person, andere Familie). */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun EreignisTabelle(
    alleZeilen: List<FactRow>, schluessel: String, canEdit: Boolean,
    onEdit: (FactRow) -> Unit, onDelete: (FactRow) -> Unit, onNew: () -> Unit, modifier: Modifier, geburtJd: Int = 0,
    detail: IndividualDetail? = null, viewModel: AppViewModel? = null,
    /** Weiteren Namen anlegen (nur an der Person, Server ab API-Stufe 48); null = kein Knopf. */
    onNewName: (() -> Unit)? = null,
) {
    val todJd = detail?.person?.death?.date?.jd ?: 0
    val vorwahl = LocalBlattVorwahl.current
    var selected by remember(schluessel) { mutableStateOf(vorwahl.zeile) }
    var sortierung by remember { mutableStateOf<EreignisSortierung?>(null) }
    var absteigend by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val rows = remember(alleZeilen, sortierung, absteigend) {
        val s = sortierung ?: return@remember alleZeilen
        // Ohne Wert (kein Datum, kein Ort) immer ans Ende, in beiden Richtungen
        fun schluesselVon(r: FactRow): Comparable<*>? = when (s) {
            EreignisSortierung.Art -> r.label.lowercase()
            EreignisSortierung.Datum -> r.fact.date?.jd?.takeIf { it > 0 }
            EreignisSortierung.Ort -> r.fact.place?.name?.takeIf { it.isNotBlank() }?.lowercase()
            EreignisSortierung.Alter -> alterBeiEreignis(geburtJd, r.fact, todJd) ?: r.fact.age?.trim()?.let { Regex("(\\d+)y.*").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
        }
        val (mit, ohne) = alleZeilen.partition { schluesselVon(it) != null }
        @Suppress("UNCHECKED_CAST")
        val sortiert = mit.sortedWith(compareBy { schluesselVon(it) as Comparable<Any> })
        (if (absteigend) sortiert.reversed() else sortiert) + ohne
    }
    fun kopf(s: EreignisSortierung) { if (sortierung == s) absteigend = !absteigend else { sortierung = s; absteigend = false }; selected = -1 }
    var aufgabe by remember { mutableStateOf<AufgabeZiel?>(null) }
    aufgabe?.let { z -> viewModel?.state?.value?.tree?.let { t -> AufgabeDialog(z, viewModel, t.name, onClose = { aufgabe = null }) } }

    // Medien direkt am Ereignis (ab API-Stufe 67): eigene Merkerspalte, sobald der Server sie liefert
    val mitMedien = rows.any { it.fact.media.isNotEmpty() } || viewModel?.state?.value?.info?.hat(de.bgghome.webtrees.nativ.api.API_FACT_MEDIA) == true
    // Mit dem Finger (Tablet): Tabelle, Einzelheiten und Knoepfe rollen als ein Ganzes - die Zeilen sind dort hoeher,
    // und auf kleineren Tablets bliebe der Tabelle sonst kaum eine Zeile; die Tabelle zeigt dann vier Zeilen auf einmal, darunter bleibt der Anfang der Einzelheiten sichtbar
    val finger = LocalFinger.current
    Column(if (finger) modifier.verticalScroll(rememberScrollState()) else modifier) {
        TabellenKopf {
            fun pfeil(s: EreignisSortierung) = if (sortierung == s) (if (absteigend) " ▼" else " ▲") else ""
            KopfZelle(stringResource(Res.string.desk_col_event) + pfeil(EreignisSortierung.Art), 0.26f, onClick = { kopf(EreignisSortierung.Art) })
            KopfZelle(stringResource(Res.string.desk_col_date) + pfeil(EreignisSortierung.Datum), 0.2f, onClick = { kopf(EreignisSortierung.Datum) })
            KopfZelle(stringResource(Res.string.desk_col_place) + pfeil(EreignisSortierung.Ort), 0.44f, onClick = { kopf(EreignisSortierung.Ort) })
            KopfZelle(stringResource(Res.string.desk_col_age) + pfeil(EreignisSortierung.Alter), 0.06f, onClick = { kopf(EreignisSortierung.Alter) })
            KopfZelle("", breite = 28.dp) { Merker(Icons.Default.Create, stringResource(Res.string.desk_tab_notes)) }
            KopfZelle("", breite = 28.dp) { Merker(Icons.Default.Info, stringResource(Res.string.desk_tab_sources)) }
            if (mitMedien) KopfZelle("", breite = 28.dp) { MerkerBild("fotos", stringResource(Res.string.tab_media)) }
        }
        val list = rememberLazyListState()
        Box((if (finger) Modifier.heightIn(max = 200.dp) else Modifier.weight(1f)).fillMaxWidth()) {
        LazyColumn(if (finger) Modifier.fillMaxWidth() else Modifier.fillMaxSize(), state = list) {
            itemsIndexed(rows) { i, row ->
                val f = row.fact
                val where = listOfNotNull(f.value.takeIf { it.isNotBlank() && f.tag != "NAME" }, Ortsanzeige.text(f.place?.name).takeIf { it.isNotBlank() }).joinToString(" · ")
                    .ifEmpty { if (f.tag == "NAME") de.bgghome.webtrees.nativ.data.GedcomName.aus(f.value).anzeige() else "" }
                val zeileKopieren = stringResource(Res.string.desk_copy_row)
                val textKopieren = stringResource(Res.string.desk_copy_text)
                val metaSuche = stringResource(Res.string.desk_meta_menu)
                val aufgabeNeu = stringResource(Res.string.desk_task_add_menu)
                // Aufgabe gleich am Ereignis anlegen ("diesen Geburtseintrag suchen"): das Ereignis steht als Anfang im Text
                val mitAufgabe = canEdit && viewModel != null && detail != null && viewModel.tasksSupported
                // Ereignisart aendern (Taufe -> Geburt, Begraebnis -> Tod ...): nur die Art, alles darunter bleibt
                val wechsel = if (canEdit && viewModel != null && detail != null && viewModel.state.value.info.hat(de.bgghome.webtrees.nativ.api.API_FACT_TAG))
                    de.bgghome.webtrees.nativ.api.artWechsel(f.tag).map { neu -> Texte.t(Res.string.desk_fact_change_to, artName(neu)) to neu } else emptyList()
                // Rechtsklick (Issue 14): die Zeile als Text in die Zwischenablage, oder gleich der ganze Personentext
                Kontextmenue(items = { listOf(
                    Menuepunkt(zeileKopieren) { selected = i; inZwischenablage(listOf(row.label, f.date?.text.orEmpty(), where, alterBeiEreignis(geburtJd, f, todJd)?.toString().orEmpty()).filter(String::isNotBlank).joinToString("\t")) },
                    Menuepunkt(textKopieren) { detail?.let(::personentextKopieren) },
                    Menuepunkt(metaSuche) { detail?.let(MetaSuche::fuer) },
                ) + (if (mitAufgabe) listOf(Menuepunkt(aufgabeNeu) {
                    selected = i
                    aufgabe = AufgabeZiel(detail!!.person.xref, detail.person.name, vorgabe = listOf(row.label, f.date?.text.orEmpty()).filter(String::isNotBlank).joinToString(" ") + ": ")
                }) else emptyList()) + wechsel.map { (text, neu) ->
                    Menuepunkt(text) {
                        viewModel?.saveFacts(detail!!.person.xref, listOf(row.record to de.bgghome.webtrees.nativ.api.FactRequest(factId = f.id, tag = neu)), onGespeichert = {}, onFertig = {})
                    }
                } }) {
                TabellenZeile(i == selected, i, Modifier.fokusRahmen(), onClick = { selected = i }, onDoppel = { if (canEdit) onEdit(row) }) {
                    Zelle(row.label, 0.26f)
                    Zelle(f.date?.text.orEmpty(), 0.2f)
                    Zelle(where, 0.44f, zeilen = 2)
                    Zelle(alterAnzeige(geburtJd, f, todJd), 0.06f, zweit = true)
                    MerkerWert(f.notizenOhnePaten().isNotEmpty())
                    MerkerWert(f.sources.isNotEmpty())
                    if (mitMedien) MerkerWert(f.media.isNotEmpty())
                }
                }
            }
        }
        ListenLeiste(list)
        }
        val detailHoehe = rememberBreite("blatt_detail_hoehe", 180f)
        if (!finger) TrennerWaagrecht(detailHoehe, "blatt_detail_hoehe", 90f, 600f, unten = true)
        // Der Detailbereich ist nur so hoch wie sein Inhalt (hoechstens die gezogene Hoehe) - der Rest bleibt der Tabelle
        EreignisDetail(rows.getOrNull(selected), geburtJd, Modifier.fillMaxWidth().heightIn(max = if (finger) 600.dp else detailHoehe.value.dp), canEdit, detail, viewModel)
        if (canEdit) {
            val knoepfe: @Composable () -> Unit = {
                Knopf(stringResource(Res.string.action_add_event), onNew, symbol = Symbole.bild("ereignis"))
                onNewName?.let { Knopf(stringResource(Res.string.name_add), it, symbol = Symbole.bild("startperson")) }
                Knopf(stringResource(Res.string.action_edit), { rows.getOrNull(selected)?.let(onEdit) }, aktiv = selected >= 0, symbol = Symbole.bild("blatt"))
                Knopf(stringResource(Res.string.action_delete), { rows.getOrNull(selected)?.let(onDelete) }, aktiv = selected >= 0 && (rows.getOrNull(selected)?.fact?.tag != "NAME" || alleZeilen.count { it.fact.tag == "NAME" } > 1), symbol = Symbole.bild("loeschen"))
            }
            val abstand = Ui.aktuell.masse.knopfAbstand
            // Mit dem Finger sind die Knoepfe breiter als das Blatt neben der Vorlage: die Reihe bricht dann um
            if (finger) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(abstand), verticalArrangement = Arrangement.spacedBy(abstand)) { knoepfe() }
            else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(abstand)) { knoepfe() }
        }
    }
}

/**
 * Das gewaehlte Ereignis im Detail, mit Unter-Reitern: Daten (Datum, Ort, Beschreibung, Alter), Notizen und Quellen samt
 * Seitenangabe. Nur zum Lesen - geaendert wird wie bisher per Doppelklick bzw. "Bearbeiten".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EreignisDetail(row: FactRow?, geburtJd: Int, modifier: Modifier, canEdit: Boolean = false, detail: IndividualDetail? = null, viewModel: AppViewModel? = null) {
    val finger = LocalFinger.current
    val todJd = detail?.person?.death?.date?.jd ?: 0
    val vorwahlReiter = LocalBlattVorwahl.current.detailReiter
    var reiter by remember { mutableStateOf(vorwahlReiter) }
    val colors = MaterialTheme.colorScheme
    val f = row?.fact
    // Verweise bearbeiten (Stufe 2): nur mit Bearbeitungsrecht und einem Server ab API-Stufe 18 (LocalQuelleOeffnen gesetzt)
    val schreiben = canEdit && detail != null && viewModel != null && LocalQuelleOeffnen.current != null
    val record = row?.record ?: detail?.person?.xref.orEmpty()
    var gewaehlt by remember(f?.id) { mutableStateOf(0) }
    var zitat by remember { mutableStateOf<ZitatZiel?>(null) }
    var kopieren by remember { mutableStateOf<SourceRef?>(null) }
    var entfernen by remember { mutableStateOf<ZitatZiel?>(null) }
    var patenFuer by remember { mutableStateOf<FactJson?>(null) }
    val tree = viewModel?.state?.value?.tree?.name.orEmpty()
    // Medien direkt am Ereignis (ab API-Stufe 67): vierter Reiter, sobald der Server sie liefert
    val mitMedien = f?.media?.isNotEmpty() == true || viewModel?.state?.value?.info?.hat(de.bgghome.webtrees.nativ.api.API_FACT_MEDIA) == true
    if (!mitMedien && reiter > 2) reiter = 0
    Column(modifier) {
        Reiter(
            listOf(stringResource(Res.string.desk_detail_data), stringResource(Res.string.desk_tab_notes) + (f?.notizenOhnePaten()?.size?.takeIf { it > 0 }?.let { " ($it)" } ?: ""),
                stringResource(Res.string.desk_tab_sources) + (f?.sources?.size?.takeIf { it > 0 }?.let { " ($it)" } ?: "")) +
                (if (mitMedien) listOf(stringResource(Res.string.tab_media) + (f?.media?.size?.takeIf { it > 0 }?.let { " ($it)" } ?: "")) else emptyList()),
            reiter, { reiter = it }, Modifier.padding(horizontal = 8.dp),
            bilder = listOf("daten", "notiz", "quellen", "fotos").map(Symbole::bild),
        )
        val scroll = rememberScrollState()
        Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
            androidx.compose.foundation.text.selection.SelectionContainer { Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (f == null) {
                    UiText(stringResource(Res.string.desk_detail_choose), farbe = Ui.aktuell.farben.textZweit)
                } else when (reiter) {
                    0 -> {
                        @Composable
                        fun Zeile(label: String, wert: String) {
                            if (wert.isBlank()) return
                            Row { UiText(label, Modifier.width(130.dp), farbe = Ui.aktuell.farben.textZweit)
                                UiText(wert) }
                        }
                        UiText(row.label, stil = Ui.aktuell.schrift.betont)
                        val alter = alterBeiEreignis(geburtJd, f, todJd)
                        Zeile(stringResource(Res.string.desk_col_date), f.date?.text.orEmpty() + (alter?.let { "   (" + stringResource(Res.string.desk_detail_age, it) + ")" } ?: ""))
                        val ortOeffnen = de.bgghome.webtrees.nativ.ui.LocalPlaceOpener.current
                        val ort = f.place?.name.orEmpty()
                        if (ortOeffnen != null && ort.isNotBlank()) Row {
                            UiText(stringResource(Res.string.fact_place), Modifier.width(130.dp), farbe = Ui.aktuell.farben.textZweit)
                            UiText(Ortsanzeige.text(ort), Modifier.clickable { ortOeffnen(ort) }, farbe = Ui.aktuell.farben.akzent)
                        } else Zeile(stringResource(Res.string.fact_place), Ortsanzeige.text(ort))
                        Zeile(stringResource(Res.string.desk_detail_value),
                            if (f.tag == "NAME") de.bgghome.webtrees.nativ.data.GedcomName.aus(f.value).anzeige() else f.value)
                        // Adresse (ab API-Stufe 33) und GEDCOM-L-Angaben am Ort und an der Adresse (ab Stufe 34)
                        Zeile(stringResource(Res.string.desk_detail_address), f.address.orEmpty())
                        f.extras.forEach { z -> Zeile(gedcomLLabel(z.tag), gedcomLWert(z.value, z.date)) }
                        // Namensteile (ab API-Stufe 45): Praefix, Spitzname, Vorsatzwort, Zusatz, Rufname
                        de.bgghome.webtrees.nativ.ui.namensteilZeilen(f).forEach { (l, w) -> Zeile(l, w) }
                        // Uebrige Angaben (ab API-Stufe 37), vom Server fertig beschriftet
                        f.angaben.forEach { d -> Zeile("   ".repeat(d.level) + d.label, d.value) }
                        val civil = heiratsartText(Heiratsart.Standesamtlich); val reli = heiratsartText(Heiratsart.Kirchlich)
                        val partners = heiratsartText(Heiratsart.Partnerschaft); val common = heiratsartText(Heiratsart.OhneTrauschein)
                        f.artZusatz { when (it) { Heiratsart.Standesamtlich -> civil; Heiratsart.Kirchlich -> reli; Heiratsart.Partnerschaft -> partners; Heiratsart.OhneTrauschein -> common } }
                            ?.let { Zeile(stringResource(Res.string.desk_detail_type), it) }
                        // Paten und Trauzeugen (ab API-Stufe 19): anklickbar, mit Notiz (i) und Quelle; "an der Person erfasst" nur fuer Redakteure
                        PatenZeilen(f, onPerson = { x -> viewModel?.select(x) }, zeigeLevel1 = canEdit, modifier = Modifier.padding(top = 4.dp))
                        // Paten, Trauzeugen, Beteiligte bearbeiten (Server ab API-Stufe 20): an jedem Ereignis, an dem webtrees Beteiligte vorsieht
                        if (canEdit && viewModel != null && viewModel.state.value.info.hat(de.bgghome.webtrees.nativ.api.API_ASSOCIATES_WRITE) &&
                            (f.tag in EREIGNISSE_MIT_BETEILIGTEN || f.associates.isNotEmpty() || f.freeAssociates.isNotEmpty())) {
                            Knopf(patenKnopfText(f.tag), { patenFuer = f }, Modifier.padding(top = 4.dp))
                        }
                    }
                    1 -> if (f.notizenOhnePaten().isEmpty()) UiText(stringResource(Res.string.desk_detail_no_notes), farbe = Ui.aktuell.farben.textZweit)
                        else f.notizenOhnePaten().forEach { de.bgghome.webtrees.nativ.ui.NotizText(it, style = Ui.aktuell.schrift.text) }
                    3 -> EreignisMedienReiter(f, row.record ?: detail?.person?.xref, canEdit, viewModel)
                    else -> if (f.sources.isEmpty()) UiText(stringResource(Res.string.desk_detail_no_sources), farbe = Ui.aktuell.farben.textZweit)
                        else f.sources.forEachIndexed { i, q ->
                            Box(Modifier.fillMaxWidth().background(if (schreiben && i == gewaehlt) Ui.aktuell.farben.akzent.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(Ui.aktuell.masse.eckeKlein))
                                .clickable { gewaehlt = i }.padding(horizontal = 4.dp)) {
                                VerweisAnzeige(q, LocalQuelleOeffnen.current, LocalOpenWeb.current)
                            }
                        }
                }
            } }
            SenkrechteLeiste(scroll)
        }
        if (reiter == 2 && schreiben && f != null) {
            val q = f.sources.getOrNull(gewaehlt)
            val ziel = q?.let { ZitatZiel(record, f.id, gewaehlt, it) }
            val knoepfe: @Composable () -> Unit = {
                Knopf("+ " + stringResource(Res.string.desk_cite_add), { zitat = ZitatZiel(record, f.id, null, null) })
                Knopf(stringResource(Res.string.action_edit), { zitat = ziel }, aktiv = ziel != null)
                Knopf(stringResource(Res.string.desk_cite_remove), { entfernen = ziel }, aktiv = ziel != null)
                SchlichtKnopf("▲", { ziel?.let { viewModel.saveCitations(listOf(record to zitatVerschieben(it, gewaehlt - 1))) { gewaehlt-- } } }, aktiv = ziel != null && gewaehlt > 0)
                SchlichtKnopf("▼", { ziel?.let { viewModel.saveCitations(listOf(record to zitatVerschieben(it, gewaehlt + 1))) { gewaehlt++ } } }, aktiv = ziel != null && gewaehlt < f.sources.lastIndex)
                Knopf(stringResource(Res.string.desk_cite_copy), { kopieren = q }, aktiv = q != null)
            }
            // Mit dem Finger bricht die Reihe um, wo die Breite nicht fuer alle Knoepfe reicht
            if (finger) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { knoepfe() }
            else Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { knoepfe() }
        }
    }
    zitat?.let { z -> ZitatDialog(z, tree, viewModel!!, onDismiss = { zitat = null }) }
    patenFuer?.let { pf -> PatenDialog(pf, record, row?.label ?: pf.label, tree, viewModel!!, onDismiss = { patenFuer = null }) }
    kopieren?.let { q -> ZitatKopierenDialog(q, detail!!, f?.id.orEmpty(), viewModel!!, onDismiss = { kopieren = null }) }
    entfernen?.let { z ->
        ConfirmDialog(
            title = stringResource(Res.string.desk_cite_remove), text = stringResource(Res.string.desk_cite_remove_text, z.alt?.title.orEmpty()),
            confirm = stringResource(Res.string.desk_cite_remove), onDismiss = { entfernen = null },
            onConfirm = { entfernen = null; viewModel!!.saveCitations(listOf(record to zitatLoeschen(z))) { gewaehlt = 0 } },
        )
    }
}

/**
 * Reiter "Medien" im Ereignisdetail: die Medien direkt am Ereignis (2 OBJE). Mit Bearbeitungsrecht und Server ab Stufe 67
 * eine Datei hochladen, ein vorhandenes Medium anhaengen und wieder loesen - nur an Ereignissen, an Name und Geschlecht
 * sieht GEDCOM kein Medium vor.
 */
@Composable
private fun EreignisMedienReiter(f: FactJson, datensatz: String?, canEdit: Boolean, viewModel: AppViewModel?) {
    var waehlen by remember { mutableStateOf(false) }
    val openWeb = LocalOpenWeb.current
    val vm = viewModel?.takeIf {
        canEdit && datensatz != null && f.id.isNotBlank() && f.tag != "NAME" && f.tag != "SEX" && it.state.value.info.hat(de.bgghome.webtrees.nativ.api.API_FACT_MEDIA)
    }
    val xref = datensatz.orEmpty()
    if (vm == null) {
        if (f.media.isEmpty()) UiText(stringResource(Res.string.media_none), farbe = Ui.aktuell.farben.textZweit) else MedienReihe(f.media, openWeb)
        return
    }
    // Am Tablet oeffnet der Knopf die Dateiwahl des Systems - je Wahl eine Datei, denn die Kennung des Ereignisses aendert
    // sich mit jedem Schreiben
    val finger = LocalFinger.current
    val systemwahl = dateiwahlMehrere(einzeln = true) { dateien ->
        dateien.firstOrNull()?.let { datei -> vm.uploadFactMediaFile(xref, f.id, datei.readBytes(), datei.name, mimeVon(datei), titelAusDatei(datei)) }
    }
    // Bilder links, die Knoepfe rechts daneben: der Detailbereich ist niedrig, untereinander laege "loesen" oder ein Knopf
    // ausserhalb der Sicht
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f)) {
            if (f.media.isEmpty()) UiText(stringResource(Res.string.media_none), farbe = Ui.aktuell.farben.textZweit)
            else MedienReihe(f.media, openWeb, onLoesen = { m -> vm.unlinkFactMedia(xref, f.id, m.xref) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(Ui.aktuell.masse.knopfAbstand)) {
            if (Geraet.dateiwahl) Knopf(stringResource(Res.string.desk_source_add_file), {
                val datei = dateiOeffnen(scanDialogTitel())
                if (datei != null) vm.uploadFactMediaFile(xref, f.id, datei.readBytes(), datei.name, mimeVon(datei), titelAusDatei(datei))
            }, symbol = Symbole.bild("neu"))
            else if (finger) Knopf(stringResource(Res.string.desk_source_add_file), systemwahl, symbol = Symbole.bild("neu"))
            Knopf(stringResource(Res.string.desk_media_existing), { waehlen = true })
        }
    }
    if (waehlen) MedienWahlDialog(vm.state.value.tree?.name.orEmpty(), vm.client, f.media.map { it.xref }.toSet(), onDismiss = { waehlen = false },
        archive = vm.state.value.archive, rechteXref = xref) { neu -> waehlen = false; vm.linkFactMedia(xref, f.id, neu.xref) }
}

/** Anfangs gewaehlter Reiter und Tabellenzeile - nur fuer Bildwerkzeuge, sonst Reiter Daten ohne Auswahl. */
internal data class BlattVorwahl(val reiter: Int = 0, val zeile: Int = -1, val detailReiter: Int = 0)
internal val LocalBlattVorwahl = androidx.compose.runtime.staticCompositionLocalOf { BlattVorwahl() }

/** Aus dem Personenblatt eine Quelle in der Quellenverwaltung oeffnen (null: Server kennt keine Quellen-Routen). */
val LocalQuelleOeffnen = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }
val LocalOpenWeb = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

/** Kopf einer schmalen Merkerspalte: nur das Symbol, der Name beim Ueberfahren. */
@Composable
private fun Merker(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String) {
    Tipp(name) { Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = name, Modifier.size(14.dp), tint = Ui.aktuell.farben.textZweit) } }
}

@Composable
private fun MerkerBild(symbol: String, name: String) {
    Tipp(name) { Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
        Symbole.bild(symbol)?.let { androidx.compose.foundation.Image(it, contentDescription = name, modifier = Modifier.size(16.dp)) }
    } }
}

@Composable
private fun MerkerWert(da: Boolean) {
    Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) { if (da) UiText("✓", farbe = zellAkzent()) }
}

/** Rechts: Vater, Mutter, Geschwister, Partner, Kinder - jede Gruppe mit einer farbigen Kopfzeile. */
@Composable
private fun RelativesColumn(detail: IndividualDetail, viewModel: AppViewModel, modifier: Modifier) {
    val self = detail.person.xref
    val parents = detail.parentFamilies.firstOrNull()
    val siblings = detail.parentFamilies.flatMap { it.children }.filter { it.xref != self }.distinctBy { it.xref }
    val children = detail.spouseFamilies.flatMap { it.children }
    Column(modifier.padding(4.dp)) {
        val list = rememberLazyListState()
        Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize(), state = list, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            item { Group(stringResource(Res.string.rel_father), listOfNotNull(parents?.husband), viewModel) }
            item { Group(stringResource(Res.string.rel_mother), listOfNotNull(parents?.wife), viewModel) }
            item { Group(stringResource(Res.string.desk_siblings), siblings, viewModel) }
            // Nur wenn es welche gibt - ein weiterer Strich "–" waere bei den meisten Personen nur Rauschen.
            val half = detail.halfSiblings().map { it.person }
            if (half.isNotEmpty()) item { Group(stringResource(Res.string.rel_half_siblings), half, viewModel) }
            item {
                // Alle Partnerschaften in ihrer Reihenfolge, auch ohne eingetragene Partnerin (wie im Infokasten).
                Group(stringResource(Res.string.rel_partner), emptyList(), viewModel, leerStrich = detail.spouseFamilies.isEmpty())
                val unbekannt = unbekannterPartner(detail.person.sex)
                detail.spouseFamilies.forEach { fam ->
                    val sp = fam.spouse
                    if (sp != null) VerwandtenZeile(sp, viewModel)
                    else UiText(unbekannt, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        stil = Ui.aktuell.schrift.text.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), farbe = Ui.aktuell.farben.textZweit)
                }
            }
            item { Group(stringResource(Res.string.desk_children), children, viewModel) }
        }
        ListenLeiste(list)
        }
        if (detail.canEdit) {
            Knopf(stringResource(Res.string.action_add_relative), { Verwandtenwahl.imBlatt = true; viewModel.requestAddRelative(self) }, Modifier.padding(4.dp), symbol = Symbole.bild("verwandte"))
        }
    }
}

@Composable
private fun Group(title: String, people: List<Person>, viewModel: AppViewModel, leerStrich: Boolean = true) {
    Abschnitt(title, Modifier.padding(top = 4.dp))
    people.forEach { p -> VerwandtenZeile(p, viewModel) }
    if (people.isEmpty() && leerStrich) UiText("–", Modifier.padding(horizontal = 10.dp, vertical = 3.dp), farbe = Ui.aktuell.farben.textZweit)
}

/** Name links, Lebensjahre rechts in zweitrangiger Farbe; Klick zeigt die Person. */
@Composable
private fun VerwandtenZeile(p: Person, viewModel: AppViewModel) {
    val ui = Ui.aktuell
    // Kleiner Kasten in der Geschlechtsfarbe, wie im Baum
    val baum = de.bgghome.webtrees.nativ.ui.treeColors
    val fuellung = baum.fillForSex(p.sex) ?: ui.farben.flaeche
    val hell = if (ui.dunkel) Color.Black else Color.White
    val form = androidx.compose.foundation.shape.RoundedCornerShape(5.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp).zielHoehe().clip(form)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.lerp(fuellung, hell, if (ui.dunkel) 0.1f else 0.6f), 1f to androidx.compose.ui.graphics.lerp(fuellung, hell, if (ui.dunkel) 0f else 0.15f)), form)
            .border(1.dp, baum.forSex(p.sex).copy(alpha = 0.7f), form)
            .clickable(enabled = !p.isPrivate) { viewModel.select(p.xref) }.padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UiText(registerName(p, stringResource(Res.string.person_private), stringResource(Res.string.person_no_name)), Modifier.weight(1f), zeilen = 1)
        jahre(p).takeIf { it.isNotEmpty() }?.let { UiText(it, Modifier.padding(start = 8.dp), farbe = ui.farben.text, zeilen = 1) }
    }
}

@Composable
private fun SheetFooter(
    state: UiState, detail: IndividualDetail, viewModel: AppViewModel,
    canPrev: Boolean, canNext: Boolean, onStep: (Int) -> Unit, onFirst: () -> Unit, onLast: () -> Unit, onClose: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val appName = LocalAppName.current
    val baum = state.tree?.title.orEmpty()
    val titel = stringResource(Res.string.desk_title_sheet, detail.person.name)
    val finger = LocalFinger.current
    val loeschen = stringResource(Res.string.action_delete_person)
    val drucken = stringResource(Res.string.desk_print) + " …"
    // Fusszeile nach der Regel des Bausatzes: links Nebenaktionen und Blaettern, rechts Hauptknopf und Schliessen.
    // Mit dem Finger reicht die Breite hochkant und neben der Vorlage nicht fuer alle Knoepfe: die Nebenaktionen stehen dann
    // hinter den drei Punkten, bei noch weniger Platz auch der Sprung zur ersten und zur letzten Person
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    val eng = finger && maxWidth < 900.dp
    val sehrEng = finger && maxWidth < 620.dp
    val punkte: List<Menuezeile> = if (!eng) emptyList() else buildList {
        if (sehrEng) {
            add(Menuezeile.Punkt(stringResource(Res.string.desk_sheet_first), aktiv = canPrev, onClick = onFirst))
            add(Menuezeile.Punkt(stringResource(Res.string.desk_sheet_last), aktiv = canNext, onClick = onLast))
        }
        if (Geraet.druck) {
            if (isNotEmpty()) add(Menuezeile.Strich)
            add(Menuezeile.Punkt(drucken, onClick = { ZeilenDruck.drucken(personenblattZeilen(detail), appName, baum, titel) }))
            add(Menuezeile.Punkt("PDF …", onClick = { ZeilenDruck.alsPdf(personenblattZeilen(detail), appName, baum, titel) }))
        }
        if (detail.canEdit) {
            if (isNotEmpty()) add(Menuezeile.Strich)
            add(Menuezeile.Punkt(loeschen, onClick = { confirmDelete = true }))
        }
    }
    Dialogleiste(
        haupt = stringResource(Res.string.desk_as_centre), onHaupt = { viewModel.setRoot(detail.person.xref); onClose() },
        abbrechen = stringResource(Res.string.action_close), onAbbrechen = onClose,
        rand = 12.dp,
    ) {
        if (eng) {
            if (punkte.isNotEmpty()) Ueberlaufmenue(punkte) { oeffnen ->
                androidx.compose.material3.IconButton(onClick = oeffnen, modifier = Modifier.size(de.bgghome.webtrees.deskui.FINGERZIEL)) {
                    Icon(Icons.Default.MoreVert, stringResource(Res.string.desk_more), tint = Ui.aktuell.farben.text)
                }
            }
        } else {
            if (detail.canEdit) Knopf(loeschen, { confirmDelete = true }, symbol = Symbole.bild("loeschen"))
            if (Geraet.druck) {
                Knopf(drucken, { ZeilenDruck.drucken(personenblattZeilen(detail), appName, baum, titel) }, symbol = Symbole.bild("drucken"))
                Knopf("PDF …", { ZeilenDruck.alsPdf(personenblattZeilen(detail), appName, baum, titel) }, symbol = Symbole.bild("liste"))
            }
            Spacer(Modifier.width(16.dp))
        }
        // Blaettern durch die Personenliste: farbige Pfeile wie in der Werkzeugleiste
        @Composable fun pfeil(name: String, symbol: String, aktiv: Boolean, onClick: () -> Unit) = SymbolKnopf(name, onClick, aktiv = aktiv, innen = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
            Symbole.bild(symbol)?.let { b -> androidx.compose.foundation.Image(b, null, Modifier.size(24.dp), alpha = if (aktiv) 1f else 0.3f) }
        }
        if (!sehrEng) pfeil("⇤", "erste", canPrev, onFirst)
        pfeil("←", "zurueck", canPrev) { onStep(-1) }
        pfeil("→", "vor", canNext) { onStep(1) }
        if (!sehrEng) pfeil("⇥", "letzte", canNext, onLast)
    }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.delete_person_title, detail.person.name),
            text = stringResource(Res.string.delete_person_text),
            confirm = stringResource(Res.string.action_delete),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; viewModel.deletePerson(detail.person.xref); onClose() },
        )
    }
}
