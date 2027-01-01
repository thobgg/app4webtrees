package de.bgghome.webtrees.nativ.desk

import de.bgghome.webtrees.nativ.Texte
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.res.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Angaben zu einer Datei, die als Scan oder Foto an den Server geht.
 */

/** MIME-Typ nach Dateiendung fuer die Uebertragung an webtrees. */
fun mimeVon(datei: File): String = when (datei.extension.lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"; "webp" -> "image/webp"
    "tif", "tiff" -> "image/tiff"; "pdf" -> "application/pdf"; "mp3" -> "audio/mpeg"; "mp4" -> "video/mp4"
    else -> "application/octet-stream"
}

/** Eine Datei als Dokument an eine Quelle haengen. Wirft bei Fehlern. */
suspend fun scanHochladen(client: WtClient, tree: String, quelle: String, datei: File) {
    val bytes = withContext(Dispatchers.IO) { datei.readBytes() }
    client.uploadMedia(tree, quelle, bytes, datei.name, mimeVon(datei), datei.nameWithoutExtension, type = "document")
}

/** Titel fuer eine Quelle, die aus einer Datei entsteht: der Dateiname ohne Endung, Unterstriche als Leerzeichen. */
fun titelAusDatei(datei: File): String = datei.nameWithoutExtension.replace('_', ' ').replace('-', ' ').trim().ifEmpty { datei.name }

/** Der Name des Systemdialogs "Datei waehlen" fuer Scans. */
fun scanDialogTitel(): String = Texte.t(Res.string.desk_source_add_file)
