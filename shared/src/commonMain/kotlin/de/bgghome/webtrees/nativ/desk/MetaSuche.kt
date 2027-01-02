package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.ui.DialogKnopf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.FactJson
import de.bgghome.webtrees.nativ.api.IndividualDetail
import de.bgghome.webtrees.nativ.data.GedcomName
import de.bgghome.webtrees.nativ.data.Ortsnamen
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.openBrowser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.net.URLEncoder

/*
 * CompGen-Meta-Suche (meta.genealogy.net): sucht einen Familiennamen, wahlweise mit Ort, gleichzeitig in GEDBAS,
 * Adressbuechern, Online-OFBs, Verlustlisten und weiteren Datenbanken des Vereins fuer Computergenealogie. Die Seite
 * nimmt die Suche als Adresse entgegen und fragt die Datenbanken im Browser ab.
 *
 * Gesendet wird nur auf Klick und nur, was der Dialog zeigt: der Familienname und auf Wunsch ein Ortsname - keine
 * Vornamen, keine Daten. Der Ort ist eine Einschraenkung, die manche Datenbanken streng nehmen und manche nicht kennen;
 * darum ist "ohne Ort" vorgewaehlt.
 *
 * Dazu die Suche bei FamilySearch, MyHeritage und Geneanet: auch sie nehmen die Suche als Adresse entgegen, das Programm
 * oeffnet nur die ausgefuellte Suchseite im Browser - ohne Schluessel und ohne Konto im Programm; angemeldet ist man dort.
 * Diese Dienste brauchen Vornamen und Jahre, sonst sind die Treffer unbrauchbar. Der Dialog zeigt vorher, was hinausgeht,
 * und fuer lebende Personen bleiben sie gesperrt. Die Adressen stehen alle hier an einer Stelle: Dienste aendern sie
 * gelegentlich ohne Ankuendigung.
 */

/** Wo gesucht wird. [nurName]: der Dienst bekommt nur den Familiennamen (und auf Wunsch den Ort). */
enum class SuchDienst(val titel: String, val nurName: Boolean) {
    CompGen("CompGen-Meta-Suche", true), FamilySearch("FamilySearch", false), MyHeritage("MyHeritage", false), Geneanet("Geneanet", false)
}

/** Was ein Dienst ausser CompGen bekommt: Vornamen, Familienname, Geburts- und Sterbejahr (0 = unbekannt). */
class SuchAngaben(val vornamen: String, val familienname: String, val geburt: Int, val tod: Int) {
    /** So zeigt es der Dialog: "Johannes Wielath · * 1749 · † 1802". */
    val anzeige: String get() = listOfNotNull("$vornamen $familienname".trim(), geburt.takeIf { it > 0 }?.let { "* $it" }, tod.takeIf { it > 0 }?.let { "† $it" }).joinToString("  ·  ")
}

/** Vornamen fuer die Suche: ohne Rufnamen-Stern und ohne Zusaetze in Anfuehrungszeichen (Spitzname, eigene Merkzeichen). */
internal fun suchVornamen(vornamen: String): String =
    vornamen.replace(Regex("[\"„“”«»][^\"„“”«»]*[\"„“”«»]"), " ").replace("*", "").trim().split(Regex("\\s+")).filter(String::isNotEmpty).joinToString(" ")

internal fun suchAngaben(d: IndividualDetail, familienname: String): SuchAngaben {
    fun jahr(vararg tags: String) = tags.firstNotNullOfOrNull { t -> d.facts.firstOrNull { it.tag == t && (it.date?.year ?: 0) > 0 }?.date?.year } ?: 0
    // Diese Dienste bekommen den Familiennamen ganz, mit Zusatz ("von Buelow", "de La Tour")
    val ganz = (listOf(d.person.surname) + d.facts.filter { it.tag == "NAME" }.map { GedcomName.aus(it.gedcomValue ?: it.value).familienname })
        .firstOrNull { metaNachname(it).equals(familienname, ignoreCase = true) }?.trim() ?: familienname
    return SuchAngaben(suchVornamen(d.person.given), ganz, jahr("BIRT", "CHR", "BAPM"), jahr("DEAT", "BURI", "CREM"))
}

/**
 * Die Kennung der Person im Stammbaum von FamilySearch (1 _FSFTID, wie webtrees sie fuehrt und wie Programme mit Abgleich
 * sie in die Datei schreiben), oder null. Nur die uebliche Form aus Buchstaben, Ziffern und Bindestrich.
 */
internal fun fsKennung(d: IndividualDetail): String? =
    d.facts.firstOrNull { it.tag == "_FSFTID" }?.let { (it.gedcomValue ?: it.value).trim().uppercase() }?.takeIf { Regex("[A-Z0-9]{3,5}-[A-Z0-9]{2,4}").matches(it) }

