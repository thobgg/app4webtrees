package de.bgghome.webtrees.nativ.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import de.bgghome.webtrees.nativ.data.ImagePrep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.bgghome.webtrees.nativ.res.*
import java.io.File
import java.io.IOException

@Composable
actual fun rememberPhotoSources(onPhoto: (PhotoFile) -> Unit): PhotoSources {
    val context = LocalContext.current

    // Galerie: der Photo Picker des Systems braucht keine Berechtigung.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhoto(photoFile(context, uri))
    }

    // Kamera: die Aufnahme landet in einer eigenen Datei im Cache, die nur die Kamera-App beschreiben darf (FileProvider).
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        if (saved && uri != null) onPhoto(photoFile(context, uri))
    }

    return remember {
        PhotoSources(
            pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            take = {
                val folder = File(context.cacheDir, "camera").apply { mkdirs() }
                val file = File(folder, "aufnahme-${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                cameraUri = uri
                camera.launch(uri)
            },
        )
    }
}

/** Eine content://-Adresse als [PhotoFile]: Name und Typ vom Content-Resolver, Verkleinern ueber [ImagePrep]. */
private fun photoFile(context: Context, uri: Uri): PhotoFile {
    val resolver = context.contentResolver
    var name = "foto.jpg"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0)?.let { name = it }
    }
    return PhotoFile(
        name = name,
        mime = resolver.getType(uri).orEmpty(),
        preview = uri,
        prepareJpeg = { limit ->
            runCatching { ImagePrep.toUploadJpeg(resolver, uri, limit) }
                .onFailure { Log.w("wtAnd", "Bild liess sich nicht verkleinern", it) }
                .getOrNull()
                .also { Log.i("wtAnd", "Upload $name: ${it?.size} Bytes vorbereitet, Limit $limit") }
        },
        readBytes = { resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("file not readable") },
    )
}

@Composable
actual fun rememberTeilen(): ((String) -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        { text: String ->
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
            }
            context.startActivity(android.content.Intent.createChooser(send, null))
        }
    }
}

@Composable
actual fun rememberDanebenOeffnen(): ((String, String, String, () -> Unit) -> Unit)? {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val fehler = org.jetbrains.compose.resources.stringResource(Res.string.viewer_open_beside_failed)
    val keineApp = org.jetbrains.compose.resources.stringResource(Res.string.viewer_open_beside_none)
    // Nur am Tablet: am Handy gaebe es kein Daneben, die andere App laege ueber dieser
    val tablet = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
    val app = context.applicationContext as? de.bgghome.webtrees.nativ.WtApp
    if (!tablet || app == null) return null
    return remember(context, app, fehler, keineApp) {
        { url: String, name: String, mime: String, danach: () -> Unit ->
            scope.launch {
                val datei = withContext(Dispatchers.IO) {
                    runCatching { weitergabeDatei(context, app, url, name, mime) }
                        .onFailure { Log.w("wtAnd", "Datei liess sich nicht zur Uebergabe holen: $url", it) }.getOrNull()
                }
                if (datei == null) { android.widget.Toast.makeText(context, fehler, android.widget.Toast.LENGTH_LONG).show(); return@launch }
                try {
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", datei.first)
                    // LAUNCH_ADJACENT: ab Android 12L oeffnet das System auf grossen Bildschirmen den geteilten Bildschirm
                    // und legt die andere App daneben; wo das nicht geht, oeffnet sie ganz normal.
                    context.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, datei.second).addFlags(
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT,
                        ),
                    )
                    danach()
                } catch (e: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(context, keineApp, android.widget.Toast.LENGTH_LONG).show()
                } catch (e: IllegalArgumentException) {
                    Log.w("wtAnd", "Datei liess sich nicht freigeben", e)
                    android.widget.Toast.makeText(context, fehler, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}

/**
 * Holt die Datei mit der Anmeldung der App in den eigenen Cache (Ordner "weitergabe", den der FileProvider lesend
 * freigeben darf) und nennt sie lesbar. Es liegt immer nur die zuletzt uebergebene Datei dort. Ergebnis: Datei und Medientyp.
 */
private fun weitergabeDatei(context: Context, app: de.bgghome.webtrees.nativ.WtApp, url: String, name: String, mime: String): Pair<File, String> {
    val ordner = File(context.cacheDir, "weitergabe").apply { mkdirs() }
    ordner.listFiles()?.forEach { it.delete() }
    val stamm = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").trim().take(60).ifBlank { "datei" }
    app.client.http.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { antwort ->
        if (!antwort.isSuccessful) throw IOException("HTTP ${antwort.code}")
        val body = antwort.body ?: throw IOException("leere Antwort")
        val typ = body.contentType()?.let { it.type + "/" + it.subtype }?.takeIf { it != "application/octet-stream" } ?: mime
        val endung = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(typ) ?: "bin"
        val datei = File(ordner, if (stamm.endsWith(".$endung", ignoreCase = true)) stamm else "$stamm.$endung")
        datei.outputStream().use { aus -> body.byteStream().copyTo(aus) }
        return datei to typ
    }
}

@Composable
actual fun rememberNotificationPermission(onGranted: () -> Unit): () -> Unit {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onGranted()
    }
    return {
        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else onGranted()
    }
}

@Composable
actual fun rememberQrScan(onText: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { ergebnis ->
        ergebnis.data?.getStringExtra(QrScanActivity.ERGEBNIS)?.let(onText)
    }
    if (!context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) return null
    return { scan.launch(android.content.Intent(context, QrScanActivity::class.java)) }
}

actual fun zwischenablageText(): String? = null

actual val zwischenablageLesbar: Boolean = false

actual fun zwischenablageLeeren() = Unit

internal actual fun openBrowser(url: String) {
    runCatching {
        de.bgghome.webtrees.nativ.desk.deskApp.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

actual fun tastaturDialog(): androidx.compose.ui.window.DialogProperties =
    androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false)
