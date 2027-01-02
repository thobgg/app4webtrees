package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.aufDiesemServer
import de.bgghome.webtrees.nativ.api.rechtsseiten
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.StringResource
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.Sprache
import de.bgghome.webtrees.nativ.res.*

/** Ab dieser Breite: seitliche Leiste und Profil dauerhaft neben dem Baum (Tablet, aufgeklapptes Foldable). */
private val WIDE_MIN_WIDTH = 840.dp

/** Ab dieser kuerzeren Seite gilt ein Geraet als Tablet (Groessenklasse „mittel“ von Android beginnt bei 600 dp). */
private val TABLET_MIN_SEITE = 600.dp

private data class NavItem(val section: Section, val label: StringResource, val icon: ImageVector)

// Baum und Fotos haben eigene Zeichen (Icons.kt), der Rest kommt aus dem Material-Grundsatz.
private val NAV = listOf(
    NavItem(Section.Home, Res.string.nav_home, Icons.Default.Home),
    NavItem(Section.Tree, Res.string.nav_tree, TreeIcon),
    NavItem(Section.Search, Res.string.nav_search, Icons.Default.Search),
    NavItem(Section.Photos, Res.string.nav_photos, PhotoIcon),
)

@Composable
fun AppRoot(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    var webUrl by remember { mutableStateOf<String?>(null) }
    var voll by remember { mutableStateOf(viewModel.settings.vollAnsicht) }
    // Ob das Geraet die vollstaendige Ansicht zeigen kann (breit genug, Schreibrecht) - vom Hauptbildschirm gemeldet
    var vollMoeglich by remember { mutableStateOf(false) }
    // Nachschlagen (Quellen, Orte): Seiten als Stapel ueber dem Hauptbildschirm, Zurueck nimmt die oberste weg
    val nachschlag = remember { androidx.compose.runtime.mutableStateListOf<Nachschlag>() }

    BackHandler(enabled = webUrl != null || nachschlag.isNotEmpty() || viewModel.canGoBack()) {
        if (webUrl != null) webUrl = null else if (nachschlag.isNotEmpty()) nachschlag.removeAt(nachschlag.lastIndex) else viewModel.back(taste = true)
    }

    webUrl?.let { url ->
        WebFallbackScreen(url = url, onClose = { webUrl = null; viewModel.refresh() })
        return
    }

    // Die Betrachter liegen ueber allem: Vollbild, eigene Zurueck-Behandlung (BackHandler oben). Meldungen
    // ("Beschriftung geschrieben", Fehler) brauchen hier eine eigene Snackbar - die des Hauptbildschirms ist verdeckt.
    // In der vollstaendigen Ansicht des grossen Tablets stehen sie neben dem Personenblatt (VollAnsicht), nicht darueber.
    if (!(voll && vollMoeglich)) {
        state.pdf?.let { pdf ->
            WithMessages(state, viewModel) { PdfViewer(pdf, onClose = viewModel::closePdf, onOpenWeb = { webUrl = it }) }
            return
        }
        state.viewer?.let { viewer ->
            WithMessages(state, viewModel) { HauptBetrachter(state, viewModel, viewer) }
            return
        }
    }

    // Kopplungs-Link: erst bestaetigen lassen - er kann von jeder Webseite kommen.
    state.pendingConnect?.let { request ->
        ConfirmDialog(
            title = stringResource(Res.string.connect_confirm_title),
            text = stringResource(
                Res.string.connect_confirm_text,
                request.url,
                request.user.ifEmpty { "–" },
                request.tree.ifEmpty { "–" },
            ),
            confirm = stringResource(Res.string.connect_confirm_action),
            onDismiss = viewModel::cancelConnect,
            onConfirm = viewModel::confirmConnect,
        )
    }

    // Geteilter Link (Teilen-Menue anderer Apps): im richtigen Baum die Person, Quelle oder webtrees-Seite oeffnen
    val sharedLink = state.sharedLink
    LaunchedEffect(sharedLink, state.screen, state.tree?.name) {
        if (sharedLink == null || state.screen != Screen.Main) return@LaunchedEffect
        val tree = state.tree ?: return@LaunchedEffect
        if (tree.name != sharedLink.tree) {
            // Baumwechsel behaelt den Link; der Effekt laeuft danach mit dem neuen Baum erneut
            val ziel = state.info?.trees?.firstOrNull { it.name == sharedLink.tree }
            if (ziel == null) viewModel.sharedLinkOtherTree() else viewModel.chooseTree(ziel)
            return@LaunchedEffect
        }
        viewModel.sharedLinkHandled()
        nachschlag.clear()
        webUrl = null
        when (sharedLink.type) {
            "INDI" -> viewModel.openPerson(sharedLink.xref, viewModel.layoutWide)
            "SOUR" -> if (viewModel.quellenNachschlagbar) nachschlag.add(Nachschlag.Quelle(sharedLink.xref)) else webUrl = sharedLink.url
            else -> webUrl = sharedLink.url
        }
    }

    if (state.screen == Screen.Main && nachschlag.isNotEmpty()) {
        WithMessages(state, viewModel) {
            androidx.compose.runtime.CompositionLocalProvider(LocalNachschlagen provides { nachschlag.add(it) }) {
                NachschlagSeite(nachschlag.last(), state, viewModel, onOeffnen = { nachschlag.add(it) },
                    onZurueck = { nachschlag.removeAt(nachschlag.lastIndex) },
                    // Person gewaehlt: zum Profil, die Nachschlage-Seiten schliessen
                    onPerson = { xref -> nachschlag.clear(); viewModel.select(xref) },
                    onWeb = { webUrl = it })
            }
        }
        return
    }

    when (state.screen) {
        Screen.Loading -> LoadingScreen()
        Screen.Setup -> SetupScreen(state, onQr = { viewModel.connectQr(it) }) { url, basicAuth -> viewModel.submitUrl(url, basicAuth) }
        Screen.Login -> LoginScreen(state, viewModel.versionName, viewModel::login, viewModel::continueAsGuest, viewModel::changeServer)
        Screen.Trees -> TreesScreen(state, viewModel::chooseTree, viewModel::logout, viewModel::showLogin, onCancel = if (state.tree != null) viewModel::cancelTreePicker else null)
        Screen.Main -> {
            // Im Lebenslauf: Quellenverweise und Ortsnamen oeffnen die Nachschlage-Seiten (am Desktop eigene Fenster)
            val oeffnen: (Nachschlag) -> Unit = { nachschlag.add(it) }
            androidx.compose.runtime.CompositionLocalProvider(
                LocalNachschlagen provides oeffnen,
                LocalSourceOpener provides (if (viewModel.quellenNachschlagbar) ({ x: String -> oeffnen(Nachschlag.Quelle(x)) }) else null),
                LocalPlaceOpener provides (if (viewModel.orteNachschlagbar) ({ n: String -> oeffnen(Nachschlag.Ort(n)) }) else null),
            ) {
                // Grosses Tablet, Schreibrecht: auf Wunsch die vollstaendige Ansicht; die Wahl bleibt gemerkt
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    // Nach dem Geraet, nicht nach der Lage: ein Tablet (kuerzere Seite ab 600 dp) behaelt die vollstaendige Ansicht auch hochkant,
                    // ein Handy bekommt sie nie - auch quer nicht
                    val kannVoll = !LocalDeskMode.current && minOf(maxWidth, maxHeight) >= TABLET_MIN_SEITE && state.tree?.canEdit == true && vollInErprobung(viewModel.versionName)
                    androidx.compose.runtime.SideEffect { vollMoeglich = kannVoll }
                    if (kannVoll && voll) WithMessages(state, viewModel) {
                        de.bgghome.webtrees.nativ.desk.VollAnsicht(state, viewModel, openWeb = { webUrl = it }, onEinfach = { voll = false; viewModel.settings.vollAnsicht = false })
                    } else androidx.compose.runtime.CompositionLocalProvider(
                        LocalVollAnsicht provides (if (kannVoll) ({ voll = true; viewModel.settings.vollAnsicht = true }) else null),
                    ) { MainScreen(state, viewModel, openWeb = { webUrl = it }) }
                }
            }
        }
    }
}

