package de.bgghome.webtrees.nativ.desk

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference

/*
 * Drucken am Tablet ueber den Druckdienst von Android (PrintManager, PrintDocumentAdapter, PrintedPdfDocument): das System
 * zeigt seinen Druckdialog mit Vorschau, Papierwahl und den eingerichteten Druckern. Die Seiten zeichnet die App selbst,
 * in Punkt (1/72 Zoll) wie am PC: Rand 48, Schrift 10, Ueberschrift 16, Fusszeile mit Seitenzahl.
 */

/** Die Activity im Vordergrund: der Druckdienst nimmt Auftraege nur von einer Activity an. */
internal object Vordergrund : Application.ActivityLifecycleCallbacks {
    private var aktiv: WeakReference<Activity>? = null
    val activity: Activity? get() = aktiv?.get()
    override fun onActivityResumed(activity: Activity) { aktiv = WeakReference(activity) }
    override fun onActivityDestroyed(activity: Activity) { if (aktiv?.get() === activity) aktiv = null }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
}

/** Ein Stueck Text an seiner Stelle auf der Seite. */
private class Stueck(val x: Float, val y: Float, val text: String, val groesse: Float, val fett: Boolean)

private const val RAND = 48f

private fun stift(groesse: Float, fett: Boolean) = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
    textSize = groesse; typeface = if (fett) Typeface.DEFAULT_BOLD else Typeface.DEFAULT; color = android.graphics.Color.BLACK
}

/** Die Zeilen auf Seiten der Groesse [breite] x [hoehe] verteilen: Woerter umbrechen, Tabellenzeilen in festen Spalten. */
private fun seitenAus(zeilen: List<Zeile>, breite: Float, hoehe: Float, fuss: String): List<List<Stueck>> {
    val seiten = ArrayList<MutableList<Stueck>>()
    var y = 0f
    fun neueSeite() {
        seiten += ArrayList<Stueck>().also { it += Stueck(RAND, hoehe - 24f, "$fuss · ${seiten.size + 1}", 7.5f, false) }
        y = RAND
    }
    zeilen.forEach { z ->
        if (seiten.isEmpty()) neueSeite()
        val groesse = if (z.gross) 16f else 10f
        val fett = z.fett || z.gross
        val p = stift(groesse, fett)
        val x = RAND + z.einzug * 16f
        val maxBreite = breite - RAND - x
        val zeilenhoehe = groesse * 1.35f
        if (z.spalten.isNotEmpty()) {
            if (y + zeilenhoehe > hoehe - RAND) neueSeite()
            y += zeilenhoehe
            val anteile = z.anteile.takeIf { it.size == z.spalten.size } ?: List(z.spalten.size) { 1f / z.spalten.size }
            var sx = x
            z.spalten.forEachIndexed { i, t ->
                val w = maxBreite * anteile[i]
                seiten.last() += Stueck(sx, y, TextUtils.ellipsize(t, p, w - 6f, TextUtils.TruncateAt.END).toString(), groesse, fett)
                sx += w
            }
            return@forEach
        }
        // Ein Zeilenwechsel im Text beginnt eine neue Zeile ohne Einzug; Folgezeilen eines Absatzes sind leicht eingerueckt
        z.text.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { absatz ->
            var aktuell = ""
            var erste = true
            fun setzen(t: String) {
                if (y + zeilenhoehe > hoehe - RAND) neueSeite()
                y += zeilenhoehe
                seiten.last() += Stueck(if (erste) x else x + 8f, y, t, groesse, fett)
                erste = false
            }
            absatz.split(' ').forEach { wort ->
                val probe = if (aktuell.isEmpty()) wort else "$aktuell $wort"
                if (p.measureText(probe) > maxBreite && aktuell.isNotEmpty()) { setzen(aktuell); aktuell = wort } else aktuell = probe
            }
            if (aktuell.isNotEmpty() || erste) setzen(aktuell)
        }
        if (z.gross) y += 6f
    }
    return seiten
}

private fun zeichnen(canvas: Canvas, seite: List<Stueck>) {
    seite.forEach { s -> canvas.drawText(s.text, s.x, s.y, stift(s.groesse, s.fett)) }
}

private class ZeilenAdapter(val context: Context, val zeilen: List<Zeile>, val fuss: String, val titel: String) : PrintDocumentAdapter() {
    private var attribute: PrintAttributes? = null
    private var seiten: List<List<Stueck>> = emptyList()

    override fun onLayout(alt: PrintAttributes?, neu: PrintAttributes, abbruch: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
        if (abbruch?.isCanceled == true) { callback.onLayoutCancelled(); return }
        // Seitengroesse in Punkt aus den gewaehlten Druckeinstellungen
        val probe = PrintedPdfDocument(context, neu)
        val breite = probe.pageWidth.toFloat(); val hoehe = probe.pageHeight.toFloat()
        probe.close()
        attribute = neu
        seiten = seitenAus(zeilen, breite, hoehe, fuss)
        if (seiten.isEmpty()) { callback.onLayoutFailed(null); return }
        val info = PrintDocumentInfo.Builder(dateiname(titel)).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(seiten.size).build()
        callback.onLayoutFinished(info, alt != neu)
    }

    override fun onWrite(bereiche: Array<out PageRange>, ziel: ParcelFileDescriptor, abbruch: CancellationSignal?, callback: WriteResultCallback) {
        val doc = PrintedPdfDocument(context, attribute ?: run { callback.onWriteFailed(null); return })
        try {
            seiten.forEachIndexed { i, seite ->
                if (abbruch?.isCanceled == true) { callback.onWriteCancelled(); return }
                val blatt = doc.startPage(i)
                zeichnen(blatt.canvas, seite)
                doc.finishPage(blatt)
            }
            FileOutputStream(ziel.fileDescriptor).use { doc.writeTo(it) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        } finally {
            doc.close()
        }
    }
}

private fun dateiname(titel: String) = titel.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").trim().take(60).ifBlank { "liste" } + ".pdf"

internal actual object ZeilenDruck {
    /** Den Druckdialog des Systems zeigen. */
    actual fun drucken(zeilen: List<Zeile>, appName: String, baum: String, titel: String) {
        val activity = Vordergrund.activity ?: return
        if (zeilen.isEmpty()) return
        val dienst = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        runCatching { dienst.print(titel.ifBlank { appName }, ZeilenAdapter(activity, zeilen, fusszeile(appName, baum), titel), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()) }
    }

    /** Das Blatt als PDF (A4) in den Cache schreiben und an die PDF-App des Geraets geben - dort laesst es sich speichern und teilen. */
    actual fun alsPdf(zeilen: List<Zeile>, appName: String, baum: String, titel: String) {
        val context: Context = Vordergrund.activity ?: deskApp
        if (zeilen.isEmpty()) return
        runCatching {
            val ordner = File(context.cacheDir, "weitergabe").apply { mkdirs() }
            ordner.listFiles()?.forEach { it.delete() }
            val datei = File(ordner, dateiname(titel))
            val doc = PdfDocument()
            try {
                seitenAus(zeilen, 595f, 842f, fusszeile(appName, baum)).forEachIndexed { i, seite ->
                    val blatt = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
                    zeichnen(blatt.canvas, seite)
                    doc.finishPage(blatt)
                }
                datei.outputStream().use { doc.writeTo(it) }
            } finally {
                doc.close()
            }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", datei)
            val zeigen = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(zeigen, titel).apply { if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        }
    }
}
