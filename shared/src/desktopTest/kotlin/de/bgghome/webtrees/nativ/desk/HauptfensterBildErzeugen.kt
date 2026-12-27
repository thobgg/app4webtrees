package de.bgghome.webtrees.nativ.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import de.bgghome.webtrees.nativ.ui.ProfilePanel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.bgghome.webtrees.nativ.Desktop
import de.bgghome.webtrees.nativ.DesktopPlattform
import de.bgghome.webtrees.nativ.lokal.LokaleEinrichtung
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Screen
import de.bgghome.webtrees.nativ.ui.login
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.setSection
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug fuer das Facelifting: richtet den Stammbaum auf diesem PC mit Falkenrath ein und
 * zeichnet Symbolleiste, Personenliste, Personentafel und Statuszeile des Hauptfensters als PNG, ohne Bildschirm. Laeuft nur mit WT_HAUPTBILD (Zielordner):
 *
 *   WT_HAUPTBILD=/pfad WT_NAME=vorher WTAND_PHP=desktop/build/lokal/linux-x64/php/php \
 *   WTAND_WEBTREES_ZIP=... WTAND_API_ZIP=... ./gradlew :shared:desktopTest --rerun --tests '*HauptfensterBildErzeugen*'
 *
 * WT_XREF (gewaehlte Person, Vorgabe I1), WT_BILD="Breite:Hoehe[:Dichte]" (Vorgabe 1400:860:1), WT_BAUSATZ="windows11 gnome",
 * WT_AUFBAU=navigator|familie|ofb|start|fotos|vollbild|verwandt|verwandtvoll (sonst Baum in der Mitte; vollbild = nur der Baum, ohne Liste und
 * Personentafel; verwandt = Verwandtschaftsbild zwischen Liste und Personentafel, verwandtvoll = nur das Bild, braucht dot bzw. WTAND_DOT; WT_ZOOM = Massstab am Anfang, WT_VBILD = "Vorfahren;Nachkommen;Geschwister;eckig;weitere Ehen;hochkant", etwa "3;2;true;false;true;false", WT_VBILD_WEITERE = weitere Startpersonen).
 * WT_TITEL (Titel des Stammbaums, Vorgabe falkenrath).
 */
class HauptfensterBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_HAUPTBILD")?.let(::File) ?: return
        val php = File(System.getenv("WTAND_PHP") ?: return)
        val zip = File(System.getenv("WTAND_WEBTREES_ZIP") ?: return)
        val api = System.getenv("WTAND_API_ZIP")?.let(::File)
        // WT_GED: eine andere GEDCOM-Datei (etwa der Demo-Baum mit Hoefen), WT_MEDIEN: Ordner mit deren Bildern
        val ged = System.getenv("WT_GED")?.let(::File) ?: File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        ziel.mkdirs()
        // Sprache der Oberflaeche fuer Bilder der englischen Seiten: WT_SPRACHE=en
        System.getenv("WT_SPRACHE")?.let { java.util.Locale.setDefault(java.util.Locale.forLanguageTag(it)); de.bgghome.webtrees.nativ.Sprache.setzen(it) }
        val basis = createTempDirectory("wthaupt").toFile()
        System.setProperty("wtand.lokal", basis.absolutePath)
        System.setProperty("java.util.prefs.userRoot", File(basis, "prefs").absolutePath)
        val (server, zugang) = LokaleEinrichtung(php, zip, api).einrichten(System.getenv("WT_TITEL") ?: "falkenrath", ged)
        System.getenv("WT_MEDIEN")?.let(::File)?.let { quelle ->
            basis.walkTopDown().firstOrNull { it.name == "config.ini.php" }?.parentFile?.let { daten -> quelle.copyRecursively(File(daten, "media").apply { mkdirs() }, overwrite = true) }
        }
        try {
            val plat = DesktopPlattform().also { Desktop.plattform = it }
            plat.client.klartextUeberall = true
            plat.settings.baseUrl = server.adresse
            plat.client.baseUrl = server.adresse
            // Erst anmelden, dann das ViewModel anlegen - wie beim Programmstart. Andernfalls laufen dessen erste Abfrage und die
            // Anmeldung gleichzeitig ohne Sitzung los, Cookie und Formular-Token stammen dann aus zwei Sitzungen.
            kotlinx.coroutines.runBlocking { plat.client.login(zugang.benutzer, zugang.passwort) }
            plat.settings.userName = zugang.benutzer
            // Bilder des Servers laden wie das Programm selbst (mit der angemeldeten Sitzung)
            coil3.SingletonImageLoader.setSafe { context -> de.bgghome.webtrees.nativ.ui.wtImageLoader(context, plat.client) }
            val vm = AppViewModel(plat)
            var w = 0
            while ((vm.state.value.screen != Screen.Main || vm.state.value.busy) && w++ < 300) Thread.sleep(100)
            check(vm.state.value.screen == Screen.Main) { "Anmeldung fehlgeschlagen: ${vm.state.value.error}" }
            Thread.sleep(1500)
            val xref = System.getenv("WT_XREF") ?: "I1"
            vm.select(xref)
            w = 0
            while ((vm.state.value.detail?.person?.xref != xref || vm.state.value.loadingDetail) && w++ < 200) Thread.sleep(100)
            check(vm.state.value.detail?.person?.xref == xref) { "Person $xref nicht geladen: ${vm.state.value.error}" }
            vm.setRoot(xref)
            when (System.getenv("WT_AUFBAU")) { "start" -> vm.setSection(de.bgghome.webtrees.nativ.ui.Section.Home); "fotos" -> vm.setSection(de.bgghome.webtrees.nativ.ui.Section.Photos) }
            Thread.sleep(5000)
            // WT_ANDERE: danach eine andere Person waehlen (wie ein Klick in der Liste) - die Zentralperson des Navigators bleibt
            System.getenv("WT_ANDERE")?.let { vm.select(it); Thread.sleep(3000) }
            // Versionsangabe der Statuszeile aus gradle.properties, damit Bilder nie eine alte Nummer zeigen
            val version = listOf(File("../gradle.properties"), File("gradle.properties")).firstOrNull { it.isFile }?.readLines()
                ?.firstOrNull { it.startsWith("wtand.versionName=") }?.substringAfter('=')?.trim() ?: "dev"
            val masse = (System.getenv("WT_BILD") ?: "1400:860").split(':')
            val bw = masse[0].toInt(); val bh = masse[1].toInt(); val dichte = masse.getOrNull(2)?.toFloat() ?: 1f
            val bausaetze = System.getenv("WT_BAUSATZ")?.split(' ')?.filter(String::isNotBlank) ?: listOf("")
            for (b in bausaetze) {
                if (b.isNotEmpty()) System.setProperty("wtand.bausatz", b) else System.clearProperty("wtand.bausatz")
                ImageComposeScene(width = bw, height = bh, density = Density(dichte)) {
                    val st by vm.state.collectAsState()
                    DeskTheme {
                        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            ClassicToolbar(st, vm, {}, onGoTo = {}, onSheet = {}, nav = DeskNav(true, false, {}, {}), drucke = DeskDruck(st, vm, "wtTux"),
                                symboltexte = true, onMerkliste = {}, onListe = {}, onTabelle = {}, onTafel = {}, onPruefung = {},
                                onQuellen = {}, onOrte = {}, layout = DeskLayout.TreeCentre, onAufgaben = {}, onAenderungen = {}, onArchiv = {})
                            if (System.getenv("WT_AUFBAU") == "navigator") Box(Modifier.weight(1f).fillMaxWidth()) { Navigator(st, vm, {}, {}) }
                            else if (System.getenv("WT_AUFBAU") == "familie") Box(Modifier.weight(1f).fillMaxWidth()) { DeskFamilie(st, vm, {}, {}, onSuche = {}) }
                            else if (System.getenv("WT_AUFBAU") == "ofb") Box(Modifier.weight(1f).fillMaxWidth()) { DeskOfb(st, vm, {}, {}) }
                            else if (System.getenv("WT_AUFBAU") == "start") Box(Modifier.weight(1f).fillMaxWidth()) { de.bgghome.webtrees.nativ.ui.HomeSection(st, vm, {}) }
                            else if (System.getenv("WT_AUFBAU") == "fotos") Box(Modifier.weight(1f).fillMaxWidth()) { de.bgghome.webtrees.nativ.ui.PhotosSection(st, vm, {}) }
                            else if (System.getenv("WT_AUFBAU") == "vollbild") Box(Modifier.weight(1f).fillMaxWidth()) { DeskTree(st, vm, {}) }
                            else if (System.getenv("WT_AUFBAU") == "verwandtvoll") Box(Modifier.weight(1f).fillMaxWidth()) { DeskVerwandtschaftsbild(st, vm, {}, startMassstab = System.getenv("WT_ZOOM")?.toFloatOrNull() ?: 1f, startWahl = System.getenv("WT_VBILD")?.let(VbildWahl::lesen), startWeitere = System.getenv("WT_VBILD_WEITERE")?.split(' ')?.filter(String::isNotBlank).orEmpty(), startEnden = System.getenv("WT_VBILD_ENDEN")?.split(' ')?.filter(String::isNotBlank).orEmpty().toSet()) }
                            else if (System.getenv("WT_AUFBAU") == "verwandt") Row(Modifier.weight(1f).fillMaxWidth()) {
                                PersonIndex(st, vm, {}, remember { FocusRequester() }, Modifier.width(280.dp).fillMaxHeight())
                                Box(Modifier.weight(1f).fillMaxHeight()) { DeskVerwandtschaftsbild(st, vm, {}, startMassstab = System.getenv("WT_ZOOM")?.toFloatOrNull() ?: 1f, startWahl = System.getenv("WT_VBILD")?.let(VbildWahl::lesen), startWeitere = System.getenv("WT_VBILD_WEITERE")?.split(' ')?.filter(String::isNotBlank).orEmpty(), startEnden = System.getenv("WT_VBILD_ENDEN")?.split(' ')?.filter(String::isNotBlank).orEmpty().toSet()) }
                                Box(Modifier.width(400.dp).fillMaxHeight()) { st.detail?.let { ProfilePanel(st, it, vm, {}, onClose = null) } }
                            }
                            else Row(Modifier.weight(1f).fillMaxWidth()) {
                                PersonIndex(st, vm, {}, remember { FocusRequester() }, Modifier.width(280.dp).fillMaxHeight())
                                Box(Modifier.weight(1f).fillMaxHeight()) { DeskTree(st, vm, {}) }
                                Box(Modifier.width(400.dp).fillMaxHeight()) { st.detail?.let { ProfilePanel(st, it, vm, {}, onClose = null) } }
                            }
                            StatusBar(st, version, System.getenv("WT_APPNAME") ?: "wtTux")
                        }
                    }
                }.use { scene ->
                    scene.render(); (1..40).forEach { scene.render(it * 50_000_000L); Thread.sleep(if (System.getenv("WT_AUFBAU").orEmpty().startsWith("verwandt")) 300 else 50) }
                    // WT_KLICK=x:y (in dp): dort klicken, etwa um ein Menue der Leiste aufzuklappen
                    System.getenv("WT_KLICK")?.split(':')?.let { (x, y) ->
                        val ort = androidx.compose.ui.geometry.Offset(x.toFloat() * dichte, y.toFloat() * dichte)
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, ort)
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, ort)
                        scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, ort)
                        (41..70).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
                    }
                    val datei = (System.getenv("WT_NAME") ?: "haupt") + (if (b.isEmpty()) "" else "-$b") + ".png"
                    File(ziel, datei).writeBytes(scene.render(3_600_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
            }
        } finally {
            server.beenden()
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}