/** Solange die vollstaendige Ansicht erprobt wird, gibt es sie nur in der Testfassung ("-test") und in Entwicklerlaeufen. */
private fun vollInErprobung(version: String) = version.endsWith("-test") || version == "dev"

/** Der Bildbetrachter der App mit allem, was er am Bild aendern kann (Beschriftung, Gesichter, Drehung). */
@Composable
internal fun HauptBetrachter(state: UiState, viewModel: AppViewModel, viewer: ViewerState) {
    PhotoViewer(
        viewer, onIndex = viewModel::viewerMoved, onClose = viewModel::closeViewer, onOpenWeb = null,
        canEdit = viewModel::canEditExif, editing = state.exifEditing, suggestPersons = viewModel.personSuggestions(),
        onEdit = viewModel::editExif, onCancelEdit = viewModel::cancelExif, onSaveExif = viewModel::writeExif,
        kannGesichterBearbeiten = viewModel::kannGesichterBearbeiten,
        gesichterBearbeiten = { e, fertig -> GesichterBearbeiten(e, viewModel, fertig) },
        kannDrehungSpeichern = viewModel::kannDrehungSpeichern, onDrehungSpeichern = viewModel::drehungSpeichern,
    )
}

/** Schaltet auf die vollstaendige Ansicht um; null, wo es sie nicht gibt (Handy, schmales Fenster, kein Schreibrecht, PC). */
val LocalVollAnsicht = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Inhalt mit eigener Snackbar fuer die einmaligen Meldungen aus dem View-Model. */
@Composable
private fun WithMessages(state: UiState, viewModel: AppViewModel, content: @Composable () -> Unit) {
    val snackbar = remember { SnackbarHostState() }

    // Fehler mit Einzelheiten als Dialog (MeldungDialog), alles andere kurz in der Snackbar.
    LaunchedEffect(state.message, state.messageDetails) {
        if (state.messageDetails == null) state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    if (state.message != null && state.messageDetails != null) MeldungDialog(state.message, state.messageDetails, viewModel::messageShown)

    Box(Modifier.fillMaxSize()) {
        content()
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
private fun MainScreen(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message, state.messageDetails) {
        if (state.messageDetails == null) state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    if (state.message != null && state.messageDetails != null) MeldungDialog(state.message, state.messageDetails, viewModel::messageShown)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_MIN_WIDTH
        // Handy im Querformat: die Hoehe ist knapp, darum die untere Leiste flach (Symbol und Wort nebeneinander)
        val flach = !wide && maxHeight < 480.dp
        LaunchedEffect(wide) { viewModel.setWide(wide) }

        // Vollbild-Baum und (am Handy) die Profilseite bekommen den ganzen Bildschirm.
        val chrome = !state.treeFullscreen && !(state.profileOpen && !wide)
        // Neue Nachrichten und wartende Freigaben als Zahl am Reiter Start - sonst uebersieht man sie im Baum
        val offen = viewModel.unreadMessages().size + state.pending.size

        androidx.compose.runtime.CompositionLocalProvider(LocalFlach provides flach) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!wide && chrome && flach) {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth().height(44.dp).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))) {
                                NAV.forEach { item ->
                                    val an = state.section == item.section
                                    Row(
                                        Modifier.weight(1f).fillMaxHeight().clickable { viewModel.setSection(item.section) },
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Row(
                                            Modifier.clip(RoundedCornerShape(16.dp)).background(if (an) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent).padding(horizontal = 14.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            NavSymbol(item, offen)
                                            Text(stringResource(item.label), style = MaterialTheme.typography.labelLarge, fontWeight = if (an) FontWeight.SemiBold else FontWeight.Normal)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (!wide && chrome) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV.forEach { item ->
                            NavigationBarItem(
                                selected = state.section == item.section, onClick = { viewModel.setSection(item.section) },
                                icon = { NavSymbol(item, offen) }, label = { Text(stringResource(item.label)) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Row(Modifier.padding(padding).fillMaxSize()) {
                if (wide && chrome) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV.forEach { item ->
                            NavigationRailItem(
                                selected = state.section == item.section, onClick = { viewModel.setSection(item.section) },
                                icon = { NavSymbol(item, offen) }, label = { Text(stringResource(item.label)) },
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Column(Modifier.weight(1f).fillMaxSize()) {
                    if (state.busy && state.section != Section.Tree) LinearProgressIndicator(Modifier.fillMaxWidth())

                    when (state.section) {
                        Section.Home -> HomeSection(state, viewModel, openWeb)
                        Section.Tree -> TreeSection(state, viewModel, wide, openWeb)
                        Section.Search -> SearchSection(state, viewModel, openWeb)
                        Section.Photos -> PhotosSection(state, viewModel, openWeb)
                    }
                }
            }
        }
        }
    }

    // Verwandte hinzufuegen - aus dem Profil oder von der "+"-Lasche einer Karte.
    // Die Dialoge haengen hier oben, weil am Handy das Profil gar nicht offen sein muss.
    val detail = state.detail
    if (state.addRelativeFor != null && detail != null && detail.person.xref == state.addRelativeFor && !state.loadingDetail) {
        RelativeDialog(
            target = RelativeTarget.of(detail),
            suggestPlaces = viewModel.placeSuggestions(),
            onDismiss = viewModel::addRelativeHandled,
            onSave = { viewModel.addRelativeHandled(); viewModel.addRelative(it) },
            // Dublettenwarnung wie am PC: gleichnamige Personen zeigen und statt neu anzulegen anfuegen
            suche = { q -> state.tree?.let { t -> runCatching { viewModel.client.individuals(t.name, q, 1).data }.getOrNull() }.orEmpty() },
            onLink = { p, rel, fam ->
                viewModel.addRelativeHandled()
                viewModel.linkRelative(de.bgghome.webtrees.nativ.api.LinkRequest(p.xref, rel, detail.person.xref, fam))
            },
        )
    }
}

/** Das Drei-Punkte-Menue, in allen Bereichen gleich. */
@Composable
fun MainMenu(state: UiState, viewModel: AppViewModel, openWeb: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var spracheWaehlen by remember { mutableStateOf(false) }

    // Benachrichtigungen brauchen ab Android 13 eine Erlaubnis - sie wird erst beim Einschalten erfragt.
    val askNotifications = rememberNotificationPermission { viewModel.setReminders(true) }

    if (spracheWaehlen) SpracheDialog(onDismiss = { spracheWaehlen = false }, onChosen = { viewModel.refresh() })

    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.action_menu)) }

        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.action_reload)) }, onClick = { open = false; viewModel.refresh() })
            DropdownMenuItem(text = { Text(stringResource(Res.string.menu_language_ellipsis)) }, onClick = { open = false; spracheWaehlen = true })
            // Nachschlagen (nur am Handy/Tablet; am Desktop stehen Quellen und Orte im Menue Ansicht)
            LocalNachschlagen.current?.let { oeffnen ->
                if (viewModel.quellenNachschlagbar) DropdownMenuItem(text = { Text(stringResource(Res.string.desk_sources_window)) }, onClick = { open = false; oeffnen(Nachschlag.QuellenListe) })
                if (viewModel.orteNachschlagbar) DropdownMenuItem(text = { Text(stringResource(Res.string.desk_places_window)) }, onClick = { open = false; oeffnen(Nachschlag.OrteListe) })
                if (viewModel.tasksSupported) DropdownMenuItem(text = { Text(stringResource(Res.string.desk_tasks_window)) }, onClick = { open = false; oeffnen(Nachschlag.Aufgaben) })
            }
            if (viewModel.anniversariesSupported && viewModel.kannErinnern) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (state.reminders) Res.string.menu_reminders_off else Res.string.menu_reminders_on)) },
                    onClick = {
                        open = false
                        if (state.reminders) viewModel.setReminders(false) else askNotifications()
                    },
                )
            }
            if ((state.info?.trees?.size ?: 0) > 1) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.menu_switch_tree)) }, onClick = { open = false; viewModel.showTreePicker() })
            }
            LocalVollAnsicht.current?.let { umschalten ->
                DropdownMenuItem(text = { Text(stringResource(Res.string.view_full)) }, onClick = { open = false; umschalten() })
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.menu_open_web)) },
                onClick = { open = false; openWeb(state.detail?.person?.url ?: state.baseUrl) },
            )
            if (state.info?.user?.loggedIn == true) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.menu_sign_out_user, state.info.user.userName)) },
                    onClick = { open = false; viewModel.logout() },
                )
            } else {
                DropdownMenuItem(text = { Text(stringResource(Res.string.action_sign_in)) }, onClick = { open = false; viewModel.showLogin() })
            }
            // Impressum, Datenschutzerklaerung des Betreibers (ab Stufe 70). Seiten auf dem webtrees-Server oeffnen in der
            // webtrees-Ansicht der App, die die Anmeldung mitbringt - der Browser bekaeme bei einem Baum nur fuer Angemeldete
            // einen Fehler. Adressen ausserhalb gehen in den Browser.
            val rechtsseiten = state.info.rechtsseiten()
            if (rechtsseiten.isNotEmpty()) {
                val browser = androidx.compose.ui.platform.LocalUriHandler.current
                HorizontalDivider()
                rechtsseiten.forEach { seite ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(seite.title)
                                Text(stringResource(Res.string.legal_operator), style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        onClick = {
                            open = false
                            if (aufDiesemServer(seite.url, state.baseUrl)) openWeb(seite.url) else runCatching { browser.openUri(seite.url) }
                        },
                    )
                }
            }

            // Wer und welche Fassung - hilft bei Rueckfragen ("welche Version hast du?"). Nur Anzeige, kein Knopf.
            HorizontalDivider()
            DropdownMenuItem(
                enabled = false,
                onClick = {},
                text = {
                    Column {
                        Text(
                            stringResource(Res.string.menu_about, LocalAppName.current, viewModel.versionName),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(stringResource(Res.string.app_author), style = MaterialTheme.typography.labelSmall)
                        // Beide Server-Module, jedes mit Namen: api4webtrees immer, Sammlungen nur, wo das Archiv antwortet.
                        state.info?.module?.takeIf { it.isNotEmpty() }?.let { module ->
                            Text(stringResource(Res.string.menu_about_module, "api4webtrees $module"), style = MaterialTheme.typography.labelSmall)
                        }
                        state.archive?.modul?.takeIf { it.isNotEmpty() }?.let { module ->
                            Text(stringResource(Res.string.menu_about_module, "Sammlungen $module"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
            )
        }
    }
}

/** Symbol eines Reiters, am Reiter Start mit roter Zahl fuer neue Nachrichten und wartende Freigaben. */
@Composable
private fun NavSymbol(item: NavItem, offen: Int) {
    if (item.section == Section.Home && offen > 0) {
        androidx.compose.material3.BadgedBox(badge = { androidx.compose.material3.Badge { Text(offen.toString()) } }) {
            Icon(item.icon, contentDescription = null)
        }
    } else {
        Icon(item.icon, contentDescription = null)
    }
}
