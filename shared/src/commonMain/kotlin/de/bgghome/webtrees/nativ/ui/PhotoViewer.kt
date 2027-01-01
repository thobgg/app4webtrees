package de.bgghome.webtrees.nativ.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.bgghome.webtrees.nativ.res.*
import de.bgghome.webtrees.nativ.api.ArchiveEntry
import de.bgghome.webtrees.nativ.api.ExifRequest

/**
 * Vollbild-Betrachter: wischen zum naechsten Bild, kneifen zum Vergroessern (bis 5x), ein Finger schiebt das vergroesserte
 * Bild, Doppeltipp springt an die Stelle heran und wieder zurueck, ein Tipp blendet Kopf- und Fusszeile aus. Gewischt
 * wird nur, solange nicht vergroessert ist - sonst wuerde jedes Schieben das Bild wechseln.
 *
 * Kurz vor dem Ende meldet onIndex die Stelle; das View-Model laedt dann die naechste Seite nach, und die Liste waechst.
 */
@Composable
fun PhotoViewer(
    viewer: ViewerState,
    onIndex: (Int) -> Unit,
    onClose: () -> Unit,
    /** Die Webseite des Bildes oeffnen; null: kein Knopf dafuer (wtAnd am Handy und Tablet - das Bild zeigt die App selbst) */
    onOpenWeb: ((String) -> Unit)?,
    /** Beschriftung aendern: ob dieses Bild beschriftbar ist, der Eintrag in Arbeit, und die drei Handgriffe dazu */
    canEdit: (ViewerItem) -> Boolean = { false },
    editing: ArchiveEntry? = null,
    suggestPersons: PlaceSuggest? = null,
    onEdit: (ViewerItem) -> Unit = {},
    onCancelEdit: () -> Unit = {},
    onSaveExif: (ArchiveEntry, ExifRequest) -> Unit = { _, _ -> },
    /** Gesichter bearbeiten (Handy/Tablet): ob es fuer ein Bild geht, und die Bearbeiten-Ansicht (null: kein Knopf, z. B. am PC) */
    kannGesichterBearbeiten: (ViewerItem) -> Boolean = { false },
    gesichterBearbeiten: (@Composable (ArchiveEntry, () -> Unit) -> Unit)? = null,
    /** Drehung dauerhaft speichern: ob es fuer ein Bild geht, und der Auftrag mit den Vierteldrehungen im Uhrzeigersinn (1 bis 3) */
    kannDrehungSpeichern: (ViewerItem) -> Boolean = { false },
    onDrehungSpeichern: (ViewerItem, Int) -> Unit = { _, _ -> },
    /** Ansage des Knopfs fuer die Webseite des Bildes (null: "In webtrees oeffnen"); gwAnd sagt "Im Browser oeffnen" */
    openWebLabel: String? = null,
) {
    var bearbeitenGesichter by remember { mutableStateOf<ArchiveEntry?>(null) }
    bearbeitenGesichter?.let { e -> gesichterBearbeiten?.let { ansicht -> ansicht(e) { bearbeitenGesichter = null }; return } }
    val pagerState = rememberPagerState(initialPage = viewer.index) { viewer.items.size }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) { onIndex(pagerState.currentPage) }

    val item = viewer.items.getOrNull(pagerState.currentPage)
    // Drehen zum Lesen (quer beschriebene Postkarten), je Bild in Vierteldrehungen - zunaechst reine Ansicht; gespeichert
    // wird nur auf "Drehung speichern" und nach Rueckfrage
    val drehung = remember(viewer.items) { mutableStateMapOf<Int, Int>() }
    // Gesichter (Modul Sammlungen ab Stufe 5): Rahmen ueber dem Bild, Antippen zeigt den Namen; per Knopf ein/aus
    var gesichter by remember { mutableStateOf(true) }
    fun drehen(um: Int) { val p = pagerState.currentPage; drehung[p] = ((drehung[p] ?: 0) + um + 4) % 4 }
    var drehungFrage by remember { mutableStateOf<Pair<ViewerItem, Int>?>(null) }
    val scope = rememberCoroutineScope()
    val fokus = remember { FocusRequester() }
    fun gehe(i: Int) { if (i in viewer.items.indices) scope.launch { pagerState.animateScrollToPage(i) } }
    // Tastatur (PC, Handy mit Tastatur): Pfeile blaettern, Pos1/Ende springen - wie in der Lightbox des Moduls
    LaunchedEffect(Unit) { runCatching { fokus.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Color.Black).focusRequester(fokus).focusable()
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown || zoomed) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionRight -> { gehe(pagerState.currentPage + 1); true }
                Key.DirectionLeft -> { gehe(pagerState.currentPage - 1); true }
                Key.MoveHome -> { gehe(0); true }
                Key.MoveEnd -> { gehe(viewer.items.lastIndex); true }
                Key.R -> { drehen(if (e.isShiftPressed) -1 else 1); true }
                else -> false
            }
        }) {
        HorizontalPager(state = pagerState, userScrollEnabled = !zoomed, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
            ZoomableImage(viewer.items[page], drehung = drehung[page] ?: 0, gesichter = gesichter, onTap = { chrome = !chrome }, onZoom = { if (page == pagerState.currentPage) zoomed = it })
        }

        AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.action_close), tint = Color.White) }
                Text(
                    stringResource(Res.string.viewer_position, pagerState.currentPage + 1, viewer.items.size),
                    Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium,
                )
                if (item?.entry?.bereiche?.isNotEmpty() == true) IconButton(onClick = { gesichter = !gesichter }) {
                    Icon(Icons.Default.Face, contentDescription = stringResource(Res.string.desk_faces_window),
                        tint = if (gesichter) Color(0xFFFFD54F) else Color.White)
                }
                if (gesichterBearbeiten != null && item != null && kannGesichterBearbeiten(item)) IconButton(onClick = { bearbeitenGesichter = item.entry }) {
                    Icon(Icons.Default.Person, contentDescription = stringResource(Res.string.desk_faces_mark), tint = Color.White)
                }
                // Tablet: das Bild neben die App legen, damit man abschreiben kann
                val daneben = rememberDanebenOeffnen()
                if (daneben != null && item != null) androidx.compose.material3.TextButton(onClick = { daneben(item.image, item.caption, "image/jpeg", onClose) }) {
                    Text(stringResource(Res.string.viewer_open_beside), color = Color.White, maxLines = 1)
                }
                IconButton(onClick = { drehen(1) }) { Text("↻", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                item?.takeIf(canEdit)?.let { editable ->
                    IconButton(onClick = { onEdit(editable) }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.viewer_edit_exif), tint = Color.White)
                    }
                }
                if (onOpenWeb != null) item?.webUrl?.takeIf { WebtreesImBrowser.moeglich }?.let { url ->
                    IconButton(onClick = { onOpenWeb(url) }) {
                        Icon(Icons.Default.ExitToApp, contentDescription = openWebLabel ?: stringResource(Res.string.viewer_open_web), tint = Color.White)
                    }
                }
            }
            // Nur solange das Bild gedreht dasteht: die Drehung dauerhaft speichern
            val gedreht = drehung[pagerState.currentPage] ?: 0
            if (item != null && gedreht != 0 && kannDrehungSpeichern(item)) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                    Button(onClick = { drehungFrage = item to gedreht }) { Text(stringResource(Res.string.viewer_save_rotation)) }
                }
            }
            }
        }

        drehungFrage?.let { (bild, um) ->
            ConfirmDialog(
                title = stringResource(Res.string.viewer_save_rotation_title),
                text = stringResource(Res.string.viewer_save_rotation_text),
                confirm = stringResource(Res.string.viewer_save_rotation),
                onDismiss = { drehungFrage = null },
                onConfirm = { drehungFrage = null; onDrehungSpeichern(bild, um) },
            )
        }

        editing?.let { entry ->
            ExifEditDialog(entry, suggestPersons, onDismiss = onCancelEdit, onSave = { onSaveExif(entry, it) })
        }

        AnimatedVisibility(chrome && item != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding()) {
                // Vorschaustreifen wie in der Lightbox - nur am PC, am Handy wird gewischt
                if (LocalDeskMode.current && viewer.items.size > 1) {
                    val streifen = rememberLazyListState()
                    LaunchedEffect(pagerState.currentPage) { streifen.animateScrollToItem((pagerState.currentPage - 3).coerceAtLeast(0)) }
                    LazyRow(Modifier.fillMaxWidth().padding(bottom = 8.dp), state = streifen, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(viewer.items) { i, it ->
                            AsyncImage(model = it.thumb ?: it.image, contentDescription = it.caption, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).border(if (i == pagerState.currentPage) 2.dp else 0.dp, if (i == pagerState.currentPage) Color.White else Color.Transparent)
                                    .clickable { gehe(i) })
                        }
                    }
                }
                Text(item?.caption.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val link = when (item?.link) {
                    LinkState.ObjectOnly -> stringResource(Res.string.archive_link_object)
                    LinkState.FileOnly -> stringResource(Res.string.archive_link_file)
                    else -> null
                }
                val subtitle = listOfNotNull(item?.subtitle?.takeIf { it.isNotBlank() }, link).joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                // Postkarten: Motiv bzw. Transkription, rollbar
                item?.text?.takeIf { it.isNotBlank() }?.let { t ->
                    Box(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                        Text(t, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** Ein Bild mit Kneifzoom, Verschieben und Doppeltipp. Zoom und Lage gehoeren zum Bild - beim Wechsel beginnt das naechste bei 1x. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomableImage(item: ViewerItem, drehung: Int = 0, gesichter: Boolean = false, onTap: () -> Unit, onZoom: (Boolean) -> Unit) {
    var bild by remember(item) { mutableStateOf(androidx.compose.ui.geometry.Size.Unspecified) }
    var scale by remember(item) { mutableFloatStateOf(1f) }
    var offset by remember(item) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    // Das vergroesserte Bild darf nicht aus dem Rahmen rutschen: so weit, dass sein Rand hoechstens den Rahmen erreicht.
    fun clamp(o: Offset, s: Float): Offset {
        val maxX = (size.width * (s - 1f)) / 2f
        val maxY = (size.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    fun apply(newScale: Float, newOffset: Offset) {
        scale = newScale.coerceIn(1f, MAX_ZOOM)
        offset = if (scale > 1f) clamp(newOffset, scale) else Offset.Zero
        onZoom(scale > 1f)
    }

    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        apply(scale * zoomChange, offset + panChange)
    }

    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(item) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1f) {
                            apply(1f, Offset.Zero)
                        } else {
                            // Die angetippte Stelle bleibt unter dem Finger: Verschiebung = Abstand zur Mitte * (1 - Zoom).
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            apply(DOUBLE_TAP_ZOOM, (tap - centre) * (1f - DOUBLE_TAP_ZOOM))
                        }
                    },
                )
            }
            // Ein Finger schiebt nur das vergroesserte Bild; bei 1x geht die Bewegung an den Pager (wischen).
            .transformable(transform, canPan = { scale > 1f }),
        contentAlignment = Alignment.Center,
    ) {
        // Bei einer Vierteldrehung tauschen Breite und Hoehe - so weit verkleinern/vergroessern, dass das Bild wieder hineinpasst
        val passend = if (drehung % 2 == 1 && bild.isSpecified && bild.width > 0 && bild.height > 0 && size.width > 0 && size.height > 0) {
            val s = minOf(size.width / bild.width, size.height / bild.height)
            minOf(size.width / (bild.height * s), size.height / (bild.width * s))
        } else 1f
        AsyncImage(
            model = item.image, contentDescription = item.caption, contentScale = ContentScale.Fit,
            onState = { st -> if (st is coil3.compose.AsyncImagePainter.State.Success) bild = st.painter.intrinsicSize },
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale * passend; scaleY = scale * passend
                rotationZ = 90f * drehung
                translationX = offset.x; translationY = offset.y
            },
        )
        // Gesichtsrahmen in derselben Lage wie das Bild (zoomen, schieben, drehen gehen mit)
        val bereiche = item.entry?.bereiche.orEmpty()
        if (gesichter && bereiche.isNotEmpty() && bild.isSpecified && size.width > 0) {
            val dichte = androidx.compose.ui.platform.LocalDensity.current.density
            val lage = de.bgghome.webtrees.nativ.data.Gesichter.eingepasst(size.width.toFloat(), size.height.toFloat(), bild.width.toInt(), bild.height.toInt())
            var gewaehlt by remember(item) { mutableStateOf<Int?>(null) }
            val unbekannt = stringResource(Res.string.desk_faces_unknown)
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale * passend; scaleY = scale * passend
                rotationZ = 90f * drehung
                translationX = offset.x; translationY = offset.y
            }) {
                bereiche.forEachIndexed { i, b ->
                    val l = lage.links + (b.x * lage.breite).toFloat(); val o = lage.oben + (b.y * lage.hoehe).toFloat()
                    val w = (b.w * lage.breite).toFloat(); val h = (b.h * lage.hoehe).toFloat()
                    Box(Modifier.offset((l / dichte).dp, (o / dichte).dp).size((w / dichte).dp, (h / dichte).dp)
                        .border(if (gewaehlt == i) 2.dp else 1.dp, if (gewaehlt == i) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.7f))
                        .clickable { gewaehlt = if (gewaehlt == i) null else i })
                }
                gewaehlt?.let { i ->
                    val b = bereiche[i]
                    val l = lage.links + (b.x * lage.breite).toFloat(); val o = lage.oben + ((b.y + b.h) * lage.hoehe).toFloat()
                    androidx.compose.material3.Surface(Modifier.offset((l / dichte).dp, (o / dichte).dp + 4.dp), color = Color.Black.copy(alpha = 0.8f),
                        shape = MaterialTheme.shapes.extraSmall) {
                        Text(b.name.ifBlank { unbekannt } + if (b.xref == null && b.name.isNotBlank()) " · " + stringResource(Res.string.desk_faces_not_in_tree) else "",
                            Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
