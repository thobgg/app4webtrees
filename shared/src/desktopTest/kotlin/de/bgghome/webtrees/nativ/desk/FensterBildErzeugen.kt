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
import de.bgghome.webtrees.nativ.ui.showTreePicker
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug fuer das Facelifting: richtet den Stammbaum auf diesem PC mit Falkenrath ein und
 * zeichnet die Arbeitsfenster (Quellen, Orte, Archiv, Aufgaben, Aenderungen, Pruefung, Tafel, Liste, Buch, Zusammenfuehren,
 * DNA) je als PNG, ohne Bildschirm und ohne ein Fenster zu oeffnen. Laeuft nur mit WT_FENSTERBILD (Zielordner):
 *
 *   WT_FENSTERBILD=/pfad WT_NAME=vorher WTAND_PHP=desktop/build/lokal/linux-x64/php/php \
 *   WTAND_WEBTREES_ZIP=... WTAND_API_ZIP=... ./gradlew :shared:desktopTest --rerun --tests '*FensterBildErzeugen*'
 *
 * WT_FENSTER="quellen orte" (Auswahl), WT_QUELLE (Vorgabe S1), WT_ORT (Vorgabe Celle), WT_BILD="Breite:Hoehe[:Dichte]" (Vorgabe 1200:780:1), WT_BAUSATZ=gnome|windows11,
 * WT_TAFEL (Art der Tafel, etwa Kreis oder Stamm; Vorgabe Ahnen). Das Fenster "tabelle" (Personentabelle) entsteht nur auf ausdrueckliche Wahl.
 * WT_TITEL (Titel des Stammbaums, Vorgabe falkenrath). "baumwahl" zeichnet die Seite „Stammbaum wählen“.
 */
class FensterBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_FENSTERBILD")?.let(::File) ?: return
        val php = File(System.getenv("WTAND_PHP") ?: return)
        val zip = File(System.getenv("WTAND_WEBTREES_ZIP") ?: return)
        val api = System.getenv("WTAND_API_ZIP")?.let(::File)
        // WT_GED: eine andere GEDCOM-Datei (etwa der Demo-Baum mit Hoefen), WT_MEDIEN: Ordner mit deren Bildern
        val ged = System.getenv("WT_GED")?.let(::File) ?: File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        ziel.mkdirs()
        // Sprache der Oberflaeche fuer Bilder der englischen Seiten: WT_SPRACHE=en
        System.getenv("WT_SPRACHE")?.let { java.util.Locale.setDefault(java.util.Locale.forLanguageTag(it)); de.bgghome.webtrees.nativ.Sprache.setzen(it) }
        val basis = createTempDirectory("wtfenster").toFile()
        System.setProperty("wtand.lokal", basis.absolutePath)
        System.setProperty("java.util.prefs.userRoot", File(basis, "prefs").absolutePath)
        // Archiv und DNA brauchen ihre Module: die ZIPs liegen neben dem von webtrees
        fun modul(anfang: String) = zip.parentFile.listFiles { f -> f.name.startsWith(anfang) && f.name.endsWith(".zip") }?.firstOrNull()
        val (server, zugang) = LokaleEinrichtung(php, zip, api, modul("sammlungen"), modul("dna4webtrees")).einrichten(System.getenv("WT_TITEL") ?: "falkenrath", ged)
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
            val masse = (System.getenv("WT_BILD") ?: "1200:780").split(':')
            val bw = masse[0].toInt(); val bh = masse[1].toInt(); val dichte = masse.getOrNull(2)?.toFloat() ?: 1f
            val tafelArt = TafelArt.entries.firstOrNull { it.name == System.getenv("WT_TAFEL") } ?: TafelArt.Ahnen
            val ortName = System.getenv("WT_ORT") ?: "Celle, Niedersachsen, Deutschland"
            val ortReiter = OrtReiter.entries.indexOfFirst { it.name == (System.getenv("WT_ORTREITER") ?: "Daten") }.coerceAtLeast(0)
            val baumName = vm.state.value.tree?.name.orEmpty()
            val ortListe = runCatching { kotlinx.coroutines.runBlocking { plat.client.placeList(baumName) } }
            val ortDetail = runCatching { kotlinx.coroutines.runBlocking { plat.client.place(baumName, ortName) } }
            val gesichtBild = System.getenv("WT_BILDDATEI")?.let { datei -> kotlinx.coroutines.runBlocking { plat.client.archiveEntry(baumName, datei) }.eintrag }
            // Jedes Fenster ohne Rahmen zeichnen; die Liste laesst sich mit WT_FENSTER="quellen orte" einschraenken
            val alle: List<Pair<String, @androidx.compose.runtime.Composable (de.bgghome.webtrees.nativ.ui.UiState) -> Unit>> = listOf(
                "quellen" to { st -> QuellenFenster(st, vm, System.getenv("WT_QUELLE") ?: "S1", {}, {}) },
                "orte" to { st -> OrteFenster(st, vm, System.getenv("WT_ORT") ?: "Celle, Niedersachsen, Deutschland", {}, {}) },
                "archiv" to { st -> ArchivFenster(st, vm, {}, {}) },
                "aufgaben" to { st -> AufgabenFenster(st, vm, {}, {}) },
                "aenderungen" to { st -> AenderungenFenster(st, vm, {}, {}) },
                "pruefung" to { st -> PruefFenster(st, vm, {}, {}) },
                "tafel" to { st -> TafelFenster(st, vm, tafelArt, {}) },
                "liste" to { st -> ListenFenster(ListenArt.Ahnen, st, vm, {}) },
                "buch" to { st -> BuchFenster(st, vm, {}) },
                "zusammenfuehren" to { st -> ZusammenfuehrenFenster(st, vm, null, {}, {}) },
                "dna" to { st -> DnaFenster(st, vm, {}, {}) },
                "tabelle" to { st -> PersonenTabelleInhalt(st, vm, {}, {}) {} },
                // Ein Ort mit vorgewaehltem Reiter (WT_ORTREITER, Name aus OrtReiter) bzw. mit offener Karte
                "ort" to { _ -> OrteInhalt(ortListe, ortDetail, ortName, {}, "", {}, null, {}, reiterStart = ortReiter, onClose = {}) },
                "karte" to { _ -> OrteInhalt(ortListe, ortDetail, ortName, {}, System.getenv("WT_ORTSUCHE").orEmpty(), {}, null, {}, onClose = {}, karteStart = true) },
                "hilfe" to { _ -> HilfeFenster() },
                "baumwahl" to { _ -> androidx.compose.runtime.LaunchedEffect(Unit) { vm.showTreePicker() }; DeskBaumwahl(vm) },
                // Gesichter auf einem Bild aus dem Medienordner (WT_BILDDATEI), braucht WT_MEDIEN
                "gesichter" to { _ -> gesichtBild?.let { GesichterFenster(it, baumName, vm, false, {}, {}) } },
            )
            val wahl = System.getenv("WT_FENSTER")?.split(' ')?.filter(String::isNotBlank)
            Hilfe.oeffnen(System.getenv("WT_KAPITEL") ?: HilfeTexte.START)
            System.setProperty("wtand.bausatz", System.getenv("WT_BAUSATZ") ?: "gnome")
            for ((name, inhalt) in alle) {
                if (if (wahl != null) name !in wahl else name == "tabelle") continue
                runCatching {
                    ImageComposeScene(width = bw, height = bh, density = Density(dichte)) {
                        val st by vm.state.collectAsState()
                        DeskTheme { androidx.compose.runtime.CompositionLocalProvider(LocalOhneFenster provides true) { inhalt(st) } }
                    }.use { scene ->
                        // WT_WARTEN: zusaetzliche Sekunden, bis grosse Bilder geladen sind
                        val runden = 120 + (System.getenv("WT_WARTEN")?.toIntOrNull() ?: 0) * 10
                        scene.render(); (1..runden).forEach { scene.render(minOf(it, 120) * 50_000_000L); Thread.sleep(if (it > 120) 100 else 50) }
                        // WT_ZEIGER=x:y (in dp): den Mauszeiger dorthin setzen und warten, bis die Erklaerung erscheint
                        System.getenv("WT_ZEIGER")?.split(':')?.let { (x, y) ->
                            scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(x.toFloat() * dichte - 3f, y.toFloat() * dichte))
                            scene.render(6_010_000_000L)
                            scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(x.toFloat() * dichte, y.toFloat() * dichte))
                            (1..40).forEach { scene.render(6_010_000_000L + it * 50_000_000L); Thread.sleep(50) }
                        }
                        File(ziel, "fenster-$name.png").writeBytes(scene.render(8_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                    }
                }.onFailure { File(ziel, "fenster-$name.txt").writeText(it.stackTraceToString().take(1500)) }
            }
        } finally {
            server.beenden()
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}