/** Die Seite genau dieser Person bei FamilySearch - dieselbe Adresse, die webtrees fuer die Kennung verwendet. */
internal fun fsPersonUrl(kennung: String) = "https://www.familysearch.org/tree/person/details/$kennung"

/** Die Adresse der ausgefuellten Suchseite von [dienst]; [sprache] waehlt bei Geneanet die Sprachfassung. */
internal fun dienstSucheUrl(dienst: SuchDienst, a: SuchAngaben, sprache: String = java.util.Locale.getDefault().language): String {
    fun k(s: String) = URLEncoder.encode(s.trim(), Charsets.UTF_8).replace("+", "%20")
    return when (dienst) {
        SuchDienst.CompGen -> metaSucheUrl(a.familienname)
        SuchDienst.FamilySearch -> "https://www.familysearch.org/search/record/results?q.givenName=" + k(a.vornamen) + "&q.surname=" + k(a.familienname) +
            (if (a.geburt > 0) "&q.birthLikeDate.from=${a.geburt}&q.birthLikeDate.to=${a.geburt}" else "") +
            (if (a.tod > 0) "&q.deathLikeDate.from=${a.tod}&q.deathLikeDate.to=${a.tod}" else "")
        SuchDienst.MyHeritage -> "https://www.myheritage.com/research?formId=master&formMode=1&action=query&qname=Name" +
            (if (a.vornamen.isNotEmpty()) "+fn." + k(a.vornamen) else "") + "+ln." + k(a.familienname) +
            (if (a.geburt > 0) "&qevents-event1=Event+et.birth+ey.${a.geburt}" else "") +
            (if (a.tod > 0) "&qevents-any/1event_2=Event+et.death+ey.${a.tod}" else "") + "&qevents=List"
        SuchDienst.Geneanet -> "https://" + (when (sprache) { "fr" -> "www"; "de", "nl", "es" -> sprache; else -> "en" }) +
            ".geneanet.org/fonds/individus/?size=10&nom=" + k(a.familienname) + "&prenom=" + k(a.vornamen)
    }
}

private val ZUSATZ = setOf("von", "vom", "van", "de", "der", "den", "die", "zu", "zum", "zur", "ten", "ter", "te", "du", "des", "la", "le", "di", "da", "dos", "y")

/** Der Familienname fuer die Suche: ohne Namenszusatz ("von Buelow" -> "Buelow", "van der Berg" -> "Berg"). */
internal fun metaNachname(familienname: String): String {
    val teile = familienname.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    val rest = teile.dropWhile { it.lowercase().trimEnd('\'', '’') in ZUSATZ || it.endsWith("'") || it.endsWith("’") }
    return (rest.ifEmpty { teile }).joinToString(" ").removePrefix("d'").removePrefix("d’")
}

/** Alle Familiennamen der Person (Hauptname zuerst, dann weitere Namen wie Ehename), je einmal. */
internal fun metaNamen(d: IndividualDetail): List<String> {
    val aus = d.facts.filter { it.tag == "NAME" }.map { GedcomName.aus(it.gedcomValue ?: it.value).familienname }
    return (listOf(d.person.surname) + aus).map(::metaNachname).filter { it.isNotBlank() && it != "@N.N." && it != "…" }.distinctBy { it.lowercase() }
}

private val ORT_TAGS = listOf("BIRT", "CHR", "BAPM", "MARR", "RESI", "DEAT", "BURI")

/** Ein Ortsname fuer die Suche: der erste Teil ohne Hausnummer ("Hof Nr. 3, Bienenbuettel, Uelzen" -> "Bienenbuettel"). */
internal fun metaOrt(name: String): String {
    val teile = Ortsnamen.teile(name)
    return teile.firstOrNull { t -> t.none(Char::isDigit) } ?: teile.firstOrNull().orEmpty()
}

/** Die Orte der Person mit dem Ereignis, an dem sie zuerst vorkommen: Geburt/Taufe, Heirat, Wohnort, Tod/Begraebnis. */
internal fun metaOrte(d: IndividualDetail): List<Pair<String, FactJson>> {
    val fakten = d.facts + d.spouseFamilies.flatMap { it.facts }
    return ORT_TAGS.flatMap { tag -> fakten.filter { it.tag == tag } }
        .mapNotNull { f -> f.place?.name?.let(::metaOrt)?.takeIf(String::isNotBlank)?.let { it to f } }
        .distinctBy { it.first.lowercase() }
}

