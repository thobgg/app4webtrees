package de.bgghome.webtrees.nativ.ui

import org.jetbrains.compose.resources.StringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.data.DateForm
import de.bgghome.webtrees.nativ.data.DatePart
import de.bgghome.webtrees.nativ.data.DateQualifier
import de.bgghome.webtrees.nativ.data.GedcomDate
import kotlinx.coroutines.delay

// Die Eingabefelder der Formulare: Text, Auswahl-Chips, Ort mit Vorschlaegen, Datum zum Auswaehlen.

/** Liefert zu einem angefangenen Ortsnamen passende Orte des Baums (AppViewModel.placeSuggestions). */
typealias PlaceSuggest = suspend (String) -> List<String>

/** So lange wird nach dem letzten Tastendruck gewartet, bevor nach Orten gefragt wird - sonst eine Anfrage je Buchstabe. */
private const val PLACE_DEBOUNCE_MS = 300L

/** Textfeld ueber die volle Breite - die Formulare hier bestehen fast nur daraus. */
@Composable
internal fun Field(value: String, onChange: (String) -> Unit, label: StringResource, hint: StringResource? = null, minLines: Int = 1) {
    // Am PC: Beschriftung links, eckiges Feld rechts (in engen Formularen klein darueber), Hinweis klein darunter
    val teile = LocalDeskTeile.current
    if (teile != null) {
        val feld = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                teile.Feld(value, onChange, Modifier.fillMaxWidth(), minLines)
                hint?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (LocalFeldBeschriftungOben.current) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            feld()
        } else DeskZeile(stringResource(label), oben = minLines > 1 || hint != null) { feld() }
        return
    }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(stringResource(label)) },
        supportingText = hint?.let { { Text(stringResource(it)) } },
        singleLine = minLines == 1, minLines = minLines, modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    // Fliessend statt feste Dreierreihe: lange Woerter ("desconocido") brachen sonst nach jedem Buchstaben um (Issue 34).
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (key, label) ->
            FilterChip(selected = selected == key, onClick = { onSelect(key) }, label = { Text(label, maxLines = 1, softWrap = false) })
        }
    }
}

// ─── Ort ──────────────────────────────────────────────────────────────

/**
 * Ortsfeld mit Vorschlagsliste aus den Orten des Baums - so bleiben Schreibweisen einheitlich
 * ("Hannover, Niedersachsen, Deutschland" statt dreier Varianten). Ohne suggest ein einfaches Textfeld.
 */
/**
 * Die Eingabe in der Schreibweise eines vorhandenen Orts: stimmt sie ganz oder ab einer hoeheren Ebene mit einem bekannten
 * Ort ueberein, nur nicht in Gross- und Kleinschreibung, kommt dessen Schreibweise zurueck; die Ebenen davor bleiben, wie
 * sie getippt sind. null, wenn nichts zu aendern ist - auch, wenn es die getippte Schreibweise selbst schon gibt.
 */
internal fun ortSchreibweise(eingabe: String, bekannte: List<String>): String? {
    fun glatt(s: String) = s.split(',').map(String::trim).filter(String::isNotEmpty)
    val ebenen = glatt(eingabe)
    val orte = bekannte.map { glatt(it).joinToString(", ") }
    for (i in ebenen.indices) {
        val rest = ebenen.drop(i).joinToString(", ")
        if (rest in orte) return null
        val treffer = orte.firstOrNull { it.equals(rest, ignoreCase = true) } ?: continue
        return (ebenen.take(i) + treffer).joinToString(", ")
    }
    return null
}

