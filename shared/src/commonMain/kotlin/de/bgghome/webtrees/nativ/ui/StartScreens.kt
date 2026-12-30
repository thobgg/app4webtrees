package de.bgghome.webtrees.nativ.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalUriHandler
import de.bgghome.webtrees.nativ.api.BasicAuth
import de.bgghome.webtrees.nativ.api.rechtsseiten
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*

/** Am PC ersetzt die Marke (Icon und Wortmarke) die Ueberschrift des Startbildschirms; am Handy bleibt der Programmname. */
val LocalStartKopf = compositionLocalOf<(@Composable () -> Unit)?> { null }

@Composable
private fun StartFrame(title: String, subtitle: String, error: String?, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LocalStartKopf.current?.invoke() ?: Text(title, style = MaterialTheme.typography.headlineMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                content()
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
fun LoadingScreen() {
    Surface(Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
}

@Composable
fun SetupScreen(state: UiState, onQr: (String) -> Unit = {}, onSubmit: (String, BasicAuth?) -> Unit) {
    val qrScannen = rememberQrScan(onQr)
    var url by rememberSaveable { mutableStateOf(state.baseUrl) }
    var ausAblage by rememberSaveable { mutableStateOf(false) }
    var getippt by rememberSaveable { mutableStateOf(false) }

    // Verzeichnisschutz des Webservers (.htaccess): zwei Felder, eingeklappt, solange sie niemand braucht. Sie klappen
    // von selbst auf, wenn schon Zugangsdaten gespeichert sind oder der Server gerade eine Anmeldewand gemeldet hat.
    var schutzUser by rememberSaveable { mutableStateOf(state.basicAuth?.user.orEmpty()) }
    var schutzPass by rememberSaveable { mutableStateOf(state.basicAuth?.password.orEmpty()) }
    var schutzOffen by rememberSaveable { mutableStateOf(state.basicAuth != null) }
    if (state.loginWall) schutzOffen = true
    fun abschicken() = onSubmit(url, schutzUser.trim().takeIf { it.isNotEmpty() }?.let { BasicAuth(it, schutzPass) })

    // wtWin/wtTux: Steht in der Zwischenablage eine Adresse (Knopf "Adresse kopieren" auf der Seite "App"), kommt sie
    // von selbst ins leere Feld - auch wenn sie erst kopiert wird, waehrend dieser Bildschirm schon offen ist.
    if (zwischenablageLesbar) {
        LaunchedEffect(Unit) {
            while (url.isEmpty() && !getippt) {
                val gefunden = withContext(Dispatchers.IO) { WtClient.adresseAusText(zwischenablageText()) }
                if (gefunden != null && url.isEmpty() && !getippt) {
                    url = gefunden
                    ausAblage = true
                    break
                }
                delay(1000)
            }
        }
    }

    StartFrame(
        title = LocalAppName.current,
        subtitle = stringResource(Res.string.setup_subtitle),
        error = state.error,
    ) {
        // Am PC zuerst der Weg ohne Tippen (Knopf "Mit wtWin verbinden" in webtrees), das Feld darunter ist der Rueckfall.
        if (zwischenablageLesbar) {
            Text(
                stringResource(Res.string.setup_pair_hint_desk, LocalAppName.current),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        OutlinedTextField(
            value = url,
            onValueChange = { url = it; getippt = true; ausAblage = false },
            label = { Text(stringResource(Res.string.setup_address)) },
            placeholder = { Text("https://example.org/webtrees") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = if (schutzOffen) ImeAction.Next else ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { abschicken() }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (schutzOffen) {
            Text(stringResource(Res.string.setup_basic_auth_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = schutzUser, onValueChange = { schutzUser = it }, label = { Text(stringResource(Res.string.setup_basic_auth_user)) },
                singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth(),
            )
            PasswortFeld(schutzPass, { schutzPass = it }, stringResource(Res.string.setup_basic_auth_password)) { abschicken() }
        } else {
            TextButton(onClick = { schutzOffen = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.setup_basic_auth_open)) }
        }
        Button(onClick = { abschicken() }, enabled = !state.busy && url.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(if (state.busy) stringResource(Res.string.setup_connecting) else stringResource(Res.string.setup_connect))
        }
        if (ausAblage) {
            Text(stringResource(Res.string.setup_from_clipboard), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Text(stringResource(Res.string.setup_address_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!zwischenablageLesbar) {
            Text(stringResource(Res.string.setup_pair_hint), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            if (qrScannen != null) {
                androidx.compose.material3.OutlinedButton(onClick = qrScannen, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.qr_scan))
                }
            }
        }
    }
}

@Composable
fun LoginScreen(state: UiState, appVersion: String, onLogin: (String, String) -> Unit, onGuest: () -> Unit, onChangeServer: () -> Unit) {
    var user by rememberSaveable { mutableStateOf(state.userName) }
    var password by rememberSaveable { mutableStateOf("") }
    val info = state.info

    StartFrame(
        title = stringResource(Res.string.action_sign_in),
        subtitle = state.baseUrl + (info?.let { "\n" + stringResource(Res.string.login_server_info, it.webtrees, it.module, LocalAppName.current + " " + appVersion) } ?: "") +
            (if (heimnetzHinweis(state.baseUrl)) "\n" + stringResource(Res.string.http_home_hint) else ""),
        error = state.error,
    ) {
        OutlinedTextField(
            value = user, onValueChange = { user = it }, label = { Text(stringResource(Res.string.login_user)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth(),
        )
        PasswortFeld(password, { password = it }, stringResource(Res.string.login_password)) { onLogin(user, password) }
        Button(
            onClick = { onLogin(user, password) },
            enabled = !state.busy && user.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.busy) stringResource(Res.string.login_busy) else stringResource(Res.string.action_sign_in))
        }
        if (info != null && info.trees.isNotEmpty()) {
            TextButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.login_guest)) }
        }
        TextButton(onClick = onChangeServer, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.login_other_address)) }
        Rechtsseiten(info)
    }
}

/**
 * Impressum, Datenschutzerklaerung und Aehnliches des Betreibers der Website (ab api4webtrees Stufe 70), schon vor der
 * Anmeldung. Die Adressen koennen ausserhalb von webtrees liegen - sie oeffnen im Browser des Geraets.
 */
@Composable
internal fun Rechtsseiten(info: de.bgghome.webtrees.nativ.api.Info?) {
    val seiten = info.rechtsseiten()
    if (seiten.isEmpty()) return
    val browser = LocalUriHandler.current

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.legal_operator), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        seiten.forEach { seite ->
            TextButton(onClick = { runCatching { browser.openUri(seite.url) } }, modifier = Modifier.fillMaxWidth()) { Text(seite.title) }
        }
    }
}

@Composable
fun TreesScreen(state: UiState, onChoose: (de.bgghome.webtrees.nativ.api.TreeInfo) -> Unit, onLogout: () -> Unit, onLogin: () -> Unit, onCancel: (() -> Unit)? = null) {
    val trees = state.info?.trees.orEmpty()

    val user = state.info?.user
    val subtitle = when {
        user?.loggedIn == true -> stringResource(Res.string.trees_signed_in_as, user.realName)
        else -> stringResource(Res.string.trees_not_signed_in)
    } + (if (heimnetzHinweis(state.baseUrl)) "\n" + stringResource(Res.string.http_home_hint) else "")

    StartFrame(
        title = stringResource(Res.string.trees_title),
        subtitle = subtitle,
        error = if (trees.isEmpty()) stringResource(Res.string.trees_none) else state.error,
    ) {
        trees.forEach { tree ->
            // Mit Rahmen: auf weissem Grund (PC) sah man sonst nicht, wo ein Baum anfaengt und aufhoert
            Card(Modifier.fillMaxWidth().clickable { onChoose(tree) }, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                ListItem(
                    headlineContent = { Text(tree.title) },
                    supportingContent = {
                        // Gleichnamige Baeume (z. B. Reste alter Importversuche) an der Personenzahl auseinanderhalten
                        val anzahl = if (tree.individuals > 0) " · " + pluralStringResource(Res.plurals.tree_people_count, tree.individuals, tree.individuals) else ""
                        Text(roleLabel(tree.role) + anzahl)
                    },
                )
            }
        }
        // Aus dem Hauptbildschirm gekommen: ein Weg zurueck, ohne den Baum zu wechseln
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.action_cancel)) }
        }
        if (state.info?.user?.loggedIn == true) {
            TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.action_sign_out)) }
        } else {
            TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.action_sign_in)) }
        }
    }
}

