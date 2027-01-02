package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import de.bgghome.webtrees.nativ.api.MediaJson
import de.bgghome.webtrees.nativ.ui.PdfTarget
import de.bgghome.webtrees.nativ.ui.PdfViewer
import de.bgghome.webtrees.nativ.ui.PhotoViewer
import de.bgghome.webtrees.nativ.ui.ViewerSource
import de.bgghome.webtrees.nativ.ui.ViewerState
import de.bgghome.webtrees.nativ.ui.viewerItem

/**
 * Oeffnet ein Medium (aus der genannten Reihe) im Betrachter des Fensters, in dem es angeklickt wurde.
 * null: das Fenster hat keinen Betrachter - dann geht der Klick wie bisher in den Browser.
 */
val LocalMedienOeffnen = staticCompositionLocalOf<((List<MediaJson>, MediaJson) -> Unit)?> { null }

/**
 * Gibt einem Fenster einen eigenen Betrachter: Bilder und PDFs aus Medienreihen (Quellen, Quellenverweise, Orte)
 * erscheinen ueber dem Inhalt dieses Fensters statt im Browser. Was weder Bild noch PDF ist, bleibt beim Browser.
 */
@Composable
fun MitBetrachter(openWeb: (String) -> Unit, inhalt: @Composable () -> Unit) {
    var bilder by remember { mutableStateOf<ViewerState?>(null) }
    var pdf by remember { mutableStateOf<PdfTarget?>(null) }
    val oeffnen: (List<MediaJson>, MediaJson) -> Unit = remember(openWeb) {
        { reihe, m ->
            when {
                m.isImage -> {
                    val b = reihe.filter { it.isImage }
                    bilder = ViewerState(b.map { viewerItem(it) }, b.indexOf(m).coerceAtLeast(0), ViewerSource.Profile)
                }
                m.mime == "application/pdf" -> pdf = PdfTarget(m.file, m.title, m.url)
                else -> openWeb(m.file.ifBlank { m.url })
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalMedienOeffnen provides oeffnen) { inhalt() }
        pdf?.let { PdfViewer(it, onClose = { pdf = null }, onOpenWeb = openWeb) }
        bilder?.let { v -> PhotoViewer(v, onIndex = { i -> bilder = bilder?.copy(index = i) }, onClose = { bilder = null }, onOpenWeb = null) }
        // Zurueck schliesst am Tablet erst den Betrachter, nicht die Seite darunter. Mit jedem Oeffnen neu angemeldet: es gilt
        // die zuletzt angemeldete Zurueck-Behandlung, und der Inhalt darunter kann eigene haben.
        val offen = bilder != null || pdf != null
        key(offen) { ZurueckAmFinger(aktiv = offen) { bilder = null; pdf = null } }
    }
}