@Composable
internal fun PlaceField(value: String, onChange: (String) -> Unit, label: StringResource, suggest: PlaceSuggest?, hint: StringResource? = null) {
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    // Was vorbelegt war oder gerade aus der Liste kam, muss nicht noch einmal nachgeschlagen werden.
    var settled by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        val query = value.trim()

        if (suggest == null || value == settled || query.length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        // Tippt man weiter, bricht Compose diesen Block hier ab und startet ihn mit dem neuen Wert.
        delay(PLACE_DEBOUNCE_MS)
        val treffer = suggest(query)
        // Gibt es den Ort oder seine uebergeordneten Ebenen schon in anderer Gross-/Kleinschreibung, gilt die vorhandene
        // Schreibweise - sonst entstuende "pas-de-calais, france" neben "Pas-de-Calais, France" (Issue 113)
        val ober = query.substringAfter(',', "").trim()
        val bekannte = treffer + if (ober.length >= 2) suggest(ober) else emptyList()
        val vorhanden = ortSchreibweise(query, bekannte)
        if (vorhanden != null) { settled = vorhanden; onChange(vorhanden); suggestions = emptyList(); return@LaunchedEffect }
        suggestions = treffer.filter { it != query }
    }

    val ortOeffnen = LocalPlaceOpener.current
    Box {
        // Immer derselbe Aufbau, damit das Feld beim ersten Buchstaben den Fokus behaelt; das Symbol (wie das
        // Dialog-Symbol hinter dem Ortsfeld) oeffnet den Ort in der Ortsverwaltung - nur am Desktop
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(value, onChange, label, hint) }
            if (ortOeffnen != null && value.isNotBlank()) IconButton(onClick = { ortOeffnen(value.trim()) }) {
                Icon(Icons.Default.Place, stringResource(Res.string.desk_place_open), tint = MaterialTheme.colorScheme.primary)
            }
        }
        // Nicht fokussierbar, damit die Tastatur offen bleibt und man einfach weitertippen kann.
        DropdownMenu(
            expanded = suggestions.isNotEmpty(),
            onDismissRequest = { suggestions = emptyList() },
            properties = PopupProperties(focusable = false),
        ) {
            suggestions.forEach { place ->
                DropdownMenuItem(
                    text = { Text(place) },
                    onClick = { settled = place; onChange(place); suggestions = emptyList() },
                )
            }
        }
    }
}

// ─── Datum ────────────────────────────────────────────────────────────

/**
 * Zustand eines Datumsfelds. Normal wird ausgewaehlt (Genauigkeit, Tag, Monat, Jahr); Daten, die sich so nicht
 * abbilden lassen (Kalender, FROM/TO, INT ...), und alle Daten von Servern vor API-Stufe 8 werden als Text bearbeitet.
 *
 * gedcom:      das gespeicherte Datum im GEDCOM-Format (DateJson.gedcom), falls der Server es liefert
 * displayText: sonst die Anzeige des Servers ("12. März 1890") - wird nur als Text angeboten, nie zurueckgerechnet
 */
@Stable
class DateInputState(gedcom: String, displayText: String) {

    private val initialForm: DateForm? = when {
        gedcom.isNotEmpty() -> DateForm.fromGedcom(gedcom)
        displayText.isEmpty() -> DateForm()
        else -> null
    }

    var form by mutableStateOf(initialForm ?: DateForm())
    var textMode by mutableStateOf(initialForm == null)
        private set
    var text by mutableStateOf(if (initialForm != null) "" else gedcom.ifEmpty { displayText })

    /** Das Datum fuer den Server: GEDCOM, "" = kein Datum, null = so nicht speicherbar (Formular unvollstaendig). */
    val result: String?
        get() = if (textMode) GedcomDate.fromInput(text) else form.toGedcom()

    private val initialResult = result
    private val anfangsText = text
    private val anfangsTextMode = textMode
    private val gespeichert = gedcom.trim()

    /**
     * Beim Aendern wird das Datum nur gesendet, wenn es sich wirklich geaendert hat. Steht auf dem Server eine Form,
     * die kein GEDCOM ist ("JUNI 1882"), und wurde das Feld angefasst, zaehlt auch die bereinigte Schreibweise
     * ("JUN 1882") als Aenderung - sonst liesse sich ein solches Datum nie richtigstellen.
     */
    val changed: Boolean get() = result != initialResult ||
        (gespeichert.isNotEmpty() && (text != anfangsText || textMode != anfangsTextMode) && result != null && result != gespeichert)