/**
 * Der Titel der Quelle fuer eine Fundstelle mit der Adresse [adresse]: der Name des Dienstes, sonst der Rechnername ohne
 * "www."; null, wenn es keine Internetadresse ist.
 */
internal fun fundQuelle(adresse: String): String? {
    val a = adresse.trim()
    if (!a.startsWith("https://") && !a.startsWith("http://") || a.any(Char::isWhitespace)) return null
    val host = runCatching { java.net.URI(a).host }.getOrNull()?.lowercase()?.removePrefix("www.")?.takeIf { '.' in it } ?: return null
    fun bei(vararg enden: String) = enden.any { host == it || host.endsWith(".$it") }
    return when {
        bei("familysearch.org") -> "FamilySearch"
        host.startsWith("myheritage.") || ".myheritage." in host -> "MyHeritage"
        bei("geneanet.org") -> "Geneanet"
        bei("gedbas.genealogy.net", "gedbas.de") -> "GEDBAS"
        else -> host
    }
}

/** Woran eine Fundstelle haengen kann: Geburt, Taufe, Tod und Begraebnis der Person, soweit eingetragen. */
internal fun fundEreignisse(d: IndividualDetail): List<FactJson> =
    listOf("BIRT", "CHR", "BAPM", "DEAT", "BURI").mapNotNull { t -> d.facts.firstOrNull { it.tag == t && it.id.isNotEmpty() } }

/** Die Adresse der Ergebnisseite; Umlaute und Leerzeichen als UTF-8 kodiert. */
internal fun metaSucheUrl(nachname: String, ort: String? = null): String {
    fun k(s: String) = URLEncoder.encode(s.trim(), Charsets.UTF_8).replace("+", "%20")
    return "https://meta.genealogy.net/search?lastname=" + k(nachname) + (ort?.takeIf { it.isNotBlank() }?.let { "&placename=" + k(it) } ?: "")
}

/** Die Person, fuer die der Dialog offen ist; die Menues setzen sie, der Dialog wird im Fenster gezeichnet. */
open class MetaSucheWahl {
    var person: IndividualDetail? by mutableStateOf(null)

    fun fuer(d: IndividualDetail) { person = d }
}

/** Je Fenster eine Wahl: das Hauptfenster nimmt [MetaSuche], das Pruef-Fenster von gedaudit eine eigene. */
val LocalMetaSuche = androidx.compose.runtime.staticCompositionLocalOf<MetaSucheWahl> { MetaSuche }

object MetaSuche : MetaSucheWahl() {

    /** Aus Rechtsklick-Menues mit nur einer Kennung: die angezeigte Person nehmen oder nachladen. */
    fun fuer(viewModel: AppViewModel, xref: String) {
        val st = viewModel.uiState.value
        st.detail?.takeIf { it.person.xref == xref }?.let { fuer(it); return }
        val tree = st.tree?.name ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { viewModel.client.individual(tree, xref) }.getOrNull()?.let { fuer(it) }
        }
    }
}

