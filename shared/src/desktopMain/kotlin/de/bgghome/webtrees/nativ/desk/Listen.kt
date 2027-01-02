package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.api.hat
import de.bgghome.webtrees.nativ.ui.meldung
import de.bgghome.webtrees.nativ.data.Ortsanzeige
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.DescendantNode
import de.bgghome.webtrees.nativ.api.EventJson
import de.bgghome.webtrees.nativ.api.Person
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.LocalAppName
import de.bgghome.webtrees.nativ.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.apache.pdfbox.rendering.PDFRenderer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Fenster "Liste erstellen": Listenart, Einstellungen, Vorschau der fertigen Seiten; Drucken und PDF. */
@Composable
fun ListenFenster(start: ListenArt, state: UiState, viewModel: AppViewModel, onClose: () -> Unit) {
    val appName = LocalAppName.current
    val baum = state.tree?.title.orEmpty()
    var art by remember { mutableStateOf(start) }
    var o by remember(art) { mutableStateOf(ListenWahl.laden(art)) }
    LaunchedEffect(art, o) { ListenWahl.sichern(art, o) }
    val zeilen by produceState<Result<List<Zeile>>?>(null, art, o, state.root, state.tree?.name) {
        value = null
        delay(150)
        val tree = state.tree; val root = state.root
        value = if (tree == null || root == null) null else withContext(Dispatchers.IO) {
            runCatching { listenZeilen(art, viewModel.client, tree.name, tree.title, root, o) }
        }
    }
    val titel = zeilen?.getOrNull()?.firstOrNull()?.text ?: stringResource(listenTexte.getValue(art).first)
    // Personenblatt fuer Mitglieder bzw. Besucher: in der Fusszeile vermerkt
    val fussBaum = if (art == ListenArt.Personenblatt && state.info.hat(de.bgghome.webtrees.nativ.api.API_ACCESS)) baum + sichtZusatz(o.sicht) else baum
    // Vorschau: die ersten Seiten des fertigen PDFs als Bilder
    var breitePx by remember { mutableStateOf(800) }
    val seiten by produceState<Pair<List<ImageBitmap>, Int>?>(null, zeilen, breitePx) {
        val z = zeilen?.getOrNull() ?: run { value = null; return@produceState }
        value = withContext(Dispatchers.Default) {
            val bytes = java.io.ByteArrayOutputStream().also { out -> listenPdf(z, appName, fussBaum).use { it.save(out) } }.toByteArray()
            org.apache.pdfbox.Loader.loadPDF(bytes).use { d ->
                val r = PDFRenderer(d)
                val skala = breitePx / d.getPage(0).mediaBox.width
                (0 until minOf(d.numberOfPages, 30)).map { r.renderImage(it, skala).toComposeImageBitmap() } to d.numberOfPages
            }
        }
    }

    Window(
        onCloseRequest = onClose, title = stringResource(Res.string.desk_list_window),
        state = arbeitsfenster("fenster_listen", 1180, 860),
        onPreviewKeyEvent = { e -> when { e.key == Key.Escape -> { onClose(); true }; e.key == Key.F1 && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown -> { Hilfe.oeffnen("listen"); true }; else -> false } },
    ) {
        DeskTheme {
            // Bedienbereiche als weisse Karten auf cremefarbenem Grund; die Vorschau rechts bleibt unveraendert
            val karte = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
            Row(Modifier.fillMaxSize().background(de.bgghome.webtrees.nativ.ui.treeColors.canvas ?: MaterialTheme.colorScheme.background)) {
                val artBreite = rememberBreite("liste_arten", 210f)
                Column(Modifier.width(artBreite.value.dp).fillMaxHeight().padding(start = 12.dp, top = 12.dp, bottom = 12.dp).shadow(3.dp, karte).background(MaterialTheme.colorScheme.surface, karte).border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), karte).clip(karte).padding(vertical = 8.dp)) {
                    listenGruppen.forEachIndexed { i, (gruppe, arten) ->
                        if (i > 0) Spacer(Modifier.height(8.dp))
                        ArtGruppe(stringResource(gruppe))
                        arten.forEach { a -> ArtEintrag(stringResource(listenTexte.getValue(a).first), art == a) { art = a } }
                    }
                }
                Trenner(artBreite, "liste_arten", 160f, 400f)
                val einstBreite = rememberBreite("liste_einstellungen", 320f)
                Column(Modifier.width(einstBreite.value.dp).fillMaxHeight().padding(vertical = 12.dp).shadow(3.dp, karte).background(MaterialTheme.colorScheme.surface, karte).border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), karte).clip(karte).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(listenTexte.getValue(art).first), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(listenTexte.getValue(art).second), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListenEinstellungen(art, state, o) { o = it }
                    seiten?.second?.let { Text(pluralStringResource(Res.plurals.desk_list_pages, it, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val z = zeilen?.getOrNull()
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_print), { z?.let { drucken(listenPdf(it, appName, fussBaum), titel) } }, Modifier.fillMaxWidth(), aktiv = !z.isNullOrEmpty(), symbol = Symbole.bild("drucken"))
                    de.bgghome.webtrees.deskui.Knopf(stringResource(Res.string.desk_save_pdf), { z?.let { alsPdf(listenPdf(it, appName, fussBaum), titel) } }, Modifier.fillMaxWidth(), aktiv = !z.isNullOrEmpty(), symbol = Symbole.bild("speichern"))
                    Spacer(Modifier.height(4.dp))
                    Knopf(stringResource(Res.string.action_close), true, onClose)
                }
                Trenner(einstBreite, "liste_einstellungen", 240f, 600f)
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xFF8C8F8E)), contentAlignment = Alignment.TopCenter) {
                    val px = with(LocalDensity.current) { (maxWidth - 48.dp).roundToPx() }
                    LaunchedEffect(px) { breitePx = px.coerceAtLeast(300) }
                    val fehler = zeilen?.exceptionOrNull()
                    val s = seiten
                    when {
                        fehler != null -> Text(meldung(fehler), Modifier.padding(24.dp), color = androidx.compose.ui.graphics.Color.White)
                        s == null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = androidx.compose.ui.graphics.Color.White)
                            Text(stringResource(Res.string.desk_chart_loading_any), Modifier.padding(top = 8.dp), color = androidx.compose.ui.graphics.Color.White)
                        }
                        else -> Box(Modifier.fillMaxSize()) {
                            val scroll = rememberScrollState()
                            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                s.first.forEach { Image(it, contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth()) }
                                if (s.second > s.first.size) Text(pluralStringResource(Res.plurals.desk_list_more_pages, s.second - s.first.size, s.second - s.first.size), color = androidx.compose.ui.graphics.Color.White)
                            }
                            SenkrechteLeiste(scroll)
                        }
                    }
                }
            }
        }
    }
}