    /** Tag, den es im Kalender nicht gibt (31. April, 29. Februar ohne Schaltjahr) - Hinweis, kein Verbot. */
    val unmoeglich: Boolean get() = datumUnmoeglich(result)

    /** Ob sich der eingetippte Text ins Formular uebernehmen laesst. */
    val canPick: Boolean get() = DateForm.fromGedcom(GedcomDate.fromInput(text)) != null

    fun pick() {
        DateForm.fromGedcom(GedcomDate.fromInput(text))?.let { form = it; textMode = false }
    }

    fun type() {
        // Ein halb ausgefuelltes Formular hat noch kein GEDCOM - dann bleibt der vorige Text stehen.
        form.toGedcom()?.let { text = it }
        textMode = true
    }
}

/**
 * Ob ein GEDCOM-Datum einen Tag nennt, den es nicht gibt - dieselbe Regel wie in der Pruefung (Gibt es Daten, die es
 * nicht gibt?). Julianische und andere Kalender (@#D...@) bleiben ungeprueft.
 */
fun datumUnmoeglich(gedcom: String?): Boolean {
    val g = gedcom?.trim()?.uppercase().orEmpty()
    if (g.isEmpty() || "@#" in g) return false
    return Regex("(\\d{1,2}) (JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC) (\\d{1,4})").findAll(g).any { m ->
        val (t, mon, j) = m.destructured
        val monat = DatePart.MONTHS.indexOf(mon) + 1
        t.toInt() !in 1..de.bgghome.webtrees.nativ.pruefung.PruefDatum.tageImMonat(j.toInt(), monat)
    }
}

@Composable
internal fun rememberDateInput(gedcom: String = "", displayText: String = ""): DateInputState =
    remember { DateInputState(gedcom, displayText) }

/** Datumsfeld wie in gaengigen Stammbaum-Apps: Genauigkeit oben rechts, darunter Tag · Monat · Jahr, bei "zwischen" zweimal. */
@Composable
internal fun DateInput(state: DateInputState, label: StringResource) {
    val teile = LocalDeskTeile.current
    if (teile != null && !LocalFeldBeschriftungOben.current) { DeskDatum(state, label, teile); return }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (!state.textMode) QualifierMenu(state.form.qualifier) { state.form = state.form.copy(qualifier = it) }
        }

        if (state.textMode) {
            Field(state.text, { state.text = it }, Res.string.fact_date, hint = Res.string.date_hint)
        } else {
            DatePartRow(state.form.first) { state.form = state.form.copy(first = it) }
            if (state.form.qualifier.zweiDaten) {
                Text(stringResource(if (state.form.qualifier == DateQualifier.FROM_TO) Res.string.date_to else Res.string.date_and), style = MaterialTheme.typography.labelMedium)
                DatePartRow(state.form.second) { state.form = state.form.copy(second = it) }
            }
        }

        if (state.unmoeglich) Text(
            stringResource(Res.string.date_impossible),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (!state.textMode) DateSummary(state.form) }
            if (!state.textMode) {
                TextButton(onClick = state::type) { Text(stringResource(Res.string.date_as_text)) }
            } else if (state.canPick) {
                TextButton(onClick = state::pick) { Text(stringResource(Res.string.date_pick)) }
            }
        }
    }
}

@Composable
private fun QualifierMenu(selected: DateQualifier, onSelect: (DateQualifier) -> Unit) {
    var open by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { open = true }) {
            Text(qualifierLabel(selected))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DateQualifier.entries.forEach { q ->
                DropdownMenuItem(text = { Text(qualifierLabel(q)) }, onClick = { onSelect(q); open = false })
            }
        }
    }
}