/** Hinweis "nur im Heimnetz" bei http:// - nicht beim Stammbaum auf diesem PC (127.0.0.1), der verlaesst den Rechner nie. */
internal fun heimnetzHinweis(url: String): Boolean {
    if (!WtClient.isCleartext(url)) return false
    val host = url.trim().substringAfter("://").substringBefore('/').substringBeforeLast(':').trim('[', ']').lowercase()
    return host != "127.0.0.1" && host != "localhost" && host != "::1"
}

@Composable
fun roleLabel(role: String): String = stringResource(
    when (role) {
        "manager" -> Res.string.role_manager
        "moderator" -> Res.string.role_moderator
        "editor" -> Res.string.role_editor
        "member" -> Res.string.role_member
        else -> Res.string.role_visitor
    }
)


/**
 * Passwortfeld: verdeckt, das zuletzt getippte Zeichen bleibt kurz sichtbar (wie Android es macht), und das Auge am
 * Feldende zeigt das ganze Passwort oder verbirgt es wieder - so lassen sich Tippfehler sehen, ohne dass das Passwort
 * offen dasteht.
 */
@Composable
internal fun PasswortFeld(wert: String, onWert: (String) -> Unit, label: String, onGo: () -> Unit) {
    var offen by remember { mutableStateOf(false) }
    // Stelle des eben getippten Zeichens; -1 = keins sichtbar
    var zuletzt by remember { mutableStateOf(-1) }
    LaunchedEffect(zuletzt, wert) {
        if (zuletzt >= 0) { kotlinx.coroutines.delay(1500); zuletzt = -1 }
    }
    OutlinedTextField(
        value = wert,
        onValueChange = { neu -> zuletzt = if (neu.length == wert.length + 1) neu.length - 1 else -1; onWert(neu) },
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (offen) VisualTransformation.None else ZuletztSichtbar(zuletzt),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        trailingIcon = {
            IconButton(onClick = { offen = !offen }) {
                Icon(if (offen) VerborgenIcon else SichtbarIcon,
                    contentDescription = stringResource(if (offen) Res.string.login_password_hide else Res.string.login_password_show))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Alle Zeichen als Punkt, ausser dem an [sichtbar] (das eben getippte). Laenge bleibt gleich, die Cursorpositionen auch. */
private class ZuletztSichtbar(private val sichtbar: Int) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val maske = text.text.mapIndexed { i, c -> if (i == sichtbar) c else '\u2022' }.joinToString("")
        return TransformedText(AnnotatedString(maske), OffsetMapping.Identity)
    }
    override fun equals(other: Any?) = other is ZuletztSichtbar && other.sichtbar == sichtbar
    override fun hashCode() = sichtbar
}
