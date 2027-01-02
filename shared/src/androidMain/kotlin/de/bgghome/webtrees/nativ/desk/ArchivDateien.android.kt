package de.bgghome.webtrees.nativ.desk

import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.OutputStream

/*
 * Dateien und Ordner am Tablet kommen aus der Auswahl des Systems; die App braucht dafuer kein Speicherrecht. Das System
 * gibt Adressen heraus, keine Pfade - zum Hochladen werden die gewaehlten Dateien darum in den Zwischenspeicher kopiert.
 */

/** Name, unter dem das System die Datei fuehrt. */
private fun anzeigeName(uri: Uri): String? = runCatching {
    deskApp.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}.getOrNull()

@Composable
internal actual fun dateiwahlMehrere(einzeln: Boolean, onDateien: (List<File>) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val fertig by rememberUpdatedState(onDateien)
    val uebernehmen: (List<Uri>) -> Unit = { adressen ->
        if (adressen.isNotEmpty()) scope.launch {
            val dateien = withContext(Dispatchers.IO) {
                // Jede Wahl bekommt ihren eigenen Ordner - ein noch laufendes Hochladen behaelt so seine Dateien; aufgeraeumt
                // wird, was aelter als eine Stunde ist
                val sammel = File(deskApp.cacheDir, "hochladen")
                val jetzt = System.currentTimeMillis()
                sammel.listFiles()?.filter { jetzt - it.lastModified() > 3_600_000 }?.forEach { it.deleteRecursively() }
                val ordner = File(sammel, jetzt.toString()).apply { mkdirs() }
                adressen.mapIndexedNotNull { i, uri ->
                    runCatching {
                        val name = (anzeigeName(uri) ?: "datei-${i + 1}").replace(Regex("""[\\/:*?"<>|]"""), "_")
                        val ziel = freierName(ordner, name)
                        deskApp.contentResolver.openInputStream(uri)?.use { ein -> ziel.outputStream().use { ein.copyTo(it) } } ?: return@runCatching null
                        ziel
                    }.getOrNull()
                }
            }
            if (dateien.isNotEmpty()) fertig(dateien)
        }
    }
    val mehrere = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uebernehmen(it) }
    val eine = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { adresse -> adresse?.let { uebernehmen(listOf(it)) } }
    return { if (einzeln) eine.launch(arrayOf("*/*")) else mehrere.launch(arrayOf("*/*")) }
}

/** Ein Ordner, den die Ordnerwahl des Systems freigegeben hat; neue Dateien legt der Anbieter des Ordners an. */
private class FreigabeOrdner(private val baum: Uri) : Zielordner {
    private val ordner: Uri = DocumentsContract.buildDocumentUriUsingTree(baum, DocumentsContract.getTreeDocumentId(baum))
    override val anzeige: String = anzeigeName(ordner) ?: baum.lastPathSegment?.substringAfterLast(':').orEmpty()
    override fun anlegen(name: String): OutputStream {
        val typ = MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
        val neu = DocumentsContract.createDocument(deskApp.contentResolver, ordner, typ, name) ?: throw FileNotFoundException(name)
        return deskApp.contentResolver.openOutputStream(neu) ?: throw FileNotFoundException(name)
    }
}

@Composable
internal actual fun ordnerwahl(onOrdner: (Zielordner) -> Unit): () -> Unit {
    val fertig by rememberUpdatedState(onOrdner)
    val wahl = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { baum -> if (baum != null) fertig(FreigabeOrdner(baum)) }
    return { wahl.launch(null) }
}
