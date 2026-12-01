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
 * zeichnet die Arbeitsfenster (Quellen, Orte, Archiv, Aufgaben, Aenderungen, Pruefung, Tafel, Liste, Buch, Zusammenfuehren,
 * DNA) je als PNG, ohne Bildschirm und ohne ein Fenster zu oeffnen. Laeuft nur mit WT_FENSTERBILD (Zielordner):
 *
 *   WT_FENSTERBILD=/pfad WT_NAME=vorher WTAND_PHP=desktop/build/lokal/linux-x64/php/php \
 *   WTAND_WEBTREES_ZIP=... WTAND_API_ZIP=... ./gradlew :shared:desktopTest --rerun --tests '*FensterBildErzeugen*'
 *
 * WT_FENSTER="quellen orte" (Auswahl), WT_QUELLE (Vorgabe S1), WT_ORT (Vorgabe Celle), WT_BILD="Breite:Hoehe[:Dichte]" (Vorgabe 1200:780:1), WT_BAUSATZ=gnome|windows11,
 * WT_TAFEL (Art der Tafel, etwa Kreis oder Stamm; Vorgabe Ahnen). Das Fenster "tabelle" (Personentabelle) entsteht nur auf ausdrueckliche Wahl.
 * WT_TITEL (Titel des Stammbaums, Vorgabe falkenrath).
 */
class FensterBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_FENSTERBILD")?.let(::File) ?: return
        val php = File(System.getenv("WTAND_PHP") ?: return)
        val zip = File(System.getenv("WTAND_WEBTREES_ZIP") ?: return)
        val api = System.getenv("WTAND_API_ZIP")?.let(::File)
        val ged = File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        ziel.mkdirs()
        val basis = createTempDirectory("wtfenster").toFile()
        System.setProperty("wtand.lokal", basis.absolutePath)
        System.setProperty("java.util.prefs.userRoot", File(basis, "prefs").absolutePath)
        // Archiv und DNA brauchen ihre Module: die ZIPs liegen neben dem von webtrees
        fun modul(anfang: String) = zip.parentFile.listFiles { f -> f.name.startsWith(anfang) && f.name.endsWith(".zip") }?.firstOrNull()
        val (server, zugang) = LokaleEinrichtung(php, zip, api, modul("sammlungen"), modul("dna4webtrees")).einrichten(System.getenv("WT_TITEL") ?: "falkenrath", ged)
        try {
            val plat = DesktopPlattform().also { Desktop.plattform = it }
            plat.client.klartextUeberall = true
            plat.settings.baseUrl = server.adresse
            plat.client.baseUrl = server.adresse
            val vm = AppViewModel(plat)
            vm.login(zugang.benutzer, zugang.passwort)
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
            )
            val wahl = System.getenv("WT_FENSTER")?.split(' ')?.filter(String::isNotBlank)
            System.setProperty("wtand.bausatz", System.getenv("WT_BAUSATZ") ?: "gnome")
            for ((name, inhalt) in alle) {
                if (if (wahl != null) name !in wahl else name == "tabelle") continue
                runCatching {
                    ImageComposeScene(width = bw, height = bh, density = Density(dichte)) {
                        val st by vm.state.collectAsState()
                        DeskTheme { androidx.compose.runtime.CompositionLocalProvider(LocalOhneFenster provides true) { inhalt(st) } }
                    }.use { scene ->
                        scene.render(); (1..120).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
                        File(ziel, "fenster-$name.png").writeBytes(scene.render(6_100_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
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
