package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.data.notizRoh
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import de.bgghome.webtrees.nativ.data.Namensteile
import de.bgghome.webtrees.nativ.data.notizenOhnePaten
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import de.bgghome.webtrees.nativ.api.CitationRequest
import de.bgghome.webtrees.nativ.api.SourceSummary
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.AddIndividualRequest
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.FactRequest
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.TagInfo
import org.jetbrains.compose.resources.stringResource
import de.bgghome.webtrees.nativ.res.*

// Die Dialoge der App: Rueckfrage, Auswahl, Ereignis anlegen/aendern, Verwandte anlegen.

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { if (text.isNotEmpty()) Text(text) },
        confirmButton = { DialogKnopf(onClick = onConfirm, text = confirm, haupt = true) },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}

/** Einfache Auswahl aus einer kurzen Liste (z. B. zu welcher Partnerschaft ein Ereignis gehoert). */
@Composable
fun ChoiceDialog(title: String, options: List<Pair<String, String>>, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (key, label) ->
                    TextButton(onClick = { onChoose(key) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}

/** Ereignisse einer Person, bei denen ein Alter üblich ist (2 AGE) - nicht Geburt, nicht Merkmale wie Beruf oder Religion. */
/** Ereignisse ohne feste Bedeutung: ihr Name ist frei und steht als Art (2 TYPE). */
private val FREIE_EREIGNISSE = setOf("EVEN", "FACT")

/** Ereignisse, deren Zeile im GEDCOM keinen Text traegt, nur allenfalls "Y" (eingetreten, Datum und Ort unbekannt). */
internal fun ereignisOhneWert(tag: String?): Boolean = tag != null && tag in de.bgghome.webtrees.nativ.gedcom.GedcomForm.EREIGNISSE

/**
 * Wert der Ereigniszeile beim Speichern: mit Haken "eingetreten" ein "Y", aber nur ohne Datum und Ort - mit ihnen sagt
 * das Ereignis selbst, dass es eingetreten ist, und "Y" entfaellt. Alles andere: der getippte Text.
 */
internal fun ereignisWert(tag: String?, text: String, eingetreten: Boolean, datum: String?, ort: String): String = when {
    !ereignisOhneWert(tag) -> text.trim()
    !datum.isNullOrEmpty() || ort.isNotBlank() -> text.trim().takeIf { !it.equals("Y", ignoreCase = true) && !eingetreten }.orEmpty()
    eingetreten -> "Y"
    else -> text.trim().takeIf { !it.equals("Y", ignoreCase = true) }.orEmpty()
}

/**
 * Der Name einer Ereignisart in der Auswahl. Nennt der Server zwei Arten gleich (franzoesisch heissen Ehevertrag MARC und
 * Guetervereinbarung MARS beide "Contrat de mariage"), steht das GEDCOM-Kuerzel dahinter - sonst weiss niemand, welche gemeint ist.
 */
internal fun artName(art: TagInfo, alle: List<TagInfo>): String =
    if (alle.count { it.label.equals(art.label, ignoreCase = true) } > 1) "${art.label} (${art.tag})" else art.label

private val MIT_ALTER = setOf(
    "DEAT", "BURI", "CREM", "CHR", "BAPM", "CONF", "FCOM", "ADOP", "EMIG", "IMMI", "NATU", "GRAD", "RETI", "CENS", "EVEN",
    "ORDN", "BARM", "BASM", "BLES", "CHRA", "WILL", "PROB",
)

/** fact == null: neues Ereignis (mit Auswahl der Art), sonst Aendern. */
@Composable
fun FactDialog(
    fact: FactJson?,
    tags: List<TagInfo>,
    suggestPlaces: PlaceSuggest?,
    onDismiss: () -> Unit,
    onSave: (FactRequest) -> Unit,
    /** Feld "Art" bei der Heirat (standesamtlich, kirchlich ...) - nur mit Server ab API-Stufe 20. */
    typErlaubt: Boolean = false,
    /** Ereignis eines Paars (Familie) statt einer Person: eigene Liste der gemerkten Bezeichnungen. */
    familie: Boolean = false,
    /** Quellen des Baums zum Zitieren (ab API-Stufe 18); null = kein Abschnitt "Quelle zitieren" (Issue 39). */
    quellen: (suspend () -> List<SourceSummary>)? = null,
    /** Speichern mit Quellenverweis: erst das Ereignis, dann der Verweis daran. */
    onSaveMitZitat: ((FactRequest, CitationRequest) -> Unit)? = null,
    /** Server ab API-Stufe 46: Namensteile (NPFX, GIVN, NICK, SPFX, SURN, NSFX, _RUFNAME) einzeln zeigen und schreiben. */
    namensteileSchreibbar: Boolean = false,
    /** Statt eines Ereignisses einen weiteren Namen anlegen (Geburtsname, Ehename ...); [tags] bleibt dann ungenutzt. */
    neuerName: Boolean = false,
    /** Arten eines Namens von webtrees (2 TYPE), Server ab API-Stufe 48; leer = keine Auswahl der Art. */
    namensarten: List<de.bgghome.webtrees.nativ.api.Wahlwert> = emptyList(),
    /** Felder Todesursache und Alter (2 CAUS, 2 AGE) an Ereignissen einer Person - Server ab API-Stufe 48. */
    ursacheAlter: Boolean = false,
    /** Neuer Name: Speichern mit Haken "Als Hauptnamen" - der Name kommt an die erste Stelle; null = kein Haken. */
    onSaveAlsHauptname: ((FactRequest) -> Unit)? = null,
    /** Vorhandener Name, der nicht an erster Stelle steht: ihn zum Hauptnamen machen; null = kein Knopf. */
    onHauptname: (() -> Unit)? = null,
) {
    var alsHauptname by remember { mutableStateOf(false) }
    var tag by remember { mutableStateOf(tags.firstOrNull()) }
    var tagMenu by remember { mutableStateOf(false) }
    // Die seltenen Ereignisarten (common = false) stehen hinter "Weitere …" - die Liste bleibt kurz, bis man sie braucht.
    var weitereOffen by remember { mutableStateOf(false) }
    val istName = neuerName || fact?.tag == "NAME"
    val alteArt = fact?.type.orEmpty().trim().uppercase()
    var art by remember(fact) { mutableStateOf(alteArt) }
    var ursache by remember(fact) { mutableStateOf(fact?.cause.orEmpty()) }
    var alter by remember(fact) { mutableStateOf(fact?.age.orEmpty()) }
    // Notizen mit dem Text aus dem GEDCOM, sonst gingen beim Speichern Markdown-Zeichen verloren
    var value by remember {
        // Ereignisse: der Text aus dem GEDCOM; das "Y" (uebersetzt "ja") ist kein Text, dafuer gibt es den Haken
        mutableStateOf(fact?.let { if (it.tag == "NOTE") it.notizRoh else if (ereignisOhneWert(it.tag)) (it.gedcomValue ?: it.value).trim().takeIf { w -> !w.equals("Y", ignoreCase = true) }.orEmpty() else it.value }.orEmpty())
    }
    // Ereignisse (Geburt, Tod, Heirat ...) haben keinen Wert ausser "Y": eingetreten, Naeheres unbekannt. webtrees zaehlt
    // eine Person nur mit "1 DEAT Y" oder mit Datum/Ort als verstorben - darum ein Haken statt des Textfelds (Issue 106).
    val alterRoh = fact?.let { it.gedcomValue ?: it.value }.orEmpty().trim()
    var eingetreten by remember(fact) { mutableStateOf(alterRoh.equals("Y", ignoreCase = true)) }
    val date = rememberDateInput(gedcom = fact?.date?.gedcom.orEmpty(), displayText = fact?.date?.text.orEmpty())
    var place by remember { mutableStateOf(fact?.place?.name.orEmpty()) }
    // Die Patenliste ("Paten: ...") ist keine gewoehnliche Notiz - sie wird ueber "Paten bearbeiten" gepflegt.
    val originalNote = fact?.notizenOhnePaten()?.firstOrNull().orEmpty()
    var note by remember { mutableStateOf(originalNote) }
    val originalTyp = de.bgghome.webtrees.nativ.data.Heiratsart.aus(fact?.type.orEmpty())
    var typ by remember { mutableStateOf(originalTyp) }
    // Allgemeines Ereignis oder Merkmal (EVEN, FACT): der Name steht als Art (2 TYPE) - webtrees benennt die Zeile
    // danach; als Wert stand er unter "Ort / Beschreibung" und die Zeile hiess nur "Ereignis" (Issue 100).
    val alteBezeichnung = fact?.type.orEmpty().trim()
    var bezeichnung by remember(fact) { mutableStateOf(alteBezeichnung) }
    val frei = typErlaubt && !neuerName && (fact?.tag ?: tag?.tag) in FREIE_EREIGNISSE
    // Name: Vornamen, Familienname und Zusatz getrennt; die Schraegstriche setzt das Programm selbst.
    val alterName = remember(fact) { de.bgghome.webtrees.nativ.data.GedcomName.aus(fact?.value.orEmpty()) }
    var name by remember(fact) { mutableStateOf(alterName) }
    // Gespeicherte Namensteile (ab API-Stufe 45): GIVN, SURN und NSFX folgen den Feldern, solange sie dazu passen;
    // abweichende (GIVN "Hans Peter Josef" zur Anzeige "Hans") bleiben und gehen ab Stufe 46 nicht mehr verloren.
    var teile by remember(fact) { mutableStateOf(Namensteile.felder(fact?.nameParts)) }
    val abweichungen = remember(fact) { Namensteile.abweichungen(alterName, fact?.nameParts) }
    var teileOffen by remember(fact) {
        mutableStateOf(abweichungen.isNotEmpty() || listOf(teile.prefix, teile.nickname, teile.surnamePrefix, teile.callName).any { !it.isNullOrBlank() })
    }
    fun nameSetzen(neu: de.bgghome.webtrees.nativ.data.GedcomName) { teile = Namensteile.folgen(teile, name, neu); name = neu }
    // Quelle gleich mit erfassen (Issue 39): aus der Liste (Kennung) oder als freier Text, dazu die Seite.
    var zitieren by remember { mutableStateOf(false) }
    var textQuelle by remember { mutableStateOf(false) }
    var quelle by remember { mutableStateOf("") }
    var freitext by remember { mutableStateOf("") }
    var seite by remember { mutableStateOf("") }
    val quelleGewaehlt = if (textQuelle) freitext.isNotBlank() else quelle.isNotBlank()

    val isNameOrNote = istName || fact?.tag == "NOTE" || (fact == null && tag?.tag == "NOTE")

    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(fact?.label ?: stringResource(if (neuerName) Res.string.name_add_title else Res.string.fact_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fact == null && !neuerName) {
                    val teile = LocalDeskTeile.current
                    if (teile != null) DeskGruppe(stringResource(Res.string.desk_col_event))
                    @Composable fun wahl() = Box {
                        if (teile != null) teile.Auswahl(tag?.label ?: stringResource(Res.string.fact_choose_type), { tagMenu = true }, Modifier.width(300.dp))
                        else OutlinedButton(onClick = { tagMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tag?.label ?: stringResource(Res.string.fact_choose_type))
                        }
                        DropdownMenu(expanded = tagMenu, onDismissRequest = { tagMenu = false }) {
                            val (haeufig, selten) = tags.partition { it.common }
                            haeufig.forEach { option ->
                                DropdownMenuItem(text = { Text(artName(option, tags)) }, onClick = { tag = option; tagMenu = false })
                            }
                            // Eigene, schon einmal benannte Ereignisse (Ehedispens ...) stehen als Art in der Liste - ein Klick
                            // waehlt "Ereignis" und traegt die Bezeichnung ein (Issue 100)
                            val allgemein = tags.firstOrNull { it.tag == "EVEN" }
                            if (typErlaubt && allgemein != null) {
                                val eigene = remember { de.bgghome.webtrees.nativ.data.EreignisNamen.liste(familie) }
                                if (eigene.isNotEmpty()) HorizontalDivider()
                                eigene.forEach { n -> DropdownMenuItem(text = { Text(n) }, onClick = { tag = allgemein; bezeichnung = n; tagMenu = false }) }
                            }
                            if (selten.isNotEmpty() && !weitereOffen) {
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text(stringResource(Res.string.fact_more_types)) }, onClick = { weitereOffen = true })
                            } else if (selten.isNotEmpty()) {
                                HorizontalDivider()
                                selten.forEach { option ->
                                    DropdownMenuItem(text = { Text(artName(option, tags)) }, onClick = { tag = option; tagMenu = false })
                                }
                            }
                        }
                    }
                    if (teile != null) DeskZeile(stringResource(Res.string.fact_type_label)) { wahl() } else wahl()
                }
                val isNote = fact?.tag == "NOTE" || (fact == null && tag?.tag == "NOTE")
                if (frei) {
                    Field(bezeichnung, { bezeichnung = it }, Res.string.fact_event_name, hint = Res.string.fact_event_name_hint)
                    // Schon einmal eingegebene Namen zum Anklicken - dieselbe Schreibweise bei jedem weiteren Ereignis
                    val gemerkt = remember { de.bgghome.webtrees.nativ.data.EreignisNamen.liste(familie) }.filter { !it.equals(bezeichnung.trim(), ignoreCase = true) }
                    if (gemerkt.isNotEmpty()) ChipRow(gemerkt.map { it to it }, "") { bezeichnung = it }
                }
                if (istName) {
                    Field(name.vornamen, { nameSetzen(name.copy(vornamen = it)) }, Res.string.field_given)
                    Field(name.familienname, { nameSetzen(name.copy(familienname = it)) }, Res.string.field_family_name)
                    Field(name.zusatz, { nameSetzen(name.copy(zusatz = it)) }, Res.string.field_name_suffix)
                    if (namensarten.isNotEmpty()) {
                        // Art des Namens aus der Liste von webtrees; eine andere gespeicherte Art bleibt wählbar, wie sie ist
                        Text(stringResource(Res.string.name_type), style = MaterialTheme.typography.labelMedium)
                        val arten = listOf("" to stringResource(Res.string.marr_none)) + namensarten.map { it.value.uppercase() to it.label } +
                            listOfNotNull((alteArt to fact?.typeLabel.orEmpty().ifBlank { fact?.type.orEmpty() }).takeIf { alteArt.isNotEmpty() && namensarten.none { a -> a.value.uppercase() == alteArt } })
                        ChipRow(arten, art) { art = it }
                    }
                    if (neuerName && onSaveAlsHauptname != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = alsHauptname, onCheckedChange = { alsHauptname = it })
                            Text(stringResource(Res.string.name_main_check), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (!neuerName && onHauptname != null) {
                        TextButton(onClick = onHauptname) { Text(stringResource(Res.string.name_make_main)) }
                    }
                    if (neuerName) {
                        Text(stringResource(Res.string.name_add_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (namensteileSchreibbar) {
                        TextButton(onClick = { teileOffen = !teileOffen }) {
                            Text(stringResource(if (teileOffen) Res.string.name_parts_hide else Res.string.name_parts_show))
                        }
                        if (teileOffen) {
                            Text(stringResource(Res.string.name_parts_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Field(teile.prefix.orEmpty(), { teile = teile.copy(prefix = it) }, Res.string.name_part_prefix)
                            Field(teile.given.orEmpty(), { teile = teile.copy(given = it) }, Res.string.name_part_given)
                            Field(teile.nickname.orEmpty(), { teile = teile.copy(nickname = it) }, Res.string.name_part_nickname)
                            Field(teile.surnamePrefix.orEmpty(), { teile = teile.copy(surnamePrefix = it) }, Res.string.name_part_surname_prefix)
                            Field(teile.surname.orEmpty(), { teile = teile.copy(surname = it) }, Res.string.name_part_surname)
                            Field(teile.suffix.orEmpty(), { teile = teile.copy(suffix = it) }, Res.string.name_part_suffix)
                            Field(teile.callName.orEmpty(), { teile = teile.copy(callName = it) }, Res.string.name_part_call)
                        }
                    } else if (abweichungen.isNotEmpty()) {
                        // Der Server liefert die Teile (Stufe 45), leitet sie beim Speichern aber noch aus dem Wert ab: warnen
                        val labels = abweichungen.map { (t, _) -> namensteilLabel(t) }
                        val liste = abweichungen.mapIndexed { i, (_, w) -> labels[i] + ": " + w }.joinToString("; ")
                        Text(stringResource(Res.string.name_parts_warning, liste), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                } else if (ereignisOhneWert(fact?.tag ?: tag?.tag)) {
                    // Ein frueher getippter Text (aus einem Import) bleibt sichtbar und aenderbar, bis der Haken ihn ersetzt
                    if (!eingetreten && alterRoh.isNotEmpty() && !alterRoh.equals("Y", ignoreCase = true)) Field(value, { value = it }, Res.string.fact_value_short)
                    val ohneDatumOrt = date.result.isNullOrEmpty() && place.isBlank()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = eingetreten && ohneDatumOrt, onCheckedChange = { eingetreten = it }, enabled = ohneDatumOrt)
                        Text(stringResource(Res.string.fact_occurred), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium,
                            color = if (ohneDatumOrt) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    // Am PC steht links nur das Wort, die Erlaeuterung klein unter dem Feld
                    if (LocalDeskTeile.current != null && !isNameOrNote) Field(value, { value = it }, Res.string.fact_value_short, hint = Res.string.fact_value_hint)
                    else Field(value, { value = it }, if (isNameOrNote) Res.string.fact_text else Res.string.fact_value_hint, minLines = if (isNote) 3 else 1)
                    if (isNote) GrossesFensterKnopf(stringResource(Res.string.fact_text), value) { value = it }
                }
                if (!isNameOrNote) {
                    DeskGruppe(stringResource(Res.string.fact_group_when))
                    DateInput(date, Res.string.fact_date)
                    DeskGruppe(stringResource(Res.string.fact_group_where))
                    PlaceField(place, { place = it }, Res.string.fact_place, suggestPlaces, hint = Res.string.fact_place_hint)
                    if (typErlaubt && (fact?.tag ?: tag?.tag) == "MARR") {
                        Text(stringResource(Res.string.desk_detail_type), style = MaterialTheme.typography.labelMedium)
                        val arten = listOf("" to stringResource(Res.string.marr_none)) +
                            de.bgghome.webtrees.nativ.data.Heiratsart.entries.map { it.name to heiratsartText(it) }
                        ChipRow(arten, typ?.name.orEmpty()) { key -> typ = de.bgghome.webtrees.nativ.data.Heiratsart.entries.firstOrNull { it.name == key } }
                    }
                    val aktuell = fact?.tag ?: tag?.tag
                    if (ursacheAlter && !isNote && (aktuell in MIT_ALTER || fact?.age != null || fact?.cause != null)) {
                        DeskGruppe(stringResource(Res.string.fact_group_circumstances))
                        if (aktuell == "DEAT" || fact?.cause != null) Field(ursache, { ursache = it }, if (aktuell == "DEAT") Res.string.fact_cause_death else Res.string.fact_cause)
                        Field(alter, { alter = it }, Res.string.fact_age, hint = Res.string.fact_age_hint)
                    }
                    DeskGruppe(stringResource(Res.string.fact_group_remark))
                    Field(note, { note = it }, Res.string.fact_note, minLines = 2)
                    // Am PC: lange Notizen (Biografie) in einem eigenen, grossen Fenster schreiben
                    GrossesFensterKnopf(stringResource(Res.string.fact_note), note) { note = it }
                    if (quellen != null && onSaveMitZitat != null) {
                        TextButton(onClick = { zitieren = !zitieren }) {
                            Text(stringResource(if (zitieren) Res.string.fact_source_none else Res.string.desk_cite_add))
                        }
                        if (zitieren) QuellenWahl(quellen, textQuelle, { textQuelle = it }, quelle, { quelle = it }, freitext, { freitext = it }, seite, { seite = it })
                    }
                }
            }
        },
        confirmButton = {
            DialogKnopf(
                haupt = true, text = stringResource(Res.string.action_save),
                enabled = (if (neuerName) name.vornamen.isNotBlank() || name.familienname.isNotBlank() else fact != null || tag != null) &&
                    date.result != null && (!zitieren || quelleGewaehlt),
                onClick = {
                    val zitat = if (zitieren && quelleGewaehlt) CitationRequest(source = if (textQuelle) freitext.trim() else quelle, page = seite.trim().ifEmpty { null }) else null
                    val wert = ereignisWert(fact?.tag ?: tag?.tag, value, eingetreten, date.result, place)
                    val speichern: (FactRequest) -> Unit = { r -> if (zitat != null && onSaveMitZitat != null) onSaveMitZitat(r, zitat) else onSave(r) }
                    if (frei) de.bgghome.webtrees.nativ.data.EreignisNamen.merken(bezeichnung, familie)
                    speichern(
                        if (neuerName) {
                            val anfrage = FactRequest(tag = "NAME", value = name.gedcom(), type = art.ifEmpty { null })
                            if (alsHauptname && onSaveAlsHauptname != null) { onSaveAlsHauptname(anfrage); return@DialogKnopf }
                            anfrage
                        } else if (fact == null) {
                            FactRequest(
                                cause = ursache.trim().takeIf { ursacheAlter && it.isNotEmpty() },
                                age = de.bgghome.webtrees.nativ.data.Altersangabe.zuGedcom(alter).takeIf { ursacheAlter && it.isNotEmpty() },
                                tag = tag?.tag, value = wert,
                                date = date.result?.ifEmpty { null },
                                place = place.trim().ifEmpty { null },
                                note = note.trim().ifEmpty { null },
                                type = if (frei) bezeichnung.trim().ifEmpty { null } else typ?.takeIf { typErlaubt }?.let(::typSchluessel),
                            )
                        } else {
                            // Nur senden, was geaendert wurde - alles andere (Quellen, Koordinaten ...) bleibt auf dem Server unberuehrt.
                            FactRequest(
                                factId = fact.id,
                                value = if (fact.tag == "NAME") name.takeIf { it != alterName }?.gedcom() else wert.takeIf { it != if (ereignisOhneWert(fact.tag)) alterRoh else fact.value },
                                nameParts = if (fact.tag == "NAME" && namensteileSchreibbar) Namensteile.zumSenden(teile, fact.nameParts, name != alterName) else null,
                                date = if (date.changed) date.result else null,
                                place = place.trim().takeIf { it != fact.place?.name.orEmpty() },
                                note = note.trim().takeIf { it != originalNote },
                                type = when {
                                    fact.tag == "NAME" -> art.takeIf { namensarten.isNotEmpty() && it != alteArt }
                                    frei -> bezeichnung.trim().takeIf { it != alteBezeichnung }
                                    typErlaubt && typ != originalTyp -> typ?.let(::typSchluessel) ?: ""
                                    else -> null
                                },
                                cause = ursache.trim().takeIf { ursacheAlter && it != fact.cause.orEmpty() },
                                age = de.bgghome.webtrees.nativ.data.Altersangabe.zuGedcom(alter).takeIf { ursacheAlter && it != fact.age.orEmpty() },
                            )
                        }
                    )
                },
            )
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
}

/** Beschriftung eines Namensteils in der Warnung (Server ohne Schreiben der Teile). */
@Composable
private fun namensteilLabel(t: Namensteile.Teil): String = stringResource(
    when (t) {
        Namensteile.Teil.Vornamen -> Res.string.field_given
        Namensteile.Teil.Familienname -> Res.string.field_family_name
        Namensteile.Teil.Zusatz -> Res.string.name_part_suffix
    }
)

/** Abschnitt "Quelle zitieren" im Ereignis-Dialog (Issue 39): Quelle aus der Liste (mit Suche) oder als Text, dazu die Seite. */
@Composable
private fun QuellenWahl(
    quellen: suspend () -> List<SourceSummary>,
    textQuelle: Boolean, onTextQuelle: (Boolean) -> Unit,
    quelle: String, onQuelle: (String) -> Unit,
    freitext: String, onFreitext: (String) -> Unit,
    seite: String, onSeite: (String) -> Unit,
) {
    var suche by remember { mutableStateOf("") }
    val liste by produceState<List<SourceSummary>?>(null) { value = runCatching { quellen() }.getOrDefault(emptyList()) }

    ChipRow(listOf("list" to stringResource(Res.string.desk_cite_from_list), "text" to stringResource(Res.string.desk_cite_as_text)), if (textQuelle) "text" else "list") { onTextQuelle(it == "text") }
    if (textQuelle) {
        Field(freitext, onFreitext, Res.string.desk_cite_text_source, hint = Res.string.desk_cite_text_source_hint)
    } else {
        Field(suche, { suche = it }, Res.string.desk_sources_search)
        val treffer = liste.orEmpty().filter { q -> suche.isBlank() || listOf(q.title, q.author, q.abbreviation).any { it.contains(suche.trim(), ignoreCase = true) } }
        // Feste Hoehe: die Liste rollt in sich, der Dialog darum herum.
        // Mit dem Finger sind die Zeilen hoeher - damit gleich viele zu sehen sind, waechst die Liste mit
        val finger = de.bgghome.webtrees.nativ.desk.LocalFinger.current
        Box(Modifier.fillMaxWidth().height(if (finger) 240.dp else 180.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)) {
            if (liste == null) Text(stringResource(Res.string.desk_chart_loading_any), Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn(Modifier.fillMaxWidth()) {
                items(treffer, key = { it.xref }) { q ->
                    val aktiv = q.xref == quelle
                    Text(
                        q.title.ifBlank { q.xref } + (q.author.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                        Modifier.fillMaxWidth().background(if (aktiv) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                            .then(if (finger) Modifier.heightIn(min = de.bgghome.webtrees.deskui.FINGERZIEL) else Modifier)
                            .clickable { onQuelle(q.xref) }.wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 8.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = if (aktiv) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    Field(seite, onSeite, Res.string.desk_citation_page, hint = Res.string.desk_cite_page_hint)
}

/** Wem wird jemand hinzugefuegt - und welche Beziehungen stehen zur Wahl. */
data class RelativeTarget(
    val person: Person,
    /** child | spouse | father | mother */
    val relations: List<String>,
    /** Verbindungen, aus denen ein Kind stammen kann: Familien-XREF -> Name des Partners (null = unbekannt) */
    val families: List<Pair<String, String?>> = emptyList(),
    /** Nachname, den ein Kind aus der Verbindung wohl traegt (der des Vaters): Familien-XREF -> Name; fehlt die Familie, gilt die alte Regel. */
    val kindNamen: Map<String, String> = emptyMap(),
) {
    companion object {
        fun of(detail: IndividualDetail): RelativeTarget {
            val parents = detail.parentFamilies.firstOrNull()
            val relations = buildList {
                add("child"); add("spouse")
                if (parents?.husband == null) add("father")
                if (parents?.wife == null) add("mother")
            }

            return RelativeTarget(
                detail.person,
                relations,
                detail.spouseFamilies.map { it.xref to it.spouse?.name },
                detail.spouseFamilies.filter { it.spouse != null }.associate { it.xref to kindName(detail.person, it.spouse!!) },
            )
        }

        private fun nachname(p: Person) = p.surname.ifBlank { p.sortName.substringBefore(',', "").trim() }

        /** Das Kind heisst meist wie der Vater: der Mann des Paars; ist kein Geschlecht bekannt, der Partner einer Frau. */
        internal fun kindName(person: Person, partner: Person): String = when {
            person.sex == "M" -> nachname(person)
            partner.sex == "M" || person.sex == "F" -> if (partner.isPrivate) "" else nachname(partner)
            else -> nachname(person)
        }
    }
}

/** Am PC: Linie und Ueberschrift vor den Feldern eines Akts (Geburt, Taufe, Heirat, Tod); am Handy nichts. */
@Composable
private fun AktGruppe(titel: org.jetbrains.compose.resources.StringResource) {
    if (LocalDeskTeile.current == null) return
    HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
    DeskGruppe(stringResource(titel))
}

@Composable
fun RelativeDialog(
    target: RelativeTarget, suggestPlaces: PlaceSuggest?, onDismiss: () -> Unit, onSave: (AddIndividualRequest) -> Unit,
    /** Vorauswahl (father, mother ...), etwa vom leeren Feld "Vater unbekannt"; ohne sie die erste moegliche Beziehung. */
    initialRelation: String? = null,
    /** Vorauswahl der Familie fuer ein Kind (Familien-XREF); ohne sie die erste. */
    initialFamily: String? = null,
    /** Vorauswahl des Geschlechts ("M"/"F"), etwa von "+ Sohn" / "+ Tochter". */
    initialSex: String? = null,
    /** Dublettenwarnung: sucht Personen nach Namen; null = keine Warnung (Handy). */
    suche: (suspend (String) -> List<Person>)? = null,
    /** "Anfuegen statt neu": die gefundene Person wird mit der gewaehlten Beziehung (und Familie) verknuepft. */
    onLink: ((Person, String, String?) -> Unit)? = null,
    /** Am PC: weitere Angaben (Taufe, Beruf, Begraebnis/Einaescherung), mit der Person in einem Schritt gespeichert. */
    weitereAngaben: Boolean = false,
    /** Spitzname in den weiteren Angaben - nur, wenn der Server ihn beim Anlegen schreibt (API-Stufe 49). */
    spitzname: Boolean = false,
    /** Am PC: Geschlecht nach dem Vornamen vorschlagen ("M"/"F"/null); gilt nur, solange keins gewaehlt ist. */
    geschlechtVorschlag: ((String) -> String?)? = null,
) {
    val person = target.person
    // Neue Person ohne Verbindung: keine Bezugsperson, keine Beziehung zur Wahl
    val frei = target.relations == listOf("none")
    val ownSurname = if (frei) "" else person.sortName.substringBefore(',', "").trim()

    var relation by remember { mutableStateOf(initialRelation?.takeIf { it in target.relations } ?: target.relations.first()) }
    var family by remember { mutableStateOf(target.families.firstOrNull { it.first == initialFamily }?.first ?: target.families.firstOrNull()?.first) }
    var given by remember { mutableStateOf("") }
    // Naheliegender Nachname: der Vater heisst meist wie das Kind, das Kind meist wie der Vater.
    var surname by remember(relation, family) {
        mutableStateOf(when {
            relation == "father" -> ownSurname
            relation == "child" -> target.kindNamen[family] ?: if (person.sex != "F") ownSurname else ""
            else -> ""
        })
    }
    // Ohne eigene Wahl: der Partner hat meist das andere Geschlecht; die Wahl bleibt frei.
    var sexWahl by remember { mutableStateOf(initialSex) }
    val sexBeziehung = when { relation != "spouse" -> "U"; person.sex == "M" -> "F"; person.sex == "F" -> "M"; else -> "U" }
    // Nach dem Vornamen vorgeschlagen: nur ohne eigene Wahl und wenn die Beziehung nichts nahelegt
    val sexVorschlag = if (sexWahl == null && sexBeziehung == "U") geschlechtVorschlag?.invoke(given) else null
    val sex = sexWahl ?: sexVorschlag ?: sexBeziehung
    // Gibt es die Person vielleicht schon? Nach kurzer Pause beim Tippen suchen (gleicher Vor- und Nachname).
    var dubletten by remember { mutableStateOf(emptyList<Person>()) }
    if (suche != null) LaunchedEffect(given, surname) {
        if (given.isBlank() || surname.isBlank()) { dubletten = emptyList(); return@LaunchedEffect }
        delay(500)
        val vn = given.trim().lowercase(); val fn = surname.trim().lowercase()
        dubletten = runCatching { suche("${given.trim()} ${surname.trim()}") }.getOrDefault(emptyList())
            .filter { it.xref != person.xref && !it.isPrivate && it.given.lowercase().startsWith(vn) && it.surname.lowercase() == fn }.take(3)
    }
    val birthDate = rememberDateInput()
    var birthPlace by remember { mutableStateOf("") }
    // Eltern eines Verstorbenen sind fast immer selbst verstorben.
    var dead by remember(relation) { mutableStateOf((relation == "father" || relation == "mother") && person.isDead) }
    val deathDate = rememberDateInput()
    var deathPlace by remember { mutableStateOf("") }
    // Am PC gilt auch als verstorben, wer ein Sterbedatum oder einen Sterbeort bekommt - der Haken ist dann nicht noetig
    val tot = dead || (weitereAngaben && (!deathDate.result.isNullOrEmpty() || deathPlace.isNotBlank()))
    val marriageDate = rememberDateInput()
    var marriagePlace by remember { mutableStateOf("") }
    val baptismDate = rememberDateInput()
    var baptismPlace by remember { mutableStateOf("") }
    var occupation by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var burialTag by remember { mutableStateOf("BURI") }
    val burialDate = rememberDateInput()
    var burialPlace by remember { mutableStateOf("") }

    // Titelleiste am PC: Symbol der Verwandten; der Name steht schon im Titel und wird nicht noch einmal angehaengt.
    androidx.compose.runtime.CompositionLocalProvider(LocalDialogSymbol provides "verwandte", LocalDialogPerson provides null) {
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val only = target.relations.singleOrNull()
            Text(
                if (frei) stringResource(Res.string.relative_title_unlinked)
                else if (only != null) stringResource(Res.string.relative_title_single, relationLabel(only), person.name)
                else stringResource(Res.string.relative_title, person.name)
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (frei) Text(stringResource(Res.string.relative_unlinked_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (target.relations.size > 1) ChipRow(target.relations.map { it to relationLabel(it) }, relation) { relation = it }

                // Kind bei mehreren Partnerschaften: aus welcher Verbindung?
                if (relation == "child" && target.families.size > 1) {
                    Text(stringResource(Res.string.relative_child_of), style = MaterialTheme.typography.labelMedium)
                    val options = target.families.map { it.first to (it.second ?: stringResource(Res.string.unknown_person)) }
                    ChipRow(options, family.orEmpty()) { family = it }
                }

                Field(given, { given = it }, Res.string.field_given)
                Field(surname, { surname = it }, Res.string.field_surname)
                if (weitereAngaben && spitzname) Field(nickname, { nickname = it }, Res.string.name_part_nickname)
                if (dubletten.isNotEmpty()) {
                    Text(stringResource(Res.string.relative_exists), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    dubletten.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(d.name + if (d.lifespan.isNotBlank()) "  (${d.lifespan})" else "", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            if (onLink != null) TextButton(onClick = { onLink(d, relation, family.takeIf { relation == "child" }) }) { Text(stringResource(Res.string.relative_link_instead)) }
                        }
                    }
                }

                // Vater und Mutter haben ihr Geschlecht schon durch die Beziehung
                if (relation != "father" && relation != "mother") {
                    val sexes = listOf(
                        "M" to stringResource(Res.string.sex_male),
                        "F" to stringResource(Res.string.sex_female),
                        "U" to stringResource(Res.string.sex_unknown),
                    )
                    ChipRow(sexes, sex) { sexWahl = it }
                    if (sexVorschlag != null) Text(stringResource(Res.string.relative_sex_suggested), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (weitereAngaben) Field(occupation, { occupation = it }, Res.string.desk_ev_occupation)

                // Am PC je Akt eine Linie und eine Ueberschrift: Taufort und Heiratsdatum lesen sich sonst wie ein Block (Issue 96)
                AktGruppe(Res.string.desk_ev_birth)
                DateInput(birthDate, Res.string.field_birth_date)
                PlaceField(birthPlace, { birthPlace = it }, Res.string.field_birth_place, suggestPlaces)

                // In der Reihenfolge des Lebens: Geburt, Taufe, Heirat, Tod
                if (weitereAngaben) {
                    AktGruppe(Res.string.desk_ev_baptism)
                    DateInput(baptismDate, Res.string.field_baptism_date)
                    PlaceField(baptismPlace, { baptismPlace = it }, Res.string.field_baptism_place, suggestPlaces)
                }
                if (relation == "spouse") {
                    AktGruppe(Res.string.desk_ev_marriage)
                    DateInput(marriageDate, Res.string.field_marriage_date)
                    PlaceField(marriagePlace, { marriagePlace = it }, Res.string.field_marriage_place, suggestPlaces)
                }
                AktGruppe(Res.string.desk_ev_death)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dead, onCheckedChange = { dead = it })
                    Text(stringResource(Res.string.field_deceased))
                }
                // Am PC stehen Datum und Ort des Todes immer da, wie bei Geburt und Taufe; der Haken ist nur fuer "verstorben, mehr nicht bekannt"
                if (dead || weitereAngaben) {
                    DateInput(deathDate, Res.string.field_death_date)
                    PlaceField(deathPlace, { deathPlace = it }, Res.string.field_death_place, suggestPlaces)
                }
                if (weitereAngaben && tot) {
                    AktGruppe(Res.string.desk_ev_burial)
                    ChipRow(listOf("BURI" to stringResource(Res.string.desk_ev_burial), "CREM" to stringResource(Res.string.desk_ev_cremation)), burialTag) { burialTag = it }
                    val buri = burialTag == "BURI"
                    DateInput(burialDate, if (buri) Res.string.field_burial_date else Res.string.field_cremation_date)
                    PlaceField(burialPlace, { burialPlace = it }, if (buri) Res.string.field_burial_place else Res.string.field_cremation_place, suggestPlaces)
                }
            }
        },
        confirmButton = {
            DialogKnopf(enabled = (given.isNotBlank() || surname.isNotBlank()) && birthDate.result != null &&
                    ((!dead && !weitereAngaben) || deathDate.result != null) && (relation != "spouse" || marriageDate.result != null) &&
                    (!weitereAngaben || baptismDate.result != null && (!tot || burialDate.result != null)),
                onClick = {
                    onSave(
                        AddIndividualRequest(
                            relation = relation,
                            relativeTo = person.xref.takeIf { !frei },
                            family = family.takeIf { relation == "child" },
                            given = given.trim(),
                            surname = surname.trim(),
                            sex = sex,
                            birthDate = birthDate.result?.ifEmpty { null },
                            birthPlace = birthPlace.trim().ifEmpty { null },
                            dead = tot,
                            deathDate = deathDate.result?.takeIf { tot }?.ifEmpty { null },
                            deathPlace = deathPlace.trim().takeIf { tot }?.ifEmpty { null },
                            marriageDate = marriageDate.result?.takeIf { relation == "spouse" }?.ifEmpty { null },
                            marriagePlace = marriagePlace.trim().takeIf { relation == "spouse" }?.ifEmpty { null },
                            facts = if (!weitereAngaben) null else weitereFakten(
                                baptismDate.result.orEmpty(), baptismPlace, occupation,
                                burialTag.takeIf { tot }, burialDate.result.orEmpty(), burialPlace,
                            ),
                            nickname = nickname.trim().takeIf { weitereAngaben && spitzname }?.ifEmpty { null },
                        )
                    )
                }, text = stringResource(Res.string.action_create), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_cancel)) },
    )
    }
}

/**
 * Ob "In webtrees oeffnen" Sinn hat. Beim Stammbaum auf diesem PC nicht: der Browser zeigte nur die Anmeldeseite des
 * eingebauten Servers, fuer die der Nutzer keine Zugangsdaten kennt (Issue 112). Am Handy immer moeglich.
 */
object WebtreesImBrowser { var moeglich by mutableStateOf(true) }

/** Zaehlt die offenen Dialoge eines PC-Fensters: solange einer offen ist, schliesst Esc nur ihn, nicht das Fenster. */
class OffeneDialoge { var zahl = 0 }

val LocalOffeneDialoge = androidx.compose.runtime.compositionLocalOf<OffeneDialoge?> { null }

/**
 * Die weiteren Angaben einer neuen Person als Ereignisse fuer AddIndividual: Taufe (CHR), Beruf (OCCU) und Begraebnis
 * (BURI) oder Einaescherung (CREM, [bestattung] null = nicht verstorben). Leere Angaben fallen weg; null, wenn nichts bleibt.
 */
internal fun weitereFakten(
    taufDatum: String, taufOrt: String, beruf: String, bestattung: String?, bestattungDatum: String, bestattungOrt: String,
): List<FactRequest>? = buildList {
    fun ereignis(tag: String, datum: String, ort: String) {
        if (datum.isNotBlank() || ort.isNotBlank()) add(FactRequest(tag = tag, date = datum.trim().ifEmpty { null }, place = ort.trim().ifEmpty { null }))
    }
    ereignis("CHR", taufDatum, taufOrt)
    if (beruf.isNotBlank()) add(FactRequest(tag = "OCCU", value = beruf.trim()))
    if (bestattung != null) ereignis(bestattung, bestattungDatum, bestattungOrt)
}.ifEmpty { null }

/** Beschriftung einer Beziehung (child | spouse | father | mother) - auch fuer die "+"-Kaestchen im Baum. */
@Composable
fun relationLabel(relation: String): String = stringResource(
    when (relation) {
        "father" -> Res.string.rel_father
        "mother" -> Res.string.rel_mother
        "spouse" -> Res.string.rel_partner
        else -> Res.string.rel_child
    }
)

/**
 * Knopf in der Knopfleiste eines Dialogs: am PC ein Knopf des Bausatzes ([haupt] = der bestaetigende, hervorgehoben),
 * am Handy der gewohnte Textknopf.
 */
@Composable
fun DialogKnopf(onClick: () -> Unit, text: String, enabled: Boolean = true, haupt: Boolean = false) {
    val teile = LocalDeskTeile.current
    // Symbol nach der Bedeutung des Knopfs (Speichern, Abbrechen, Loeschen), sonst keines
    val symbol = if (de.bgghome.webtrees.nativ.desk.LocalFinger.current) null else when (text) {
        stringResource(Res.string.action_save) -> "speichern"
        stringResource(Res.string.action_cancel) -> "abbrechen"
        stringResource(Res.string.action_delete) -> "loeschen"
        else -> null
    }
    when {
        teile == null -> TextButton(onClick = onClick, enabled = enabled) { Text(text) }
        haupt -> teile.HauptKnopf(text, onClick, enabled, symbol)
        else -> teile.Knopf(text, onClick, enabled, symbol)
    }
}

/** Name der Person, zu der die geoeffneten Dialoge gehoeren; am PC steht er hinter dem Titel. null = kein Zusatz. */
val LocalDialogPerson = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/** Name des farbigen Symbols in der Titelleiste der Dialoge am PC; null = das allgemeine Blatt. */
val LocalDialogSymbol = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/** Reihenfolge der Dialogknoepfe am PC: true = bestaetigender Knopf ganz rechts (GNOME), false = links davon Abbrechen (Windows). */
val LocalHauptKnopfRechts = androidx.compose.runtime.staticCompositionLocalOf { false }


/**
 * Der Dialog der App. Am Handy der Material-Dialog wie gehabt ("Abbrechen" vor "OK"); am Desktop in der
 * Windows-Reihenfolge - erst die Bestaetigung, dann "Abbrechen", beide rechts.
 */
@Composable
internal fun WtAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    /** Am Desktop breiter als die 560 dp des Material-Dialogs - fuer zweispaltige Dialoge, die sonst rollen muessten. */
    breite: androidx.compose.ui.unit.Dp? = null,
) {
    if (LocalDeskMode.current && LocalDeskTeile.current != null) {
        // Solange der Dialog offen ist, gehoert Esc ihm und nicht dem Fenster darunter (Issue 108)
        val offene = LocalOffeneDialoge.current
        androidx.compose.runtime.DisposableEffect(offene) { offene?.let { it.zahl++ }; onDispose { offene?.let { it.zahl-- } } }
        // PC: Rahmen des Bausatzes - Titelleiste in Akzentfarbe, Inhalt, darunter abgesetzt die Knopfleiste
        val colors = MaterialTheme.colorScheme
        // Mit dem Finger (Tablet) der Dialog von Material: runde Flaeche, Titel als Ueberschrift, Knoepfe unten am Ende
        if (de.bgghome.webtrees.nativ.desk.LocalFinger.current) {
            androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest,
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                androidx.compose.material3.Surface(
                    shape = androidx.compose.material3.AlertDialogDefaults.shape, color = colors.surface, shadowElevation = 6.dp,
                    modifier = Modifier.padding(16.dp).widthIn(min = 420.dp, max = breite ?: 620.dp),
                ) {
                    Column(Modifier.padding(24.dp)) {
                        title?.let {
                            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                val zuPerson = LocalDialogPerson.current
                                androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.headlineSmall) { it() }
                                if (!zuPerson.isNullOrBlank()) Text(
                                    " – $zuPerson", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                        }
                        text?.let { Box(Modifier.weight(1f, fill = false)) { it() } }
                        Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                            dismissButton?.invoke(); confirmButton()
                        }
                    }
                }
            }
            return
        }
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            androidx.compose.material3.Surface(
                shape = MaterialTheme.shapes.medium, color = colors.background, shadowElevation = 12.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
                modifier = Modifier.padding(16.dp).widthIn(min = 420.dp, max = breite ?: 620.dp),
            ) {
                Column {
                    title?.let {
                        Row(Modifier.fillMaxWidth().background(colors.primary).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Symbol, Titel und dahinter die Person; der Titel hat beim Platz Vorrang, der Name wird gekuerzt
                            LocalDeskTeile.current?.Symbol(LocalDialogSymbol.current ?: "blatt", 22)
                            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                            val zuPerson = LocalDialogPerson.current
                            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colors.onPrimary) {
                                androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) { it() }
                                if (!zuPerson.isNullOrBlank()) Text(
                                    " – $zuPerson", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                        }
                    }
                    text?.let { Box(Modifier.weight(1f, fill = false).padding(horizontal = 16.dp, vertical = 12.dp)) { it() } }
                    androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                        if (LocalHauptKnopfRechts.current) { dismissButton?.invoke(); confirmButton() } else { confirmButton(); dismissButton?.invoke() }
                    }
                }
            }
        }
    } else if (LocalDeskMode.current && breite != null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.material3.AlertDialogDefaults.shape, color = androidx.compose.material3.AlertDialogDefaults.containerColor,
                tonalElevation = androidx.compose.material3.AlertDialogDefaults.TonalElevation,
                modifier = Modifier.widthIn(max = breite).padding(16.dp),
            ) {
                Column(Modifier.padding(24.dp)) {
                    title?.let {
                        androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.headlineSmall) { Box(Modifier.padding(bottom = 16.dp)) { it() } }
                    }
                    text?.let { Box(Modifier.weight(1f, fill = false)) { it() } }
                    Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        if (LocalHauptKnopfRechts.current) { dismissButton?.invoke(); confirmButton() } else { confirmButton(); dismissButton?.invoke() }
                    }
                }
            }
        }
    } else if (LocalDeskMode.current && dismissButton != null) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = title, text = text,
            confirmButton = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (LocalHauptKnopfRechts.current) { dismissButton(); confirmButton() } else { confirmButton(); dismissButton() }
            } },
        )
    } else {
        // Handy: Fenster laesst der Tastatur Platz, der Inhalt rollt (Issue 34); am PC wirkt beides nicht.
        AlertDialog(onDismissRequest = onDismissRequest, confirmButton = confirmButton, dismissButton = dismissButton, title = title, text = text,
            modifier = Modifier.imePadding(), properties = tastaturDialog())
    }
}

/** Die Heiratsart, wie der Server sie annimmt (er schreibt daraus webtrees' Form CIVIL, RELIGIOUS ...). */
private fun typSchluessel(art: de.bgghome.webtrees.nativ.data.Heiratsart): String = when (art) {
    de.bgghome.webtrees.nativ.data.Heiratsart.Standesamtlich -> "civil"
    de.bgghome.webtrees.nativ.data.Heiratsart.Kirchlich -> "religious"
    de.bgghome.webtrees.nativ.data.Heiratsart.Partnerschaft -> "partners"
    de.bgghome.webtrees.nativ.data.Heiratsart.OhneTrauschein -> "common law"
}

/** Am PC: Knopf "Grosses Fenster ..." unter einem Textfeld; der Text wird dort geschrieben und zurueckgegeben. */
@Composable
internal fun GrossesFensterKnopf(titel: String, text: String, onUebernehmen: (String) -> Unit) {
    val teile = LocalDeskTeile.current ?: return
    var gross by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        teile.SchlichtKnopf(stringResource(Res.string.note_big_window), { gross = true }, true)
    }
    if (gross) teile.TextFenster(titel, text, { gross = false }) { onUebernehmen(it); gross = false }
}
