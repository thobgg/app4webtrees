package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.data.Kalender
import de.bgghome.webtrees.nativ.data.Kirchenjahr
import de.bgghome.webtrees.nativ.res.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/*
 * Werkzeuge im Menue Extras: Datumsrechner (Abstand, Geburtsdatum aus Alter, ein Datum umrechnen) und Kirchenjahr
 * (Sonntage und Feste eines Jahres, Name -> Datum, Datum -> Name). Reine Rechnung auf diesem PC, kein Server noetig.
 */

/** Wochentag in der Programmsprache (1 = Montag). */
private fun wochentagName(n: Int): String = DayOfWeek.of(n).getDisplayName(TextStyle.FULL, Locale.getDefault())
private fun wochentage(): List<String> = (1..7).map(::wochentagName)

private fun kopieren(text: String) = runCatching { inZwischenablage(text) }

/**
 * Ein Datum aus einem Feld des Datumsrechners: wie getippt im gewaehlten Kalender, sonst ein Datum des franzoesischen
 * Revolutionskalenders ("2 thermidor an 3") - dann gilt sein gregorianischer Tag.
 */
internal fun rechnerDatum(text: String, julianisch: Boolean): Kalender.Datum? =
    Kalender.lesen(text, julianisch) ?: Kalender.republikLesen(text)?.let { Kalender.ausJd(it.jd(), false) }

/** Datum mit Wochentag und (bei julianisch) dem gregorianischen Gegenstueck. */
private fun beschreibung(d: Kalender.Datum): String {
    val wt = wochentagName(Kalender.wochentag(d.jd()))
    return if (d.julianisch) "$d ($wt) · ${Kalender.umrechnen(d)} greg." else "$d ($wt)"
}