@Composable
fun MetaSucheDialog(
    wahl: MetaSucheWahl = MetaSuche, vorwahl: SuchDienst = SuchDienst.CompGen,
    /** Fundstelle an der Person festhalten (Person, Ereignis oder null, Titel der Quelle, Adresse); null = nur suchen (Datei, kein Schreibrecht). */
    festhalten: ((IndividualDetail, FactJson?, String, String) -> Unit)? = null,
    zweiterSchritt: Boolean = false,
) {
    val d = wahl.person ?: return
    val namen = remember(d) { metaNamen(d) }
    val orte = remember(d) { metaOrte(d) }
    var name by remember(d) { mutableStateOf(namen.firstOrNull()) }
    var ort by remember(d) { mutableStateOf<String?>(null) }
    var dienst by remember { mutableStateOf(vorwahl) }
    val lebt = !d.person.isDead
    val angaben = remember(d, name) { suchAngaben(d, name.orEmpty()) }
    val fs = remember(d) { fsKennung(d) }
    var fsDirekt by remember(d) { mutableStateOf(true) }
    val direkt = dienst == SuchDienst.FamilySearch && fs != null && fsDirekt
    val schliessen = { wahl.person = null }
    val darfFesthalten = festhalten != null && d.canEdit
    var fund by remember(d) { mutableStateOf(zweiterSchritt) }
    // Mit dem Finger sind die Wahlzeilen hoeher: der Inhalt rollt dann, statt unten abgeschnitten zu werden
    val finger = LocalFinger.current
    if (fund && darfFesthalten) {
        var adresse by remember(d) { mutableStateOf("") }
        var ziel by remember(d) { mutableStateOf<FactJson?>(null) }
        val quelle = fundQuelle(adresse)
        WtAlertDialog(
            onDismissRequest = schliessen,
            title = { Text(stringResource(Res.string.desk_find_keep_title)) },
            text = {
                Column(Modifier.width(460.dp).then(if (finger) Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()) else Modifier), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(Res.string.desk_find_keep_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.OutlinedTextField(adresse, { adresse = it }, Modifier.width(460.dp), label = { Text(stringResource(Res.string.desk_find_keep_url)) },
                        singleLine = true, isError = adresse.isNotBlank() && quelle == null)
                    Text(stringResource(Res.string.desk_find_keep_at), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Wahl(stringResource(Res.string.desk_find_keep_person), ziel == null) { ziel = null }
                    fundEreignisse(d).forEach { f -> Wahl(listOf(f.label.ifBlank { f.tag }, f.date?.text.orEmpty()).filter(String::isNotBlank).joinToString("  ·  "), ziel?.id == f.id) { ziel = f } }
                    if (quelle != null) Text(stringResource(Res.string.desk_find_keep_source, quelle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                if (quelle != null) DialogKnopf(onClick = { festhalten!!(d, ziel, quelle, adresse.trim()); schliessen() }, text = stringResource(Res.string.desk_find_keep_save), haupt = true)
            },
            dismissButton = { DialogKnopf(onClick = schliessen, text = stringResource(Res.string.action_close)) },
        )
        return
    }
    WtAlertDialog(
        onDismissRequest = schliessen,
        title = { Text(stringResource(Res.string.desk_meta_title)) },
        text = {
            Column(Modifier.width(460.dp).then(if (finger) Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()) else Modifier), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (namen.isEmpty() && fs == null) {
                    Text(stringResource(Res.string.desk_meta_no_name), style = MaterialTheme.typography.bodyMedium)
                    return@Column
                }
                if (darfFesthalten) Text(stringResource(Res.string.desk_find_keep_link), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { fund = true }.padding(bottom = 4.dp))
                Text(stringResource(Res.string.desk_meta_where), style = MaterialTheme.typography.labelLarge)
                SuchDienst.entries.forEach { s -> Wahl(s.titel, dienst == s) { dienst = s } }
                val grau = MaterialTheme.colorScheme.onSurfaceVariant
                Text(if (dienst.nurName) stringResource(Res.string.desk_meta_text) else stringResource(Res.string.desk_meta_other_text, dienst.titel),
                    style = MaterialTheme.typography.bodySmall, color = grau, modifier = Modifier.padding(top = 6.dp))
                if (dienst == SuchDienst.FamilySearch && fs != null) {
                    Wahl(stringResource(Res.string.desk_meta_fs_open, fs), fsDirekt) { fsDirekt = true }
                    Wahl(stringResource(Res.string.desk_meta_fs_search), !fsDirekt) { fsDirekt = false }
                    if (fsDirekt) return@Column
                }
                if (!dienst.nurName && lebt) {
                    Text(stringResource(Res.string.desk_meta_living), style = MaterialTheme.typography.bodyMedium)
                    return@Column
                }
                Text(stringResource(Res.string.desk_meta_surname), style = MaterialTheme.typography.labelLarge)
                namen.forEach { n -> Wahl(n, name == n) { name = n } }
                if (dienst.nurName) {
                    Text(stringResource(Res.string.desk_meta_place), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Wahl(stringResource(Res.string.desk_meta_no_place), ort == null) { ort = null }
                    orte.forEach { (o, f) -> Wahl("$o  ·  ${f.label.ifBlank { f.tag }}", ort == o) { ort = o } }
                    if (ort != null) Text(stringResource(Res.string.desk_meta_place_hint), style = MaterialTheme.typography.bodySmall, color = grau)
                } else {
                    Text(stringResource(Res.string.desk_meta_sent), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Text(if (dienst == SuchDienst.Geneanet) "${angaben.vornamen} ${angaben.familienname}".trim() else angaben.anzeige, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (direkt || name != null && (dienst.nurName || !lebt)) DialogKnopf(onClick = {
                openBrowser(if (direkt) fsPersonUrl(fs!!) else if (dienst.nurName) metaSucheUrl(name!!, ort) else dienstSucheUrl(dienst, angaben))
                if (darfFesthalten) fund = true else schliessen()
            }, text = stringResource(Res.string.desk_meta_search), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = schliessen, text = stringResource(Res.string.action_cancel)) },
    )
}

@Composable
private fun Wahl(text: String, gewaehlt: Boolean, onClick: () -> Unit) {
    Row(Modifier.zielHoehe().clickable(onClick = onClick).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(gewaehlt, onClick)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
