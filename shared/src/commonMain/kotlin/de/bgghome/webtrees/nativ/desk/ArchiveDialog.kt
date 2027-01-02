package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.api.API_REPOSITORY
import de.bgghome.webtrees.nativ.api.API_REPOSITORY_FIELDS
import de.bgghome.webtrees.nativ.api.RepositoryDetail
import de.bgghome.webtrees.nativ.api.RepositoryRequest
import de.bgghome.webtrees.nativ.api.RepositorySummary
import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.DialogKnopf
import de.bgghome.webtrees.nativ.ui.Field
import de.bgghome.webtrees.nativ.ui.WtAlertDialog
import de.bgghome.webtrees.nativ.ui.meldung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Die Archive (Aufbewahrungsorte, GEDCOM REPO) des Stammbaums: links alle mit der Zahl ihrer Quellen, rechts das
 * gewaehlte mit Adresse, Telefon, E-Mail, Webadresse, Notizen und seinen Quellen. Ein Klick auf eine Quelle zeigt
 * sie in der Quellenverwaltung. Anlegen und Aendern mit Bearbeitungsrecht; die Angaben ausser dem Namen schreibt
 * der Server erst ab API_REPOSITORY_FIELDS.
 */
@Composable
fun ArchiveDialog(tree: String, viewModel: AppViewModel, canEdit: Boolean, openWeb: (String) -> Unit, onQuelle: (String) -> Unit, onDismiss: () -> Unit, vorwahl: String? = null) {
    val info = viewModel.state.value.info
    var neu by remember { mutableIntStateOf(0) }
    var gewaehlt by remember { mutableStateOf(vorwahl) }
    var bearbeiten by remember { mutableStateOf<Pair<String?, RepositoryDetail?>?>(null) }
    val liste by produceState<List<RepositorySummary>?>(null, tree, neu) {
        value = withContext(Dispatchers.IO) { runCatching { viewModel.client.repositories(tree).repositories }.getOrDefault(emptyList()) }
    }
    val wahl = gewaehlt ?: liste?.firstOrNull()?.xref
    val detail by produceState<RepositoryDetail?>(null, tree, wahl, neu) {
        value = null
        if (wahl != null && info.hat(API_REPOSITORY)) value = withContext(Dispatchers.IO) { runCatching { viewModel.client.repository(tree, wahl) }.getOrNull() }
    }
    val farben = MaterialTheme.colorScheme
    val finger = LocalFinger.current
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.desk_repos_title)) },
        text = {
            Row(Modifier.width(900.dp).height(480.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // ── Liste ──
                // Mit dem Finger teilt sich die Breite anteilig - hochkant bliebe neben 300 dp zu wenig fuer das Archiv
                Column((if (finger) Modifier.weight(0.6f) else Modifier.width(300.dp)).verticalScroll(rememberScrollState())) {
                    if (liste?.isEmpty() == true) Text(stringResource(Res.string.desk_repos_none), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                    liste.orEmpty().forEach { r ->
                        Row(Modifier.fillMaxWidth().background(if (r.xref == wahl) farben.primary.copy(alpha = 0.14f) else farben.surface)
                            .zielHoehe().clickable { gewaehlt = r.xref }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = if (finger) Alignment.CenterVertically else Alignment.Top) {
                            Text(r.name.ifBlank { r.xref }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (r.xref == wahl) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${r.uses}", style = MaterialTheme.typography.labelMedium, color = farben.onSurfaceVariant)
                        }
                    }
                }
                VerticalDivider(color = farben.outlineVariant)
                // ── Das gewaehlte Archiv ──
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val kurz = liste?.firstOrNull { it.xref == wahl }
                    val d = detail
                    if (kurz != null) SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(d?.name?.ifBlank { null } ?: kurz.name.ifBlank { kurz.xref }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            @Composable
                            fun Zeile(label: StringResource, wert: String, link: Boolean = false) {
                                if (wert.isBlank()) return
                                Row(verticalAlignment = if (finger && link) Alignment.CenterVertically else Alignment.Top) {
                                    Text(stringResource(label), Modifier.width(120.dp), style = MaterialTheme.typography.bodyMedium, color = farben.onSurfaceVariant)
                                    Text(wert, if (link) Modifier.zielHoehe().clickable { openWeb(if ("://" in wert) wert else "https://$wert") }
                                        .then(if (finger) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier) else Modifier,
                                        style = MaterialTheme.typography.bodyMedium, color = if (link) farben.primary else farben.onSurface)
                                }
                            }
                            Zeile(Res.string.desk_repo_address, d?.address ?: kurz.address)
                            Zeile(Res.string.desk_repo_phone, d?.phone.orEmpty())
                            Zeile(Res.string.desk_repo_email, d?.email.orEmpty())
                            Zeile(Res.string.desk_repo_www, d?.www.orEmpty(), link = true)
                            d?.notes.orEmpty().forEach { Zeile(Res.string.desk_tab_notes, it) }
                        }
                    }
                    if (d != null) {
                        Text(stringResource(Res.string.desk_repo_sources, d.sources.size + d.moreSources), Modifier.padding(top = 10.dp),
                            style = MaterialTheme.typography.labelLarge, color = farben.onSurfaceVariant)
                        d.sources.forEach { q ->
                            Text(q.title.ifBlank { q.xref } + q.callNumber.takeIf(String::isNotBlank)?.let { "  ·  $it" }.orEmpty(),
                                Modifier.fillMaxWidth().zielHoehe().clickable { onQuelle(q.xref); onDismiss() }
                                    .then(if (finger) Modifier.wrapContentHeight(Alignment.CenterVertically) else Modifier).padding(vertical = 3.dp),
                                style = MaterialTheme.typography.bodyMedium, color = farben.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        breite = 960.dp,
        confirmButton = { DialogKnopf(onClick = onDismiss, text = stringResource(Res.string.action_close), haupt = true) },
        dismissButton = if (!canEdit) null else ({
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogKnopf(onClick = { bearbeiten = null to null }, text = stringResource(Res.string.desk_repo_new))
                val kurz = liste?.firstOrNull { it.xref == wahl }
                if (kurz != null && (detail?.canEdit ?: kurz.canEdit)) DialogKnopf(onClick = {
                    bearbeiten = kurz.xref to (detail ?: RepositoryDetail(xref = kurz.xref, name = kurz.name, address = kurz.address))
                }, text = stringResource(Res.string.action_edit))
            }
        }),
    )
    bearbeiten?.let { (xref, alt) ->
        // Ohne Einzelabruf (aelterer Server) kennt das Programm Telefon, E-Mail und Webadresse nicht - dann nur der Name
        ArchivBearbeiten(tree, xref, alt, viewModel, felder = info.hat(API_REPOSITORY_FIELDS) && (xref == null || detail != null),
            onDismiss = { bearbeiten = null }, onSaved = { x -> gewaehlt = x; neu++ })
    }
}

/**
 * Was sich an einem Archiv geaendert hat - nur das geht an den Server; beim Anlegen alles Ausgefuellte. Der Name geht
 * immer mit: der Server verlangt ihn auch beim Aendern.
 */
internal fun archivAnfrage(alt: RepositoryDetail?, name: String, adresse: String, telefon: String, email: String, www: String, felder: Boolean): RepositoryRequest {
    fun f(neu: String, altW: String?) = neu.trim().takeIf { if (alt == null) it.isNotEmpty() else it != altW.orEmpty().trim() }
    return RepositoryRequest(
        name = name.trim(),
        address = if (felder) f(adresse, alt?.address) else null, phone = if (felder) f(telefon, alt?.phone) else null,
        email = if (felder) f(email, alt?.email) else null, www = if (felder) f(www, alt?.www) else null,
    )
}

@Composable
private fun ArchivBearbeiten(
    tree: String, xref: String?, alt: RepositoryDetail?, viewModel: AppViewModel, felder: Boolean,
    onDismiss: () -> Unit, onSaved: (String) -> Unit,
) {
    var name by remember { mutableStateOf(alt?.name.orEmpty()) }
    var adresse by remember { mutableStateOf(alt?.address.orEmpty()) }
    var telefon by remember { mutableStateOf(alt?.phone.orEmpty()) }
    var email by remember { mutableStateOf(alt?.email.orEmpty()) }
    var www by remember { mutableStateOf(alt?.www.orEmpty()) }
    var speichert by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    WtAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (xref == null) Res.string.desk_repo_new else Res.string.desk_repo_edit).removeSuffix(" …")) },
        text = {
            Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(name, { name = it }, Res.string.desk_repo_name)
                if (felder) {
                    Field(adresse, { adresse = it }, Res.string.desk_repo_address, minLines = 3)
                    Field(telefon, { telefon = it }, Res.string.desk_repo_phone)
                    Field(email, { email = it }, Res.string.desk_repo_email)
                    Field(www, { www = it }, Res.string.desk_repo_www)
                } else Text(stringResource(Res.string.desk_repo_needs_api), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                fehler?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            DialogKnopf(enabled = name.isNotBlank() && !speichert, onClick = {
                speichert = true; fehler = null
                scope.launch {
                    runCatching { viewModel.client.saveRepository(tree, xref, archivAnfrage(alt, name, adresse, telefon, email, www, felder)).xref.ifEmpty { xref.orEmpty() } }
                        .onSuccess { onSaved(it); onDismiss() }
                        .onFailure { fehler = meldung(it); speichert = false }
                }
            }, text = stringResource(Res.string.action_save), haupt = true)
        },
        dismissButton = { DialogKnopf(onClick = onDismiss, enabled = !speichert, text = stringResource(Res.string.action_cancel)) },
    )
}