@Composable
private fun qualifierLabel(q: DateQualifier): String = stringResource(
    when (q) {
        DateQualifier.EXACT -> Res.string.date_exact
        DateQualifier.ABOUT -> Res.string.date_about
        DateQualifier.CALCULATED -> Res.string.date_calculated
        DateQualifier.ESTIMATED -> Res.string.date_estimated
        DateQualifier.FROM_TO -> Res.string.date_from_to
        DateQualifier.BEFORE -> Res.string.date_before
        DateQualifier.AFTER -> Res.string.date_after
        DateQualifier.BETWEEN -> Res.string.date_between
    }
)

/** Tag · Monat · Jahr. Tag und Jahr nur Ziffern; der Monat kommt aus einer Liste, damit es keine Tippfehler gibt. */
@Composable
private fun DatePartRow(part: DatePart, onChange: (DatePart) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DigitsField(part.day, maxLength = 2, Res.string.date_day, Modifier.weight(0.8f)) { onChange(part.copy(day = it)) }
        MonthField(part.month, Modifier.weight(1.5f)) { onChange(part.copy(month = it)) }
        DigitsField(part.year, maxLength = 4, Res.string.date_year, Modifier.weight(1f)) { onChange(part.copy(year = it)) }
    }
}

@Composable
private fun DigitsField(value: String, maxLength: Int, label: StringResource, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onChange(input.filter(Char::isDigit).take(maxLength)) },
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun MonthField(month: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val names = stringArrayResource(Res.array.date_months)
    var open by remember { mutableStateOf(false) }

    Box(modifier) {
        OutlinedTextField(
            value = if (month in 1..12) names[month - 1] else "",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.date_month)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // Ein nur lesbares Textfeld nimmt keine Tipps an - eine durchsichtige Flaeche darueber oeffnet die Liste.
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.date_month_unknown)) }, onClick = { onChange(0); open = false })
            names.forEachIndexed { index, name ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onChange(index + 1); open = false })
            }
        }
    }
}

