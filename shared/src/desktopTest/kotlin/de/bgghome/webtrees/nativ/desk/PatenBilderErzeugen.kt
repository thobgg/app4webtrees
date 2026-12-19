package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import de.bgghome.webtrees.nativ.api.WtClient
import de.bgghome.webtrees.nativ.data.Ablage
import de.bgghome.webtrees.nativ.lokal.LokaleEinrichtung
import de.bgghome.webtrees.nativ.ui.Timeline
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug zum Pruefen ohne Bildschirm: zeichnet den Lebenslauf (Timeline, wie am Handy und im
 * Personenblatt) und den Abschnitt "Patenschaften" fuer Personen des Testservers als PNG. Laeuft nur mit gesetztem
 * WT_PATENBILDER (Zielordner), sonst sofort fertig:
 *
 *   WT_PATENBILDER=/pfad WT_XREFS="I21 I58 I377" [WT_BILD=1640:1500:2:560] WT_USER=admin WT_PASS=... ./gradlew :shared:desktopTest --tests '*PatenBilderErzeugen*'
 *
 * WT_URL (Vorgabe http://192.168.178.48:8377), WT_BAUM (Vorgabe falkenrath); ohne WT_USER als Gast.
 * Ohne WT_URL, aber mit WTAND_PHP und WTAND_WEBTREES_ZIP (WTAND_API_ZIP): der Stammbaum auf diesem PC mit Falkenrath,
 * angemeldet als Verwalter. WT_DIALOG=1 zeichnet dazu den Dialog "Paten bearbeiten" des ersten Ereignisses mit Paten
 * (<xref>-dialog.png, Groesse WT_DIALOGBILD="Breite_px:Hoehe_px:Dichte", Vorgabe 1180:900:2).
 */
class PatenBilderErzeugen {
    private class Speicher : Ablage {
        private val m = mutableMapOf<String, Any?>()
        override fun getString(key: String, default: String?) = m[key] as? String ?: default
        override fun putString(key: String, value: String?) { m[key] = value }
        override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
        override fun putBoolean(key: String, value: Boolean) { m[key] = value }
        override fun alle() = m.filterValues { it is String }.mapValues { it.value as String }
        override fun leeren() = m.clear()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_PATENBILDER")?.let(::File) ?: return
        ziel.mkdirs()
        val baum = System.getenv("WT_BAUM") ?: "falkenrath"
        val php = System.getenv("WTAND_PHP")?.let(::File)
        val zip = System.getenv("WTAND_WEBTREES_ZIP")?.let(::File)
        if (System.getenv("WT_URL") == null && php != null && zip != null) {
            val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
            val basis = createTempDirectory("wtpaten").toFile()
            System.setProperty("wtand.lokal", basis.absolutePath)
            val (server, zugang) = LokaleEinrichtung(php, zip, System.getenv("WTAND_API_ZIP")?.let(::File)).einrichten(baum, ged)
            try {
                val client = WtClient(Speicher(), Speicher(), "wtTux/dev (Patenbilder)").apply { baseUrl = server.adresse; klartextUeberall = true }
                // Den Namen des Baums vergibt die Einrichtung selbst
                val info = runBlocking { client.login(zugang.benutzer, zugang.passwort) }
                zeichnen(ziel, client, info.trees.firstOrNull()?.name ?: baum, "mitglied")
            } finally {
                server.beenden()
                basis.deleteRecursively()
                System.clearProperty("wtand.lokal")
            }
            return
        }
        val client = WtClient(Speicher(), Speicher(), "wtTux/dev (Patenbilder)").apply { baseUrl = System.getenv("WT_URL") ?: "http://192.168.178.48:8377" }
        runBlocking { System.getenv("WT_USER")?.let { client.login(it, System.getenv("WT_PASS").orEmpty()) } ?: client.info() }
        zeichnen(ziel, client, baum, if (System.getenv("WT_USER") != null) "mitglied" else "gast")
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun zeichnen(ziel: File, client: WtClient, baum: String, wer: String) {
        (System.getenv("WT_XREFS") ?: "I21 I58 I377").split(' ').filter(String::isNotBlank).forEach { xref ->
            val detail = runBlocking { client.individual(baum, xref) }
            println("$xref: ${detail.person.name}, associatedIn=${detail.associatedIn.size}, Paten an Fakten=" +
                detail.facts.count { it.associates.isNotEmpty() || it.freeAssociates.isNotEmpty() })
            // Groesse anpassbar fuer README/Homepage: WT_BILD="Breite_px:Hoehe_px:Dichte:Lebenslauf_dp"
            val (bw, bh, dichte, lauf) = (System.getenv("WT_BILD") ?: "820:900:1.25:560").split(':')
            ImageComposeScene(width = bw.toInt(), height = bh.toInt(), density = Density(dichte.toFloat())) {
                DeskTheme {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        Column(Modifier.height(lauf.toInt().dp)) { Timeline(detail, canEdit = false, onEdit = { _, _ -> }, onDelete = { _, _ -> }, onPerson = {}) }
                        Patenschaften(detail) {}
                    }
                }
            }.use { scene ->
                // Zweimal zeichnen: beim ersten Mal laden Texte und Layout, beim zweiten steht alles
                scene.render(); scene.render(16_000_000L)
                val png = scene.render(32_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
                File(ziel, "$xref-$wer.png").writeBytes(png)
            }
            val ereignis = detail.facts.firstOrNull { it.associates.isNotEmpty() || it.freeAssociates.isNotEmpty() }
            if (System.getenv("WT_DIALOG") == "1" && ereignis != null) {
                val (dw, dh, dd) = (System.getenv("WT_DIALOGBILD") ?: "1180:900:2").split(':')
                ImageComposeScene(width = dw.toInt(), height = dh.toInt(), density = Density(dd.toFloat())) {
                    DeskTheme {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        PatenDialog(ereignis, xref, ereignis.label, suche = { emptyList() }, onSpeichern = { _, _ -> }, onDismiss = {},
                            anlegen = { _, _, _ -> null }, neuOffen = System.getenv("WT_NEU") != null)
                    }
                }.use { scene ->
                    scene.render(); (1..40).forEach { scene.render(it * 25_000_000L) }
                    File(ziel, "$xref-dialog.png").writeBytes(scene.render(1_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
        }
    }
}
