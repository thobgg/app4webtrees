package de.bgghome.webtrees.nativ.desk

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import de.bgghome.webtrees.nativ.Desktop
import de.bgghome.webtrees.nativ.DesktopPlattform
import de.bgghome.webtrees.nativ.lokal.LokaleEinrichtung
import de.bgghome.webtrees.nativ.ui.AppRoot
import de.bgghome.webtrees.nativ.ui.AppViewModel
import de.bgghome.webtrees.nativ.ui.Screen
import de.bgghome.webtrees.nativ.ui.Section
import de.bgghome.webtrees.nativ.ui.WtTheme
import de.bgghome.webtrees.nativ.ui.openPerson
import de.bgghome.webtrees.nativ.ui.search
import de.bgghome.webtrees.nativ.ui.select
import de.bgghome.webtrees.nativ.ui.setRoot
import de.bgghome.webtrees.nativ.ui.setSection
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Kein Test, sondern ein Werkzeug: die Handy-Oberflaeche (derselbe gemeinsame Code wie in der App, ohne PC-Modus) als PNG,
 * hell und dunkel. WT_HANDYBILD=/ziel, WT_XREF, WT_GED/WT_MEDIEN, WT_BILD="Breite:Hoehe:Dichte" in dp (Vorgabe 412:892:2,
 * Tablet quer etwa 1280:800:1.5), WT_ANSICHT="start baum person suche fotos".
 */
class HandyBildErzeugen {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun erzeugen() {
        val ziel = System.getenv("WT_HANDYBILD")?.let(::File) ?: return
        val php = File(System.getenv("WTAND_PHP") ?: return)
        val zip = File(System.getenv("WTAND_WEBTREES_ZIP") ?: return)
        val api = System.getenv("WTAND_API_ZIP")?.let(::File)
        val ged = System.getenv("WT_GED")?.let(::File) ?: File("../testdaten/falkenrath-1.3.ged").takeIf { it.isFile } ?: File("testdaten/falkenrath-1.3.ged")
        ziel.mkdirs()
        val basis = createTempDirectory("wthandy").toFile()
        System.setProperty("wtand.lokal", basis.absolutePath)
        System.setProperty("java.util.prefs.userRoot", File(basis, "prefs").absolutePath)
        // Das Archiv braucht sein Modul: die ZIPs liegen neben dem von webtrees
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
            kotlinx.coroutines.runBlocking { plat.client.login(zugang.benutzer, zugang.passwort) }
            plat.settings.userName = zugang.benutzer
            coil3.SingletonImageLoader.setSafe { context -> de.bgghome.webtrees.nativ.ui.wtImageLoader(context, plat.client) }
            val vm = AppViewModel(plat)
            var w = 0
            while ((vm.state.value.screen != Screen.Main || vm.state.value.busy) && w++ < 300) Thread.sleep(100)
            check(vm.state.value.screen == Screen.Main) { "Anmeldung fehlgeschlagen: ${vm.state.value.error}" }
            Thread.sleep(1500)
            val xref = System.getenv("WT_XREF") ?: "I1"
            vm.setRoot(xref)
            Thread.sleep(3000)
            val masse = (System.getenv("WT_BILD") ?: "412:892:2").split(':')
            val dichte = masse.getOrNull(2)?.toFloat() ?: 2f
            val bw = (masse[0].toInt() * dichte).toInt(); val bh = (masse[1].toInt() * dichte).toInt()
            val ansichten = (System.getenv("WT_ANSICHT") ?: "start baum person suche").split(' ').filter(String::isNotBlank)
            // Eine Ansicht ist "name", "name@x:y" (nach dem Aufbau dort tippen, in dp; mehrere mit "+": "fotos@96:200+300:80"),
            // "name@x:y1>y2" (von y1 nach y2 ziehen, rollt die Liste) oder "suche=Wort"; Dateiname mit laufender Nummer
            val nurHell = System.getenv("WT_NURHELL") == "1"
            ansichten.forEachIndexed { nr, eintrag ->
                val ansicht = eintrag.substringBefore('@').substringBefore('=')
                val gesten = eintrag.substringAfter('@', "").takeIf { it.isNotEmpty() }?.split('+').orEmpty()
                when (ansicht) {
                    "start" -> vm.setSection(Section.Home)
                    "baum" -> { vm.setSection(Section.Tree); vm.setRoot(xref) }
                    "person" -> { vm.setSection(Section.Tree); vm.openPerson(xref, false) }
                    "suche" -> { vm.setSection(Section.Search); vm.search(eintrag.substringAfter('=', "")); vm.select(xref) }
                    "fotos" -> vm.setSection(Section.Photos)
                }
                Thread.sleep(3000)
                for (dunkel in if (nurHell) listOf(false) else listOf(false, true)) {
                    ImageComposeScene(width = bw, height = bh, density = Density(dichte)) {
                        WtTheme(dark = dunkel) { AppRoot(vm) }
                    }.use { scene ->
                        scene.render(); (1..80).forEach { scene.render(it * 50_000_000L); Thread.sleep(50) }
                        var zeit = 4_100_000_000L
                        for (geste in gesten) {
                            val x = geste.substringBefore(':').toFloat() * dichte
                            val ys = geste.substringAfter(':').split('>').map { it.toFloat() * dichte }
                            scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, androidx.compose.ui.geometry.Offset(x, ys[0]))
                            if (ys.size > 1) (1..12).forEach { i ->
                                zeit += 16_000_000L
                                scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(x, ys[0] + (ys[1] - ys[0]) * i / 12f))
                                scene.render(zeit)
                            }
                            scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, androidx.compose.ui.geometry.Offset(x, ys.last()))
                            (1..120).forEach { scene.render(zeit + it * 50_000_000L); Thread.sleep(60) }
                            zeit += 6_100_000_000L
                        }
                        File(ziel, "handy-${nr + 1}-$ansicht-${if (dunkel) "dunkel" else "hell"}.png").writeBytes(scene.render(zeit).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                    }
                }
            }
        } finally {
            server.beenden()
            basis.deleteRecursively()
            System.clearProperty("wtand.lokal")
        }
    }
}