/** Das Datum in Worten ("um März 1850"), damit man sieht, was gespeichert wird - oder was noch fehlt. */
@Composable
private fun DateSummary(form: DateForm) {
    val gedcom = form.toGedcom()

    when {
        gedcom == null -> Text(
            stringResource(Res.string.date_incomplete),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
        gedcom.isNotEmpty() -> {
            val first = describe(form.first)
            val text = when (form.qualifier) {
                DateQualifier.EXACT -> first
                DateQualifier.ABOUT -> stringResource(Res.string.date_text_about, first)
                DateQualifier.CALCULATED -> stringResource(Res.string.date_text_calculated, first)
                DateQualifier.ESTIMATED -> stringResource(Res.string.date_text_estimated, first)
                DateQualifier.FROM_TO -> if (form.second.isEmpty) stringResource(Res.string.date_text_from, first) else stringResource(Res.string.date_text_from_to, first, describe(form.second))
                DateQualifier.BEFORE -> stringResource(Res.string.date_text_before, first)
                DateQualifier.AFTER -> stringResource(Res.string.date_text_after, first)
                DateQualifier.BETWEEN -> stringResource(Res.string.date_text_between, first, describe(form.second))
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun describe(part: DatePart): String {
    val month = if (part.month in 1..12) stringArrayResource(Res.array.date_months)[part.month - 1] else ""
    val year = part.year.trim()

    return when {
        month.isEmpty() -> year
        part.day.isBlank() -> stringResource(Res.string.date_text_month, month, year)
        else -> stringResource(Res.string.date_text_day, part.day.trim().toInt(), month, year)
    }
}


// ─── PC: Beschriftung links, Feld rechts ──────────────────────────────

/** Eine Zeile im Dialog am PC: links die Beschriftung mit Doppelpunkt in fester Spalte, rechts das Feld. */
@Composable
internal fun DeskZeile(label: String, oben: Boolean = false, inhalt: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = if (oben) Alignment.Top else Alignment.CenterVertically) {
        Text(label.trimEnd(':') + ":", Modifier.width(DESK_FELD_BESCHRIFTUNG.dp).padding(end = 8.dp, top = if (oben) 5.dp else 0.dp),
            style = MaterialTheme.typography.bodyMedium, maxLines = 3)
        Box(Modifier.weight(1f)) { inhalt() }
    }
}

/** Ueberschrift einer Feldgruppe in grossen Dialogen (Ereignis, Wann, Wo ...). */
@Composable
internal fun DeskGruppe(titel: String) {
    if (LocalDeskTeile.current == null) return
    Text(titel, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
}

private const val DESK_GENAUIGKEIT = 130

/** Datum am PC: Genauigkeit als Auswahl und Tag, Monat, Jahr in einer Zeile, darunter, was gespeichert wird. */
@Composable
private fun DeskDatum(state: DateInputState, label: StringResource, teile: DeskTeile) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (state.textMode) {
            DeskZeile(stringResource(label), oben = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    teile.Feld(state.text, { state.text = it }, Modifier.fillMaxWidth(), 1)
                    Text(stringResource(Res.string.date_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            // Genauigkeit und Datum in einer Zeile: so ist klar, wozu die Genauigkeit gehoert
            DeskZeile(stringResource(label)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        teile.Auswahl(qualifierLabel(state.form.qualifier), { open = true }, Modifier.width(DESK_GENAUIGKEIT.dp))
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            DateQualifier.entries.forEach { q -> DropdownMenuItem(text = { Text(qualifierLabel(q)) }, onClick = { state.form = state.form.copy(qualifier = q); open = false }) }
                        }
                    }
                    DeskDatumTeil(state.form.first, teile) { state.form = state.form.copy(first = it) }
                }
            }
            if (state.form.qualifier.zweiDaten)
                DeskZeile(stringResource(if (state.form.qualifier == DateQualifier.FROM_TO) Res.string.date_to else Res.string.date_and)) {
                    Row { androidx.compose.foundation.layout.Spacer(Modifier.width((DESK_GENAUIGKEIT + 6).dp)); DeskDatumTeil(state.form.second, teile) { state.form = state.form.copy(second = it) } }
                }
        }
        Row(Modifier.fillMaxWidth().padding(start = DESK_FELD_BESCHRIFTUNG.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!state.textMode) DateSummary(state.form)
                if (state.unmoeglich) Text(stringResource(Res.string.date_impossible), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (!state.textMode) teile.SchlichtKnopf(stringResource(Res.string.date_as_text), state::type, true)
            else if (state.canPick) teile.SchlichtKnopf(stringResource(Res.string.date_pick), state::pick, true)
        }
    }
}

/** Tag · Monat · Jahr am PC: schmale Felder; der Monat laesst sich tippen (Zahl, Kuerzel, Name) oder aus der Liste waehlen. */
@Composable
private fun DeskDatumTeil(part: DatePart, teile: DeskTeile, onChange: (DatePart) -> Unit) {
    val names = stringArrayResource(Res.array.date_months)
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        teile.Feld(part.day, { onChange(part.copy(day = it.filter(Char::isDigit).take(2))) }, Modifier.width(52.dp), 1)
        Box {
            val name = if (part.month in 1..12) names[part.month - 1] else ""
            // Solange getippt wird, bleibt das Getippte stehen ("1" kann noch "12" werden); beim Verlassen steht der Name da.
            var getippt by remember { mutableStateOf<String?>(null) }
            teile.AuswahlFeld(getippt ?: name, { t ->
                getippt = t
                DatePart.monatAus(t, names)?.let { m -> if (m != part.month) onChange(part.copy(month = m)) }
            }, { getippt = null; open = true }, Modifier.width(150.dp).onFocusChanged { if (!it.hasFocus) getippt = null }, stringResource(Res.string.date_month))
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.date_month_unknown)) }, onClick = { onChange(part.copy(month = 0)); open = false })
                names.forEachIndexed { index, name -> DropdownMenuItem(text = { Text(name) }, onClick = { onChange(part.copy(month = index + 1)); open = false }) }
            }
        }
        teile.Feld(part.year, { onChange(part.copy(year = it.filter(Char::isDigit).take(4))) }, Modifier.width(72.dp), 1)
    }
}
