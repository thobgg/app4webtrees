package de.bgghome.webtrees.nativ.ui

import de.bgghome.webtrees.nativ.api.hat
import androidx.lifecycle.viewModelScope
import de.bgghome.webtrees.nativ.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Fotos: die Fotouebersicht des Baums (seitenweise) und das Hochladen eines Bildes zu einer Person. Erweiterungen von AppViewModel.

val AppViewModel.photosSupported: Boolean get() = uiState.value.info.hat(AppViewModel.API_PHOTOS)

fun AppViewModel.loadMoreMedia() {
    if (uiState.value.mediaNextPage != null && !uiState.value.loadingMedia) loadMedia(reset = false)
}

internal fun AppViewModel.loadMedia(reset: Boolean) {
    val tree = uiState.value.tree ?: return
    if (!photosSupported) {
        uiState.update { it.copy(mediaLoaded = true) }
        return
    }
    val page = if (reset) 1 else uiState.value.mediaNextPage ?: return

    uiState.update { it.copy(loadingMedia = true) }

    viewModelScope.launch {
        try {
            val result = client.mediaList(tree.name, page)
            uiState.update {
                val media = if (reset) result.data else it.media + result.data
                it.copy(
                    media = media,
                    mediaNextPage = result.nextPage, loadingMedia = false, mediaLoaded = true,
                    viewer = it.viewer?.let { v -> if (v.source == ViewerSource.Tree) v.copy(items = media.filter { m -> m.isImage }.map { m -> viewerItem(m) }) else v },
                )
            }
        } catch (e: Exception) {
            fail(e)
            uiState.update { it.copy(loadingMedia = false, mediaLoaded = true) }
        }
    }
}

fun AppViewModel.uploadPhoto(photo: PhotoFile, title: String) = write(Res.string.msg_photo_uploaded) { tree, xref ->
    // Verkleinern und drehen; was sich nicht als Bild lesen laesst, geht unveraendert hoch.
    // Limit des Servers (meist 2-8 MB) mit etwas Luft fuer den Rest der Anfrage; aeltere Module nennen es nicht.
    val limit = (uiState.value.info?.maxUpload?.takeIf { it > 0 } ?: AppViewModel.DEFAULT_MAX_UPLOAD) * 9 / 10
    val prepared = withContext(Dispatchers.IO) { runCatching { photo.prepareJpeg(limit) }.getOrNull() }

    when {
        prepared != null -> {
            val jpegName = photo.name.substringBeforeLast('.') + ".jpg"
            client.uploadMedia(tree, xref, prepared, jpegName, "image/jpeg", title)
        }
        // Ein Bild, das sich nicht verkleinern liess: nicht das riesige Original hinterherschicken - das scheitert
        // am Limit des Servers nur mit einer nichtssagenden Meldung.
        photo.mime.startsWith("image/") -> throw UserMessageException(text(Res.string.err_image_prepare))
        else -> {
            val bytes = withContext(Dispatchers.IO) { photo.readBytes() }
            if (bytes.size > limit) {
                throw UserMessageException(text(Res.string.err_file_too_large, bytes.size / 1048576 + 1, limit / 1048576))
            }
            client.uploadMedia(tree, xref, bytes, photo.name, photo.mime.ifEmpty { "application/octet-stream" }, title)
        }
    }
}

/** Datei an die gewaehlte Person haengen, wie sie ist (Desktop: Dokumente und Scans nicht verkleinern). */
fun AppViewModel.uploadMediaFile(bytes: ByteArray, name: String, mime: String, title: String) = write(Res.string.msg_photo_uploaded) { tree, xref ->
    client.uploadMedia(tree, xref, bytes, name, mime, title)
}

/** Datei an eine Familie der gewaehlten Person haengen (Heiratseintrag, Hochzeitsfoto); danach laedt die Person neu. */
fun AppViewModel.uploadFamilyMediaFile(family: String, bytes: ByteArray, name: String, mime: String, title: String) = write(Res.string.msg_photo_uploaded) { tree, _ ->
    client.uploadMedia(tree, family, bytes, name, mime, title)
}

/** Verknuepfung einer Familie mit einem Medium loesen. */
fun AppViewModel.unlinkFamilyMedia(family: String, media: String) = write(Res.string.msg_saved) { tree, _ -> client.unlinkMedia(tree, family, media) }

/** Vorhandenes Medienobjekt an die gewaehlte Person haengen (ab API-Stufe 23). */
fun AppViewModel.linkMedia(media: String) = write(Res.string.msg_saved) { tree, xref -> client.linkMedia(tree, xref, media) }

/** Verknuepfung der gewaehlten Person mit einem Medium loesen. */
fun AppViewModel.unlinkMedia(media: String) = write(Res.string.msg_saved) { tree, xref -> client.unlinkMedia(tree, xref, media) }

/**
 * Medien direkt am Ereignis (2 OBJE, ab API-Stufe 67): [record] ist der Datensatz des Ereignisses (Person oder Familie),
 * [factId] seine Kennung. Danach laedt die Person neu - die Kennung des Ereignisses aendert sich mit jedem Schreiben.
 */
fun AppViewModel.linkFactMedia(record: String, factId: String, media: String) = write(Res.string.msg_saved) { tree, _ -> client.linkMedia(tree, record, media, factId) }

/** Datei hochladen und gleich an das Ereignis haengen. */
fun AppViewModel.uploadFactMediaFile(record: String, factId: String, bytes: ByteArray, name: String, mime: String, title: String) = write(Res.string.msg_photo_uploaded) { tree, _ ->
    client.uploadMedia(tree, record, bytes, name, mime, title, factId = factId)
}

/** Medium nur am Ereignis loesen; Medienobjekt, Datei und eine Verknuepfung am Datensatz selbst bleiben. */
fun AppViewModel.unlinkFactMedia(record: String, factId: String, media: String) = write(Res.string.msg_saved) { tree, _ -> client.unlinkMedia(tree, record, media, factId) }

/** Titel und Art eines Mediums aendern; danach die Person neu laden. */
fun AppViewModel.editMedia(media: String, title: String?, type: String?) = write(Res.string.msg_saved) { tree, _ -> client.mediaObject(tree, media, title, type) }