@Composable
private fun DatumFeld(titel: String, text: String, julianisch: Boolean, onText: (String) -> Unit, onJulianisch: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(text, onText, label = { Text(titel) }, singleLine = true, modifier = Modifier.width(240.dp))
        Checkbox(julianisch, onJulianisch)
        Text(stringResource(Res.string.desk_date_julian), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Ueberschrift(text: String) =
    Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Ergebnis(text: String?, fehler: Boolean = false) {
    if (text.isNullOrBlank()) return
    SelectionContainer {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (fehler) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ZahlFeld(titel: String, wert: String, onWert: (String) -> Unit) =
    OutlinedTextField(wert, { onWert(it.filter(Char::isDigit).take(4)) }, label = { Text(titel) }, singleLine = true, modifier = Modifier.width(110.dp))

@Composable
fun DatumsrechnerFenster(onClose: () -> Unit) {
    Arbeitsfenster(onCloseRequest = onClose, title = stringResource(Res.string.desk_tool_date).removeSuffix(" …"), name = "fenster_datumsrechner", breite = 720, hoehe = 760,
        onPreviewKeyEvent = { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onClose(); true } else false }) {
        DeskTheme { DatumsrechnerInhalt(onClose) }
    }
}

/** Inhalt des Datumsrechners ohne Fensterrahmen. */
@Composable
fun DatumsrechnerInhalt(onClose: () -> Unit) {
    run {
        run {
            val ungueltig = stringResource(Res.string.desk_date_invalid)
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.desk_date_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                // ── Abstand ──
                Ueberschrift(stringResource(Res.string.desk_date_diff))
                var a by remember { mutableStateOf("") }; var aJ by remember { mutableStateOf(false) }
                var b by remember { mutableStateOf("") }; var bJ by remember { mutableStateOf(false) }
                DatumFeld(stringResource(Res.string.desk_date_first), a, aJ, { a = it }, { aJ = it })
                DatumFeld(stringResource(Res.string.desk_date_second), b, bJ, { b = it }, { bJ = it })
                val da = rechnerDatum(a, aJ); val db = rechnerDatum(b, bJ)
                if (a.isNotBlank() && b.isNotBlank()) {
                    if (da == null || db == null) Ergebnis(ungueltig, true)
                    else {
                        val ab = Kalender.abstand(da, db)
                        Ergebnis((if (ab.negativ) "− " else "") + stringResource(Res.string.desk_date_result_diff, ab.jahre, ab.monate, ab.tage) +
                            " · " + pluralStringResource(Res.plurals.desk_date_days_total, ab.tageGesamt, ab.tageGesamt))
                        Text(beschreibung(da) + "  →  " + beschreibung(db), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // ── Geburt aus Alter ──
                Ueberschrift(stringResource(Res.string.desk_date_birth))
                var tod by remember { mutableStateOf("") }; var todJ by remember { mutableStateOf(false) }
                var jj by remember { mutableStateOf("") }; var mm by remember { mutableStateOf("") }
                var ww by remember { mutableStateOf("") }; var tt by remember { mutableStateOf("") }
                DatumFeld(stringResource(Res.string.desk_date_death), tod, todJ, { tod = it }, { todJ = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZahlFeld(stringResource(Res.string.desk_date_years), jj) { jj = it }
                    ZahlFeld(stringResource(Res.string.desk_date_months), mm) { mm = it }
                    ZahlFeld(stringResource(Res.string.desk_date_weeks), ww) { ww = it }
                    ZahlFeld(stringResource(Res.string.desk_date_days), tt) { tt = it }
                }
                Text(stringResource(Res.string.desk_date_birth_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (tod.isNotBlank()) {
                    val dt = rechnerDatum(tod, todJ)
                    if (dt == null) Ergebnis(ungueltig, true)
                    else if (jj.toIntOrNull() != null && listOf(mm, ww, tt).all { it.isBlank() }) {
                        // Nur Jahre ("25 Jahre alt"): der Tag ist offen, also das Jahr und die Spanne, in der die Geburt liegt
                        val (von, bis) = Kalender.geburtSpanne(dt, jj.toInt())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Ergebnis(stringResource(Res.string.desk_date_born_about, bis.jahr, von.toString(), bis.toString()))
                            TextButton(onClick = { kopieren((if (dt.julianisch) "@#DJULIAN@ " else "") + "CAL ${bis.jahr}") }) { Text(stringResource(Res.string.desk_date_copy)) }
                        }
                    }
                    else if (listOf(jj, mm, ww, tt).any { it.isNotBlank() }) {
                        val geb = Kalender.geburt(dt, jj.toIntOrNull() ?: 0, mm.toIntOrNull() ?: 0, ww.toIntOrNull() ?: 0, tt.toIntOrNull() ?: 0)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Ergebnis(stringResource(Res.string.desk_date_born) + " " + beschreibung(geb))
                            TextButton(onClick = { kopieren(geb.gedcom()) }) { Text(stringResource(Res.string.desk_date_copy)) }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // ── Ein Datum ──
                Ueberschrift(stringResource(Res.string.desk_date_single))
                var e by remember { mutableStateOf("") }; var eJ by remember { mutableStateOf(false) }
                DatumFeld(stringResource(Res.string.desk_date_date), e, eJ, { e = it }, { eJ = it })
                Text(stringResource(Res.string.desk_date_hint_french), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (e.isNotBlank()) {
                    // Auch ein Datum des Revolutionskalenders: dann gilt sein gregorianischer Tag
                    val d = rechnerDatum(e, eJ)
                    if (d == null) Ergebnis(ungueltig, true)
                    else {
                        val anders = Kalender.umrechnen(d)
                        // Aus dem Revolutionskalender getippt: zuerst der gregorianische Tag, um den es geht
                        if (Kalender.lesen(e, eJ) == null) Feld(stringResource(Res.string.desk_date_gregorian_cal).replaceFirstChar { it.uppercase() }, d.toString())
                        Feld(stringResource(Res.string.desk_date_weekday), wochentagName(Kalender.wochentag(d.jd())))
                        Feld(stringResource(Res.string.desk_date_other), "$anders " + stringResource(if (anders.julianisch) Res.string.desk_date_julian else Res.string.desk_date_gregorian_cal))
                        Kalender.republikanisch(d.jd())?.let { r ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Feld(stringResource(Res.string.calendar_french), r.toString())
                                TextButton(onClick = { kopieren(r.gedcom()) }) { Text(stringResource(Res.string.desk_date_copy)) }
                            }
                        }
                        Feld(stringResource(Res.string.desk_date_jd), d.jd().toString())
                        // Die Namen der Sonntage sind die deutschen des Kirchenjahrs: nur im deutschen Programm
                        if (Locale.getDefault().language == "de")
                            Feld(stringResource(Res.string.desk_date_church), Kirchenjahr.benennen(d, wochentage = wochentage()).joinToString("\n").ifBlank { "–" })
                        TextButton(onClick = { kopieren(d.gedcom()) }) { Text(stringResource(Res.string.desk_date_copy)) }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f))
                    if (!LocalFinger.current) TextButton(onClick = onClose) { Text(stringResource(Res.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun Feld(titel: String, wert: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(titel, Modifier.width(200.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(wert, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
fun KirchenjahrFenster(onClose: () -> Unit) {
    Arbeitsfenster(onCloseRequest = onClose, title = stringResource(Res.string.desk_tool_church).removeSuffix(" …"), name = "fenster_kirchenjahr", breite = 900, hoehe = 820,
        onPreviewKeyEvent = { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onClose(); true } else false }) {
        DeskTheme { KirchenjahrInhalt(onClose) }
    }
}

/** Auswahlpunkt mit Text in der Kopfzeile des Kirchenjahrs; mit dem Finger trifft man die ganze Zeile in Zielhoehe. */
@Composable
private fun KirchenWahl(text: String, an: Boolean, onClick: () -> Unit) {
    val finger = LocalFinger.current
    Row(if (finger) Modifier.zielHoehe().clickable(onClick = onClick) else Modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioButton(an, onClick); Text(text)
    }
}

/** Inhalt des Kirchenjahr-Fensters ohne Fensterrahmen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KirchenjahrInhalt(onClose: () -> Unit, startJahr: Int = java.time.LocalDate.now().year) {
    run {
        run {
            var jahrText by rememberSaveable { mutableStateOf(startJahr.toString()) }
            var julianisch by rememberSaveable { mutableStateOf(false) }
            var katholisch by rememberSaveable { mutableStateOf(false) }
            var suche by remember { mutableStateOf("") }
            var frage by remember { mutableStateOf("") }
            val jahr = jahrText.toIntOrNull()?.takeIf { it in 300..4000 }
            val farben = MaterialTheme.colorScheme
            Column(Modifier.fillMaxSize().background(farben.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val finger = LocalFinger.current
                val blaettern: @Composable () -> Unit = {
                    TextButton(onClick = { jahr?.let { jahrText = (it - 1).toString() } }) { Text("◀") }
                    OutlinedTextField(jahrText, { jahrText = it.filter(Char::isDigit).take(4) }, label = { Text(stringResource(Res.string.desk_church_year)) },
                        singleLine = true, modifier = Modifier.width(110.dp))
                    TextButton(onClick = { jahr?.let { jahrText = (it + 1).toString() } }) { Text("▶") }
                }
                val kalender: @Composable () -> Unit = {
                    KirchenWahl(stringResource(Res.string.desk_date_gregorian_cal), !julianisch) { julianisch = false }
                    KirchenWahl(stringResource(Res.string.desk_date_julian), julianisch) { julianisch = true }
                }
                val konfession: @Composable () -> Unit = {
                    KirchenWahl(stringResource(Res.string.desk_church_protestant), !katholisch) { katholisch = false }
                    KirchenWahl(stringResource(Res.string.desk_church_catholic), katholisch) { katholisch = true }
                }
                // Mit dem Finger drei Gruppen, die bei wenig Breite (Tablet hochkant) in die naechste Zeile gehen
                if (finger) FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val mittig = Modifier.align(Alignment.CenterVertically)
                    Row(mittig, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { blaettern() }
                    Row(mittig, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { kalender() }
                    Row(mittig, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { konfession() }
                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    blaettern()
                    kalender()
                    Box(Modifier.width(12.dp))
                    konfession()
                }
                if (jahr == null) return@Column
                val o = Kirchenjahr.ostern(jahr, julianisch)
                Text(stringResource(Res.string.desk_church_easter, beschreibung(o)), style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(suche, { suche = it }, label = { Text(stringResource(Res.string.desk_church_search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (suche.isNotBlank()) {
                            val t = Kirchenjahr.suchen(suche, jahr, julianisch, katholisch)
                            if (t.isEmpty()) Text(stringResource(Res.string.desk_church_none), color = farben.onSurfaceVariant)
                            t.take(6).forEach { Ergebnis(beschreibung(it.datum) + " – " + it.name) }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(frage, { frage = it }, label = { Text(stringResource(Res.string.desk_church_name_date)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (frage.isNotBlank()) {
                            val d = Kalender.lesen(frage, julianisch)
                            if (d == null) Ergebnis(stringResource(Res.string.desk_date_invalid), true)
                            else Kirchenjahr.benennen(d, katholisch, wochentage()).ifEmpty { listOf("–") }.forEach { Ergebnis(beschreibung(d) + ": " + it) }
                        }
                    }
                }
                HorizontalDivider(color = farben.outlineVariant)
                Text(stringResource(Res.string.desk_church_all), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val tage = Kirchenjahr.tage(jahr, julianisch, katholisch)
                val zustand = rememberLazyListState()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(Modifier.fillMaxSize(), state = zustand) {
                        items(tage) { t ->
                            val ostern = t.zuOstern == 0
                            Kontextmenue(items = { listOf(Menuepunkt(de.bgghome.webtrees.nativ.Texte.t(Res.string.desk_date_copy)) { kopieren(t.datum.gedcom()) }) }) {
                                Row(Modifier.fillMaxWidth().background(if (ostern) farben.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(t.datum.toString(), Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)
                                    Text(wochentagName(Kalender.wochentag(t.datum.jd())), Modifier.width(110.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                                    Text(t.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (t.beweglich && Kalender.wochentag(t.datum.jd()) == 7) FontWeight.Medium else FontWeight.Normal)
                                    Text(t.latein, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (julianisch) Text(Kalender.umrechnen(t.datum).toString() + " greg.", Modifier.width(120.dp), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    ListenLeiste(zustand)
                }
                Text(stringResource(Res.string.desk_church_note), style = MaterialTheme.typography.bodySmall, color = farben.onSurfaceVariant)
                if (!LocalFinger.current) Row(Modifier.fillMaxWidth()) { Box(Modifier.weight(1f)); TextButton(onClick = onClose) { Text(stringResource(Res.string.action_close)) } }
            }
        }
    }
}
